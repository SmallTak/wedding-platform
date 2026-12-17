<script setup>
import { computed, ref, watch } from 'vue'
import { onShow, onReachBottom } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { refreshFavorites, setFavorite, favorites } from '../../lib/favorites'
import { browse } from '../../lib/references'
import WorkCard from '../../components/WorkCard.vue'
const items = ref([]), total = ref(0), page = ref(0), pages = ref(0), loading = ref(false), error = ref('')
// 灵感册进度：攒满 6 件生成（与官网口径一致）；收藏总数取全局 ids，不受分类筛选影响
const INSPIRATION_MIN = 6
/**
 * 收藏总数（不受分类筛选影响）：全局 ids 已加载时用 ids 长度，否则用收藏接口的 total。
 */
const savedCount = computed(() => favorites.loaded ? favorites.ids.length : total.value)
/**
 * 灵感册是否已攒满（收藏数 >= 6）可生成。
 */
const inspirationReady = computed(() => savedCount.value >= INSPIRATION_MIN)
/**
 * 距生成灵感册还差几件收藏（最低 0）。
 */
const inspirationLeft = computed(() => Math.max(INSPIRATION_MIN - savedCount.value, 0))
/**
 * 灵感册进度百分比（0~100 整数，封顶 100），供进度条宽度使用。
 */
const inspirationPercent = computed(() => Math.min(Math.round(savedCount.value / INSPIRATION_MIN * 100), 100))
const categories = ref([]), categoryId = ref(null)
let generation = 0
watch(() => session.generation, () => { generation++; items.value = []; total.value = 0; error.value = ''; loading.value = false }, { flush: 'sync' })
/**
 * 分页加载我的收藏（每页 20，可按分类过滤）：reset 时从第一页重拉；用 generation+登录代次双重校验，换号/新一轮加载后丢弃旧结果。
 * @param {boolean} [reset] 是否重置到第一页
 */
async function load(reset = false) {
  if (!session.token || (loading.value && !reset)) return
  const sequence = reset ? ++generation : generation, ownerGeneration = session.generation
  if (reset) { page.value = 0; items.value = []; total.value = 0 }
  loading.value = true; error.value = ''
  try {
    const categoryQuery = categoryId.value ? `&categoryId=${categoryId.value}` : ''
    const data = await request(`/customer/favorites?page=${page.value}&size=20${categoryQuery}`, 'GET', undefined, true)
    if (sequence !== generation || ownerGeneration !== session.generation) return
    items.value = reset ? data.content : [...items.value, ...data.content]; total.value = data.totalElements; pages.value = data.totalPages; page.value++
  } catch (e) { if (sequence === generation) error.value = e.message } finally { if (sequence === generation) loading.value = false }
}
/**
 * 加载作品分类列表供筛选 chips 使用，失败时置空。
 */
async function loadCategories() { try { categories.value = await request('/public/content/categories') } catch { categories.value = [] } }
/**
 * 切换收藏筛选分类并重新从第一页加载。
 * @param {number|string|null} id 分类 id，null 表示全部
 */
function pickCategory(id) { categoryId.value = id; load(true) }
/**
 * 页面显示时初始化：未登录直接返回；已登录并行加载收藏列表、全局收藏 ids 与分类。
 */
async function initialize() { if (!session.token) return; await Promise.all([load(true), refreshFavorites().catch(notify), loadCategories()]) }
/**
 * 未登录状态点登录：走微信登录后重新初始化收藏页。
 */
async function signIn() { try { await ensureLogin(); await initialize() } catch (e) { notify(e) } }
/**
 * 取消收藏某作品，成功后刷新收藏列表。
 * @param {number|string} id 作品 id
 */
