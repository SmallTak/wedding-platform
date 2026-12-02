<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { inquiryStorage, navigation } from '../../lib/platform'
import { money, requestId } from '../../lib/domain'
import { inquiryToday } from '../../lib/inquiries'
import { workflowStore, serviceTime, isDefinitiveActionError, serviceStages, quoteStatuses, requestStatuses, executionStatuses, latestProposal, canAcceptProposal, requestTypeState } from '../../lib/service-workflow'
const store = workflowStore(inquiryStorage)
const detail = ref(null), inquiry = ref(null), loading = ref(false), busy = ref(false), error = ref(''), actionError = ref(''), pending = ref(null), accepted = ref(false)
const form = reactive({ type: 'RESCHEDULE', reason: '', requestedDate: '' }), formError = ref(''), historyOpen = ref(false)
let id = '', sequence = 0, actionSequence = 0, mounted = true, visible = true, ready = false
const base = () => `/customer/inquiries/${id}/lifecycle`
const quotes = computed(() => [...(detail.value?.quotes || [])].sort((a, b) => b.versionNo - a.versionNo))
const latestQuote = computed(() => latestProposal(detail.value))
const clock = ref(Date.now())
const confirmable = computed(() => canAcceptProposal(detail.value, clock.value))
const requestAllowed = computed(() => requestTypeState(detail.value, form.type))
const locked = computed(() => busy.value || !!pending.value || loading.value)
const labels = { RESCHEDULE: '申请改期', CANCEL: '申请取消', AFTER_SALES: '售后沟通' }
const types = Object.keys(labels).map(value => ({ value, label: labels[value] }))
function restorePending() {
  pending.value = store.get(session.user?.id, id)
  if (pending.value?.action === 'requests') { const saved = pending.value.payload; Object.assign(form, { type: saved.type, reason: saved.reason, requestedDate: saved.requestedDate || '' }) }
}
watch(() => session.generation, () => {
  sequence++; actionSequence++; detail.value = null; inquiry.value = null; error.value = ''; actionError.value = ''; busy.value = false; loading.value = false; accepted.value = false
  Object.assign(form, { type: 'RESCHEDULE', reason: '', requestedDate: '' }); restorePending()
}, { flush: 'sync' })
async function load() {
  if (!session.token || !id) return
  const attempt = ++sequence, generation = session.generation
  loading.value = true; error.value = ''
  try {
    const [data, lead] = await Promise.all([request(base(), 'GET', undefined, true), request(`/customer/inquiries/${id}`, 'GET', undefined, true)])
    if (!mounted || attempt !== sequence || generation !== session.generation) return
    if (latestQuote.value?.id !== latestProposal(data)?.id) accepted.value = false
    detail.value = data; inquiry.value = lead; clock.value = Date.now()
    if (!pending.value && !form.reason && !requestTypeState(data, form.type)) {
      const nextType = types.find(item => requestTypeState(data, item.value))
      if (nextType) form.type = nextType.value
    }
  } catch (e) { if (mounted && attempt === sequence && generation === session.generation) error.value = e.status === 404 ? '未找到这份需求的服务记录，请返回当前账号的需求列表核对。' : e.message }
  finally { if (mounted && attempt === sequence && generation === session.generation) loading.value = false }
}
async function signIn() { try { await ensureLogin(); restorePending(); await load() } catch (e) { notify(e) } }
async function mutate(action, payload) {
  if (busy.value || !detail.value || !session.user?.id) return
  const owner = session.user.id, generation = session.generation, attempt = ++actionSequence
  const current = () => mounted && attempt === actionSequence && generation === session.generation && String(owner) === String(session.user?.id)
  const saved = pending.value || store.save(owner, id, action, { ...payload, version: detail.value.version, requestId: requestId() })
  pending.value = saved; busy.value = true; actionError.value = ''
  try {
    const result = await request(`${base()}/${saved.action}`, 'POST', saved.payload, true)
    store.clear(owner, id, saved.payload.requestId)
    if (!current()) return
    pending.value = null; accepted.value = false
    if (saved.action === 'requests') Object.assign(form, { type: 'RESCHEDULE', reason: '', requestedDate: '' })
    await load()
    if (current() && visible) {
      notify(saved.action === 'requests' ? '申请已提交，可在下方查看处理记录' : '操作已确认，进度已更新')
    }
  } catch (e) {
    if (!current()) return
    if (isDefinitiveActionError(e)) {
      store.clear(owner, id, saved.payload.requestId); pending.value = null
      actionError.value = `${e.message}。请核对最新信息后再操作。`; await load()
    } else actionError.value = '操作结果尚未确认。请使用“恢复这次操作”查询同一次结果，不要重复创建。'
  } finally { if (current()) busy.value = false }
}
function confirmQuote() {
  if (!accepted.value || !latestQuote.value || locked.value || !canAcceptProposal(detail.value)) return
  mutate(`quotes/${latestQuote.value.id}/accept`, {})
}
function submitRequest() {
  if (locked.value || !requestAllowed.value) return
  formError.value = !form.reason.trim() ? '请说明原因，方便团队处理。' : form.type === 'RESCHEDULE' && (!form.requestedDate || form.requestedDate < inquiryToday()) ? '请选择今天或之后的新日期。' : ''
  if (formError.value) return
  mutate('requests', { type: form.type, reason: form.reason.trim(), requestedDate: form.type === 'RESCHEDULE' ? form.requestedDate : null })
}
onLoad(options => { id = /^[1-9]\d*$/.test(options.inquiryId || '') ? options.inquiryId : ''; if (!id) error.value = '服务链接无效，请返回我的需求。'; restorePending(); if (id) load(); ready = true })
onShow(() => { visible = true; if (ready && !busy.value) load() })
onHide(() => { visible = false })
onUnload(() => { mounted = false; sequence++; actionSequence++ })
</script>
<template><view class="page service-page">
  <text class="eyebrow">YOUR SERVICE</text><text class="title">方案与服务安排</text>
  <view v-if="!session.token" class="empty">登录后查看属于你的方案、款项和服务进度。<button class="primary" @tap="signIn">微信登录</button></view>
  <view v-if="error" class="notice">{{ error }}<button v-if="id" class="link" :disabled="loading || busy" @tap="load">重新加载</button></view>
  <view v-if="loading && !detail" class="empty">正在读取服务安排…</view>
  <template v-if="detail && session.token">
    <text class="badge">{{ serviceStages[detail.stage] || '进度待确认' }}</text>
    <text class="muted">{{ inquiry?.serviceLabel }} · {{ inquiry?.referenceCode }}</text>
    <view class="panel section"><view class="progress-heading"><text class="subtitle">接下来</text><button class="link" :disabled="loading || busy" @tap="load">刷新服务进度</button></view><text class="terms">{{ detail.nextStep || '请查看下方方案和档期；有疑问可提交沟通申请。' }}</text></view>
    <view v-if="pending" class="notice">有一次操作的结果尚待确认，已保留原内容。<button class="secondary" :disabled="busy || loading" @tap="mutate(pending.action, pending.payload)">恢复这次操作</button></view>
    <view v-if="actionError" class="notice" role="alert">{{ actionError }}</view>
    <view class="panel"><text class="subtitle">方案与报价</text><text v-if="!latestQuote" class="muted">团队正在沟通需求。方案发布后，你可以在这里核对范围、金额和约定。</text>
      <template v-if="latestQuote"><text class="badge">方案版本 {{ latestQuote.versionNo }} · {{ quoteStatuses[latestQuote.status] }}</text><text class="subtitle">{{ latestQuote.title }}</text><text class="label section">服务范围</text><text class="terms">{{ latestQuote.scope }}</text><template v-if="latestQuote.exclusions"><text class="label section">不含内容</text><text class="terms">{{ latestQuote.exclusions }}</text></template><view class="detail-line"><text>活动日期</text><text>{{ latestQuote.eventDate || '待确认' }}</text></view><view class="detail-line"><text>场地</text><text>{{ latestQuote.locationText || '待确认' }}</text></view><view class="detail-line"><text>报价总额</text><text>¥ {{ money(latestQuote.totalFen) }}</text></view><view class="detail-line"><text>预约款</text><text>¥ {{ money(latestQuote.bookingFen) }}</text></view><view class="detail-line"><text>尾款</text><text>¥ {{ money(latestQuote.balanceFen) }}</text></view><text class="label section">方案及退改约定</text><text class="terms">{{ latestQuote.terms }}</text><text class="muted section">有效至 {{ serviceTime(latestQuote.validUntil) }}（北京时间）</text>
        <view v-if="detail.acceptedQuoteId === latestQuote.id" class="notice">本版本方案已确认。档期和付款安排请继续查看下方。</view>
        <template v-else-if="confirmable"><checkbox-group @change="accepted = !!$event.detail.value.length"><label class="check-label section"><checkbox value="accepted" :checked="accepted" :disabled="locked"/><text>我已核对本版本的服务范围、金额、日期和退改约定</text></label></checkbox-group><button class="primary section" :disabled="locked || !accepted || !!error" @tap="confirmQuote">确认本版本方案</button><text class="muted">确认方案后仍需团队人工核实档期，尚不能直接付款。</text></template><text v-else class="notice">此方案当前无法确认，请刷新进度或联系团队更新方案。</text>
      </template>
      <button v-if="quotes.length > 1" class="link" @tap="historyOpen = !historyOpen">{{ historyOpen ? '收起历史版本' : '查看历史方案版本' }}</button><view v-if="historyOpen" class="quote-history"><view v-for="quote in quotes.slice(1)" :key="quote.id" class="section"><text class="label">版本 {{ quote.versionNo }} · {{ quoteStatuses[quote.status] }} · ¥ {{ money(quote.totalFen) }}</text><text class="subtitle">{{ quote.title }}</text><text class="terms">{{ quote.scope }}</text><text class="terms">不含：{{ quote.exclusions || '无单独说明' }}</text><text class="muted">{{ quote.eventDate }} · {{ quote.locationText }}</text><text class="muted">预约款 ¥ {{ money(quote.bookingFen) }} · 尾款 ¥ {{ money(quote.balanceFen) }}</text><text class="terms">{{ quote.terms }}</text><text class="muted">此处仅供查看，确认操作以上方最新版本为准。</text></view></view>
    </view>
    <view class="panel"><text class="subtitle">档期确认</text><text class="badge">{{ detail.schedule?.status === 'CONFIRMED' ? '团队已人工核实' : '尚未核实' }}</text><text class="terms">{{ detail.schedule?.note || '团队将结合已确认的方案人工核实档期。提交需求或确认方案均不代表档期已锁定。' }}</text><text class="muted">{{ detail.schedule?.eventDate || '日期待确认' }} · {{ detail.schedule?.locationText || '场地待确认' }}</text></view>
    <view class="panel"><text class="subtitle">执行安排</text><text class="badge">{{ detail.status === 'CANCELLED' ? '服务已取消' : executionStatuses[detail.execution?.status] || '待安排' }}</text><text v-if="detail.status === 'CANCELLED'" class="muted">以下为取消前的执行记录</text><text v-if="detail.execution?.scheduledAt" class="muted">计划于 {{ serviceTime(detail.execution.scheduledAt) }}（北京时间）</text><text class="terms">{{ detail.execution?.arrangements || detail.execution?.note || '执行安排确认后将在这里同步。' }}</text><text v-if="detail.execution?.completedAt" class="muted">完成于 {{ serviceTime(detail.execution.completedAt) }}（北京时间）</text></view>
    <view class="panel"><text class="subtitle">改期、取消与售后</text><text class="muted">提交申请后由团队核实并回复。申请提交不代表日期已变更或服务已取消。</text>
      <view class="field"><text class="label">申请类型</text><view class="chips"><button v-for="type in types" :key="type.value" class="chip" :class="{ active: form.type === type.value }" :disabled="locked" @tap="form.type = type.value; formError = ''">{{ type.label }}</button></view></view>
      <view v-if="form.type === 'RESCHEDULE'" class="field"><text class="label">希望调整至</text><picker mode="date" :start="inquiryToday()" :value="form.requestedDate" :disabled="locked" @change="form.requestedDate = $event.detail.value; formError = ''"><view class="select">{{ form.requestedDate || '请选择新日期' }} ▾</view></picker></view>
      <view class="field"><text class="label">原因与期待</text><textarea v-model="form.reason" :disabled="locked" maxlength="2000" placeholder="请说明你希望调整或需要协助的内容"/></view><text v-if="formError" class="field-error">{{ formError }}</text><button class="secondary" :disabled="locked || !!error || !requestAllowed" @tap="submitRequest">提交申请</button><text v-if="!requestAllowed" class="muted">当前进度暂不支持此类申请，或已有同类申请等待处理。可选择其他类型或查看下方记录。</text>
      <view v-for="item in detail.requests || []" :key="item.id" class="request-record section"><text class="label">{{ labels[item.type] || '沟通申请' }} · {{ requestStatuses[item.status] }}</text><text class="terms">{{ item.reason }}</text><text v-if="item.requestedDate" class="muted">希望日期：{{ item.requestedDate }}</text><text class="muted">提交于 {{ serviceTime(item.createdAt) }}（北京时间）</text><text v-if="item.handledAt" class="muted">处理于 {{ serviceTime(item.handledAt) }}（北京时间）</text><text class="terms">{{ item.reply || '团队尚未回复，请留意后续沟通。' }}</text></view>
    </view>
    <view v-if="detail.timeline?.length" class="panel"><text class="subtitle">服务记录</text><view v-for="event in detail.timeline" :key="event.id" class="section"><text class="terms">{{ event.message }}</text><text class="muted">{{ serviceTime(event.createdAt) }}（北京时间）</text></view></view>
  </template>
  <button class="link" @tap="navigation.switchTab({ url: '/pages/inquiries/index' })">返回我的需求</button>
</view></template>
<style scoped>.progress-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}.progress-heading .subtitle{margin:0}.progress-heading .link{flex-shrink:0;min-height:44px;padding:8px 0}.service-page .subtitle{overflow-wrap:anywhere}.service-page .terms{display:block;overflow-wrap:anywhere}.service-page .section{margin-top:20px}.service-page .check-label text{min-width:0}.payment-row{padding:24rpx 0;border-bottom:1px solid #eee9df}.request-record,.quote-history{border-top:1px solid #e9e4d8;padding-top:24rpx}.field-error{display:block;color:#a04432;margin-bottom:20rpx}.service-page button{white-space:normal}.detail-line>text:last-child{min-width:0;overflow-wrap:anywhere}</style>
