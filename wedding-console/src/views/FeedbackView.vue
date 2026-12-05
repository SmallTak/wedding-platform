<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Check,
  MessageSquareReply,
  Pencil,
  Plus,
  RefreshCw,
  Star,
  Trash2,
  Undo2,
  Upload,
  X,
} from '@lucide/vue'
import { feedbackApi } from '../api/operations'
import { useAuthStore } from '../stores/auth'
import { apiErrorMessage, formatDateTime, statusTone } from '../utils/content'

const auth = useAuthStore()
const isAdmin = computed(() => auth.user?.accountType === 'ADMIN')
const loading = ref(true)
const saving = ref(false)
const feedback = ref([])
const options = reactive({ collections: [], creators: [] })
const page = ref(0)
const pageSize = ref(20)
const totalPages = ref(0)
const totalElements = ref(0)
const filters = reactive({
  reviewStatus: '',
  publishStatus: '',
  collectionId: null,
  keyword: '',
  dateRange: [],
})
const dialogVisible = ref(false)
const replyDialogVisible = ref(false)
const editingId = ref(null)
const replyingFeedback = ref(null)
const form = reactive({
  version: null,
  collectionId: null,
  creatorUserId: null,
  customerDisplayName: '',
  rating: 5,
  content: '',
})
const replyForm = reactive({
  version: null,
  content: '',
})

const reviewLabels = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}
const publishLabels = {
  UNPUBLISHED: '未公开',
  PUBLISHED: '已公开',
  OFFLINE: '已下架',
}
const selectedCollection = computed(() =>
  options.collections.find((collection) => collection.id === form.collectionId),
)
const availableCreators = computed(() => {
  const creatorIds = selectedCollection.value?.creatorUserIds || []
  return options.creators.filter((creator) => creatorIds.includes(creator.id))
})

watch(
  () => form.collectionId,
  () => {
    if (!isAdmin.value) {
      form.creatorUserId = auth.user?.id || null
      return
    }
    if (!availableCreators.value.some((creator) => creator.id === form.creatorUserId)) {
      form.creatorUserId = availableCreators.value[0]?.id || null
    }
  },
)

onMounted(async () => {
  await Promise.all([loadOptions(), loadFeedback()])
})

/**
 * 加载评价表单选项（可选作品集与创作者）。
 * @returns {Promise<void>}
 */
async function loadOptions() {
  try {
    const { data } = await feedbackApi.options()
    options.collections = data.collections || []
    options.creators = data.creators || []
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '评价选项加载失败'))
  }
}

/**
 * 按筛选（审核/发布状态、作品集、关键词、日期区间）分页加载客户评价。
 * @returns {Promise<void>}
 */
