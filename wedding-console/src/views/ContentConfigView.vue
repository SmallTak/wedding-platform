<script setup>
import RowActions from '../components/RowActions.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Folder, Pencil, Plus, RefreshCw, Search, Trash2 } from '@lucide/vue'
import { contentConfigApi } from '../api/content'
import { apiErrorMessage, formatDateTime, isVersionConflict, statusTone } from '../utils/content'

const loading = ref(false)
const saving = ref(false)
const deletingId = ref(null)
const categories = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)

const form = reactive({
  version: null,
  name: '',
  description: '',
  sortOrder: 0,
  status: 'ACTIVE',
})

const query = ref('')
const PAGE_SIZE = 20
const page = ref(1)
const items = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  const sorted = [...categories.value].sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
  if (!keyword) return sorted
  return sorted.filter((item) =>
    [item.name, item.description].filter(Boolean).some((value) => value.toLowerCase().includes(keyword)),
  )
})
const pagedItems = computed(() => items.value.slice((page.value - 1) * PAGE_SIZE, page.value * PAGE_SIZE))
const activeCount = computed(() => categories.value.filter(item => item.status === 'ACTIVE').length)
const dialogTitle = computed(() => `${editingId.value ? '编辑' : '新建'}分类`)

onMounted(loadData)

async function loadData() {
  loading.value = true
  try {
    const { data } = await contentConfigApi.categories()
    categories.value = data
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '作品分类加载失败'))
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    version: null,
    name: '',
    description: '',
    sortOrder: 0,
    status: 'ACTIVE',
  })
}

function openCreateDialog() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

function openEditDialog(item) {
  editingId.value = item.id
  Object.assign(form, {
    version: item.version,
    name: item.name,
    description: item.description || '',
    sortOrder: item.sortOrder,
    status: item.status,
  })
  dialogVisible.value = true
}

async function saveItem() {
  if (!form.name.trim()) {
    ElMessage.warning('请输入分类名称')
    return
  }
  saving.value = true
  const payload = {
    name: form.name.trim(),
    sortOrder: form.sortOrder,
  }
  payload.description = form.description.trim() || null
  if (editingId.value) {
    payload.version = form.version
    payload.status = form.status
  }

  try {
    if (editingId.value) await contentConfigApi.updateCategory(editingId.value, payload)
    else await contentConfigApi.createCategory(payload)
    dialogVisible.value = false
    ElMessage.success(`分类已${editingId.value ? '更新' : '创建'}`)
    await loadData()
  } catch (error) {
    if (isVersionConflict(error)) {
      dialogVisible.value = false
      await loadData()
    }
    ElMessage.error(apiErrorMessage(error, '保存失败'))
  } finally {
    saving.value = false
  }
}

async function deleteItem(item) {
  try {
    await ElMessageBox.confirm(
      `确认删除分类“${item.name}”？删除后不再出现在配置和作品集选项中。`,
      `删除分类`,
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
  } catch {
    return
  }

  deletingId.value = item.id
  try {
    await contentConfigApi.deleteCategory(item.id, item.version)
    ElMessage.success(`分类已删除`)
    await loadData()
  } catch (error) {
    if (isVersionConflict(error)) await loadData()
    ElMessage.error(apiErrorMessage(error, `分类删除失败`))
  } finally {
    deletingId.value = null
  }
}
function categoryActions(item) {
  return [
    { key: 'edit', label: '编辑分类', shortLabel: '编辑', icon: Pencil, primary: true, onClick: () => openEditDialog(item) },
    { key: 'delete', label: '删除分类', icon: Trash2, danger: true, onClick: () => deleteItem(item) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <section class="management-summary" aria-label="内容配置概览">
      <div><span>分类数量</span><strong>{{ categories.length }}</strong></div>
      <div><span>当前启用</span><strong>{{ activeCount }}</strong></div>
    </section>

    <section class="dashboard-section management-panel">
      <div class="management-toolbar">
        <h2 class="category-heading"><Folder :size="18" />作品分类</h2>
        <div class="table-search">
          <Search :size="17" />
          <input v-model="query" type="search" placeholder="搜索分类名称或说明" aria-label="搜索作品分类" @input="page = 1" />
        </div>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" title="刷新" @click="loadData">
            <RefreshCw :size="17" />
          </button>
          <button class="primary-command compact-command" type="button" @click="openCreateDialog()">
            <Plus :size="17" />新建分类
          </button>
        </div>
      </div>

      <div
        class="management-table config-management-table"
        role="table"
        aria-label="作品分类"
      >
        <div class="management-row management-table-head" role="row">
          <span>名称</span><span>说明</span><span>排序</span><span>状态</span><span>最后更新</span><span>操作</span>
        </div>
        <article v-for="item in pagedItems" :key="item.id" class="management-row" role="row">
          <div class="primary-cell" data-label="名称">
            <strong>{{ item.name }}</strong>
            <small>{{ item.status === 'ACTIVE' ? '启用中' : '已停用' }}</small>
          </div>
          <span class="description-cell" data-label="说明">
            {{ item.description || '未填写说明' }}
          </span>
          <span data-label="排序">{{ item.sortOrder }}</span>
          <span data-label="状态" :class="['state-chip', statusTone(item.status)]">
            {{ item.status === 'ACTIVE' ? '启用' : '停用' }}
          </span>
          <time data-label="最后更新">{{ formatDateTime(item.updatedAt) }}</time>
          <RowActions :label="item.name" :actions="categoryActions(item)" :busy="deletingId === item.id" />
        </article>
        <EmptyState v-if="!loading && items.length === 0" text="暂无作品分类" />
      </div>
      <el-pagination
        v-if="items.length > PAGE_SIZE"
        class="management-pagination"
        background
        layout="prev, pager, next"
        :pager-count="5"
        :current-page="page"
        :page-size="PAGE_SIZE"
        :total="items.length"
        @current-change="page = $event"
      />
    </section>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="540px" class="management-dialog">
      <form id="config-form" class="dialog-form" @submit.prevent="saveItem">
        <label>名称<el-input v-model="form.name" maxlength="100" show-word-limit /></label>
        <label>
          分类说明
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="500" show-word-limit />
        </label>
        <label>
          排序值
          <el-input-number v-model="form.sortOrder" :min="0" :max="999999" controls-position="right" />
        </label>
        <fieldset v-if="editingId">
          <legend>使用状态</legend>
          <el-radio-group v-model="form.status">
            <el-radio-button value="ACTIVE">启用</el-radio-button>
            <el-radio-button value="DISABLED">停用</el-radio-button>
          </el-radio-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="config-form" :loading="saving">
          {{ editingId ? '保存修改' : '确认创建' }}
        </el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.category-heading { display: flex; align-items: center; gap: 8px; margin: 0; font-size: 16px; font-weight: 600; }
</style>
