<script setup>
import { coverPosition } from '../coverPosition'
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ChevronLeft, ChevronRight, X } from '@lucide/vue'
import { publicApi } from '../api/public'
import BrandLogo from '../components/BrandLogo.vue'
import ContentAccessGate from '../components/ContentAccessGate.vue'
import CompareSlider from '../components/CompareSlider.vue'
import FavoriteButton from '../components/FavoriteButton.vue'
import { useCustomerFavoritesStore } from '../stores/customerFavorites'

const route = useRoute()
const loading = ref(false)
const errorMessage = ref('')
const retryable = ref(false)
const accessRequired = ref(false)
const accessLoading = ref(false)
const accessError = ref('')
const detail = ref(null)
const activePhotoIndex = ref(null)
const activePhotoUrl = ref('')
const lightbox = ref(null)
const photoLoading = ref(false)
const photoError = ref(false)
const photoAttempt = ref(0)
let previewTrigger = null
let previousOverflow = ''
let touchStartX = 0
let touchStartY = 0

const collection = computed(() => detail.value?.collection)
const failedHero = ref(null)
const heroUrl = computed(() => {
  const url = collection.value?.heroPhotoUrl
  return url && url !== failedHero.value ? url : null
})
const photos = computed(() => detail.value?.photos || [])
const comparePairs = computed(() => {
  const groups = new Map()
  for (const photo of photos.value) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!groups.has(photo.compareGroup)) groups.set(photo.compareGroup, {})
    groups.get(photo.compareGroup)[photo.compareRole] = photo
  }
  return [...groups.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([, pair]) => pair)
    .filter((pair) => pair.BEFORE && pair.AFTER)
})
const activePhoto = computed(() => (
  activePhotoIndex.value === null ? null : photos.value[activePhotoIndex.value]
))
const creatorLabel = computed(() => collection.value?.creators
  .map((creator) => {
    const roles = creator.professionalRoles.join('、')
    return roles ? `${creator.displayName} · ${roles}` : creator.displayName
  })
  .join(' / '))
// 按图上可用宽度测量，避免文案移到图下后宽度改变导致判断反复。
const titleProbe = ref(null)
const wrapsOnShortScreen = ref(false)
watch(titleProbe, (element, _, onCleanup) => {
  if (!element) return
  const observer = new ResizeObserver(([entry]) => {
    wrapsOnShortScreen.value = entry.contentRect.height > 1.5 * parseFloat(getComputedStyle(element).lineHeight)
  })
  observer.observe(element)
  onCleanup(() => observer.disconnect())
})
const longTitle = computed(() => Array.from(collection.value?.title || '').length > 12)
const detailMeta = computed(() => [
  collection.value?.locationText,
  collection.value?.eventDate?.replaceAll('-', '.'),
].filter(Boolean).join('  /  '))

onMounted(() => {
  useCustomerFavoritesStore().refresh()
  loadCollection()
})
onUnmounted(() => {
  if (activePhotoIndex.value !== null) document.body.style.overflow = previousOverflow
})

/**
 * 加载作品集详情：成功后上报作品集访问埋点；密码作品集未解锁时切到密码门，
 * 404 提示未公开/已下架，其余错误可重试。
 * @returns {Promise<void>}
 */
async function loadCollection() {
  loading.value = true
  errorMessage.value = ''
  retryable.value = false
  accessRequired.value = false
  try {
    const { data } = await publicApi.collection(route.params.collectionId)
    detail.value = data
    publicApi.trackVisit('COLLECTION', data.collection.id).catch(() => {})
  } catch (error) {
    if (error.response?.status === 401 && error.response?.data?.code === 'CONTENT_ACCESS_REQUIRED') {
      accessRequired.value = true
    } else {
      retryable.value = error.response?.status !== 404
      errorMessage.value = error.response?.status === 404
        ? '该作品集尚未公开或已经下架。'
        : '作品集暂时无法加载，请稍后再试。'
    }
  } finally {
    loading.value = false
  }
}

/**
 * 提交访问密码解锁密码作品集，成功后重新加载详情；限流与密码错误分别提示。
 * @param {string} password 用户输入的访问密码
 * @returns {Promise<void>}
 */
