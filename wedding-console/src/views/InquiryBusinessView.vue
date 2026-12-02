<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { inquiryApi } from '../api/operations'
import { inquiryBusinessApi } from '../api/inquiryBusiness'
import { useAuthStore } from '../stores/auth'
import { apiErrorMessage } from '../utils/content'
import { formatMoney } from '../utils/inquiryBusiness'
import { getInquiryWorkflow } from '../utils/inquiryWorkflow'
import { inquiryReferences, followUpLabel } from '../utils/inquiries'
import InquiryBusinessSection from '../components/InquiryBusinessSection.vue'
import InquiryQuotePanel from '../components/InquiryQuotePanel.vue'
import InquiryExecutionPanel from '../components/InquiryExecutionPanel.vue'
import InquiryRequestsPanel from '../components/InquiryRequestsPanel.vue'

const route = useRoute(), auth = useAuthStore()
const lead = ref(null), lifecycle = ref(null), loading = ref(false), error = ref(''), saving = ref(false)
let sequence = 0, mutationSequence = 0, active = true
const id = computed(() => String(route.params.leadId || ''))
const canFinance = computed(() => auth.user?.accountType === 'ADMIN' && auth.hasPermission('/operations/reservations'))
const statusLabels = { CONSULTING: '需求沟通', OPEN: '需求沟通', QUOTED: '等待确认方案', AWAITING_SCHEDULE: '待人工核实档期', AWAITING_BOOKING: '待预约款', READY: '待执行', IN_PROGRESS: '执行中', COMPLETED: '服务已完成', CANCELLED: '已取消' }
const paymentLabels = { PENDING_PAYMENT: '待付款', PAID: '已付款', CLOSED: '已关闭', REFUND_REQUESTED: '退款待审核', REFUNDING: '退款中', REFUNDED: '已退款', REFUND_EXCEPTION: '退款异常' }
const workflow = computed(() => getInquiryWorkflow(lifecycle.value || {}, lead.value || {}))
const selectedStep = ref('quote')
const pendingActions = reactive({ quote: false, execution: '', requests: false })
const selected = computed(() => workflow.value.steps.find(step => step.key === selectedStep.value))
const available = computed(() => selected.value?.available || selectedStep.value === workflow.value.current)
const hasPending = computed(() => pendingActions.quote || pendingActions.execution || pendingActions.requests)
const stagePayments = computed(() => selectedStep.value === 'booking' ? workflow.value.bookingPayments : workflow.value.balancePayments)
const stageAmount = computed(() => selectedStep.value === 'booking' ? workflow.value.acceptedQuote?.bookingFen : workflow.value.acceptedQuote ? workflow.value.acceptedQuote.totalFen - workflow.value.acceptedQuote.bookingFen : null)
const stagePaid = computed(() => selectedStep.value === 'booking' ? workflow.value.bookingPaid : workflow.value.balancePaid)
watch(() => [id.value, lifecycle.value?.stage, lifecycle.value?.status], () => { selectedStep.value = workflow.value.current })
watch(id, () => load(true), { immediate: true })
onBeforeUnmount(() => { active = false; sequence++; mutationSequence++ })

async function load(clear = false) {
  const current = ++sequence
  loading.value = true; error.value = ''
  if (clear) { lead.value = null; lifecycle.value = null; saving.value = false; mutationSequence++; Object.assign(pendingActions, { quote: false, execution: '', requests: false }) }
  if (!/^[1-9]\d*$/.test(id.value)) { error.value = '需求入口无效，请返回咨询列表。'; loading.value = false; return }
  try {
    const [detail, business] = await Promise.all([inquiryApi.detail(id.value), inquiryBusinessApi.detail(id.value)])
    if (current !== sequence || !active) return
    lead.value = detail.data; lifecycle.value = business.data
  } catch (failure) {
    if (current === sequence && active) error.value = apiErrorMessage(failure, '业务进度加载失败，请重试')
  } finally { if (current === sequence && active) loading.value = false }
}

