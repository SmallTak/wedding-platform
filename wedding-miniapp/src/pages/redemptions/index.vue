<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
const orders = ref([]), loading = ref(false), error = ref(''), busyId = ref(null)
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
/**
 * 无兑换单时跳回甄选 tab 页逛逛。
 */
function openShop() { uni.switchTab({ url: '/pages/shop/index' }) }
/**
 * 取消兑换单：先弹确认（提示积分/库存退回、取货码失效），确认后调 cancel 接口、提示并刷新列表；busyId 防重复操作。
 * @param {object} order 要取消的兑换单
 */
function cancel(order) {
  if (busyId.value) return
  uni.showModal({
    title: '取消兑换',
    content: `取消后积分和库存会退回。取货码 ${order.pickupCode} 将失效。`,
    success: async (result) => {
      if (!result.confirm) return
      busyId.value = order.id
      try { await request(`/customer/shop/redemptions/${order.id}/cancel`, 'POST', {}, true); notify('已取消，积分已退回'); await load() }
      catch (e) { notify(e) }
      finally { busyId.value = null }
    },
  })
}
onShow(load)
</script>
<template>
  <view class="page">
    <text class="eyebrow">PICKUP</text>
    <text class="title">我的兑换</text>
    <text class="muted">糖诗甄选未取货可以取消，会员积分会退回。已取货不再退回。</text>
    <view v-if="!session.token" class="empty">登录后查看兑换记录。<button class="primary" @tap="signIn">微信登录</button></view>
    <view v-else-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading" class="empty">正在读取兑换记录…</view>
    <view v-else-if="!orders.length" class="empty">还没有兑换。可以先去看看糖诗甄选。<button class="secondary" @tap="openShop">去看看</button></view>
    <view v-for="order in orders" :key="order.id" class="panel section">
      <view class="row spread"><text class="subtitle">{{ order.productName }}</text><text class="badge">{{ labels[order.status] || order.status }}</text></view>
      <text class="muted">{{ order.pointsCost }} 积分 · 单号 {{ order.orderNo }}</text>
      <text v-if="order.status === 'PENDING_PICKUP'" class="label section">取货码 {{ order.pickupCode }}</text>
      <button v-if="order.status === 'PENDING_PICKUP'" class="secondary section" :disabled="busyId === order.id" @tap="cancel(order)">取消兑换</button>
    </view>
  </view>
</template>
