<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Coins,
  ImagePlus,
  KeyRound,
  Power,
  RefreshCw,
  Search,
} from '@lucide/vue'
import { customerAdminApi, shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const activeTab = ref('accounts')
const loadingAccounts = ref(false)
const customers = ref([])
const points = ref({})
const pointDialog = ref(false)
const savingPoints = ref(false)
const pointForm = reactive({ customerId: null, name: '', delta: 0, reason: '', voucherPath: '' })
const birthdayDialog = ref(false)
const savingBirthday = ref(false)
const birthdayForm = reactive({ templateId: '', blessing: '' })
const sendingBlessingId = ref(null)
const uploadingVoucher = ref(false)
const query = ref('')
const ledger = ref([])
const ledgerQuery = ref('')
const loadingLedger = ref(false)
const custPage = ref(1)
const custPageSize = ref(20)
const custTotal = ref(0)
const ledgerPage = ref(1)
const ledgerPageSize = ref(20)
const ledgerTotal = ref(0)
const statsCustomers = ref([])
const statsLedgerTotal = ref(0)

const activeCount = computed(() =>
  statsCustomers.value.filter((customer) => customer.accountStatus === 'ACTIVE').length,
)
const resetRequiredCount = computed(() =>
  statsCustomers.value.filter((customer) => customer.mustChangePassword).length,
)

let custSearchTimer = null
watch(query, () => {
  clearTimeout(custSearchTimer)
  custSearchTimer = setTimeout(() => { custPage.value = 1; loadCustomers() }, 300)
})
let ledgerSearchTimer = null
watch(ledgerQuery, () => {
  clearTimeout(ledgerSearchTimer)
  ledgerSearchTimer = setTimeout(() => { ledgerPage.value = 1; loadLedger() }, 300)
})

function onCustPageChange(next) {
  custPage.value = next
  loadCustomers()
}
function onCustSizeChange(next) {
  custPageSize.value = next
  custPage.value = 1
  loadCustomers()
}
function onLedgerPageChange(next) {
  ledgerPage.value = next
  loadLedger()
}
function onLedgerSizeChange(next) {
  ledgerPageSize.value = next
  ledgerPage.value = 1
  loadLedger()
}

onMounted(async () => {
  await refresh()
})

async function refresh() {
  await Promise.all([loadCustomers(), loadBalances(), loadLedger(), loadStats()])
}

async function loadStats() {
  try {
    const [allCustomers, ledgerHead] = await Promise.all([
      customerAdminApi.list(),
      shopApi.ledger({ page: 0, size: 1 }),
    ])
    statsCustomers.value = allCustomers.data
    statsLedgerTotal.value = ledgerHead.data.totalElements || 0
  } catch {
    // 概览数字加载失败不阻塞列表
  }
}

async function loadBalances() {
  try {
    const { data } = await shopApi.balances()
    points.value = Object.fromEntries(data.map((item) => [item.userId, item.balance]))
  } catch (error) {
    if (error.response?.status !== 403) ElMessage.error(apiErrorMessage(error, '积分余额加载失败'))
  }
}
async function loadLedger() {
  loadingLedger.value = true
  try {
    const { data } = await shopApi.ledger({
      page: ledgerPage.value - 1,
      size: ledgerPageSize.value,
      keyword: ledgerQuery.value.trim() || undefined,
    })
    ledger.value = data.content || []
    ledgerTotal.value = data.totalElements || 0
  } catch (error) {
    if (error.response?.status !== 403) ElMessage.error(apiErrorMessage(error, '积分记录加载失败'))
  } finally {
    loadingLedger.value = false
  }
}
async function loadCustomers() {
  loadingAccounts.value = true
  try {
    const { data } = await customerAdminApi.list({
      page: custPage.value - 1,
      size: custPageSize.value,
      keyword: query.value.trim() || undefined,
    })
    customers.value = data.content || []
    custTotal.value = data.totalElements || 0
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '客户账号加载失败'))
  } finally {
    loadingAccounts.value = false
  }
}

async function toggleStatus(customer) {
  const status = customer.accountStatus === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  const action = status === 'ACTIVE' ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(
      `确认${action}“${customer.nickname || customer.mobile}”吗？${status === 'DISABLED' ? '停用后当前登录会立即失效。' : ''}`,
      `${action}客户账号`,
      {
        confirmButtonText: action,
        cancelButtonText: '取消',
        type: status === 'ACTIVE' ? 'success' : 'warning',
      },
    )
    const { data } = await customerAdminApi.updateStatus(customer.id, status)
    Object.assign(customer, data)
    ElMessage.success(`客户账号已${action}`)
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, `${action}失败`))
  }
}

