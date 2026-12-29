<script setup>
import { coverPosition } from '../coverPosition'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowDown,
  ArrowUpRight,
  ArrowRight,
  Menu,
  Pause,
  Play,
  Search,
  Star,
  X,
} from '@lucide/vue'
import { publicApi } from '../api/public'
import brandMark from '../assets/brand/mark-dark.svg'
import BrandLogo from '../components/BrandLogo.vue'
import FavoriteButton from '../components/FavoriteButton.vue'
import { useCustomerFavoritesStore } from '../stores/customerFavorites'

const menuOpen = ref(false)
const searchOpen = ref(false)
const searchTrigger = ref(null)
const menuTrigger = ref(null)
const searchInput = ref(null)
const serviceOnline = ref(null)
const loading = ref(true)
const loadError = ref('')
const categories = ref([])
const categoriesError = ref(false)
const collections = ref([])
const feedback = ref([])
const about = ref({ summary: '', offerings: [] })
const solarTerm = ref(null)
const currentWorkIndex = ref(0)
const keyword = ref('')
const appliedKeyword = ref('')
const selectedCategoryId = ref(null)
const numberLabel = (value) => String(value).padStart(2, '0')

// Sample only a tiny thumbnail. Cross-origin media may disallow canvas reads.
function measureCover(event) {
  const image = event.currentTarget
  const slide = image.parentElement
  slide.style.setProperty('--backdrop', `url(${JSON.stringify(image.src)})`)
  slide.toggleAttribute('data-portrait', image.naturalWidth < image.naturalHeight * 1.12)
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 8
  try {
    const ctx = canvas.getContext('2d')
    ctx.drawImage(image, 0, 0, 8, 8)
    const pixels = ctx.getImageData(0, 5, 8, 3).data
    let brightness = 0
    for (let i = 0; i < pixels.length; i += 4) {
      brightness += (pixels[i] * .21 + pixels[i + 1] * .72 + pixels[i + 2] * .07) / (pixels.length / 4)
    }
    slide.style.setProperty('--shade', Math.min(.8, .44 + brightness / 540))
  } catch {
    slide.style.removeProperty('--shade')
  }
}

function discardSlide(slide) {
  const index = workSlides.value.indexOf(slide)
  if (index < 0) return
  if (index < currentWorkIndex.value) currentWorkIndex.value--
  workSlides.value.splice(index, 1)
}

let workTimer = null
let touchStartX = 0
let touchStartY = 0
const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
const workPaused = ref(Boolean(reduceMotion))
const workSlides = ref([])
const activeSlide = computed(() => workSlides.value[currentWorkIndex.value] || null)
const isFilteringWorks = computed(() =>
  Boolean(appliedKeyword.value) || selectedCategoryId.value !== null,
)
const resultTitle = computed(() => {
  if (appliedKeyword.value) return `“${appliedKeyword.value}”的作品`
  const category = categories.value.find((item) => item.id === selectedCategoryId.value)
  return category?.name || '精选作品'
})

onMounted(async () => {
  document.addEventListener('keydown', handlePageKeydown)
  publicApi.trackVisit('SITE').catch(() => {})
  useCustomerFavoritesStore().refresh()
  await Promise.all([loadStatus(), loadCategories(), loadHomepage(), loadSolarTerm()])
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', handlePageKeydown)
  stopWorkRotation()
})

/**
 * 展开/收起顶部搜索框，展开时关闭菜单并聚焦搜索输入框。
 * @returns {Promise<void>}
 */
async function loadSolarTerm() {
  try {
    const { data } = await publicApi.solarTerm()
    solarTerm.value = data
  } catch {
    solarTerm.value = null
  }
}

async function toggleSearch() {
  searchOpen.value = !searchOpen.value
  menuOpen.value = false
  if (searchOpen.value) {
    await nextTick()
    searchInput.value?.focus()
  }
}

/**
 * 展开/收起移动端菜单，同时收起搜索框。
 */
function toggleMenu() {
  menuOpen.value = !menuOpen.value
  searchOpen.value = false
}