async function mutate(method, body, requestId) {
  if (saving.value) throw new Error('另一项操作正在保存，请稍后重试')
  const currentId = id.value
  const mutation = ++mutationSequence, readSequence = sequence
  const current = () => active && id.value === currentId && mutation === mutationSequence && readSequence === sequence
  saving.value = true
  try {
    const response = method === 'resolve' ? await inquiryBusinessApi.resolve(currentId, requestId, body) : await inquiryBusinessApi[method](currentId, body)
    if (current()) {
      if (response.data?.quotes) lifecycle.value = response.data
      else await load()
    }
    return response.data
  } catch (failure) {
    if (failure.response?.status === 409 && current()) error.value = '记录已变更，草稿仍保留。请刷新业务记录后核对再提交。'
    throw failure
  } finally { if (active && id.value === currentId && mutation === mutationSequence) saving.value = false }
}
</script>

<template>
  <main class="dashboard-content inquiry-business">
    <header class="business-heading"><RouterLink :to="{ name: 'inquiries' }">← 返回咨询列表</RouterLink><el-button :loading="loading" :disabled="saving" @click="load()">刷新业务记录</el-button></header>
    <div v-if="error" class="business-error" role="alert">{{ error }} <button type="button" :disabled="loading || saving" @click="load()">重新读取</button></div>
    <p v-if="loading && !lead" role="status">正在读取需求与业务进度…</p>
    <template v-if="lead && lifecycle">
      <section class="business-overview" aria-label="客户与当前进度">
        <div class="customer-line"><h2>{{ lead.name }}<span>{{ lead.contact }}</span></h2><span class="business-status">{{ statusLabels[lifecycle.stage] || '需求沟通' }}</span></div>
        <div class="customer-meta"><span>{{ lead.serviceLabel || '服务待沟通' }}</span><span>接待：{{ lead.assignedAdminName || '未分配' }}</span><RouterLink :to="{ name: 'inquiries', query: { leadId: String(lead.id), action: 'follow' } }">调整接待计划</RouterLink></div>
        <p v-if="lifecycle.nextStep" class="business-next"><strong>当前待办</strong>{{ lifecycle.nextStep }}</p>
        <details class="customer-details"><summary>客户需求与接待详情</summary><div class="customer-detail-body"><p>需求编号：{{ lead.referenceCode }}</p><p>接待计划：{{ lead.nextAction || '尚未登记' }}</p><p v-if="lead.nextFollowUpAt">跟进时间：{{ followUpLabel(lead.nextFollowUpAt) }}（北京时间）</p><p v-if="lead.serviceNeeds" class="business-preserve">需求说明：{{ lead.serviceNeeds }}</p><p v-for="(reference,index) in inquiryReferences(lead)" :key="`${reference.id}-${index}`">参考作品：{{ reference.title }}</p></div></details>
      </section>
      <el-alert v-if="!lead.customerId" type="info" title="此咨询未关联客户账号，无法在线确认方案或生成客户付款单。请继续使用咨询跟进与勘场功能。" :closable="false" />
      <template v-else>
        <nav class="business-steps" aria-label="业务步骤">
          <button v-for="(step,index) in workflow.steps" :key="step.key" type="button" :data-step="step.key" :aria-current="selectedStep === step.key ? 'step' : undefined" :class="{ active: selectedStep === step.key, future: !step.available && workflow.current !== step.key }" @click="selectedStep = step.key"><span class="step-number">{{ index + 1 }}</span><span class="step-copy"><strong>{{ step.label }}</strong><small>{{ workflow.current === step.key ? '当前 · ' : '' }}{{ step.status }}</small></span></button>
        </nav>
        <div class="business-tools" aria-label="相关业务记录"><button type="button" data-section="requests" :aria-pressed="selectedStep === 'requests'" @click="selectedStep = 'requests'">客户申请<span v-if="workflow.pendingRequests.length" class="pending-count">{{ workflow.pendingRequests.length }} 待处理</span></button><button type="button" data-section="payments" :aria-pressed="selectedStep === 'payments'" @click="selectedStep = 'payments'">全部款项</button><button type="button" data-section="timeline" :aria-pressed="selectedStep === 'timeline'" @click="selectedStep = 'timeline'">进度记录</button></div>
        <div v-if="hasPending" class="business-recovery" role="status"><span>有提交结果待确认，请恢复原操作核对结果。</span><div class="form-actions"><el-button v-if="pendingActions.quote" data-pending="quote" @click="selectedStep = 'quote'">恢复方案提交</el-button><el-button v-if="pendingActions.execution" :data-pending="pendingActions.execution" @click="selectedStep = pendingActions.execution">恢复{{ pendingActions.execution === 'schedule' ? '档期' : '执行' }}提交</el-button><el-button v-if="pendingActions.requests" data-pending="requests" @click="selectedStep = 'requests'">恢复申请处理</el-button></div></div>
        <div v-if="workflow.pendingRequests.length || workflow.refundAttention.length" class="business-attention"><span v-if="workflow.pendingRequests.length">{{ workflow.pendingRequests.length }} 项客户申请待处理</span><button v-if="workflow.pendingRequests.length" type="button" @click="selectedStep = 'requests'">查看申请 →</button><span v-if="workflow.refundAttention.length">{{ workflow.refundAttention.length }} 笔款项需跟进退款</span><button v-if="workflow.refundAttention.length" type="button" @click="selectedStep = 'payments'">查看款项 →</button></div>
        <div class="business-workspace">
          <InquiryBusinessSection v-if="selected && !available && selectedStep !== pendingActions.execution" :title="selected.label" :description="selected.description"><p class="business-hint">{{ workflow.terminal ? '服务已结束，此步骤没有可处理的业务。已有记录可从上方步骤及相关记录查看。' : '此步骤尚未开放，请先完成当前阶段。' }}</p><el-button @click="selectedStep = workflow.current">返回当前步骤</el-button></InquiryBusinessSection>
          <InquiryQuotePanel v-show="selectedStep === 'quote'" :key="`quote-${id}`" :lifecycle="lifecycle" :disabled="saving || loading" :can-publish="workflow.canPublish" :blocked-reason="workflow.quoteBlockedReason" :submit="body => mutate('quote', body)" @refresh="load()" @pending-change="pendingActions.quote = $event" />
          <InquiryBusinessSection v-if="available && (selectedStep === 'booking' || selectedStep === 'execution' && workflow.executionStarted)" :title="selectedStep === 'booking' ? '预约款' : '尾款核对'" :description="workflow.terminal ? '以下为原方案款项记录。服务已结束，退款请单独核对处理。' : selectedStep === 'booking' ? '客户按已确认方案在小程序支付预约款，到账后进入执行安排。' : '执行开始后，客户可在小程序支付尾款；结清后才能登记服务完成。'">
            <div class="stage-payment"><div><span>{{ selectedStep === 'booking' ? '本阶段预约款' : '本方案尾款' }}</span><strong>{{ formatMoney(stageAmount) }}</strong></div><span class="business-status">{{ stageAmount === 0 ? '无需支付' : stagePaid ? '已结清' : workflow.terminal ? '服务已结束' : '待核对收款' }}</span></div>
            <p v-if="stageAmount === 0" class="business-hint">本方案无需{{ selectedStep === 'booking' ? '预约款，核实档期后即可安排执行' : '尾款' }}。</p>
            <p v-else-if="!stagePayments.length" class="business-hint">{{ workflow.terminal ? '本阶段没有付款订单。' : '尚未生成付款订单，请客户打开小程序中的「方案与服务安排」完成支付。' }}</p>
            <article v-for="payment in stagePayments" :key="payment.orderNo || payment.id" class="payment-card"><strong>{{ paymentLabels[payment.status] || payment.status }} · {{ formatMoney(payment.amountFen) }}</strong><p>{{ payment.orderNo }}</p><p v-if="payment.blockedReason" class="business-hint">{{ payment.blockedReason }}</p><RouterLink v-if="canFinance" :to="{ name: 'reservations', query: { orderNo: payment.orderNo } }">查看订单与核对款项 →</RouterLink><p v-else class="business-hint">请有预约收款权限的人员核对订单。</p></article>
            <div class="form-actions"><el-button v-if="!workflow.terminal && selectedStep === 'booking' && workflow.bookingPaid" type="primary" @click="selectedStep = 'execution'">查看执行安排</el-button><el-button :loading="loading" :disabled="saving" @click="load()">刷新付款状态</el-button></div>
          </InquiryBusinessSection>
          <InquiryExecutionPanel v-show="['schedule', 'execution'].includes(selectedStep) && (available || selectedStep === pendingActions.execution)" :key="`execution-${id}`" :lifecycle="lifecycle" :active-stage="selectedStep === 'schedule' ? 'schedule' : 'execution'" :disabled="saving || loading" :can-schedule="workflow.canSchedule" :can-execute="workflow.canExecute" :schedule-blocked-reason="workflow.scheduleBlockedReason" :execution-blocked-reason="workflow.executionBlockedReason" :save-schedule="body => mutate('schedule', body)" :save-execution="body => mutate('execution', body)" @pending-change="pendingActions.execution = $event" />
          <InquiryBusinessSection v-if="selectedStep === 'completed' && workflow.terminal" :title="lifecycle.status === 'CANCELLED' ? '服务已取消' : '服务已完成'">
            <p class="business-hint">{{ lifecycle.status === 'CANCELLED' ? '此需求已停止后续服务与收款。取消不会自动退款，已收款项请到预约收款核对处理。' : '服务执行已完成，可回看方案、执行和收款记录，继续处理客户售后申请。' }}</p>
            <div v-if="lifecycle.execution?.arrangements" class="business-summary"><strong>{{ lifecycle.status === 'CANCELLED' ? '取消前的执行记录' : '服务结果' }}</strong><p class="business-preserve">{{ lifecycle.execution.arrangements }}</p></div>
            <div class="form-actions"><el-button @click="selectedStep = 'payments'">查看全部款项</el-button><el-button @click="selectedStep = 'requests'">查看客户申请</el-button></div>
          </InquiryBusinessSection>
          <InquiryBusinessSection v-show="selectedStep === 'payments'" title="全部关联款项" description="包含各版本的预约款与尾款。退款独立审核，客户申请处理结果不会自动发起退款。">
            <div v-if="lifecycle.financial" class="financial-summary"><span>已收 {{ formatMoney(lifecycle.financial.paidFen) }}</span><span>已退 {{ formatMoney(lifecycle.financial.refundedFen) }}</span><span>合计待收 {{ formatMoney(lifecycle.financial.outstandingFen) }}</span></div>
            <p v-if="!lifecycle.payments?.length" class="business-hint">尚无关联付款记录。</p>
            <article v-for="payment in lifecycle.payments" :key="payment.orderNo || payment.id" class="payment-card"><strong>{{ payment.stage === 'BALANCE' ? '尾款' : '预约款' }} · {{ formatMoney(payment.amountFen) }}</strong><p>{{ paymentLabels[payment.status] || payment.status }} · {{ payment.orderNo }}<span v-if="payment.quoteId"> · 方案 #{{ payment.quoteId }}</span></p><RouterLink v-if="canFinance" :to="{ name: 'reservations', query: { orderNo: payment.orderNo } }">查看订单、同步状态或处理退款 →</RouterLink><p v-else class="business-hint">订单核对与退款由具有预约收款权限的人员处理。</p><p v-if="payment.status === 'REFUND_EXCEPTION'" class="business-error">退款异常，需财务核查商户平台并同步结果。</p></article>
          </InquiryBusinessSection>
          <InquiryRequestsPanel v-show="selectedStep === 'requests'" :key="`requests-${id}`" :lifecycle="lifecycle" :disabled="saving || loading" :resolve="(requestId,body) => mutate('resolve',body,requestId)" @pending-change="pendingActions.requests = $event" />
          <InquiryBusinessSection v-show="selectedStep === 'timeline'" title="客户可见进度记录"><p v-if="!lifecycle.timeline?.length" class="business-hint">尚无业务进度记录。</p><article v-for="entry in lifecycle.timeline" :key="entry.id" class="business-summary"><time>{{ followUpLabel(entry.createdAt) }}（北京时间）</time><p class="business-preserve">{{ entry.message }}</p></article></InquiryBusinessSection>
        </div>
      </template>
    </template>
  </main>
