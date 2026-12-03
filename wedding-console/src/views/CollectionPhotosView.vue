<script setup>
import RowActions from '../components/RowActions.vue'
import { computed, onMounted, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  ArrowLeft,
  ArrowUp,
  Columns2,
  History,
  ImagePlus,
  Images,
  Plus,
  RefreshCw,
  Save,
  Send,
  Star,
  Trash2,
  Upload,
} from '@lucide/vue'
import { collectionApi, photoApi } from '../api/content'
import { usePhotoUploads } from '../composables/usePhotoUploads'
import {
  apiErrorMessage,
  formatDateTime,
  formatFileSize,
  isVersionConflict,
  publishStatusLabels,
  reviewItemStatusLabels,
  reviewStatusLabels,
  reviewTaskStatusLabels,
  statusTone,
} from '../utils/content'

const route = useRoute()
const router = useRouter()
const collectionId = Number(route.params.collectionId)
const loading = ref(false)
const savingOrder = ref(false)
const mutationId = ref(null)
const submitting = ref(false)
const reviewLoading = ref(false)
const collection = ref(null)
const photos = ref([])
const collectionVersion = ref(null)
const coverPhotoId = ref(null)
const orderDirty = ref(false)
const fileInput = ref(null)
const compareBeforeInput = ref(null)
const compareAfterInput = ref(null)
const compareBeforeFile = ref(null)
const compareAfterFile = ref(null)
const compareGroups = ref([])
const savingCompare = ref(false)
const uploadingCompare = ref(false)
const newGroupBeforeId = ref(null)
const newGroupAfterId = ref(null)
const reviewDialogVisible = ref(false)
const reviewDetail = ref(null)
const { uploads, uploading, transferring, syncError, uploadLabel, addFiles, refreshUploads, retry, dismiss } =
  usePhotoUploads(collectionId, loadData)

const publishedLocked = computed(() => collection.value?.publishStatus === 'PUBLISHED')
const previewList = computed(() => photos.value.map((photo) => photo.previewUrl))
const totalSize = computed(() => photos.value.reduce((sum, photo) => sum + photo.fileSize, 0))
const canSubmit = computed(() =>
  !publishedLocked.value
  && !uploading.value
  && !orderDirty.value
  && photos.value.length > 0
  && Boolean(coverPhotoId.value)
  && !['PENDING', 'APPROVED'].includes(collection.value?.reviewStatus),
)
const currentFieldItems = computed(() =>
  reviewDetail.value?.reviewHistory.currentItems.filter((item) => item.itemType === 'FIELD') || [],
)

onMounted(async () => { await loadData(); await refreshUploads() })

onBeforeRouteLeave(async () => {
  if (!transferring.value) return true
  try {
    await ElMessageBox.confirm('离开会中断尚未传完的图片，已上传的图片会继续处理。', '图片仍在上传', {
      confirmButtonText: '离开页面', cancelButtonText: '继续上传', type: 'warning',
    })
    return true
  } catch { return false }
})

async function loadData() {
  loading.value = true
  try {
    const [collectionResponse, photoResponse] = await Promise.all([
      collectionApi.get(collectionId),
      photoApi.list(collectionId),
    ])
    collection.value = collectionResponse.data
    applyBatch(photoResponse.data)
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集图片加载失败'))
  } finally {
    loading.value = false
  }
}

function applyBatch(batch) {
  photos.value = batch.photos
  collectionVersion.value = batch.collectionVersion
  coverPhotoId.value = batch.coverPhotoId
  if (collection.value) {
    collection.value.version = batch.collectionVersion
    collection.value.coverPhotoId = batch.coverPhotoId
  }
  orderDirty.value = false
  syncCompareGroups()
}

function syncCompareGroups() {
  const groups = new Map()
  for (const photo of photos.value) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!groups.has(photo.compareGroup)) groups.set(photo.compareGroup, {})
    groups.get(photo.compareGroup)[photo.compareRole] = photo.id
  }
  compareGroups.value = [...groups.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([, pair]) => ({ beforePhotoId: pair.BEFORE || null, afterPhotoId: pair.AFTER || null }))
    .filter((group) => group.beforePhotoId && group.afterPhotoId)
}

