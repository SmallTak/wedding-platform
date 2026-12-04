<script setup>
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw, Trash2 } from '@lucide/vue'
import { shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const loading = ref(false)
const orders = ref([])
const receivers = ref([])
const query = ref('')
const PAGE_SIZE = 20
const page = ref(1)
const detail = ref(null)
const detailVisible = ref(false)
const notifyForm = reactive({ bindCode: '' })
const qrUrl = ref('')
const qrLoading = ref(false)
const qrError = ref('')

const payForm = reactive({
  merchantId: '', merchantSerial: '', apiV3Key: '', publicKeyId: '', notifyBaseUrl: '',
})
const payState = reactive({
  apiV3KeySet: false, privateKeyConfigured: false, publicKeyConfigured: false, paymentReady: false,
})
const pointsForm = reactive({ pointsPerYuan: 1 })
const savingPay = ref(false)
const savingPoints = ref(false)

const statusLabels = { UNPAID: '待支付', PAID: '已支付', COMPLETED: '已完成', CANCELLED: '已取消' }
const notifyLabels = { SKIPPED: '未通知', SENT: '已通知', FAILED: '通知失败' }

const filtered = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!keyword) return orders.value
  return orders.value.filter((item) =>
    [item.orderNo, item.customerName, item.mobile, item.contactPhone,
      ...(item.items || []).map((entry) => entry.productName)]
      .filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(keyword)),
  )
})
const paged = computed(() => filtered.value.slice((page.value - 1) * PAGE_SIZE, page.value * PAGE_SIZE))

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [orderResult, configResult, receiverResult, payResult] = await Promise.all([
      shopApi.orders(), shopApi.notifyConfig(), shopApi.notifyReceivers(), shopApi.payConfig(),
    ])
    orders.value = orderResult.data
    notifyForm.bindCode = configResult.data.bindCode || ''
    receivers.value = receiverResult.data
    applyPayConfig(payResult.data)
    await loadQr()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '订单加载失败'))
  } finally {
    loading.value = false
  }
}

function applyPayConfig(data) {
  payForm.merchantId = data.merchantId || ''
  payForm.merchantSerial = data.merchantSerial || ''
  payForm.apiV3Key = data.apiV3KeySet ? data.apiV3KeyMasked : ''
  payForm.publicKeyId = data.publicKeyId || ''
  payForm.notifyBaseUrl = data.notifyBaseUrl || ''
  payState.apiV3KeySet = !!data.apiV3KeySet
  payState.privateKeyConfigured = !!data.privateKeyConfigured
  payState.publicKeyConfigured = !!data.publicKeyConfigured
  payState.paymentReady = !!data.paymentReady
  pointsForm.pointsPerYuan = data.pointsPerYuan == null ? 1 : Number(data.pointsPerYuan)
}

async function savePayConfig() {
  savingPay.value = true
  try {
    const result = await shopApi.updatePayConfig({ ...payForm })
    applyPayConfig(result.data)
    ElMessage.success(payState.paymentReady ? '支付配置已保存，微信支付已开通' : '支付配置已保存（配置齐全后自动开通）')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '支付配置保存失败'))
  } finally {
    savingPay.value = false
  }
}

async function savePointsRule() {
  savingPoints.value = true
  try {
    const result = await shopApi.updatePointsRule({ pointsPerYuan: pointsForm.pointsPerYuan })
    applyPayConfig(result.data)
    ElMessage.success('赠积分规则已保存')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '赠积分规则保存失败'))
  } finally {
    savingPoints.value = false
  }
}

async function uploadKey(kind, event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  try {
    const result = await shopApi.uploadPayKey(kind, file)
    applyPayConfig(result.data)
    ElMessage.success(kind === 'private' ? '商户私钥已上传' : '微信支付公钥已上传')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '密钥上传失败'))
  }
}

function phoneOf(item) {
  return item.contactPhone || item.mobile || '未留电话'
}

function itemsText(item) {
  return (item.items || []).map((entry) => `${entry.productName} ×${entry.quantity}`).join('、')
}

function openDetail(item) {
  detail.value = item
  detailVisible.value = true
}

function statusOptions(item) {
  if (item.status === 'PAID') return ['PAID', 'COMPLETED', 'CANCELLED']
  if (item.status === 'UNPAID') return ['UNPAID', 'CANCELLED']
  return [item.status]
}

