<script setup>
import { computed, ref, watch } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { session, request, notify, payOrder, ensureLogin } from '../../lib/api'
import { money, statuses, progresses, isPayable, chinaTime } from '../../lib/domain'
import { viewService } from '../../lib/service-workflow'
const order = ref(null), busy = ref(false), error = ref(''), refundReason = ref(''), refundOpen = ref(false), paymentGate = ref(null), loading = ref(false)
let no = '', initialized = false, mounted = true, visible = true, sequence = 0, mutationSequence = 0
const payable = computed(() => isPayable(order.value) && (!order.value?.inquiryId || paymentGate.value?.canPay === true))
watch(() => session.generation, () => { sequence++; mutationSequence++; order.value = null; paymentGate.value = null; error.value = ''; refundOpen.value = false; refundReason.value = ''; busy.value = false; loading.value = false }, { flush: 'sync' })
async function load(sync = false) {
  if (!session.token || !no) return
  const attempt = ++sequence, generation = session.generation
  error.value = ''; loading.value = true; paymentGate.value = null
  const current = () => mounted && attempt === sequence && generation === session.generation
  try {
    const result = await request(`/customer/reservations/${encodeURIComponent(no)}${sync ? '/sync' : ''}`, sync ? 'POST' : 'GET', sync ? {} : null, true)
    if (!current()) return
    order.value = result
    if (result.inquiryId) {
      const lifecycle = await request(`/customer/inquiries/${result.inquiryId}/lifecycle`, 'GET', undefined, true)
      if (current()) paymentGate.value = lifecycle.payments.find(item => item.orderNo === no) || { canPay: false, blockedReason: '请返回服务安排核对当前付款阶段。' }
    }
  } catch (e) { if (current()) error.value = e.message }
  finally { if (current()) loading.value = false }
}
async function signIn() { if (busy.value) return; try { await ensureLogin(); await load() } catch (e) { if (mounted && visible) notify(e) } }
async function act(operation, success) {
  if (busy.value || loading.value) return
  const generation = session.generation, attempt = ++mutationSequence
  const current = () => mounted && generation === session.generation && attempt === mutationSequence
  busy.value = true; sequence++
  try { const result = await operation(); if (current()) { order.value = result; refundOpen.value = false; if (visible) notify(typeof success === 'function' ? success(result) : success) } }
  catch (e) { if (current() && visible) notify(e) }
  finally { if (current()) { busy.value = false; await load() } }
}
async function pay() {
  if (!payable.value || !isPayable(order.value)) return
  await act(() => payOrder(no), value => value.status === 'PAID' ? '付款已确认' : '付款结果确认中，请稍后刷新')
}
async function cancel() {
  if (busy.value || loading.value) return
  const generation = session.generation
  const answer = await new Promise(resolve => uni.showModal({ title: '关闭这笔待付款订单？', content: order.value?.inquiryId ? '仅关闭此笔未支付款项，不代表整项服务已取消。取消服务请到服务安排提交申请。' : '将关闭尚未支付的订单。', success: resolve }))
  if (!answer.confirm || !mounted || generation !== session.generation) return
  await act(() => request(`/customer/reservations/${encodeURIComponent(no)}/cancel`, 'POST', {}, true), value => value.status === 'PAID' ? '已确认到账，如需取消请申请退款' : '待付款订单已关闭')
}
async function refund() {
  if (!refundReason.value.trim()) return notify('请填写退款原因')
  const reason = refundReason.value.trim()
  await act(() => request(`/customer/reservations/${encodeURIComponent(no)}/refund`, 'POST', { reason }, true), '退款申请已提交')
}
onLoad(async options => { no = options.no || ''; if (!no) error.value = '付款记录链接无效'; await load(); initialized = true; if (options.pay === '1' && visible && payable.value) await pay() })
onShow(() => { visible = true; if (initialized && !busy.value) load(['PENDING_PAYMENT', 'REFUNDING'].includes(order.value?.status)) })
onHide(() => { visible = false })
onUnload(() => { mounted = false; sequence++; mutationSequence++ })
</script>
<template><view class="page order-page"><view v-if="!session.token" class="empty"><text>{{ session.notice || '登录后查看这笔预约' }}</text><button class="primary" :loading="busy" :disabled="busy || loading" @tap="signIn">微信登录</button></view><view v-if="error && session.token" class="notice">{{ error }}<button class="link" @tap="load()">重新加载</button></view><template v-if="order && session.token"><text class="eyebrow">YOUR RESERVATION</text><text class="title">{{ order.serviceLabel }}</text><view class="order-status-group"><text class="badge">{{ statuses[order.status] }}</text><button class="link" :disabled="busy || loading" @tap="load(true)">刷新付款 / 退款状态</button></view><text v-if="order.inquiryId" class="muted">{{ order.paymentStage === 'BALANCE' ? '方案尾款' : '方案预约款' }} · 报价编号 {{ order.quoteId }}</text><button v-if="order.inquiryId" class="link" @tap="viewService(order.inquiryId)">返回关联服务安排 →</button><view class="panel section"><text class="muted">{{ order.paymentLabel }}</text><text class="amount">¥ {{ money(order.amountFen) }}</text><text v-if="order.status === 'PENDING_PAYMENT'" class="muted">请于 {{ chinaTime(order.expiresAt) }}（北京时间）前付款</text><text v-if="order.paidAt" class="muted">付款已确认，完整服务内容以双方后续确认的方案为准。</text></view>
  <view class="panel"><view class="detail-line"><text>联系人</text><text>{{ order.contactName }}</text></view><view class="detail-line"><text>联系电话</text><text>{{ order.contactPhone }}</text></view><view class="detail-line"><text>期望日期</text><text>{{ order.eventDate }}</text></view><view class="detail-line"><text>城市 / 场地</text><text>{{ order.locationText }}</text></view><text class="label section">需求说明</text><text class="terms">{{ order.requirements || '待沟通补充' }}</text><text class="label section">参考作品</text><text v-for="work in order.references" :key="work.id" class="muted">· {{ work.title }}</text><text v-if="!order.references.length" class="muted">未选择参考作品</text></view>
  <view v-if="order.paidAt" class="panel"><text class="subtitle">{{ progresses[order.progress] }}</text><text class="terms">{{ order.progressNote || '我们会根据你的需求联系沟通。' }}</text></view>
  <view v-if="order.refundReason" class="panel"><text class="subtitle">退款申请</text><text class="terms">{{ order.refundReason }}</text><text v-if="order.refundReviewNote" class="notice">商家回复：{{ order.refundReviewNote }}</text></view>
  <view class="panel"><text class="subtitle">本次收款及退改约定</text><text class="terms">{{ order.terms }}</text></view><view class="order-reference"><text class="label">预约编号</text><text class="order-code">{{ order.orderNo }}</text></view>
  <view v-if="refundOpen" class="panel section"><text class="label">退款原因</text><textarea :disabled="busy || loading" v-model="refundReason" maxlength="500" placeholder="请说明需要退款的原因"/><view class="row section"><button class="secondary" @tap="refundOpen = false">暂不申请</button><button class="primary" :disabled="busy || loading" @tap="refund">提交申请</button></view></view>
  <text v-if="order.inquiryId && order.status === 'PENDING_PAYMENT'" class="notice">{{ paymentGate?.blockedReason || (paymentGate?.canPay ? '付款金额来自已确认方案。' : '需核对当前方案和人工档期确认后才能付款，请刷新或返回服务安排查看。') }}</text><view v-if="order.status === 'PENDING_PAYMENT' || (order.status === 'PAID' && !refundOpen)" class="order-actions"><view v-if="order.status === 'PENDING_PAYMENT'" class="row order-action-row"><button class="secondary" :disabled="busy || loading" @tap="cancel">关闭待付款订单</button><button class="primary" :disabled="busy || loading || !!error || !payable" :loading="busy" @tap="pay">{{ loading ? '正在核对付款条件' : payable ? '继续付款' : '暂不可付款' }}</button></view><button v-if="order.status === 'PAID' && !refundOpen" class="secondary" :disabled="busy || loading" @tap="refundOpen = true">申请退款</button></view>
