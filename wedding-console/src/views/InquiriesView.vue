<script setup>
import RowActions from '../components/RowActions.vue'
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CalendarDays, Pencil, RefreshCw, Search } from '@lucide/vue'
import { inquiryApi } from '../api/operations'
import { useAuthStore } from '../stores/auth'
import { inquiryReferences, followUpInput, followUpInstant, followUpLabel, isFollowUpOverdue } from '../utils/inquiries'
import { apiErrorMessage, formatDateTime, isVersionConflict, statusTone } from '../utils/content'

const auth = useAuthStore()
const mine = ref(false)
const overdue = ref(false)
const assignees = ref([])
const assigneesLoading = ref(false)
const assigneesError = ref('')
const loading = ref(false)
const route = useRoute()
const router = useRouter()
const taskLabels = { NEW: '新咨询', FOLLOW_UP: '待跟进', VISIT: '勘场待办' }
const task = computed(() => typeof route.query.task === 'string' && Object.hasOwn(taskLabels, route.query.task) ? route.query.task : '')
const invalidTask = computed(() => route.query.task !== undefined && !task.value)
const detailLoading = ref(false)
const detailError = ref('')
let detailSequence = 0
let listSequence = 0
let active = true
let followGeneration = 0
let visitGeneration = 0
const onInquiryPage = () => active && route.name === 'inquiries'
const saving = ref(false)
const workflowConflict = ref(false)
const workflowReloading = ref(false)
const leads = ref([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const keyword = ref('')
const followStatus = ref('')
const activityType = ref('')
const siteVisitStatus = ref('')
const eventDateFrom = ref('')
const eventDateTo = ref('')
const options = ref({ activityGroups: [], budgetRanges: [], siteVisitStatuses: [] })
const optionsFailed = ref(false)
const activityLabels = computed(() => Object.fromEntries(options.value.activityGroups.flatMap((group) => group.options).map((item) => [item.value, item.label])))
const budgetLabels = computed(() => Object.fromEntries(options.value.budgetRanges.map((item) => [item.value, item.label])))
const visitLabels = computed(() => Object.fromEntries(options.value.siteVisitStatuses.map((item) => [item.value, item.label])))
const dialogVisible = ref(false)
const visitDialogVisible = ref(false)
const visitSaving = ref(false)
const editingLead = ref(null)
const visitLead = ref(null)
const visitForm = reactive({ version: null, status: 'REQUESTED', scheduledAt: '', address: '', assignee: '', note: '' })
const visitDetailsRequired = computed(() => ['SCHEDULED', 'COMPLETED'].includes(visitForm.status))
const form = reactive({
  version: null,
  followStatus: 'NEW',
  followNote: '',
  assignedAdminId: null, nextFollowUpAt: '', nextAction: '', customerMessage: '',
})
const activeFollow = computed(() => ['CONTACTED', 'FOLLOWING'].includes(form.followStatus))
const endingFollow = computed(() => ['COMPLETED', 'INVALID'].includes(form.followStatus))
const canClaim = computed(() => assignees.value.some(person => person.id === auth.user?.id))

const statusLabels = {
  NEW: '新线索',
  CONTACTED: '已联系',
  FOLLOWING: '跟进中',
  COMPLETED: '已完成',
  INVALID: '无效',
}
const newCount = computed(() => leads.value.filter((lead) => lead.followStatus === 'NEW').length)
const activeCount = computed(() => leads.value.filter((lead) => ['CONTACTED', 'FOLLOWING'].includes(lead.followStatus)).length)

onMounted(() => { loadOptions(); loadAssignees() })
onUnmounted(() => { active = false; detailSequence++; listSequence++; followGeneration++; visitGeneration++ })
watch(() => route.query.task, () => { page.value = 0; loadLeads() }, { immediate: true })
watch(() => [route.query.leadId, route.query.action], openRequestedLead, { immediate: true })
watch([dialogVisible, visitDialogVisible], ([follow, visit], [wasFollow, wasVisit]) => {
  if (!follow && wasFollow) followGeneration++
  if (!visit && wasVisit) visitGeneration++
  if (!follow && !visit && !detailLoading.value && !detailError.value) clearLeadQuery()
})

function clearLeadQuery() {
  if (!onInquiryPage()) return
  if (route.query.leadId === undefined && route.query.action === undefined) return
  const { leadId, action, ...query } = route.query
  router.replace({ query })
}

async function openRequestedLead() {
  const sequence = ++detailSequence
  followGeneration++
  visitGeneration++
  if (!onInquiryPage()) return
  const { leadId, action } = route.query
  detailLoading.value = true
  dialogVisible.value = false
  visitDialogVisible.value = false
  detailError.value = ''
  if (leadId === undefined && action === undefined) { detailLoading.value = false; return }
  if (typeof leadId !== 'string' || !/^[1-9]\d*$/.test(leadId) || !Number.isSafeInteger(Number(leadId)) || !['follow', 'visit'].includes(action)) {
    detailError.value = '咨询入口无效，请返回列表选择需要处理的客户。'
    detailLoading.value = false
    return
  }
  try {
    const { data } = await inquiryApi.detail(leadId)
    if (sequence !== detailSequence || !onInquiryPage()) return
    if (action === 'visit') editVisit(data)
    else editLead(data)
  } catch (error) {
    if (sequence === detailSequence && onInquiryPage()) detailError.value = apiErrorMessage(error, '咨询详情加载失败，请重试或返回列表')
  } finally {
    if (sequence === detailSequence && onInquiryPage()) detailLoading.value = false
  }
}

function changeTask(value) {
  const query = { ...route.query }
  if (value) query.task = value
  else delete query.task
  router.replace({ query })
}

async function loadAssignees() {
  assigneesLoading.value = true
  assigneesError.value = ''
  try {
    const { data } = await inquiryApi.assignees()
    if (onInquiryPage()) assignees.value = data
  } catch (error) {
    if (onInquiryPage()) assigneesError.value = apiErrorMessage(error, '负责人列表加载失败，请重试')
  } finally {
    if (active) assigneesLoading.value = false
  }
}

async function loadOptions() {
  optionsFailed.value = false
  try {
    const { data } = await inquiryApi.options()
    options.value = data
  } catch {
    optionsFailed.value = true
  }
}

async function loadLeads() {
  if (!onInquiryPage()) return
  const sequence = ++listSequence
  if (invalidTask.value) { loading.value = false; leads.value = []; totalPages.value = 0; totalElements.value = 0; return }
  if (eventDateFrom.value && eventDateTo.value && eventDateFrom.value > eventDateTo.value) {
    loading.value = false
    ElMessage.error('开始日期不能晚于结束日期')
    return
  }
  loading.value = true
  try {
    const { data } = await inquiryApi.list({
      page: page.value,
      size: 20,
      task: task.value || undefined,
      mine: mine.value || undefined,
      overdue: overdue.value || undefined,
      keyword: keyword.value.trim() || undefined,
      followStatus: followStatus.value || undefined,
      activityType: activityType.value || undefined,
      siteVisitStatus: siteVisitStatus.value || undefined,
      eventDateFrom: eventDateFrom.value || undefined,
      eventDateTo: eventDateTo.value || undefined,
    })
    if (sequence !== listSequence || !onInquiryPage()) return
    if (data.totalPages > 0 && page.value >= data.totalPages) {
      page.value = data.totalPages - 1
      return loadLeads()
    }
    if (!data.totalPages) page.value = 0
    leads.value = data.content
    totalPages.value = data.totalPages
    totalElements.value = data.totalElements
  } catch (error) {
    if (sequence === listSequence && onInquiryPage()) ElMessage.error(apiErrorMessage(error, '咨询线索加载失败'))
  } finally {
    if (sequence === listSequence && onInquiryPage()) loading.value = false
  }
}

function runSearch() {
  page.value = 0
  loadLeads()
}

function resetSearch() {
  mine.value = false
  overdue.value = false
  keyword.value = ''
  followStatus.value = ''
  activityType.value = ''
  siteVisitStatus.value = ''
  eventDateFrom.value = ''
  eventDateTo.value = ''
  page.value = 0
  if (route.query.task !== undefined) changeTask('')
  else loadLeads()
}

function editLead(lead) {
  followGeneration++
  workflowConflict.value = false
  workflowReloading.value = false
  saving.value = false
  detailError.value = ''
  editingLead.value = lead
  Object.assign(form, {
    version: lead.version,
    followStatus: lead.followStatus,
    followNote: lead.followNote || '',
    assignedAdminId: lead.assignedAdminId ?? null,
    nextFollowUpAt: followUpInput(lead.nextFollowUpAt),
    nextAction: lead.nextAction || '',
    customerMessage: lead.customerMessage || '',
  })
  dialogVisible.value = true
}

async function reloadWorkflow() {
  if (!editingLead.value || workflowReloading.value) return
  const id = editingLead.value.id
  const generation = followGeneration
  const current = () => onInquiryPage() && generation === followGeneration && dialogVisible.value
  workflowReloading.value = true
  try {
    const { data } = await inquiryApi.detail(id)
    if (current()) editLead(data)
  } catch (error) {
    if (current()) ElMessage.error(apiErrorMessage(error, '最新记录读取失败，当前草稿仍保留'))
  } finally {
    if (current()) workflowReloading.value = false
  }
}

async function saveLead() {
  if (saving.value || workflowConflict.value || assigneesLoading.value || assigneesError.value) return
  const nextAt = endingFollow.value ? null : followUpInstant(form.nextFollowUpAt)
  if (form.assignedAdminId && !assignees.value.some(person => person.id === form.assignedAdminId)) {
    ElMessage.error('原负责人已不可选，请转交有效负责人或清除分配')
    return
  }
  if (activeFollow.value && (!form.assignedAdminId || !form.nextAction.trim() || !nextAt || Date.parse(nextAt) <= Date.now())) {
    ElMessage.error('已联系或跟进中需要负责人、下一步安排和未来的跟进时间')
    return
  }
  if (!endingFollow.value && form.nextFollowUpAt && (!nextAt || Date.parse(nextAt) <= Date.now())) {
    ElMessage.error('请选择未来的跟进时间（北京时间）')
    return
  }
  if ((endingFollow.value || activeFollow.value) && !form.customerMessage.trim()) {
    ElMessage.error(endingFollow.value ? '请填写结束说明' : '请填写客户可见的进度说明')
    return
  }
  const generation = followGeneration
  const current = () => onInquiryPage() && generation === followGeneration && dialogVisible.value
  saving.value = true
  try {
    await inquiryApi.workflow(editingLead.value.id, {
      version: form.version,
      followStatus: form.followStatus,
      followNote: form.followNote.trim() || null,
      assignedAdminId: form.assignedAdminId || null,
      nextFollowUpAt: nextAt,
      nextAction: endingFollow.value ? null : form.nextAction.trim() || null,
      customerMessage: form.customerMessage.trim() || null,
    })
    if (current()) {
      dialogVisible.value = false
      ElMessage.success('跟进状态已更新')
    }
    await loadLeads()
  } catch (error) {
    if (current()) ElMessage.error(apiErrorMessage(error, '咨询线索更新失败'))
    if (current() && isVersionConflict(error)) {
      workflowConflict.value = true
      await loadLeads()
    }
  } finally {
    if (active && generation === followGeneration) saving.value = false
  }
}

function editVisit(lead) {
  visitGeneration++
  visitSaving.value = false
  detailError.value = ''
  visitLead.value = lead
  Object.assign(visitForm, {
    version: lead.version,
    status: lead.siteVisitStatus === 'NOT_REQUESTED' ? 'REQUESTED' : lead.siteVisitStatus,
    scheduledAt: lead.siteVisitAt || '',
    address: lead.siteVisitAddress || lead.venueAddress || '',
    assignee: lead.siteVisitAssignee || '',
    note: lead.siteVisitNote || '',
  })
  visitDialogVisible.value = true
}

async function saveVisit() {
  if (visitSaving.value) return
  if (visitDetailsRequired.value && (!visitForm.scheduledAt || !visitForm.address.trim() || !visitForm.assignee.trim())) {
    ElMessage.error('请填写勘场时间、地址和执行人')
    return
  }
  if (['COMPLETED', 'CANCELLED'].includes(visitForm.status) && !visitForm.note.trim()) {
    ElMessage.error('请填写勘场结果或取消原因')
    return
  }
  visitSaving.value = true
  const generation = visitGeneration
  const current = () => onInquiryPage() && generation === visitGeneration && visitDialogVisible.value
  try {
    await inquiryApi.updateSiteVisit(visitLead.value.id, {
      version: visitForm.version,
      status: visitForm.status,
      scheduledAt: visitForm.scheduledAt || null,
      address: visitForm.address.trim() || null,
      assignee: visitForm.assignee.trim() || null,
      note: visitForm.note.trim() || null,
    })
    if (current()) {
      visitDialogVisible.value = false
      ElMessage.success('勘场安排已保存')
    }
    await loadLeads()
  } catch (error) {
    if (current()) ElMessage.error(apiErrorMessage(error, '勘场安排保存失败'))
    if (current() && isVersionConflict(error)) {
      visitDialogVisible.value = false
      await loadLeads()
    }
  } finally {
    if (active && generation === visitGeneration) visitSaving.value = false
  }
}

function visitTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '时间待定'
}

function visitRequestLabel(value) {
  return value === true ? '需要勘场' : value === false ? '暂不需要勘场' : '勘场需求待沟通'
}

function changePage(nextPage) {
  page.value = nextPage
  loadLeads()
}
function inquiryActions(lead) {
  const open = action => router.replace({ query: { ...route.query, leadId: String(lead.id), action } })
  return [
    { key: 'business', label: '业务进度', icon: CalendarDays, disabled: !lead.customerId, onClick: () => router.push({ name: 'inquiry-business', params: { leadId: String(lead.id) } }) },
    { key: 'follow', label: '更新跟进', shortLabel: '跟进', icon: Pencil, primary: true, onClick: () => open('follow') },
    { key: 'visit', label: '勘场安排', icon: CalendarDays, disabled: !options.value.siteVisitStatuses.length, onClick: () => open('visit') },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <div v-if="detailLoading || detailError" class="inquiry-entry-message" :role="detailError ? 'alert' : 'status'">
      <span>{{ detailError || '正在读取咨询详情…' }}</span>
      <button v-if="detailError" type="button" @click="openRequestedLead">重试</button>
      <button type="button" @click="clearLeadQuery">返回列表</button>
    </div>
    <section class="management-summary" aria-label="咨询概览">
      <div><span>线索总数</span><strong>{{ totalElements }}</strong></div>
      <div><span>本页新线索</span><strong>{{ newCount }}</strong></div>
      <div><span>本页跟进中</span><strong>{{ activeCount }}</strong></div>
    </section>

    <section class="dashboard-section management-panel">
      <div class="inquiry-task-filter">
        <label class="inquiry-toggle"><input v-model="mine" type="checkbox" @change="runSearch" /> 我的待办</label>
        <label class="inquiry-toggle"><input v-model="overdue" type="checkbox" @change="runSearch" /> 逾期待跟进</label>
        <label for="inquiry-task">待办队列</label>
        <select id="inquiry-task" :value="task" @change="changeTask($event.target.value)">
          <option value="">全部咨询</option>
          <option v-for="(label, value) in taskLabels" :key="value" :value="value">{{ label }}</option>
        </select>
        <button v-if="route.query.task !== undefined" type="button" @click="changeTask('')">清除队列筛选</button>
        <span v-if="task === 'VISIT'">待安排、已到期及未来 7 天 · 北京时间</span>
        <span v-if="invalidTask" role="alert">待办队列无效，请清除筛选后重试。</span>
      </div>
      <p v-if="optionsFailed" class="inquiry-options-error" role="alert">
        业务选项加载失败，<button type="button" @click="loadOptions">重新加载</button>
      </p>
      <form class="management-toolbar operations-toolbar inquiry-toolbar" role="search" @submit.prevent="runSearch">
        <div class="table-search">
          <Search :size="17" />
          <input v-model="keyword" type="search" aria-label="搜索咨询" placeholder="搜索编号、姓名、联系方式、需求或勘场执行人" />
        </div>
        <el-select v-model="followStatus" aria-label="跟进状态" placeholder="全部跟进状态" @change="runSearch">
          <el-option label="全部跟进状态" value="" />
          <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
        </el-select>
        <el-select v-model="activityType" aria-label="活动类型" placeholder="全部活动类型" clearable @change="runSearch">
          <el-option-group v-for="group in options.activityGroups" :key="group.label" :label="group.label">
            <el-option v-for="item in group.options" :key="item.value" :label="item.label" :value="item.value" />
          </el-option-group>
        </el-select>
        <el-select v-model="siteVisitStatus" aria-label="勘场状态" placeholder="全部勘场状态" clearable @change="runSearch">
          <el-option v-for="item in options.siteVisitStatuses" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <div class="inquiry-date-filters">
          <label>活动日期从 <input v-model="eventDateFrom" type="date" @change="runSearch" /></label>
          <label>至 <input v-model="eventDateTo" type="date" @change="runSearch" /></label>
        </div>
        <div class="toolbar-commands">
          <button class="secondary-command" type="submit"><Search :size="16" />查询</button>
          <button class="icon-command" type="button" aria-label="重置搜索" title="重置搜索" @click="resetSearch">
            <RefreshCw :size="17" />
          </button>
        </div>
      </form>

      <div class="management-table inquiry-management-table" role="table" aria-label="咨询线索">
        <div class="management-row management-table-head" role="row">
          <span>客户</span><span>活动与地点</span><span>服务需求与勘场</span><span>状态</span><span>提交时间</span><span>操作</span>
        </div>
        <article v-for="lead in leads" :key="lead.id" class="management-row" role="row">
          <div class="primary-cell" data-label="客户">
            <strong>{{ lead.name }}</strong>
            <span>{{ lead.contact }}</span>
            <small>{{ lead.referenceCode }}</small>
            <small>{{ lead.customerId ? '客户账号咨询' : '官网咨询' }} · {{ lead.assignedAdminName || '未分配负责人' }}</small>
          </div>
          <div class="inquiry-schedule" data-label="活动与地点">
            <strong>{{ activityLabels[lead.activityType] || lead.activityType || '类型待沟通' }}</strong>
            <span>{{ lead.eventDate || lead.weddingDate || '日期待定' }}</span>
            <small>{{ lead.region || '地区待定' }}</small>
            <small v-if="lead.venueAddress">{{ lead.venueAddress }}</small>
            <small>{{ lead.guestCount ? `${lead.guestCount} 人` : '人数待定' }} · {{ budgetLabels[lead.budgetRange] || lead.budgetRange || '预算待沟通' }}</small>
          </div>
          <div class="inquiry-needs" data-label="服务需求与勘场">
            <small v-if="lead.serviceLabel">所选服务：{{ lead.serviceLabel }}</small>
            <small v-for="(reference, index) in inquiryReferences(lead)" :key="`${reference.id}-${index}`" class="inquiry-source">参考作品：{{ reference.title }}</small>
            <small v-if="lead.sourceCategoryName" class="inquiry-source">作品分类：{{ lead.sourceCategoryName }}</small>
            <strong>{{ lead.serviceNeeds }}</strong>
            <small v-if="lead.remark">{{ lead.remark }}</small>
            <small v-if="lead.followNote">内部备注：{{ lead.followNote }}</small>
            <small v-if="lead.nextAction">下一步：{{ lead.nextAction }}</small>
            <small v-if="lead.nextFollowUpAt" :class="{ 'inquiry-overdue': isFollowUpOverdue(lead) }">{{ isFollowUpOverdue(lead) ? '已逾期 · ' : '' }}跟进时间：{{ followUpLabel(lead.nextFollowUpAt) }}（北京时间）</small>
            <small v-if="lead.customerMessage">{{ lead.customerId ? '客户可见说明' : '进度说明（未关联客户账号）' }}：{{ lead.customerMessage }}</small>
            <small>{{ visitRequestLabel(lead.siteVisitRequired) }}<template v-if="lead.preferredVisitDate"> · 期望 {{ lead.preferredVisitDate }}</template></small>
            <small>勘场：{{ visitLabels[lead.siteVisitStatus] || lead.siteVisitStatus || '未申请' }}</small>
            <small v-if="lead.siteVisitAt">{{ visitTime(lead.siteVisitAt) }}（北京时间） · {{ lead.siteVisitAssignee }}</small>
            <small v-if="lead.siteVisitAddress">勘场地址：{{ lead.siteVisitAddress }}</small>
            <small v-if="lead.siteVisitNote">勘场记录：{{ lead.siteVisitNote }}</small>
          </div>
          <div data-label="状态" class="inquiry-status">
            <span :class="['state-chip', statusTone(lead.followStatus)]">{{ statusLabels[lead.followStatus] }}</span>
          </div>
          <time data-label="提交时间">{{ formatDateTime(lead.createdAt) }}</time>
          <RowActions :label="lead.name" :actions="inquiryActions(lead)" />
        </article>
        <div v-if="!loading && !invalidTask && leads.length === 0" class="empty-table">暂无符合条件的咨询线索</div>
      </div>

      <div v-if="totalPages > 1" class="management-pagination">
        <el-button :disabled="page === 0" @click="changePage(page - 1)">上一页</el-button>
        <span>{{ page + 1 }} / {{ totalPages }}</span>
        <el-button :disabled="page + 1 >= totalPages" @click="changePage(page + 1)">下一页</el-button>
      </div>
    </section>

    <el-dialog v-model="dialogVisible" title="更新咨询跟进" width="560px" class="management-dialog">
      <div v-if="editingLead" class="inquiry-dialog-summary">
        <strong>{{ editingLead.name }} · {{ editingLead.contact }}</strong>
        <span>{{ editingLead.serviceNeeds }}</span>
        <span v-if="editingLead.serviceLabel">所选服务：{{ editingLead.serviceLabel }}</span>
        <span v-for="(reference, index) in inquiryReferences(editingLead)" :key="`${reference.id}-${index}`" class="inquiry-source">参考作品：{{ reference.title }}</span>
        <span v-if="editingLead.sourceCategoryName" class="inquiry-source">作品分类：{{ editingLead.sourceCategoryName }}</span>
      </div>
      <form id="inquiry-form" class="dialog-form" @submit.prevent="saveLead">
        <p v-if="workflowConflict" class="inquiry-options-error" role="alert">此咨询已被其他人更新，当前草稿已保留，请先复制需要保留的内容。<button type="button" :disabled="workflowReloading" @click="reloadWorkflow">{{ workflowReloading ? '正在读取最新记录…' : '放弃草稿并读取最新记录' }}</button></p>
        <label>
          跟进状态
          <el-select v-model="form.followStatus" :disabled="saving">
            <el-option v-for="(label, value) in statusLabels" :key="value" :label="label" :value="value" />
          </el-select>
        </label>
        <p v-if="assigneesError" class="inquiry-options-error" role="alert">{{ assigneesError }} <button type="button" @click="loadAssignees">重试</button></p>
        <label>
          接待负责人{{ activeFollow ? ' *' : '' }}
          <el-select v-model="form.assignedAdminId" clearable placeholder="未分配，可认领或转交" :loading="assigneesLoading" :disabled="saving || !!assigneesError">
            <el-option v-if="form.assignedAdminId && !assignees.some(person => person.id === form.assignedAdminId)" :value="form.assignedAdminId" :label="editingLead?.assignedAdminName || '原负责人（当前不可选）'" disabled />
            <el-option v-for="person in assignees" :key="person.id" :value="person.id" :label="person.displayName" />
          </el-select>
        </label>
        <el-button :disabled="saving || assigneesLoading || !!assigneesError || !canClaim" @click="form.assignedAdminId = auth.user.id">由我接待</el-button>
        <template v-if="!endingFollow">
          <label>下一步安排{{ activeFollow ? ' *' : '' }}<el-input v-model="form.nextAction" maxlength="500" placeholder="例如：联系客户确认场地与方案" :disabled="saving" /></label>
          <label>下次跟进时间（北京时间）{{ activeFollow ? ' *' : '' }}<el-date-picker v-model="form.nextFollowUpAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" format="YYYY-MM-DD HH:mm" :disabled="saving" /></label>
        </template>
        <p v-else class="workflow-hint">结束后清除下一步与跟进时间，保留负责人及历史记录。</p>
        <label>
          内部跟进备注（客户不可见）
          <el-input v-model="form.followNote" type="textarea" :rows="3" maxlength="2000" show-word-limit :disabled="saving" />
        </label>
        <label>
          {{ endingFollow ? '结束说明 *' : activeFollow ? '客户进度说明 *' : '客户进度说明' }}
          <el-input v-model="form.customerMessage" type="textarea" :rows="3" maxlength="2000" show-word-limit :disabled="saving" />
        </label>
        <p class="workflow-hint">{{ editingLead?.customerId ? '此说明对关联客户可见，请只填写适合客户阅读的进度。内部备注不会公开。' : '此咨询未关联客户账号，保存说明不会发送给客户；请通过客户留下的联系方式沟通。' }}</p>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="inquiry-form" :loading="saving" :disabled="workflowConflict || assigneesLoading || !!assigneesError">保存跟进</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="visitDialogVisible" title="勘场安排" width="560px" class="management-dialog" :close-on-click-modal="!visitSaving" :close-on-press-escape="!visitSaving" :show-close="!visitSaving">
      <div v-if="visitLead" class="inquiry-dialog-summary">
        <strong>{{ visitLead.name }} · {{ visitLead.contact }}</strong>
        <span>{{ activityLabels[visitLead.activityType] || visitLead.activityType || '类型待沟通' }} · {{ visitLead.serviceNeeds }}</span>
        <span v-if="visitLead.serviceLabel">所选服务：{{ visitLead.serviceLabel }}</span>
        <span v-for="(reference, index) in inquiryReferences(visitLead)" :key="`${reference.id}-${index}`" class="inquiry-source">参考作品：{{ reference.title }}</span>
        <span v-if="visitLead.sourceCategoryName" class="inquiry-source">作品分类：{{ visitLead.sourceCategoryName }}</span>
        <span>{{ visitRequestLabel(visitLead.siteVisitRequired) }} · 期望日期 {{ visitLead.preferredVisitDate || '待沟通' }}</span>
      </div>
      <form id="site-visit-form" class="dialog-form" @submit.prevent="saveVisit">
        <label>
          勘场状态
          <el-select v-model="visitForm.status" :disabled="visitSaving">
            <el-option v-for="item in options.siteVisitStatuses.filter((item) => item.value !== 'NOT_REQUESTED')" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </label>
        <label>
          勘场时间（北京时间）{{ visitDetailsRequired ? ' *' : '' }}
          <el-date-picker v-model="visitForm.scheduledAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" format="YYYY-MM-DD HH:mm" placeholder="与客户确认后填写" :disabled="visitSaving" />
        </label>
        <label>
          勘场地址{{ visitDetailsRequired ? ' *' : '' }}
          <el-input v-model="visitForm.address" maxlength="300" :disabled="visitSaving" />
        </label>
        <label>
          勘场执行人{{ visitDetailsRequired ? ' *' : '' }}
          <el-input v-model="visitForm.assignee" maxlength="100" placeholder="实际负责勘场的人员姓名" :disabled="visitSaving" />
        </label>
        <label>
          勘场记录 / 取消原因
          <el-input v-model="visitForm.note" type="textarea" :rows="4" maxlength="2000" show-word-limit :disabled="visitSaving" />
        </label>
      </form>
      <template #footer>
        <el-button :disabled="visitSaving" @click="visitDialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="site-visit-form" :loading="visitSaving">保存勘场</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.workflow-hint { margin: 0; color: #6c746e; line-height: 1.7; font-size: 13px; }
.inquiry-overdue { color: #a04732 !important; }
.inquiry-toggle { display: inline-flex; align-items: center; gap: 6px; min-height: 44px; }
.inquiry-toggle input { width: 16px; height: 16px; }
.inquiry-task-filter, .inquiry-entry-message {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  margin-bottom: 16px;
  font-size: 13px;
  overflow-wrap: anywhere;
}
.inquiry-task-filter select {
  min-height: 44px;
  max-width: 100%;
  padding: 0 12px;
  border: 1px solid #d9e0d7;
  border-radius: 8px;
  background: white;
  color: inherit;
  font: inherit;
}
.inquiry-task-filter button, .inquiry-entry-message button {
  min-height: 44px;
  border: 0;
  background: transparent;
  color: #315b49;
  text-decoration: underline;
  text-underline-offset: 4px;
  cursor: pointer;
}
.inquiry-task-filter :focus-visible, .inquiry-entry-message button:focus-visible {
  outline: 2px solid #315b49;
  outline-offset: 3px;
}
.inquiry-source {
  min-width: 0;
  max-width: 100%;
  white-space: normal;
  overflow-wrap: anywhere;
}
</style>
