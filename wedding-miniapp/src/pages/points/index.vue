<script setup>
import { computed, ref, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'

const balance = ref(null)
const ledger = ref([])
const orders = ref([])
const loading = ref(false)
const error = ref('')
let generation = 0
const labels = { PENDING_PICKUP: '待自取', REDEEMED: '已取货', CANCELLED: '已取消' }

watch(() => session.generation, () => {
  generation++
  balance.value = null
  ledger.value = []
  orders.value = []
  error.value = ''
  loading.value = false
}, { flush: 'sync' })

/**
 * 积分页余额文案：按未登录/加载失败/加载中/已加载展示余额或对应提示。
 */
const balanceText = computed(() => {
  if (!session.token) return '登录后查看余额、消费和变动'
  if (error.value) return '余额暂未加载'
  if (balance.value == null) return '正在读取余额'
  return `余额 ${balance.value}`
})

/**
 * 积分变动带符号格式化：正数加 + 号，负数与 0 原样输出。
 * @param {number|string} delta 积分变动值
 * @returns {string} 如 "+10" / "-5"
 */
function signed(delta) {
  const value = Number(delta) || 0
  return value > 0 ? `+${value}` : String(value)
}

/**
 * 格式化积分/兑换时间：兼容后端数组时间 [年,月,日,时,分] 与标准时间字符串，统一转 "YYYY-MM-DD HH:mm"。
 * @param {Array|string} value 时间值
 * @returns {string} 格式化时间，无法解析返回空字符串
 */
function when(value) {
  if (Array.isArray(value) && value.length >= 3) {
    const [year, month, day, hour = 0, minute = 0] = value
    return stamp(year, month, day, hour, minute)
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return stamp(date.getFullYear(), date.getMonth() + 1, date.getDate(), date.getHours(), date.getMinutes())
}

/**
 * 把年月日时分拼成补零的 "YYYY-MM-DD HH:mm" 字符串。
 * @param {number} year 年
 * @param {number} month 月
 * @param {number} day 日
 * @param {number} hour 时
 * @param {number} minute 分
 * @returns {string} 格式化时间
 */
function stamp(year, month, day, hour, minute) {
  const pad = (n) => String(n).padStart(2, '0')
  return `${year}-${pad(month)}-${pad(day)} ${pad(hour)}:${pad(minute)}`
}

/**
 * 加载积分页数据：并行取积分余额、积分流水与兑换单；用 generation 防换号后旧结果覆盖。
 */
async function load() {
  if (!session.token) return
  const current = ++generation
  loading.value = true
  error.value = ''
  try {
    const [account, entries, redemptions] = await Promise.all([
      request('/customer/points', 'GET', null, true),
      request('/customer/points/ledger', 'GET', null, true),
      request('/customer/shop/redemptions', 'GET', null, true),
    ])
    if (current !== generation) return
    balance.value = account.balance
    ledger.value = Array.isArray(entries) ? entries : []
    orders.value = Array.isArray(redemptions) ? redemptions : []
  } catch (e) {
    if (current === generation) error.value = e.message
  } finally {
    if (current === generation) loading.value = false
  }
}

/**
 * 未登录点登录：微信登录后重新加载积分数据。
 */
async function signIn() {
  try { await ensureLogin(); await load() } catch (e) { notify(e) }
}

onShow(load)
</script>

<template>
  <view class="page">
    <text class="eyebrow">POINTS</text>
    <text class="title">会员积分</text>
    <text class="muted">{{ balanceText }}</text>

    <view v-if="!session.token" class="empty">登录后可以查看消费记录和余额变动。<button class="primary" @tap="signIn">微信登录</button></view>
    <template v-else>
      <view v-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
      <view v-else-if="loading && balance == null" class="empty">正在读取会员积分…</view>
      <template v-else>
        <view class="list">
          <view class="list-label">消费记录</view>
          <view v-if="!orders.length" class="row">
            <text class="row-note alone">还没有兑换</text>
          </view>
          <view v-for="order in orders" :key="order.id" class="row">
            <view class="row-copy">
              <text class="row-title">{{ order.productName }}</text>
              <text class="row-note">{{ labels[order.status] || order.status }} · {{ when(order.createdAt) }}</text>
            </view>
            <text class="delta minus">-{{ order.pointsCost }}</text>
          </view>
        </view>

        <view class="list">
          <view class="list-label">余额变动</view>
          <view v-if="!ledger.length" class="row">
            <text class="row-note alone">还没有变动</text>
          </view>
          <view v-for="entry in ledger" :key="entry.id" class="row">
            <view class="row-copy">
              <text class="row-title">{{ entry.reason }}</text>
              <text class="row-note">变动后 {{ entry.balanceAfter }} · {{ when(entry.createdAt) }}</text>
            </view>
            <text class="delta" :class="entry.delta > 0 ? 'plus' : 'minus'">{{ signed(entry.delta) }}</text>
          </view>
        </view>
      </template>
    </template>
  </view>
</template>

<style scoped>
.list { margin-top: 28rpx; background: #fffef9; border-radius: 18rpx; overflow: hidden; }
.list-label { padding: 22rpx 28rpx 0; color: #857b67; font-size: 12px; letter-spacing: 2rpx; }
.row { display: flex; align-items: center; gap: 20rpx; padding: 28rpx; border-bottom: 1px solid #eee9dd; }
.row:last-child { border-bottom: 0; }
.row-copy { flex: 1; min-width: 0; }
.row-title { display: block; font-size: 16px; line-height: 1.45; color: #302f29; }
.row-note { display: block; margin-top: 6rpx; color: #817d70; font-size: 13px; line-height: 1.5; }
.alone { margin-top: 0; }
.delta { flex-shrink: 0; font-family: serif; font-size: 18px; line-height: 1; }
.plus { color: #294e43; }
.minus { color: #8a5a32; }
</style>
