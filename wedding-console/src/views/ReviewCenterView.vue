<script setup>
import EmptyState from '../components/EmptyState.vue'
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Check,
  Eye,
  Images,
  RefreshCw,
  Rocket,
  Search,
  Undo2,
  X,
} from '@lucide/vue'
import { reviewApi } from '../api/content'
import PublicationDialog from '../components/PublicationDialog.vue'
import {
  apiErrorMessage,
  formatDateTime,
  publishStatusLabels,
  reviewItemStatusLabels,
  reviewStatusLabels,
  reviewTaskStatusLabels,
  statusTone,
} from '../utils/content'

const loading = ref(false)
const detailLoading = ref(false)
const mutating = ref(false)
const queue = ref([])

const previewBatch = ref(0)
function coverStatus(item) {
  const available = item.coverThumbnailUrl && !item.previewFailed
  if (item.coverPhotoId === undefined) return available ? '有缩略图' : '暂无预览'
  if (item.coverPhotoId === null) return '未设置'
  return '已设置'
}
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const detailVisible = ref(false)
const publicationDialogVisible = ref(false)
const detail = ref(null)
const selectedFieldIds = ref([])
const selectedPhotoIds = ref([])
const DEFAULT_REVIEW_STATUS = 'PENDING'

const filters = reactive({
  keyword: '',
  reviewStatus: DEFAULT_REVIEW_STATUS,
  publishStatus: null,
})

const currentTarget = computed(() => detail.value?.collection)
const currentHistory = computed(() => detail.value?.reviewHistory)
const fieldItems = computed(() => currentHistory.value?.currentItems.filter(
  (item) => item.itemType === 'FIELD',
) || [])
const pendingFields = computed(() => fieldItems.value.filter((item) => item.status === 'PENDING'))
const selectedFieldCount = computed(() => selectedFieldIds.value.filter(
  (id) => pendingFields.value.some((item) => item.id === id),
).length)
const pendingPhotos = computed(() => detail.value?.photoBatch?.photos?.filter((photo) => photo.reviewStatus === 'PENDING') || [])
const selectedPhotoCount = computed(() => selectedPhotoIds.value.filter(
  (id) => pendingPhotos.value.some((photo) => photo.id === id),
).length)
const photosFullyApproved = computed(() => detail.value?.photoBatch?.photos?.every((photo) => photo.reviewStatus === 'APPROVED') ?? false)
const emptyQueueMessage = computed(() => (
  filters.reviewStatus === DEFAULT_REVIEW_STATUS
    && !filters.keyword.trim()
    && !filters.publishStatus
    ? '暂无待审核内容'
    : '暂无符合条件的审核内容'
))
const canPublishTarget = computed(() => (
  currentTarget.value?.publishStatus === 'READY'
    || (
      currentTarget.value?.publishStatus === 'OFFLINE'
      && currentTarget.value?.reviewStatus === 'APPROVED'
    )
))

onMounted(loadQueue)


/**
 * 按关键词/审核状态/发布状态分页加载审核队列。
 * @returns {Promise<void>}
 */
async function loadQueue() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      size: size.value,
      keyword: filters.keyword.trim() || undefined,
      reviewStatus: filters.reviewStatus || undefined,
      publishStatus: filters.publishStatus || undefined,
    }
    const { data } = await reviewApi.list(params)
    previewBatch.value++
    queue.value = data.content
    totalElements.value = data.totalElements
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '审核队列加载失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 按当前筛选重新搜索审核队列（回到第一页）。
 */
function runSearch() {
  page.value = 0
  loadQueue()
}

/**
 * 重置筛选为默认（待审核）并重新加载队列。
 */
function resetFilters() {
  Object.assign(filters, {
    keyword: '',
    reviewStatus: DEFAULT_REVIEW_STATUS,
    publishStatus: null,
  })
  page.value = 0
  loadQueue()
}

/**
 * 切换审核队列分页（页码转 0 起后加载）。
 * @param {number} value 目标页码（1 起）
 */
function changePage(value) {
  page.value = value - 1
  loadQueue()
}