async function resetPassword(customer) {
  try {
    const { value } = await ElMessageBox.prompt(
      '设置 8 至 72 位临时密码。客户下次登录客户中心后，必须先修改密码。',
      '重置客户密码',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPattern: /^.{8,72}$/,
        inputErrorMessage: '临时密码长度需要为 8 至 72 位',
      },
    )
    const { data } = await customerAdminApi.resetPassword(customer.id, value)
    Object.assign(customer, data)
    ElMessage.success('客户密码已重置')
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '密码重置失败'))
  }
}


function formatDate(value) {
  return value ? new Intl.DateTimeFormat('zh-CN').format(new Date(value)) : '-'
}
function initial(customer) {
  return (customer.nickname || customer.displayName || customer.mobile || '客').slice(0, 1)
}
function isBirthdayToday(birthDate) {
  if (!birthDate) return false
  const parts = String(birthDate).slice(0, 10).split('-').map(Number)
  if (parts.length !== 3 || parts.some(Number.isNaN)) return false
  const today = new Date()
  return parts[1] === today.getMonth() + 1 && parts[2] === today.getDate()
}
function ledgerInitial(entry) {
  return (entry.customerName || entry.mobile || '客').slice(0, 1)
}
function formatDelta(delta) {
  return delta > 0 ? `+${delta}` : String(delta)
}
async function openBirthdaySettings() {
  try {
    const { data } = await customerAdminApi.birthdayConfig()
    birthdayForm.templateId = data.templateId || ''
    birthdayForm.blessing = data.blessing || ''
    birthdayDialog.value = true
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '生日祝福设置加载失败'))
  }
}

async function saveBirthdaySettings() {
  savingBirthday.value = true
  try {
    await customerAdminApi.updateBirthdayConfig({
      templateId: birthdayForm.templateId.trim(),
      blessing: birthdayForm.blessing.trim(),
    })
    birthdayDialog.value = false
    ElMessage.success('生日祝福设置已保存')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '生日祝福设置保存失败'))
  } finally {
    savingBirthday.value = false
  }
}

async function sendBlessing(customer) {
  if (sendingBlessingId.value) return
  sendingBlessingId.value = customer.id
  try {
    const { data } = await customerAdminApi.sendBirthdayBlessing(customer.id)
    ElMessage.success(data.message || '生日祝福已发送')
  } catch (error) {
    ElMessage.warning(apiErrorMessage(error, '生日祝福发送失败'))
  } finally {
    sendingBlessingId.value = null
  }
}

