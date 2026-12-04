<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request, media } from '../../lib/api'
import { cartCount, addToCart, openCart, money } from '../../lib/cart'
const products = ref([]), loading = ref(false), error = ref('')
async function load() {
  loading.value = true; error.value = ''
  try { products.value = await request('/public/shop/products') }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
function openProduct(product) { uni.navigateTo({ url: `/pages/product/index?id=${product.id}` }) }
onShow(load)
</script>
<template>
  <view class="page">
    <text class="eyebrow">TANGSHI SELECT</text>
    <text class="title">糖诗甄选</text>
    <view class="row spread">
      <text class="muted">彩妆产品，到店自取。</text>
      <button class="link cart-entry" @tap="openCart">购物车{{ cartCount() ? `（${cartCount()}）` : '' }}</button>
    </view>
    <view v-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading" class="empty">正在读取糖诗甄选…</view>
    <view v-else-if="!products.length" class="empty">暂时没有上架的彩妆</view>
    <view v-for="product in products" :key="product.id" class="panel section product-card" @tap="openProduct(product)">
      <image v-if="product.imagePath" class="product-image" :src="media(product.imagePath)" mode="aspectFill" />
      <text class="subtitle">{{ product.name }}</text>
      <text v-if="product.subtitle || product.summary" class="muted product-intro">{{ product.subtitle || product.summary }}</text>
      <view class="product-meta">
        <text>¥{{ money(product.price) }} · 库存 {{ product.stock }}</text>
        <view class="product-actions">
          <button class="secondary add-cart" @tap.stop="addToCart(product)">加购物车</button>
          <text class="product-more">查看</text>
        </view>
      </view>
    </view>
  </view>
</template>
<style scoped>
.product-card { padding-bottom: 24rpx; }
.product-image { width: 100%; height: 420rpx; border-radius: 12rpx; margin-bottom: 16rpx; background: #edece2; }
.product-intro { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.product-meta { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; margin-top: 12rpx; color: #817d70; font-size: 14px; }
.product-more { color: #294e43; }
.cart-entry { flex-shrink: 0; }
.product-actions { display: flex; align-items: center; gap: 16rpx; }
.add-cart { min-height: 56rpx; padding: 8rpx 22rpx; font-size: 13px; }
</style>
