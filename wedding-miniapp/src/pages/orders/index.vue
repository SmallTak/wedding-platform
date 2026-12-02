<script setup>
import { computed, ref, watch } from 'vue'
import { onLoad, onShow, onReachBottom } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify, viewOrder } from '../../lib/api'
import { money, statuses } from '../../lib/domain'
const orders = ref([]), page = ref(0), pages = ref(0), loading = ref(false), error = ref('')
const filters = [
  { value: '', label: '全部' }, { value: 'PENDING_PAYMENT', label: '待付款' },
  { value: 'PAID', label: '已付款' }, { value: 'REFUND_REQUESTED', label: '退款待处理' },
  { value: 'REFUNDING', label: '退款中' }, { value: 'REFUNDED', label: '已退款' },
  { value: 'REFUND_EXCEPTION', label: '退款待核实' }, { value: 'CLOSED', label: '已关闭' },
]
const status = ref('')
const currentFilter = computed(() => filters.find(item => item.value === status.value))
let generation = 0
watch(() => session.generation, () => { generation++; orders.value = []; page.value = 0; pages.value = 0; loading.value = false; error.value = '' }, { flush: 'sync' })
async function load(reset = true) {
  if (!session.token || (loading.value && !reset)) return
  const current = reset ? ++generation : generation
  if (reset) { page.value = 0; pages.value = 0; orders.value = [] }
  loading.value = true; error.value = ''
  try {
    const data = await request(`/customer/reservations?page=${page.value}&size=15${status.value ? `&status=${status.value}` : ''}`, 'GET', null, true)
    if (current !== generation) return
    orders.value = reset ? data.content : [...orders.value, ...data.content]; page.value++; pages.value = data.totalPages
  } catch (e) { if (current === generation) error.value = e.message }
  finally { if (current === generation) loading.value = false }
}
function filter(value) { if (status.value === value) return; status.value = value; load() }
function inquiries() { uni.switchTab({ url: '/pages/inquiries/index' }) }
async function signIn() { if (loading.value) return; try { await ensureLogin(); await load() } catch (e) { notify(e) } }
onLoad(options => { status.value = filters.some(item => item.value === options.status) ? options.status : '' })
onShow(() => { if (session.token) load(); else orders.value = [] })
onReachBottom(() => { if (!error.value && page.value < pages.value) load(false) })
</script>
<template>
  <view class="page orders-page">
    <text class="eyebrow">MY ORDERS</text><text class="title">我的订单</text>
    <text class="muted orders-intro">查看预约款、尾款和退款记录。服务安排请到「我的需求」查看。</text>
    <view v-if="!session.token" class="empty">{{ session.notice || '登录后查看你的订单与付款记录' }}<button class="primary" @tap="signIn">微信登录</button></view>
    <template v-else>
      <scroll-view class="order-filters" scroll-x :scroll-into-view="`order-filter-${status || 'all'}`" :show-scrollbar="false">
        <view class="filter-track"><button v-for="item in filters" :id="`order-filter-${item.value || 'all'}`" :key="item.value" class="chip" :class="{ active: status === item.value }" @tap="filter(item.value)">{{ item.label }}</button></view>
      </scroll-view>
      <view class="section-head list-head"><text class="muted">{{ status ? `${currentFilter.label}订单` : '全部付款与退款记录' }}</text><button class="link" :disabled="loading" @tap="load()">刷新</button></view>
      <view v-for="order in orders" :key="order.orderNo" class="panel order-card" @tap="viewOrder(order.orderNo)">
        <view class="order-heading"><text class="subtitle">{{ order.serviceLabel }}</text><text class="badge" :class="{ 'pending-badge': order.status === 'PENDING_PAYMENT' }">{{ statuses[order.status] || '状态待确认' }}</text></view>
        <view class="order-meta"><text class="muted">活动日期</text><text>{{ order.eventDate || '待沟通' }}</text></view>
        <view class="order-meta"><text class="muted">城市 / 场地</text><text>{{ order.locationText || '待沟通' }}</text></view>
        <view class="order-payment"><text>{{ order.paymentLabel || '服务款项' }}</text><text class="order-amount">¥ {{ money(order.amountFen) }}</text></view>
        <view class="order-footer"><text class="muted small">{{ order.inquiryId ? '关联已确认方案' : '预约付款记录' }}</text><text class="order-link">查看详情 →</text></view>
      </view>
      <view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="load(!orders.length)">重试</button></view>
      <view v-else-if="loading" class="empty">正在加载订单…</view>
      <view v-else-if="!orders.length" class="empty">{{ status ? `暂无${currentFilter.label}订单` : '还没有订单。方案确认后，可在这里查看付款记录。' }}<button v-if="status" class="secondary" @tap="filter('')">查看全部订单</button><button v-else class="secondary" @tap="inquiries">查看我的需求</button></view>
      <button v-else-if="page < pages" class="secondary" @tap="load(false)">加载更多</button>
      <text v-else class="muted small list-end">已显示全部{{ status ? currentFilter.label : '' }}订单</text>
    </template>
  </view>
</template>
<style scoped>
.orders-page .title{font-family:inherit;font-size:23px;font-weight:500;margin:12rpx 0 16rpx}.orders-intro{line-height:1.75;font-size:13px}.order-filters{width:100%;margin-top:28rpx;white-space:nowrap}.filter-track{display:inline-flex;gap:14rpx;padding:4rpx 0 12rpx}.filter-track .chip{flex-shrink:0;line-height:1.5;font-size:13px;padding:14rpx 24rpx}.list-head{margin:12rpx 0 16rpx;gap:16rpx}.list-head .link{flex-shrink:0;font-size:13px;padding:12rpx}.order-card{padding:26rpx 28rpx}.order-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:20rpx;margin-bottom:24rpx}.order-heading .subtitle{display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;flex:1;min-width:0;font-size:16px;line-height:1.5;margin:0;word-break:break-word}.order-heading .badge{flex-shrink:0;max-width:45%;font-size:12px;line-height:1.55;white-space:normal;word-break:break-word;text-align:center;border-radius:10rpx;padding:6rpx 14rpx}.pending-badge{background:#f2e9d9;color:#8a5b30}.order-meta{display:flex;align-items:flex-start;gap:20rpx;font-size:13px;line-height:1.7;margin:10rpx 0}.order-meta .muted{flex:0 0 78px;font-size:13px;white-space:nowrap}.order-meta>text:last-child{flex:1;min-width:0;word-break:break-word}.order-payment{display:flex;justify-content:space-between;align-items:baseline;gap:20rpx;border-top:1px solid #eee9dd;margin-top:24rpx;padding-top:22rpx;line-height:1.5;font-size:14px}.order-payment>text:first-child{min-width:0;word-break:break-word}.order-amount{flex-shrink:0;font-size:19px;font-weight:500;font-variant-numeric:tabular-nums;color:#294e43}.order-footer{display:flex;justify-content:space-between;align-items:center;gap:16rpx;flex-wrap:wrap;margin-top:16rpx}.order-footer .small{font-size:12px}.order-link{font-size:13px;color:#294e43;line-height:1.6}.list-end{text-align:center;margin-top:28rpx}
</style>
