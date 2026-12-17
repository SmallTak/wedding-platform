<script setup>
import { ref, computed } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, media, notify } from '../../lib/api'
import { favorites, isFavorite, setFavorite, refreshFavorites } from '../../lib/favorites'
import CompareSlider from '../../components/CompareSlider.vue'
const detail = ref(null), error = ref(''), loading = ref(false)
const feedbackList = ref([])
let id
/**
 * 把详情 photos 按 compareGroup 分组配对，只保留同时有 BEFORE 与 AFTER 的妆前/妆后对，供对比滑块渲染。
 */
const comparePairs = computed(() => {
  const groups = {}
  for (const photo of detail.value?.photos || []) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!groups[photo.compareGroup]) groups[photo.compareGroup] = {}
    groups[photo.compareGroup][photo.compareRole] = photo
  }
  return Object.keys(groups).sort((a, b) => a - b).map((key) => groups[key]).filter((pair) => pair.BEFORE && pair.AFTER)
})
/**
 * 加载作品集详情（/public/mini/collections/{id}），成功后顺带加载评价列表；失败把错误文案存入 error。
 */
async function load() { loading.value = true; error.value = ''; try { detail.value = await request(`/public/mini/collections/${id}`); loadFeedback() } catch (e) { error.value = e.message } finally { loading.value = false } }
/**
 * 加载该作品集的公开评价列表，失败时置空数组不阻塞详情展示。
 */
async function loadFeedback() { try { feedbackList.value = await request(`/public/feedback/collection/${id}`) } catch (e) { feedbackList.value = [] } }
/**
 * 把 0~5 评分转成星星字符串（钳制在 0~5）。
 * @param {number} rating 评分
 * @returns {string} 如 "★★★★"
 */
function stars(rating) { return '★'.repeat(Math.max(0, Math.min(5, rating || 0))) }
/**
 * 点击图片预览：先重新拉详情拿新鲜签名链接（链接短时有效，见英文注释），再调 uni.previewImage 从点击的那张开始看。
 * @param {number} index 点击的图片下标
 */
async function preview(index) {
  try {
    // Fetch fresh signed links when opening the gallery; links are deliberately short-lived.
    detail.value = await request(`/public/mini/collections/${id}`)
    const urls = detail.value.photos.map(p => media(p.originalUrl || p.previewUrl))
    uni.previewImage({ urls, current: urls[index] })
  } catch (e) { notify(e) }
}
onLoad(options => { id = options.id; load() })
onShow(() => refreshFavorites().catch(() => {}))
onShareAppMessage(() => ({ title: detail.value?.collection.title || '糖诗美学作品集', path: `/pages/detail/index?id=${id}`, imageUrl: media(detail.value?.collection.coverPreviewUrl) }))
</script>
<template><view class="portfolio"><view class="page"><view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view><view v-else-if="loading" class="empty">正在展开这份故事…</view>
  <template v-if="detail"><text class="eyebrow">{{ detail.collection.category?.name || 'SELECTED STORY' }}</text><text class="title">{{ detail.collection.title }}</text><text class="muted">{{ detail.collection.locationText }} {{ detail.collection.eventDate }}</text><text class="terms section">{{ detail.collection.description }}</text>
    <text v-if="detail.collection.creators?.length" class="muted">作者：{{ detail.collection.creators.map(c => c.displayName).join(' / ') }}</text>
    <template v-if="comparePairs.length">
      <text class="compare-heading">妆前妆后对比</text>
      <CompareSlider v-for="(pair, index) in comparePairs" :key="index" class="compare-block" :before-url="media(pair.BEFORE.previewUrl || pair.BEFORE.originalUrl)" :after-url="media(pair.AFTER.previewUrl || pair.AFTER.originalUrl)" :line="detail.afterLine || ''" />
    </template>
    <image v-for="(photo, index) in detail.photos" :key="photo.id" class="gallery-image" :src="media(photo.previewUrl)" mode="widthFix" lazy-load @tap="preview(index)"/>
    <view v-if="feedbackList.length" class="feedback-section">
      <text class="compare-heading">客户评价</text>
      <view v-for="item in feedbackList" :key="item.id" class="feedback-item">
        <view class="feedback-head"><text class="feedback-stars">{{ stars(item.rating) }}</text><text class="feedback-name">{{ item.customerDisplayName }}</text></view>
        <text class="feedback-content">{{ item.content }}</text>
        <view v-if="item.reply" class="feedback-reply"><text class="feedback-reply-label">商家回复</text><text class="feedback-reply-content">{{ item.reply.content }}</text></view>
      </view>
    </view>
    <view class="detail-utility">
      <button class="link" :disabled="favorites.pending[detail.collection.id]" @tap="setFavorite(detail.collection.id)">{{ isFavorite(detail.collection.id) ? '♥ 已收藏' : '♡ 收藏作品' }}</button>
      <button class="link" open-type="share">分享这份作品</button>
    </view>
  </template>
</view></view></template>

<style scoped>
.detail-utility{display:flex;justify-content:flex-end;gap:12px;margin-top:12px}.detail-utility button{min-height:44px;padding:8px 4px;font-size:14px;line-height:1.5}.detail-actions{display:flex;flex-direction:column;gap:12px;margin-top:12px;padding-bottom:env(safe-area-inset-bottom)}.detail-actions button{width:100%;min-height:44px;margin:0}.compare-heading{display:block;margin:24rpx 0 12rpx;font-size:30rpx;font-weight:600;color:var(--ink)}.compare-block{margin-bottom:20rpx}
.feedback-section{margin-top:32rpx}.feedback-item{padding:20rpx 0;border-top:1px solid var(--rule)}.feedback-head{display:flex;align-items:center;gap:16rpx}.feedback-stars{color:var(--accent);font-size:26rpx;letter-spacing:2rpx}.feedback-name{color:var(--subtle);font-size:24rpx}.feedback-content{display:block;margin-top:10rpx;color:var(--ink);font-size:28rpx;line-height:1.7}.feedback-reply{margin-top:14rpx;padding:16rpx 20rpx;background:var(--surface);border-radius:12rpx}.feedback-reply-label{display:block;color:var(--accent);font-size:22rpx;font-weight:600}.feedback-reply-content{display:block;margin-top:6rpx;color:var(--subtle);font-size:26rpx;line-height:1.6}
</style>
