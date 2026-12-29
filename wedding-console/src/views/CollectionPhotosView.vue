<script setup>
import CoverCompositionDialog from '../components/CoverCompositionDialog.vue'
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
const statusUnavailable = ref(false)
let loadSequence = 0
const savingOrder = ref(false)
const mutationId = ref(null)
const submitting = ref(false)
const reviewLoading = ref(false)
const collection = ref(null)
const photos = ref([])
const collectionVersion = ref(null)
const coverPhotoId = ref(null)
const candidate = ref(null)
const coverConfig = ref({})

function previewCover(photo) {
  if (orderDirty.value) return ElMessage.warning('请先保存或放弃当前图片排序')
  candidate.value = { photo, version: collectionVersion.value }
}

const orderDirty = ref(false)
const fileInput = ref(null)
const dragOver = ref(false)
const compareMarks = ref({})
const savingCompare = ref(false)
const reviewDialogVisible = ref(false)
const reviewDetail = ref(null)
const { uploads, uploading, transferring, syncError, uploadLabel, addFiles, refreshUploads, retry, dismiss } =
  usePhotoUploads(collectionId, loadData)

const publishedLocked = computed(() => collection.value?.publishStatus === 'PUBLISHED')
const previewList = computed(() => photos.value.map((photo) => photo.previewUrl))
const totalSize = computed(() => photos.value.reduce((sum, photo) => sum + photo.fileSize, 0))
const submitBlockedReason = computed(() => {
  if (loading.value || mutationId.value || savingOrder.value || savingCompare.value) return '正在同步作品集状态'
  if (statusUnavailable.value || !collection.value) return '作品集状态未同步'
  if (publishedLocked.value) return '已发布作品集不能提交审核'
  if (uploading.value) return '图片还在上传/处理中'
  if (orderDirty.value) return '请先保存或放弃当前图片排序'
  if (!photos.value.length) return '还没有图片，先上传图片'
  if (collection.value?.reviewStatus === 'PENDING') return '已提交审核，等待审核结果'
  if (collection.value?.reviewStatus === 'APPROVED') return '已审核通过，无需重复提交'
  return ''
})
const canSubmit = computed(() => !submitBlockedReason.value && !submitting.value)
const currentFieldItems = computed(() =>
  reviewDetail.value?.reviewHistory.currentItems.filter((item) => item.itemType === 'FIELD') || [],
)

onMounted(async () => { await loadData(); await refreshUploads() })

onBeforeRouteLeave(async () => {
  if (compareDirty.value) {
    try {
      await ElMessageBox.confirm('对比图标记有未保存的修改，离开后将丢失。', '未保存的修改', {
        confirmButtonText: '离开页面', cancelButtonText: '继续编辑', type: 'warning',
      })
    } catch { return false }
  }
  if (!transferring.value) return true
  try {
    await ElMessageBox.confirm('离开会中断尚未传完的图片，已上传的图片会继续处理。', '图片仍在上传', {
      confirmButtonText: '离开页面', cancelButtonText: '继续上传', type: 'warning',
    })
    return true
  } catch { return false }
})

// 写入只返回照片批次。回读作品集的审核和发布状态，仅合并同一版本的数据。
async function loadData(savedBatch = null) {
  const sequence = ++loadSequence
  loading.value = true
  try {
    const [{ data: latest }, batch] = await Promise.all([
      collectionApi.get(collectionId),
      savedBatch ?? photoApi.list(collectionId).then(response => response.data),
    ])
    if (sequence !== loadSequence) return
    // 回读期间若发生另一笔修改，再取一次对应版本的照片，避免覆盖新状态。
    const current = latest.version === batch.collectionVersion ? batch : (await photoApi.list(collectionId)).data
    if (sequence !== loadSequence) return
    if (latest.version == null || latest.version !== current.collectionVersion || !latest.reviewStatus || !latest.publishStatus) {
      statusUnavailable.value = true
      return
    }
    collection.value = latest
    applyBatch(current)
    statusUnavailable.value = false
  } catch (error) {
    if (sequence !== loadSequence) return
    statusUnavailable.value = true
    ElMessage.error(apiErrorMessage(error, '作品集状态同步失败，请重新同步'))
  } finally {
    if (sequence === loadSequence) loading.value = false
  }
}