/**
 * 页面级 Esc 处理：依次关闭搜索框或菜单，并把焦点还给触发按钮。
 * @param {KeyboardEvent} event 键盘事件
 */
function handlePageKeydown(event) {
  if (event.key !== 'Escape') return
  if (searchOpen.value) {
    searchOpen.value = false
    searchTrigger.value?.focus()
  } else if (menuOpen.value) {
    menuOpen.value = false
    menuTrigger.value?.focus()
  }
}

watch(
  () => workSlides.value.length,
  (slideCount) => {
    if (currentWorkIndex.value >= slideCount) currentWorkIndex.value = 0
    startWorkRotation()
  },
)

/**
 * 查询官网服务状态并更新在线标记，失败按离线处理。
 * @returns {Promise<void>}
 */
async function loadStatus() {
  try {
    const response = await publicApi.status()
    serviceOnline.value = response.data?.status === 'UP'
  } catch {
    serviceOnline.value = false
  }
}

/**
 * 加载作品分类列表，失败时清空并标记分类加载异常。
 * @returns {Promise<void>}
 */
async function loadCategories() {
  try {
    const { data } = await publicApi.categories()
    categories.value = data
    categoriesError.value = false
  } catch {
    categories.value = []
    categoriesError.value = true
  }
}

/**
 * 加载首页聚合数据（作品、评价、轮播、关于文案）并启动轮播，失败时展示加载错误。
 * @returns {Promise<void>}
 */
async function loadHomepage() {
  loading.value = true
  loadError.value = ''
  try {
    const { data } = await publicApi.home()
    collections.value = data.collections || []
    feedback.value = data.feedback || []
    workSlides.value = (data.carousel || []).slice(0, 5)
      .map(slide => ({ ...slide, src: slide.previewUrl || slide.thumbnailUrl || slide.originalUrl, ready: false }))
      .filter(slide => slide.src)
    about.value = {
      summary: data.about?.summary || '',
      offerings: Array.isArray(data.about?.offerings) ? data.about.offerings : [],
    }
    startWorkRotation()
  } catch {
    collections.value = []
    feedback.value = []
    workSlides.value = []
    loadError.value = '首页内容暂时无法加载，请稍后再试。'
  } finally {
    loading.value = false
  }
}

/**
 * 启动首页作品轮播定时器（7.6 秒一张）：暂停或不足两张时不启动。
 */
function startWorkRotation() {
  stopWorkRotation()
  if (workPaused.value || workSlides.value.length < 2) return
  workTimer = window.setInterval(() => {
    const next = (currentWorkIndex.value + 1) % workSlides.value.length
    if (workSlides.value[next].ready) currentWorkIndex.value = next
  }, 7600)
}

/**
 * 停止作品轮播定时器。
 */
function stopWorkRotation() {
  if (workTimer !== null) {
    window.clearInterval(workTimer)
    workTimer = null
  }
}

/**
 * 切换轮播播放/暂停，并按新状态重设定时器。
 */
function toggleWorkRotation() {
  workPaused.value = !workPaused.value
  startWorkRotation()
}

/**
 * 切换到指定轮播下标（越界循环）并重置轮播计时。
 * @param {number} index 目标轮播下标
 */
function showWorkSlide(index) {
  if (!workSlides.value.length) return
  const next = (index + workSlides.value.length) % workSlides.value.length
  if (!workSlides.value[next].ready) return
  currentWorkIndex.value = next
  startWorkRotation()
}

/**
 * 记录轮播区触摸起点，供滑动切换判断方向。
 * @param {TouchEvent} event 触摸事件
 */
function handleTouchStart(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  touchStartX = touch.clientX
  touchStartY = touch.clientY
}

/**
 * 轮播区触摸结束时按横向滑动方向切换上一张/下一张。
 * @param {TouchEvent} event 触摸事件
 */
function handleTouchEnd(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  const dx = touch.clientX - touchStartX
  const dy = touch.clientY - touchStartY
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(dy) * 1.5) {
    showWorkSlide(currentWorkIndex.value + (dx < 0 ? 1 : -1))
  }
}

