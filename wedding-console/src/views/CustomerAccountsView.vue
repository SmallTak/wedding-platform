<script setup>
import RowActions from '../components/RowActions.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Check,
  CircleUserRound,
  Coins,
  KeyRound,
  Power,
  RefreshCw,
  Search,
  X,
} from '@lucide/vue'
import { customerAdminApi, shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const activeTab = ref('accounts')
const loadingAccounts = ref(false)
const customers = ref([])
const points = ref({})
const pointDialog = ref(false)
const savingPoints = ref(false)
const pointForm = reactive({ customerId: null, name: '', delta: 0, reason: '' })
const query = ref('')
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)

const filteredCustomers = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!keyword) return customers.value
  return customers.value.filter((customer) =>
    [customer.nickname, customer.displayName, customer.mobile]
      .filter(Boolean)
      .some((value) => value.toLowerCase().includes(keyword)),
  )
})
const activeCount = computed(() =>
  customers.value.filter((customer) => customer.accountStatus === 'ACTIVE').length,
)
const resetRequiredCount = computed(() =>
  customers.value.filter((customer) => customer.mustChangePassword).length,
)

const applicationLabels = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

onMounted(async () => {
  await Promise.all([loadCustomers(), loadBalances()])
})

async function loadBalances() {
  try {
    const { data } = await shopApi.balances()
    points.value = Object.fromEntries(data.map((item) => [item.userId, item.balance]))
  } catch (error) {
    if (error.response?.status !== 403) ElMessage.error(apiErrorMessage(error, '积分余额加载失败'))
  }
}
async function loadCustomers() {
  loadingAccounts.value = true
  try {
    const { data } = await customerAdminApi.list()
    customers.value = data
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


function changePage(nextPage) {
  page.value = nextPage
  loadApplications()
}

function formatDate(value) {
  return value ? new Intl.DateTimeFormat('zh-CN').format(new Date(value)) : '-'
}
function openPoints(customer) {
  pointForm.customerId = customer.id
  pointForm.name = customer.nickname || customer.displayName || customer.mobile
  pointForm.delta = 0
  pointForm.reason = ''
  pointDialog.value = true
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
  savingPoints.value = true
  try {
    const { data } = await shopApi.adjust(pointForm.customerId, { delta: pointForm.delta, reason: pointForm.reason.trim() })
    points.value = { ...points.value, [data.userId]: data.balance }
    pointDialog.value = false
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
      <div><span>客户账号</span><strong>{{ customers.length }}</strong></div>
      <div><span>正常使用</span><strong>{{ activeCount }}</strong></div>
      <div><span>待强制改密</span><strong>{{ resetRequiredCount }}</strong></div>
      <div><span>当前申请结果</span><strong>{{ totalElements }}</strong></div>
    </section>

    <section class="dashboard-section management-panel">
      <el-tabs v-model="activeTab" class="customer-admin-tabs">
        <el-tab-pane label="客户账号" name="accounts">
          <div class="management-toolbar">
            <div class="table-search">
              <Search :size="17" />
              <input v-model="query" type="search" placeholder="搜索昵称或手机号" aria-label="搜索客户账号" />
            </div>
            <button class="icon-command" type="button" aria-label="刷新客户账号" title="刷新" @click="loadCustomers">
              <RefreshCw :size="17" />
            </button>
          </div>

          <div v-loading="loadingAccounts" class="management-table customer-account-table" role="table" aria-label="客户账号">
            <div class="management-row management-table-head" role="row">
              <span>客户</span><span>账号状态</span><span>密码状态</span><span>最近登录</span><span>注册时间</span><span>操作</span>
            </div>
            <article v-for="customer in filteredCustomers" :key="customer.id" class="management-row" role="row">
              <div class="creator-identity" data-label="客户">
                <span>{{ (customer.nickname || customer.mobile).slice(0, 1) }}</span>
                <div>
                  <strong>{{ customer.nickname || customer.displayName || '未填写昵称' }}</strong>
                  <small>{{ customer.mobile }} · 积分 {{ points[customer.id] ?? 0 }}</small>
                </div>
              </div>
              <span data-label="账号状态" :class="['account-state', { disabled: customer.accountStatus !== 'ACTIVE' }]">
                {{ customer.accountStatus === 'ACTIVE' ? '正常' : '已停用' }}
              </span>
              <span data-label="密码状态" :class="['setup-state', { complete: !customer.mustChangePassword }]">
                {{ customer.mustChangePassword ? '待修改' : '正常' }}
              </span>
              <time data-label="最近登录">{{ customer.lastLoginAt ? formatDateTime(customer.lastLoginAt) : '从未登录' }}</time>
              <time data-label="注册时间">{{ formatDate(customer.createdAt) }}</time>
              <RowActions :label="customer.nickname || customer.mobile" :actions="customerActions(customer)" />
            </article>
            <div v-if="!loadingAccounts && filteredCustomers.length === 0" class="empty-table">暂无匹配的客户账号</div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>
    <el-dialog v-model="pointDialog" title="调整积分" width="460px">
      <form id="point-form" class="dialog-form" @submit.prevent="savePoints">
        <p>{{ pointForm.name }} 当前积分 {{ points[pointForm.customerId] ?? 0 }}</p>
        <label>变动值
          <el-input-number v-model="pointForm.delta" :min="-1000000" :max="1000000" :step="1" controls-position="right" />
          <small>正数增加，负数扣减。余额不能小于 0。</small>
        </label>
        <label>原因<el-input v-model="pointForm.reason" maxlength="200" show-word-limit placeholder="例如：到店消费补记" /></label>
      </form>
      <template #footer>
        <el-button @click="pointDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="point-form" :loading="savingPoints">保存</el-button>
      </template>
    </el-dialog>
  </main>
</template>