/**
 * 把服务端照片批次应用到页面：照片、版本号、封面同步，并清掉排序脏标记、重建对比标记。
 * @param {Object} batch 照片批次，含 photos、collectionVersion、coverPhotoId
 */
function applyBatch(batch) {
  photos.value = batch.photos
  collectionVersion.value = batch.collectionVersion
  coverPhotoId.value = batch.coverPhotoId
  coverConfig.value = {
    coverFocusX: batch.coverFocusX,
    coverFocusY: batch.coverFocusY,
    heroPhotoId: batch.heroPhotoId,
  }
  if (collection.value) {
    collection.value.version = batch.collectionVersion
    collection.value.coverPhotoId = batch.coverPhotoId
  }
  orderDirty.value = false
  syncCompareGroups()
}

/**
 * 按服务端照片的对比分组/角色重建本地对比标记（页面编辑的初始状态）。
 */
function syncCompareGroups() {
  const marks = {}
  for (const photo of photos.value) {
    if (photo.compareGroup != null && photo.compareRole) {
      marks[photo.id] = { group: photo.compareGroup, role: photo.compareRole }
    }
  }
  compareMarks.value = marks
}

const compareGroupNumbers = computed(() => {
  const numbers = new Set(Object.values(compareMarks.value).map((mark) => mark.group))
  return [...numbers].sort((a, b) => a - b)
})

const compareGroups = computed(() => {
  const groups = new Map()
  for (const [photoId, mark] of Object.entries(compareMarks.value)) {
    if (!groups.has(mark.group)) groups.set(mark.group, {})
    groups.get(mark.group)[mark.role] = Number(photoId)
  }
  return [...groups.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([group, pair]) => ({ group, beforePhotoId: pair.BEFORE || null, afterPhotoId: pair.AFTER || null }))
})

const incompleteCompareGroups = computed(() =>
  compareGroups.value.filter((group) => !group.beforePhotoId || !group.afterPhotoId),
)

const compareDirty = computed(() => {
  // 按「组内 photoId:角色 集合」比较，取消单张/整组、互换角色、换组都能被识别为未保存修改
  const serverGroups = new Map()
  for (const photo of photos.value) {
    if (photo.compareGroup == null || !photo.compareRole) continue
    if (!serverGroups.has(photo.compareGroup)) serverGroups.set(photo.compareGroup, [])
    serverGroups.get(photo.compareGroup).push(`${photo.id}:${photo.compareRole}`)
  }
  const localGroups = new Map()
  for (const [photoId, mark] of Object.entries(compareMarks.value)) {
    if (!localGroups.has(mark.group)) localGroups.set(mark.group, [])
    localGroups.get(mark.group).push(`${photoId}:${mark.role}`)
  }
  const normalize = (groups) => [...groups.values()].map((items) => items.sort().join('|')).sort()
  return JSON.stringify(normalize(serverGroups)) !== JSON.stringify(normalize(localGroups))
})

/**
 * 取某张照片当前的本地对比标记（组号+妆前/妆后），未标记返回 null。
 * @param {Object} photo 照片对象
 * @returns {Object|null} 对比标记或 null
 */
function compareMarkOf(photo) {
  return compareMarks.value[photo.id] || null
}

/**
 * 把照片加入指定对比组（或新建组）：目标角色被占时自动换另一角色，整组已满时提示先取消。
 * @param {Object} photo 照片对象
 * @param {number|string|null} value 组号、new 表示新建组，空表示取消标记
 */
function setCompareGroup(photo, value) {
  const marks = { ...compareMarks.value }
  if (value == null || value === '') {
    delete marks[photo.id]
    compareMarks.value = marks
    return
  }
  const group = value === 'new'
    ? (compareGroupNumbers.value.length ? Math.max(...compareGroupNumbers.value) + 1 : 1)
    : Number(value)
  const current = marks[photo.id]
  let role = current?.role || 'BEFORE'
  const occupantOf = (targetRole) => {
    const entry = Object.entries(marks).find(([id, mark]) =>
      Number(id) !== photo.id && mark.group === group && mark.role === targetRole)
    return entry ? photoById(Number(entry[0])) : null
  }
  if (occupantOf(role)) {
    const otherRole = role === 'BEFORE' ? 'AFTER' : 'BEFORE'
    if (occupantOf(otherRole)) {
      const names = [occupantOf('BEFORE'), occupantOf('AFTER')]
        .map((item) => item?.originalName || '未知图片').join('、')
      ElMessage.warning(`第 ${group} 组已被「${names}」占满，无法再加入，请先取消其中一张的标记`)
      return
    }
    role = otherRole
  }
  marks[photo.id] = { group, role }
  compareMarks.value = marks
}

