<script setup>
import { computed, ref, watch, nextTick, onUnmounted } from 'vue'
import { onShow, onReachBottom, onShareAppMessage } from '@dcloudio/uni-app'
import { request, media } from '../../lib/api'
import { refreshFavorites } from '../../lib/favorites'
import FavoriteButton from '../../components/FavoriteButton.vue'
import { selections } from '../../lib/references'
const searchOpen = ref(false)
function toggleSearch() {
  searchOpen.value = !searchOpen.value
  if (!searchOpen.value && (keyword.value || appliedKeyword.value)) clearSearch()
}
function openWork(id) {
  uni.navigateTo({ url: '/pages/detail/index?id=' + id })
}
const categories = ref([]), works = ref([]), selected = ref(null), page = ref(0), pages = ref(0), loading = ref(false), error = ref(''), keyword = ref('')
const appliedKeyword = ref('')
// 等分类节点挂载后再定位，避免首页带入的末尾分类留在屏幕外。
const categoryAnchor = ref('')
watch(selected, async () => {
  await nextTick()
  const showAll = !selections.filter && (!selected.value || selected.value === available.value[0]?.id)
  categoryAnchor.value = showAll ? 'all' : 'category-' + selected.value
})
// 列表接口没有封面尺寸。按 URL 复用本页已加载的尺寸，每批只在显示前排版一次。
const measured = new Map()
const coverKey = work => work.coverPreviewUrl || work.coverThumbnailUrl
const visibleCount = ref(0)
let layoutTimer
onUnmounted(() => clearTimeout(layoutTimer))

function revealBatch() {
  clearTimeout(layoutTimer)
  for (let i = visibleCount.value; i < works.value.length; i++) {
    const work = works.value[i]
    // 超时后保留画框，迟到的图片用 aspectFit 完整显示，不再移动点击区域。
    work.ratio = measured.get(coverKey(work)) || (i === 0 ? 2 : 0.9)
  }
  visibleCount.value = works.value.length
}
function appendBatch(items) {
  works.value.push(...items)
  if (visibleCount.value === works.value.length) return
  if (items.every(work => !coverKey(work) || measured.has(coverKey(work)))) revealBatch()
  else {
    clearTimeout(layoutTimer)
    layoutTimer = setTimeout(revealBatch, 180)
  }
}
function rememberSize(work, event) {
  const { width, height } = event.detail
  if (width && height) measured.set(coverKey(work), width / height)
  if (visibleCount.value < works.value.length &&
      works.value.slice(visibleCount.value).every(item => !coverKey(item) || measured.has(coverKey(item)))) {
    revealBatch()
  }
}
const pieces = computed(() => {
  let second = false
  return works.value.map((work, index) => {
    const ratio = work.ratio || measured.get(coverKey(work)) || (index === 0 ? 2 : 0.9)
    const wide = ratio > 1
    const layout = wide ? 'wide' : second ? 'small' : 'portrait'
    second = !wide && !second
    return { ...work, layout, padding: (100 / ratio) + '%', pending: index >= visibleCount.value }
  })
})
let generation = 0, filterKey = ''
/**
 * 作品页可用分类：有首页带入筛选时只保留筛选内的分类，否则全部的分类。
 */
const available = computed(() => selections.filter ? categories.value.filter(c => selections.filter.categoryIds.includes(c.id)) : categories.value)
/**
 * 作品列表标题：优先当前选中分类名，其次筛选子项名/分组名，最后兜底「婚礼画廊」。
 */
const resultTitle = computed(() => categories.value.find(c => c.id === selected.value)?.name
  || (selected.value === selections.filter?.categoryId && selections.filter?.categoryLabel)
  || selections.filter?.label || '婚礼画廊')
/**
 * 当前筛选指纹：把 browseVersion 与 filter 序列化，用来判断从首页带入的筛选是否变化、是否需要重拉。
 * @returns {string} JSON 字符串指纹
 */
const currentFilterKey = () => JSON.stringify([selections.browseVersion, selections.filter])
/**
 * 分页加载作品列表（每页 12，带关键词与分类）：reset 时从第一页重拉；筛选无可用分类或选中分类不存在时直接置空；generation 防旧结果覆盖。
 * @param {boolean} [reset] 是否重置到第一页
 */