async function changeStatus(item, status) {
  if (status === item.status) return
  try {
    const result = await shopApi.updateOrderStatus(item.id, status)
    replaceOrder(result.data)
    ElMessage.success('状态已更新')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '状态更新失败'))
    await load()
  }
}

async function markPaid(item) {
  try {
    await ElMessageBox.confirm(`确认订单 ${item.orderNo} 已线下收款 ¥${Number(item.totalAmount || 0).toFixed(2)}？确认后按规则赠送积分。`, '确认收款', { type: 'warning' })
  } catch {
    return
  }
  try {
    const result = await shopApi.markOrderPaid(item.id)
    replaceOrder(result.data)
    ElMessage.success('已确认收款，积分已赠送')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '确认收款失败'))
  }
}

function replaceOrder(updated) {
  const index = orders.value.findIndex((entry) => entry.id === updated.id)
  if (index >= 0) orders.value[index] = updated
  if (detail.value?.id === updated.id) detail.value = updated
}

async function loadQr() {
  if (qrUrl.value) {
    URL.revokeObjectURL(qrUrl.value)
    qrUrl.value = ''
  }
  qrError.value = ''
  if (!notifyForm.bindCode.trim()) return
  qrLoading.value = true
  try {
    const result = await shopApi.notifyQrCode()
    qrUrl.value = URL.createObjectURL(result.data)
  } catch (error) {
    qrError.value = await blobErrorMessage(error, '小程序码生成失败，请稍后重试')
  } finally {
    qrLoading.value = false
  }
}

async function blobErrorMessage(error, fallback) {
  try {
    const data = error?.response?.data
    if (data instanceof Blob) {
      const parsed = JSON.parse(await data.text())
      return parsed.message || fallback
    }
  } catch {
    // fall through to the generic message
  }
  return apiErrorMessage(error, fallback)
}

onBeforeUnmount(() => {
  if (qrUrl.value) URL.revokeObjectURL(qrUrl.value)
})