/**
 * 按当前关键词/分类加载作品列表（首页筛选结果），失败时展示加载错误。
 * @returns {Promise<void>}
 */
async function loadCollections() {
  loading.value = true
  loadError.value = ''
  try {
    const { data } = await publicApi.collections({
      page: 0,
      size: 12,
      keyword: appliedKeyword.value || undefined,
      categoryId: selectedCategoryId.value || undefined,
    })
    collections.value = data.content
  } catch {
    collections.value = []
    loadError.value = '作品暂时无法加载，请稍后再试。'
  } finally {
    loading.value = false
  }
}

/**
 * 执行关键词搜索：清空分类筛选、加载结果并滚动到作品区；空关键词等同清除筛选。
 * @returns {Promise<void>}
 */
async function searchCollections() {
  if (loading.value) return
  searchOpen.value = false
  selectedCategoryId.value = null
  if (!keyword.value.trim()) {
    await clearFilters()
    return
  }
  appliedKeyword.value = keyword.value.trim()
  await loadCollections()
  await nextTick()
  document.querySelector('#works')?.scrollIntoView({ behavior: 'smooth' })
}

/**
 * 从服务项目入口按分类筛选作品并滚动到作品区。
 * @param {number|string} categoryId 分类 id
 * @returns {Promise<void>}
 */
async function openOffering(categoryId) {
  await selectCategory(categoryId)
  await nextTick()
  document.querySelector('#works')?.scrollIntoView({ behavior: 'smooth' })
}

/**
 * 切换分类筛选：清空关键词，选「全部」时回首页数据、选具体分类时查该类作品。
 * @param {number|string|null} categoryId 分类 id，null 表示全部
 * @returns {Promise<void>}
 */
async function selectCategory(categoryId) {
  if (loading.value) return
  keyword.value = ''
  appliedKeyword.value = ''
  selectedCategoryId.value = categoryId
  if (selectedCategoryId.value === null) await loadHomepage()
  else await loadCollections()
}

/**
 * 清除关键词与分类筛选并恢复首页默认数据。
 * @returns {Promise<void>}
 */
async function clearFilters() {
  if (loading.value) return
  keyword.value = ''
  appliedKeyword.value = ''
  selectedCategoryId.value = null
  await loadHomepage()
}

/**
 * 把作品日期格式化为中文长日期（年月日），空值返回空串。
 * @param {*} value 日期字符串
 * @returns {string} 格式化后的日期
 */
function formatDate(value) {
  if (!value) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  }).format(new Date(`${value}T00:00:00`))
}
</script>

