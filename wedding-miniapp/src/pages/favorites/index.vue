<script setup>
import { ref, watch } from 'vue'
import { onShow, onReachBottom } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { refreshFavorites, setFavorite, favorites } from '../../lib/favorites'
import { browse } from '../../lib/references'
import WorkCard from '../../components/WorkCard.vue'
const items = ref([]), total = ref(0), page = ref(0), pages = ref(0), loading = ref(false), error = ref('')
const categories = ref([]), categoryId = ref(null)
let generation = 0
watch(() => session.generation, () => { generation++; items.value = []; total.value = 0; error.value = ''; loading.value = false }, { flush: 'sync' })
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
async function loadCategories() { try { categories.value = await request('/public/content/categories') } catch { categories.value = [] } }
function pickCategory(id) { categoryId.value = id; load(true) }
async function initialize() { if (!session.token) return; await Promise.all([load(true), refreshFavorites().catch(notify), loadCategories()]) }
async function signIn() { try { await ensureLogin(); await initialize() } catch (e) { notify(e) } }
async function remove(id) { if (await setFavorite(id, false)) await load(true) }
onShow(initialize)
onReachBottom(() => { if (page.value < pages.value) load() })
</script>
<template><view class="page"><text class="eyebrow">SAVED FOR SOMEDAY</text><text class="title">收藏作品 <text v-if="session.token" class="muted">{{ total }} 份喜欢，慢慢构想</text></text>
  <view v-if="!session.token" class="empty">{{ session.notice || '登录后，喜欢的作品会跟随你的账号保存。' }}<button class="primary" @tap="signIn">微信登录</button></view>
  <template v-else>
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
  <view v-else-if="!items.length" class="empty"><text class="empty-symbol">♡</text><text>还没有收藏，先去发现一份喜欢。</text><button class="secondary" @tap="browse()">去看糖诗妆造</button></view>
  <button v-else-if="page < pages" class="secondary" @tap="load()">加载更多收藏</button>
  </template>
</view></template>
<style scoped>
.favorite-item{background:#fffef9;border-radius:12rpx;overflow:hidden;margin:28rpx 0}.reference-summary{margin:24rpx 0;padding:24rpx;background:#edece2;border-radius:12rpx}.reference-summary .muted{margin-bottom:12px}.favorite-actions{display:flex;align-items:center;gap:8px;padding:0 26rpx 20rpx}.favorite-actions .reference-button{flex:1;min-width:0;min-height:44px;padding:8px;font-size:13px}.favorite-actions .remove-favorite{flex:0 0 72px;min-height:44px;margin-left:auto;padding:8px 0;font-size:13px}.unavailable{padding:30rpx}.empty-symbol{display:block;font-size:80rpx;color:#857b67;margin-bottom:20rpx}
</style>
