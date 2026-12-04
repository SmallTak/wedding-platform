<script setup>
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw, Trash2 } from '@lucide/vue'
import { shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const loading = ref(false)
const savingConfig = ref(false)
const inquiries = ref([])
const receivers = ref([])
const query = ref('')
const PAGE_SIZE = 20
const page = ref(1)
const detail = ref(null)
const detailVisible = ref(false)
const configForm = reactive({ templateId: '', bindCode: '' })
const qrUrl = ref('')
const qrLoading = ref(false)
const qrError = ref('')

const statusLabels = { PENDING: '待联系', CONTACTED: '已联系', DONE: '已完成', CANCELLED: '已取消' }
const notifyLabels = { SKIPPED: '未通知', SENT: '已通知', FAILED: '通知失败' }

const filtered = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!keyword) return inquiries.value
  return inquiries.value.filter((item) =>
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
    const [inquiryResult, configResult, receiverResult] = await Promise.all([
      shopApi.inquiries(), shopApi.notifyConfig(), shopApi.notifyReceivers(),
    ])
    inquiries.value = inquiryResult.data
    configForm.templateId = configResult.data.templateId || ''
    configForm.bindCode = configResult.data.bindCode || ''
    receivers.value = receiverResult.data
    await loadQr()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '咨询单加载失败'))
  } finally {
    loading.value = false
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

async function changeStatus(item, status) {
  try {
    const result = await shopApi.updateInquiryStatus(item.id, status)
    const index = inquiries.value.findIndex((entry) => entry.id === item.id)
    if (index >= 0) inquiries.value[index] = result.data
    if (detail.value?.id === item.id) detail.value = result.data
    ElMessage.success('状态已更新')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '状态更新失败'))
  }
}

async function saveConfig() {
  savingConfig.value = true
  try {
    await shopApi.updateNotifyConfig({
      templateId: configForm.templateId.trim() || null,
      bindCode: configForm.bindCode.trim() || null,
    })
    ElMessage.success('通知配置已保存')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '配置保存失败'))
  } finally {
    savingConfig.value = false
  }
}

async function rotateBindCode() {
  try {
    await ElMessageBox.confirm('轮换后旧的小程序码立即作废，需要重新扫新码订阅。已登记的接收人不受影响。', '轮换绑定码', { type: 'warning' })
  } catch {
    return
  }
  configForm.bindCode = Math.random().toString(36).slice(2, 8).toUpperCase()
  await saveConfig()
}

