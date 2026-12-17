<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowDown,
  ArrowUpRight,
  ChevronLeft,
  ChevronRight,
  Menu,
  Pause,
  Play,
  Search,
  Star,
  UserRound,
  X,
} from '@lucide/vue'
import galleryCover from '../assets/gallery-cover.jpg'
import localHeroImage from '../assets/wedding-hero-opt.jpg'
import { publicApi } from '../api/public'
import brandMark from '../assets/brand/mark-dark.svg'
import BrandLogo from '../components/BrandLogo.vue'
import FavoriteButton from '../components/FavoriteButton.vue'
import { useCustomerFavoritesStore } from '../stores/customerFavorites'

const menuOpen = ref(false)
const heroImage = localHeroImage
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
const carousel = ref([])
const about = ref({ summary: '', offerings: [] })
const solarTerm = ref(null)
const currentWorkIndex = ref(0)
const keyword = ref('')
const appliedKeyword = ref('')
const selectedCategoryId = ref(null)
const heroSection = ref(null)

let workTimer = null
let touchStartX = 0
let touchStartY = 0
const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
const workPaused = ref(Boolean(reduceMotion))
const workSlides = computed(() => carousel.value.slice(0, 5))
const activeSlide = computed(() => workSlides.value[currentWorkIndex.value] || null)
const isFilteringWorks = computed(() =>
  Boolean(appliedKeyword.value) || selectedCategoryId.value !== null,
)
const resultTitle = computed(() => {
  if (appliedKeyword.value) return `“${appliedKeyword.value}”的作品`
  const category = categories.value.find((item) => item.id === selectedCategoryId.value)
  return category?.name || '作品集'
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
    carousel.value = data.carousel || []
    about.value = {
      summary: data.about?.summary || '',
      offerings: Array.isArray(data.about?.offerings) ? data.about.offerings : [],
    }
    startWorkRotation()
  } catch {
    collections.value = []
    feedback.value = []
    carousel.value = []
    loadError.value = '首页内容暂时无法加载，请稍后再试。'
  } finally {
    loading.value = false
  }
}

/**
 * 启动首页作品轮播定时器（7.6 秒一张）：暂停态、悬停/聚焦中或不足两张时不启动。
 */
