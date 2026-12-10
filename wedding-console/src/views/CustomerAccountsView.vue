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
const pointForm = reactive({ customerId: null, name: '', mode: 'grant', amount: 1, reason: '', voucherPath: '' })
const birthdayDialog = ref(false)
const savingBirthday = ref(false)
const birthdayForm = reactive({ templateId: '', blessing: '', gift: '', points: 20 })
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

/**
 * 切换客户账号分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onCustPageChange(next) {
  custPage.value = next
  loadCustomers()
}
/**
 * 切换客户账号每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onCustSizeChange(next) {
  custPageSize.value = next
  custPage.value = 1
  loadCustomers()
}
/**
 * 切换积分流水分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onLedgerPageChange(next) {
  ledgerPage.value = next
  loadLedger()
}
/**
 * 切换积分流水每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onLedgerSizeChange(next) {
  ledgerPageSize.value = next
  ledgerPage.value = 1
  loadLedger()
}

onMounted(async () => {
  await refresh()
})

/**
 * 并行刷新客户账号、积分余额与积分流水（页面首次与手动刷新共用）。
 * @returns {Promise<void>}
 */
async function refresh() {
  await Promise.all([loadCustomers(), loadBalances(), loadLedger()])
}

/**
 * 加载全部客户积分余额并转成 id 到余额的映射；无积分权限（403）时静默跳过。
 * @returns {Promise<void>}
 */
async function loadBalances() {
  try {
    const { data } = await shopApi.balances()
    points.value = Object.fromEntries(data.map((item) => [item.userId, item.balance]))
  } catch (error) {
    if (error.response?.status !== 403) ElMessage.error(apiErrorMessage(error, '积分余额加载失败'))
  }
}
/**
 * 按分页与关键词加载积分流水；无积分权限（403）时静默跳过。
 * @returns {Promise<void>}
 */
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
/**
 * 按分页与关键词（防抖搜索）加载客户账号列表。
 * @returns {Promise<void>}
 */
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

/**
 * 确认后启用/停用客户账号（停用后登录立即失效），并就地同步列表行。
 * @param {Object} customer 目标客户
 * @returns {Promise<void>}
 */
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

/**
 * 弹窗输入 8–72 位临时密码后重置客户密码，客户下次登录必须修改。
 * @param {Object} customer 目标客户
 * @returns {Promise<void>}
 */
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


/**
 * 把日期值格式化为中文日期，空值显示「-」。
 * @param {*} value 日期字符串/时间戳
 * @returns {string} 格式化后的日期或「-」
 */
function formatDate(value) {
  return value ? new Intl.DateTimeFormat('zh-CN').format(new Date(value)) : '-'
}
/**
 * 取客户头像占位首字（昵称/姓名/手机号首字，兜底「客」）。
 * @param {Object} customer 客户对象
 * @returns {string} 首字
 */
function initial(customer) {
  return (customer.nickname || customer.displayName || customer.mobile || '客').slice(0, 1)
}
/**
 * 今天是否按阴历过生日。由账号接口给出，和发生日祝福用同一条规则。
 * @param {Object} customer 客户账号
 * @returns {boolean} 是否为今日生日
 */
function isBirthdayToday(customer) {
  return !!customer && customer.birthdayToday === true
}
/**
 * 取积分流水行头像占位首字（客户名/手机号首字，兜底「客」）。
 * @param {Object} entry 流水记录
 * @returns {string} 首字
 */
function ledgerInitial(entry) {
  return (entry.customerName || entry.mobile || '客').slice(0, 1)
}
/**
 * 格式化积分变动：正数带加号，其余原样显示。
 * @param {number} delta 积分变动值
 * @returns {string} 格式化后的变动文案
 */
function formatDelta(delta) {
  return delta > 0 ? `+${delta}` : String(delta)
}
/**
 * 拉取生日祝福配置并打开设置弹窗。
 * @returns {Promise<void>}
 */
async function openBirthdaySettings() {
  try {
    const { data } = await customerAdminApi.birthdayConfig()
    birthdayForm.templateId = data.templateId || ''
    birthdayForm.blessing = data.blessing || ''
    birthdayForm.gift = data.gift || ''
    birthdayForm.points = Number.isInteger(data.points) ? data.points : 20
    birthdayDialog.value = true
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '生日祝福设置加载失败'))
  }
}

/**
 * 保存生日祝福模板与文案配置。
 * @returns {Promise<void>}
 */
async function saveBirthdaySettings() {
  const points = birthdayForm.points
  if (!Number.isInteger(points) || points < 0 || points > 10000) {
    ElMessage.warning('赠送积分请填 0 到 10000 的整数')
    return
  }
  savingBirthday.value = true
  try {
    await customerAdminApi.updateBirthdayConfig({
      templateId: birthdayForm.templateId.trim(),
      blessing: birthdayForm.blessing.trim(),
      gift: birthdayForm.gift.trim(),
      points,
    })
    birthdayDialog.value = false
    ElMessage.success('生日祝福设置已保存')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '生日祝福设置保存失败'))
  } finally {
    savingBirthday.value = false
  }
}

