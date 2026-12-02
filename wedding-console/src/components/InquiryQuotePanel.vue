<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import InquiryBusinessSection from './InquiryBusinessSection.vue'
import { formatMoney, newBusinessRequestId, yuanToFen, pendingBusinessStorage } from '../utils/inquiryBusiness'
import { useAuthStore } from '../stores/auth'
import { followUpInput, followUpInstant, followUpLabel } from '../utils/inquiries'
import { apiErrorMessage } from '../utils/content'

const props = defineProps({ lifecycle: Object, submit: Function, disabled: Boolean, canPublish: { type: Boolean, default: true }, blockedReason: { type: String, default: '' } })
const emit = defineEmits(['refresh', 'pending-change'])
const form = reactive({ title: '', scope: '', exclusions: '', total: '', booking: '', terms: '', validUntil: '', eventDate: '', locationText: '' })
const sending = ref(false)
const storage = pendingBusinessStorage(useAuthStore().user?.id, props.lifecycle.inquiryId, 'quote')
const pending = ref(storage.read())
watch(pending, value => storage.write(value), { flush: 'sync' })
watch(pending, value => emit('pending-change', Boolean(value)), { immediate: true, flush: 'sync' })
const editing = ref(!props.lifecycle.quotes?.length), showHistory = ref(false)
if (pending.value) Object.assign(form, { ...pending.value, total: (pending.value.totalFen / 100).toFixed(2), booking: (pending.value.bookingFen / 100).toFixed(2), validUntil: followUpInput(pending.value.validUntil) })
const error = ref('')
const readOnly = computed(() => props.lifecycle.status !== 'OPEN' || ['IN_PROGRESS','COMPLETED'].includes(props.lifecycle.execution?.status))
const locked = computed(() => props.disabled || !props.canPublish || readOnly.value || sending.value || Boolean(pending.value))
const history = computed(() => [...(props.lifecycle?.quotes || [])].sort((a, b) => b.versionNo - a.versionNo))

async function publish() {
  if (sending.value || props.disabled || ((readOnly.value || !props.canPublish) && !pending.value)) return
  if (!pending.value) {
    const totalFen = yuanToFen(form.total), bookingFen = /^0(?:\.0{1,2})?$/.test(form.booking.trim()) ? 0 : yuanToFen(form.booking)
    const validUntil = followUpInstant(form.validUntil)
    if (!form.title.trim() || !form.scope.trim() || !form.terms.trim() || !form.eventDate || !form.locationText.trim()) return ElMessage.error('请填写服务方案、活动日期、场地和完整交易条款')
    if (!totalFen || totalFen > 100000000 || bookingFen === null || bookingFen > totalFen) return ElMessage.error('请填写明确金额，预约款可为 0 且不超过总价，总价不超过 100 万元')
    if (!validUntil || Date.parse(validUntil) <= Date.now()) return ElMessage.error('请选择将来的报价有效期（北京时间）')
    pending.value = { version: props.lifecycle.version, requestId: newBusinessRequestId(), title: form.title.trim(), scope: form.scope.trim(), exclusions: form.exclusions.trim(), totalFen, bookingFen, terms: form.terms.trim(), validUntil, eventDate: form.eventDate, locationText: form.locationText.trim() }
  }
  sending.value = true
  error.value = ''
  try {
    await props.submit(pending.value)
    pending.value = null
    editing.value = false
    Object.assign(form, { title: '', scope: '', exclusions: '', total: '', booking: '', terms: '', validUntil: '', eventDate: '', locationText: '' })
    ElMessage.success('方案已发布，等待客户确认此版本')
  } catch (failure) {
    error.value = apiErrorMessage(failure, '发布结果暂未确认，请使用原提交重试')
    // Definite validation failures did not create a quote; allow correction.
    if ([400,403,404,409].includes(failure.response?.status)) pending.value = null
  } finally { sending.value = false }
}

function revise(quote) {
  if (locked.value) return
  editing.value = true
  Object.assign(form, { title: quote.title || '', scope: quote.scope || '', exclusions: quote.exclusions || '', total: Number.isInteger(quote.totalFen) ? (quote.totalFen / 100).toFixed(2) : '', booking: Number.isInteger(quote.bookingFen) ? (quote.bookingFen / 100).toFixed(2) : '', terms: quote.terms || '', validUntil: followUpInput(quote.validUntil), eventDate: quote.eventDate || '', locationText: quote.locationText || '' })
}
</script>

