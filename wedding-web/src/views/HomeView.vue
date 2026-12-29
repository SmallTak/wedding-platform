<script setup>
import { coverPosition } from '../coverPosition'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowDown,
  ArrowUpRight,
  ArrowLeft,
  ArrowRight,
  Menu,
  Pause,
  Play,
  Search,
  X,
} from '@lucide/vue'
import { publicApi } from '../api/public'
import brandMark from '../assets/brand/mark-dark.svg'
import storyWatercolor from '../assets/brand/story-watercolor.png'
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
const featuredQuote = ref('')
const aboutSummary = ref('')
const solarTermCaption = ref('')
const currentWorkIndex = ref(0)
const keyword = ref('')
const appliedKeyword = ref('')
const selectedCategoryId = ref(null)
const numberLabel = (value) => String(value).padStart(2, '0')

function discardSlide(slide) {
  const index = workSlides.value.indexOf(slide)
  if (index < 0) return
  if (index < currentWorkIndex.value) currentWorkIndex.value--
  workSlides.value.splice(index, 1)
}

let workTimer = null
let touchStartX = 0
let touchStartY = 0
const motionPreference = window.matchMedia('(prefers-reduced-motion: reduce)')
const reduceMotion = ref(motionPreference.matches)
const workPaused = ref(false)
const heroFocused = ref(false)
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
  motionPreference.addEventListener('change', updateMotionPreference)
  document.addEventListener('keydown', handlePageKeydown)
  publicApi.trackVisit('SITE').catch(() => {})
  useCustomerFavoritesStore().refresh()
  await Promise.all([loadStatus(), loadCategories(), loadHomepage(), loadSolarTerm()])
})
onBeforeUnmount(() => {
  motionPreference.removeEventListener('change', updateMotionPreference)
  document.removeEventListener('keydown', handlePageKeydown)
  stopWorkRotation()
})

async function loadSolarTerm() {
  try {
    const { data } = await publicApi.solarTerm()
    const line = data?.line?.trim()
    const name = data?.name?.trim()
    solarTermCaption.value = line ? [name, line].filter(Boolean).join(' · ') : ''
  } catch {
    solarTermCaption.value = ''
  }
}

/**
 * 展开/收起顶部搜索框，展开时关闭菜单并聚焦搜索输入框。
 * @returns {Promise<void>}
 */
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
    featuredQuote.value = data.feedback?.find(item => item.content?.trim())?.content || ''
    const previousSlides = workSlides.value
    workSlides.value = (data.carousel || []).slice(0, 5).flatMap(slide => {
      const src = slide.previewUrl || slide.thumbnailUrl || slide.originalUrl
      if (!src) return []
      const ready = previousSlides.some(previous => previous.ready && previous.photoId === slide.photoId && previous.src === src)
      return [{ ...slide, src, ready }]
    })
    aboutSummary.value = data.about?.summary || ''
    startWorkRotation()
  } catch {
    collections.value = []
    featuredQuote.value = ''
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
  if (reduceMotion.value || workPaused.value || heroFocused.value || workSlides.value.length < 2) return
  workTimer = window.setInterval(() => {
    const next = (currentWorkIndex.value + 1) % workSlides.value.length
    if (workSlides.value[next].ready) currentWorkIndex.value = next
  }, 7600)
}

function updateMotionPreference(event) {
  reduceMotion.value = event.matches
  startWorkRotation()
}

function pauseForKeyboard(event) {
  if (!event.target.matches(':focus-visible')) return
  heroFocused.value = true
  stopWorkRotation()
}

