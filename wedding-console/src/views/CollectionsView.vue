<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Heart,
  ImagePlus,
  Images,
  Pencil,
  Plus,
  RefreshCw,
  Rocket,
  Search,
  Trash2,
  Undo2,
  UsersRound,
} from '@lucide/vue'
import { collectionApi, reviewApi } from '../api/content'
import PublicationDialog from '../components/PublicationDialog.vue'
import http from '../api/http'
import { categoryTree, categoryPath } from '../utils/categories'
import { clearFormDraft, formDraftKey, loadFormDraft, saveFormDraft } from '../composables/useFormDraft'
import { useAuthStore } from '../stores/auth'
import {
  apiErrorMessage,
  isVersionConflict,
  publishStatusLabels,
  reviewStatusLabels,
  statusTone,
} from '../utils/content'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const supportLoading = ref(false)
const saving = ref(false)
const assigning = ref(false)
const creatorsLoading = ref(false)
const deletingId = ref(null)
const publishingId = ref(null)
const collections = ref([])
const categoryOptions = ref([])
const allCreators = ref([])
const creatorChoices = ref([])
const page = ref(0)
const size = ref(20)
const totalElements = ref(0)
const formDialogVisible = ref(false)
const creatorDialogVisible = ref(false)
const publicationDialogVisible = ref(false)
const editingId = ref(null)
const editingCollection = ref(null)
const creatorCollection = ref(null)
const publicationCollection = ref(null)
const creatorUserIds = ref([])

const filters = reactive({
  keyword: '',
  categoryId: null,
  sort: '',
})

const form = reactive({
  version: null,
  title: '',
  description: '',
  afterLine: '',
  categoryId: null,
  tagIds: [],
  creatorUserIds: [],
})
const detailsLocked = computed(() => editingCollection.value?.publishStatus === 'PUBLISHED')

// 草稿自动保存：输入防抖写入 localStorage，关弹窗/刷新后重开恢复，保存成功清除
const draftRestored = ref(false)
const draftSavedAt = ref(null)
let draftTimer = null

/**
 * 取当前表单（新建或编辑某条）的草稿存储键。
 * @returns {string} 草稿存储键
 */
function currentDraftKey() {
  return formDraftKey('collection', editingId.value)
}

/**
 * 生成可序列化的表单快照供草稿保存（数组字段复制一份避免引用联动）。
 * @returns {Object} 表单快照
 */
function snapshotForm() {
  return {
    version: form.version,
    title: form.title,
    description: form.description,
    afterLine: form.afterLine,
    categoryId: form.categoryId,
    tagIds: [...form.tagIds],
    creatorUserIds: [...form.creatorUserIds],
  }
}

/**
 * 判断新建表单是否仍为空（无标题/描述/创作者且分类未改），空表单不存草稿。
 * @returns {boolean} 是否为空表单
 */
function isCreateFormBlank() {
  return !form.title.trim()
    && !form.description.trim()
    && !form.afterLine.trim()
    && !form.creatorUserIds.length
    && (!form.categoryId || form.categoryId === singleCategory.value?.id)
}

/**
 * 防抖 600ms 保存表单草稿：弹窗打开时才存，新建空表单则清掉旧草稿。
 */
function scheduleDraftSave() {
  if (!formDialogVisible.value) return
  clearTimeout(draftTimer)
  draftTimer = setTimeout(() => {
    if (!editingId.value && isCreateFormBlank()) {
      clearFormDraft(currentDraftKey())
      draftSavedAt.value = null
      return
    }
    if (saveFormDraft(currentDraftKey(), snapshotForm())) {
      draftSavedAt.value = Date.now()
    }
  }, 600)
}

watch(form, scheduleDraftSave, { deep: true })

/**
 * 打开弹窗时恢复已存草稿（版本号强制用服务端最新值防假冲突），并标记已恢复。
 * @returns {boolean} 是否恢复了草稿
 */