async function loadFeedback() {
  loading.value = true
  try {
    const { data } = await feedbackApi.list({
      page: page.value,
      size: pageSize.value,
      reviewStatus: filters.reviewStatus || undefined,
      publishStatus: filters.publishStatus || undefined,
      collectionId: filters.collectionId || undefined,
      keyword: filters.keyword.trim() || undefined,
      createdFrom: dayStartIso(filters.dateRange?.[0]),
      createdTo: dayAfterIso(filters.dateRange?.[1]),
    })
    feedback.value = data.content
    totalPages.value = data.totalPages
    totalElements.value = data.totalElements
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '客户评价加载失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 把筛选日期转成当天零点的 ISO 时间（查询下界），空值返回 undefined。
 * @param {string} value 日期字符串（YYYY-MM-DD）
 * @returns {string|undefined} ISO 时间或 undefined
 */
function dayStartIso(value) {
  if (!value) return undefined
  const [year, month, day] = value.split('-').map(Number)
  return new Date(year, month - 1, day).toISOString()
}

/**
 * 把筛选日期转成次日零点的 ISO 时间（查询上界，含当天），空值返回 undefined。
 * @param {string} value 日期字符串（YYYY-MM-DD）
 * @returns {string|undefined} ISO 时间或 undefined
 */
function dayAfterIso(value) {
  if (!value) return undefined
  const [year, month, day] = value.split('-').map(Number)
  return new Date(year, month - 1, day + 1).toISOString()
}

/**
 * 把评价表单重置为新建状态：默认选第一个作品集及其首位创作者（创作者账号固定选自己）。
 */
function resetForm() {
  const firstCollection = options.collections[0] || null
  const firstCreatorId = firstCollection
    ? options.creators.find((creator) => (firstCollection.creatorUserIds || []).includes(creator.id))?.id || null
    : null
  Object.assign(form, {
    version: null,
    collectionId: firstCollection?.id || null,
    creatorUserId: isAdmin.value ? firstCreatorId : auth.user?.id || null,
    customerDisplayName: '',
    rating: 5,
    content: '',
  })
}

/**
 * 打开代提交评价弹窗（选项未加载时先补加载）。
 * @returns {Promise<void>}
 */
async function openCreateDialog() {
  editingId.value = null
  if (!options.collections.length) await loadOptions()
  resetForm()
  dialogVisible.value = true
}

/**
 * 打开编辑评价弹窗并回填评价内容。
 * @param {Object} item 待编辑评价
 */
function openEditDialog(item) {
  editingId.value = item.id
  Object.assign(form, {
    version: item.version,
    collectionId: item.collection?.id || null,
    creatorUserId: item.creator?.id || null,
    customerDisplayName: item.customerDisplayName,
    rating: item.rating,
    content: item.content,
  })
  dialogVisible.value = true
}

/**
 * 保存评价（新建代提交或编辑后重新送审）：作品集、创作者、称呼、内容必填校验后提交。
 * @returns {Promise<void>}
 */
async function saveFeedback() {
  if (!form.collectionId) {
    ElMessage.warning('请选择作品集')
    return
  }
  if (!availableCreators.value.length) {
    ElMessage.warning('该作品集暂无创作者，请先在作品集管理中为该作品集添加创作者，再代提交评价')
    return
  }
  if (!form.customerDisplayName.trim()) {
    ElMessage.warning('请填写客户称呼')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请填写评价内容')
    return
  }
  saving.value = true
  const payload = {
    collectionId: form.collectionId,
    creatorUserId: form.creatorUserId,
    customerDisplayName: form.customerDisplayName.trim(),
    rating: form.rating,
    content: form.content.trim(),
  }
  if (editingId.value) payload.version = form.version
  try {
    if (editingId.value) await feedbackApi.update(editingId.value, payload)
    else await feedbackApi.create(payload)
    dialogVisible.value = false
    ElMessage.success(editingId.value ? '评价已更新并重新提交审核' : '评价已提交审核')
    await loadFeedback()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '评价保存失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 通过评价并公开到官网，成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function approve(item) {
  try {
    await feedbackApi.approve(item.id, item.version)
    ElMessage.success('评价已通过并公开')
    await loadFeedback()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '评价审核失败'))
  }
}

/**
 * 弹窗收集驳回原因后驳回评价，成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function reject(item) {
  try {
    const { value } = await ElMessageBox.prompt('填写驳回原因', '驳回客户评价', {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (input) => Boolean(input?.trim()) || '请输入驳回原因',
    })
    await feedbackApi.reject(item.id, { version: item.version, reason: value.trim() })
    ElMessage.success('评价已驳回')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '评价驳回失败'))
  }
}

/**
 * 弹窗收集下架原因后下架已公开评价，成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function offline(item) {
  try {
    const { value } = await ElMessageBox.prompt('填写下架原因', '下架客户评价', {
      confirmButtonText: '确认下架',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (input) => Boolean(input?.trim()) || '请输入下架原因',
    })
    await feedbackApi.offline(item.id, { version: item.version, reason: value.trim() })
    ElMessage.success('评价已下架')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '评价下架失败'))
  }
}

/**
 * 确认后重新公开已下架评价（官网首页与评价页再次展示），成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function republish(item) {
  try {
    await ElMessageBox.confirm(
      '重新公开后，官网首页和评价页会再次显示这条评价。',
      '重新公开评价',
      { confirmButtonText: '重新公开', cancelButtonText: '取消' },
    )
    await feedbackApi.republish(item.id, item.version)
    ElMessage.success('评价已重新公开')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '评价重新公开失败'))
  }
}

/**
 * 确认后撤回评价（从列表移除且不在官网公开），成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function withdraw(item) {
  try {
    await ElMessageBox.confirm(
      '撤回后该评价将从列表移除，且不会在官网公开。',
      '撤回客户评价',
      {
        confirmButtonText: '确认撤回',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    await feedbackApi.withdraw(item.id, item.version)
    ElMessage.success('评价已撤回')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '评价撤回失败'))
  }
}

/**
 * 确认后管理员删除评价（不可恢复），成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function deleteFeedback(item) {
  try {
    await ElMessageBox.confirm(
      `删除后「${item.customerDisplayName}」的这条评价将从列表移除，官网也不会再显示。此操作不可恢复，确认删除吗？`,
      '删除客户评价',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    await feedbackApi.remove(item.id, item.version)
    ElMessage.success('评价已删除')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '评价删除失败'))
  }
}

/**
 * 打开公开回复弹窗并回填已有回复内容与版本号。
 * @param {Object} item 目标评价
 */
function openReplyDialog(item) {
  replyingFeedback.value = item
  Object.assign(replyForm, {
    version: item.reply?.version ?? null,
    content: item.reply?.content || '',
  })
  replyDialogVisible.value = true
}

/**
 * 提交公开回复（内容必填），提交后进入待审核，成功后刷新列表。
 * @returns {Promise<void>}
 */
async function saveReply() {
  if (!replyForm.content.trim()) {
    ElMessage.warning('请输入公开回复')
    return
  }
  saving.value = true
  try {
    await feedbackApi.reply(replyingFeedback.value.id, {
      version: replyForm.version,
      content: replyForm.content.trim(),
    })
    replyDialogVisible.value = false
    ElMessage.success('回复已提交审核')
    await loadFeedback()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '回复提交失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 通过评价的公开回复并展示，成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function approveReply(item) {
  try {
    await feedbackApi.approveReply(item.id, item.reply.version)
    ElMessage.success('回复已通过并公开')
    await loadFeedback()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '回复审核失败'))
  }
}

