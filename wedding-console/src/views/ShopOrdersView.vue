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
const verifyCodeInput = ref('')
const verifyTarget = ref(null)
const verifyVisible = ref(false)
const verifyBusy = ref(false)
const refundTarget = ref(null)
const refundVisible = ref(false)
const refundBusy = ref(false)
const refundAmount = ref(0)
const refundReason = ref('')
const refundKey = ref('')

const statusLabels = { UNPAID: '待支付', PAID: '已支付·待核销', PARTIALLY_REFUNDED: '部分退款', REDEEMED: '已核销', COMPLETED: '已完成', REFUNDED: '已全额退款', CANCELLED: '已取消' }
const refundStatusLabels = { PROCESSING: '退款中', SUCCESS: '退款成功', FAILED: '退款失败', ABNORMAL: '退款异常', CLOSED: '已关闭' }
const notifyLabels = { SKIPPED: '未通知', SENT: '已通知', FAILED: '通知失败' }

let searchTimer = null
watch(query, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => { page.value = 1; load() }, 300)
})

onMounted(load)

/**
 * 按关键词/状态与分页加载甄选订单（防抖搜索共用）。
 * @returns {Promise<void>}
 */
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

/**
 * 订单状态筛选变更后回到第一页重新加载。
 */
function onStatusChange() {
  page.value = 1
  load()
}

/**
 * 切换订单分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onPageChange(next) {
  page.value = next
  load()
}

/**
 * 切换每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onSizeChange(next) {
  pageSize.value = next
  page.value = 1
  load()
}

/**
 * 取订单联系电话（联系电话优先，其次账号手机号，都没有显示未留电话）。
 * @param {Object} item 订单对象
 * @returns {string} 电话文案
 */
function phoneOf(item) {
  return item.contactPhone || item.mobile || '未留电话'
}

/**
 * 拼订单商品明细文案（商品名 × 数量，顿号分隔）。
 * @param {Object} item 订单对象
 * @returns {string} 明细文案
 */
function itemsText(item) {
  return (item.items || []).map((entry) => `${entry.productName} ×${entry.quantity}`).join('、')
}

/**
 * 打开订单详情抽屉并展示该订单。
 * @param {Object} item 订单对象
 */
function openDetail(item) {
  detail.value = item
  detailVisible.value = true
}

/**
 * 是否可核销（已支付待核销或部分退款未核销）。
 * @param {Object} item 订单对象
 * @returns {boolean} 可核销
 */
function canRedeem(item) {
  // 全额退款处理中（回调未落账）时剩余可退为 0，核销码已失效，不显示核销
  return (item.status === 'PAID' || item.status === 'PARTIALLY_REFUNDED')
    && Number(item.refundableAmount || 0) > 0
}

/**
 * 是否可退款（已支付类状态且剩余可退大于 0）。
 * @param {Object} item 订单对象
 * @returns {boolean} 可退款
 */
function canRefund(item) {
  return ['PAID', 'PARTIALLY_REFUNDED', 'REDEEMED', 'COMPLETED'].includes(item.status)
    && Number(item.refundableAmount || 0) > 0
}

/**
 * 行内核销：直接用该单打开核销抽屉核对后确认。
 * @param {Object} item 订单对象
 */
function openRedeem(item) {
  verifyTarget.value = item
  verifyVisible.value = true
}

/**
 * 打开退款弹窗：默认退剩余可退金额，生成本次幂等键。
 * @param {Object} item 订单对象
 */
function openRefund(item) {
  refundTarget.value = item
  refundAmount.value = Number(item.refundableAmount || 0)
  refundReason.value = ''
  refundKey.value = (globalThis.crypto?.randomUUID?.() || `refund-${Date.now()}-${Math.random()}`).slice(0, 64)
  refundVisible.value = true
}

/**
 * 提交退款：校验金额不超过剩余可退，成功后就地替换订单并提示。
 * @returns {Promise<void>}
 */