function restoreDraft() {
  const draft = loadFormDraft(currentDraftKey())
  if (!draft) return false
  Object.assign(form, {
    ...draft.data,
    // 版本号始终用服务端最新值，避免草稿里的旧 version 触发假冲突
    version: editingId.value ? editingCollection.value?.version ?? draft.data.version : null,
    tagIds: [...(draft.data.tagIds || [])],
    creatorUserIds: [...(draft.data.creatorUserIds || [])],
  })
  draftRestored.value = true
  draftSavedAt.value = draft.savedAt || null
  return true
}

/**
 * 放弃草稿并把表单重置回服务端原值（编辑）或空白（新建）。
 */
function clearDraftAndReset() {
  clearTimeout(draftTimer)
  clearFormDraft(currentDraftKey())
  draftRestored.value = false
  draftSavedAt.value = null
  if (editingId.value && editingCollection.value) {
    const collection = editingCollection.value
    Object.assign(form, {
      version: collection.version,
      title: collection.title,
      description: collection.description || '',
      afterLine: collection.afterLine || '',
      categoryId: collection.category.id,
      tagIds: (collection.tags || []).map((tag) => tag.id),
      creatorUserIds: (collection.creators || []).map((creator) => creator.userId),
    })
  } else {
    resetForm()
    if (singleCategory.value) form.categoryId = singleCategory.value.id
  }
}

/**
 * 清除当前草稿与恢复标记（保存成功后调用）。
 */
function discardDraft() {
  clearTimeout(draftTimer)
  clearFormDraft(currentDraftKey())
  draftRestored.value = false
  draftSavedAt.value = null
}

const draftSavedTime = computed(() => (draftSavedAt.value
  ? new Date(draftSavedAt.value).toLocaleTimeString('zh-CN', { hour12: false })
  : ''))

const isAdmin = computed(() => auth.user?.accountType === 'ADMIN')
const formCategoryOptions = computed(() => {
  const options = categoryOptions.value.map((item) => ({ ...item, retained: false }))
  const current = editingCollection.value?.category
  if (current && !options.some((item) => item.id === current.id)) {
    options.push({ ...current, retained: true })
  }
  return options
})
const filterCategoryTree = computed(() => categoryTree(categoryOptions.value))
const formCategoryTree = computed(() => categoryTree(formCategoryOptions.value, false))
const singleCategory = computed(() => (categoryOptions.value.length === 1 ? categoryOptions.value[0] : null))
const activeCreators = computed(() => allCreators.value.filter((creator) => creator.accountStatus === 'ACTIVE'))
onMounted(async () => {
  await Promise.all([loadSupportData(), loadCollections()])
})

/**
 * 加载作品集表单的支撑数据（分类选项）。
 * @returns {Promise<void>}
 */
async function loadSupportData() {
  supportLoading.value = true
  try {
    const optionResponse = await collectionApi.options()
    categoryOptions.value = optionResponse.data.categories
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集表单选项加载失败'))
  } finally {
    supportLoading.value = false
  }
}

/**
 * 按当前筛选（关键词/分类/排序）与分页加载作品集列表。
 * @returns {Promise<void>}
 */
