<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { money } from '../../lib/cart'

const orders = ref([]), loading = ref(false), error = ref('')
const labels = { PENDING: '待联系', CONTACTED: '已联系', DONE: '已完成', CANCELLED: '已取消' }

async function load() {
  if (!session.token) { orders.value = []; return }
  loading.value = true; error.value = ''
  try { orders.value = await request('/customer/shop/inquiries', 'GET', null, true) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}

async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
function openCart() { uni.navigateTo({ url: '/pages/cart/index' }) }
function openDetail(order) { uni.navigateTo({ url: `/pages/cart-inquiry/index?id=${order.id}` }) }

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
    <text class="eyebrow">INQUIRIES</text>
    <text class="title">我的咨询</text>
    <text class="muted">购物车提交的咨询都在这里，糖诗顾问会主动联系你。</text>

    <view v-if="!session.token" class="empty">登录后查看咨询记录。<button class="primary" @tap="signIn">微信登录</button></view>
    <view v-else-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading" class="empty">正在读取咨询记录…</view>
    <view v-else-if="!orders.length" class="empty">还没有咨询。把喜欢的彩妆加进购物车，提交后顾问会联系你。<button class="secondary" @tap="openCart">去购物车</button></view>

    <view v-for="order in orders" :key="order.id" class="panel section" @tap="openDetail(order)">
      <view class="row spread">
        <text class="subtitle">{{ order.orderNo }}</text>
        <text class="badge">{{ labels[order.status] || order.status }}</text>
      </view>
      <text class="muted">{{ order.itemCount }} 件 · ¥{{ money(order.totalAmount) }} · {{ formatTime(order.createdAt) }}</text>
      <text class="muted names">{{ order.items.map(item => `${item.productName} ×${item.quantity}`).join('、') }}</text>
    </view>
  </view>
</template>

<style scoped>
.names { margin-top: 8rpx; }
</style>
