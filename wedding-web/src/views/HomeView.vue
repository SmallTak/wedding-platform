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
import localHeroImage from '../assets/wedding-hero.png'
import { publicApi } from '../api/public'
import brandMark from '../assets/brand/mark-dark.svg'
import BrandLogo from '../components/BrandLogo.vue'
import FavoriteButton from '../components/FavoriteButton.vue'
import { useCustomerFavoritesStore } from '../stores/customerFavorites'

const menuOpen = ref(false)
const heroImage = import.meta.env.PROD
  ? '/api/public/media/assets/2026/10/ee772453-3c76-566a-4519-536076160cf1.png'
  : localHeroImage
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
  return category?.name || '近作选章'
})

onMounted(async () => {
  document.addEventListener('keydown', handlePageKeydown)
  publicApi.trackVisit('SITE').catch(() => {})
  useCustomerFavoritesStore().refresh()
  await Promise.all([loadStatus(), loadCategories(), loadHomepage()])
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', handlePageKeydown)
  stopWorkRotation()
})

async function toggleSearch() {
  searchOpen.value = !searchOpen.value
  menuOpen.value = false
  if (searchOpen.value) {
    await nextTick()
    searchInput.value?.focus()
  }
}

function toggleMenu() {
  menuOpen.value = !menuOpen.value
  searchOpen.value = false
}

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

async function loadStatus() {
  try {
    const response = await publicApi.status()
    serviceOnline.value = response.data?.status === 'UP'
  } catch {
    serviceOnline.value = false
  }
}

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

function startWorkRotation() {
  stopWorkRotation()
  const hero = heroSection.value
  if (workPaused.value || hero?.matches(':hover') || hero?.contains(document.activeElement) || workSlides.value.length < 2) return
  workTimer = window.setInterval(() => {
    currentWorkIndex.value = (currentWorkIndex.value + 1) % workSlides.value.length
  }, 7600)
}

function stopWorkRotation() {
  if (workTimer !== null) {
    window.clearInterval(workTimer)
    workTimer = null
  }
}

function pauseWorkRotation() {
  stopWorkRotation()
}

function resumeWorkRotation() {
  nextTick(startWorkRotation)
}

function toggleWorkRotation() {
  workPaused.value = !workPaused.value
  startWorkRotation()
}

function showWorkSlide(index) {
  if (!workSlides.value.length) return
  currentWorkIndex.value = (index + workSlides.value.length) % workSlides.value.length
  startWorkRotation()
}

function handleTouchStart(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  touchStartX = touch.clientX
  touchStartY = touch.clientY
}

function handleTouchEnd(event) {
  const touch = event.changedTouches?.[0]
  if (!touch) return
  const dx = touch.clientX - touchStartX
  const dy = touch.clientY - touchStartY
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(dy) * 1.5) {
    showWorkSlide(currentWorkIndex.value + (dx < 0 ? 1 : -1))
  }
}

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

async function openOffering(categoryId) {
  await selectCategory(categoryId)
  await nextTick()
  document.querySelector('#works')?.scrollIntoView({ behavior: 'smooth' })
}

async function selectCategory(categoryId) {
  if (loading.value) return
  keyword.value = ''
  appliedKeyword.value = ''
  selectedCategoryId.value = categoryId
  if (selectedCategoryId.value === null) await loadHomepage()
  else await loadCollections()
}

