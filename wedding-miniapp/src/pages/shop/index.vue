<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { request, media } from '../../lib/api'
import { money } from '../../lib/cart'
const products = ref([]), loading = ref(false), error = ref('')
const loaded = ref(false)
async function load() {
  loading.value = true; error.value = ''
  try { products.value = await request('/public/shop/products'); loaded.value = true }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
function openProduct(product) { uni.navigateTo({ url: `/pages/product/index?id=${product.id}` }) }
// 只在首次进入时请求；从详情返回时页面实例保留，直接恢复原列表与滚动位置，不再重拉、不闪 loading
onLoad(() => { if (!loaded.value) load() })
</script>
<template>
  <view class="page">
    <text class="eyebrow">TANGSHI SELECT</text>
    <text class="title">糖诗甄选</text>
    <text class="muted">彩妆产品，到店自取。</text>
    <view v-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading && !products.length" class="empty">正在读取糖诗甄选…</view>
    <view v-else-if="!products.length" class="empty">暂时没有上架的彩妆</view>
    <view v-for="product in products" :key="product.id" class="panel section product-card" @tap="openProduct(product)">
      <image v-if="product.imagePath" class="product-image" :src="media(product.imagePath)" mode="aspectFill" />
      <text class="subtitle">{{ product.name }}</text>
      <text v-if="product.subtitle || product.summary" class="muted product-intro">{{ product.subtitle || product.summary }}</text>
      <view class="product-meta">
        <text>¥{{ money(product.price) }} · 库存 {{ product.stock }}</text>
      </view>
    </view>
  </view>
</template>
<style scoped>
.product-card { padding-bottom: 24rpx; }
.product-image { width: 100%; height: 420rpx; border-radius: 12rpx; margin-bottom: 16rpx; background: #edece2; }
.product-intro { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.product-meta { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; margin-top: 12rpx; color: #817d70; font-size: 14px; }
</style>
