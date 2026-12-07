<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
const orders = ref([]), loading = ref(false), error = ref('')
const labels = { PENDING_PICKUP: '待自取', REDEEMED: '已取货', CANCELLED: '已取消' }
/**
 * 加载我的兑换单列表（/customer/shop/redemptions）；未登录时清空列表。
 */
async function load() {
  if (!session.token) { orders.value = []; return }
  loading.value = true; error.value = ''
  try { orders.value = await request('/customer/shop/redemptions', 'GET', null, true) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
/**
 * 未登录点登录：微信登录后重新加载兑换单。
 */
async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
onShow(load)
</script>
<template>
  <view class="page">
    <text class="eyebrow">POINTS</text>
    <text class="title">兑换记录</text>
    <text class="muted">积分到店兑换，由店员扣减。这里只留下以前的记录。</text>
    <view v-if="!session.token" class="empty">登录后查看以前的兑换记录。<button class="primary" @tap="signIn">微信登录</button></view>
    <view v-else-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading" class="empty">正在读取兑换记录…</view>
    <view v-else-if="!orders.length" class="empty">还没有以前的兑换记录。</view>
    <view v-for="order in orders" :key="order.id" class="panel section">
      <view class="row spread"><text class="subtitle">{{ order.productName }}</text><text class="badge">{{ labels[order.status] || order.status }}</text></view>
      <text class="muted">{{ order.pointsCost }} 积分 · 单号 {{ order.orderNo }}</text>
    </view>
  </view>
</template>