/**
 * 切换照片在组内的妆前/妆后角色：搭档占着目标角色时直接互换两张的角色。
 * @param {Object} photo 照片对象
 * @param {string} role 目标角色 BEFORE/AFTER
 */
function setCompareRole(photo, role) {
  const current = compareMarks.value[photo.id]
  if (!current || current.role === role) return
  const partnerEntry = Object.entries(compareMarks.value).find(([id, mark]) =>
    Number(id) !== photo.id && mark.group === current.group && mark.role === role)
  const marks = { ...compareMarks.value, [photo.id]: { ...current, role } }
  if (partnerEntry) {
    // 槽位被同组搭档占着：直接互换妆前/妆后
    marks[partnerEntry[0]] = { ...partnerEntry[1], role: current.role }
    compareMarks.value = marks
    ElMessage.success(`第 ${current.group} 组妆前/妆后已互换，点「保存对比图」生效`)
    return
  }
  compareMarks.value = marks
}

/**
 * 取消单张照片的对比标记；同组还剩一张时提示补齐或整组取消后才能保存。
 * @param {Object} photo 照片对象
 */
function cancelCompareMark(photo) {
  const current = compareMarks.value[photo.id]
  if (!current) return
  const marks = { ...compareMarks.value }
  delete marks[photo.id]
  compareMarks.value = marks
  const partnerLeft = Object.values(marks).some((mark) => mark.group === current.group)
  if (partnerLeft) {
    ElMessage.warning(`已取消「${photo.originalName}」的标记；第 ${current.group} 组还剩一张图，补齐配对或取消整组后才能保存`)
  } else {
    ElMessage.success(`已取消「${photo.originalName}」的对比标记，点「保存对比图」生效`)
  }
}

/**
 * 整组取消对比标记（组内两张一起清掉）。
 * @param {number} groupNo 对比组号
 */
function cancelCompareGroup(groupNo) {
  const marks = { ...compareMarks.value }
  let removed = 0
  for (const [photoId, mark] of Object.entries(marks)) {
    if (mark.group === groupNo) {
      delete marks[photoId]
      removed += 1
    }
  }
  if (!removed) return
  compareMarks.value = marks
  ElMessage.success(`第 ${groupNo} 组已整组取消，点「保存对比图」生效`)
}

/**
 * 按 id 在当前照片列表中查找照片，未找到返回 null。
 * @param {number} id 照片 id
 * @returns {Object|null} 照片对象或 null
 */
function photoById(id) {
  return photos.value.find((photo) => photo.id === id) || null
}

/**
 * 保存对比图分组：先拦截缺图的不完整组，再带版本号提交，版本冲突时刷新页面数据。
 * @returns {Promise<void>}
 */