async function submitRefund() {
  if (!refundTarget.value) return
  const amount = Number(refundAmount.value || 0)
  const max = Number(refundTarget.value.refundableAmount || 0)
  if (!(amount > 0) || amount > max) {
    ElMessage.warning(`退款金额需大于 0 且不超过剩余可退 ¥${max.toFixed(2)}`)
    return
  }
  refundBusy.value = true
  try {
    const result = await shopApi.refundOrder(refundTarget.value.id, {
      amount, reason: refundReason.value.trim() || undefined, idempotencyKey: refundKey.value,
    })
    replaceOrder(result.data)
    refundTarget.value = result.data
    refundVisible.value = false
    ElMessage.success('退款已提交')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '退款失败'))
  } finally {
    refundBusy.value = false
  }
}

/**
 * 对账一笔退款中记录并刷新订单。
 * @param {Object} item 订单对象
 * @param {Object} refund 退款记录
 * @returns {Promise<void>}
 */
async function syncRefund(item, refund) {
  try {
    const result = await shopApi.syncRefund(item.id, refund.id)
    replaceOrder(result.data)
    ElMessage.success('退款状态已更新')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '退款对账失败'))
  }
}

/**
 * 按输入的核销码查订单，查到后打开核销抽屉核对信息；查不到提示核销码不存在。
 * @returns {Promise<void>}
 */
async function lookupVerify() {
  const code = verifyCodeInput.value.trim().toUpperCase()
  if (!code) {
    ElMessage.warning('请输入核销码')
    return
  }
  verifyBusy.value = true
  try {
    const { data } = await shopApi.verifyOrder(code)
    verifyTarget.value = data
    verifyVisible.value = true
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '核销码查询失败'))
  } finally {
    verifyBusy.value = false
  }
}

/**
 * 确认核销当前查到的订单：二次确认后调核销接口，成功就地替换列表并关闭抽屉；已核销的码服务端会拦截。
 * @returns {Promise<void>}
 */
async function confirmRedeem() {
  if (!verifyTarget.value || !canRedeem(verifyTarget.value)) return
  try {
    await ElMessageBox.confirm(`确认核销订单 ${verifyTarget.value.orderNo}（${verifyTarget.value.customerName}，¥${Number(verifyTarget.value.totalAmount || 0).toFixed(2)}）？核销后不能重复核销。`, '确认核销', { type: 'warning' })
  } catch {
    return
  }
  verifyBusy.value = true
  try {
    const result = await shopApi.redeemOrder(verifyTarget.value.verifyCode)
    replaceOrder(result.data)
    verifyTarget.value = result.data
    ElMessage.success('核销成功')
    verifyCodeInput.value = ''
    verifyVisible.value = false
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '核销失败'))
  } finally {
    verifyBusy.value = false
  }
}

/**
 * 列表核销列文案：已支付显示核销码，已核销显示核销时间，其余显示 —。
 * @param {Object} item 订单对象
 * @returns {string} 核销列文案
 */
function verifyText(item) {
  if (item.status === 'REDEEMED') return `已核销 ${item.redeemedAt ? formatDateTime(item.redeemedAt) : ''}`.trim()
  if (item.status === 'REFUNDED') return '已退款·码失效'
  if (canRedeem(item)) return item.verifyCode || '待生成'
  return '—'
}

/**
 * 更新订单状态并就地替换列表/详情中的该单；失败时整表刷新对齐服务端。
 * @param {Object} item 订单对象
 * @param {string} status 目标状态
 * @returns {Promise<void>}
 */
async function changeStatus(item, status) {
  if (status === item.status) return
  const label = status === 'COMPLETED' ? '完成' : '取消'
  try {
    await ElMessageBox.confirm(`确认${label}订单 ${item.orderNo}？`, `${label}订单`, { type: 'warning' })
  } catch {
    return
  }
  try {
    const result = await shopApi.updateOrderStatus(item.id, status)
    replaceOrder(result.data)
    ElMessage.success(status === 'COMPLETED' ? '订单已完成' : '订单已取消')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '状态更新失败'))
    await load()
  }
}

/**
 * 确认线下收款：二次确认金额后标记已支付（服务端按规则赠积分），并就地替换该单。
 * @param {Object} item 订单对象
 * @returns {Promise<void>}
 */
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

/**
 * 用接口返回的最新订单就地替换列表与详情中的同一单。
 * @param {Object} updated 最新订单对象
 */