<template>
  <div class="site-shell home-page" :aria-busy="loading">
    <header class="site-header">
      <RouterLink class="brand" to="/" aria-label="糖诗美学首页">
        <span>糖诗美学</span><small>TANGSHI</small>
      </RouterLink>

      <nav id="site-navigation" :class="['site-nav', { 'is-open': menuOpen }]" aria-label="主导航">
        <a href="#works" @click="menuOpen = false">项目</a>
        <a href="#portfolio" @click="menuOpen = false">作品</a>
        <a href="#story" @click="menuOpen = false">关于糖诗</a>
        <RouterLink :to="{ name: 'reviews' }" @click="menuOpen = false">客户评价</RouterLink>
      </nav>

      <div class="header-actions">
        <RouterLink class="customer-link" :to="{ name: 'customer-feedback' }">
          客户中心 <ArrowRight :size="22" :stroke-width="1" />
        </RouterLink>
        <button
          ref="searchTrigger"
          class="icon-button"
          type="button"
          aria-label="搜索作品"
          :aria-expanded="searchOpen"
          aria-controls="site-search-panel"
          @click="toggleSearch"
        >
          <Search v-if="!searchOpen" :size="18" />
          <X v-else :size="18" />
        </button>
        <button
          ref="menuTrigger"
          class="icon-button menu-button"
          type="button"
          :aria-label="menuOpen ? '关闭导航' : '打开导航'"
          :aria-expanded="menuOpen"
          aria-controls="site-navigation"
          @click="toggleMenu"
        >
          <X v-if="menuOpen" :size="19" />
          <Menu v-else :size="19" />
        </button>
      </div>
    </header>

    <form v-if="searchOpen" id="site-search-panel" class="search-bar" role="search" @submit.prevent="searchCollections">
      <label for="site-search">在作品中寻找</label>
      <div class="search-input-row">
        <input id="site-search" ref="searchInput" v-model="keyword" type="search" placeholder="活动、地点、分类或风格" />
        <button v-if="keyword" class="search-clear" type="button" aria-label="清除搜索" title="清除" @click="keyword = ''"><X :size="16" /></button>
        <button type="submit" aria-label="提交搜索" title="搜索" :disabled="loading"><Search :size="18" /></button>
      </div>
    </form>

    <main>
      <section
        class="hero-section"
        aria-label="精选作品"
        @touchstart.passive="handleTouchStart"
        @touchend.passive="handleTouchEnd"
      >
        <div class="hero-media" aria-hidden="true">
          <div
            v-for="(slide, index) in workSlides"
            :key="slide.photoId ?? slide.src"
            :class="['hero-slide', { active: slide.ready && index === currentWorkIndex }]"
          >
            <img
              :src="slide.src"
              :fetchpriority="index === 0 ? 'high' : 'auto'"
              :style="{ objectPosition: `${slide.focalX ?? 50}% ${slide.focalY ?? 50}%` }"
              alt=""
              @load="measureCover($event); slide.ready = true"
              @error="discardSlide(slide)"
            />
          </div>
        </div>
        <div class="cover-intro">
          <h1>重要场合，找糖诗</h1>
          <p>糖诗一站式变美空间</p>
          <a class="explore" href="#works">
            <span><ArrowDown :stroke-width="1" /></span>
            探索项目<sup v-if="categories.length">{{ categories.length }}</sup>
          </a>
        </div>
        <div v-if="activeSlide?.ready && workSlides.length > 1" class="slide-picker">
          <button
            v-for="(slide, index) in workSlides"
            :key="slide.photoId ?? slide.src"
            type="button"
            :aria-label="`第 ${index + 1} 张 · ${slide.collectionTitle}`"
            :aria-pressed="index === currentWorkIndex"
            @click="showWorkSlide(index)"
          ></button>
        </div>
        <div v-if="activeSlide?.ready" class="hero-controls">
          <span>{{ numberLabel(currentWorkIndex + 1) }} / {{ numberLabel(workSlides.length) }}</span>
          <div class="progress-track" aria-hidden="true">
            <div :style="{ width: (currentWorkIndex + 1) / workSlides.length * 100 + '%' }"></div>
          </div>
          <RouterLink
            class="hero-caption"
            :to="{ name: 'collection-detail', params: { collectionId: activeSlide.collectionId } }"
            :title="[activeSlide.locationText, formatDate(activeSlide.eventDate)].filter(Boolean).join(' · ')"
          >
            <span>{{ activeSlide.collectionTitle }}</span><ArrowUpRight :size="16" />
          </RouterLink>
          <button
            v-if="workSlides.length > 1"
            type="button"
            :aria-label="workPaused ? '继续轮播' : '暂停轮播'"
            @click="toggleWorkRotation"
          >
            <Play v-if="workPaused" :size="18" fill="currentColor" />
            <Pause v-else :size="18" fill="currentColor" />
          </button>
        </div>
      </section>

      <section id="works" class="content-section featured-section">
        <div class="section-heading">
          <div>
            <h2 id="works-title" tabindex="-1">{{ resultTitle }}</h2>
            <p class="section-kicker">Selected Works</p>
          </div>
          <div v-if="isFilteringWorks" class="works-filter-state">
            <span v-if="!loading" class="works-result-count">共 {{ collections.length }} 件作品</span>
            <button class="text-button" type="button" :disabled="loading" @click="clearFilters">回到近作</button>
          </div>
          <p v-else-if="solarTerm?.line">{{ solarTerm.name }} · {{ solarTerm.line }}</p>
        </div>

        <div v-if="categories.length" id="categories" class="work-filters" role="group" aria-label="作品分类">
          <button type="button" :aria-pressed="!isFilteringWorks" :disabled="loading" @click="clearFilters">
            全部作品
          </button>
          <button
            v-for="category in categories"
            :key="category.id"
            type="button"
            :aria-pressed="selectedCategoryId === category.id"
            :disabled="loading"
            @click="selectCategory(category.id)"
          >{{ category.name }}</button>
        </div>

        <div id="portfolio" aria-labelledby="works-title" role="region">
          <div v-if="loading" class="work-grid work-skeleton-grid" role="status" aria-label="正在加载作品">
            <div v-for="index in 6" :key="index" class="work-skeleton">
              <div class="work-skeleton-image"></div>
              <div class="work-skeleton-line short"></div>
              <div class="work-skeleton-line"></div>
            </div>
          </div>
          <div v-else-if="loadError" class="public-error" role="alert">
            <p>{{ loadError }}</p>
            <button class="text-button" type="button" @click="isFilteringWorks ? loadCollections() : loadHomepage()">重新加载作品</button>
          </div>
          <div v-else-if="collections.length" class="work-grid">
            <RouterLink
              v-for="(work, index) in collections"
              :key="work.id"
              :to="{ name: 'collection-detail', params: { collectionId: work.id } }"
              class="work-item"
            >
              <div class="work-image-wrap">
                <img
                  v-if="work.coverPreviewUrl || work.coverThumbnailUrl || work.coverOriginalUrl"
                  :src="work.coverPreviewUrl || work.coverThumbnailUrl || work.coverOriginalUrl"
                  :style="{ objectPosition: coverPosition(work) }"
                  :alt="work.title"
                  loading="lazy"
                />
                <span v-if="work.hasCompare" class="compare-tag">妆前妆后对比</span>
                <FavoriteButton :collection-id="work.id" variant="overlay" />
              </div>
              <div class="work-meta">
                <div>
                  <p>{{ work.category?.name || '作品集' }}</p>
                  <h3>{{ work.title }}</h3>
                </div>
                <span>{{ String(index + 1).padStart(2, '0') }}<ArrowUpRight :size="21" /></span>
              </div>
            </RouterLink>
          </div>
          <div v-else class="public-empty" role="status">
            <h3>{{ isFilteringWorks ? '暂未找到相关案例' : '暂无已发布作品' }}</h3>
            <p>作品还在整理。</p>
          </div>
        </div>
      </section>

      <section v-if="feedback.length" id="voices" class="homepage-feedback-section" aria-labelledby="voices-heading">
        <div class="section-heading">
          <div>
            <p class="section-kicker">客户评价</p>
            <h2 id="voices-heading">她们的来信</h2>
          </div>
          <RouterLink v-if="feedback.length" class="text-link" :to="{ name: 'reviews' }">
            读更多来信
            <ArrowUpRight :size="17" />
          </RouterLink>
        </div>
        <div v-if="feedback.length" :class="['public-feedback-list', { 'is-single': feedback.length === 1, 'is-pair': feedback.length === 2 }]">
          <blockquote v-for="(item, index) in feedback" :key="item.id" class="public-feedback-item">
            <span class="feedback-index">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="public-feedback-rating" :aria-label="`${item.rating} 星`">
              <Star v-for="rating in 5" :key="rating" :size="14" :class="{ filled: rating <= item.rating }" />
            </div>
            <p>“{{ item.content }}”</p>
            <footer>
              <strong>{{ item.customerDisplayName }}</strong>
              <span>{{ item.collectionTitle }} · {{ item.creatorDisplayName }}</span>
            </footer>
            <div v-if="item.reply" class="public-feedback-reply">
              <span>创作者回复</span>
              <p>{{ item.reply.content }}</p>
            </div>
          </blockquote>
        </div>
      </section>

      <section id="story" class="brand-story-section" aria-labelledby="story-heading">
        <div class="brand-story-heading">
          <div class="brand-story-label">
            <img class="brand-story-mark" :src="brandMark" alt="" />
            <p class="section-kicker">关于糖诗</p>
          </div>
          <h2 id="story-heading">从周口出发，<br />陪你探索形象、<wbr />生活与成长。</h2>
        </div>
        <div class="brand-story-copy">
          <p v-if="about.summary">{{ about.summary }}</p>
        </div>
        <ul v-if="about.offerings.length" class="brand-offerings">
          <li v-for="item in about.offerings" :key="item.id">
            <button type="button" @click="openOffering(item.id)">{{ item.name }}</button>
          </li>
        </ul>
      </section>

    </main>

    <footer class="site-footer">
      <BrandLogo />
      <p>重要场合 找糖诗</p>
      <nav class="site-footer-nav" aria-label="页脚导航">
        <a href="#works">作品集</a>
        <a href="#story">关于糖诗</a>
        <RouterLink :to="{ name: 'reviews' }">客户评价</RouterLink>
        <RouterLink :to="{ name: 'customer-feedback' }">客户中心</RouterLink>
      </nav>
      <span>© 2026 糖诗美学</span>
      <a class="site-icp" href="https://beian.miit.gov.cn/" target="_blank" rel="noopener">京ICP备2026046322号</a>
      <span class="service-status">
        <i :class="{ online: serviceOnline === true, pending: serviceOnline === null }"></i>
        {{ serviceOnline === null ? '正在确认' : (serviceOnline ? '服务在线' : '服务维护中') }}
      </span>
    </footer>
  </div>