async function clearFilters() {
  if (loading.value) return
  keyword.value = ''
  appliedKeyword.value = ''
  selectedCategoryId.value = null
  await loadHomepage()
}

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
        <a href="#works" @click="menuOpen = false">作品案例</a>
        <a href="#story" @click="menuOpen = false">关于我们</a>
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
            :style="{ backgroundImage: `url(${heroImage})` }"
          ></div>
          <div
            v-for="(slide, index) in workSlides"
            :key="slide.photoId"
            :class="['hero-slide', { active: index === currentWorkIndex }]"
            :style="{
              backgroundImage: `url(${slide.previewUrl || slide.thumbnailUrl || slide.originalUrl || heroImage})`,
              backgroundPosition: `${Number(slide.focalX ?? 50)}% ${Number(slide.focalY ?? 50)}%`,
            }"
          ></div>
        </div>
        <div class="hero-overlay"></div>

        <div class="hero-content">
          <p class="eyebrow">糖诗美学</p>
          <h1>重要场合，<br />找糖诗。</h1>
          <p class="hero-copy">婚礼、仪式，以及值得认真相待的聚会。把心意做成可以记住的现场。</p>
          <div class="hero-actions">
            <a class="hero-primary-link" href="#works">浏览作品案例 <ArrowDown :size="17" /></a>
          </div>
        </div>

        <div v-if="workSlides.length > 1" class="hero-controls" aria-label="首屏轮播控制">
          <span>{{ String(currentWorkIndex + 1).padStart(2, '0') }}</span>
          <div class="hero-progress" aria-hidden="true">
            <i :style="{ width: `${((currentWorkIndex + 1) / workSlides.length) * 100}%` }"></i>
          </div>
          <span>{{ String(workSlides.length).padStart(2, '0') }}</span>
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

        <RouterLink
          v-if="activeSlide"
          class="hero-caption"
          :to="{ name: 'collection-detail', params: { collectionId: activeSlide.collectionId } }"
          :aria-label="`查看此卷作品：${activeSlide.collectionTitle}`"
        >
          <span>{{ activeSlide.collectionTitle }} <ArrowUpRight :size="14" /></span>
          <span>{{ [activeSlide.locationText, formatDate(activeSlide.eventDate)].filter(Boolean).join(' · ') }}</span>
        </RouterLink>
      </section>

      <section id="works" class="content-section featured-section">
        <div class="section-heading">
          <div>
            <p class="section-kicker">Selected stories</p>
            <h2 id="works-title" tabindex="-1">{{ resultTitle }}</h2>
          </div>
          <div v-if="isFilteringWorks" class="works-filter-state">
            <span v-if="!loading" class="works-result-count">共 {{ collections.length }} 件作品</span>
            <button class="text-button" type="button" :disabled="loading" @click="clearFilters">回到近作</button>
          </div>
          <p v-else>从现场的细节，读懂每一份心意。<br />这里收录已发布的作品与案例。</p>
        </div>

        <div v-if="categories.length > 1" id="categories" class="work-filters" role="group" aria-label="作品分类">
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
                <p>{{ work.category?.name || '作品案例' }}</p>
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
            <h2 id="voices-heading">相聚之后，<br />听听他们的心声。</h2>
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
            <p class="section-kicker">关于我们</p>
          </div>
          <h2 id="story-heading">不追逐喧哗，<br />只让真情自然发生。</h2>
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
        <a href="#works">作品案例</a>
        <a href="#story">关于我们</a>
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
.inquiry-source {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px 16px;
  margin-bottom: 24px;
  padding: 16px;
  border: 1px solid rgb(255 255 255 / 20%);
  border-radius: 8px;
  background: rgb(255 255 255 / 6%);
}

.inquiry-source-content {
  display: grid;
  flex: 1 1 220px;
  gap: 7px;
  min-width: 0;
  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.inquiry-source-label {
  opacity: .75;
}

.inquiry-source-content strong {
  font-size: 16px;
}

.inquiry-source-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
}

.inquiry-source-actions button {
  min-height: 44px;
  padding: 4px 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  font-size: 13px;
  text-decoration: underline;
  text-underline-offset: 4px;
  cursor: pointer;
}

.inquiry-source-actions button:disabled {
  opacity: .5;
  cursor: wait;
}

.inquiry-source-actions button:focus-visible {
  outline: 2px solid currentColor;
  outline-offset: 4px;
}

.inquiry-source-error {
  margin: 0;
  color: #f5c5bd;
}
</style>
