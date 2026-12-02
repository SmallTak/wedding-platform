<script setup>
import { computed, onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { reservationApi } from '../api/reservations'
import { apiErrorMessage } from '../utils/content'
const form = reactive({ version: 0, enabled: false, amountYuan: 0, paymentLabel: '预约款', terms: '' })
const loading = ref(false), saving = ref(false), ready = ref(false), loaded = ref(false), error = ref(''), original = ref('')
const dirty = computed(() => loaded.value && original.value !== JSON.stringify(form))
async function discard() { if (!dirty.value) return true; try { await ElMessageBox.confirm('尚未保存的收款设置将丢失，确定继续？', '未保存修改', { type: 'warning' }); return true } catch { return false } }
async function load() {
  if (!await discard()) return
  loading.value = true; error.value = ''
  try { const { data } = await reservationApi.settings(); ready.value = data.paymentReady; Object.assign(form, { version: data.version, enabled: data.enabled, amountYuan: data.amountFen / 100, paymentLabel: data.paymentLabel, terms: data.terms }); loaded.value = true; original.value = JSON.stringify(form) } catch (e) { error.value = apiErrorMessage(e, '收款设置加载失败') } finally { loading.value = false }
}
async function save() {
  if (saving.value || !loaded.value) return
  if (!form.paymentLabel.trim()) return ElMessage.warning('请填写款项名称')
  if (!Number.isFinite(form.amountYuan) || form.amountYuan < 0) return ElMessage.warning('请填写有效金额')
  if (form.enabled && (!ready.value || form.amountYuan <= 0 || !form.terms.trim())) return ElMessage.warning('启用前请配置金额、条款并完成微信支付配置')
  try {
    if (form.enabled) await ElMessageBox.confirm(`保存后，新预约按 ¥${form.amountYuan.toFixed(2)} 收款。请确认金额和条款已与实际业务约定一致。`, '确认收款设置', { confirmButtonText: '保存设置', cancelButtonText: '继续编辑' })
  } catch { return }
  saving.value = true
  try { const { data } = await reservationApi.updateSettings({ version: form.version, enabled: form.enabled, amountFen: Math.round(form.amountYuan * 100), paymentLabel: form.paymentLabel.trim(), terms: form.terms.trim() }); form.version = data.version; form.paymentLabel = data.paymentLabel; form.terms = data.terms; ready.value = data.paymentReady; original.value = JSON.stringify(form); ElMessage.success('收款设置已保存') } catch (e) { ElMessage.error(apiErrorMessage(e, '保存失败，编辑内容已保留')) } finally { saving.value = false }
}
function beforeUnload(event) { if (dirty.value) { event.preventDefault(); event.returnValue = '' } }
onMounted(() => { load(); window.addEventListener('beforeunload', beforeUnload) })
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))
onBeforeRouteLeave(discard)
</script>
<template><section class="reservation-settings" v-loading="loading"><div class="settings-heading"><div><h2>固定预约收款</h2><p>适用于先预约付款、再沟通具体方案的定制服务。所有服务统一收取此金额。</p></div><el-button :disabled="saving" @click="load">重新加载</el-button></div>
  <el-alert v-if="error" :title="error" type="error" :closable="false"/>
  <template v-if="loaded"><el-alert :title="ready ? '微信支付参数已配置，正式开放前仍需完成真机支付、回调和退款验收。' : '微信支付尚未配置，可先保存金额与条款草稿。'" :type="ready ? 'info' : 'warning'" :closable="false"/>
    <el-form label-position="top" class="settings-form"><el-form-item label="开放预约收款"><el-switch v-model="form.enabled" :disabled="saving || (!ready && !form.enabled)"/><span class="hint">关闭后暂停新订单及未支付订单付款，退款处理继续。</span></el-form-item>
      <el-form-item label="固定金额（元）"><el-input-number v-model="form.amountYuan" :min="0" :max="1000000" :precision="2" :step="100" :disabled="saving"/></el-form-item>
      <el-form-item label="款项名称"><el-input v-model="form.paymentLabel" maxlength="40" show-word-limit :disabled="saving" placeholder="请填写与合同约定一致的名称"/></el-form-item>
      <el-form-item label="收款及退改约定"><el-input v-model="form.terms" type="textarea" :rows="9" maxlength="8000" show-word-limit :disabled="saving" placeholder="请明确这笔款项对应的服务、是否抵扣、退款条件、是否锁定档期，以及后续方案和报价确认方式。"/></el-form-item>
      <p class="hint">客户提交前必须确认条款。订单保存当时的金额与条款，后续修改不影响历史订单。若使用“定金”，请先确认合同及法定比例要求。</p>
      <el-button type="primary" :loading="saving" :disabled="!dirty || loading" @click="save">保存收款设置</el-button><span v-if="dirty" class="hint">有未保存修改</span>
    </el-form>
  </template>
</section></template>
<style scoped>.reservation-settings{background:white;border:1px solid #e5e8e5;border-radius:12px;padding:24px}.settings-heading{display:flex;justify-content:space-between;gap:20px;margin-bottom:20px}.settings-heading h2{margin:0;font-size:20px}.settings-heading p,.hint{color:#767d77;font-size:13px;line-height:1.8}.settings-form{max-width:780px;margin-top:24px}.hint{margin-left:10px}@media(max-width:600px){.settings-heading{display:block}.reservation-settings{padding:16px}.hint{display:block;margin:8px 0}.settings-heading .el-button{margin-top:10px}}</style>