function resumeAfterFocus(event) {
  if (event.currentTarget.contains(event.relatedTarget)) return
  heroFocused.value = false
  startWorkRotation()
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
  if (!workPaused.value) heroFocused.value = false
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
  document.querySelector('#works')?.scrollIntoView({ behavior: reduceMotion.value ? 'auto' : 'smooth' })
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
        <BrandLogo />
      </RouterLink>

      <nav id="site-navigation" :class="['site-nav', { 'is-open': menuOpen }]" aria-label="主导航">
        <RouterLink to="/" @click="menuOpen = false">首页</RouterLink>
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
          <span class="search-label">搜索</span>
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
        aria-label="首页轮播"
        @touchstart.passive="handleTouchStart"
        @touchend.passive="handleTouchEnd"
        @focusin="pauseForKeyboard"
        @focusout="resumeAfterFocus"
      >
        <div class="cover-intro">
          <div class="cover-copy">
            <h1>
              <RouterLink
                v-if="activeSlide?.ready && activeSlide.collectionTitle && activeSlide.collectionId != null"
                class="hero-caption"
                :to="{ name: 'collection-detail', params: { collectionId: activeSlide.collectionId } }"
                :title="[activeSlide.locationText, formatDate(activeSlide.eventDate)].filter(Boolean).join(' · ')"
              >{{ activeSlide.collectionTitle }}</RouterLink>
              <template v-else>糖诗美学</template>
            </h1>
            <p>重要场合，找糖诗</p>
            <a class="explore" href="#works">探索项目 <ArrowDown :size="18" :stroke-width="1.5" /></a>
          </div>
          <div v-if="activeSlide?.ready" class="hero-controls">
            <span>{{ numberLabel(currentWorkIndex + 1) }}</span>
            <div class="slide-picker" role="group" aria-label="选择轮播图片">
              <button
                v-for="(slide, index) in workSlides"
                :key="slide.photoId ?? slide.src"
                type="button"
                :aria-label="`第 ${index + 1} 张 · ${slide.collectionTitle || '作品照片'}`"
                :aria-pressed="index === currentWorkIndex"
                :disabled="!slide.ready"
                @click="showWorkSlide(index)"
              ></button>
            </div>
            <span>{{ numberLabel(workSlides.length) }}</span>
            <button
              v-if="workSlides.length > 1 && !reduceMotion"
              type="button"
              :aria-label="workPaused ? '继续轮播' : '暂停轮播'"
              @click="toggleWorkRotation"
            >
              <Play v-if="workPaused" :size="16" />
              <Pause v-else :size="16" />
            </button>
            <template v-if="workSlides.length > 1">
              <button type="button" aria-label="上一张" @click="showWorkSlide(currentWorkIndex - 1)"><ArrowLeft :size="17" /></button>
              <button type="button" aria-label="下一张" @click="showWorkSlide(currentWorkIndex + 1)"><ArrowRight :size="17" /></button>
            </template>
          </div>
        </div>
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
              @load="slide.ready = true"
              @error="discardSlide(slide)"
            />
          </div>
        </div>
      </section>

      <section id="works" class="content-section featured-section">
        <div class="featured-heading">
          <div class="featured-title">
            <h2 id="works-title" tabindex="-1">{{ resultTitle }}</h2>
            <p class="section-kicker">Selected Works</p>
          </div>
          <div v-if="isFilteringWorks" class="works-filter-state">
            <span v-if="!loading" class="works-result-count">共 {{ collections.length }} 件作品</span>
            <button class="text-button" type="button" :disabled="loading" @click="clearFilters">回到近作</button>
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

      <section id="story" class="brand-story-section" aria-labelledby="story-heading">
        <div class="brand-story-heading">
          <div class="brand-story-label">
            <img class="brand-story-mark" :src="brandMark" alt="" />
            <p class="section-kicker">关于糖诗</p>
            <span class="brand-story-origin">ZHOUKOU · 2015</span>
          </div>
          <h2 id="story-heading">从一袭嫁衣，<br />到每天的穿搭</h2>
        </div>
        <img class="brand-story-watercolor" :src="storyWatercolor" alt="" loading="lazy" />
        <div v-if="aboutSummary || solarTermCaption" class="brand-story-copy">
          <p v-if="aboutSummary">{{ aboutSummary }}</p>
          <p v-if="solarTermCaption" class="brand-story-season">{{ solarTermCaption }}</p>
        </div>

        <section v-if="featuredQuote" id="voices" class="story-voices" aria-labelledby="voices-heading">
          <div class="story-voices-heading">
            <h3 id="voices-heading">她们的来信</h3>
            <RouterLink class="text-link" :to="{ name: 'reviews' }">
              查看全部评价
              <ArrowUpRight :size="19" aria-hidden="true" />
            </RouterLink>
          </div>
          <blockquote class="story-quote">
            <span aria-hidden="true">“</span>
            <p>{{ featuredQuote }}</p>
          </blockquote>
        </section>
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
  --paper: #faf9f5;
  --white: #fff;
  --paper-deep: #f1f0ea;
  --ink: #272d26;
  --ink-soft: #384d40;
  --muted: #5d655c;
  --line: #c8cec5;
  --pine: #384d40;
  --pine-deep: #27372e;
  --cinnabar: #8b302b;
  --album-gutter: clamp(16px, 4.72vw, 112px);
  --album-serif: "Songti SC", "Noto Serif CJK SC", SimSun, serif;
  position: relative;
  background: var(--paper);
  color: var(--ink);
}

.site-header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  height: 92px;
  margin-inline: var(--album-gutter);
  padding: 0;
  background: var(--paper);
}