</template><view v-else-if="session.token && !error" class="empty">正在加载预约…</view></view></template>

<style scoped>
.order-status-group{display:flex;align-items:center;justify-content:space-between;gap:8px 12px;flex-wrap:wrap;margin-bottom:12px}.order-status-group .link{min-height:44px;padding:8px 0;font-size:14px}.order-status-group .badge{flex-shrink:0}
@media(max-width:350px){.order-status-group{align-items:flex-start;flex-direction:column}.order-status-group .link{text-align:left}}
.order-page{font-size:15px;line-height:1.7;padding-bottom:calc(40rpx + env(safe-area-inset-bottom))}
.order-page .title{font-size:24px;line-height:1.4;overflow-wrap:anywhere}
.order-page .muted,.order-page .label,.order-page .terms,.order-page .notice{font-size:14px;line-height:1.75}
.order-page .subtitle{font-size:17px;line-height:1.5;margin:0 0 20rpx}
.order-page .section{margin-top:36rpx}
.order-page .detail-line{align-items:flex-start;gap:32rpx;padding:20rpx 0}
.order-page .detail-line>text:first-child{max-width:40%}
.order-page .detail-line>text:last-child{flex:1}
.order-page .panel .muted+.muted{margin-top:12rpx}
.order-page .amount{display:block;margin:12rpx 0 16rpx;line-height:1.25}
.order-reference{padding:8rpx 0 24rpx;margin-bottom:16rpx}
.order-reference .label{margin:0 0 10rpx}
.order-code{display:block;font-size:13px;line-height:1.6;color:#817d70;overflow-wrap:anywhere;word-break:break-all}
.order-actions{position:relative;margin-top:28rpx;padding:28rpx 0 0;border-top:1px solid #e5e1d5}
.order-actions button{font-size:15px;line-height:1.5;min-height:44px;padding:22rpx 18rpx}
.order-actions .primary[disabled],.order-actions .secondary[disabled]{opacity:1;background:#e4e8e0;color:#58644f}
.order-actions>.link{margin-top:12rpx;padding:20rpx 0}
.order-action-row{align-items:stretch;gap:20rpx}
@media(max-width:350px){.order-action-row{flex-direction:column}.order-action-row>button{width:100%;flex:auto}.order-page .detail-line{gap:22rpx}}
</style>