<template>
  <InquiryBusinessSection title="方案与报价" description="金额、服务范围和退改条款由接待人员填写。客户确认针对具体版本，修订后需要重新确认。">
    <div v-if="history.length > 1" class="form-actions history-actions"><el-button @click="showHistory = !showHistory">{{ showHistory ? '收起历史版本' : `查看历史版本（${history.length - 1}）` }}</el-button></div>
    <article v-for="(quote, index) in history" v-show="index === 0 || showHistory" :key="quote.id" class="quote-card">
      <header><strong>方案版本 {{ quote.versionNo }}</strong><span>{{ lifecycle.acceptedQuoteId === quote.id ? '客户已确认' : ({ PUBLISHED: '待客户确认', SUPERSEDED: '已替换', EXPIRED: '已过期', ACCEPTED: '客户已确认' })[quote.status] || quote.status }}</span></header>
      <h3>{{ quote.title }}</h3><details><summary>查看服务范围与不包含内容</summary><p class="preserve">{{ quote.scope }}</p><p v-if="quote.exclusions" class="preserve">不包含：{{ quote.exclusions }}</p></details>
      <p>总价 {{ formatMoney(quote.totalFen) }} · 预约款 {{ formatMoney(quote.bookingFen) }}</p>
      <p>{{ quote.eventDate }} · {{ quote.locationText }}</p>
      <p>有效期至 {{ followUpLabel(quote.validUntil) }}（北京时间）</p>
      <details><summary>查看此版本条款</summary><p class="preserve">{{ quote.terms }}</p></details>
      <div class="form-actions"><el-button :disabled="locked" @click="revise(quote)">以此版本起草修订</el-button></div>
    </article>
    <p v-if="!history.length" class="muted">尚未发布方案。先与客户明确范围，再填写报价。</p>
    <p v-if="!canPublish && blockedReason && !pending" class="business-hint">{{ blockedReason }}</p>
    <div v-if="history.length && !editing && !pending" class="form-actions"><el-button :disabled="locked" @click="editing = true">起草新版本</el-button></div>
    <form v-show="(editing || !history.length) && canPublish && !readOnly || pending" class="business-form" @submit.prevent="publish">
      <h3>发布新版本</h3>
      <label>方案标题 *<el-input v-model="form.title" maxlength="200" :disabled="locked" /></label>
      <label>服务范围与方案 *<el-input v-model="form.scope" type="textarea" :rows="4" maxlength="4000" :disabled="locked" /></label>
      <label>不包含的服务<el-input v-model="form.exclusions" type="textarea" :rows="2" maxlength="4000" :disabled="locked" /></label>
      <div class="form-pair"><label>总价（元）*<el-input v-model="form.total" inputmode="decimal" placeholder="人工填写" :disabled="locked" /></label><label>预约款（元）*<el-input v-model="form.booking" inputmode="decimal" placeholder="人工填写" :disabled="locked" /></label></div>
      <div class="form-pair"><label>方案活动日期 *<input v-model="form.eventDate" type="date" :disabled="locked" /></label><label>报价有效期（北京时间）*<el-date-picker v-model="form.validUntil" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" format="YYYY-MM-DD HH:mm" :disabled="locked" /></label></div>
      <label>方案场地 *<el-input v-model="form.locationText" maxlength="300" :disabled="locked" /></label>
      <label>客户需确认的收款、服务及退改条款 *<el-input v-model="form.terms" type="textarea" :rows="5" maxlength="8000" :disabled="locked" /></label>
      <p v-if="error" class="business-error" role="alert">{{ error }}</p>
      <p v-if="pending" class="business-hint">提交结果待确认，表单保持原样。重试使用同一编号，不重复发布方案。</p>
      <div class="form-actions"><el-button type="primary" native-type="submit" :loading="sending" :disabled="disabled || ((readOnly || !canPublish) && !pending)">{{ pending ? '重试原提交' : '发布并等待客户确认' }}</el-button><el-button :disabled="sending || disabled" @click="emit('refresh')">刷新版本记录</el-button><el-button v-if="history.length && !pending" :disabled="sending" @click="editing = false">收起编辑（保留草稿）</el-button></div>
    </form>
  </InquiryBusinessSection>
</template>

<style scoped>
.quote-card { padding: 18px; background: #f7f8f4; border-radius: 10px; margin-bottom: 16px; overflow-wrap: anywhere; }
.quote-card header { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.quote-card p { font-size: 14px; line-height: 1.7; }
.quote-card details { margin: 12px 0 16px; }
.quote-card summary { cursor: pointer; line-height: 1.7; }
.history-actions { margin-bottom: 12px; }
.preserve { white-space: pre-wrap; }
.muted { color: #6c746e; }
</style>