function replaceOrder(updated) {
  const index = orders.value.findIndex((entry) => entry.id === updated.id)
  if (index >= 0) orders.value[index] = updated
  if (detail.value?.id === updated.id) detail.value = updated
}
</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <section class="dashboard-section management-panel">
      <div class="management-toolbar shop-toolbar">
        <TableSearch v-model="query" placeholder="搜索单号、客户、电话或商品" aria-label="搜索订单" />
        <el-select v-model="statusFilter" clearable placeholder="全部状态" class="order-filter" @change="onStatusChange">
          <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
        </el-select>
        <el-input
          v-model="verifyCodeInput"
          placeholder="输入核销码"
          clearable
          class="verify-code-input"
          aria-label="核销码"
          @keyup.enter="lookupVerify"
        />
        <el-button type="primary" :loading="verifyBusy" @click="lookupVerify">查询核销</el-button>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
        </div>
      </div>

      <div class="management-table order-management-table" role="table" aria-label="甄选订单">
        <div class="management-row management-table-head" role="row">
          <span>订单</span><span>客户</span><span>电话</span><span>商品</span><span>总金额</span><span>赠送积分</span><span>支付时间</span><span>状态</span><span>核销</span><span>操作</span>
        </div>
        <article v-for="item in orders" :key="item.id" class="management-row" role="row">
          <div class="primary-cell" data-label="订单">
            <strong>{{ item.orderNo }}</strong>
            <small>{{ formatDateTime(item.createdAt) }}</small>
          </div>
          <span data-label="客户">{{ item.customerName }}</span>
          <span data-label="电话">{{ phoneOf(item) }}</span>
          <span data-label="商品" class="items-cell">{{ itemsText(item) }}</span>
          <span data-label="总金额" class="amount-cell">
            ¥{{ Number(item.totalAmount || 0).toFixed(2) }}（{{ item.itemCount }} 件）
            <small v-if="Number(item.refundedAmount || 0) > 0" class="refunded-text">已退 ¥{{ Number(item.refundedAmount).toFixed(2) }}</small>
          </span>
          <span data-label="赠送积分">{{ item.pointsAwarded || 0 }}</span>
          <span data-label="支付时间">{{ item.paidAt ? formatDateTime(item.paidAt) : '—' }}</span>
          <span data-label="状态">{{ statusLabels[item.status] || item.status }}</span>
          <span data-label="核销">{{ verifyText(item) }}</span>
          <span data-label="操作" class="row-actions">
            <button class="link-command" type="button" @click="openDetail(item)">详情</button>
            <button v-if="canRedeem(item)" class="link-command is-primary" type="button" @click="openRedeem(item)">核销</button>
            <button v-if="canRefund(item)" class="link-command is-danger" type="button" @click="openRefund(item)">退款</button>
            <button v-if="item.status === 'UNPAID'" class="link-command" type="button" @click="markPaid(item)">确认收款</button>
            <button v-if="item.status === 'PAID' || item.status === 'PARTIALLY_REFUNDED'" class="link-command" type="button" @click="changeStatus(item, 'COMPLETED')">完成</button>
            <button v-if="item.status === 'UNPAID'" class="link-command is-danger" type="button" @click="changeStatus(item, 'CANCELLED')">取消订单</button>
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

    <el-drawer v-model="detailVisible" title="订单详情" size="min(680px, 96vw)" class="form-drawer order-detail-drawer">
      <template v-if="detail">
        <section class="detail-head">
          <div>
            <span class="status-pill">{{ statusLabels[detail.status] || detail.status }}</span>
            <strong class="detail-order-no">{{ detail.orderNo }}</strong>
            <small>{{ formatDateTime(detail.createdAt) }} 下单</small>
          </div>
          <div class="detail-head-amount">
            <strong>¥{{ Number(detail.totalAmount || 0).toFixed(2) }}</strong>
            <small v-if="Number(detail.refundedAmount || 0) > 0">已退 ¥{{ Number(detail.refundedAmount).toFixed(2) }} · 剩余可退 ¥{{ Number(detail.refundableAmount || 0).toFixed(2) }}</small>
            <small v-else>共 {{ detail.itemCount }} 件</small>
          </div>
        </section>

        <section class="detail-section">
          <h3>客户信息</h3>
          <div class="detail-grid">
            <div><span>客户</span><strong>{{ detail.customerName }}</strong></div>
            <div><span>联系电话</span><strong>{{ phoneOf(detail) }}</strong></div>
          </div>
        </section>

        <section class="detail-section">
          <h3>支付与核销</h3>
          <div class="detail-grid">
            <div v-if="detail.paidAt"><span>支付时间</span><strong>{{ formatDateTime(detail.paidAt) }}</strong></div>
            <div v-if="detail.transactionId"><span>交易号</span><strong class="mono">{{ detail.transactionId }}</strong></div>
            <div v-if="detail.verifyCode"><span>核销码</span><strong class="mono">{{ detail.verifyCode }}{{ detail.status === 'REFUNDED' ? '（已失效）' : '' }}</strong></div>
            <div v-if="detail.redeemedAt"><span>核销时间</span><strong>{{ formatDateTime(detail.redeemedAt) }}</strong></div>
            <div v-if="detail.redeemedByName"><span>核销人</span><strong>{{ detail.redeemedByName }}</strong></div>
            <div><span>赠送积分</span><strong>{{ detail.pointsAwarded || 0 }}{{ detail.pointsClawedBack ? `（退款扣回 ${detail.pointsClawedBack}）` : '' }}</strong></div>
            <div><span>微信通知</span><strong>{{ notifyLabels[detail.notifyStatus] || detail.notifyStatus }}</strong></div>
          </div>
        </section>

        <section class="detail-section">
          <h3>商品</h3>
          <div class="detail-items">
            <div v-for="entry in detail.items" :key="entry.productId" class="detail-item">
              <img v-if="entry.imagePath" :src="entry.imagePath" alt="" class="detail-thumb" loading="lazy" />
              <div class="detail-item-copy">
                <strong>{{ entry.productName }}</strong>
                <small>¥{{ Number(entry.price || 0).toFixed(2) }} × {{ entry.quantity }}</small>
              </div>
              <strong>¥{{ Number(entry.subtotal || 0).toFixed(2) }}</strong>
            </div>
          </div>
        </section>

        <section class="detail-section">
          <h3>退款记录</h3>
          <div v-if="detail.refunds?.length" class="refund-list">
            <div v-for="refund in detail.refunds" :key="refund.id" class="refund-row">
              <div>
                <strong>¥{{ Number(refund.amount || 0).toFixed(2) }}</strong>
                <span class="refund-status">{{ refundStatusLabels[refund.status] || refund.status }}</span>
                <small>{{ refund.refundNo }} · {{ formatDateTime(refund.createdAt) }} · {{ refund.operatorName }}{{ refund.reason ? ` · ${refund.reason}` : '' }}</small>
              </div>
              <button v-if="refund.status === 'PROCESSING' || refund.status === 'ABNORMAL'" class="link-command" type="button" @click="syncRefund(detail, refund)">对账</button>
            </div>
          </div>
          <p v-else class="detail-empty">暂无退款</p>
        </section>
      </template>
      <template v-if="detail" #footer>
        <div class="detail-footer-actions">
          <el-button v-if="detail.status === 'UNPAID'" @click="markPaid(detail)">确认收款</el-button>
          <el-button v-if="canRedeem(detail)" type="primary" @click="openRedeem(detail)">核销</el-button>
          <el-button v-if="canRefund(detail)" type="danger" plain @click="openRefund(detail)">退款</el-button>
          <el-button v-if="detail.status === 'PAID' || detail.status === 'PARTIALLY_REFUNDED'" @click="changeStatus(detail, 'COMPLETED')">完成</el-button>
          <el-button v-if="detail.status === 'UNPAID'" type="danger" plain @click="changeStatus(detail, 'CANCELLED')">取消订单</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="verifyVisible" title="订单核销" size="min(640px, 94vw)" class="form-drawer">
      <template v-if="verifyTarget">
        <div class="detail-lines">
          <div><span>核销码</span><strong>{{ verifyTarget.verifyCode }}</strong></div>
          <div><span>订单号</span><strong>{{ verifyTarget.orderNo }}</strong></div>
          <div><span>客户</span><strong>{{ verifyTarget.customerName }}</strong></div>
          <div><span>联系电话</span><strong>{{ phoneOf(verifyTarget) }}</strong></div>
          <div><span>状态</span><strong>{{ statusLabels[verifyTarget.status] || verifyTarget.status }}</strong></div>
          <div v-if="verifyTarget.paidAt"><span>支付时间</span><strong>{{ formatDateTime(verifyTarget.paidAt) }}</strong></div>
          <div v-if="verifyTarget.redeemedAt"><span>核销时间</span><strong>{{ formatDateTime(verifyTarget.redeemedAt) }}</strong></div>
          <div v-if="verifyTarget.redeemedByName"><span>核销人</span><strong>{{ verifyTarget.redeemedByName }}</strong></div>
        </div>
        <div class="detail-items">
          <div v-for="entry in verifyTarget.items" :key="entry.productId" class="detail-item">
            <img v-if="entry.imagePath" :src="entry.imagePath" alt="" class="detail-thumb" loading="lazy" />
            <div class="detail-item-copy">
              <strong>{{ entry.productName }}</strong>
              <small>¥{{ Number(entry.price || 0).toFixed(2) }} × {{ entry.quantity }} · 小计 ¥{{ Number(entry.subtotal || 0).toFixed(2) }}</small>
            </div>
          </div>
        </div>
        <p class="detail-total">共 {{ verifyTarget.itemCount }} 件 · ¥{{ Number(verifyTarget.totalAmount || 0).toFixed(2) }}</p>
        <el-button v-if="canRedeem(verifyTarget)" type="primary" :loading="verifyBusy" @click="confirmRedeem">确认核销</el-button>
        <el-alert v-else-if="verifyTarget.status === 'REDEEMED'" title="该订单已核销，不能重复核销" type="warning" :closable="false" show-icon />
        <el-alert v-else title="这张订单当前状态不能核销" type="error" :closable="false" show-icon />
      </template>
    </el-drawer>
    <el-dialog v-model="refundVisible" title="订单退款" width="min(460px, 94vw)" class="refund-dialog">
      <template v-if="refundTarget">
        <div class="detail-lines">
          <div><span>订单号</span><strong>{{ refundTarget.orderNo }}</strong></div>
          <div><span>实付金额</span><strong>¥{{ Number(refundTarget.totalAmount || 0).toFixed(2) }}</strong></div>
          <div><span>已退金额</span><strong>¥{{ Number(refundTarget.refundedAmount || 0).toFixed(2) }}</strong></div>
          <div><span>剩余可退</span><strong>¥{{ Number(refundTarget.refundableAmount || 0).toFixed(2) }}</strong></div>
        </div>
        <el-form label-position="top">
          <el-form-item label="退款金额（元）">
            <el-input-number v-model="refundAmount" :min="0.01" :max="Number(refundTarget.refundableAmount || 0)" :precision="2" :step="1" style="width: 100%" />
          </el-form-item>
          <el-form-item label="退款原因">
            <el-input v-model="refundReason" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="如：客户退货、规格换错" />
          </el-form-item>
        </el-form>
        <el-alert title="退款将原路退回微信支付；全额退款后核销码失效，赠送积分按比例扣回。" type="warning" :closable="false" show-icon />
      </template>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="danger" :loading="refundBusy" @click="submitRefund">确认退款</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.order-filter { width: 152px; }