const compareDirty = computed(() => {
  const server = new Map()
  for (const photo of photos.value) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!server.has(photo.compareGroup)) server.set(photo.compareGroup, {})
    server.get(photo.compareGroup)[photo.compareRole] = photo.id
  }
  const serverPairs = [...server.values()]
    .filter((pair) => pair.BEFORE && pair.AFTER)
    .map((pair) => `${pair.BEFORE}:${pair.AFTER}`)
    .sort()
  const localPairs = compareGroups.value.map((group) => `${group.beforePhotoId}:${group.afterPhotoId}`).sort()
  return JSON.stringify(serverPairs) !== JSON.stringify(localPairs)
})

function photoLabel(photo) {
  const index = photos.value.findIndex((item) => item.id === photo.id)
  return `第 ${index + 1} 张 · ${photo.originalName}`
}

function photoById(id) {
  return photos.value.find((photo) => photo.id === id) || null
}

function addCompareGroup() {
  if (!newGroupBeforeId.value || !newGroupAfterId.value) {
    ElMessage.warning('请选择妆前和妆后图片')
    return
  }
  if (newGroupBeforeId.value === newGroupAfterId.value) {
    ElMessage.warning('妆前和妆后不能是同一张图片')
    return
  }
  const used = new Set(compareGroups.value.flatMap((group) => [group.beforePhotoId, group.afterPhotoId]))
  if (used.has(newGroupBeforeId.value) || used.has(newGroupAfterId.value)) {
    ElMessage.warning('所选图片已在其他对比组中')
    return
  }
  compareGroups.value.push({ beforePhotoId: newGroupBeforeId.value, afterPhotoId: newGroupAfterId.value })
  newGroupBeforeId.value = null
  newGroupAfterId.value = null
}

function removeCompareGroup(index) {
  compareGroups.value.splice(index, 1)
}

async function saveCompareGroups() {
  if (publishedLocked.value || savingCompare.value) return
  savingCompare.value = true
  try {
    const { data } = await photoApi.setCompare(collectionId, {
      version: collectionVersion.value,
      groups: compareGroups.value.map((group) => ({
        beforePhotoId: group.beforePhotoId,
        afterPhotoId: group.afterPhotoId,
      })),
    })
    applyBatch(data)
    ElMessage.success('对比图已保存')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '对比图保存失败'))
    if (isVersionConflict(error)) await loadData()
  } finally {
    savingCompare.value = false
  }
}

function pickCompareFile(role, event) {
  const file = event.target.files?.[0] || null
  event.target.value = ''
  if (!file) return
  if (file.size > 50 * 1024 * 1024 || !/\.(jpe?g|png)$/i.test(file.name)) {
    ElMessage.warning('请选择 50 MB 以内的 JPEG 或 PNG 图片')
    return
  }
  if (role === 'before') compareBeforeFile.value = file
  else compareAfterFile.value = file
}

async function uploadComparePair() {
  if (publishedLocked.value || uploadingCompare.value) return
  if (!compareBeforeFile.value || !compareAfterFile.value) {
    ElMessage.warning('请先选择妆前和妆后两张图片')
    return
  }
  uploadingCompare.value = true
  try {
    const beforeIds = new Set(photos.value.map((photo) => photo.id))
    const { data } = await photoApi.upload(collectionId, [compareBeforeFile.value, compareAfterFile.value])
    applyBatch(data)
    const added = data.photos.filter((photo) => !beforeIds.has(photo.id))
    if (added.length !== 2) {
      ElMessage.warning('图片已上传，请在下方手动配对')
      return
    }
    compareGroups.value.push({ beforePhotoId: added[0].id, afterPhotoId: added[1].id })
    compareBeforeFile.value = null
    compareAfterFile.value = null
    await saveCompareGroups()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '对比图上传失败'))
  } finally {
    uploadingCompare.value = false
  }
}

function openFilePicker() {
  if (uploading.value) return
  if (publishedLocked.value) {
    ElMessage.warning('已发布作品集不能继续上传图片')
    return
  }
  if (orderDirty.value) {
    ElMessage.warning('请先保存或放弃当前图片排序')
    return
  }
  fileInput.value?.click()
}

async function handleFileSelection(event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  if (!files.length) return
  if (files.length > 50) {
    ElMessage.warning('单次最多上传 50 张图片')
    return
  }
  if (files.some((file) => file.size > 50 * 1024 * 1024)) {
    ElMessage.warning('单张图片不能超过 50 MB')
    return
  }

  if (files.some(file => !file.size || !/\.(jpe?g|png)$/i.test(file.name))) {
    ElMessage.warning('请选择有效的 JPEG 或 PNG 图片')
    return
  }
  await addFiles(files)
}

