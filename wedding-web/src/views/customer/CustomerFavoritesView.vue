<script setup>
import { computed, onMounted, ref } from 'vue'
import { ChevronLeft, ChevronRight, Download, Heart, Images, RefreshCw } from '@lucide/vue'
import { customerFavoriteApi } from '../../api/customer'
import { publicApi } from '../../api/public'
import { useCustomerFavoritesStore } from '../../stores/customerFavorites'

const INSPIRATION_MIN = 6
const INSPIRATION_MAX = 9

const favoritesStore = useCustomerFavoritesStore()
const loading = ref(false)
const errorMessage = ref('')
const items = ref([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const categories = ref([])
const categoryId = ref('')
const generating = ref(false)
const inspirationUrl = ref('')

const availableItems = computed(() => items.value.filter((item) => item.available && item.collection))
const canGenerateInspiration = computed(() => totalElements.value >= INSPIRATION_MIN)

onMounted(async () => {
  await Promise.all([loadCategories(), loadFavorites()])
})

/**
 * 加载分类下拉选项，失败时置空不阻塞收藏列表。
 * @returns {Promise<void>}
 */
async function loadCategories() {
  try {
    const { data } = await publicApi.categories()
    categories.value = data || []
  } catch {
    categories.value = []
  }
}

/**
 * 分页加载我的收藏（可按分类筛选），并同步刷新收藏 id 缓存。
 * @returns {Promise<void>}
 */
async function loadFavorites() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await customerFavoriteApi.list({
      page: page.value,
      size: 12,
      categoryId: categoryId.value || undefined,
    })
    items.value = data.content || []
    totalPages.value = data.totalPages || 0
    totalElements.value = data.totalElements || 0
    favoritesStore.refresh()
  } catch (error) {
    errorMessage.value = error.response?.data?.message || '收藏加载失败'
  } finally {
    loading.value = false
  }
}

/**
 * 切换收藏分页（越界忽略）。
 * @param {number} nextPage 目标页码（0 起）
 */
function changePage(nextPage) {
  if (nextPage < 0 || nextPage >= totalPages.value) return
  page.value = nextPage
  loadFavorites()
}

/**
 * 按当前分类筛选重新加载收藏（回到第一页）。
 */
function runFilter() {
  page.value = 0
  loadFavorites()
}

/**
 * 取消收藏指定作品集，成功后刷新当前收藏列表。
 * @param {number|string} collectionId 作品集 id
 * @returns {Promise<void>}
 */
async function removeFavorite(collectionId) {
  const result = await favoritesStore.toggle(collectionId)
  if (result.ok) loadFavorites()
}

/**
 * 取收藏作品集的封面图地址（预览图优先，其次缩略图、原图）。
 * @param {Object} item 收藏记录
 * @returns {string|undefined} 封面图地址
 */
function coverOf(item) {
  return item.collection?.coverPreviewUrl || item.collection?.coverThumbnailUrl || item.collection?.coverOriginalUrl
}

/**
 * 以跨域匿名方式加载一张图片并返回 Image 对象，供灵感册拼图绘制。
 * @param {string} url 图片地址
 * @returns {Promise<HTMLImageElement>} 加载完成的图片对象
 */
function loadImage(url) {
  return new Promise((resolve, reject) => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => resolve(img)
    img.onerror = reject
    img.src = url
  })
}

/**
 * 生成灵感册拼图：取前 9 件可用收藏封面在 canvas 上拼成 3 列长图并生成下载地址，
 * 可用收藏或成功加载图片不足 6 件时提示无法生成。
 * @returns {Promise<void>}
 */
async function generateInspiration() {
  if (generating.value || !canGenerateInspiration.value) return
  generating.value = true
  errorMessage.value = ''
  try {
    // 取全部收藏的前 9 件可用作品拼图
    const { data } = await customerFavoriteApi.list({ page: 0, size: 60 })
    const works = (data.content || [])
      .filter((item) => item.available && item.collection && coverOf(item))
      .slice(0, INSPIRATION_MAX)
    if (works.length < INSPIRATION_MIN) {
      errorMessage.value = `可用收藏不足 ${INSPIRATION_MIN} 件，暂时无法生成灵感册`
      return
    }
    const images = await Promise.all(works.map((item) => loadImage(coverOf(item)).catch(() => null)))
    const usable = works.filter((_, index) => images[index])
    if (usable.length < INSPIRATION_MIN) {
      errorMessage.value = '部分收藏图片加载失败，请稍后再试'
      return
    }
    const cols = 3
    const rows = Math.ceil(usable.length / cols)
    const cell = 360
    const header = 140
    const footer = 90
    const canvas = document.createElement('canvas')
    canvas.width = cols * cell
    canvas.height = header + rows * cell + footer
    const ctx = canvas.getContext('2d')
    ctx.fillStyle = '#f7f2e7'
    ctx.fillRect(0, 0, canvas.width, canvas.height)
    ctx.fillStyle = '#294e43'
    ctx.font = '600 44px "Songti SC", "STSong", serif'
    ctx.textAlign = 'center'
    ctx.fillText('我的灵感册', canvas.width / 2, 70)
    ctx.font = '24px sans-serif'
    ctx.fillStyle = '#8a7f68'
    ctx.fillText('糖诗美学 · 重要场合，找糖诗', canvas.width / 2, 112)
    usable.forEach((item, index) => {
      const img = images[works.indexOf(item)]
      const x = (index % cols) * cell
      const y = header + Math.floor(index / cols) * cell
      const scale = Math.max(cell / img.width, cell / img.height)
      const w = img.width * scale
      const h = img.height * scale
      ctx.save()
      ctx.beginPath()
      ctx.rect(x, y, cell, cell)
      ctx.clip()
      ctx.drawImage(img, x + (cell - w) / 2, y + (cell - h) / 2, w, h)
      ctx.restore()
    })
    ctx.fillStyle = '#294e43'
    ctx.font = '26px sans-serif'
    ctx.fillText('糖诗美学 TANGSHI AESTHETICS', canvas.width / 2, canvas.height - 36)
    inspirationUrl.value = canvas.toDataURL('image/png')
  } catch {
    errorMessage.value = '灵感册生成失败，请稍后再试'
  } finally {
    generating.value = false
  }
}
</script>

