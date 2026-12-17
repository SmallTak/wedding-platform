<script setup>
import { computed, ref } from 'vue'
import { onShow, onReachBottom, onShareAppMessage } from '@dcloudio/uni-app'
import { request, notify } from '../../lib/api'
import { refreshFavorites } from '../../lib/favorites'
import { selections } from '../../lib/references'
import WorkCard from '../../components/WorkCard.vue'
const categories = ref([]), works = ref([]), selected = ref(null), page = ref(0), pages = ref(0), loading = ref(false), error = ref(''), keyword = ref('')
const appliedKeyword = ref('')
let generation = 0, filterKey = ''
/**
 * 作品页可用分类：有首页带入筛选时只保留筛选内的分类，否则全部的分类。
 */
const available = computed(() => selections.filter ? categories.value.filter(c => selections.filter.categoryIds.includes(c.id)) : categories.value)
/**
 * 作品列表标题：优先当前选中分类名，其次筛选子项名/分组名，最后兜底「糖诗妆造」。
 */
const resultTitle = computed(() => categories.value.find(c => c.id === selected.value)?.name
  || (selected.value === selections.filter?.categoryId && selections.filter?.categoryLabel)
  || selections.filter?.label || '糖诗妆造')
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
  if (reset) { page.value = 0; works.value = [] }
  error.value = ''; loading.value = true
  try {
    if (selections.filter && !available.value.length) { pages.value = 0; return }
    if (selected.value && !categories.value.some(category => category.id === selected.value)) { pages.value = 0; return }
    const query = `?page=${page.value}&size=12&keyword=${encodeURIComponent(appliedKeyword.value)}${selected.value ? `&categoryId=${selected.value}` : ''}`
    const result = await request(`/public/collections${query}`)
    if (sequence !== generation) return
    works.value = reset ? result.content : [...works.value, ...result.content]; pages.value = result.totalPages; page.value++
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
onShareAppMessage(() => ({ title: '糖诗美学｜糖诗妆造', path: '/pages/works/index' }))
</script>
<template><view class="portfolio"><view class="page"><text class="eyebrow">TANGSHI LOOKS</text><text class="title">{{ resultTitle }}</text><text class="muted">糖诗妆造，看我们的作品。</text>
  <view v-if="selections.filter" class="row spread"><text class="muted">已按服务筛选案例</text><button class="link" @tap="clear">查看全部分类</button></view>
  <view class="search-field">
    <input v-model="keyword" class="search-input" placeholder="搜索妆造" aria-label="搜索妆造" confirm-type="search" @confirm="confirmSearch"/>
    <button v-if="keyword" class="search-clear" aria-label="清空搜索" @tap="clearSearch">×</button>
    <button class="search-submit" aria-label="搜索作品" :disabled="loading && keyword.trim() === appliedKeyword" @tap="search">搜索</button>
  </view>
  <view v-if="available.length > 1" class="chips"><view v-if="!selections.filter" class="chip" :class="{ active: !selected }" @tap="select(null)">全部</view><view v-for="category in available" :key="category.id" class="chip" :class="{ active: selected === category.id }" @tap="select(category.id)">{{ category.name }}</view></view>
  <WorkCard v-for="work in works" :key="work.id" :work="work"/>
  <view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="retry">重试</button></view>
  <view v-else-if="loading" class="empty">正在加载作品…</view><view v-else-if="!works.length" class="empty">{{ appliedKeyword ? '没有找到相关作品，试试其他关键词。' : (selected || selections.filter) ? '这类作品正在整理' : '暂时没有符合条件的作品' }}<button v-if="appliedKeyword" class="secondary" @tap="clearSearch">清除搜索条件</button></view>
  <button v-else-if="page < pages" class="secondary" @tap="load()">加载更多作品</button>
</view></view></template>
<style scoped>
.search-field{display:flex;align-items:stretch;min-height:48px;margin:24rpx 0;border:1px solid #d9d8d4;border-radius:8px;background:#fff;overflow:hidden}
.search-field:focus-within{border-color:var(--accent)}
.search-input{flex:1;width:0;min-width:0;height:48px;padding:0 12px;border:0;border-radius:0;background:transparent;color:var(--ink)}
.search-clear{display:flex;align-items:center;justify-content:center;flex:0 0 44px;width:44px;padding:0;min-height:48px;border-radius:0;background:transparent;color:var(--subtle);font-size:22px;font-weight:400}
.search-submit{display:flex;align-items:center;justify-content:center;flex:0 0 64px;width:64px;padding:0 10px;min-height:48px;border-radius:0 8px 8px 0;background:var(--ink);color:var(--paper);font-size:14px;white-space:nowrap}
.chips{margin-top:0}
.search-submit[disabled]{opacity:1;background:var(--rule);color:var(--subtle)}
</style>