async function load(reset = false) {
  if (loading.value && !reset) return
  const sequence = reset ? ++generation : generation
  if (reset) { page.value = 0; clearTimeout(layoutTimer); works.value = []; visibleCount.value = 0 }
  error.value = ''; loading.value = true
  try {
    if (selections.filter && !available.value.length) { pages.value = 0; return }
    if (selected.value && !categories.value.some(category => category.id === selected.value)) { pages.value = 0; return }
    const query = `?page=${page.value}&size=12&keyword=${encodeURIComponent(appliedKeyword.value)}${selected.value ? `&categoryId=${selected.value}` : ''}`
    const result = await request(`/public/collections${query}`)
    if (sequence !== generation) return
    appendBatch(result.content); pages.value = result.totalPages; page.value++
  } catch (e) { if (sequence === generation) error.value = e.message } finally { if (sequence === generation) loading.value = false }
}
/**
 * 作品页初始化：先拉分类，再处理首页带入的待生效分类（pendingCategoryId）或筛选变化（filterKey 变化），决定选中分类并按需重拉列表。
 */
async function initialize() {
  try {
    categories.value = await request('/public/content/categories')
    const pending = selections.pendingCategoryId
    if (pending) {
      selections.pendingCategoryId = null
      selections.filter = null
      selected.value = categories.value.some(category => category.id === pending) ? pending : null
      keyword.value = ''
      appliedKeyword.value = ''
      filterKey = currentFilterKey()
      await load(true)
      return
    }
    const key = currentFilterKey()
    if (key !== filterKey) {
      filterKey = key
      selected.value = selections.filter ? selections.filter.categoryId || available.value[0]?.id || null : null
      keyword.value = ''
      appliedKeyword.value = ''
      await load(true)
    } else if (!works.value.length || (selected.value && !categories.value.some(category => category.id === selected.value))) await load(true)
  } catch (e) { error.value = e.message }
}
/**
 * 执行搜索：把输入框关键词 trim 后设为已应用关键词，并从第一页重拉。
 */
function search() { appliedKeyword.value = keyword.value.trim(); load(true) }
/**
 * 键盘确认搜索：同步输入框最新值后执行 search。
 * @param {object} event 输入确认事件（含 detail.value）
 */
function confirmSearch(event) { keyword.value = event.detail.value; search() }
/**
 * 清空关键词并重新搜索。
 */
function clearSearch() { keyword.value = ''; search() }
/**
 * 切换作品分类并重新搜索。
 * @param {number|string|null} id 分类 id
 */
function select(id) { selected.value = id; search() }
/**
 * 清除首页带入的分组筛选与选中分类，回到全部作品并重新搜索。
 */
function clear() { selections.filter = null; filterKey = currentFilterKey(); selected.value = null; clearSearch() }
/**
 * 加载失败后重试：分类还没拉到就走完整 initialize，否则按当前列表是否为空决定重拉方式。
 */
async function retry() { if (!categories.value.length) { filterKey = ''; await initialize() } else await load(!works.value.length) }
onShow(initialize)
onShow(() => refreshFavorites().catch(() => {}))
onReachBottom(() => { if (page.value < pages.value) load() })
onShareAppMessage(() => ({ title: '糖诗美学｜婚礼画廊', path: '/pages/works/index' }))
</script>
<template>
<view class="page looks">
  <view class="masthead">
    <view class="headline">{{ resultTitle }}</view>
    <text class="edition">GALLERY</text>
    <button class="toggle" :aria-label="searchOpen ? '关闭搜索' : '搜索妆造'" @tap="toggleSearch">
      <text v-if="searchOpen">×</text>
      <image v-else src="/static/line/search.svg" />
    </button>
  </view>
  <view v-if="selections.filter" class="row spread"><text class="muted">已按服务筛选案例</text><button class="link" @tap="clear">查看全部分类</button></view>
  <view v-if="searchOpen" class="search-field">
    <input :focus="searchOpen" v-model="keyword" class="search-input" placeholder="搜索妆造" aria-label="搜索妆造" confirm-type="search" @confirm="confirmSearch"/>
    <button v-if="keyword" class="search-clear" aria-label="清空搜索" @tap="clearSearch">×</button>
    <button class="search-submit" aria-label="搜索作品" :disabled="loading && keyword.trim() === appliedKeyword" @tap="search">搜索</button>
  </view>
  <scroll-view v-if="available.length" scroll-x :show-scrollbar="false" class="categories" :scroll-into-view="categoryAnchor">
    <view v-if="!selections.filter" id="all" class="category" :class="{ chosen: !selected }" @tap="select(null)">全部</view>
    <view v-for="category in available" :id="'category-' + category.id" :key="category.id" class="category"
      :class="{ chosen: selected === category.id }" @tap="select(category.id)">{{ category.name }}</view>
  </scroll-view>
  <view class="gallery">
    <view v-for="work in pieces" :key="work.id" class="piece" :class="[work.layout, { pending: work.pending }]" @tap="openWork(work.id)">
      <view class="print" :style="{ paddingTop: work.padding }">
        <image v-if="work.coverPreviewUrl || work.coverThumbnailUrl" class="art"
          :src="media(work.coverPreviewUrl || work.coverThumbnailUrl)" mode="aspectFit" lazy-load
          @load="rememberSize(work, $event)" />
        <text v-else class="placeholder">糖诗美学</text>
        <text v-if="work.hasCompare" class="compare">妆前妆后对比</text>
      </view>
      <view class="caption">
        <text class="work-name">{{ work.title }}</text>
        <FavoriteButton :work-id="work.id" icon-only />
      </view>
      <text v-if="work.layout === 'wide'" class="metadata">{{ [work.category?.name, work.locationText].filter(Boolean).join('　/　') }}</text>
    </view>
  </view>
  <view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="retry">重试</button></view>
  <view v-else-if="loading" class="empty">正在加载作品…</view><view v-else-if="!works.length" class="empty">{{ appliedKeyword ? '没有找到相关作品，试试其他关键词。' : (selected || selections.filter) ? '这类作品正在整理' : '暂时没有符合条件的作品' }}<button v-if="appliedKeyword" class="secondary" @tap="clearSearch">清除搜索条件</button></view>
  <button v-else-if="page < pages" class="secondary" @tap="load()">加载更多作品</button>
