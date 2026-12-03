<script setup>
import { ref, computed } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, media, notify } from '../../lib/api'
import { favorites, isFavorite, setFavorite, refreshFavorites } from '../../lib/favorites'
import CompareSlider from '../../components/CompareSlider.vue'
const detail = ref(null), error = ref(''), loading = ref(false)
let id
const comparePairs = computed(() => {
  const groups = {}
  for (const photo of detail.value?.photos || []) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!groups[photo.compareGroup]) groups[photo.compareGroup] = {}
    groups[photo.compareGroup][photo.compareRole] = photo
  }
  return Object.keys(groups).sort((a, b) => a - b).map((key) => groups[key]).filter((pair) => pair.BEFORE && pair.AFTER)
})
async function load() { loading.value = true; error.value = ''; try { detail.value = await request(`/public/mini/collections/${id}`) } catch (e) { error.value = e.message } finally { loading.value = false } }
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
<template><view class="page"><view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view><view v-else-if="loading" class="empty">正在展开这份故事…</view>
  <template v-if="detail"><text class="eyebrow">{{ detail.collection.category?.name || 'SELECTED STORY' }}</text><text class="title">{{ detail.collection.title }}</text><text class="muted">{{ detail.collection.locationText }} {{ detail.collection.eventDate }}</text><text class="terms section">{{ detail.collection.description }}</text>
    <text v-if="detail.collection.creators?.length" class="muted">创作团队：{{ detail.collection.creators.map(c => c.displayName).join(' / ') }}</text>
    <template v-if="comparePairs.length">
      <text class="compare-heading">妆前妆后对比</text>
      <CompareSlider v-for="(pair, index) in comparePairs" :key="index" class="compare-block" :before-url="media(pair.BEFORE.previewUrl || pair.BEFORE.originalUrl)" :after-url="media(pair.AFTER.previewUrl || pair.AFTER.originalUrl)" />
    </template>
    <image v-for="(photo, index) in detail.photos" :key="photo.id" class="gallery-image" :src="media(photo.previewUrl)" mode="widthFix" lazy-load @tap="preview(index)"/>
    <view class="detail-utility">
      <button class="link" :disabled="favorites.pending[detail.collection.id]" @tap="setFavorite(detail.collection.id)">{{ isFavorite(detail.collection.id) ? '♥ 已收藏' : '♡ 收藏作品' }}</button>
      <button class="link" open-type="share">分享这份作品</button>
    </view>
  </template>
</view></template>

<style scoped>
.detail-utility{display:flex;justify-content:flex-end;gap:12px;margin-top:12px}.detail-utility button{min-height:44px;padding:8px 4px;font-size:14px;line-height:1.5}.detail-actions{display:flex;flex-direction:column;gap:12px;margin-top:12px;padding-bottom:env(safe-area-inset-bottom)}.detail-actions button{width:100%;min-height:44px;margin:0}.compare-heading{display:block;margin:24rpx 0 12rpx;font-size:30rpx;font-weight:600;color:#1c211d}.compare-block{margin-bottom:20rpx}
</style>