</template>

<style scoped>
.home-page {
  --paper: #fff;
  --white: #fff;
  --paper-deep: #f4f5f6;
  --ink: #202631;
  --ink-soft: #454d59;
  --muted: #646c76;
  --line: #dadde0;
  --pine: #2c4055;
  --pine-deep: #172332;
  --cinnabar: #384f64;
  background: var(--paper);
  color: var(--ink);
}

.site-header {
  position: absolute;
  inset: 0 0 auto;
  display: flex;
  justify-content: space-between;
  padding-inline: 3.5vw;
  height: clamp(78px, 7vw, 118px);
  background: transparent;
  border: none;
  font: clamp(15px, 1.1vw, 18px) var(--serif);
  letter-spacing: .13em;
}

.site-header, .hero-section {
  color: white;
  text-shadow: 0 1px 8px #0006;
}

.brand {
  display: grid;
  font: clamp(24px, 2vw, 34px)/1.3 var(--serif);
  letter-spacing: .27em;
}

.brand small {
  font: .38em/1.6 Georgia, serif;
  letter-spacing: 1.26em;
}

.header-actions, .site-nav {
  font: inherit;
  gap: 3vw;
}

.site-nav {
  margin-left: auto;
  margin-right: 3vw;
}

.site-nav a::after {
  background: currentColor;
}