.verify-code-input { width: 150px; }
@media (max-width: 760px) {
  .order-filter, .verify-code-input { width: 100%; }
  .verify-code-input { grid-column: 1; grid-row: 3; }
  .shop-toolbar .el-button { grid-column: 2; grid-row: 3; min-height: 44px; }
  .order-management-table .row-actions .link-command { min-height: 44px; }
}
.order-management-table .management-row {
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
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fff;
  color: var(--accent);
  font-size: 12px;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color .15s ease, background .15s ease;
}
.link-command:hover { border-color: var(--accent); background: var(--canvas); }
.detail-lines { display: grid; gap: 8px; margin-bottom: 16px; }
.detail-lines > div { display: flex; gap: 16px; }
.detail-lines span { color: var(--muted); width: 90px; flex-shrink: 0; }
.detail-item { display: flex; gap: 14px; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--line); }
.detail-thumb { width: 56px; height: 56px; border-radius: 8px; object-fit: cover; background: var(--soft); }
.detail-item-copy { display: flex; flex-direction: column; }
.detail-item-copy small { color: var(--muted); }
.detail-total { margin-top: 14px; color: var(--accent); }

/* 操作列固定在最右侧：行改为 flex，操作列 sticky 右固定，横滚时始终可见 */
@media (min-width: 1101px) {
  .order-management-table { container-type: inline-size; }
  .order-management-table .management-row { display: flex; }
  /* 空间不足时将订单和操作放在首行，八个字段分两行显示。 */
  @container (max-width: 1299px) {
    .order-management-table .management-table-head { display: none; }
    .order-management-table article.management-row {
      display: grid;
      grid-template-columns: repeat(4, minmax(0, 1fr));
      gap: 14px;
      align-items: start;
      overflow-wrap: anywhere;
    }
    .order-management-table .primary-cell { grid-column: 1 / 3; }
    .order-management-table .management-row > .row-actions {
      grid-area: 1 / 3 / 2 / -1;
      position: static;
      border: 0;
      margin: 0;
      padding: 0;
      justify-content: flex-end;
      flex-wrap: wrap;
    }
    .order-management-table span[data-label]:not(.row-actions)::before {
      content: attr(data-label);
      display: block;
      color: var(--muted);
      font-size: 12px;
      margin-bottom: 3px;
    }
  }
}
.order-management-table .management-row > * { min-width: 0; }
/* 甄选订单：订单/客户/电话/商品/总金额/赠送积分/支付时间/状态/核销/操作 */
.order-management-table .management-row > :nth-child(1) { flex: 1 1 140px; }
.order-management-table .management-row > :nth-child(2) { flex: 0.7 1 84px; }
.order-management-table .management-row > :nth-child(3) { flex: 0 0 112px; }
.order-management-table .management-row > :nth-child(4) { flex: 1.4 1 150px; }
.order-management-table .management-row > :nth-child(5) { flex: 0 0 104px; }
.order-management-table .management-row > :nth-child(6) { flex: 0 0 76px; }
.order-management-table .management-row > :nth-child(7) { flex: 0 0 140px; }
.order-management-table .management-row > :nth-child(8) { flex: 0 0 148px; }
.order-management-table .management-row > :nth-child(9) { flex: 0 0 130px; }
.order-management-table .management-row > :nth-child(10) { flex: 0 0 216px; }