async function unlockCollection(password) {
  accessLoading.value = true
  accessError.value = ''
  try {
    await publicApi.collectionAccess(route.params.collectionId, password)
    await loadCollection()
  } catch (error) {
    accessError.value = error.response?.data?.code === 'CONTENT_ACCESS_RATE_LIMITED'
      ? '尝试次数过多，请稍后再试。'
      : '访问密码不正确。'
  } finally {
    accessLoading.value = false
  }
}

/**
 * 在大图预览中切换到指定下标的照片（越界时循环）。
 * @param {number} index 目标照片下标
 */
function showPhoto(index) {
  if (!photos.value.length) return
  openPreview((index + photos.value.length) % photos.value.length)
}

/**
 * 预览中切换到下一张照片。
 */
function showNextPhoto() {
  if (activePhotoIndex.value !== null) showPhoto(activePhotoIndex.value + 1)
}

/**
 * 预览中切换到上一张照片。
 */
function showPrevPhoto() {
  if (activePhotoIndex.value !== null) showPhoto(activePhotoIndex.value - 1)
}

/**
 * 预览键盘操作：Esc 关闭、左右键切图、Tab 在预览按钮间循环聚焦。
 * @param {KeyboardEvent} event 键盘事件
 */
function handleLightboxKeydown(event) {
  if (['Escape', 'ArrowRight', 'ArrowLeft'].includes(event.key)) event.preventDefault()
  if (event.key === 'Escape') closePreview()
  if (event.key === 'ArrowRight') showNextPhoto()
  if (event.key === 'ArrowLeft') showPrevPhoto()
  if (event.key === 'Tab') {
    const buttons = [...lightbox.value.querySelectorAll('button:not(:disabled)')]
    const first = buttons[0]
    const last = buttons[buttons.length - 1]
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault()
      last.focus()
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault()
      first.focus()
    }
  }
}

/**
 * 记录触摸起点，供滑动切图判断方向。
 * @param {TouchEvent} event 触摸事件
 */
function handleTouchStart(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  touchStartX = touch.clientX
  touchStartY = touch.clientY
}

/**
 * 触摸结束时按横向滑动距离与方向切换上一张/下一张（竖向滑动不触发）。
 * @param {TouchEvent} event 触摸事件
 */
function handleTouchEnd(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  const dx = touch.clientX - touchStartX
  const dy = touch.clientY - touchStartY
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(dy) * 1.5) {
    dx < 0 ? showNextPhoto() : showPrevPhoto()
  }
}

/**
 * 打开大图预览：记录触发元素与页面滚动状态、锁定背景滚动，首次打开时聚焦关闭按钮。
 * @param {number} index 要预览的照片下标
 * @returns {Promise<void>}
 */
async function openPreview(index) {
  const photo = photos.value[index]
  if (!photo) return
  const opening = activePhotoIndex.value === null
  if (opening) {
    previewTrigger = document.activeElement
    previousOverflow = document.body.style.overflow
  }
  activePhotoIndex.value = index
  activePhotoUrl.value = photo.originalUrl || photo.previewUrl || photo.thumbnailUrl
  photoLoading.value = true
  photoError.value = false
  photoAttempt.value = 0
  document.body.style.overflow = 'hidden'
  if (opening) {
    await nextTick()
    lightbox.value?.querySelector('.lightbox-close')?.focus({ preventScroll: true })
  }
}

/**
 * 关闭大图预览：恢复页面滚动，并把焦点还给打开预览的触发元素。
 * @returns {Promise<void>}
 */
async function closePreview() {
  activePhotoIndex.value = null
  activePhotoUrl.value = ''
  document.body.style.overflow = previousOverflow
  await nextTick()
  if (previewTrigger?.isConnected) previewTrigger.focus({ preventScroll: true })
}

/**
 * 大图加载失败后重试（重置加载状态并递增尝试计数触发重新加载）。
 */
function retryPhoto() {
  photoLoading.value = true
  photoError.value = false
  photoAttempt.value += 1
  lightbox.value?.querySelector('.lightbox-close')?.focus({ preventScroll: true })
}

/**
 * 大图加载失败回调：结束加载态并展示失败占位。
 */
function photoFailed() {
  photoLoading.value = false
  photoError.value = true
}
</script>