/**
 * 打开审核详情抽屉并拉取该作品集的审核详情（清空已有勾选）。
 * @param {Object} item 队列中的作品集
 * @returns {Promise<void>}
 */
async function openDetail(item) {
  detailVisible.value = true
  detailLoading.value = true
  selectedFieldIds.value = []
  selectedPhotoIds.value = []
  try {
    const { data } = await reviewApi.get(item.id)
    detail.value = data
  } catch (error) {
    detailVisible.value = false
    ElMessage.error(apiErrorMessage(error, '审核详情加载失败'))
  } finally {
    detailLoading.value = false
  }
}

/**
 * 把接口返回的审核详情应用到页面并清空字段/图片勾选。
 * @param {Object} data 审核详情
 */
function applyDetail(data) {
  detail.value = data
  selectedFieldIds.value = []
  selectedPhotoIds.value = []
}

/**
 * 全选/取消全选待审核字段（已全选时清空，否则选中全部待审字段）。
 */
function togglePendingFields() {
  selectedFieldIds.value = selectedFieldCount.value === pendingFields.value.length
    ? []
    : pendingFields.value.map((item) => item.id)
}

/**
 * 全选/取消全选待审核图片（已全选时清空，否则选中全部待审图片）。
 */
function togglePendingPhotos() {
  selectedPhotoIds.value = selectedPhotoCount.value === pendingPhotos.value.length
    ? []
    : pendingPhotos.value.map((photo) => photo.id)
}

/**
 * 弹窗收集驳回原因（必填），用户取消时返回 null。
 * @param {string} title 弹窗标题
 * @param {string} prompt 弹窗提示文案
 * @returns {Promise<string|null>} 驳回原因或 null
 */
async function askReason(title, prompt) {
  try {
    const result = await ElMessageBox.prompt(prompt, title, {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (value) => Boolean(value?.trim()) || '请输入驳回原因',
    })
    return result.value.trim()
  } catch {
    return null
  }
}

/**
 * 批量审核勾选的字段：驳回先收集原因，成功后刷新详情与队列，失败时重拉详情。
 * @param {string} decision 审核决定 APPROVE/REJECT
 * @returns {Promise<void>}
 */
async function reviewSelectedFields(decision) {
  if (!selectedFieldCount.value || !currentTarget.value) return
  const reason = decision === 'REJECT'
    ? await askReason('驳回字段', '填写所选字段的驳回原因')
    : null
  if (decision === 'REJECT' && !reason) return

  mutating.value = true
  try {
    const payload = {
      version: currentTarget.value.version,
      reviewItemIds: selectedFieldIds.value,
      decision,
      reason,
    }
    const { data } = await reviewApi.reviewFields(currentTarget.value.id, payload)
    applyDetail(data)
    ElMessage.success(decision === 'APPROVE' ? '所选字段已通过' : '所选字段已驳回')
    await loadQueue()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '字段审核失败'))
    await reloadDetail()
  } finally {
    mutating.value = false
  }
}

/**
 * 批量审核勾选的图片：驳回先收集原因，成功后刷新详情与队列，失败时重拉详情。
 * @param {string} decision 审核决定 APPROVE/REJECT
 * @returns {Promise<void>}
 */
async function reviewSelectedPhotos(decision) {
  if (!selectedPhotoCount.value || !detail.value?.collection) return
  const reason = decision === 'REJECT'
    ? await askReason('批量驳回', '填写本批图片的驳回原因')
    : null
  if (decision === 'REJECT' && !reason) return

  mutating.value = true
  try {
    const { data } = await reviewApi.reviewPhotos(detail.value.collection.id, {
      version: detail.value.collection.version,
      photoIds: selectedPhotoIds.value,
      decision,
      reason,
    })
    applyDetail(data)
    ElMessage.success(decision === 'APPROVE' ? '所选图片已通过' : '所选图片已驳回')
    await loadQueue()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '图片审核失败'))
    await reloadDetail()
  } finally {
    mutating.value = false
  }
}

/**
 * 整集通过：通过当前作品集全部剩余待审核字段。
 * @returns {Promise<void>}
 */
async function approveRemainingFields() {
  if (!currentTarget.value) return
  await runTargetMutation(
    () => reviewApi.approve(currentTarget.value.id, currentTarget.value.version),
    '作品集已通过，当前可发布',
    '内容通过失败',
  )
}

