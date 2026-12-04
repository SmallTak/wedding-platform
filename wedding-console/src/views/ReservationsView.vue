<script setup>
import RowActions from '../components/RowActions.vue'
import { Eye } from '@lucide/vue'
import { onMounted, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { reservationApi } from '../api/reservations'
import { apiErrorMessage, formatDateTime } from '../utils/content'
import ReservationSettingsPanel from '../components/ReservationSettingsPanel.vue'
const route = useRoute(), router = useRouter()
let detailSequence = 0, active = true
const detailLoading = ref(false), detailError = ref('')
const tab = ref('orders'), loading = ref(false), saving = ref(false), error = ref(''), page = ref(1), pageSize = ref(20), total = ref(0), status = ref(''), orders = ref([])
const detail = ref(null), dialog = ref(false), reviewReason = ref(''), progress = reactive({ progress: 'NEW', note: '' })
const labels = { PENDING_PAYMENT: '待付款', PAID: '已付款', CLOSED: '已关闭', REFUND_REQUESTED: '退款待审核', REFUNDING: '退款中', REFUNDED: '已退款', REFUND_EXCEPTION: '退款异常' }
const progressLabels = { NEW: '待联系', CONTACTING: '沟通中', CONFIRMED: '服务已确认', COMPLETED: '服务完成' }
const money = fen => (Number(fen) / 100).toFixed(2)
let sequence = 0
async function load() {
  const current = ++sequence; loading.value = true; error.value = ''
  try { const { data } = await reservationApi.list({ page: page.value - 1, size: pageSize.value, status: status.value || undefined }); if (current !== sequence) return; orders.value = data.content; total.value = data.totalElements } catch (e) { if (current === sequence) error.value = apiErrorMessage(e, '预约加载失败') } finally { if (current === sequence) loading.value = false }
}
function setDetail(data) { detail.value = data; progress.progress = data.progress; progress.note = data.progressNote; reviewReason.value = '' }
async function open(order) {
  const request = ++detailSequence
  detailLoading.value = true; detailError.value = ''; dialog.value = false; saving.value = false
  try {
    const { data } = await reservationApi.detail(order.orderNo)
    if (!active || request !== detailSequence || route.name !== 'reservations') return
    setDetail(data); dialog.value = true
  } catch (e) { if (active && request === detailSequence) detailError.value = apiErrorMessage(e, '订单详情读取失败，请重试') }
  finally { if (active && request === detailSequence) detailLoading.value = false }
}
watch(() => route.query.orderNo, value => {
  if (route.name !== 'reservations') return
  if (value === undefined) { detailSequence++; detailLoading.value = false; dialog.value = false; return }
  if (typeof value === 'string' && /^[A-Za-z0-9_-]{1,100}$/.test(value)) open({ orderNo: value })
  else if (value !== undefined) detailError.value = '订单入口无效，请从列表选择订单'
}, { immediate: true })
onBeforeUnmount(() => { active = false; detailSequence++; sequence++ })
watch(dialog, visible => {
  if (!visible && !detailLoading.value && active && route.name === 'reservations' && route.query.orderNo) {
    const { orderNo, ...query } = route.query
    router.replace({ query })
  }
})
async function refresh() {
  if (saving.value || !detail.value) return
  const orderNo = detail.value.orderNo, request = detailSequence
  const current = () => active && request === detailSequence && detail.value?.orderNo === orderNo
  saving.value = true
  try { const { data } = await reservationApi.sync(orderNo); if (current()) { setDetail(data); load(); ElMessage.success('订单状态已刷新') } }
  catch (e) { if (current()) ElMessage.error(apiErrorMessage(e, '同步失败，请稍后重试')) }
  finally { if (current()) saving.value = false }
}
async function saveProgress() {
  if (saving.value || !detail.value) return
  const orderNo = detail.value.orderNo, request = detailSequence, body = { version: detail.value.version, ...progress }
  const current = () => active && request === detailSequence && detail.value?.orderNo === orderNo
  saving.value = true
  try { const { data } = await reservationApi.progress(orderNo, body); if (current()) { setDetail(data); load(); ElMessage.success('跟进进度已保存') } }
  catch (e) { if (current()) ElMessage.error(apiErrorMessage(e, '保存失败，输入已保留')) }
  finally { if (current()) saving.value = false }
}
async function review(approve) {
  if (saving.value) return
  if (!reviewReason.value.trim()) return ElMessage.warning('请填写处理说明，客户将看到此回复')
  const snapshot = detail.value, request = detailSequence, reason = reviewReason.value.trim()
  const current = () => active && request === detailSequence && detail.value?.orderNo === snapshot.orderNo
  try { await ElMessageBox.confirm(approve ? `同意将 ¥${money(detail.value.amountFen)} 原路退回？` : '确定拒绝本次退款申请？', '处理退款申请', { type: 'warning', confirmButtonText: approve ? '同意退款' : '拒绝申请', cancelButtonText: '返回' }) } catch { return }
  if (!current()) return
  saving.value = true
  try { const { data } = await reservationApi.review(snapshot.orderNo, { version: snapshot.version, approve, reason }); if (current()) { setDetail(data); load(); ElMessage.success(approve ? '退款已受理，到账状态会自动更新' : '处理结果已保存') } } catch (e) { if (current()) ElMessage.error(apiErrorMessage(e, '处理失败，输入已保留')) } finally { if (current()) saving.value = false }
}
onMounted(load)
function orderActions(order) {
  return [{ key: 'detail', label: '查看详情', icon: Eye, onClick: () => open(order) }]
}
</script>
<template><div class="dashboard-content management-content reservations-page"><div class="page-heading"><div><p class="eyebrow">RESERVATIONS</p><h1>预约收款</h1><p>查看预约订单，并处理预约款及退款。</p></div></div>
  <p v-if="detailLoading" role="status">正在读取指定订单…</p><p v-if="detailError" role="alert">{{ detailError }} <el-button v-if="route.query.orderNo" @click="open({ orderNo: route.query.orderNo })">重试读取订单</el-button></p>
  <el-tabs v-model="tab"><el-tab-pane label="预约订单" name="orders"><div class="reservation-toolbar"><el-select v-model="status" clearable placeholder="全部付款状态" @change="page = 1; load()"><el-option v-for="(label, value) in labels" :key="value" :label="label" :value="value"/></el-select><el-button :loading="loading" @click="load">刷新订单</el-button><span>共 {{ total }} 笔</span></div>
    <el-alert v-if="error" :title="error" type="error" :closable="false"/>
    <el-table v-loading="loading" :data="orders" empty-text="暂无预约订单" class="reservation-table"><el-table-column prop="contactName" label="客户" min-width="100"/><el-table-column prop="serviceLabel" label="服务" min-width="140"/><el-table-column prop="eventDate" label="期望日期" min-width="120"/><el-table-column prop="locationText" label="场地" min-width="160" show-overflow-tooltip/><el-table-column label="预约款" min-width="100"><template #default="{ row }">¥{{ money(row.amountFen) }}</template></el-table-column><el-table-column label="付款状态" min-width="130"><template #default="{ row }"><el-tag :type="row.status === 'REFUND_REQUESTED' || row.status === 'REFUND_EXCEPTION' ? 'warning' : 'info'">{{ labels[row.status] }}</el-tag></template></el-table-column><el-table-column label="进度" min-width="120"><template #default="{ row }">{{ progressLabels[row.progress] }}</template></el-table-column><el-table-column label="操作" width="128" fixed="right"><template #default="{ row }"><RowActions :label="row.orderNo" :actions="orderActions(row)" /></template></el-table-column></el-table>
    <div class="reservation-cards"><article v-for="order in orders" :key="order.orderNo"><div><strong>{{ order.contactName }} · {{ order.serviceLabel }}</strong><el-tag>{{ labels[order.status] }}</el-tag></div><p>{{ order.eventDate }} · {{ order.locationText }}</p><div><span>¥{{ money(order.amountFen) }}</span><RowActions :label="order.orderNo" :actions="orderActions(order)" /></div></article><el-empty v-if="!loading && !orders.length" description="暂无预约订单"/></div>
    <el-pagination v-model:current-page="page" :page-size="pageSize" :page-sizes="[10, 20, 50]" :total="total" layout="total, sizes, prev, pager, next" :pager-count="5" background @current-change="load" @size-change="(s) => { pageSize = s; page = 1; load() }"/>
  </el-tab-pane><el-tab-pane label="收款设置" name="settings"><ReservationSettingsPanel/></el-tab-pane></el-tabs>
  <el-drawer v-model="dialog" title="预约详情" :show-close="!saving" :close-on-press-escape="!saving" size="min(760px, 94vw)" class="form-drawer" :close-on-click-modal="false"><template v-if="detail"><div class="detail-heading"><el-tag>{{ labels[detail.status] }}</el-tag><el-button :loading="saving" @click="refresh">同步付款 / 退款状态</el-button></div><dl class="order-fields"><dt v-if="detail.inquiryId">关联需求</dt><dd v-if="detail.inquiryId">#{{ detail.inquiryId }} · {{ detail.paymentStage === 'BALANCE' ? '尾款' : '预约款' }} · 方案 #{{ detail.quoteId }}</dd><dt>订单编号</dt><dd>{{ detail.orderNo }}</dd><dt>联系人</dt><dd>{{ detail.contactName }} · {{ detail.contactPhone }}</dd><dt>服务类型</dt><dd>{{ detail.serviceLabel }}</dd><dt>期望日期</dt><dd>{{ detail.eventDate }}</dd><dt>城市 / 场地</dt><dd>{{ detail.locationText }}</dd><dt>本次款项</dt><dd>{{ detail.paymentLabel }} ¥{{ money(detail.amountFen) }}</dd><dt>创建时间</dt><dd>{{ formatDateTime(detail.createdAt) }}</dd><dt v-if="detail.paidAt">付款时间</dt><dd v-if="detail.paidAt">{{ formatDateTime(detail.paidAt) }}</dd></dl><h3>需求说明</h3><p class="preserve">{{ detail.requirements || '客户未补充' }}</p><h3>参考作品</h3><p v-for="work in detail.references" :key="work.id">{{ work.title }}（#{{ work.id }}）</p><p v-if="!detail.references.length">未选择</p><h3>客户确认的收款及退改约定</h3><p class="preserve terms">{{ detail.terms }}</p>
      <template v-if="detail.status === 'PAID' && !detail.inquiryId"><h3>服务跟进</h3><el-form label-position="top"><el-form-item label="进度"><el-select v-model="progress.progress" :disabled="saving"><el-option v-for="(label, value) in progressLabels" :key="value" :label="label" :value="value"/></el-select></el-form-item><el-form-item label="客户可见的跟进说明"><el-input v-model="progress.note" :disabled="saving" type="textarea" :rows="3" maxlength="1000" show-word-limit/></el-form-item><el-button type="primary" :loading="saving" @click="saveProgress">保存进度</el-button></el-form></template>
      <template v-if="detail.refundReason"><h3>退款申请</h3><p class="preserve">{{ detail.refundReason }}</p><p v-if="detail.refundReviewNote" class="preserve">处理说明：{{ detail.refundReviewNote }}</p></template>
      <template v-if="detail.status === 'REFUND_REQUESTED'"><el-input v-model="reviewReason" :disabled="saving" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="填写处理说明（客户可见）"/><div class="refund-actions"><el-button :disabled="saving" @click="review(false)">拒绝退款</el-button><el-button type="danger" :loading="saving" @click="review(true)">同意全额退款 ¥{{ money(detail.amountFen) }}</el-button></div></template>
      <el-alert v-if="detail.status === 'REFUND_EXCEPTION'" title="微信退款异常，请在商户平台核查处理后同步状态。" type="warning" :closable="false"/>
    </template><template #footer><el-button :disabled="saving" @click="dialog = false">关闭</el-button></template></el-drawer>
</div></template>
<style scoped>.reservations-page{grid-template-columns:minmax(0,1fr)}.reservations-page>*{min-width:0}.page-heading h1{font-size:24px;margin:0 0 8px}.page-heading p{color:#767d77;line-height:1.8;margin:0 0 10px}.page-heading .eyebrow{font-size:12px;letter-spacing:2px}.reservation-toolbar{display:flex;align-items:center;gap:12px;flex-wrap:wrap;margin:12px 0 22px}.reservation-toolbar .el-select{width:210px}.reservation-toolbar span{color:#7c837d}.reservation-cards{display:none}.el-pagination{margin:24px 0;max-width:100%;overflow-x:auto}.detail-heading{display:flex;justify-content:space-between;gap:12px;flex-wrap:wrap}.order-fields{display:grid;grid-template-columns:110px minmax(0,1fr);gap:12px;margin:24px 0}.order-fields dt{color:#7c837d}.order-fields dd{margin:0;overflow-wrap:anywhere}.preserve{white-space:pre-wrap;overflow-wrap:anywhere;line-height:1.8}.terms{background:#f8f7f2;padding:16px;border-radius:8px}.refund-actions{display:flex;justify-content:flex-end;gap:12px;flex-wrap:wrap;margin-top:20px}.refund-actions .el-button{margin:0}@media(max-width:700px){.reservation-table{display:none}.reservation-cards{display:block;font-size:14px;line-height:1.65}.reservation-cards strong{min-width:0;overflow-wrap:anywhere}.reservation-cards .el-tag{flex-shrink:0;max-width:100%;height:auto;min-height:26px;padding:3px 9px;white-space:normal;line-height:1.5}.reservation-cards .el-tag :deep(.el-tag__content){overflow-wrap:anywhere;white-space:normal}.reservation-cards article{background:white;padding:18px;border:1px solid #e5e8e5;border-radius:10px;margin:16px 0}.reservation-cards article>div{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}.reservation-cards p{color:#7c837d;overflow-wrap:anywhere}.order-fields{grid-template-columns:85px minmax(0,1fr)}}
</style>
