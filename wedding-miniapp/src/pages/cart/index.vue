<script setup>
import { computed, ref } from 'vue'
import { cart, cartTotalAmount, money, setCartQuantity, removeFromCart, clearCart } from '../../lib/cart'
import { request, ensureLogin, notify, media, payShopOrder } from '../../lib/api'

const busy = ref(false)
const totalAmount = computed(() => cartTotalAmount())
const totalCount = computed(() => cart.items.reduce((sum, item) => sum + item.quantity, 0))

function change(item, delta) {
  setCartQuantity(item.productId, item.quantity + delta, item.variantId || null)
}

function openShop() { uni.switchTab({ url: '/pages/shop/index' }) }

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

async function submit() {
  if (busy.value || !cart.items.length) return
  busy.value = true
  try {
    await ensureLogin()
    await requestSubscribeAuth()
    const order = await request('/customer/shop/orders', 'POST', {
      items: cart.items.map(item => ({ productId: item.productId, variantId: item.variantId || null, quantity: item.quantity })),
    }, true)
    clearCart()
    try {
      await payShopOrder(order.id)
      uni.showModal({
        title: '支付成功',
        content: `订单 ${order.orderNo} 已支付，赠送积分已到账。`,
        showCancel: false,
        success: () => uni.redirectTo({ url: `/pages/shop-order/index?id=${order.id}` }),
      })
    } catch (e) {
      uni.showModal({
        title: '订单已生成',
        content: `${e?.message || '支付未完成'}。订单 ${order.orderNo} 已保存，可在订单详情继续支付。`,
        showCancel: false,
        success: () => uni.redirectTo({ url: `/pages/shop-order/index?id=${order.id}` }),
      })
    }
  } catch (e) { notify(e) }
  finally { busy.value = false }
}
</script>

<template>
  <view class="page cart-page">
    <text class="eyebrow">CART</text>
    <text class="title">购物车</text>
    <text class="muted">结算后微信支付，支付成功按金额赠送积分。</text>

    <view v-if="!cart.items.length" class="empty">
      购物车还是空的。去糖诗甄选看看喜欢的彩妆。
      <button class="secondary" @tap="openShop">去看看</button>
    </view>

    <template v-else>
      <view v-for="item in cart.items" :key="item.productId + '-' + (item.variantId || '')" class="panel section cart-row">
        <image v-if="item.imagePath" class="cart-image" :src="media(item.imagePath)" mode="aspectFill" />
        <view v-else class="cart-image cart-image-empty">糖</view>
        <view class="cart-copy">
          <text class="subtitle cart-name">{{ item.name }}</text>
          <text v-if="item.variantName" class="muted variant-name">{{ item.variantName }}</text>
          <text class="muted">¥{{ money(item.price) }} · 小计 ¥{{ money(item.price * item.quantity) }}</text>
          <view class="qty-row">
            <button class="qty-btn" @tap="change(item, -1)">−</button>
            <text class="qty-value">{{ item.quantity }}</text>
            <button class="qty-btn" @tap="change(item, 1)">+</button>
            <button class="link remove" @tap="removeFromCart(item.productId, item.variantId || null)">删除</button>
          </view>
        </view>
      </view>

      <view class="panel section total-row">
        <text class="muted">共 {{ totalCount }} 件</text>
        <text class="amount">¥{{ money(totalAmount) }}</text>
      </view>
    </template>

    <view v-if="cart.items.length" class="buybar">
      <view>
        <text class="buy-points">¥{{ money(totalAmount) }}</text>
        <text class="muted small">支付成功赠积分</text>
      </view>
      <button class="primary buy" :disabled="busy" :loading="busy" @tap="submit">去结算</button>
    </view>
  </view>
</template>

<style scoped>
.cart-page { padding-bottom: calc(150rpx + env(safe-area-inset-bottom)); }
.cart-row { display: flex; gap: 24rpx; align-items: flex-start; }
.cart-image { width: 160rpx; height: 160rpx; border-radius: 12rpx; background: #edece2; flex-shrink: 0; }
.cart-image-empty { display: flex; align-items: center; justify-content: center; color: #294e43; font-family: serif; }
.cart-copy { flex: 1; min-width: 0; }
.cart-name { margin-top: 0; }
.variant-name { display: block; margin-top: 4rpx; }
.qty-row { display: flex; align-items: center; gap: 16rpx; margin-top: 16rpx; }
.qty-btn { width: 64rpx; height: 64rpx; min-height: 64rpx; padding: 0; border-radius: 50%; background: #ece9de; color: #294e43; font-size: 18px; line-height: 1; display: flex; align-items: center; justify-content: center; }
.qty-value { min-width: 48rpx; text-align: center; font-size: 16px; }
.remove { margin-left: auto; }
.total-row { display: flex; align-items: center; justify-content: space-between; }
.buybar {
  position: fixed; left: 0; right: 0; bottom: 0; z-index: 5;
  display: flex; align-items: center; justify-content: space-between; gap: 24rpx;
  padding: 18rpx 36rpx calc(18rpx + env(safe-area-inset-bottom));
  background: #fffef9; border-top: 1px solid #e7e2d6;
}
.buy-points { display: block; font-family: serif; font-size: 22px; line-height: 1.2; color: #294e43; }
.buy { flex: 0 0 auto; min-width: 240rpx; }
</style>
