<script setup>
import { media } from '../lib/api'
import { favorites, isFavorite, setFavorite } from '../lib/favorites'
defineProps({ work: { type: Object, required: true }, showFavorite: { type: Boolean, default: true }, compact: { type: Boolean, default: false } })
/**
 * 点击卡片跳转到作品详情页。
 * @param {number|string} id 作品 id
 */
function open(id) { uni.navigateTo({ url: `/pages/detail/index?id=${id}` }) }
</script>
<template><view class="work-card" :class="{ compact }" @tap="open(work.id)"><view class="work-image-wrap"><image v-if="work.coverPreviewUrl" class="work-image" :src="media(work.coverPreviewUrl)" mode="aspectFill" lazy-load/><view v-else class="work-image placeholder">糖诗美学</view><text v-if="work.hasCompare" class="compare-badge">妆前妆后对比</text></view><view class="work-caption"><view class="work-heading"><text class="eyebrow">{{ work.category?.name || '精选作品' }}</text><button v-if="showFavorite" class="favorite-button" :class="{ saved: isFavorite(work.id) }" :disabled="favorites.pending[work.id]" :aria-label="isFavorite(work.id) ? '取消收藏' : '收藏作品'" @tap.stop="setFavorite(work.id)">{{ isFavorite(work.id) ? '♥ 已收藏' : '♡ 收藏' }}</button></view><text class="work-title">{{ work.title }}</text><text class="muted">{{ work.locationText || '每一种心意，都值得被认真呈现' }}</text></view></view></template>
<style scoped>
.work-card { background:var(--card-surface,#fffef9); }
.work-image { background:var(--rule,#e8e4d8); }
.work-heading .eyebrow { color:var(--accent,#857b67); }
.work-caption .muted,.work-image.placeholder { color:var(--subtle,#817d70); }
.work-image-wrap{position:relative}.compare-badge{position:absolute;left:16rpx;bottom:16rpx;z-index:2;padding:6rpx 16rpx;border-radius:999rpx;background:var(--photo-label,rgba(24,51,40,.85));color:var(--paper,#fffdf8);font-size:20rpx}.work-heading{display:flex;align-items:center;justify-content:space-between;gap:14rpx}.work-heading .eyebrow{margin:0;min-width:0;flex:1;letter-spacing:1px}.favorite-button{flex-shrink:0}.favorite-button{padding:8rpx 0 8rpx 16rpx;background:transparent;color:var(--subtle,#817d70);font-size:13px;white-space:nowrap}.favorite-button.saved{color:var(--accent,#8A7A52)}.compact .work-image{height:310rpx}.compact .work-caption{padding:18rpx 22rpx}.compact .work-title{font-size:16px;margin-bottom:4rpx}.work-card.compact{margin-bottom:18rpx}.compact .work-caption > .muted{display:none}</style>