<template>
  <div class="site-shell collection-detail-page" :aria-busy="loading">
    <header class="site-header detail-header">
      <RouterLink class="brand" to="/" aria-label="糖诗美学首页">
        <BrandLogo />
      </RouterLink>
      <RouterLink class="detail-back-link" to="/">
        <ArrowLeft :size="17" />
        返回作品首页
      </RouterLink>
    </header>

    <main v-if="loading" class="detail-skeleton" role="status" aria-label="正在加载作品">
      <div class="detail-skeleton-hero"></div>
      <div class="work-grid work-skeleton-grid detail-skeleton-grid">
        <div v-for="index in 4" :key="index" class="work-skeleton">
          <div class="work-skeleton-image"></div>
          <div class="work-skeleton-line short"></div>
          <div class="work-skeleton-line"></div>
        </div>
      </div>
    </main>
    <main v-else-if="accessRequired" class="detail-state access-state">
      <ContentAccessGate
        :loading="accessLoading"
        :error-message="accessError"
        @submit="unlockCollection"
      />
    </main>
    <main v-else-if="errorMessage" class="detail-state">
      <h1>无法查看作品</h1>
      <p>{{ errorMessage }}</p>
      <button v-if="retryable" class="text-button state-retry" type="button" @click="loadCollection">重新加载作品</button>
      <RouterLink class="hero-link" to="/">返回首页</RouterLink>
    </main>
    <main v-else-if="collection">
      <section
        class="collection-hero"
        :class="{ 'long-title': longTitle || wrapsOnShortScreen }"
        :style="{
          '--cover-image': `url(${JSON.stringify(heroUrl || collection.coverPreviewUrl || collection.coverThumbnailUrl || collection.coverOriginalUrl || '')})`,
          '--cover-position': heroUrl ? 'center' : coverPosition(collection),
        }"
      >
        <img v-if="heroUrl" :key="heroUrl" hidden :src="heroUrl" alt="" @error="failedHero = $event.target.getAttribute('src')" />
        <span ref="titleProbe" class="title-probe" aria-hidden="true">{{ collection.title }}</span>
        <div class="hero-overlay"></div>
        <div class="collection-hero-content">
          <p>{{ collection.category?.name || '婚礼定制' }} · 糖诗美学</p>
          <h1>{{ collection.title }}</h1>
          <span v-if="detailMeta">{{ detailMeta }}</span>
        </div>
        <FavoriteButton :collection-id="collection.id" />
      </section>
      <section class="gallery-summary">
        <span>作品图集　{{ photos.length }}</span>
        <a href="#story">向下浏览　↓</a>
      </section>

      <section id="story" class="collection-intro">
        <div class="collection-description">
          <p class="section-kicker">About this story</p>
          <h2>关于这一卷</h2>
          <p v-if="collection.description">{{ collection.description }}</p>
          <div class="collection-favorite-row">
            <FavoriteButton :collection-id="collection.id" variant="inline" show-label />
            <span v-if="collection.favoriteCount > 0" class="collection-favorite-count">
              {{ collection.favoriteCount }} 人收藏
            </span>
          </div>
        </div>
        <dl>
          <div v-if="collection.eventDate || collection.locationText">
            <dt>日期地点</dt>
            <dd>{{ [collection.eventDate, collection.locationText].filter(Boolean).join(' · ') }}</dd>
          </div>
          <div v-if="creatorLabel">
            <dt>创作者</dt>
            <dd>{{ creatorLabel }}</dd>
          </div>
        </dl>
      </section>

      <section v-if="comparePairs.length" class="collection-compare" aria-label="妆前妆后对比">
        <div class="collection-gallery-heading">
          <p class="section-kicker">Before / After</p>
          <h2>妆前妆后</h2>
          <span>拖动滑杆对比</span>
        </div>
        <div class="compare-grid">
          <CompareSlider
            v-for="(pair, index) in comparePairs"
            :key="index"
            :before-url="pair.BEFORE.previewUrl || pair.BEFORE.originalUrl"
            :after-url="pair.AFTER.previewUrl || pair.AFTER.originalUrl"
            :alt="`${collection.title} 妆前妆后对比 ${index + 1}`"
            :line="detail?.afterLine || ''"
          />
        </div>
      </section>

      <div class="collection-gallery-heading">
        <p class="section-kicker">Selected frames</p>
        <h2>影像选帧</h2>
        <span>{{ String(photos.length).padStart(2, '0') }} 幅</span>
      </div>

      <section class="collection-gallery" aria-label="作品图片">
        <button
          v-for="(photo, index) in photos"
          :key="photo.id"
          type="button"
          @click="openPreview(index)"
        >
          <img
            :src="photo.previewUrl || photo.thumbnailUrl || photo.originalUrl"
            :alt="`${collection.title} 图片 ${index + 1}`"
            loading="lazy"
          />
        </button>
      </section>

      <section class="collection-end">
        <p>此卷至此，余韵未尽。</p>
        <RouterLink class="contact-link" to="/">回到作品首页 <ArrowLeft :size="16" /></RouterLink>
      </section>
    </main>

    <div v-if="activePhoto" ref="lightbox" class="image-lightbox" role="dialog" aria-modal="true" aria-label="图片预览" tabindex="-1" @click.self="closePreview" @keydown="handleLightboxKeydown" @touchstart.passive="handleTouchStart" @touchend.passive="handleTouchEnd">
      <button class="lightbox-close" type="button" aria-label="关闭预览" title="关闭预览" @click="closePreview">
        <X :size="22" />
      </button>
      <button v-if="photos.length > 1" class="lightbox-nav prev" type="button" aria-label="上一张" @click.stop="showPrevPhoto">
        <ChevronLeft :size="30" />
      </button>
      <img v-show="!photoLoading && !photoError" :key="`${activePhoto.id}-${photoAttempt}`" :src="activePhotoUrl" :alt="collection.title" @load="photoLoading = false" @error="photoFailed" />
      <div v-if="photoLoading || photoError" class="lightbox-feedback" role="status">
        <p>{{ photoError ? '图片暂时无法加载，请重试。' : '正在加载高清图片…' }}</p>
        <button v-if="photoError" class="text-button" type="button" @click="retryPhoto">重新加载图片</button>
      </div>
      <button v-if="photos.length > 1" class="lightbox-nav next" type="button" aria-label="下一张" @click.stop="showNextPhoto">
        <ChevronRight :size="30" />
      </button>
      <span>{{ activePhotoIndex + 1 }} / {{ photos.length }}</span>
    </div>
  </div>