async function loadCollections() {
  loading.value = true
  try {
    const { data } = await collectionApi.list({
      page: page.value,
      size: size.value,
      keyword: filters.keyword.trim() || undefined,
      categoryId: filters.categoryId || undefined,
      sort: filters.sort || undefined,
    })
    collections.value = data.content
    totalElements.value = data.totalElements
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集加载失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 按当前筛选重新搜索作品集（回到第一页）。
 */
function runSearch() {
  page.value = 0
  loadCollections()
}

/**
 * 清空关键词/分类/排序筛选并重新加载列表。
 */
function resetFilters() {
  Object.assign(filters, { keyword: '', categoryId: null, sort: '' })
  page.value = 0
  loadCollections()
}

/**
 * 切换「按收藏数排序」开关并重新加载列表。
 */
function toggleFavoriteSort() {
  filters.sort = filters.sort === 'favorites' ? '' : 'favorites'
  page.value = 0
  loadCollections()
}

/**
 * 切换作品集分页（页码转 0 起后加载）。
 * @param {number} value 目标页码（1 起）
 */
function changePage(value) {
  page.value = value - 1
  loadCollections()
}

/**
 * 切换每页条数并回到第一页重新加载。
 * @param {number} value 每页条数
 */
function onSizeChange(value) {
  size.value = value
  page.value = 0
  loadCollections()
}

/**
 * 把作品集表单重置为空白新建状态。
 */
function resetForm() {
  Object.assign(form, {
    version: null,
    title: '',
    description: '',
    afterLine: '',
    categoryId: null,
    tagIds: [],
    creatorUserIds: [],
  })
}

/**
 * 打开新建弹窗：无可用分类时拦截；单分类自动选中；管理员预加载创作者选项；最后尝试恢复草稿。
 * @returns {Promise<void>}
 */
async function openCreateDialog() {
  if (!categoryOptions.value.length) {
    ElMessage.warning('请先由管理员创建并启用至少一个作品分类')
    return
  }
  editingId.value = null
  editingCollection.value = null
  resetForm()
  if (singleCategory.value) form.categoryId = singleCategory.value.id
  if (isAdmin.value) {
    try { await loadCreators() } catch (error) {
      ElMessage.error(apiErrorMessage(error, '共同创作者选项加载失败'))
    }
  }
  draftRestored.value = false
  draftSavedAt.value = null
  restoreDraft()
  formDialogVisible.value = true
}

/**
 * 打开编辑弹窗：回填作品集资料（含保留旧标签关联），管理员预加载创作者选项，最后尝试恢复草稿。
 * @param {Object} collection 待编辑作品集
 * @returns {Promise<void>}
 */
async function openEditDialog(collection) {
  editingId.value = collection.id
  editingCollection.value = collection
  Object.assign(form, {
    version: collection.version,
    title: collection.title,
    description: collection.description || '',
    afterLine: collection.afterLine || '',
    categoryId: collection.category.id,
    // Preserve legacy associations when editing other fields; tags no longer have a UI.
    tagIds: (collection.tags || []).map((tag) => tag.id),
    creatorUserIds: (collection.creators || []).map((creator) => creator.userId),
  })
  if (isAdmin.value) {
    try { await loadCreators() } catch (error) {
      ElMessage.error(apiErrorMessage(error, '共同创作者选项加载失败'))
    }
  }
  draftRestored.value = false
  draftSavedAt.value = null
  restoreDraft()
  formDialogVisible.value = true
}

/**
 * 校验作品集表单必填项（标题、分类），不通过时提示并返回 false。
 * @returns {boolean} 是否校验通过
 */
function validateForm() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写作品集标题（必填）')
    return false
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择作品分类（必填）')
    return false
  }
  return true
}

/**
 * 保存作品集：新建/更新后管理员再同步共同创作者；版本冲突时关弹窗刷新列表。
 * @returns {Promise<void>}
 */