/**
 * 弹窗收集驳回原因后驳回公开回复，成功后刷新列表。
 * @param {Object} item 目标评价
 * @returns {Promise<void>}
 */
async function rejectReply(item) {
  try {
    const { value } = await ElMessageBox.prompt('填写驳回原因', '驳回公开回复', {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (input) => Boolean(input?.trim()) || '请输入驳回原因',
    })
    await feedbackApi.rejectReply(item.id, {
      version: item.reply.version,
      reason: value.trim(),
    })
    ElMessage.success('回复已驳回')
    await loadFeedback()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(apiErrorMessage(error, '回复驳回失败'))
  }
}

/**
 * 按当前筛选重新加载评价列表（回到第一页）。
 */
function runFilter() {
  page.value = 0
  loadFeedback()
}

/**
 * 切换评价分页并重新加载。
 * @param {number} nextPage 目标页码（0 起）
 */
function changePage(nextPage) {
  page.value = nextPage
  loadFeedback()
}

/**
 * 切换每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onSizeChange(next) {
  pageSize.value = next
  page.value = 0
  loadFeedback()
}

/**
 * 判断评价能否编辑/撤回：管理员或原提交人，且未公开且处于待审核/已驳回。
 * @param {Object} item 评价对象
 * @returns {boolean} 是否可编辑
 */
function canEdit(item) {
  const canChange = isAdmin.value || item.submittedBy === auth.user?.id
  return canChange
    && item.publishStatus === 'UNPUBLISHED'
    && ['PENDING', 'REJECTED'].includes(item.reviewStatus)
}

/**
 * 判断能否回复评价：仅管理员且评价已公开。
 * @param {Object} item 评价对象
 * @returns {boolean} 是否可回复
 */
function canReply(item) {
  return isAdmin.value && item.publishStatus === 'PUBLISHED'
}
/**
 * 组装评价行操作（通过/编辑/回复/下架/驳回/撤回/删除等），按角色与状态显隐。
 * @param {Object} item 评价对象
 * @returns {Array} 行操作配置数组
 */