async function remove(id) { if (await setFavorite(id, false)) await load(true) }
onShow(initialize)
onReachBottom(() => { if (page.value < pages.value) load() })
</script>
<template><view class="page"><text class="eyebrow">SAVED FOR SOMEDAY</text><text class="title">收藏作品 <text v-if="session.token" class="muted">{{ total }} 份喜欢，慢慢构想</text></text>
  <view v-if="!session.token" class="empty">{{ session.notice || '登录后，喜欢的作品会跟随你的账号保存。' }}<button class="primary" @tap="signIn">微信登录</button></view>
  <template v-else>
  <view class="inspiration-progress">
    <view class="inspiration-head">
      <text class="inspiration-title">灵感册</text>
      <text class="inspiration-count">{{ savedCount }} / {{ INSPIRATION_MIN }} 件</text>
    </view>
    <view class="inspiration-bar"><view class="inspiration-fill" :style="{ width: inspirationPercent + '%' }"></view></view>
    <text v-if="inspirationReady" class="inspiration-note">已攒满 {{ INSPIRATION_MIN }} 件，你的灵感册已生成，去官网收藏页可生成分享图</text>
    <text v-else-if="!savedCount" class="inspiration-note">灵感册还是空的</text>
    <text v-else class="inspiration-note">已收藏 {{ savedCount }} 件，再收藏 {{ inspirationLeft }} 件生成灵感册</text>
  </view>
  <view v-if="categories.length" class="chips">
    <button class="chip" :class="{ active: !categoryId }" @tap="pickCategory(null)">全部</button>
    <button v-for="category in categories" :key="category.id" class="chip" :class="{ active: categoryId === category.id }" @tap="pickCategory(category.id)">{{ category.name }}</button>
  </view>
  <view v-for="item in items" :key="item.collectionId" class="favorite-item">
    <WorkCard v-if="item.available" :work="item.collection" :show-favorite="false"/>
    <view v-else class="unavailable"><text class="subtitle">这份作品暂不可查看</text><text class="muted">作品可能已下架或调整了访问权限。</text></view>
    <view class="favorite-actions"><button class="link remove-favorite" :disabled="favorites.pending[item.collectionId]" @tap="remove(item.collectionId)">取消收藏</button></view>
  </view>
  <view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="load(!items.length)">重试</button></view>
  <view v-else-if="loading" class="empty">正在整理你的收藏…</view>
  <view v-else-if="!items.length" class="empty"><text class="empty-symbol">♡</text><text>灵感册还是空的。</text><button class="secondary" @tap="browse()">去看糖诗妆造</button></view>
  <button v-else-if="page < pages" class="secondary" @tap="load()">加载更多收藏</button>
  </template>
</view></template>
<style scoped>
.inspiration-progress{margin:28rpx 0 8rpx;padding:28rpx;background:var(--card-surface);border:1rpx solid var(--rule);border-radius:12rpx}
.inspiration-head{display:flex;justify-content:space-between;align-items:baseline}
.inspiration-title{font-size:30rpx;letter-spacing:4rpx;color:var(--ink)}
.inspiration-count{font-size:24rpx;color:var(--accent)}
.inspiration-bar{margin-top:18rpx;height:10rpx;border-radius:5rpx;background:var(--surface);overflow:hidden}
.inspiration-fill{height:100%;background:var(--gold);border-radius:5rpx;transition:width .4s ease}
.inspiration-note{display:block;margin-top:16rpx;font-size:24rpx;line-height:1.7;color:var(--subtle)}
.favorite-item{background:var(--card-surface);border-radius:12rpx;overflow:hidden;margin:28rpx 0}.reference-summary{margin:24rpx 0;padding:24rpx;background:var(--rule);border-radius:12rpx}.reference-summary .muted{margin-bottom:12px}.favorite-actions{display:flex;align-items:center;gap:8px;padding:0 26rpx 20rpx}.favorite-actions .reference-button{flex:1;min-width:0;min-height:44px;padding:8px;font-size:13px}.favorite-actions .remove-favorite{flex:0 0 72px;min-height:44px;margin-left:auto;padding:8px 0;font-size:13px}.unavailable{padding:30rpx}.empty-symbol{display:block;font-size:80rpx;color:var(--accent);margin-bottom:20rpx}
</style>