function movePhoto(index, offset) {
  const target = index + offset
  if (target < 0 || target >= photos.value.length) return
  const next = [...photos.value]
  const [photo] = next.splice(index, 1)
  next.splice(target, 0, photo)
  photos.value = next
  orderDirty.value = true
}

async function savePhotoOrder() {
  savingOrder.value = true
  try {
    const { data } = await photoApi.reorder(collectionId, {
      version: collectionVersion.value,
      photoIds: photos.value.map((photo) => photo.id),
    })
    applyBatch(data)
    ElMessage.success('图片顺序已保存')
  } catch (error) {
    await handleMutationError(error, '图片排序保存失败')
  } finally {
    savingOrder.value = false
  }
}

async function discardOrder() {
  try {
    const { data } = await photoApi.list(collectionId)
    applyBatch(data)
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '图片顺序重新加载失败'))
  }
}

async function setCover(photo) {
  if (orderDirty.value) {
    ElMessage.warning('请先保存或放弃当前图片排序')
    return
  }
  mutationId.value = photo.id
  try {
    const { data } = await photoApi.setCover(collectionId, {
      version: collectionVersion.value,
      photoId: photo.id,
    })
    applyBatch(data)
    ElMessage.success('作品集封面已更新')
  } catch (error) {
    await handleMutationError(error, '封面设置失败')
  } finally {
    mutationId.value = null
  }
}