function openPoints(customer) {
  pointForm.customerId = customer.id
  pointForm.name = customer.nickname || customer.displayName || customer.mobile
  pointForm.delta = 0
  pointForm.reason = ''
  pointForm.voucherPath = ''
  pointDialog.value = true
}
async function uploadVoucher(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  uploadingVoucher.value = true
  try {
    const { data } = await shopApi.upload(file)
    pointForm.voucherPath = data.path || ''
    ElMessage.success('凭证图片已上传')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '凭证图片上传失败'))
  } finally {
    uploadingVoucher.value = false
  }
}
async function savePoints() {
  if (!pointForm.delta) {
    ElMessage.warning('积分变动不能为 0')
    return
  }
  if (!pointForm.reason.trim()) {
    ElMessage.warning('请填写调整原因')
    return
  }
  if (pointForm.delta > 0 && !pointForm.voucherPath) {
    ElMessage.warning('下发积分必须上传凭证图片（如支付凭证）')
    return
  }
  savingPoints.value = true
  try {
    const { data } = await shopApi.adjust(pointForm.customerId, {
      delta: pointForm.delta,
      reason: pointForm.reason.trim(),
      voucherPath: pointForm.voucherPath || undefined,
    })
    points.value = { ...points.value, [data.userId]: data.balance }
    pointDialog.value = false
    await loadLedger()
    ElMessage.success('积分已更新')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '积分调整失败'))
  } finally {
    savingPoints.value = false
  }
}
function customerActions(customer) {
  return [
    { key: 'password', label: '重置密码', icon: KeyRound, primary: true, onClick: () => resetPassword(customer) },
    { key: 'points', label: '调整积分', icon: Coins, onClick: () => openPoints(customer) },
    { key: 'status', label: customer.accountStatus === 'ACTIVE' ? '停用账号' : '启用账号', icon: Power, onClick: () => toggleStatus(customer) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content customer-admin-content">
    <section class="management-summary customer-admin-summary" aria-label="客户账号概览">
      <div><span>客户账号</span><strong>{{ statsCustomers.length }}</strong></div>
      <div><span>正常使用</span><strong>{{ activeCount }}</strong></div>
      <div><span>待强制改密</span><strong>{{ resetRequiredCount }}</strong></div>
      <div><span>积分记录</span><strong>{{ statsLedgerTotal }}</strong></div>
    </section>

    <section class="dashboard-section management-panel">
      <el-tabs v-model="activeTab" class="customer-admin-tabs">
        <el-tab-pane label="客户账号" name="accounts">
          <div class="management-toolbar">
            <TableSearch v-model="query" placeholder="搜索昵称或手机号" aria-label="搜索客户账号" />
            <button class="secondary-command compact-command" type="button" @click="openBirthdaySettings">生日祝福设置</button>
            <button class="icon-command" type="button" aria-label="刷新客户账号" title="刷新" @click="refresh">
              <RefreshCw :size="17" />
            </button>
          </div>

          <div v-loading="loadingAccounts" class="management-table customer-account-table" role="table" aria-label="客户账号">
            <div class="management-row management-table-head" role="row">
              <span>客户</span><span>账号状态</span><span>密码状态</span><span>出生日期</span><span>最近登录</span><span>注册时间</span><span>操作</span>
            </div>
            <article v-for="customer in customers" :key="customer.id" class="management-row" role="row">
              <div class="creator-identity" data-label="客户">
                <img v-if="customer.avatarPath" :src="customer.avatarPath" alt="" @error="customer.avatarPath = ''" />
                <span v-else>{{ initial(customer) }}</span>
                <div>
                  <span class="customer-name-line">
                    <strong :title="customer.nickname || customer.displayName || ''">{{ customer.nickname || customer.displayName || '未填写昵称' }}</strong>
                    <span v-if="isBirthdayToday(customer.birthDate)" class="status-tag warning birthday-tag">今日生日</span>
                    <button v-if="isBirthdayToday(customer.birthDate)" type="button" class="blessing-button" :disabled="sendingBlessingId === customer.id" @click="sendBlessing(customer)">{{ sendingBlessingId === customer.id ? '发送中…' : '发生日祝福' }}</button>
                  </span>
                  <small>{{ customer.mobile }} · 积分 {{ points[customer.id] ?? 0 }}</small>
                </div>
              </div>
              <span data-label="账号状态" :class="['account-state', { disabled: customer.accountStatus !== 'ACTIVE' }]">
                {{ customer.accountStatus === 'ACTIVE' ? '正常' : '已停用' }}
              </span>
              <span data-label="密码状态" :class="['setup-state', { complete: !customer.mustChangePassword }]">
                {{ customer.mustChangePassword ? '待修改' : '正常' }}
              </span>
              <time data-label="出生日期">{{ customer.birthDate || '-' }}</time>
              <time data-label="最近登录">{{ customer.lastLoginAt ? formatDateTime(customer.lastLoginAt) : '从未登录' }}</time>
              <time data-label="注册时间">{{ formatDate(customer.createdAt) }}</time>
              <RowActions :label="customer.nickname || customer.mobile" :actions="customerActions(customer)" />
            </article>
            <EmptyState v-if="!loadingAccounts && customers.length === 0" text="暂无匹配的客户账号" />
          </div>
          <el-pagination
            v-if="custTotal > 0"
            class="management-pagination"
            background
            layout="total, sizes, prev, pager, next"
            :pager-count="5"
            :page-sizes="[10, 20, 50]"
            :current-page="custPage"
            :page-size="custPageSize"
            :total="custTotal"
            @current-change="onCustPageChange"
            @size-change="onCustSizeChange"
          />
        </el-tab-pane>
        <el-tab-pane label="积分记录" name="ledger">
          <p class="ledger-note">后台调整、兑换扣减和取消退回都记在这里，最新的在前。</p>
          <div class="management-toolbar">
            <TableSearch v-model="ledgerQuery" placeholder="搜索客户、手机号或原因" aria-label="搜索积分记录" />
            <button class="icon-command" type="button" aria-label="刷新积分记录" title="刷新" @click="loadLedger">
              <RefreshCw :size="17" />
            </button>
          </div>
          <div v-loading="loadingLedger" class="management-table point-ledger-table" role="table" aria-label="积分记录">
            <div class="management-row management-table-head" role="row">
              <span>客户</span><span>变动</span><span>变动后</span><span>原因</span><span>凭证</span><span>时间</span>
            </div>
            <article v-for="entry in ledger" :key="entry.id" class="management-row" role="row">
              <div class="creator-identity" data-label="客户">
                <img v-if="entry.avatarPath" :src="entry.avatarPath" alt="" @error="entry.avatarPath = ''" />
                <span v-else>{{ ledgerInitial(entry) }}</span>
                <div>
                  <strong :title="entry.customerName || ''">{{ entry.customerName || '未填写昵称' }}</strong>
                  <small>{{ entry.mobile }}</small>
                </div>
              </div>
              <span data-label="变动" :class="['point-delta', { minus: entry.delta < 0 }]">{{ formatDelta(entry.delta) }}</span>
              <span data-label="变动后">{{ entry.balanceAfter }}</span>
              <span data-label="原因">{{ entry.reason }}</span>
              <span data-label="凭证">
                <a v-if="entry.voucherPath" class="voucher-link" :href="entry.voucherPath" target="_blank" rel="noopener" title="查看凭证图片">
                  <img class="voucher-thumb" :src="entry.voucherPath" alt="积分凭证" loading="lazy" />
                </a>
                <span v-else>—</span>
              </span>
              <time data-label="时间">{{ formatDateTime(entry.createdAt) }}</time>
            </article>
            <EmptyState v-if="!loadingLedger && ledger.length === 0" text="还没有积分记录" />
          </div>
          <el-pagination
            v-if="ledgerTotal > 0"
            class="management-pagination"
            background
            layout="total, sizes, prev, pager, next"
            :pager-count="5"
            :page-sizes="[10, 20, 50]"
            :current-page="ledgerPage"
            :page-size="ledgerPageSize"
            :total="ledgerTotal"
            @current-change="onLedgerPageChange"
            @size-change="onLedgerSizeChange"
          />
        </el-tab-pane>
      </el-tabs>
    </section>
    <el-dialog v-model="pointDialog" title="调整积分" width="460px" class="management-dialog">
      <form id="point-form" class="dialog-form" @submit.prevent="savePoints">
        <p>{{ pointForm.name }} 当前积分 {{ points[pointForm.customerId] ?? 0 }}</p>
        <label>变动值
          <el-input-number v-model="pointForm.delta" :min="-1000000" :max="1000000" :step="1" controls-position="right" />
          <small>正数增加，负数扣减。余额不能小于 0。</small>
        </label>
        <label>原因<el-input v-model="pointForm.reason" maxlength="200" show-word-limit placeholder="例如：到店消费补记" /></label>
        <label>
          凭证图片{{ pointForm.delta > 0 ? '（下发必填）' : '' }}
          <span class="voucher-upload-row">
            <label class="upload-button" :class="{ 'is-disabled': uploadingVoucher }">
              <ImagePlus :size="16" />{{ uploadingVoucher ? '上传中…' : (pointForm.voucherPath ? '重新上传' : '上传凭证') }}
              <input type="file" accept="image/jpeg,image/png" :disabled="uploadingVoucher" @change="uploadVoucher" />
            </label>
            <span v-if="pointForm.voucherPath" class="voucher-preview-wrap">
              <img class="voucher-preview" :src="pointForm.voucherPath" alt="凭证预览" />
              <button type="button" class="voucher-remove" @click="pointForm.voucherPath = ''">移除</button>
            </span>
          </span>
          <small>JPG 或 PNG，单张不超过 5 MB。下发积分（正数）必须上传凭证，如支付凭证截图。</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="pointDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="point-form" :loading="savingPoints">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="birthdayDialog" title="生日祝福设置" width="460px" class="management-dialog">
      <form id="birthday-form" class="dialog-form" @submit.prevent="saveBirthdaySettings">
        <label>订阅消息模板 ID
          <el-input v-model="birthdayForm.templateId" maxlength="64" placeholder="在微信公众平台申请生日祝福模板后填入" />
          <small>模板需包含字段：name1 姓名、thing1 祝福语、date1 日期。客户需先在小程序「我的」里开启生日祝福提醒（授权订阅）才能收到。</small>
        </label>
        <label>祝福语
          <el-input v-model="birthdayForm.blessing" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="生日快乐，貌美如花，万事顺遂！" />
          <small>发送时按模板字段上限截取前 20 字，建议写短句。</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="birthdayDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="birthday-form" :loading="savingBirthday">保存</el-button>
      </template>
    </el-dialog>
  </main>
</template>