async function loadQr() {
  if (qrUrl.value) {
    URL.revokeObjectURL(qrUrl.value)
    qrUrl.value = ''
  }
  qrError.value = ''
  if (!configForm.bindCode.trim()) return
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
    await ElMessageBox.confirm(`移除接收人「${receiver.displayName || receiver.userId}」后将不再收到咨询通知。`, '移除接收人', { type: 'warning' })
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
        <h2 class="category-heading">购物车咨询</h2>
        <TableSearch v-model="query" placeholder="搜索单号、客户、电话或商品" aria-label="搜索咨询单" @input="page = 1" @clear="page = 1" />
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
        </div>
      </div>

      <div class="management-table inquiry-management-table" role="table" aria-label="购物车咨询单">
        <div class="management-row management-table-head" role="row">
          <span>咨询单</span><span>客户</span><span>电话</span><span>商品</span><span>总积分</span><span>通知</span><span>状态</span><span>操作</span>
        </div>
        <article v-for="item in paged" :key="item.id" class="management-row" role="row">
          <div class="primary-cell" data-label="咨询单">
            <strong>{{ item.orderNo }}</strong>
            <small>{{ formatDateTime(item.createdAt) }}</small>
          </div>
          <span data-label="客户">{{ item.customerName }}</span>
          <span data-label="电话">{{ phoneOf(item) }}</span>
          <span data-label="商品" class="items-cell">{{ itemsText(item) }}</span>
          <span data-label="总积分">{{ item.totalPoints }}（{{ item.itemCount }} 件）</span>
          <span data-label="通知">{{ notifyLabels[item.notifyStatus] || item.notifyStatus }}</span>
          <span data-label="状态">
            <el-select :model-value="item.status" size="small" style="width: 104px" @change="changeStatus(item, $event)">
              <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
            </el-select>
          </span>
          <span data-label="操作">
            <button class="link-command" type="button" @click="openDetail(item)">详情</button>
          </span>
        </article>
        <EmptyState v-if="!loading && !filtered.length" text="暂无咨询单" />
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
      <h2 class="category-heading">微信订阅通知</h2>
      <p class="config-note">客户提交购物车咨询后，系统会给已订阅的管理员发一条微信订阅消息。模板需先在微信公众平台申请（含客户名称、商品数量、总积分、提交时间字段），把模板 ID 填在这里；下方小程序码由系统按内部绑定码自动生成，管理员微信扫码直达订阅页点一次订阅即可登记为接收人，不用手输绑定码；点「轮换绑定码」后小程序码自动更新，旧码作废，已登记的接收人不受影响。</p>
      <el-form label-width="110px" class="config-form">
        <el-form-item label="模板 ID">
          <el-input v-model="configForm.templateId" placeholder="公众平台申请到的订阅消息模板 ID" maxlength="64" clearable />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingConfig" @click="saveConfig">保存配置</el-button>
          <el-button :loading="savingConfig" @click="rotateBindCode">轮换绑定码</el-button>
        </el-form-item>
      </el-form>
      <div class="qr-block">
        <div v-if="!configForm.bindCode.trim()" class="config-note">还没有绑定码，点上方「轮换绑定码」生成后这里会出现订阅小程序码。</div>
        <div v-else-if="qrLoading" class="config-note">正在生成小程序码…</div>
        <div v-else-if="qrError" class="config-note qr-error">{{ qrError }} <el-button size="small" @click="loadQr">重试</el-button></div>
        <div v-else-if="qrUrl" class="qr-content">
          <el-image :src="qrUrl" class="qr-image" fit="contain" :preview-src-list="[qrUrl]" alt="订阅小程序码" />
          <div class="qr-side">
            <p class="config-note">让接收人用微信扫这个码，直达小程序订阅页点「订阅咨询通知」即可。点图片可放大。</p>
            <a class="qr-download" :href="qrUrl" download="咨询通知订阅小程序码.png">下载小程序码</a>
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

    <el-dialog v-model="detailVisible" title="咨询单详情" width="640px" class="management-dialog">
      <template v-if="detail">
        <div class="detail-lines">
          <div><span>单号</span><strong>{{ detail.orderNo }}</strong></div>
          <div><span>客户</span><strong>{{ detail.customerName }}</strong></div>
          <div><span>联系电话</span><strong>{{ phoneOf(detail) }}</strong></div>
          <div><span>提交时间</span><strong>{{ formatDateTime(detail.createdAt) }}</strong></div>
          <div><span>状态</span><strong>{{ statusLabels[detail.status] || detail.status }}</strong></div>
          <div><span>微信通知</span><strong>{{ notifyLabels[detail.notifyStatus] || detail.notifyStatus }}</strong></div>
        </div>
        <div class="detail-items">
          <div v-for="entry in detail.items" :key="entry.productId" class="detail-item">
            <img v-if="entry.imagePath" :src="entry.imagePath" alt="" class="detail-thumb" loading="lazy" />
            <div class="detail-item-copy">
              <strong>{{ entry.productName }}</strong>
              <small>{{ entry.pointsPrice }} 积分 × {{ entry.quantity }} · 小计 {{ entry.subtotal }} 积分</small>
            </div>
          </div>
        </div>
        <p class="detail-total">共 {{ detail.itemCount }} 件 · {{ detail.totalPoints }} 积分（提交未扣积分，联系客户确认后再走兑换）</p>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.inquiry-management-table .management-row {
  grid-template-columns: minmax(150px, 1.1fr) minmax(90px, 0.8fr) 120px minmax(180px, 1.6fr) 110px 84px 118px 70px;
}
.items-cell { overflow-wrap: anywhere; }
.config-panel { margin-top: 20px; }
.config-note { color: #817d70; font-size: 13px; line-height: 1.7; margin: 8px 0 16px; }
.config-form { max-width: 560px; }
.bind-row { display: flex; gap: 10px; width: 100%; }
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