</template>

<style>
.inquiry-business.dashboard-content { display: grid; align-content: start; gap: 10px; grid-template-columns: minmax(0,1fr); padding-top: 16px; }
.inquiry-business > *, .inquiry-business .business-workspace > * { min-width: 0; }
.inquiry-business .business-heading, .inquiry-business .customer-line, .inquiry-business .customer-meta { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px 16px; }
.inquiry-business .business-heading { font-size: 14px; }
.inquiry-business .business-overview { padding: 12px 16px; border: 1px solid #e2e7df; background: #f8faf5; border-radius: 12px; overflow-wrap: anywhere; }
.inquiry-business .customer-line h2 { display: flex; flex-wrap: wrap; gap: 6px 14px; margin: 0; font-size: 18px; line-height: 1.5; }
.inquiry-business .customer-line h2 span { font-size: 15px; font-weight: 500; }
.inquiry-business .customer-meta { justify-content: flex-start; margin-top: 6px; color: #656e66; font-size: 13px; line-height: 1.65; }
.inquiry-business .business-status { display: inline-flex; align-items: center; flex-shrink: 0; padding: 4px 9px; border-radius: 6px; background: #e8f0e8; color: #315748; font-size: 12px; line-height: 1.5; }
.inquiry-business .business-next { display: flex; gap: 8px; margin: 8px 0 0; font-size: 14px; line-height: 1.65; }
.inquiry-business .business-next strong { flex-shrink: 0; color: #315748; }
.inquiry-business .customer-details { margin-top: 6px; font-size: 13px; line-height: 1.7; }
.inquiry-business .customer-details summary { width: fit-content; cursor: pointer; color: #656e66; padding: 3px 0; }
.inquiry-business .customer-detail-body { border-top: 1px solid #e2e7df; margin-top: 10px; padding-top: 2px; }
.inquiry-business .business-steps { display: grid; grid-template-columns: repeat(5,minmax(0,1fr)); gap: 8px; }
.inquiry-business .business-steps button { min-width: 0; display: flex; align-items: center; gap: 10px; padding: 12px; border: 1px solid #dfe5dc; border-radius: 10px; background: #fff; text-align: left; color: #455448; font: inherit; cursor: pointer; }
.inquiry-business .business-steps button.active { border-color: #315d4c; background: #edf3ec; box-shadow: inset 0 0 0 1px #315d4c; }
.inquiry-business .business-steps button.future { color: #747b74; background: #f6f7f3; }
.inquiry-business .step-number { display: grid; place-items: center; width: 25px; height: 25px; flex-shrink: 0; border-radius: 50%; background: #eff2ec; font-size: 12px; }
.inquiry-business .active .step-number { background: #315d4c; color: white; }
.inquiry-business .step-copy { display: grid; min-width: 0; gap: 3px; }
.inquiry-business .step-copy strong { font-size: 14px; line-height: 1.5; }
.inquiry-business .step-copy small { font-size: 12px; line-height: 1.4; }
.inquiry-business .business-tools { display: flex; flex-wrap: wrap; gap: 4px 18px; }
.inquiry-business .business-tools button, .inquiry-business .business-attention button { display: inline-flex; align-items: center; gap: 8px; padding: 6px 0; border: 0; background: transparent; color: #526257; font: inherit; font-size: 13px; cursor: pointer; min-height: 32px; }
.inquiry-business .business-tools button[aria-pressed=true] { color: #244f3d; font-weight: 600; text-decoration: underline; text-underline-offset: 5px; }
.inquiry-business .pending-count { background: #f4e8d0; color: #79532c; border-radius: 5px; padding: 2px 6px; font-size: 12px; }
.inquiry-business .business-attention, .inquiry-business .business-recovery { display: flex; align-items: center; flex-wrap: wrap; gap: 8px 14px; padding: 10px 14px; background: #fbf3e5; border-radius: 8px; color: #79532c; font-size: 13px; line-height: 1.6; }
.inquiry-business .business-workspace { display: grid; gap: 14px; min-width: 0; }
.inquiry-business .business-workspace .business-section { padding: 20px; }
.inquiry-business .business-workspace .business-section > header { margin-bottom: 16px; }
.inquiry-business .business-form { display: grid; gap: 16px; margin-top: 18px; width: 100%; max-width: 840px; }
.inquiry-business .business-form label { display: grid; gap: 8px; min-width: 0; color: #34483c; font-size: 14px; line-height: 1.6; }
.inquiry-business .business-form h3 { margin: 0; font-size: 16px; }
.inquiry-business .business-form .el-date-editor { width: 100%; }
.inquiry-business .business-form input[type=date] { min-height: 38px; min-width: 0; width: 100%; box-sizing: border-box; padding: 7px 12px; border: 1px solid #dcdfe6; border-radius: 4px; font: inherit; }
.inquiry-business .form-pair { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 16px; }
.inquiry-business .form-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.inquiry-business .el-button { flex: 0 1 auto; width: auto; max-width: 100%; min-height: 36px; height: auto; padding: 9px 14px; line-height: 1.4; margin: 0; white-space: normal; }
.inquiry-business .el-button > span { min-width: 0; overflow-wrap: anywhere; }
.inquiry-business .business-form > .el-button { justify-self: start; }
.inquiry-business .business-hint { color: #6c746e; font-size: 13px; line-height: 1.8; }
.inquiry-business .business-error { color: #984339; font-size: 14px; line-height: 1.8; overflow-wrap: anywhere; }
.inquiry-business .business-error button { color: inherit; border: 0; background: none; text-decoration: underline; min-height: 44px; cursor: pointer; }
.inquiry-business .business-summary, .inquiry-business .payment-card { background: #f7f8f4; padding: 16px; border-radius: 8px; margin: 14px 0; overflow-wrap: anywhere; }
.inquiry-business .business-summary p, .inquiry-business .payment-card p { font-size: 14px; line-height: 1.7; white-space: pre-wrap; }
.inquiry-business .stage-payment { display: flex; justify-content: space-between; gap: 14px; flex-wrap: wrap; align-items: center; padding: 18px; background: #f3f6ef; border-radius: 10px; }
.inquiry-business .stage-payment > div { display: grid; gap: 6px; font-size: 13px; color: #626f64; }
.inquiry-business .stage-payment strong { font-size: 28px; color: #315748; font-variant-numeric: tabular-nums; }
.inquiry-business .financial-summary { display: flex; flex-wrap: wrap; gap: 12px 20px; font-size: 14px; }
.inquiry-business .business-preserve { white-space: pre-wrap; overflow-wrap: anywhere; }
.inquiry-business button:focus-visible, .inquiry-business summary:focus-visible { outline: 2px solid #315d4c; outline-offset: 3px; }
@media(max-width:700px) {
  .inquiry-business.dashboard-content { padding-top: 12px; }
  .inquiry-business .form-pair { grid-template-columns: minmax(0,1fr); }
  .inquiry-business .business-overview { padding: 12px 14px; }
  .inquiry-business .business-steps { gap: 4px; }
  .inquiry-business .business-steps button { flex-direction: column; gap: 6px; padding: 8px 4px; align-items: center; text-align: center; }
  .inquiry-business .step-copy strong { font-size: 12px; }
  .inquiry-business .step-copy small { font-size: 12px; }
  .inquiry-business .step-number { width: 22px; height: 22px; }
  .inquiry-business .business-workspace .business-section { padding: 16px; }
  .inquiry-business .business-tools { gap: 0 14px; }
  .inquiry-business .el-button, .inquiry-business .business-tools button, .inquiry-business .business-attention button, .inquiry-business .customer-details summary { min-height: 44px; }
  .inquiry-business .customer-details summary { padding-top: 10px; padding-bottom: 8px; box-sizing: border-box; }
  .inquiry-business .business-next { display: block; }
  .inquiry-business .business-next strong { margin-right: 8px; }
}
</style>