async function deletePhoto(photo) {
  if (orderDirty.value) {
    ElMessage.warning('请先保存或放弃当前图片排序')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确定移除“${photo.originalName}”吗？数据库将逻辑删除该图片，物理文件会保留。`,
      '移除作品图片',
      {
        confirmButtonText: '确认移除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
  } catch {
    return
  }

  mutationId.value = photo.id
  try {
    const { data } = await photoApi.delete(collectionId, photo.id, collectionVersion.value)
    applyBatch(data)
    ElMessage.success('图片已从作品集中移除')
  } catch (error) {
    await handleMutationError(error, '图片移除失败')
  } finally {
    mutationId.value = null
  }
}

async function submitForReview() {
  if (!canSubmit.value) return
  submitting.value = true
  try {
    const { data } = await collectionApi.submit(collectionId, collectionVersion.value)
    collection.value = data.collection
    applyBatch(data.photoBatch)
    ElMessage.success('作品集已提交审核')
  } catch (error) {
    await handleMutationError(error, '提交审核失败')
  } finally {
    submitting.value = false
  }
}

async function openReviewDialog() {
  reviewDialogVisible.value = true
  reviewLoading.value = true
  reviewDetail.value = null
  try {
    const { data } = await collectionApi.review(collectionId)
    reviewDetail.value = data
  } catch (error) {
    reviewDialogVisible.value = false
    ElMessage.error(apiErrorMessage(error, '作品集审核记录加载失败'))
  } finally {
    reviewLoading.value = false
  }
}

async function handleMutationError(error, fallback) {
  if (isVersionConflict(error)) {
    await loadData()
  }
  ElMessage.error(apiErrorMessage(error, fallback))
}

function goBack() {
  router.push({ name: 'collections' })
}
function photoActions(photo, index) {
  return [
    { key: 'cover', label: '设为封面', shortLabel: photo.id === coverPhotoId.value ? '已是封面' : '设为封面', icon: Star, primary: true, disabled: photo.id === coverPhotoId.value || publishedLocked.value || uploading.value || mutationId.value === photo.id, onClick: () => setCover(photo) },
    { key: 'up', label: '上移', icon: ArrowUp, disabled: index === 0 || publishedLocked.value || uploading.value, onClick: () => movePhoto(index, -1) },
    { key: 'down', label: '下移', icon: ArrowDown, disabled: index === photos.value.length - 1 || publishedLocked.value || uploading.value, onClick: () => movePhoto(index, 1) },
    { key: 'delete', label: '移除图片', icon: Trash2, danger: true, disabled: publishedLocked.value || uploading.value || mutationId.value === photo.id, onClick: () => deletePhoto(photo) },
  ]
}

</script>

<template>
  <main class="dashboard-content photo-management-content" v-loading="loading">
    <section class="photo-page-heading">
      <button class="icon-command" type="button" aria-label="返回作品集" title="返回作品集" @click="goBack">
        <ArrowLeft :size="18" />
      </button>
      <div>
        <p>{{ collection?.project?.title || '独立作品集' }}</p>
        <h2>{{ collection?.title || '图片管理' }}</h2>
      </div>
      <div v-if="collection" class="photo-heading-states">
        <span :class="['state-chip', statusTone(collection.reviewStatus)]">
          {{ reviewStatusLabels[collection.reviewStatus] || collection.reviewStatus }}
        </span>
        <span :class="['state-chip', statusTone(collection.publishStatus)]">
          {{ publishStatusLabels[collection.publishStatus] || collection.publishStatus }}
        </span>
      </div>
    </section>

    <section class="photo-toolbar-band">
      <div class="photo-stats">
        <div><span>图片</span><strong>{{ photos.length }}</strong></div>
        <div><span>总大小</span><strong>{{ formatFileSize(totalSize) }}</strong></div>
        <div><span>作品集版本</span><strong>{{ collectionVersion ?? '-' }}</strong></div>
      </div>
      <div class="toolbar-commands">
        <button class="secondary-command" type="button" @click="openReviewDialog">
          <History :size="16" />审核记录
        </button>
        <button
          class="secondary-command"
          type="button"
          :disabled="!canSubmit || submitting"
          @click="submitForReview"
        >
          <Send :size="16" />{{ submitting ? '正在提交' : '提交审核' }}
        </button>
        <button
          v-if="orderDirty"
          class="secondary-command"
          type="button"
          :disabled="savingOrder"
          @click="discardOrder"
        >
          <RefreshCw :size="16" />放弃排序
        </button>
        <button
          v-if="orderDirty"
          class="primary-command compact-command"
          type="button"
          :disabled="savingOrder"
          @click="savePhotoOrder"
        >
          <Save :size="16" />保存排序
        </button>
        <button
          class="primary-command compact-command"
          type="button"
          :disabled="uploading || publishedLocked"
          @click="openFilePicker"
        >
          <Upload :size="16" />{{ transferring ? '正在上传' : uploading ? '正在处理图片' : '上传图片' }}
        </button>
        <input
          ref="fileInput"
          class="visually-hidden"
          type="file"
          accept="image/jpeg,image/png"
          multiple
          @change="handleFileSelection"
        />
      </div>
    </section>

    <section v-if="uploads.length || syncError" class="upload-queue" aria-label="图片上传进度" aria-live="polite">
      <div class="upload-queue-heading">
        <strong>图片上传</strong>
        <span>上传完成后自动生成预览图，处理期间可以离开页面。</span>
      </div>
      <p v-if="syncError" class="upload-queue-error">{{ syncError }}</p>
      <article v-for="item in uploads" :key="item.key" class="upload-queue-item">
        <div class="upload-queue-info">
          <strong :title="item.originalName">{{ item.originalName }}</strong>
          <span>{{ formatFileSize(item.fileSize) }} · {{ uploadLabel(item) }}</span>
          <el-progress v-if="item.status === 'UPLOADING'" :percentage="item.progress" :stroke-width="6" />
          <small v-if="item.failureMessage" class="upload-queue-error">{{ item.failureMessage }}</small>
        </div>
        <div class="upload-queue-actions">
          <button v-if="['FAILED', 'TRANSFER_FAILED', 'INTERRUPTED'].includes(item.status)" class="secondary-command"
            type="button" :disabled="item.busy || publishedLocked" @click="retry(item)">
            {{ item.status === 'INTERRUPTED' ? '确认上传' : '重试' }}
          </button>
          <button v-if="['FAILED', 'TRANSFER_FAILED', 'INTERRUPTED', 'SUCCESS', 'EXPIRED'].includes(item.status)"
            class="secondary-command" type="button" :disabled="item.busy" @click="dismiss(item)">
            {{ item.status === 'SUCCESS' ? '收起' : '移除任务' }}
          </button>
        </div>
      </article>
    </section>

    <div v-if="publishedLocked" class="locked-notice">
      当前作品集已发布，图片上传、排序、封面和删除操作已锁定。
    </div>

    <section v-if="photos.length" class="photo-grid" aria-label="作品集图片">
      <article
        v-for="(photo, index) in photos"
        :key="photo.id"
        class="photo-item"
        :class="{ cover: photo.id === coverPhotoId }"
      >
        <div class="photo-preview">
          <el-image
            :src="photo.thumbnailUrl"
            :preview-src-list="previewList"
            :initial-index="index"
            fit="cover"
            preview-teleported
            hide-on-click-modal
          >
            <template #error><Images :size="28" /></template>
          </el-image>
          <span v-if="photo.id === coverPhotoId" class="cover-label"><Star :size="12" fill="currentColor" />封面</span>
          <span v-if="photo.compareGroup" class="compare-label">
            对比组 {{ photo.compareGroup }} · {{ photo.compareRole === 'BEFORE' ? '妆前' : '妆后' }}
          </span>
          <span class="photo-index">{{ index + 1 }}</span>
          <span :class="['photo-review-label', statusTone(photo.reviewStatus)]">
            {{ reviewStatusLabels[photo.reviewStatus] || photo.reviewStatus }}
          </span>
        </div>
        <div class="photo-meta">
          <strong :title="photo.originalName">{{ photo.originalName }}</strong>
          <span>{{ photo.width }} × {{ photo.height }} · {{ formatFileSize(photo.fileSize) }}</span>
          <small>{{ formatDateTime(photo.createdAt) }}</small>
          <small v-if="photo.rejectionReason" class="photo-rejection">{{ photo.rejectionReason }}</small>
        </div>
        <RowActions class="photo-commands" :label="photo.originalName" :actions="photoActions(photo, index)" :note="publishedLocked ? '已发布 · 下架后可修改' : ''" />
      </article>
    </section>

    <section v-if="photos.length" class="compare-section" aria-label="妆前妆后对比图">
      <div class="compare-heading">
        <div>
          <h3><Columns2 :size="17" />妆前妆后对比图</h3>
          <p>成对上传或从已有图片中配对，官网和小程序详情页会显示拖动对比滑杆。已发布时需下架后修改。</p>
        </div>
        <button
          class="primary-command compact-command"
          type="button"
          :disabled="publishedLocked || savingCompare || !compareDirty"
          @click="saveCompareGroups"
        >
          <Save :size="16" />保存对比图
        </button>
      </div>

      <div v-if="compareGroups.length" class="compare-group-list">
        <article v-for="(group, index) in compareGroups" :key="index" class="compare-group">
          <figure>
            <img :src="photoById(group.beforePhotoId)?.thumbnailUrl || photoById(group.beforePhotoId)?.previewUrl" alt="妆前" />
            <figcaption>妆前 · {{ photoById(group.beforePhotoId)?.originalName }}</figcaption>
          </figure>
          <span class="compare-group-arrow">→</span>
          <figure>
            <img :src="photoById(group.afterPhotoId)?.thumbnailUrl || photoById(group.afterPhotoId)?.previewUrl" alt="妆后" />
            <figcaption>妆后 · {{ photoById(group.afterPhotoId)?.originalName }}</figcaption>
          </figure>
          <button
            class="icon-command"
            type="button"
            aria-label="删除对比组"
            title="删除对比组"
            :disabled="publishedLocked"
            @click="removeCompareGroup(index)"
          >
            <Trash2 :size="16" />
          </button>
        </article>
      </div>
      <p v-else class="compare-empty">尚未设置对比组。上传一对妆前/妆后，或从下方选择已有图片配对。</p>

      <div class="compare-controls">
        <div class="compare-control-block">
          <h4>成对上传</h4>
          <div class="compare-upload-row">
            <button class="secondary-command" type="button" :disabled="publishedLocked || uploadingCompare" @click="compareBeforeInput?.click()">
              <Upload :size="15" />妆前图{{ compareBeforeFile ? `：${compareBeforeFile.name}` : '' }}
            </button>
            <button class="secondary-command" type="button" :disabled="publishedLocked || uploadingCompare" @click="compareAfterInput?.click()">
              <Upload :size="15" />妆后图{{ compareAfterFile ? `：${compareAfterFile.name}` : '' }}
            </button>
            <button
              class="primary-command compact-command"
              type="button"
              :disabled="publishedLocked || uploadingCompare || !compareBeforeFile || !compareAfterFile"
              @click="uploadComparePair"
            >
              {{ uploadingCompare ? '上传中…' : '上传并配对' }}
            </button>
          </div>
          <input ref="compareBeforeInput" type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" hidden @change="pickCompareFile('before', $event)" />
          <input ref="compareAfterInput" type="file" accept=".jpg,.jpeg,.png,image/jpeg,image/png" hidden @change="pickCompareFile('after', $event)" />
        </div>

        <div class="compare-control-block">
          <h4>从已有图片配对</h4>
          <div class="compare-upload-row">
            <el-select v-model="newGroupBeforeId" placeholder="选择妆前图" :disabled="publishedLocked" style="width: 240px">
              <el-option v-for="photo in photos" :key="photo.id" :label="photoLabel(photo)" :value="photo.id" />
            </el-select>
            <el-select v-model="newGroupAfterId" placeholder="选择妆后图" :disabled="publishedLocked" style="width: 240px">
              <el-option v-for="photo in photos" :key="photo.id" :label="photoLabel(photo)" :value="photo.id" />
            </el-select>
            <button class="secondary-command" type="button" :disabled="publishedLocked" @click="addCompareGroup">
              <Plus :size="15" />添加对比组
            </button>
          </div>
          <p class="compare-hint">添加后点右上角「保存对比图」生效；删除对比组同样需要保存。</p>
        </div>
      </div>
    </section>

    <section v-else-if="!loading" class="photo-empty">
      <ImagePlus :size="34" />
      <h3>尚未上传作品图片</h3>
      <button
        class="primary-command compact-command"
        type="button"
        :disabled="publishedLocked || uploading"
        @click="openFilePicker"
      >
        <Upload :size="16" />上传第一批图片
      </button>
    </section>

    <el-dialog
      v-model="reviewDialogVisible"
      title="作品集审核记录"
      width="780px"
      class="management-dialog review-history-dialog"
    >
      <div v-loading="reviewLoading" class="review-history-content">
        <template v-if="reviewDetail">
          <div class="review-history-heading">
            <div>
              <strong>{{ reviewDetail.collection.title }}</strong>
              <small>共 {{ reviewDetail.photoBatch.photos.length }} 张图片</small>
            </div>
            <span :class="['state-chip', statusTone(reviewDetail.collection.reviewStatus)]">
              {{ reviewStatusLabels[reviewDetail.collection.reviewStatus] || reviewDetail.collection.reviewStatus }}
            </span>
          </div>
          <div v-if="currentFieldItems.length" class="field-review-list">
            <article v-for="item in currentFieldItems" :key="item.id" class="field-review-item">
              <div>
                <strong>{{ item.fieldLabel }}</strong>
                <span>{{ item.displayValue }}</span>
                <small v-if="item.rejectionReason">{{ item.rejectionReason }}</small>
              </div>
              <span :class="['state-chip', statusTone(item.status)]">
                {{ reviewItemStatusLabels[item.status] || item.status }}
              </span>
            </article>
          </div>
          <div v-else class="empty-inline">尚未提交审核</div>
          <el-collapse v-if="reviewDetail.reviewHistory.revisions.length" class="review-revision-list">
            <el-collapse-item
              v-for="revision in reviewDetail.reviewHistory.revisions"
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
        </template>
      </div>
      <template #footer>
        <el-button @click="reviewDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.upload-queue { margin: 20px 0; padding: 20px; border: 1px solid var(--border-color, #dce3df); border-radius: 16px; background: #fff; }
.upload-queue-heading { display: flex; flex-wrap: wrap; align-items: baseline; gap: 8px 16px; margin-bottom: 8px; }
.upload-queue-heading span, .upload-queue-info > span { color: #66756d; font-size: 13px; }
.upload-queue-item { display: flex; align-items: center; gap: 16px; padding: 14px 0; border-top: 1px solid #edf0ed; }
.upload-queue-info { flex: 1; min-width: 0; display: grid; gap: 5px; }
.upload-queue-info > strong { font-size: 14px; overflow-wrap: anywhere; }
.upload-queue-info :deep(.el-progress) { max-width: 480px; }
.upload-queue-error { color: #aa4337; font-size: 13px; overflow-wrap: anywhere; }
.upload-queue-actions { display: flex; flex-wrap: wrap; gap: 8px; }
@media (max-width: 600px) {
  .upload-queue { padding: 14px; }
  .upload-queue-item { align-items: stretch; flex-direction: column; gap: 8px; }
  .upload-queue-actions { justify-content: flex-end; }
}
</style>