async function saveCompareGroups() {
  if (savingCompare.value) return
  if (incompleteCompareGroups.value.length) {
    const groups = incompleteCompareGroups.value.map((group) => `第 ${group.group} 组`).join('、')
    ElMessage.warning(`${groups}还缺一张图，请补齐或取消标记后再保存`)
    return
  }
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

/**
 * 打开文件选择器（上传中、已发布锁定或排序未保存时先提示拦截）。
 */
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

/**
 * 处理文件选择结果：取出文件并清空 input 以便重复选同一文件，再走统一校验上传。
 * @param {Event} event 文件 input 的 change 事件
 * @returns {Promise<void>}
 */
async function handleFileSelection(event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  await processFiles(files)
}

/**
 * 处理拖放文件：状态不允许上传时退回文件选择器的拦截提示，否则走统一校验上传。
 * @param {DragEvent} event 拖放事件
 */
function onDropFiles(event) {
  dragOver.value = false
  if (uploading.value || publishedLocked.value || orderDirty.value) {
    openFilePicker()
    return
  }
  processFiles(Array.from(event.dataTransfer?.files || []))
}

/**
 * 上传前校验：单次最多 50 张、单张不超过 50MB、仅 JPEG/PNG，通过后交给上传组合式函数发送。
 * @param {File[]} files 待上传文件
 * @returns {Promise<void>}
 */
async function processFiles(files) {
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

/**
 * 把照片在本地列表中上/下移一位并标记排序未保存（保存后才提交服务端）。
 * @param {number} index 照片当前下标
 * @param {number} offset 移动步长（-1 上移、1 下移）
 */
function movePhoto(index, offset) {
  const target = index + offset
  if (target < 0 || target >= photos.value.length) return
  const next = [...photos.value]
  const [photo] = next.splice(index, 1)
  next.splice(target, 0, photo)
  photos.value = next
  orderDirty.value = true
}

/**
 * 带版本号提交当前照片顺序，成功后以服务端批次为准刷新页面。
 * @returns {Promise<void>}
 */
async function savePhotoOrder() {
  savingOrder.value = true
  try {
    const { data } = await photoApi.reorder(collectionId, {
      version: collectionVersion.value,
      photoIds: photos.value.map((photo) => photo.id),
    })
    await loadData(data)
    ElMessage.success('图片顺序已保存')
  } catch (error) {
    await handleMutationError(error, '图片排序保存失败')
  } finally {
    savingOrder.value = false
  }
}

/**
 * 放弃未保存的本地排序，重新拉取服务端照片批次恢复原顺序。
 * @returns {Promise<void>}
 */
async function discardOrder() {
  await loadData()
}

// 始终提交打开弹窗时的版本，防止后台刷新后用旧构图覆盖新改动。
async function setCover(changes) {
  if (!candidate.value || mutationId.value || publishedLocked.value || uploading.value || orderDirty.value) return
  const { photo, version } = candidate.value
  mutationId.value = photo.id
  try {
    const { data } = await photoApi.setCover(collectionId, { version, photoId: photo.id, ...changes })
    candidate.value = null
    await loadData(data)
    if (data.coverPhotoId !== photo.id || Object.keys(changes).some(key => data[key] !== changes[key])) {
      ElMessage.warning('服务端未完整回显封面设置，请重新打开核对')
      return
    }
    ElMessage.success('作品集封面已更新')
  } catch (error) {
    await handleMutationError(error, '封面设置失败')
    if (isVersionConflict(error) || statusUnavailable.value || version !== collectionVersion.value) {
      candidate.value = null
    }
  } finally {
    mutationId.value = null
  }
}

/**
 * 确认后从作品集移除照片（逻辑删除、文件保留），成功后以服务端批次刷新。
 * @param {Object} photo 照片对象
 * @returns {Promise<void>}
 */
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
    await loadData(data)
    ElMessage.success('图片已从作品集中移除')
  } catch (error) {
    await handleMutationError(error, '图片移除失败')
  } finally {
    mutationId.value = null
  }
}

/**
 * 把作品集提交审核（前置条件由 canSubmit 把关），成功后同步作品集与照片批次。
 * @returns {Promise<void>}
 */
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

/**
 * 打开审核记录弹窗并拉取该作品集的审核详情，失败时关弹窗并提示。
 * @returns {Promise<void>}
 */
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

/**
 * 统一处理照片变更失败：版本冲突时先刷新页面数据，再展示中文错误提示。
 * @param {Object} error axios 错误对象
 * @param {string} fallback 兜底提示文案
 * @returns {Promise<void>}
 */
async function handleMutationError(error, fallback) {
  // 超时或服务端异常时写入结果可能不确定，重新核对后再允许送审。
  if (isVersionConflict(error) || (mutationId.value && (!error.response || error.response.status >= 500))) {
    await loadData()
  }
  ElMessage.error(apiErrorMessage(error, fallback))
}

/**
 * 返回作品集列表页。
 */
function goBack() {
  router.push({ name: 'collections' })
}
/**
 * 组装单张照片的行操作（设封面/上移/下移/移除），按锁定与上传状态禁用不可用项。
 * @param {Object} photo 照片对象
 * @param {number} index 照片当前下标
 * @returns {Array} 行操作配置数组
 */
