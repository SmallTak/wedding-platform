<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { money } from '../../lib/cart'

const orders = ref([]), loading = ref(false), error = ref('')
const labels = { UNPAID: '待支付', PAID: '已支付·待核销', PARTIALLY_REFUNDED: '部分退款', REDEEMED: '已核销', COMPLETED: '已完成', REFUNDED: '已全额退款', CANCELLED: '已取消' }

/**
 * 加载我的甄选订单列表（/customer/shop/orders）；未登录时清空列表。
 */
async function load() {
  if (!session.token) { orders.value = []; return }
  loading.value = true; error.value = ''
  try { orders.value = await request('/customer/shop/orders', 'GET', null, true) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}

/**
 * 未登录点登录：微信登录后重新加载订单列表。
 */
async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
/**
 * 从订单列表跳购物车页（注意本页的 openCart 与 lib/cart.js 的同名函数相互独立）。
 */
function openCart() { uni.navigateTo({ url: '/pages/cart/index' }) }
/**
 * 点击订单跳订单详情页。
 * @param {object} order 订单对象
 */
function openDetail(order) { uni.navigateTo({ url: `/pages/shop-order/index?id=${order.id}` }) }

/**
 * 把订单时间格式化为 "YYYY-MM-DD HH:mm"（本地时区、补零），空值/非法返回空字符串。
 * @param {string} value 时间字符串
 * @returns {string} 格式化时间
 */
function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

onShow(load)
</script>

<template>
  <view class="page">
    <text class="eyebrow">ORDERS</text>
    <text class="title">我的订单</text>
    <text class="muted">糖诗甄选的订单都在这里，支付成功后按金额赠送积分。</text>

    <view v-if="!session.token" class="empty">登录后查看订单。<button class="primary" @tap="signIn">微信登录</button></view>
    <view v-else-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading" class="empty">正在读取订单…</view>
    <view v-else-if="!orders.length" class="empty">还没有订单。<button class="secondary" @tap="openCart">去购物车</button></view>

    <view v-for="order in orders" :key="order.id" class="panel section" @tap="openDetail(order)">
      <view class="row spread">
        <text class="subtitle">{{ order.orderNo }}</text>
        <text class="badge">{{ labels[order.status] || order.status }}</text>
      </view>
      <text class="muted">{{ order.itemCount }} 件 · ¥{{ money(order.totalAmount) }} · {{ formatTime(order.createdAt) }}</text>
      <text class="muted names">{{ order.items.map(item => `${item.productName} ×${item.quantity}`).join('、') }}</text>
      <text v-if="order.pointsAwarded && order.status === 'PAID'" class="muted names">已赠送 {{ order.pointsAwarded }} 积分</text>
      <text v-if="order.status === 'PAID' && order.verifyCode" class="muted names">到店报 {{ order.verifyCode }}</text>
      <text v-else-if="order.status === 'REDEEMED' || order.status === 'COMPLETED'" class="muted names">已交到你手里</text>
    </view>
  </view>
</template>

<style scoped>
.names { margin-top: 8rpx; }
</style>