async function saveCollection() {
  if (!validateForm()) return
  saving.value = true
  const payload = {
    title: form.title.trim(),
    description: form.description.trim() || null,
    afterLine: form.afterLine.trim() || null,
    categoryId: form.categoryId,
    tagIds: form.tagIds,
  }
  try {
    const { data } = editingId.value
      ? await collectionApi.update(editingId.value, { version: form.version, ...payload })
      : await collectionApi.create(payload)
    if (isAdmin.value && !detailsLocked.value) {
      const allowed = new Set(activeCreators.value.map((creator) => creator.id))
      await collectionApi.assignCreators(data.id, {
        version: data.version,
        creatorUserIds: form.creatorUserIds.filter((id) => allowed.has(id)),
      })
    }
    ElMessage.success(editingId.value ? '作品集资料已更新' : '作品集已创建')
    discardDraft()
    formDialogVisible.value = false
    await loadCollections()
  } catch (error) {
    if (isVersionConflict(error)) {
      formDialogVisible.value = false
      await loadCollections()
    }
    ElMessage.error(apiErrorMessage(error, editingId.value ? '作品集更新失败' : '作品集创建失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 拉取全部创作者账号（供共同创作者多选），结果缓存在 allCreators。
 * @returns {Promise<void>}
 */
async function loadCreators() {
  const { data } = await http.get('/admin/creators')
  allCreators.value = data
}

/**
 * 打开共同创作者分配弹窗：回填已选创作者并加载可选（启用中）创作者。
 * @param {Object} collection 目标作品集
 * @returns {Promise<void>}
 */
async function openCreatorDialog(collection) {
  creatorCollection.value = collection
  creatorUserIds.value = collection.creators.map((creator) => creator.userId)
  creatorChoices.value = []
  creatorDialogVisible.value = true
  creatorsLoading.value = true
  try {
    await loadCreators()
    creatorChoices.value = allCreators.value.filter((creator) => creator.accountStatus === 'ACTIVE')
  } catch (error) {
    creatorDialogVisible.value = false
    ElMessage.error(apiErrorMessage(error, '共同创作者选项加载失败'))
  } finally {
    creatorsLoading.value = false
  }
}

/**
 * 提交共同创作者分配（只提交仍可选的创作者），版本冲突时关弹窗刷新列表。
 * @returns {Promise<void>}
 */
async function assignCreators() {
  if (!creatorCollection.value) return
  assigning.value = true
  const selectableIds = new Set(creatorChoices.value.map((creator) => creator.id))
  try {
    await collectionApi.assignCreators(creatorCollection.value.id, {
      version: creatorCollection.value.version,
      creatorUserIds: creatorUserIds.value.filter((id) => selectableIds.has(id)),
    })
    creatorDialogVisible.value = false
    ElMessage.success('共同创作者已更新')
    await loadCollections()
  } catch (error) {
    if (isVersionConflict(error)) {
      creatorDialogVisible.value = false
      await loadCollections()
    }
    ElMessage.error(apiErrorMessage(error, '共同创作者更新失败'))
  } finally {
    assigning.value = false
  }
}

/**
 * 拼作品集共同创作者的展示文案（姓名加职业角色），无创作者时显示占位文案。
 * @param {Object} collection 作品集对象
 * @returns {string} 创作者展示文案
 */
function creatorNames(collection) {
  if (!collection.creators.length) return '暂无共同创作者'
  return collection.creators
    .map((creator) => {
      const name = creator.displayName || `用户 ${creator.userId}`
      const roles = (creator.professionalRoles || []).join('、')
      return roles ? `${name}（${roles}）` : name
    })
    .join('、')
}

/**
 * 跳转到该作品集的图片管理页。
 * @param {Object} collection 作品集对象
 */
function openPhotos(collection) {
  router.push({ name: 'collection-photos', params: { collectionId: collection.id } })
}

/**
 * 打开发布设置弹窗并记住待发布作品集（实际发布在确认回调中执行）。
 * @param {Object} collection 待发布作品集
 */
function publishCollection(collection) {
  publicationCollection.value = collection
  publicationDialogVisible.value = true
}

/**
 * 确认发布/重新上架：带版本号与可见性设置提交，保留原推荐/置顶/排序，冲突时刷新列表。
 * @param {Object} settings 发布弹窗回传的可见性与密码设置
 * @returns {Promise<void>}
 */
async function confirmCollectionPublication(settings) {
  const collection = publicationCollection.value
  if (!collection) return
  const republishing = collection.publishStatus === 'OFFLINE'
  publishingId.value = collection.id
  try {
    await reviewApi.publish(collection.id, {
      version: collection.version,
      ...settings,
      featured: collection.featured || false,
      pinned: collection.pinned || false,
      sortOrder: collection.sortOrder || 0,
    })
    ElMessage.success(republishing ? '作品集已重新上架' : '作品集已发布')
    publicationDialogVisible.value = false
    publicationCollection.value = null
    await loadCollections()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集发布失败'))
    if (isVersionConflict(error)) await loadCollections()
  } finally {
    publishingId.value = null
  }
}

/**
 * 下架已发布作品集：先弹窗收集下架原因，再带版本号提交，冲突时刷新列表。
 * @param {Object} collection 待下架作品集
 * @returns {Promise<void>}
 */
async function offlineCollection(collection) {
  let reason
  try {
    const result = await ElMessageBox.prompt('填写下架原因', '下架作品集', {
      confirmButtonText: '确认下架',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputValidator: (value) => Boolean(value?.trim()) || '请输入下架原因',
    })
    reason = result.value.trim()
  } catch {
    return
  }
  publishingId.value = collection.id
  try {
    await reviewApi.offline(collection.id, {
      version: collection.version,
      reason,
    })
    ElMessage.success('作品集已下架')
    await loadCollections()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集下架失败'))
    if (isVersionConflict(error)) await loadCollections()
  } finally {
    publishingId.value = null
  }
}

/**
 * 确认后删除作品集（图片文件保留、作品集不再显示），冲突时刷新列表。
 * @param {Object} collection 待删除作品集
 * @returns {Promise<void>}
 */
async function deleteCollection(collection) {
  try {
    await ElMessageBox.confirm(
      `确认删除“${collection.title}”？作品图片文件会保留，但作品集不再显示。`,
      '删除作品集',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
  } catch {
    return
  }
  deletingId.value = collection.id
  try {
    await collectionApi.delete(collection.id, collection.version)
    ElMessage.success('作品集已删除')
    await loadCollections()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品集删除失败'))
    if (isVersionConflict(error)) await loadCollections()
  } finally {
    deletingId.value = null
  }
}

/**
 * 判断作品集当前能否发布：可发布状态，或已下架且审核已通过（可重新上架）。
 * @param {Object} collection 作品集对象
 * @returns {boolean} 是否可发布
 */
function canPublish(collection) {
  return collection.publishStatus === 'READY'
    || (collection.publishStatus === 'OFFLINE' && collection.reviewStatus === 'APPROVED')
}
/**
 * 组装作品集行操作（管图片/编辑/分配创作者/发布/下架/删除），已发布时禁用编辑类操作。
 * @param {Object} collection 作品集对象
 * @returns {Array} 行操作配置数组
 */
function collectionActions(collection) {
  const published = collection.publishStatus === 'PUBLISHED'
  return [
    { key: 'photos', label: '管理图片', icon: ImagePlus, primary: true, onClick: () => openPhotos(collection) },
    { key: 'edit', label: '编辑作品集', icon: Pencil, onClick: () => openEditDialog(collection) },
    { key: 'creators', label: '分配共同创作者', icon: UsersRound, visible: isAdmin.value, disabled: published, onClick: () => openCreatorDialog(collection) },
    { key: 'publish', label: collection.publishStatus === 'OFFLINE' ? '重新上架作品集' : '发布作品集', icon: Rocket, visible: isAdmin.value && canPublish(collection), onClick: () => publishCollection(collection) },
    { key: 'offline', label: '下架作品集', icon: Undo2, visible: isAdmin.value && published, onClick: () => offlineCollection(collection) },
    { key: 'delete', label: '删除作品集', icon: Trash2, danger: true, disabled: published, onClick: () => deleteCollection(collection) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading || supportLoading">


    <section class="dashboard-section management-panel">
      <form class="management-toolbar collection-toolbar" role="search" @submit.prevent="runSearch">
        <TableSearch v-model="filters.keyword" placeholder="搜索标题、介绍、地点或分类" aria-label="搜索作品集" @clear="runSearch" />
        <el-tree-select v-if="categoryOptions.length > 1" v-model="filters.categoryId" :data="filterCategoryTree" check-strictly clearable filterable placeholder="全部分类" aria-label="作品分类" @change="runSearch" />
        <div class="toolbar-commands">
          <button
            class="secondary-command"
            type="button"
            :aria-pressed="filters.sort === 'favorites'"
            @click="toggleFavoriteSort"
          >
            <Heart :size="16" :fill="filters.sort === 'favorites' ? 'currentColor' : 'none'" />
            按收藏数排序
          </button>
          <button class="secondary-command" type="submit"><Search :size="16" />查询</button>
          <button class="icon-command" type="button" aria-label="重置筛选" title="重置筛选" @click="resetFilters">
            <RefreshCw :size="17" />
          </button>
          <button class="primary-command compact-command" type="button" @click="openCreateDialog">
            <Plus :size="17" />新建作品集
          </button>
        </div>
      </form>

      <div class="management-table collection-management-table" role="table" aria-label="作品集">
        <div class="management-row management-table-head" role="row">
          <span>作品集</span><span>作品分类</span><span>共同创作者</span><span>收藏</span><span>审核</span><span>发布</span><span>操作</span>
        </div>
        <article v-for="collection in collections" :key="collection.id" class="management-row" role="row">
          <div class="primary-cell collection-title-cell" data-label="作品集">
            <img v-if="collection.coverThumbnailUrl" class="collection-cover-thumb" :src="collection.coverThumbnailUrl" alt="" loading="lazy" />
            <span v-else class="collection-cover-placeholder"><Images :size="19" /></span>
            <div>
              <strong>{{ collection.title }}</strong>
              <small>{{ collection.coverPhotoId ? '已设置封面' : '尚未设置封面' }}</small>
            </div>
          </div>
          <div class="taxonomy-cell" data-label="作品分类" :title="categoryPath(collection.category, categoryOptions)">
            <strong>{{ categoryPath(collection.category, categoryOptions) }}</strong>
          </div>
          <div class="creator-cell" data-label="共同创作者" :title="creatorNames(collection)">
            <UsersRound :size="15" />
            <span>{{ creatorNames(collection) }}</span>
          </div>
          <span class="favorite-count-cell" data-label="收藏">
            <Heart :size="14" :fill="collection.favoriteCount > 0 ? 'currentColor' : 'none'" />
            {{ collection.favoriteCount ?? 0 }}
          </span>
          <span data-label="审核" :class="['state-chip', statusTone(collection.reviewStatus)]">
            {{ reviewStatusLabels[collection.reviewStatus] || collection.reviewStatus }}
          </span>
          <span data-label="发布" :class="['state-chip', statusTone(collection.publishStatus)]">
            {{ publishStatusLabels[collection.publishStatus] || collection.publishStatus }}
          </span>
          <RowActions
            :label="collection.title"
            :actions="collectionActions(collection)"
            :note="collection.publishStatus === 'PUBLISHED' ? '已发布 · 只能改妆后一句' : ''"
            :busy="publishingId === collection.id || deletingId === collection.id"
          />
        </article>
        <EmptyState v-if="!loading && collections.length === 0" text="暂无符合条件的作品集" />
      </div>

      <el-pagination
        v-if="totalElements > 0"
        class="management-pagination"
        background
        layout="total, sizes, prev, pager, next"
        :pager-count="5"
        :page-sizes="[10, 20, 50]"
        :current-page="page + 1"
        :page-size="size"
        :total="totalElements"
        @current-change="changePage"
        @size-change="onSizeChange"
      />
    </section>

    <el-drawer
      v-model="formDialogVisible"
      :title="editingId ? '编辑作品集' : '新建作品集'"
      size="min(680px, 94vw)"
      class="form-drawer"
    >
      <form id="collection-form" class="dialog-form management-form" @submit.prevent="saveCollection">
        <el-alert v-if="draftRestored" class="draft-alert" type="info" :closable="false" show-icon>
          <template #title>已恢复上次未保存的草稿</template>
          <el-button text type="primary" @click="clearDraftAndReset">清空草稿</el-button>
        </el-alert>
        <p v-else-if="draftSavedAt" class="draft-saved-tip">草稿已自动保存于 {{ draftSavedTime }}</p>
        <label class="wide-field">作品集标题<i class="required-mark" aria-hidden="true"> *</i><el-input v-model="form.title" maxlength="200" show-word-limit :disabled="detailsLocked" /></label>
        <label class="wide-field">
          作品分类<i class="required-mark" aria-hidden="true"> *</i>
          <el-tree-select v-model="form.categoryId" :data="formCategoryTree" filterable default-expand-all placeholder="选择作品分类" :disabled="detailsLocked" />
          <small>{{ categoryPath(formCategoryOptions.find(item => item.id === form.categoryId), categoryOptions) }}</small>
        </label>
        <fieldset v-if="isAdmin" class="wide-field creator-fieldset">
          <legend>共同创作者</legend>
          <p class="field-help">括号里是职业角色。角色在「创作者账号」里调整。</p>
          <el-checkbox-group v-model="form.creatorUserIds" class="creator-option-list" :disabled="detailsLocked">
            <el-checkbox v-for="creator in activeCreators" :key="creator.id" :value="creator.id">
              <span>{{ creator.displayName || creator.mobile }}</span>
              <small>{{ creator.professionalRoles.map((role) => role.name).join('、') || '未设置职业角色' }}</small>
            </el-checkbox>
          </el-checkbox-group>
          <p v-if="!activeCreators.length" class="empty-inline">还没有可分配的创作者。先到创作者账号开通，并勾选职业角色。</p>
        </fieldset>
        <label class="wide-field">作品集介绍<el-input v-model="form.description" type="textarea" :rows="5" maxlength="5000" show-word-limit :disabled="detailsLocked" /></label>
        <label class="wide-field">
          妆后一句
          <el-input v-model="form.afterLine" maxlength="40" show-word-limit placeholder="例如：这个红，适合夜里的那场" />
          <small>滑杆拖到妆后时浮出。留空就用这个分类的默认句。{{ detailsLocked ? '已发布的作品只能改这一句。' : '只改这一句，不会重新送审。' }}</small>
        </label>
      </form>
      <template #footer>
        <el-button @click="formDialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="collection-form" :loading="saving">
          {{ editingId ? '保存修改' : '创建作品集' }}
        </el-button>
      </template>
    </el-drawer>

    <el-drawer
      v-model="creatorDialogVisible"
      title="分配共同创作者"
      size="min(600px, 94vw)"
      class="form-drawer"
    >
      <div v-loading="creatorsLoading" class="assignment-dialog">
        <p>{{ creatorCollection?.title }}</p>
        <el-checkbox-group v-model="creatorUserIds" class="creator-option-list">
          <el-checkbox v-for="creator in creatorChoices" :key="creator.id" :value="creator.id">
            <span>{{ creator.displayName || creator.mobile }}</span>
            <small>{{ creator.professionalRoles.map((role) => role.name).join('、') }}</small>
          </el-checkbox>
        </el-checkbox-group>
        <div v-if="!creatorsLoading && creatorChoices.length === 0" class="empty-inline">
          暂无可分配的启用创作者
        </div>
      </div>
      <template #footer>
        <el-button @click="creatorDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="assigning" @click="assignCreators">保存共同创作者</el-button>
      </template>
    </el-drawer>

    <PublicationDialog
      v-model="publicationDialogVisible"
      target-label="作品集"
      :action-label="publicationCollection?.publishStatus === 'OFFLINE' ? '重新上架' : '发布'"
      :loading="publishingId !== null"
      @submit="confirmCollectionPublication"
    />
  </main>
</template>
