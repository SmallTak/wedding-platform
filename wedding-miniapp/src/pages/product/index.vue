<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, media, ensureLogin, notify, payShopOrder } from '../../lib/api'
import { addToCart, money } from '../../lib/cart'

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

// 支付前请求一次订阅授权，支付成功后才能收到订单通知；拒绝也不影响支付。
async function requestSubscribeAuth() {
  // #ifdef MP-WEIXIN
  try {
    const subscription = await request('/customer/shop/notify/subscription', 'GET', null, true)
    if (subscription?.templateId) {
      await new Promise((resolve) => uni.requestSubscribeMessage({
        tmplIds: [subscription.templateId],
        complete: resolve,
      }))
    }
  } catch (e) { /* 授权失败不阻塞下单 */ }
  // #endif
}

async function buyNow() {
  if (busy.value || !product.value || product.value.stock < 1) return
  busy.value = true
  let order = null
  try {
    await ensureLogin()
    await requestSubscribeAuth()
    order = await request('/customer/shop/orders', 'POST', {
      items: [{ productId: product.value.id, quantity: 1 }],
    }, true)
    await payShopOrder(order.id)
    uni.showModal({
      title: '支付成功',
      content: `订单 ${order.orderNo} 已支付，赠送积分已到账。`,
      showCancel: false,
      success: () => uni.redirectTo({ url: `/pages/shop-order/index?id=${order.id}` }),
    })
  } catch (e) {
    if (order) {
      uni.showModal({
        title: '订单已生成',
        content: `${e?.message || '支付未完成'}。订单 ${order.orderNo} 已保存，可在「我的订单」继续支付。`,
        showCancel: false,
      })
    } else {
      notify(e)
    }
  } finally { busy.value = false }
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
        <text class="amount">¥{{ money(product.price) }}</text>
        <text class="muted stock">库存 {{ product.stock }}</text>
      </view>
      <text class="muted">可加入购物车或立即支付，微信支付成功后按金额赠送积分。</text>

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
        <text class="buy-points">¥{{ money(product.price) }}</text>
        <text class="muted small">微信支付</text>
      </view>
      <view class="buy-actions">
        <button class="secondary add-cart" :disabled="busy || product.stock < 1" @tap="addToCart(product)">{{ product.stock < 1 ? '暂无库存' : '加购物车' }}</button>
        <button class="primary buy-now" :disabled="busy || product.stock < 1" :loading="busy" @tap="buyNow">立即支付</button>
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
.buy-actions { display: flex; gap: 12rpx; flex-shrink: 0; }
.add-cart, .buy-now { min-width: 154rpx; padding-left: 18rpx; padding-right: 18rpx; }
</style>