</view></template>
<style scoped>
.search-field{display:flex;align-items:stretch;min-height:48px;margin:24rpx 0;border:1px solid var(--border);border-radius:8px;background:var(--card-surface);overflow:hidden}
.search-field:focus-within{border-color:var(--accent)}
.search-input{flex:1;width:0;min-width:0;height:48px;padding:0 12px;border:0;border-radius:0;background:transparent;color:var(--ink)}
.search-clear{display:flex;align-items:center;justify-content:center;flex:0 0 44px;width:44px;padding:0;min-height:48px;border-radius:0;background:transparent;color:var(--subtle);font-size:22px;font-weight:400}
.search-submit{display:flex;align-items:center;justify-content:center;flex:0 0 64px;width:64px;padding:0 10px;min-height:48px;border-radius:0 8px 8px 0;background:var(--ink);color:var(--paper);font-size:14px;white-space:nowrap}
.looks { padding:14px 5% 40px; font-family:var(--brand-serif); }
.masthead,.caption,.gallery { display:flex; align-items:center; }
.masthead { gap:8px; }
.headline { font-size:28px; line-height:1.35; overflow-wrap:anywhere; }
.edition { margin-left:auto; font:11px Georgia,serif; letter-spacing:.2em; color:var(--accent); }
.toggle { flex:none; background:transparent; width:44px; height:44px; min-height:44px; padding:0; margin:0; display:flex; justify-content:center; align-items:center; font-size:23px; font-weight:400; }
.toggle image { width:20px; height:20px; }
.categories { white-space:nowrap; margin:10px 0 18px; width:100%; }
.category { display:inline-block; margin:0 28px 0 0; line-height:44px; font-size:16px; }
.chosen { color:var(--accent); box-shadow:inset 0 -2px #96794b; }
.gallery { flex-wrap:wrap; align-items:flex-start; justify-content:space-between; }
.piece { width:52.5%; min-width:0; margin-bottom:20px; }
.piece.pending { opacity:0; pointer-events:none; }
.piece.small { width:43.5%; margin-top:10.5vw; }
.piece.wide { width:100%; }
.print { position:relative; background:var(--rule); }
.art,.placeholder { position:absolute; inset:0; width:100%; height:100%; display:block; }
.placeholder { display:flex; }
.metadata { display:block; font:13px/1.6 sans-serif; color:var(--subtle); }
.compare { position:absolute; bottom:6px; left:4px; font-size:10px; color:white; padding:3px; background:rgba(0,0,0,.55); }
.caption { margin-top:6px; min-height:44px; font-size:17px; }
.work-name { flex:1; min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.wide .work-name { font-size:20px; }
.search-submit[disabled]{opacity:1;background:var(--rule);color:var(--subtle)}
</style>