function feedbackActions(item) {
  return [
    { key: 'approve', label: '通过评价', shortLabel: '通过', icon: Check, primary: true, visible: isAdmin.value && item.reviewStatus === 'PENDING', onClick: () => approve(item) },
    { key: 'edit', label: '编辑评价', shortLabel: '编辑', icon: Pencil, primary: true, visible: canEdit(item), onClick: () => openEditDialog(item) },
    { key: 'reply', label: item.reply ? '修改公开回复' : '提交公开回复', shortLabel: '回复', icon: MessageSquareReply, primary: true, visible: canReply(item), onClick: () => openReplyDialog(item) },
    { key: 'approve-reply', label: '通过回复', icon: Check, primary: true, visible: isAdmin.value && item.reply?.reviewStatus === 'PENDING', onClick: () => approveReply(item) },
    { key: 'republish', label: '重新公开', shortLabel: '重新公开', icon: Upload, primary: true, visible: isAdmin.value && item.publishStatus === 'OFFLINE' && item.reviewStatus === 'APPROVED', onClick: () => republish(item) },
    { key: 'offline', label: '下架评价', icon: Undo2, danger: true, visible: isAdmin.value && item.publishStatus === 'PUBLISHED', onClick: () => offline(item) },
    { key: 'reject', label: '驳回评价', icon: X, danger: true, visible: isAdmin.value && item.reviewStatus === 'PENDING', onClick: () => reject(item) },
    { key: 'reject-reply', label: '驳回回复', icon: X, danger: true, visible: isAdmin.value && item.reply?.reviewStatus === 'PENDING', onClick: () => rejectReply(item) },
    { key: 'withdraw', label: '撤回评价', icon: Trash2, danger: true, visible: canEdit(item), onClick: () => withdraw(item) },
    { key: 'delete', label: '删除评价', icon: Trash2, danger: true, visible: isAdmin.value, onClick: () => deleteFeedback(item) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">


    <section class="dashboard-section management-panel">
      <div class="management-toolbar operations-toolbar">
        <TableSearch
          v-model="filters.keyword"
          placeholder="搜索客户称呼或评价内容"
          aria-label="搜索客户评价"
          @enter="runFilter"
          @clear="runFilter"
        />
        <el-date-picker
          v-model="filters.dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
          @change="runFilter"
        />
        <el-select v-model="filters.collectionId" clearable filterable placeholder="全部作品集" @change="runFilter">
          <el-option
            v-for="collection in options.collections"
            :key="collection.id"
            :label="collection.title"
            :value="collection.id"
          />
        </el-select>
        <el-select v-model="filters.reviewStatus" placeholder="全部审核状态" @change="runFilter">
          <el-option label="全部审核状态" value="" />
          <el-option label="待审核" value="PENDING" />
          <el-option label="已通过" value="APPROVED" />
          <el-option label="已驳回" value="REJECTED" />
        </el-select>
        <el-select v-model="filters.publishStatus" placeholder="全部公开状态" @change="runFilter">
          <el-option label="全部公开状态" value="" />
          <el-option label="未公开" value="UNPUBLISHED" />
          <el-option label="已公开" value="PUBLISHED" />
          <el-option label="已下架" value="OFFLINE" />
        </el-select>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" title="刷新" @click="loadFeedback">
            <RefreshCw :size="17" />
          </button>
          <button class="primary-command compact-command" type="button" @click="openCreateDialog">
            <Plus :size="17" />代提交评价
          </button>
        </div>
      </div>

      <div class="management-table feedback-management-table" role="table" aria-label="客户评价">
        <div class="management-row management-table-head" role="row">
          <span>评价</span><span>作品集与创作者</span><span>星级</span><span>审核</span><span>公开</span><span>回复</span><span>操作</span>
        </div>
        <article v-for="item in feedback" :key="item.id" class="management-row" role="row">
          <div class="feedback-copy primary-cell" data-label="评价">
            <strong>{{ item.customerDisplayName }}</strong>
            <p>{{ item.content }}</p>
            <small>{{ formatDateTime(item.createdAt) }}</small>
            <small v-if="item.rejectionReason" class="negative-text">驳回：{{ item.rejectionReason }}</small>
            <small v-if="item.offlineReason" class="negative-text">下架：{{ item.offlineReason }}</small>
          </div>
          <div class="feedback-target" data-label="作品集与创作者">
            <strong>{{ item.collection?.title || '作品集已不可用' }}</strong>
            <span>{{ item.creator?.displayName || '创作者已不可用' }}</span>
          </div>
          <div class="feedback-rating" data-label="星级" :aria-label="`${item.rating} 星`">
            <Star v-for="index in 5" :key="index" :size="14" :class="{ filled: index <= item.rating }" />
          </div>
          <span data-label="审核" :class="['state-chip', statusTone(item.reviewStatus)]">
            {{ reviewLabels[item.reviewStatus] }}
          </span>
          <span data-label="公开" :class="['state-chip', statusTone(item.publishStatus)]">
            {{ publishLabels[item.publishStatus] }}
          </span>
          <div class="feedback-reply" data-label="回复">
            <template v-if="item.reply">
              <span :class="['state-chip', statusTone(item.reply.reviewStatus)]">
                {{ reviewLabels[item.reply.reviewStatus] }}
              </span>
              <small>{{ item.reply.content }}</small>
              <small v-if="item.reply.rejectionReason" class="negative-text">
                驳回：{{ item.reply.rejectionReason }}
              </small>
            </template>
            <span v-else>尚未回复</span>
          </div>
          <RowActions
            :label="`${item.customerDisplayName}的评价`"
            :actions="feedbackActions(item)"
          />
        </article>
        <EmptyState v-if="!loading && feedback.length === 0" text="暂无符合条件的客户评价" />
      </div>

      <el-pagination
        v-if="totalElements > 0"
        class="management-pagination"
        background
        layout="total, sizes, prev, pager, next"
        :pager-count="5"
        :page-sizes="[10, 20, 50]"
        :current-page="page + 1"
        :page-size="pageSize"
        :total="totalElements"
        @current-change="(next) => changePage(next - 1)"
        @size-change="onSizeChange"
      />
    </section>

    <el-drawer v-model="dialogVisible" :title="editingId ? '编辑客户评价' : '代提交客户评价'" size="min(620px, 94vw)" class="form-drawer">
      <form id="feedback-form" class="dialog-form" @submit.prevent="saveFeedback">
        <label>
          作品集 *
          <el-select v-model="form.collectionId" filterable placeholder="选择作品集" no-data-text="暂无作品集">
            <el-option
              v-for="collection in options.collections"
              :key="collection.id"
              :label="collection.title"
              :value="collection.id"
            />
          </el-select>
        </label>
        <label>
          被评价创作者
          <el-select v-model="form.creatorUserId" :disabled="!isAdmin" placeholder="选择作品集创作者" no-data-text="该作品集暂无创作者">
            <el-option
              v-for="creator in availableCreators"
              :key="creator.id"
              :label="creator.displayName"
              :value="creator.id"
            />
          </el-select>
          <small v-if="availableCreators.length" style="color: #909399">已自动带出作品集创作者，可改选</small>
          <small v-else style="color: #b56a5d">该作品集暂无创作者，请先在作品集管理中添加创作者</small>
        </label>
        <label>
          客户称呼 *
          <el-input v-model="form.customerDisplayName" :disabled="Boolean(editingId)" maxlength="100" show-word-limit placeholder="例如：林女士" />
        </label>
        <label>
          星级
          <el-rate v-model="form.rating" :disabled="Boolean(editingId)" />
        </label>
        <label>
          评价内容 *
          <el-input v-model="form.content" :disabled="Boolean(editingId)" type="textarea" :rows="6" maxlength="2000" show-word-limit />
          <small v-if="editingId" style="color: #909399">客户称呼、星级和评价内容为客户原话，不可修改；保存后将重新提交审核。</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="feedback-form" :loading="saving" :disabled="!availableCreators.length">提交审核</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="replyDialogVisible" title="公开回复" size="min(560px, 94vw)" class="form-drawer">
      <form id="feedback-reply-form" class="dialog-form" @submit.prevent="saveReply">
        <label>
          回复内容
          <el-input v-model="replyForm.content" type="textarea" :rows="6" maxlength="2000" show-word-limit />
        </label>
      </form>
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="feedback-reply-form" :loading="saving">提交审核</el-button>
      </template>
    </el-drawer>
  </main>
</template>