function startWorkRotation() {
  stopWorkRotation()
  const hero = heroSection.value
  if (workPaused.value || hero?.matches(':hover') || hero?.contains(document.activeElement) || workSlides.value.length < 2) return
  workTimer = window.setInterval(() => {
    currentWorkIndex.value = (currentWorkIndex.value + 1) % workSlides.value.length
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
 * 暂停作品轮播（悬停/聚焦时调用）。
 */
function pauseWorkRotation() {
  stopWorkRotation()
}

/**
 * 恢复作品轮播（下一帧重新按条件启动）。
 */
function resumeWorkRotation() {
  nextTick(startWorkRotation)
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
  currentWorkIndex.value = (index + workSlides.value.length) % workSlides.value.length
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
        <BrandLogo />
      </RouterLink>

      <nav id="site-navigation" :class="['site-nav', { 'is-open': menuOpen }]" aria-label="主导航">
        <a href="#works" @click="menuOpen = false">作品集</a>
        <a href="#story" @click="menuOpen = false">关于糖诗</a>
        <RouterLink :to="{ name: 'reviews' }" @click="menuOpen = false">客户评价</RouterLink>
      </nav>

      <div class="header-actions">
        <RouterLink class="icon-button header-text-button" :to="{ name: 'customer-feedback' }" aria-label="客户中心" title="客户中心">
          <UserRound :size="18" />
          <span>客户中心</span>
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
        ref="heroSection"
        class="hero-section"
        aria-label="精选作品"
        @mouseenter="pauseWorkRotation"
        @mouseleave="resumeWorkRotation"
        @focusin="pauseWorkRotation"
        @focusout="resumeWorkRotation"
        @touchstart.passive="handleTouchStart"
        @touchend.passive="handleTouchEnd"
      >
        <div class="hero-media" aria-hidden="true">
          <div
            v-if="!workSlides.length"
            class="hero-slide active"
            style="background-position: 50% 20%"
            :style="{ backgroundImage: `url(${galleryCover})` }"
          ></div>
          <div
            v-for="(slide, index) in workSlides"
            :key="slide.photoId"
            :class="['hero-slide', { active: index === currentWorkIndex }]"
            :style="{
              backgroundImage: `url(${slide.previewUrl || slide.thumbnailUrl || slide.originalUrl || galleryCover})`,
              backgroundPosition: `${Number(slide.focalX ?? 50)}% ${Number(slide.focalY ?? 50)}%`,
            }"
          ></div>
        </div>
        <div class="cover-intro">
          <div class="masthead" aria-hidden="true">Tangshi</div>
          <p class="gallery-label">Sugar Aesthetics &nbsp; / &nbsp; Est. 2015</p>
          <h1>重要场合，<br />找糖诗。</h1>
          <p>糖诗一站式变美空间</p>
          <a class="gallery-link" href="#works">探索项目 <ArrowDown :size="16" /></a>
        </div>

        <div class="gallery-note">
          <p class="gallery-label">No. {{ String(currentWorkIndex + 1).padStart(2, '0') }}</p>
          <RouterLink
            v-if="activeSlide"
            class="hero-caption"
            :to="{ name: 'collection-detail', params: { collectionId: activeSlide.collectionId } }"
            :aria-label="`查看此卷作品：${activeSlide.collectionTitle}`"
          >
            <span>{{ activeSlide.collectionTitle }} <ArrowUpRight :size="14" /></span>
            <span>{{ [activeSlide.locationText, formatDate(activeSlide.eventDate)].filter(Boolean).join(' · ') }}</span>
          </RouterLink>
          <span v-else>糖诗美学 · 周口</span>
          <p v-if="solarTerm?.line" class="gallery-season">{{ solarTerm.name }} · {{ solarTerm.line }}</p>

          <div v-if="workSlides.length > 1" class="hero-controls" aria-label="首屏轮播控制">
            <button type="button" aria-label="上一张" title="上一张" @click="showWorkSlide(currentWorkIndex - 1)">
              <ChevronLeft :size="19" />
            </button>
            <button
              type="button"
              :aria-label="workPaused ? '继续轮播' : '暂停轮播'"
              :title="workPaused ? '继续轮播' : '暂停轮播'"
              @click="toggleWorkRotation"
            >
              <Play v-if="workPaused" :size="16" />
              <Pause v-else :size="16" />
            </button>
            <button type="button" aria-label="下一张" title="下一张" @click="showWorkSlide(currentWorkIndex + 1)">
              <ChevronRight :size="19" />
            </button>
          </div>
        </div>

      </section>

      <section id="works" class="content-section featured-section">
        <div class="section-heading">
          <div>
            <p class="section-kicker">Portfolio</p>
            <h2 id="works-title" tabindex="-1">{{ resultTitle }}</h2>
          </div>
          <div v-if="isFilteringWorks" class="works-filter-state">
            <span v-if="!loading" class="works-result-count">共 {{ collections.length }} 件作品</span>
            <button class="text-button" type="button" :disabled="loading" @click="clearFilters">回到近作</button>
          </div>
          <p v-else-if="categories.length">选择项目，浏览对应作品。</p>
        </div>

        <div v-if="categories.length" id="categories" class="work-filters" role="group" aria-label="作品分类">
          <button type="button" :aria-pressed="!isFilteringWorks" :disabled="loading" @click="clearFilters">
            精选作品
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
        <div v-else-if="collections.length" :class="['work-grid', { 'is-single': collections.length === 1, 'is-pair': collections.length === 2 }]">
          <RouterLink
            v-for="(work, index) in collections"
            :key="work.id"
            :to="{ name: 'collection-detail', params: { collectionId: work.id } }"
            class="work-item"
          >
            <div class="work-number">{{ String(index + 1).padStart(2, '0') }}</div>
            <div class="work-image-wrap">
              <img
                :src="work.coverPreviewUrl || work.coverThumbnailUrl || work.coverOriginalUrl || heroImage"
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
              <span>{{ work.locationText || work.creators.map((creator) => creator.displayName).join('、') }}</span>
            </div>
          </RouterLink>
        </div>
        <div v-else class="public-empty" role="status">
          <h3>{{ isFilteringWorks ? '暂未找到相关案例' : '暂无已发布作品' }}</h3>
          <p>作品还在整理。</p>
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
          <h2 id="story-heading">从周口出发，<br />陪你探索形象、生活与成长。</h2>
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
  --paper: #fffbf8;
  --white: #fff;
  --paper-deep: #fce8e5;
  --ink: #422029;
  --ink-soft: #65454b;
  --muted: #79585b;
  --line: #e7cecb;
  --pine: #91213e;
  --pine-deep: #66152c;
  --cinnabar: #921b3a;
  background: var(--paper);
  color: var(--ink);
}

.site-header {
  background: var(--paper);
}

.header-actions .icon-button {
  border: none;
}

.hero-section {
  display: grid;
  grid-template-columns: 46% 54%;
  grid-template-rows: 1fr auto;
  min-height: clamp(620px, calc(100svh - 78px), 75vw);
  color: var(--pine-deep);
  background: var(--paper-deep);
}

.hero-media {
  position: relative;
  grid-area: 1 / 2 / 3 / 3;
  overflow: hidden;
}

.cover-intro {
  align-self: center;
  padding: min(4vw, 4svh) 0 min(3vw, 3svh) 6vw;
  font-size: 15px;
  letter-spacing: .18em;
}

.masthead {
  position: relative;
  z-index: 1;
  width: fit-content;
  color: var(--cinnabar);
  font: italic min(16vw, 28svh)/.98 "Times New Roman", serif;
  font-synthesis: style;
  letter-spacing: -.075em;
  margin-left: -.06em;
}

.gallery-label, .section-kicker {
  font: 12px/1.6 Georgia, serif;
  text-transform: uppercase;
  letter-spacing: .2em;
  margin: 0;
}

.cover-intro .gallery-label {
  margin-top: 1.4vw;
}

.cover-intro h1 {
  font: 400 clamp(35px, 3.8vw, 84px)/1.34 var(--serif);
  margin: clamp(26px, 5svh, 76px) 0 12px;
  letter-spacing: .07em;
}

.section-heading h2, .brand-story-heading h2 {
  color: var(--pine-deep);
}

.section-kicker {
  margin-bottom: 14px;
}

.gallery-link, .hero-caption span:first-child {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.gallery-link {
  margin-top: 20px;
  padding: 14px 24px;
  background: var(--cinnabar);
  color: white;
  font-size: 14px;
}

.gallery-link:hover {
  background: var(--pine-deep);
}

.gallery-note {
  margin: 0 4vw 0 6vw;
  padding: 20px 0;
  border-top: 1px solid #dcb9b7;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  font-size: 13px;
  line-height: 1.8;
  letter-spacing: .06em;
  overflow-wrap: anywhere;
}

.gallery-note > * {
  grid-column: 1;
}

.hero-caption span:first-child {
  font: 400 18px/1.5 var(--serif);
}

.hero-caption:hover span:first-child {
  text-decoration: underline;
  text-underline-offset: 5px;
}

.hero-caption span:last-child, .gallery-season {
  display: block;
  margin: 6px 0 0;
  color: var(--muted);
  font-size: 12px;
}

.hero-controls {
  grid-area: 1 / 2 / 4 / 3;
  display: flex;
}

.hero-controls button {
  background: transparent;
  border: none;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.hero-controls button:hover {
  background: var(--paper);
}

.work-filters {
  gap: 4px 24px;
}

.work-filters button {
  border: none;
  border-bottom: 1px solid transparent;
  border-radius: 0;
  padding-inline: 0;
  background: transparent;
  color: var(--ink-soft);
}

.work-filters button:is(:hover, [aria-pressed="true"]) {
  color: var(--ink);
  border-color: currentColor;
}

@media (max-width: 760px) {
  .header-text-button { padding: 0; }
  .header-text-button span { display: none; }
  .brand { max-width: 100%; }

  .hero-section {
    grid-template-columns: 100%;
    grid-template-rows: auto;
    min-height: auto;
  }

  .hero-media {
    grid-area: 1 / 1;
    height: min(108vw, 49svh);
  }

  .cover-intro {
    padding: 0 6vw 24px;
    font-size: 14px;
  }

  .masthead {
    margin-top: 16px;
    font-size: 24vw;
  }

  .cover-intro .gallery-label {
    margin-top: 12px;
    font-size: 10px;
  }

  .cover-intro h1 {
    font-size: clamp(26px, 7.3vw, 40px);
    margin: 22px 0 8px;
  }

  .cover-intro br {
    display: none;
  }

  .gallery-link {
    margin-top: 8px;
    padding: 12px 18px;
  }

  .gallery-note {
    margin-inline: 6vw;
    padding: 16px 0;
  }

  .hero-caption span:first-child {
    font-size: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero-slide {
    transition: none;
  }
}
</style>