.customer-link, .hero-caption, .explore {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.header-actions .icon-button {
  color: white;
  border: none;
  background: transparent;
}

.header-actions .icon-button:hover, .hero-section button:hover {
  background: #ffffff25;
}

.search-bar {
  top: clamp(78px, 7vw, 118px);
}

.hero-section {
  position: relative;
  isolation: isolate;
  height: 100vh;
  height: 100svh;
  min-height: 510px;
  background: #182331;
  overflow: hidden;
  font-family: var(--serif);
}

.hero-media {
  z-index: -1;
}

.hero-slide {
  --shade: .64;
  overflow: hidden;
}

.hero-slide img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.hero-slide::after {
  content: "";
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, #0009, transparent 20%, transparent 56%, rgb(0 0 0 / var(--shade)) 87%, #000b),
    linear-gradient(90deg, transparent 91%, #0004);
}

.cover-intro {
  position: absolute;
  inset: auto 3.5% max(12%, 94px);
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: 10px 24px;
}

.cover-intro h1 {
  font: 400 clamp(32px, 3vw, 52px)/1.3 var(--serif);
  letter-spacing: .07em;
  margin: 0;
}

.cover-intro p {
  font-size: clamp(15px, 1.15vw, 19px);
  letter-spacing: .25em;
  margin: 0;
}

.explore {
  grid-area: 1 / 2 / 3 / 3;
  font-size: clamp(16px, 1.2vw, 20px);
  letter-spacing: .1em;
  min-height: 44px;
}

.explore span {
  border: 1px solid;
  border-radius: 50%;
  width: 1.8em;
  height: 1.8em;
  min-width: 44px;
  min-height: 44px;
  display: grid;
  place-items: center;
}

.explore:hover span {
  background: #fff;
  color: var(--ink);
}

.explore sup {
  font: .62em Georgia, serif;
  align-self: flex-start;
  margin: 4px 0 0 -8px;
}

.slide-picker {
  position: absolute;
  right: 2.5%;
  top: 40%;
  transform: translateY(-50%);
  display: grid;
  justify-items: center;
}

.hero-section button {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border: 0;
  background: transparent;
  cursor: pointer;
  border-radius: 50%;
}

.slide-picker button {
  height: clamp(30px, 3.4svh, 44px);
}

.slide-picker button::before {
  content: "";
  width: 10px;
  height: 10px;
  border-radius: 50%;
  border: 1px solid;
  box-shadow: 0 0 4px #0004;
}

.slide-picker button[aria-pressed=true]::before {
  background: currentColor;
}

.hero-controls {
  position: absolute;
  inset: auto 3.5% 4.5%;
  display: flex;
  align-items: center;
  gap: 2.4vw;
  font: clamp(16px, 1.3vw, 24px) Georgia, serif;
}

.progress-track {
  height: 1px;
  flex: 1;
  background: #fffb;
}

.progress-track div {
  height: 4px;
  transform: translateY(-1.5px);
  background: white;
}

.hero-caption {
  font: 15px var(--serif);
  max-width: 24vw;
}

.hero-caption span {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.hero-caption svg {
  flex: none;
}

.hero-caption:hover, .customer-link:hover {
  text-decoration: underline;
  text-underline-offset: 6px;
}

.section-kicker {
  letter-spacing: .15em;
  font-size: 12px;
}
.section-heading h2, .brand-story-heading h2 {
  margin-top: 8px;
  line-height: 1.35;
}
.brand-story-copy p { white-space: pre-line; overflow-wrap: anywhere; }
.work-meta > div { min-width: 0; }
.work-meta p, .work-meta span { font-size: 12px; overflow-wrap: anywhere; }
.work-meta h3 { margin-top: 5px; }

@media (min-width: 761px) and (min-aspect-ratio: 1/1) {
  [data-portrait] img {
    margin-left: auto;
    width: min(55%, 90svh);
    mask-image: linear-gradient(to right, transparent, black 30%);
  }

  [data-portrait]::before {
    content: "";
    position: absolute;
    inset: -10%;
    background: var(--backdrop) center / cover;
    filter: blur(36px);
  }
}

@media (max-width: 1100px) {
  .site-nav {
    top: 100%;
    margin: 0;
    color: var(--ink);
    text-shadow: none;
    gap: 0;
  }
}

@media (max-aspect-ratio: 1/1), (max-width: 760px) {
  .cover-intro {
    inset: auto 5% calc(max(3%, env(safe-area-inset-bottom)) + 64px);
  }

  .slide-picker {
    top: 48%;
    right: 1%;
    font-size: 16px;
  }

  .slide-picker button {
    height: 38px;
  }

  .hero-controls {
    inset: auto 5% max(3%, env(safe-area-inset-bottom));
    gap: 12px;
  }

  .hero-caption {
    max-width: 34vw;
    gap: 4px;
    font-size: 13px;
  }
}

@media (max-width: 760px) {
  .home-page { --mobile-gutter: clamp(16px, 5vw, 28px); }
  .home-page :is(.content-section, .homepage-feedback-section, .brand-story-section, .site-footer) {
    padding-inline: var(--mobile-gutter);
  }
  .home-page .brand-story-section { padding-block: 36px; gap: 20px; }
  .brand-story-heading h2 { font-size: clamp(22px, 6vw, 28px); text-wrap: balance; }
  .home-page .section-heading { gap: 6px; margin-bottom: 14px; }
  .section-heading > p { margin: 0; line-height: 1.6; }
  .section-heading h2 { font-size: 30px; }
  .home-page .work-filters {
    display: grid;
    grid-template-columns: repeat(3, auto);
    gap: 0 12px;
    padding-bottom: 10px;
    margin-bottom: 20px;
  }
  .work-filters button { justify-self: start; text-align: left; text-wrap: balance; line-height: 1.5; }
  .home-page .works-filter-state { margin-left: 0; }
  .site-footer-nav { grid-column: 1 / -1; gap: 12px 20px; }
  .site-footer { gap: 14px; }
  .cover-intro {
    grid-template-columns: 1fr;
    justify-items: start;
    gap: 6px;
  }

  .cover-intro h1 {
    font-size: clamp(26px, 7.2vw, 34px);
  }

  .cover-intro p {
    font-size: 14px;
  }

  .explore {
    grid-area: auto;
    margin-top: 6px;
    font-size: 15px;
  }

  .explore span {
    min-width: 32px;
    min-height: 32px;
  }

  .site-header {
    height: 68px;
    padding-inline: var(--mobile-gutter);
  }

  .brand {
    font-size: 20px;
  }

  .header-actions {
    gap: 2px;
    font-size: 14px;
    letter-spacing: 0;
  }

  .customer-link svg {
    display: none;
  }

  .search-bar {
    top: 68px;
  }
}

.work-filters {
  gap: 4px 24px;
}

.work-filters button {
  border: none;
  border-bottom: 1px solid transparent;
  border-radius: 0;
  padding-inline: 0;
  font-size: 14px;
  background: transparent;
  color: var(--ink-soft);
}

.work-filters button:is(:hover, [aria-pressed="true"]) {
  color: var(--ink);
  border-color: currentColor;
}

@media (max-width: 360px) {
  .work-filters button { font-size: 13px; }
}
@media (prefers-reduced-motion: reduce) {
  .hero-slide {
    transition: none;
  }
}

/* 首页其余区块沿用原有配色。 */
.featured-section {
  --pine: #254b39;
  --ink: #1c211d;
  --muted: #64665d;
  --cinnabar: #8b302b;
  background: #f3f0e7;
  color: var(--ink);
}
.featured-section .work-item:hover .work-image-wrap img { transform: none; }
.featured-section .compare-tag { max-width: calc(100% - 72px); }
.featured-section .section-kicker { margin: 14px 0 0; letter-spacing: .24em; color: var(--muted); }
.work-item .favorite-button { top: auto; bottom: 12px; width: 40px; height: 40px; }
.work-meta > span { display: grid; justify-items: end; gap: 7px; }
.work-meta svg { color: var(--pine); }
@media (min-width: 761px) {
  .featured-section {
    display: grid;
    grid-template-columns: minmax(150px, 19%) minmax(0, 1fr);
    grid-template-rows: auto 1fr;
    column-gap: 24px;
  }
  #portfolio { grid-area: 1 / 2 / 3 / 3; }
  .featured-section .section-heading, .featured-section .works-filter-state {
    display: grid;
    gap: 14px;
    margin-left: 0;
    overflow-wrap: anywhere;
  }
  .featured-section h2 { font-size: clamp(30px, 3vw, 46px); color: var(--pine); }
  .featured-section .work-filters { display: grid; align-content: start; justify-items: start; border: 0; }
  .work-filters::before { content: ""; width: 42px; border-top: 1px solid var(--pine); margin-bottom: 15px; }
  .work-filters button[aria-pressed="true"] { color: var(--pine); font-weight: 600; border: 0; }
  .work-filters button[aria-pressed="true"]::after { content: "→"; margin-left: 16px; }
}
</style>