/**
 * 给指定客户发送生日祝福（防重复点击），结果用服务端提示文案反馈。
 * @param {Object} customer 目标客户
 * @returns {Promise<void>}
 */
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

/**
 * 打开积分弹窗。下发增加余额并要求凭证；线下扣减只减少余额，不建商品、不生成兑换单。
 * @param {Object} customer 目标客户
 * @param {'grant'|'deduct'} mode 下发或线下扣减
 */
function openPoints(customer, mode) {
  pointForm.customerId = customer.id
  pointForm.name = customer.nickname || customer.displayName || customer.mobile
  pointForm.mode = mode
  pointForm.amount = 1
  pointForm.reason = ''
  pointForm.voucherPath = ''
  pointDialog.value = true
}
/**
 * 上传积分下发凭证图片并保存路径到表单（下发积分时必填）。
 * @param {Event} event 文件 input 的 change 事件
 * @returns {Promise<void>}
 */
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
/**
 * 提交积分变动。下发必须带凭证；线下扣减按正数录入后记成负数，原因必填。
 * @returns {Promise<void>}
 */
async function savePoints() {
  const deducting = pointForm.mode === 'deduct'
  const amount = Number(pointForm.amount)
  if (!Number.isInteger(amount) || amount < 1) {
    ElMessage.warning('请填写大于 0 的整数积分')
    return
  }
  if (!pointForm.reason.trim()) {
    ElMessage.warning(deducting ? '请填写线下兑换了什么' : '请填写下发原因')
    return
  }
  if (!deducting && !pointForm.voucherPath) {
    ElMessage.warning('下发积分必须上传凭证图片（如支付凭证）')
    return
  }
  const balance = points.value[pointForm.customerId] ?? 0
  if (deducting && amount > balance) {
    ElMessage.warning('扣减不能超过当前积分')
    return
  }
  savingPoints.value = true
  try {
    const { data } = await shopApi.adjust(pointForm.customerId, {
      delta: deducting ? -amount : amount,
      reason: pointForm.reason.trim(),
      voucherPath: deducting ? undefined : pointForm.voucherPath,
    })
    points.value = { ...points.value, [data.userId]: data.balance }
    pointDialog.value = false
    await loadLedger()
    ElMessage.success(deducting ? '已扣减积分' : '已下发积分')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '积分调整失败'))
  } finally {
    savingPoints.value = false
  }
}
/**
 * 组装客户行操作（重置密码/下发积分/线下扣减/启停）。
 * @param {Object} customer 客户对象
 * @returns {Array} 行操作配置数组
 */