/**
 * 整集驳回字段：收集原因后驳回全部剩余待审核字段。
 * @returns {Promise<void>}
 */
async function rejectRemainingFields() {
  if (!currentTarget.value) return
  const reason = await askReason(
    '驳回作品集字段',
    '填写全部剩余待审核字段的驳回原因',
  )
  if (!reason) return
  await runTargetMutation(
    () => reviewApi.reject(currentTarget.value.id, {
      version: currentTarget.value.version,
      reason,
    }),
    '剩余待审核字段已驳回',
    '字段驳回失败',
  )
}

/**
 * 打开发布设置弹窗（实际发布在确认回调中执行）。
 */
function publishTarget() {
  if (!currentTarget.value) return
  publicationDialogVisible.value = true
}

/**
 * 确认发布/重新上架当前作品集：带版本号与可见性设置提交，保留原推荐/置顶/排序。
 * @param {Object} settings 发布弹窗回传的可见性与密码设置
 * @returns {Promise<void>}
 */
async function confirmPublication(settings) {
  if (!currentTarget.value) return
  const republishing = currentTarget.value.publishStatus === 'OFFLINE'
  await runTargetMutation(
    () => reviewApi.publish(currentTarget.value.id, {
      version: currentTarget.value.version,
      ...settings,
      featured: currentTarget.value.featured || false,
      pinned: currentTarget.value.pinned || false,
      sortOrder: currentTarget.value.sortOrder || 0,
    }),
    republishing ? '作品集已重新上架' : '作品集已发布',
    '作品集发布失败',
  )
  if (currentTarget.value?.publishStatus === 'PUBLISHED') {
    publicationDialogVisible.value = false
  }
}

/**
 * 弹窗收集下架原因后下架当前作品集。
 * @returns {Promise<void>}
 */
async function offlineTarget() {
  if (!currentTarget.value) return
  let reason
  try {
    const result = await ElMessageBox.prompt(
      '填写下架原因',
      '下架作品集',
      {
        confirmButtonText: '确认下架',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputValidator: (value) => Boolean(value?.trim()) || '请输入下架原因',
      },
    )
    reason = result.value.trim()
  } catch {
    return
  }
  await runTargetMutation(
    () => reviewApi.offline(currentTarget.value.id, {
      version: currentTarget.value.version,
      reason,
    }),
    '作品集已下架',
    '作品集下架失败',
  )
}

/**
 * 统一执行整集变更（通过/驳回/发布/下架）：成功刷新详情与队列，失败重拉详情保持一致。
 * @param {Function} request 发起请求的函数，返回接口 Promise
 * @param {string} successMessage 成功提示文案
 * @param {string} fallback 失败兜底提示文案
 * @returns {Promise<void>}
 */
async function runTargetMutation(request, successMessage, fallback) {
  mutating.value = true
  try {
    const { data } = await request()
    applyDetail(data)
    ElMessage.success(successMessage)
    await loadQueue()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, fallback))
    await reloadDetail()
  } finally {
    mutating.value = false
  }
}

/**
 * 重新拉取当前作品集审核详情（变更失败后对齐服务端状态），拉取失败则关抽屉。
 * @returns {Promise<void>}
 */
async function reloadDetail() {
  if (!currentTarget.value) return
  try {
    const { data } = await reviewApi.get(currentTarget.value.id)
    applyDetail(data)
  } catch {
    detailVisible.value = false
  }
}

/**
 * 判断队列项能否发布：可发布状态，或已下架且审核已通过（可重新上架）。
 * @param {Object} item 作品集对象
 * @returns {boolean} 是否可发布
 */
function canPublish(item) {
  return item.publishStatus === 'READY'
    || (item.publishStatus === 'OFFLINE' && item.reviewStatus === 'APPROVED')
}
</script>

