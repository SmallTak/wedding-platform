<script setup>
import { ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { request, ensureLogin, notify, media, payShopOrder } from '../../lib/api'
import { money } from '../../lib/cart'

const order = ref(null)
const loading = ref(false)
const error = ref('')
const busy = ref(false)
let orderId = ''
const labels = { UNPAID: '待支付', PAID: '已支付', COMPLETED: '已完成', CANCELLED: '已取消' }

async function load() {
  if (!orderId) return
  loading.value = true
  error.value = ''
  try {
    await ensureLogin()
    // 打开详情时主动查一次支付状态（回调未到时的兜底）
    order.value = await request(`/customer/shop/orders/${orderId}/sync`, 'POST', {}, true)
  } catch (e) {
    try {
      order.value = await request(`/customer/shop/orders/${orderId}`, 'GET', null, true)
    } catch (e2) { error.value = e2.message }
  } finally { loading.value = false }
}

async function pay() {
  if (busy.value || !order.value) return
  busy.value = true
  try {
    order.value = await payShopOrder(order.value.id)
    uni.showToast({ title: '支付成功', icon: 'success' })
  } catch (e) { notify(e) }
  finally { busy.value = false }
}

function cancel() {
  if (busy.value || !order.value) return
  uni.showModal({
    title: '取消订单',
    content: `取消订单 ${order.value.orderNo}？`,
    success: async (result) => {
      if (!result.confirm) return
      busy.value = true
      try {
        order.value = await request(`/customer/shop/orders/${order.value.id}/cancel`, 'POST', {}, true)
      } catch (e) { notify(e) }
      finally { busy.value = false }
    },
  })
}

function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function callPhone(phone) {
  if (!phone) return
  uni.makePhoneCall({ phoneNumber: phone, fail: () => notify('暂时无法拨号') })
}

onLoad((query) => { orderId = query.id || '' })
onShow(load)
</script>

<template>
  <view class="page">
    <text class="eyebrow">ORDER</text>
    <text class="title">订单详情</text>

    <view v-if="loading && !order" class="empty">正在读取订单…</view>
    <view v-else-if="error && !order" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>

    <template v-else-if="order">
      <view class="panel">
        <view class="row spread">
          <text class="subtitle">{{ order.orderNo }}</text>
          <text class="badge">{{ labels[order.status] || order.status }}</text>
        </view>
        <text class="muted">{{ formatTime(order.createdAt) }} 下单 · 共 {{ order.itemCount }} 件 · ¥{{ money(order.totalAmount) }}</text>
        <view v-if="order.paidAt" class="detail-line"><text>支付时间</text><text>{{ formatTime(order.paidAt) }}</text></view>
        <view v-if="order.pointsAwarded" class="detail-line"><text>赠送积分</text><text>{{ order.pointsAwarded }} 积分</text></view>
        <view class="detail-line"><text>客户</text><text>{{ order.customerName }}</text></view>
        <view v-if="order.contactPhone || order.mobile" class="detail-line">
          <text>联系电话</text>
          <text class="phone" @tap="callPhone(order.contactPhone || order.mobile)">{{ order.contactPhone || order.mobile }}</text>
        </view>
      </view>

      <view v-for="item in order.items" :key="item.productId + '-' + (item.variantId || '')" class="panel cart-row">
        <image v-if="item.imagePath" class="cart-image" :src="media(item.imagePath)" mode="aspectFill" />
        <view v-else class="cart-image cart-image-empty">糖</view>
        <view class="cart-copy">
          <text class="subtitle cart-name">{{ item.productName }}</text>
          <text v-if="item.variantName" class="muted variant-name">{{ item.variantName }}</text>
          <text class="muted">¥{{ money(item.price) }} × {{ item.quantity }} · 小计 ¥{{ money(item.subtotal) }}</text>
        </view>
      </view>

      <template v-if="order.status === 'UNPAID'">
        <button class="primary pay-btn" :disabled="busy" :loading="busy" @tap="pay">立即支付 ¥{{ money(order.totalAmount) }}</button>
        <button class="secondary cancel-btn" :disabled="busy" @tap="cancel">取消订单</button>
      </template>
      <text v-else-if="order.status === 'PAID' || order.status === 'COMPLETED'" class="muted">支付成功，赠送积分已到账，可在「会员积分」里查看。</text>
      <text v-else-if="order.status === 'CANCELLED'" class="muted">订单已取消。</text>
    </template>
  </view>
</template>

<style scoped>
.cart-row { display: flex; gap: 24rpx; align-items: flex-start; }
.cart-image { width: 140rpx; height: 140rpx; border-radius: 12rpx; background: #edece2; flex-shrink: 0; }
.cart-image-empty { display: flex; align-items: center; justify-content: center; color: #294e43; font-family: serif; }
.cart-copy { flex: 1; min-width: 0; }
.cart-name { margin-top: 0; }
.variant-name { display: block; margin-top: 4rpx; }
.phone { color: #294e43; }
.pay-btn { margin-top: 32rpx; }
.cancel-btn { margin-top: 16rpx; }
</style>
