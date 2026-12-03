<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, ensureLogin, notify, media } from '../../lib/api'
import { addToCart } from '../../lib/cart'

const product = ref(null)
const loading = ref(false)
const error = ref('')
const busy = ref(false)
let productId = ''

const images = computed(() => {
  const item = product.value
  if (!item) return []
  if (item.imagePaths?.length) return item.imagePaths
  return item.imagePath ? [item.imagePath] : []
})

async function load() {
  if (!productId) return
  loading.value = true
  error.value = ''
  try { product.value = await request(`/public/shop/products/${productId}`) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}

function preview(index) {
  const urls = images.value.map(path => media(path)).filter(Boolean)
  if (!urls.length) return
  uni.previewImage({ current: urls[index] || urls[0], urls })
}

function redeem() {
  const item = product.value
  if (!item || busy.value || item.stock < 1) return
  uni.showModal({
    title: '确认兑换',
    content: `使用 ${item.pointsPrice} 积分兑换「${item.name}」。每件限兑 1 份，到店自取。`,
    success: async (result) => {
      if (!result.confirm) return
      busy.value = true
      try {
        await ensureLogin()
        const order = await request('/customer/shop/redemptions', 'POST', { productId: item.id }, true)
        await load()
        uni.showModal({
          title: '兑换成功',
          content: `取货码 ${order.pickupCode}。到店出示即可，未取货前可以取消。`,
          showCancel: false,
          success: () => uni.navigateTo({ url: '/pages/redemptions/index' }),
        })
      } catch (e) { notify(e) }
      finally { busy.value = false }
    },
  })
}

onLoad((query) => { productId = query.id || ''; load() })
onShow(() => { if (product.value) load() })
onShareAppMessage(() => ({
  title: product.value?.name ? `${product.value.name}｜糖诗甄选` : '糖诗甄选',
  path: `/pages/product/index?id=${productId}`,
}))
</script>

<template>
  <view class="page product-page">
    <view v-if="loading && !product" class="empty">正在准备这件彩妆…</view>
    <view v-else-if="error && !product" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
    <template v-else-if="product">
      <swiper v-if="images.length" class="gallery" :indicator-dots="images.length > 1" indicator-color="rgba(255,254,249,.45)" indicator-active-color="#fffef9" :circular="images.length > 1" :autoplay="images.length > 1" interval="4200">
        <swiper-item v-for="(path, index) in images" :key="path">
          <image :src="media(path)" mode="aspectFill" @tap="preview(index)" />
        </swiper-item>
      </swiper>
      <view v-else class="gallery placeholder">糖诗甄选</view>

      <text v-if="product.subtitle" class="eyebrow">{{ product.subtitle }}</text>
      <text class="title">{{ product.name }}</text>
      <view class="price-row">
        <text class="amount">{{ product.pointsPrice }}</text>
        <text class="price-unit">积分</text>
        <text class="muted stock">库存 {{ product.stock }}</text>
      </view>
      <text class="muted">每件限兑 1 份，到店自取。</text>

      <view v-if="product.specification" class="detail-line"><text>规格</text><text>{{ product.specification }}</text></view>
      <view v-if="product.summary" class="block">
        <text class="subtitle">简介</text>
        <text class="terms">{{ product.summary }}</text>
      </view>
      <view v-if="product.description" class="block">
        <text class="subtitle">详情</text>
        <text class="terms">{{ product.description }}</text>
      </view>
      <view v-if="product.usageNote" class="block">
        <text class="subtitle">使用说明</text>
        <text class="terms">{{ product.usageNote }}</text>
      </view>
    </template>

    <view v-if="product" class="buybar">
      <view>
        <text class="buy-points">{{ product.pointsPrice }} 积分</text>
        <text class="muted small">到店自取</text>
      </view>
      <view class="buy-actions">
        <button class="secondary add-cart" @tap="addToCart(product)">加购物车</button>
        <button class="primary buy" :disabled="busy || product.stock < 1" @tap="redeem">{{ product.stock < 1 ? '暂无库存' : '兑换 1 件' }}</button>
      </view>
    </view>
  </view>
</template>

<style scoped>
.product-page { padding-bottom: calc(150rpx + env(safe-area-inset-bottom)); }
.gallery { height: 750rpx; margin: -40rpx -36rpx 28rpx; background: #e8e4d8; }
.gallery image { width: 100%; height: 750rpx; display: block; }
.price-row { display: flex; align-items: baseline; gap: 10rpx; margin: 8rpx 0 16rpx; }
.price-row .amount { line-height: 1; }
.price-unit { color: #294e43; font-size: 14px; }
.stock { margin-left: auto; }
.block { margin-top: 36rpx; }
.block .subtitle { margin-bottom: 8rpx; }
.buybar {
  position: fixed; left: 0; right: 0; bottom: 0; z-index: 5;
  display: flex; align-items: center; justify-content: space-between; gap: 24rpx;
  padding: 18rpx 36rpx calc(18rpx + env(safe-area-inset-bottom));
  background: #fffef9; border-top: 1px solid #e7e2d6;
}
.buy-points { display: block; font-family: serif; font-size: 22px; line-height: 1.2; color: #294e43; }
.buy { flex: 0 0 auto; min-width: 200rpx; }
.buy-actions { display: flex; gap: 16rpx; flex-shrink: 0; }
.add-cart { min-width: 170rpx; }
</style>