function photoActions(photo, index) {
  return [
    { key: 'cover', label: photo.id === coverPhotoId.value ? '调整构图' : '设为封面', icon: Star, primary: true, disabled: publishedLocked.value || uploading.value || mutationId.value === photo.id, onClick: () => previewCover(photo) },
    { key: 'up', label: '上移', icon: ArrowUp, disabled: index === 0 || publishedLocked.value || uploading.value, onClick: () => movePhoto(index, -1) },
    { key: 'down', label: '下移', icon: ArrowDown, disabled: index === photos.value.length - 1 || publishedLocked.value || uploading.value, onClick: () => movePhoto(index, 1) },
    { key: 'delete', label: '移除图片', icon: Trash2, danger: true, disabled: publishedLocked.value || uploading.value || mutationId.value === photo.id, onClick: () => deletePhoto(photo) },
  ]
}

</script>

<template>
  <main class="dashboard-content photo-management-content" v-loading="loading || !!mutationId || submitting">
    <div v-if="statusUnavailable" class="submit-blocked-hint" role="alert">
      作品集状态未同步，请重新同步后再操作。
      <button class="secondary-command" type="button" :disabled="loading" @click="loadData()">重新同步</button>
    </div>
    <CoverCompositionDialog
      v-if="candidate"
      :photo="candidate.photo"
      :photos="photos"
      :collection="collection"
      :config="coverConfig"
      :saving="!!mutationId"
      :disabled="publishedLocked || uploading || orderDirty"
      @close="candidate = null"
      @save="setCover"
    />
    <section class="photo-page-heading">
      <button class="icon-command" type="button" aria-label="返回作品集" title="返回作品集" @click="goBack">
        <ArrowLeft :size="18" />
      </button>
      <div>
        <p>{{ collection?.project?.title || '独立作品集' }}</p>
        <h2>{{ collection?.title || '图片管理' }}</h2>
      </div>
      <div v-if="collection && !statusUnavailable" class="photo-heading-states">
        <span :class="['state-chip', statusTone(collection.reviewStatus)]">
          {{ reviewStatusLabels[collection.reviewStatus] || collection.reviewStatus }}
        </span>
        <span :class="['state-chip', statusTone(collection.publishStatus)]">
          {{ publishStatusLabels[collection.publishStatus] || collection.publishStatus }}
        </span>
      </div>
    </section>

    <section class="photo-toolbar-band" :inert="statusUnavailable">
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
          :disabled="!canSubmit"
          :title="canSubmit ? '' : submitBlockedReason"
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

    <div v-if="!statusUnavailable && publishedLocked" class="locked-notice">
      作品集已发布，无法重复提交审核或更改图片、排序和封面。仍可调整对比图标记，保存后立即生效。
    </div>

    <div v-else-if="!statusUnavailable && submitBlockedReason" class="submit-blocked-hint">
      暂时不能提交审核：{{ submitBlockedReason }}
    </div>

    <div v-if="!statusUnavailable && photos.length && !coverPhotoId" class="cover-hint">
      尚未手动设置封面：提交审核时将自动使用第一张图作为封面，也可以点图片上的「设为封面」手动指定。
    </div>

    <div
      v-if="photos.length && !publishedLocked && !statusUnavailable"
      class="upload-dropzone compact collection-dropzone"
      :class="{ 'is-dragover': dragOver, 'is-disabled': uploading }"
      role="button"
      tabindex="0"
      aria-label="上传图片：点击选择或拖拽图片到这里"
      @click="openFilePicker"
      @keydown.enter.prevent="openFilePicker"
      @dragover.prevent="dragOver = true"
      @dragleave="dragOver = false"
      @drop.prevent="onDropFiles"
    >
      <ImagePlus class="upload-dropzone-icon" :size="26" />
      <span class="upload-dropzone-text">
        <span class="upload-dropzone-title">{{ uploading ? '正在处理图片…' : '继续上传图片' }}</span>
        <span class="upload-dropzone-hint">点击选择，或把 JPEG / PNG 图片拖到这里（单次最多 50 张，单张不超过 50 MB）</span>
      </span>
    </div>

    <section v-if="photos.length" :inert="statusUnavailable" class="photo-grid" aria-label="作品集图片">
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
          <span v-if="compareMarkOf(photo)" class="compare-label">
            对比组 {{ compareMarkOf(photo).group }} · {{ compareMarkOf(photo).role === 'BEFORE' ? '妆前' : '妆后' }}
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
        <div class="compare-mark-row">
          <span class="compare-mark-title">对比图</span>
          <el-select
            :model-value="compareMarkOf(photo)?.group ?? ''"
            placeholder="未标记"
            aria-label="对比图分组"
            @update:model-value="(value) => setCompareGroup(photo, value)"
          >
            <el-option label="未标记" value="" />
            <el-option v-for="n in compareGroupNumbers" :key="n" :label="`第 ${n} 组`" :value="n" />
            <el-option label="新建组" value="new" />
          </el-select>
          <div class="compare-buttons" role="group" aria-label="对比图标记">
            <button
              type="button"
              class="compare-role-btn"
              :aria-pressed="compareMarkOf(photo)?.role === 'BEFORE'"
              :disabled="!compareMarkOf(photo)"
              @click="setCompareRole(photo, 'BEFORE')"
            >妆前</button>
            <button
              type="button"
              class="compare-role-btn"
              :aria-pressed="compareMarkOf(photo)?.role === 'AFTER'"
              :disabled="!compareMarkOf(photo)"
              @click="setCompareRole(photo, 'AFTER')"
            >妆后</button>
            <button
              v-if="compareMarkOf(photo)"
              type="button"
              class="compare-cancel-btn"
              @click="cancelCompareMark(photo)"
            >取消标记</button>
          </div>
        </div>
        <RowActions class="photo-commands" :label="photo.originalName" :actions="photoActions(photo, index)" :note="publishedLocked ? '已发布 · 图片操作已锁定' : ''" />
      </article>
    </section>

    <section v-if="photos.length" :inert="statusUnavailable" class="compare-section" aria-label="妆前妆后对比图">
      <div class="compare-heading">
        <div>
          <h3><Columns2 :size="17" />妆前妆后对比图</h3>
          <p>在上方图片列表中为每张图选择组号并标记妆前/妆后，点「保存对比图」生效；已标记的图片可改组号、互换妆前/妆后或取消标记。已发布作品集也可以直接修改，保存后官网和小程序详情页立即生效。</p>
        </div>
        <div class="compare-save-actions">
          <span v-if="compareDirty" class="compare-dirty-hint">有未保存的对比标记修改</span>
          <button
            class="primary-command compact-command"
            type="button"
            :disabled="savingCompare || !compareDirty"
            @click="saveCompareGroups"
          >
            <Save :size="16" />保存对比图
          </button>
        </div>
      </div>

      <div v-if="compareGroups.length" class="compare-group-list">
        <article v-for="group in compareGroups" :key="group.group" class="compare-group">
          <figure>
            <img loading="lazy" v-if="group.beforePhotoId" :src="photoById(group.beforePhotoId)?.thumbnailUrl || photoById(group.beforePhotoId)?.previewUrl" alt="妆前" />
            <span v-else class="compare-missing">缺妆前图</span>
            <figcaption>第 {{ group.group }} 组 · 妆前{{ group.beforePhotoId ? ` · ${photoById(group.beforePhotoId)?.originalName}` : '' }}</figcaption>
          </figure>
          <span class="compare-group-arrow">→</span>
          <figure>
            <img loading="lazy" v-if="group.afterPhotoId" :src="photoById(group.afterPhotoId)?.thumbnailUrl || photoById(group.afterPhotoId)?.previewUrl" alt="妆后" />
            <span v-else class="compare-missing">缺妆后图</span>
            <figcaption>第 {{ group.group }} 组 · 妆后{{ group.afterPhotoId ? ` · ${photoById(group.afterPhotoId)?.originalName}` : '' }}</figcaption>
          </figure>
          <button type="button" class="compare-group-cancel" @click="cancelCompareGroup(group.group)">取消整组</button>
        </article>
      </div>
      <p v-else class="compare-empty">尚未标记对比组。在上方图片列表中为图片选择组号并标记妆前/妆后即可配对。</p>
      <p v-if="incompleteCompareGroups.length" class="compare-hint">有 {{ incompleteCompareGroups.length }} 组还缺一张图，补齐或取消标记后才能保存。</p>
    </section>

    <section
      v-else-if="!loading && !statusUnavailable"
      class="photo-empty upload-dropzone"
      :class="{ 'is-dragover': dragOver, 'is-disabled': publishedLocked || uploading }"
      role="button"
      tabindex="0"
      aria-label="上传图片：点击选择或拖拽图片到这里"
      @click="openFilePicker"
      @keydown.enter.prevent="openFilePicker"
      @dragover.prevent="dragOver = true"
      @dragleave="dragOver = false"
      @drop.prevent="onDropFiles"
    >
      <ImagePlus class="upload-dropzone-icon" :size="38" />
      <h3>尚未上传作品图片</h3>
      <span class="upload-dropzone-hint">点击选择，或把 JPEG / PNG 图片拖到这里上传（单次最多 50 张，单张不超过 50 MB）</span>
      <button
        class="primary-command compact-command"
        type="button"
        :disabled="publishedLocked || uploading"
        @click.stop="openFilePicker"
      >
        <Upload :size="16" />上传第一批图片
      </button>
    </section>

    <el-drawer
      v-model="reviewDialogVisible"
      title="作品集审核记录"
      size="min(780px, 94vw)"
      class="form-drawer review-history-dialog"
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
    </el-drawer>
  </main>