<template>
  <div class="customer-page">
    <section class="customer-page-heading">
      <div>
        <p>Saved works</p>
        <h1>我的收藏</h1>
      </div>
      <div class="customer-heading-actions">
        <button class="customer-icon-button" type="button" aria-label="刷新收藏" title="刷新" @click="loadFavorites">
          <RefreshCw :size="18" />
        </button>
      </div>
    </section>

    <section class="customer-summary-strip" aria-label="收藏概览">
      <div><span>收藏总数</span><strong>{{ totalElements }}</strong></div>
      <div>
        <span>灵感册</span>
        <strong>{{ canGenerateInspiration ? '可生成' : `还差 ${INSPIRATION_MIN - totalElements} 件` }}</strong>
      </div>
    </section>

    <section class="customer-section">
      <div class="customer-section-heading customer-feedback-toolbar">
        <div>
          <h2>收藏作品</h2>
          <p>喜欢的作品都收在这里，攒满 {{ INSPIRATION_MIN }} 件可生成灵感册分享图。</p>
        </div>
        <select v-model="categoryId" aria-label="按分类筛选收藏" @change="runFilter">
          <option value="">全部分类</option>
          <option v-for="category in categories" :key="category.id" :value="category.id">
            {{ category.name }}
          </option>
        </select>
      </div>

      <div v-if="canGenerateInspiration" class="inspiration-actions">
        <button class="customer-primary-command" type="button" :disabled="generating" @click="generateInspiration">
          <Images :size="16" />
          {{ generating ? '正在生成…' : '生成灵感册' }}
        </button>
        <a
          v-if="inspirationUrl"
          class="text-button inspiration-download"
          :href="inspirationUrl"
          download="糖诗美学-我的灵感册.png"
        >
          <Download :size="16" />
          保存图片
        </a>
      </div>
      <img v-if="inspirationUrl" class="inspiration-preview" :src="inspirationUrl" alt="我的灵感册" />

      <p v-if="errorMessage" class="customer-form-message error" role="alert">{{ errorMessage }}</p>
      <div v-if="loading" class="customer-empty-state">正在加载收藏...</div>
      <div v-else-if="items.length" class="favorite-grid">
        <article v-for="item in items" :key="item.collectionId" class="favorite-card">
          <RouterLink
            v-if="item.available && item.collection"
            :to="{ name: 'collection-detail', params: { collectionId: item.collectionId } }"
            class="favorite-card-link"
          >
            <img v-if="coverOf(item)" :src="coverOf(item)" :alt="item.collection.title" loading="lazy" />
            <span v-else class="favorite-card-placeholder">糖诗美学</span>
            <div class="favorite-card-meta">
              <span>{{ item.collection.category?.name || '作品案例' }}</span>
              <strong>{{ item.collection.title }}</strong>
            </div>
          </RouterLink>
          <div v-else class="favorite-card-unavailable">
            <strong>这份作品暂不可查看</strong>
            <span>作品可能已下架或调整了访问权限。</span>
          </div>
          <button
            class="favorite-remove"
            type="button"
            :disabled="favoritesStore.pending[item.collectionId]"
            @click="removeFavorite(item.collectionId)"
          >
            <Heart :size="14" fill="currentColor" />
            取消收藏
          </button>
        </article>
      </div>
      <div v-else class="customer-empty-state">还没有收藏，去作品页点爱心收藏喜欢的作品吧</div>

      <nav v-if="totalPages > 1" class="customer-pagination" aria-label="收藏分页">
        <button type="button" aria-label="上一页" :disabled="page === 0" @click="changePage(page - 1)">
          <ChevronLeft :size="18" />
        </button>
        <span>{{ page + 1 }} / {{ totalPages }}</span>
        <button type="button" aria-label="下一页" :disabled="page + 1 >= totalPages" @click="changePage(page + 1)">
          <ChevronRight :size="18" />
        </button>
      </nav>
    </section>
  </div>
</template>
