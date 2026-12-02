<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import InquiryBusinessSection from './InquiryBusinessSection.vue'
import { followUpInput, followUpInstant, followUpLabel } from '../utils/inquiries'
import { newBusinessRequestId, pendingBusinessStorage } from '../utils/inquiryBusiness'
import { useAuthStore } from '../stores/auth'
import { apiErrorMessage } from '../utils/content'

const props = defineProps({ lifecycle: Object, saveSchedule: Function, saveExecution: Function, disabled: Boolean, activeStage: { type: String, default: 'schedule' }, canSchedule: { type: Boolean, default: true }, canExecute: { type: Boolean, default: true }, scheduleBlockedReason: { type: String, default: '' }, executionBlockedReason: { type: String, default: '' } })
const emit = defineEmits(['pending-change'])
const schedule = reactive({ eventDate: props.lifecycle.schedule?.eventDate || '', locationText: props.lifecycle.schedule?.locationText || '', note: props.lifecycle.schedule?.note || '' })
const scheduleEditing = ref(props.lifecycle.schedule?.status !== 'CONFIRMED')
const execution = reactive({ status: 'PLANNED', scheduledAt: '', arrangements: '', internalNote: '' })
if (props.lifecycle.execution?.status !== 'NOT_STARTED') {
  Object.assign(execution, { status: props.lifecycle.execution?.status || 'PLANNED', scheduledAt: followUpInput(props.lifecycle.execution?.scheduledAt), arrangements: props.lifecycle.execution?.arrangements || '', internalNote: props.lifecycle.internalNote || '' })
}
const storage = pendingBusinessStorage(useAuthStore().user?.id, props.lifecycle.inquiryId, 'execution')
const error = ref(''), saving = ref(''), pending = ref(storage.read())
watch(pending, value => storage.write(value), { flush: 'sync' })
watch(pending, value => emit('pending-change', value?.kind || ''), { immediate: true, flush: 'sync' })
if (pending.value?.kind === 'schedule') Object.assign(schedule, pending.value.body)
if (pending.value?.kind === 'execution') Object.assign(execution, { ...pending.value.body, scheduledAt: followUpInput(pending.value.body.scheduledAt) })
const readOnly = computed(() => props.lifecycle.status !== 'OPEN')
const locked = computed(() => props.disabled || readOnly.value || !!saving.value || !!pending.value)
const scheduleLocked = computed(() => locked.value || !props.canSchedule)
const executionLocked = computed(() => locked.value || !props.canExecute)
const transitions = computed(() => pending.value?.kind === 'execution' ? [pending.value.body.status] : ['IN_PROGRESS','COMPLETED'].includes(props.lifecycle.execution?.status) ? ['COMPLETED'] : props.lifecycle.execution?.status === 'PLANNED' ? ['PLANNED', 'IN_PROGRESS'] : ['PLANNED'])
const labels = { NOT_STARTED: '尚未安排执行', PLANNED: '已安排', IN_PROGRESS: '执行中', COMPLETED: '服务已完成' }
watch(transitions, values => { if (!values.includes(execution.status)) execution.status = values[0] }, { immediate: true })

function fillSchedule() {
  const quote = props.lifecycle.quotes?.find(item => item.id === props.lifecycle.acceptedQuoteId)
  Object.assign(schedule, { eventDate: props.lifecycle.schedule?.eventDate || quote?.eventDate || '', locationText: props.lifecycle.schedule?.locationText || quote?.locationText || '', note: '' })
}
function fillExecution() {
  const current = props.lifecycle.execution || {}
  Object.assign(execution, { status: transitions.value.includes(current.status) ? current.status : transitions.value[0], scheduledAt: followUpInput(current.scheduledAt), arrangements: current.arrangements || '', internalNote: props.lifecycle.internalNote || '' })
}
async function save(kind) {
  if (saving.value || props.disabled || (readOnly.value && !pending.value)) return
  if (pending.value && pending.value.kind !== kind) return
  if (!pending.value && (kind === 'schedule' ? !props.canSchedule : !props.canExecute)) return
  let body = pending.value?.body
  if (!body && kind === 'schedule') {
    if (!schedule.eventDate || !schedule.locationText.trim() || !schedule.note.trim()) return ElMessage.error('请填写核实后的活动日期、场地及核实说明')
    body = { ...schedule, version: props.lifecycle.version, locationText: schedule.locationText.trim(), note: schedule.note.trim() }
  } else if (!body) {
    const scheduledAt = followUpInstant(execution.scheduledAt)
    if ((execution.status === 'PLANNED' && (!scheduledAt || Date.parse(scheduledAt) <= Date.now())) || !execution.arrangements.trim()) return ElMessage.error('请填写客户可见的执行安排，计划执行需要未来的执行时间')
    body = { ...execution, version: props.lifecycle.version, scheduledAt, arrangements: execution.arrangements.trim(), internalNote: execution.internalNote.trim() || null }
  }
  if (!pending.value) pending.value = { kind, body: { ...body, requestId: newBusinessRequestId() } }
  body = pending.value.body
  saving.value = kind; error.value = ''
  try {
    await (kind === 'schedule' ? props.saveSchedule(body) : props.saveExecution(body))
    pending.value = null
    if (kind === 'schedule') scheduleEditing.value = false
    ElMessage.success(kind === 'schedule' ? '人工核实结果已保存' : '执行进度已保存')
  } catch (failure) { error.value = apiErrorMessage(failure, '保存结果待确认，请重试原操作'); if ([400,403,404,409].includes(failure.response?.status)) pending.value = null }
  finally { saving.value = '' }
}
</script>