function customerActions(customer) {
  return [
    { key: 'password', label: '重置密码', icon: KeyRound, primary: true, onClick: () => resetPassword(customer) },
    { key: 'grant', label: '下发积分', icon: Coins, onClick: () => openPoints(customer, 'grant') },
    { key: 'deduct', label: '线下扣减', icon: Coins, onClick: () => openPoints(customer, 'deduct') },
    { key: 'status', label: customer.accountStatus === 'ACTIVE' ? '停用账号' : '启用账号', icon: Power, onClick: () => toggleStatus(customer) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content customer-admin-content">


    <section class="dashboard-section management-panel">
      <el-tabs v-model="activeTab" class="customer-admin-tabs">
        <el-tab-pane label="账号列表" name="accounts">
          <div class="management-toolbar">
            <TableSearch v-model="query" placeholder="搜索昵称或手机号" aria-label="搜索客户账号" />
            <div class="toolbar-commands">
              <button class="secondary-command compact-command" type="button" @click="openBirthdaySettings">生日祝福设置</button>
              <button class="icon-command" type="button" aria-label="刷新客户账号" title="刷新" @click="refresh">
                <RefreshCw :size="17" />
              </button>
            </div>
          </div>

          <div v-loading="loadingAccounts" class="management-table customer-account-table" role="table" aria-label="客户账号">
            <div class="management-row management-table-head" role="row">
              <span>客户</span><span>账号状态</span><span>密码状态</span><span title="身份证上的阳历，生日按阴历过">出生日期</span><span>最近登录</span><span>注册时间</span><span>操作</span>
            </div>
            <article v-for="customer in customers" :key="customer.id" class="management-row" role="row">
              <div class="creator-identity" data-label="客户">
                <img loading="lazy" v-if="customer.avatarPath" :src="customer.avatarPath" alt="" @error="customer.avatarPath = ''" />
                <span v-else>{{ initial(customer) }}</span>
                <div>
                  <span class="customer-name-line">
                    <strong :title="customer.nickname || customer.displayName || ''">{{ customer.nickname || customer.displayName || '未填写昵称' }}</strong>
                    <span v-if="isBirthdayToday(customer)" class="status-tag warning birthday-tag">今日生日</span>
                    <button v-if="isBirthdayToday(customer)" type="button" class="blessing-button" :disabled="sendingBlessingId === customer.id" @click="sendBlessing(customer)">{{ sendingBlessingId === customer.id ? '发送中…' : '发生日祝福' }}</button>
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
          <p class="ledger-note">现金订单赠送、后台下发、线下兑换扣减和取消退回都记在这里，最新的在前。线下兑换不建商品、不生成兑换单。</p>
          <div class="management-toolbar">
            <TableSearch v-model="ledgerQuery" placeholder="搜索客户、手机号或原因" aria-label="搜索积分记录" />
            <div class="toolbar-commands">
              <button class="icon-command" type="button" aria-label="刷新积分记录" title="刷新" @click="loadLedger">
                <RefreshCw :size="17" />
              </button>
            </div>
          </div>
          <div v-loading="loadingLedger" class="management-table point-ledger-table" role="table" aria-label="积分记录">
            <div class="management-row management-table-head" role="row">
              <span>客户</span><span>变动</span><span>变动后</span><span>原因</span><span>凭证</span><span>时间</span>
            </div>
            <article v-for="entry in ledger" :key="entry.id" class="management-row" role="row">
              <div class="creator-identity" data-label="客户">
                <img loading="lazy" v-if="entry.avatarPath" :src="entry.avatarPath" alt="" @error="entry.avatarPath = ''" />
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
    <el-drawer v-model="pointDialog" :title="pointForm.mode === 'deduct' ? '线下扣减' : '下发积分'" size="min(460px, 94vw)" class="form-drawer">
      <form id="point-form" class="dialog-form" @submit.prevent="savePoints">
        <p>{{ pointForm.name }} 当前积分 {{ points[pointForm.customerId] ?? 0 }}</p>
        <el-radio-group v-model="pointForm.mode">
          <el-radio-button value="grant">下发积分</el-radio-button>
          <el-radio-button value="deduct">线下扣减</el-radio-button>
        </el-radio-group>
        <label>积分
          <el-input-number v-model="pointForm.amount" :min="1" :max="1000000" :step="1" :precision="0" controls-position="right" />
          <small v-if="pointForm.mode === 'deduct'">填写本次到店兑换扣掉的积分。只减余额，不建商品、不生成兑换单。</small>
          <small v-else>填写本次增加的积分。下发必须上传凭证。</small>
        </label>
        <label>原因<el-input v-model="pointForm.reason" maxlength="200" show-word-limit :placeholder="pointForm.mode === 'deduct' ? '例如：线下兑换唇釉' : '例如：到店消费补记'" /></label>
        <label v-if="pointForm.mode === 'grant'">
          凭证图片（必填）
          <span class="voucher-upload-row">
            <label class="upload-button" :class="{ 'is-disabled': uploadingVoucher }">
              <ImagePlus :size="16" />{{ uploadingVoucher ? '上传中…' : (pointForm.voucherPath ? '重新上传' : '上传凭证') }}
              <input type="file" accept="image/jpeg,image/png" :disabled="uploadingVoucher" @change="uploadVoucher" />
            </label>
            <span v-if="pointForm.voucherPath" class="voucher-preview-wrap">
              <img loading="lazy" class="voucher-preview" :src="pointForm.voucherPath" alt="凭证预览" />
              <button type="button" class="voucher-remove" @click="pointForm.voucherPath = ''">移除</button>
            </span>
          </span>
          <small>JPG 或 PNG，单张不超过 5 MB。如支付凭证截图。</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="pointDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="point-form" :loading="savingPoints">{{ pointForm.mode === 'deduct' ? '确认扣减' : '确认下发' }}</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="birthdayDialog" title="生日祝福设置" size="min(460px, 94vw)" class="form-drawer">
      <form id="birthday-form" class="dialog-form" @submit.prevent="saveBirthdaySettings">
        <small>客人按身份证上的阳历填写。今日生日按阴历月日算。</small>
        <label>订阅消息模板 ID
          <el-input v-model="birthdayForm.templateId" maxlength="64" placeholder="在微信公众平台申请生日祝福模板后填入" />
          <small>模板需包含字段：name1 姓名、thing1 祝福语、date1 日期。客户需先在小程序「我的」里开启生日祝福提醒（授权订阅）才能收到。</small>
        </label>
        <label>祝福语
          <el-input v-model="birthdayForm.blessing" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="生日快乐，貌美如花，万事顺遂！" />
          <small>生日当天每次进入首页，礼花后显示这句。留空则用「生日快乐，貌美如花，万事顺遂！」。订阅消息最多显示前 20 字。</small>
        </label>
        <label>赠送的东西
          <el-input v-model="birthdayForm.gift" maxlength="80" show-word-limit placeholder="例如：一支柔雾唇釉" />
          <small>显示在祝福语下面。留空时，赠送积分大于 0 就写「生日赠送 N 积分」。</small>
        </label>
        <label>赠送积分
          <el-input-number v-model="birthdayForm.points" :min="0" :max="10000" :step="1" :precision="0" controls-position="right" />
          <small>生日当天第一次打开首页记入这一笔，同一年只记一次。填 0 表示不送积分。每次进首页仍会放礼花。</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="birthdayDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="birthday-form" :loading="savingBirthday">保存</el-button>
      </template>
    </el-drawer>
  </main>
</template>