.site-nav { margin-left: auto; gap: clamp(16px, 2.5vw, 40px); }
.header-actions { gap: 12px; }
.header-actions .icon-button { color: var(--ink); background: transparent; border: 0; }
.search-bar { top: 92px; }
.search-label { display: none; }

@media (min-width: 1101px) {
  .header-actions { border-left: 1px solid var(--line); padding-left: 16px; }
  .header-actions .icon-button { display: flex; width: auto; gap: 8px; padding: 0 8px; }
  .search-label { display: inline; }
  .header-actions .menu-button { display: none; }
}

.hero-section {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 8fr);
  gap: clamp(24px, 2.5vw, 40px);
  margin: 15px var(--album-gutter) 0;
  touch-action: pan-y pinch-zoom;
}

.cover-intro {
  display: flex;
  min-width: 0;
  flex-direction: column;
  justify-content: center;
  gap: clamp(24px, 5.5vw, 80px);
  padding-block: clamp(16px, 3vw, 44px);
}

.cover-intro h1 {
  margin: 0;
  font: 400 clamp(32px, 5.4vw, 78px)/1.16 var(--album-serif);
  letter-spacing: .04em;
  overflow-wrap: anywhere;
}

.cover-intro p { margin: 20px 0 0; font-size: clamp(15px, 1.4vw, 20px); letter-spacing: .16em; }
.hero-caption:hover { color: var(--pine); text-decoration: underline; text-underline-offset: .13em; }

.explore {
  display: inline-flex;
  min-height: 44px;
  align-items: center;
  gap: 28px;
  margin-top: clamp(16px, 3.5vw, 50px);
  border-bottom: 1px solid currentColor;
}
.explore:hover { color: var(--pine); }

.hero-media {
  position: relative;
  align-self: start;
  aspect-ratio: 1.47;
  min-width: 0;
  overflow: hidden;
  background: var(--paper-deep);
}

.hero-slide { transform: none; transition: opacity 180ms ease; }
.hero-slide img { display: block; width: 100%; height: 100%; object-fit: cover; }

.hero-controls, .slide-picker {
  display: flex;
  align-items: center;
  color: var(--pine);
}

.hero-controls { gap: 4px; flex-wrap: wrap; font-size: 13px; }
.hero-controls button {
  display: grid;
  place-items: center;
  width: 36px;
  height: 44px;
  border: 0;
  background: transparent;
  cursor: pointer;
  transition: background-color 120ms ease;
}
.hero-controls button:hover { background: var(--paper-deep); }
.hero-controls button:disabled { opacity: .45; cursor: default; }
.slide-picker button { width: 16px; }
.slide-picker button::before { content: ""; width: 13px; height: 1px; background: var(--line); }
.slide-picker button[aria-pressed=true]::before { height: 2px; background: currentColor; }

.home-page .featured-section {
  padding: clamp(28px, 3.6vw, 52px) var(--album-gutter) 36px;
  background: var(--paper);
  color: var(--ink);
}

.featured-heading, .featured-title {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 10px 22px;
}
.featured-heading { justify-content: space-between; margin-bottom: 24px; }
.featured-title { min-width: 0; }
.featured-title h2 { margin: 0; font: 400 clamp(28px, 3vw, 38px)/1.3 var(--album-serif); overflow-wrap: anywhere; }
.featured-title .section-kicker { margin: 0; font: italic 20px/1.3 Baskerville, Georgia, serif; color: var(--pine); text-transform: none; }