async function removeReceiver(receiver) {
  try {
    await ElMessageBox.confirm(`移除接收人「${receiver.displayName || receiver.userId}」后将不再收到订单通知。`, '移除接收人', { type: 'warning' })
  } catch {
    return
  }
  try {
    await shopApi.removeNotifyReceiver(receiver.id)
    ElMessage.success('已移除')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '移除失败'))
  }
}
</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <section class="dashboard-section management-panel">
      <div class="management-toolbar">
        <h2 class="category-heading">甄选订单</h2>
        <TableSearch v-model="query" placeholder="搜索单号、客户、电话或商品" aria-label="搜索订单" @input="page = 1" @clear="page = 1" />
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
        </div>
      </div>

      <div class="management-table order-management-table" role="table" aria-label="甄选订单">
        <div class="management-row management-table-head" role="row">
          <span>订单</span><span>客户</span><span>电话</span><span>商品</span><span>总金额</span><span>赠送积分</span><span>支付时间</span><span>状态</span><span>操作</span>
        </div>
        <article v-for="item in paged" :key="item.id" class="management-row" role="row">
          <div class="primary-cell" data-label="订单">
            <strong>{{ item.orderNo }}</strong>
            <small>{{ formatDateTime(item.createdAt) }}</small>
          </div>
          <span data-label="客户">{{ item.customerName }}</span>
          <span data-label="电话">{{ phoneOf(item) }}</span>
          <span data-label="商品" class="items-cell">{{ itemsText(item) }}</span>
          <span data-label="总金额">¥{{ Number(item.totalAmount || 0).toFixed(2) }}（{{ item.itemCount }} 件）</span>
          <span data-label="赠送积分">{{ item.pointsAwarded || 0 }}</span>
          <span data-label="支付时间">{{ item.paidAt ? formatDateTime(item.paidAt) : '—' }}</span>
          <span data-label="状态">
            <el-select :model-value="item.status" size="small" style="width: 104px" @change="changeStatus(item, $event)">
              <el-option v-for="value in statusOptions(item)" :key="value" :label="statusLabels[value] || value" :value="value" />
            </el-select>
          </span>
          <span data-label="操作" class="row-actions">
            <button class="link-command" type="button" @click="openDetail(item)">详情</button>
            <button v-if="item.status === 'UNPAID'" class="link-command" type="button" @click="markPaid(item)">确认收款</button>
          </span>
        </article>
        <EmptyState v-if="!loading && !filtered.length" text="暂无订单" />
      </div>
      <el-pagination
        v-if="filtered.length > PAGE_SIZE"
        class="management-pagination"
        background
        layout="prev, pager, next"
        :pager-count="5"
        :current-page="page"
        :page-size="PAGE_SIZE"
        :total="filtered.length"
        @current-change="page = $event"
      />
    </section>

    <section class="dashboard-section management-panel config-panel">
      <h2 class="category-heading">微信支付配置</h2>
      <p class="config-note">
        当前状态：<strong>{{ payState.paymentReady ? '微信支付已开通' : '支付未配置（客户下单时将提示支付未配置）' }}</strong>。
        在微信支付商户平台开通商户号后，把商户号、证书序列号、APIv3 密钥填在这里，并上传商户私钥（apiclient_key.pem）与微信支付公钥（pub_key.pem）和公钥 ID，保存后立即生效。
      </p>
      <el-form label-width="130px" class="pay-form">
        <el-form-item label="商户号">
          <el-input v-model="payForm.merchantId" placeholder="微信支付商户号" />
        </el-form-item>
        <el-form-item label="证书序列号">
          <el-input v-model="payForm.merchantSerial" placeholder="商户 API 证书序列号" />
        </el-form-item>
        <el-form-item label="APIv3 密钥">
          <el-input v-model="payForm.apiV3Key" type="password" show-password :placeholder="payState.apiV3KeySet ? '已设置，重新输入可更换' : '32 位 APIv3 密钥'" />
        </el-form-item>
        <el-form-item label="公钥 ID">
          <el-input v-model="payForm.publicKeyId" placeholder="微信支付公钥 ID（PUB_KEY_ID_…）" />
        </el-form-item>
        <el-form-item label="回调域名">
          <el-input v-model="payForm.notifyBaseUrl" placeholder="https://vlinkbox.cn" />
        </el-form-item>
        <el-form-item label="商户私钥">
          <span class="key-state">{{ payState.privateKeyConfigured ? '已上传' : '未上传' }}</span>
          <label class="upload-label">上传 apiclient_key.pem<input type="file" accept=".pem" hidden @change="uploadKey('private', $event)" /></label>
        </el-form-item>
        <el-form-item label="微信支付公钥">
          <span class="key-state">{{ payState.publicKeyConfigured ? '已上传' : '未上传' }}</span>
          <label class="upload-label">上传 pub_key.pem<input type="file" accept=".pem" hidden @change="uploadKey('public', $event)" /></label>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingPay" @click="savePayConfig">保存支付配置</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="dashboard-section management-panel config-panel">
      <h2 class="category-heading">赠积分规则</h2>
      <p class="config-note">客户支付成功后，按订单金额赠送积分：每消费 1 元赠送下方设置的积分（可填小数，如 0.5），计算结果向下取整，同一订单只赠一次。</p>
      <el-form label-width="130px" class="pay-form">
        <el-form-item label="每元赠积分">
          <el-input-number v-model="pointsForm.pointsPerYuan" :min="0" :max="100" :step="0.5" :precision="2" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingPoints" @click="savePointsRule">保存规则</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="dashboard-section management-panel config-panel">
      <h2 class="category-heading">微信订阅通知</h2>
      <p class="config-note">客户支付成功后，系统会给买家和已订阅的接收人发一条微信订阅消息。让接收人用微信扫下方小程序码，直达订阅页点一次订阅即可登记。</p>
      <div class="qr-block">
        <div v-if="!notifyForm.bindCode.trim()" class="config-note">订阅小程序码暂未生成，请稍后刷新重试。</div>
        <div v-else-if="qrLoading" class="config-note">正在生成小程序码…</div>
        <div v-else-if="qrError" class="config-note qr-error">{{ qrError }} <el-button size="small" @click="loadQr">重试</el-button></div>
        <div v-else-if="qrUrl" class="qr-content">
          <el-image :src="qrUrl" class="qr-image" fit="contain" :preview-src-list="[qrUrl]" alt="订阅小程序码" />
          <div class="qr-side">
            <p class="config-note">让接收人用微信扫这个码，直达小程序订阅页点「订阅订单通知」即可。点图片可放大。</p>
            <a class="qr-download" :href="qrUrl" download="订单通知订阅小程序码.png">下载小程序码</a>
          </div>
        </div>
      </div>
      <div v-if="receivers.length" class="receiver-list">
        <div v-for="receiver in receivers" :key="receiver.id" class="receiver-row">
          <span>{{ receiver.displayName || `用户 ${receiver.userId}` }} · {{ formatDateTime(receiver.createdAt) }} 登记</span>
          <button class="icon-command danger-command" type="button" aria-label="移除接收人" @click="removeReceiver(receiver)"><Trash2 :size="16" /></button>
        </div>
      </div>
      <p v-else class="config-note">还没有接收人。让管理员用微信扫上方小程序码，在订阅页点一次订阅即可。</p>
    </section>

    <el-dialog v-model="detailVisible" title="订单详情" width="640px" class="management-dialog">
      <template v-if="detail">
        <div class="detail-lines">
          <div><span>订单号</span><strong>{{ detail.orderNo }}</strong></div>
          <div><span>客户</span><strong>{{ detail.customerName }}</strong></div>
          <div><span>联系电话</span><strong>{{ phoneOf(detail) }}</strong></div>
          <div><span>下单时间</span><strong>{{ formatDateTime(detail.createdAt) }}</strong></div>
          <div><span>状态</span><strong>{{ statusLabels[detail.status] || detail.status }}</strong></div>
          <div v-if="detail.paidAt"><span>支付时间</span><strong>{{ formatDateTime(detail.paidAt) }}</strong></div>
          <div v-if="detail.transactionId"><span>交易号</span><strong>{{ detail.transactionId }}</strong></div>
          <div><span>赠送积分</span><strong>{{ detail.pointsAwarded || 0 }}</strong></div>
          <div><span>微信通知</span><strong>{{ notifyLabels[detail.notifyStatus] || detail.notifyStatus }}</strong></div>
        </div>
        <div class="detail-items">
          <div v-for="entry in detail.items" :key="entry.productId" class="detail-item">
            <img v-if="entry.imagePath" :src="entry.imagePath" alt="" class="detail-thumb" loading="lazy" />
            <div class="detail-item-copy">
              <strong>{{ entry.productName }}</strong>
              <small>¥{{ Number(entry.price || 0).toFixed(2) }} × {{ entry.quantity }} · 小计 ¥{{ Number(entry.subtotal || 0).toFixed(2) }}</small>
            </div>
          </div>
        </div>
        <p class="detail-total">共 {{ detail.itemCount }} 件 · ¥{{ Number(detail.totalAmount || 0).toFixed(2) }}</p>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.order-management-table .management-row {
  min-width: 1180px;
  display: grid;
  grid-template-columns: minmax(150px, 1.1fr) minmax(90px, 0.8fr) 120px minmax(180px, 1.6fr) 110px 84px 150px 118px 110px;
  gap: 14px;
}
.items-cell { overflow-wrap: anywhere; }
.row-actions { display: flex; gap: 10px; }
.config-panel { margin-top: 20px; }
.config-note { color: #817d70; font-size: 13px; line-height: 1.7; margin: 8px 0 16px; }
.pay-form { max-width: 560px; }
.key-state { margin-right: 14px; font-size: 14px; color: #294e43; }
.upload-label { color: #294e43; font-size: 14px; cursor: pointer; text-decoration: underline; }
.receiver-list { margin-top: 8px; }
.receiver-row { display: flex; align-items: center; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid #eee9dd; font-size: 14px; }
.detail-lines { display: grid; gap: 8px; margin-bottom: 16px; }
.detail-lines > div { display: flex; gap: 16px; }
.detail-lines span { color: #817d70; width: 90px; flex-shrink: 0; }
.detail-item { display: flex; gap: 14px; align-items: center; padding: 10px 0; border-bottom: 1px solid #eee9dd; }
.detail-thumb { width: 56px; height: 56px; border-radius: 8px; object-fit: cover; background: #edece2; }
.detail-item-copy { display: flex; flex-direction: column; }
.detail-item-copy small { color: #817d70; }
.detail-total { margin-top: 14px; color: #294e43; }
.qr-block { margin-top: 8px; }
.qr-content { display: flex; gap: 20px; align-items: flex-start; }
.qr-image { width: 180px; height: 180px; border: 1px solid #eee9dd; border-radius: 8px; background: #fff; }
.qr-side { max-width: 420px; }
.qr-download { color: #294e43; font-size: 14px; }
.qr-error { color: #b3261e; }
</style>