<template>
  <main class="dashboard-content review-center-content" v-loading="loading">


    <section class="dashboard-section management-panel">
      <form class="management-toolbar review-toolbar" role="search" @submit.prevent="runSearch">
        <TableSearch v-model="filters.keyword" placeholder="搜索作品集" aria-label="搜索审核作品集" @clear="runSearch" />
        <el-select v-model="filters.reviewStatus" clearable placeholder="全部审核状态" aria-label="审核状态" @change="runSearch">
          <el-option label="待审核" value="PENDING" />
          <el-option label="部分驳回" value="PARTIALLY_REJECTED" />
          <el-option label="已通过" value="APPROVED" />
          <el-option label="草稿" value="DRAFT" />
        </el-select>
        <el-select v-model="filters.publishStatus" clearable placeholder="全部发布状态" aria-label="发布状态" @change="runSearch">
          <el-option label="未发布" value="UNPUBLISHED" />
          <el-option label="可发布" value="READY" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已下架" value="OFFLINE" />
        </el-select>
        <div class="toolbar-commands">
          <button class="primary-command compact-command" type="submit"><Search :size="16" />查询</button>
          <button class="icon-command" type="button" aria-label="重置筛选" title="重置筛选" @click="resetFilters">
            <RefreshCw :size="17" />
          </button>
        </div>
      </form>

      <div class="management-table review-management-table" role="table" aria-label="内容审核队列">
        <div class="management-row management-table-head" role="row">
          <span>作品 / 编号</span>
          <span>封面状态</span>
          <span>字段状态</span>
          <span>待审 / 总数</span>
          <span>提交时间</span>
          <span>审核</span>
          <span>发布</span>
          <span>操作</span>
        </div>
        <article v-for="item in queue" :key="item.id" class="management-row" role="row">
          <div class="primary-cell review-title-cell" data-label="作品集">
            <el-image v-if="item.coverPhotoId !== null && item.coverThumbnailUrl" :key="previewBatch" class="review-cover"
              @error="item.previewFailed = true" @load="item.previewFailed = false" fit="cover" loading="lazy"
              :src="item.coverThumbnailUrl" :alt="item.title" preview-teleported
              :preview-src-list="[item.coverPreviewUrl || item.coverThumbnailUrl]">
              <template #error>加载失败</template>
            </el-image>
            <span v-else class="collection-cover-placeholder">暂无图</span>
            <div>
              <strong :title="item.title">{{ item.title }}</strong>
              <small>#{{ item.id }}　{{ item.categoryName }}</small>
            </div>
          </div>
          <span data-label="封面状态" :class="{ attention: item.coverPhotoId === null || item.previewFailed || !item.coverThumbnailUrl }">
            {{ coverStatus(item) }}
            <small v-if="item.coverPhotoId != null && (item.previewFailed || !item.coverThumbnailUrl)" class="preview-warning">预览不可用</small>
          </span>
          <div class="review-photo-counts" data-label="字段状态">
            <span>{{ item.pendingFields }} 待审</span>
            <small>{{ item.rejectedFields }} 驳回 · {{ item.approvedFields }} 通过</small>
          </div>
          <div class="review-photo-counts" data-label="待审 / 总数">
            <span><strong :class="{ attention: item.pendingPhotos > 0 }">待审 {{ item.pendingPhotos }}</strong> / {{ item.totalPhotos }}</span>
            <small>{{ item.rejectedPhotos }} 驳回 · {{ item.approvedPhotos }} 通过</small>
          </div>
          <span data-label="提交时间">{{ formatDateTime(item.submittedAt || item.updatedAt) }}</span>
          <span data-label="审核" :class="['state-chip', statusTone(item.reviewStatus)]">
            {{ reviewStatusLabels[item.reviewStatus] || item.reviewStatus }}
          </span>
          <span data-label="发布" :class="['state-chip', statusTone(item.publishStatus)]">
            {{ publishStatusLabels[item.publishStatus] || item.publishStatus }}
          </span>
          <RowActions :label="item.title" :actions="[{ key: 'review', label: '打开审核', shortLabel: '审核', icon: Eye, onClick: () => openDetail(item) }]" />
        </article>
        <EmptyState v-if="!loading && queue.length === 0" :text="emptyQueueMessage" />
      </div>

      <el-pagination
        v-if="totalElements > size"
        class="management-pagination"
        background
        layout="prev, pager, next"
        :pager-count="5"
        :current-page="page + 1"
        :page-size="size"
        :total="totalElements"
        @current-change="changePage"
      />
    </section>

    <el-drawer v-model="detailVisible" size="min(1040px, 94vw)" class="form-drawer review-drawer" destroy-on-close>
      <template #header>
        <div class="review-drawer-heading">
          <div class="review-heading-copy">
            <small>{{ detail?.collection.category?.name }}</small>
            <h2 :title="currentTarget?.title || '审核详情'">{{ currentTarget?.title || '审核详情' }}</h2>
          </div>
          <div v-if="currentTarget" class="photo-heading-states">
            <span :class="['state-chip', statusTone(currentTarget.reviewStatus)]">
              {{ reviewStatusLabels[currentTarget.reviewStatus] }}
            </span>
            <span :class="['state-chip', statusTone(currentTarget.publishStatus)]">
              {{ publishStatusLabels[currentTarget.publishStatus] }}
            </span>
          </div>
        </div>
      </template>

      <div v-loading="detailLoading" class="review-detail">
        <template v-if="currentTarget">
          <section class="review-metadata-band">
            <div><span>字段项</span><strong>{{ fieldItems.length }}</strong></div>
            <div><span>待审核</span><strong>{{ pendingFields.length + pendingPhotos.length }}</strong></div>
            <div><span>内容版本</span><strong>{{ currentTarget.version }}</strong></div>
            <p v-if="currentTarget.rejectionReason">{{ currentTarget.rejectionReason }}</p>
          </section>

          <section class="review-section-heading">
            <div><strong>字段审核</strong><span>当前生效版本</span></div>
            <div>
              <button class="secondary-command" type="button" :disabled="!pendingFields.length" @click="togglePendingFields">
                {{ selectedFieldCount === pendingFields.length && pendingFields.length ? '取消全选' : '全选待审字段' }}
              </button>
              <button class="secondary-command" type="button" :disabled="!selectedFieldCount || mutating" @click="reviewSelectedFields('REJECT')">
                <X :size="16" />驳回字段
              </button>
              <button class="primary-command compact-command" type="button" :disabled="!selectedFieldCount || mutating" @click="reviewSelectedFields('APPROVE')">
                <Check :size="16" />通过字段
              </button>
            </div>
          </section>

          <section class="field-review-list admin-field-review-list">
            <label
              v-for="item in fieldItems"
              :key="item.id"
              :class="['field-review-item', { 'has-field-checkbox': item.status === 'PENDING' }]"
            >
              <input
                v-if="item.status === 'PENDING'"
                v-model="selectedFieldIds"
                type="checkbox"
                :value="item.id"
              />
              <div>
                <strong>{{ item.fieldLabel }}</strong>
                <span>{{ item.displayValue }}</span>
                <small v-if="item.rejectionReason">{{ item.rejectionReason }}</small>
              </div>
              <span :class="['state-chip', statusTone(item.status)]">
                {{ reviewItemStatusLabels[item.status] || item.status }}
              </span>
            </label>
          </section>


          <section v-if="detail.photoBatch" class="review-section-heading">
            <div><strong>图片审核</strong><span>已选 {{ selectedPhotoCount }} 张</span></div>
            <div>
              <button class="secondary-command" type="button" :disabled="!pendingPhotos.length" @click="togglePendingPhotos">
                {{ selectedPhotoCount === pendingPhotos.length && pendingPhotos.length ? '取消全选' : '全选待审图片' }}
              </button>
              <button class="secondary-command" type="button" :disabled="!selectedPhotoCount || mutating" @click="reviewSelectedPhotos('REJECT')">
                <X :size="16" />驳回图片
              </button>
              <button class="primary-command compact-command" type="button" :disabled="!selectedPhotoCount || mutating" @click="reviewSelectedPhotos('APPROVE')">
                <Check :size="16" />通过图片
              </button>
            </div>
          </section>

          <section v-if="detail.photoBatch?.photos.length" class="review-photo-grid">
            <label
              v-for="photo in detail.photoBatch.photos"
              :key="photo.id"
              :class="['review-photo-item', `review-${photo.reviewStatus.toLowerCase()}`]"
            >
              <input
                v-if="photo.reviewStatus === 'PENDING'"
                v-model="selectedPhotoIds"
                type="checkbox"
                :value="photo.id"
              />
              <img loading="lazy" :src="photo.thumbnailUrl" :alt="photo.originalName" />
              <span>{{ reviewStatusLabels[photo.reviewStatus] || photo.reviewStatus }}</span>
              <small v-if="photo.rejectionReason">{{ photo.rejectionReason }}</small>
            </label>
          </section>

          <section v-if="currentHistory?.revisions.length" class="review-history-section">
            <h3>修订记录</h3>
            <el-collapse class="review-revision-list">
              <el-collapse-item
                v-for="revision in currentHistory.revisions"
                :key="revision.id"
                :name="revision.id"
              >
                <template #title>
                  <div class="review-revision-title">
                    <strong>修订 {{ revision.revisionNo }}</strong>
                    <span>{{ formatDateTime(revision.submittedAt) }}</span>
                    <i :class="['state-chip', statusTone(revision.status)]">
                      {{ reviewTaskStatusLabels[revision.status] || revision.status }}
                    </i>
                  </div>
                </template>
                <div class="revision-item-list">
                  <div v-for="item in revision.items" :key="item.id">
                    <span>{{ item.fieldLabel }}</span>
                    <strong>{{ item.displayValue }}</strong>
                    <small>{{ reviewItemStatusLabels[item.status] || item.status }}</small>
                  </div>
                </div>
              </el-collapse-item>
            </el-collapse>
          </section>

          <section class="review-publication-bar">
            <div>
              <strong>作品集处理</strong>
              <span>{{ currentTarget.description || '未填写内容介绍' }}</span>
            </div>
            <div>
              <button
                v-if="currentTarget.publishStatus === 'PUBLISHED'"
                class="secondary-command"
                type="button"
                :disabled="mutating"
                @click="offlineTarget"
              ><Undo2 :size="16" />下架</button>
              <template v-else>
                <button
                  v-if="pendingFields.length"
                  class="secondary-command"
                  type="button"
                  :disabled="mutating"
                  @click="rejectRemainingFields"
                ><X :size="16" />驳回剩余字段</button>
                <button
                  v-if="pendingFields.length"
                  class="secondary-command"
                  type="button"
                  :disabled="!photosFullyApproved || mutating"
                  @click="approveRemainingFields"
                ><Check :size="16" />通过剩余字段</button>
                <button
                  v-if="canPublishTarget"
                  class="primary-command compact-command"
                  type="button"
                  :disabled="mutating"
                  @click="publishTarget"
                ><Rocket :size="16" />{{ currentTarget.publishStatus === 'OFFLINE' ? '重新上架' : '公开发布' }}</button>
              </template>
            </div>
          </section>
        </template>
      </div>
    </el-drawer>

    <PublicationDialog
      v-model="publicationDialogVisible"
      target-label="作品集"
      :action-label="currentTarget?.publishStatus === 'OFFLINE' ? '重新上架' : '发布'"
      :loading="mutating"
      @submit="confirmPublication"
    />
  </main>
</template>


<style scoped>
.review-drawer-heading {
  min-width: 0;
  flex-wrap: wrap;
}
.review-heading-copy {
  min-width: 0;
  flex: 1 1 220px;
}
.review-drawer-heading h2 {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  max-height: 4.2em;
  overflow: hidden;
  overflow-wrap: anywhere;
  line-height: 1.4;
}
.review-drawer-heading small,
.review-metadata-band p {
  overflow-wrap: anywhere;
}
.review-drawer-heading .photo-heading-states {
  flex-wrap: wrap;
  flex-shrink: 0;
}

.review-title-cell .review-cover, .review-title-cell .collection-cover-placeholder {
  width: 58px;
  flex: 0 0 58px;
  height: 48px;
  border-radius: 4px;
  font-size: 12px;
}
.review-title-cell strong { white-space: normal; overflow-wrap: anywhere; }
.preview-warning { display: block; font-size: 12px; line-height: 1.5; }
.review-management-table .attention { color: #a33b30; font-weight: 600; }
</style>