.home-page .work-filters { gap: 4px clamp(12px, 2vw, 30px); margin: 0; padding: 0; border: 0; }
.work-filters button {
  min-height: 44px;
  border: 0;
  border-bottom: 1px solid transparent;
  border-radius: 0;
  padding-inline: 0;
  font-size: 14px;
  background: transparent;
  color: var(--pine);
  white-space: normal;
  overflow-wrap: anywhere;
}
.work-filters button:is(:hover, [aria-pressed=true]) { border-color: currentColor; }
.home-page .work-grid { column-gap: 22px; }
.featured-section .work-image-wrap, .featured-section .work-skeleton-image { aspect-ratio: 1.62; }
.featured-section .work-item:hover .work-image-wrap img { transform: none; }
.featured-section .compare-tag { max-width: calc(100% - 72px); }
.work-item .favorite-button { top: auto; bottom: 12px; width: 40px; height: 40px; }
.work-meta > div { min-width: 0; }
.work-meta p, .work-meta h3 { overflow-wrap: anywhere; }
.work-meta h3 { font-family: var(--album-serif); }
.work-meta > span { display: grid; justify-items: end; gap: 7px; }
.work-meta svg { color: var(--pine); }
.home-page .brand-story-section {
  grid-template-columns: minmax(0, 1.2fr) minmax(0, .85fr) minmax(0, 1.85fr);
  gap: 22px 24px;
  padding-block: clamp(42px, 4.6vw, 72px);
  background: linear-gradient(110deg, #f3f0e8, #f1f1e9);
  color: var(--pine);
}
.brand-story-label {
  flex-wrap: wrap;
  gap: 8px 12px;
}
.brand-story-label .section-kicker { color: #8c392f; }
.brand-story-mark { width: 32px; height: 32px; }
.brand-story-origin {
  font-family: var(--album-serif);
  font-size: 12px;
  letter-spacing: .12em;
}
.brand-story-heading h2 {
  margin-top: 24px;
  font-family: var(--album-serif);
  font-size: clamp(30px, 3.15vw, 48px);
}
.brand-story-watercolor {
  width: min(100%, 210px);
  aspect-ratio: 113 / 120;
  object-fit: contain;
  justify-self: center;
}
.brand-story-copy { max-width: none; }
.brand-story-copy p,
.story-quote p {
  margin: 0;
  white-space: pre-line;
  overflow-wrap: anywhere;
}
.home-page .brand-story-copy p { font-size: 17px; line-height: 2; }
.home-page .brand-story-copy .brand-story-season {
  font-size: 13px;
  line-height: 1.7;
}
.brand-story-copy p + .brand-story-season { margin-top: 12px; }
.story-voices {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 2fr);
  gap: 24px;
  margin-top: 24px;
  padding-top: 32px;
  border-top: 1px solid var(--line);
}
.story-voices h3 {
  margin: 0;
  font: 500 clamp(22px, 2.15vw, 32px)/1.4 var(--album-serif);
}
.story-voices .text-link { min-height: 44px; margin-top: 9px; }
.story-quote {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: start;
  gap: clamp(12px, 2vw, 28px);
  margin: 0;
  font: 500 clamp(16px, 1.4vw, 20px)/1.85 var(--album-serif);
}
.story-quote > span { font: 68px/.95 Georgia, serif; color: #809885; }

.home-page :is(a, button, input):focus-visible {
  outline: 2px solid var(--pine);
  outline-offset: 2px;
}
.hero-controls button:focus-visible { outline-offset: -2px; }

@media (max-width: 1100px) {
  .site-nav { top: 100%; margin: 0; gap: 0; }
}

@media (max-width: 760px) {
  .site-header { height: 68px; gap: 6px; }
  .brand { min-width: 0; }
  .brand :deep(.tangshi-logo-img) { height: 32px; object-fit: contain; object-position: left; }
  .header-actions { gap: 4px; }
  .customer-link { font-size: 13px; white-space: nowrap; }
  .customer-link svg { display: none; }
  .search-bar { top: 68px; }
  .hero-section { grid-template-columns: minmax(0, 1fr); gap: 8px; }
  .cover-intro { padding: 12px 0 0; gap: 8px; }
  .cover-intro p { margin-top: 10px; }
  .hero-media { grid-row: 1; aspect-ratio: 4 / 3; }
  .hero-controls { gap: 3px; }
  .slide-picker button { width: 23px; }
  .home-page .site-footer { padding-inline: var(--album-gutter); }
  .home-page .brand-story-section {
    grid-template-columns: minmax(0, 1.75fr) minmax(0, 1fr);
    padding: 32px max(20px, var(--album-gutter));
    gap: 16px 8px;
  }
  .brand-story-heading { display: contents; }
  .brand-story-label { grid-column: 1 / -1; }
  .brand-story-mark { width: 26px; height: 26px; }
  .brand-story-origin { font-size: 10px; }
  .brand-story-heading h2 { margin: 0; font-size: clamp(23px, 7vw, 36px); }
  .brand-story-copy { grid-column: 1 / -1; }
  .home-page .brand-story-copy p { font-size: 15px; }
  .story-voices { grid-template-columns: minmax(0, 1fr); gap: 12px; margin-top: 12px; padding-top: 16px; }
  .story-voices-heading { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0 8px; }
  .story-voices .text-link { margin-top: 0; }
  .story-quote > span { font-size: 46px; }
  .site-footer-nav { grid-column: 1 / -1; gap: 12px 20px; }
}

@media (prefers-reduced-motion: reduce) {
  .home-page *, .home-page *::before, .home-page *::after { animation: none; transition: none; }
}
</style>