<template>
  <InquiryBusinessSection :title="activeStage === 'schedule' ? '人工核实档期' : '执行安排与结果'" :description="activeStage === 'schedule' ? '先由团队核实场地、时间与执行资源。收到款项不会自动锁定档期。' : '客户可见安排与内部执行记录分开填写，完成前请核对服务与结款情况。'">
    <div v-show="activeStage === 'schedule'">
      <div v-if="lifecycle.schedule?.status === 'CONFIRMED'" class="business-summary"><strong>已登记的档期</strong><p>{{ lifecycle.schedule.eventDate }} · {{ lifecycle.schedule.locationText }}</p><p>{{ lifecycle.schedule.note }}</p></div>
      <p v-else class="business-hint">尚未人工确认档期。请先核对客户已确认的方案与执行资源。</p>
      <p v-if="!canSchedule && scheduleBlockedReason && pending?.kind !== 'schedule'" class="business-hint">{{ scheduleBlockedReason }}</p>
      <div v-if="lifecycle.schedule?.status === 'CONFIRMED' && !scheduleEditing && pending?.kind !== 'schedule'" class="form-actions"><el-button :disabled="scheduleLocked" @click="scheduleEditing = true">调整核实记录</el-button></div>
      <form v-show="(scheduleEditing || lifecycle.schedule?.status !== 'CONFIRMED') && canSchedule && !readOnly || pending?.kind === 'schedule'" class="business-form" @submit.prevent="save('schedule')">
        <h3>人工核实档期</h3>
        <div v-if="lifecycle.acceptedQuoteId" class="form-actions"><el-button :disabled="scheduleLocked" @click="fillSchedule">读取客户确认的日期与场地</el-button></div>
        <label>核实后的活动日期 *<input v-model="schedule.eventDate" type="date" :disabled="scheduleLocked" /></label>
        <label>核实后的场地 *<el-input v-model="schedule.locationText" maxlength="300" :disabled="scheduleLocked" /></label>
        <label>核实说明（客户可见）*<el-input v-model="schedule.note" type="textarea" :rows="3" maxlength="2000" :disabled="scheduleLocked" /></label>
        <div class="form-actions"><el-button native-type="submit" type="primary" :loading="saving === 'schedule'" :disabled="scheduleLocked || !lifecycle.acceptedQuoteId">确认已人工核实</el-button><el-button v-if="lifecycle.schedule?.status === 'CONFIRMED' && !pending" :disabled="!!saving || disabled" @click="scheduleEditing = false">收起编辑（保留草稿）</el-button></div>
      </form>
    </div>
    <div v-show="activeStage === 'execution'">
      <div v-if="lifecycle.execution" class="business-summary"><strong>{{ lifecycle.status === 'CANCELLED' ? '服务已取消，以下保留取消前的执行记录' : labels[lifecycle.execution.status] || lifecycle.execution.status }}</strong><p v-if="lifecycle.execution.scheduledAt">{{ followUpLabel(lifecycle.execution.scheduledAt) }}（北京时间）</p><p>{{ lifecycle.execution.arrangements }}</p><p v-if="lifecycle.internalNote">内部记录：{{ lifecycle.internalNote }}</p></div>
      <p v-if="!canExecute && executionBlockedReason && pending?.kind !== 'execution'" class="business-hint">{{ executionBlockedReason }}</p>
      <form v-show="canExecute && !readOnly || pending?.kind === 'execution'" class="business-form" @submit.prevent="save('execution')">
        <h3>执行安排与结果</h3>
        <div v-if="lifecycle.execution" class="form-actions"><el-button :disabled="executionLocked" @click="fillExecution">读取当前执行安排</el-button></div>
        <label>执行阶段<el-select v-model="execution.status" :disabled="executionLocked"><el-option v-for="value in transitions" :key="value" :label="labels[value]" :value="value" /></el-select></label>
        <label>执行时间（北京时间）*<el-date-picker v-model="execution.scheduledAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" format="YYYY-MM-DD HH:mm" :disabled="executionLocked" /></label>
        <label>客户可见执行安排 / 完成说明 *<el-input v-model="execution.arrangements" type="textarea" :rows="4" maxlength="4000" placeholder="填写执行团队、负责人、工作安排或完成结果" :disabled="executionLocked" /></label>
        <label>内部执行记录（客户不可见）<el-input v-model="execution.internalNote" type="textarea" :rows="3" maxlength="4000" :disabled="executionLocked" /></label>
        <div class="form-actions"><el-button native-type="submit" type="primary" :loading="saving === 'execution'" :disabled="executionLocked || lifecycle.schedule?.status !== 'CONFIRMED'">保存执行进度</el-button></div>
      </form>
    </div>
    <div v-if="pending" class="business-hint"><p>提交结果待确认，表单已冻结。</p><div class="form-actions"><el-button :disabled="disabled || !!saving" @click="save(pending.kind)">重试原操作</el-button></div></div>
    <p v-if="error" class="business-error" role="alert">{{ error }}</p>
  </InquiryBusinessSection>
</template>