</template>

<style scoped>
.collection-hero {
  background-image: var(--cover-image);
  background-position: var(--cover-position);
  aspect-ratio: 2.1;
  min-height: min-content;
  padding: 4% 5%;
  gap: 20px;
  justify-content: space-between;
}
.collection-hero .hero-overlay {
  background: linear-gradient(to top, rgba(10, 20, 14, .82), transparent 53%),
              linear-gradient(45deg, rgba(10, 20, 14, .45), transparent 58%);
}
.collection-hero-content { min-width: 0; overflow-wrap: anywhere; }
.collection-hero-content h1 { font-size: clamp(36px, 4.6vw, 72px); }
.collection-hero-content p, .collection-hero-content span { color: var(--white); font-size: 15px; }
.collection-hero .favorite-button { position: relative; inset: auto; flex: none; width: 48px; height: 48px; }
.collection-hero :deep(.favorite-button svg) { width: 24px; height: 24px; }
.gallery-summary { display: flex; justify-content: space-between; padding: 20px 5%; color: var(--pine); font-size: 14px; }
.title-probe { display: none; }
@media (max-width: 760px) and (max-height: 640px) {
  .title-probe {
    display: block;
    position: absolute;
    visibility: hidden;
    width: calc(90% - 68px);
    font: 500 36px/1.2 var(--serif);
    overflow-wrap: anywhere;
  }
}
@media (max-width: 760px) {
  .collection-hero { aspect-ratio: auto; min-height: 68vh; padding-block: 36px; }
  .collection-hero.long-title {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: 68vh auto;
    gap: 0;
    padding: 0;
    background: var(--paper);
    color: var(--ink);
  }
  .long-title .hero-overlay {
    position: relative;
    height: 100%;
    grid-area: 1 / 1;
    background: var(--cover-image) var(--cover-position) / cover;
  }
  .long-title .favorite-button {
    grid-area: 1 / 1;
    justify-self: end;
    margin: 0 5vw 36px 0;
  }
  .long-title .collection-hero-content { grid-area: 2 / 1; padding: 24px 5% 8px; }
  .long-title .collection-hero-content h1 { font-size: 28px; }
  .long-title .collection-hero-content p, .long-title .collection-hero-content span { color: var(--ink-soft); }
  .long-title .collection-hero-content p { margin-bottom: 10px; }
  .long-title .collection-hero-content span { margin-top: 12px; }
}
</style>