</template>

<style scoped>
.upload-queue { margin: 20px 0; }
.upload-queue-heading { display: flex; flex-wrap: wrap; align-items: baseline; gap: 8px 16px; margin-bottom: 8px; }
.upload-queue-heading span, .upload-queue-info > span { color: var(--muted); font-size: 13px; }
.upload-queue-item { display: flex; align-items: center; gap: 16px; padding: 14px 0; border-top: 1px solid var(--soft); }
.upload-queue-info { flex: 1; min-width: 0; display: grid; gap: 5px; }
.upload-queue-info > strong { font-size: 14px; overflow-wrap: anywhere; }
.upload-queue-info :deep(.el-progress) { max-width: 480px; }
.upload-queue-error { color: #aa4337; font-size: 13px; overflow-wrap: anywhere; }
.upload-queue-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.submit-blocked-hint { margin: 12px 0; padding: 10px 14px; border: 1px solid #e8d9b8; border-radius: 10px; color: #8a6d2f; font-size: 13px; background: #fdf6e3; }
.cover-hint { margin: 12px 0; padding: 10px 14px; border: 1px dashed var(--line); border-radius: 10px; color: var(--muted); font-size: 13px; background: var(--canvas); }
.collection-dropzone { margin-top: 18px; }
.compare-mark-row {
  margin-top: auto;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 8px 12px;
  padding: 0 var(--photo-inset) 12px;
}
.compare-mark-title { font-size: 13px; color: var(--muted); }
.compare-buttons {
  grid-column: 1 / -1;
  display: flex;
  gap: 6px;
}
.compare-buttons button {
  flex: 1;
  min-height: 32px;
  padding: 4px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: var(--surface);
  color: var(--ink);
  font-size: 13px;
  white-space: nowrap;
  cursor: pointer;
}
.compare-buttons button:hover:not(:disabled) { border-color: var(--accent); }
.compare-buttons button[aria-pressed="true"] { background: var(--ink); border-color: var(--ink); color: white; }
.compare-buttons button:disabled { background: var(--canvas); color: var(--muted); cursor: not-allowed; }
.compare-buttons .compare-cancel-btn { flex: 0 0 auto; padding-inline: 8px; color: var(--red); }
.compare-save-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.compare-dirty-hint { color: var(--red, #9b3b45); font-size: 13px; }
.compare-group-cancel { align-self: center; padding: 5px 12px; border: 1px solid #d8b4ac; border-radius: 999px; background: #fff; color: var(--red, #9b3b45); font-size: 12px; cursor: pointer; white-space: nowrap; }
.compare-group-cancel:hover { background: #fdf1ef; }
.compare-missing { display: inline-flex; align-items: center; justify-content: center; min-height: 72px; padding: 8px; border: 1px dashed #d8b4ac; border-radius: 8px; color: var(--red, #9b3b45); font-size: 13px; }
@media (max-width: 600px) {
  .upload-queue { padding: 14px; }
  .upload-queue-item { align-items: stretch; flex-direction: column; gap: 8px; }
  .upload-queue-actions { justify-content: flex-end; }
}
@media (max-width: 760px) {
  .compare-buttons button { min-height: 40px; }
  .compare-mark-row :deep(.el-select__wrapper) { min-height: 40px; }
  .compare-group-cancel { grid-column: 1 / -1; justify-self: end; min-height: 40px; }
  .upload-queue-item { flex-wrap: wrap; gap: 10px; }
  .upload-queue-info { flex-basis: 100%; }
}
</style>
