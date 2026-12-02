<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import InquiryBusinessSection from './InquiryBusinessSection.vue'
import { newBusinessRequestId, pendingBusinessStorage } from '../utils/inquiryBusiness'
import { useAuthStore } from '../stores/auth'
import { apiErrorMessage } from '../utils/content'
const props = defineProps({ lifecycle: Object, resolve: Function, disabled: Boolean })
const emit = defineEmits(['pending-change'])
const storage = pendingBusinessStorage(useAuthStore().user?.id, props.lifecycle.inquiryId, 'requests')
const messages = reactive({}), saving = ref(null), error = ref(''), pending = ref(storage.read())
watch(pending, value => storage.write(value), { flush: 'sync' })
watch(pending, value => emit('pending-change', Boolean(value)), { immediate: true, flush: 'sync' })
if (pending.value) messages[pending.value.id] = pending.value.body.customerMessage
const types = { RESCHEDULE: '改期申请', CANCEL: '取消申请', AFTER_SALES: '售后申请', AFTERSALE: '售后申请' }
const statuses = { PENDING: '待处理', APPROVED: '已同意', REJECTED: '已拒绝' }
async function decide(request, decision) {
  if (saving.value || props.disabled) return
  if (pending.value && (pending.value.id !== request.id || pending.value.decision !== decision)) return
  const customerMessage = pending.value?.body.customerMessage || messages[request.id]?.trim()
  if (!customerMessage) return ElMessage.error('请填写客户可见的处理说明')
  if (!pending.value && decision === 'APPROVE' && request.type === 'CANCEL') {
    try { await ElMessageBox.confirm('同意取消将停止新的收款；已收款项须另行通过财务退款审核。确认已与客户核对？', '确认取消需求', { confirmButtonText: '同意取消', cancelButtonText: '返回检查', type: 'warning' }) } catch { return }
  }
  if (!pending.value) pending.value = { id: request.id, decision, body: { version: props.lifecycle.version, requestId: newBusinessRequestId(), decision, customerMessage } }
  saving.value = request.id; error.value = ''
  try { await props.resolve(request.id, pending.value.body); pending.value = null; delete messages[request.id]; ElMessage.success('处理结果已保存') }
  catch (failure) { error.value = apiErrorMessage(failure, '处理结果待确认，请重试原操作'); if ([400,403,404,409].includes(failure.response?.status)) pending.value = null }
  finally { saving.value = null }
}
</script>

<template>
  <InquiryBusinessSection title="改期、取消与售后" description="处理结果对客户可见。取消与退款分开处理，批准取消不代表已经退款。">
    <p v-if="!lifecycle.requests?.length" class="business-hint">暂无客户申请。</p>
    <article v-for="request in lifecycle.requests" :key="request.id" class="request-card">
      <h3>{{ types[request.type] || request.type }} · {{ statuses[request.status] || request.status }}</h3>
      <p class="business-preserve">{{ request.reason }}</p>
      <p v-if="request.requestedDate || request.eventDate">期望日期：{{ request.requestedDate || request.eventDate }}</p>
      <p v-if="request.customerMessage || request.reply" class="business-preserve">处理说明：{{ request.customerMessage || request.reply }}</p>
      <div v-if="request.status === 'PENDING'" class="business-form">
        <label>客户可见处理说明 *<el-input v-model="messages[request.id]" type="textarea" :rows="3" maxlength="2000" :disabled="disabled || !!saving || !!pending" /></label>
        <div class="form-actions"><el-button :disabled="disabled || !!saving || !!pending" @click="decide(request, 'REJECT')">拒绝申请</el-button><el-button type="primary" :loading="saving === request.id" :disabled="disabled || !!saving || !!pending" @click="decide(request, 'APPROVE')">同意申请</el-button></div>
      </div>
    </article>
    <div v-if="pending" class="business-hint">处理结果待确认，回复已冻结。<el-button :disabled="disabled || !!saving" @click="decide({ id: pending.id }, pending.decision)">重试原处理</el-button></div>
    <p v-if="error" class="business-error" role="alert">{{ error }}</p>
  </InquiryBusinessSection>
</template>

<style scoped>
.request-card { border-top: 1px solid #e2e7df; padding: 18px 0; overflow-wrap: anywhere; }
.request-card h3 { font-size: 15px; }
</style>
