<script setup>
import { computed, ref } from 'vue'
import { cart, cartTotalAmount, money, setCartQuantity, removeFromCart, clearCart } from '../../lib/cart'
import { request, ensureLogin, notify, media } from '../../lib/api'

const busy = ref(false)
const totalAmount = computed(() => cartTotalAmount())
const totalCount = computed(() => cart.items.reduce((sum, item) => sum + item.quantity, 0))

function change(item, delta) {
  setCartQuantity(item.productId, item.quantity + delta)
}

function openShop() { uni.switchTab({ url: '/pages/shop/index' }) }

function submit() {
  if (busy.value || !cart.items.length) return
  uni.showModal({
    title: '提交咨询',
    content: `把购物车 ${totalCount.value} 件商品（共 ¥${money(totalAmount.value)}）发给糖诗顾问？提交不付款，顾问会主动联系你确认，确认后线下支付。`,
    success: async (result) => {
      if (!result.confirm) return
      busy.value = true
      try {
        await ensureLogin()
        const inquiry = await request('/customer/shop/inquiries', 'POST', {
          items: cart.items.map(item => ({ productId: item.productId, quantity: item.quantity })),
        }, true)
        clearCart()
        uni.showModal({
          title: '已提交',
          content: `咨询单 ${inquiry.orderNo} 已收到，糖诗顾问会尽快联系你。`,
          showCancel: false,
          success: () => uni.redirectTo({ url: `/pages/cart-inquiry/index?id=${inquiry.id}` }),
        })
      } catch (e) { notify(e) }
      finally { busy.value = false }
    },
  })
}
</script>

<template>
  <view class="page cart-page">
    <text class="eyebrow">CART</text>
    <text class="title">购物车</text>
    <text class="muted">提交不付款，糖诗顾问会主动联系你确认，确认后线下支付。</text>

    <view v-if="!cart.items.length" class="empty">
      购物车还是空的。去糖诗甄选看看喜欢的彩妆。
      <button class="secondary" @tap="openShop">去看看</button>
    </view>

    <template v-else>
      <view v-for="item in cart.items" :key="item.productId" class="panel section cart-row">
        <image v-if="item.imagePath" class="cart-image" :src="media(item.imagePath)" mode="aspectFill" />
        <view v-else class="cart-image cart-image-empty">糖</view>
        <view class="cart-copy">
          <text class="subtitle cart-name">{{ item.name }}</text>
          <text class="muted">¥{{ money(item.price) }} · 小计 ¥{{ money(item.price * item.quantity) }}</text>
          <view class="qty-row">
            <button class="qty-btn" @tap="change(item, -1)">−</button>
            <text class="qty-value">{{ item.quantity }}</text>
            <button class="qty-btn" @tap="change(item, 1)">+</button>
            <button class="link remove" @tap="removeFromCart(item.productId)">删除</button>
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
        <text class="muted small">提交不付款</text>
      </view>
      <button class="primary buy" :disabled="busy" :loading="busy" @tap="submit">提交咨询</button>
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
