<script setup>
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw } from '@lucide/vue'
import { shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const loading = ref(false)
const orders = ref([])
const total = ref(0)
const query = ref('')
const statusFilter = ref('')
const page = ref(1)
const pageSize = ref(20)
const detail = ref(null)
const detailVisible = ref(false)

const statusLabels = { UNPAID: '待支付', PAID: '已支付', COMPLETED: '已完成', CANCELLED: '已取消' }
const notifyLabels = { SKIPPED: '未通知', SENT: '已通知', FAILED: '通知失败' }

let searchTimer = null
watch(query, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => { page.value = 1; load() }, 300)
})

onMounted(load)

async function load() {
  loading.value = true
  try {
    const { data } = await shopApi.orders({
      page: page.value - 1,
      size: pageSize.value,
      keyword: query.value.trim() || undefined,
      status: statusFilter.value || undefined,
    })
    orders.value = data.content || []
    total.value = data.totalElements || 0
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '订单加载失败'))
  } finally {
    loading.value = false
  }
}

function onStatusChange() {
  page.value = 1
  load()
}

function onPageChange(next) {
  page.value = next
  load()
}

function onSizeChange(next) {
  pageSize.value = next
  page.value = 1
  load()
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
</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <section class="dashboard-section management-panel">
      <div class="management-toolbar">
        <h2 class="category-heading">甄选订单</h2>
        <TableSearch v-model="query" placeholder="搜索单号、客户、电话或商品" aria-label="搜索订单" />
        <el-select v-model="statusFilter" clearable placeholder="全部状态" style="width: 130px" @change="onStatusChange">
          <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
        </el-select>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
        </div>
      </div>

      <div class="management-table order-management-table" role="table" aria-label="甄选订单">
        <div class="management-row management-table-head" role="row">
          <span>订单</span><span>客户</span><span>电话</span><span>商品</span><span>总金额</span><span>赠送积分</span><span>支付时间</span><span>状态</span><span>操作</span>
        </div>
        <article v-for="item in orders" :key="item.id" class="management-row" role="row">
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
        <EmptyState v-if="!loading && !orders.length" text="暂无订单" />
      </div>
      <el-pagination
        v-if="total > 0"
        class="management-pagination"
        background
        layout="total, sizes, prev, pager, next"
        :pager-count="5"
        :page-sizes="[10, 20, 50]"
        :current-page="page"
        :page-size="pageSize"
        :total="total"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </section>

    <el-drawer v-model="detailVisible" title="订单详情" size="min(640px, 94vw)" class="form-drawer">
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
    </el-drawer>
  </main>
</template>

<style scoped>
.order-management-table .management-row {
  min-width: 1160px;
  display: grid;
  grid-template-columns: minmax(140px, 1fr) minmax(84px, 0.7fr) 112px minmax(150px, 1.4fr) 104px 76px 140px 110px 158px;
  gap: 12px;
}
.items-cell { overflow-wrap: anywhere; }
.row-actions { display: flex; gap: 8px; align-items: center; }
.link-command {
  min-height: 34px;
  padding: 0 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line, #dcded8);
  border-radius: 6px;
  background: #fff;
  color: #294e43;
  font-size: 12px;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color .15s ease, background .15s ease;
}
.link-command:hover { border-color: #315f4b; background: #f2f7f3; }
.detail-lines { display: grid; gap: 8px; margin-bottom: 16px; }
.detail-lines > div { display: flex; gap: 16px; }
.detail-lines span { color: #817d70; width: 90px; flex-shrink: 0; }
.detail-item { display: flex; gap: 14px; align-items: center; padding: 10px 0; border-bottom: 1px solid #eee9dd; }
.detail-thumb { width: 56px; height: 56px; border-radius: 8px; object-fit: cover; background: #edece2; }
.detail-item-copy { display: flex; flex-direction: column; }
.detail-item-copy small { color: #817d70; }
.detail-total { margin-top: 14px; color: #294e43; }
</style>