.amount-cell { display: flex; flex-direction: column; gap: 2px; }
.refunded-text { color: #b3543f; }
.row-actions { flex-wrap: wrap; }
.link-command.is-primary { border-color: var(--accent); background: var(--accent); color: #fff; }
.link-command.is-danger { border-color: #e3b7ac; color: #b3543f; }
.link-command.is-danger:hover { background: #fdf1ee; }
.detail-head { display: flex; justify-content: space-between; gap: 16px; padding: 4px 0 14px; border-bottom: 1px solid var(--line); }
.detail-head > div { display: flex; flex-direction: column; gap: 4px; }
.detail-head small { color: var(--muted); }
.status-pill { align-self: flex-start; padding: 2px 10px; border-radius: 999px; background: var(--accent); color: #fff; font-size: 12px; }
.detail-order-no { font-size: 16px; }
.detail-head-amount { text-align: right; align-items: flex-end; }
.detail-head-amount strong { font-size: 20px; color: var(--accent); }
.detail-section { padding: 14px 0; border-bottom: 1px solid var(--line); }
.detail-section h3 { margin: 0 0 8px; font-size: 13px; color: var(--accent); }
.detail-grid { display: grid; gap: 8px; }
.detail-grid > div { display: flex; gap: 16px; min-width: 0; }
.detail-grid span { color: var(--muted); width: 90px; flex-shrink: 0; }
.detail-grid strong { overflow-wrap: anywhere; }
.mono { font-family: ui-monospace, monospace; font-size: 13px; }
.detail-empty { margin: 0; color: var(--muted); }
.refund-row { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 10px 0; border-bottom: 1px solid var(--line); }
.refund-row:last-child { border-bottom: 0; }
.refund-row > div { display: flex; flex-direction: column; gap: 2px; }
.refund-row small { color: var(--muted); overflow-wrap: anywhere; }
.refund-status { font-size: 12px; color: #b3543f; }
.detail-footer-actions { display: flex; justify-content: flex-end; gap: 10px; }
</style>
