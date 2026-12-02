<script setup>
import RowActions from './RowActions.vue'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, ArrowUp, ExternalLink, Plus, RefreshCw, Save, X } from '@lucide/vue'
import { homepageApi } from '../api/operations'
import { apiErrorMessage, isVersionConflict } from '../utils/content'
import { categoryPath } from '../utils/categories'

const loading = ref(true)
const saving = ref(false)
const error = ref('')
const version = ref(null)
const groups = ref([])
const categories = ref([])
const selectedId = ref('')
const savedJson = ref('[]')
const savedGroups = ref(new Set())
const savedItems = ref(new Set())
const dirty = computed(() => version.value !== null && JSON.stringify(groups.value) !== savedJson.value)
const selectedGroup = computed(() => groups.value.find((group) => group.id === selectedId.value))
const selectedIndex = computed(() => groups.value.findIndex((group) => group.id === selectedId.value))
const itemCategories = computed(() => categories.value.filter(category => category.selectable !== false &&
  selectedGroup.value?.categoryIds.includes(category.id)))
function linkItem(item) {
  const category = categories.value.find(category => category.id === item.categoryId)
  if (category) item.label = category.name
}
function linkGroup() {}

function applySettings(data) {
  version.value = data.version
  groups.value = data.groups
  categories.value = data.categories
  savedJson.value = JSON.stringify(data.groups)
  savedGroups.value = new Set(data.groups.map((group) => group.id))
  savedItems.value = new Set(data.groups.flatMap((group) => group.options.map((item) => item.id)))
  if (!data.groups.some((group) => group.id === selectedId.value)) selectedId.value = data.groups[0]?.id || ''
}

async function confirmDiscard() {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('服务配置尚未发布，继续会丢失本次修改。', '保留未发布的修改？', {
      confirmButtonText: '放弃修改', cancelButtonText: '继续编辑', type: 'warning',
    })
    return true
  } catch { return false }
}

async function load() {
  if (saving.value || !(await confirmDiscard())) return
  loading.value = true
  error.value = ''
  try { applySettings((await homepageApi.services()).data) }
  catch (failure) { error.value = apiErrorMessage(failure, '服务配置加载失败，请重试') }
  finally { loading.value = false }
}

function addGroup() {
  const group = { id: crypto.randomUUID(), label: '', english: '', description: '', visible: true, categoryIds: [], options: [] }
  groups.value.push(group)
  selectedId.value = group.id
}

function addItem() {
  selectedGroup.value.options.push({ id: crypto.randomUUID(), label: '', value: 'OTHER', visible: true })
}

function cancelNewGroup() {
  groups.value.splice(selectedIndex.value, 1)
  selectedId.value = groups.value[0]?.id || ''
}

function move(list, index, delta) {
  if (saving.value || index + delta < 0 || index + delta >= list.length) return
  const [item] = list.splice(index, 1)
  list.splice(index + delta, 0, item)
}

async function publish() {
  if (loading.value || saving.value || version.value === null) return
  error.value = ''
  for (const group of groups.value) {
    if (!group.label.trim() || !group.description.trim() || group.options.some((item) => !item.label.trim())) {
      selectedId.value = group.id
      error.value = '请补齐板块名称、介绍和服务项目名称后再发布。'
      return
    }
  }
  saving.value = true
  try {
    const { data } = await homepageApi.updateServices({ version: version.value, groups: JSON.parse(JSON.stringify(groups.value)) })
    applySettings(data)
    ElMessage.success('服务配置已发布，官网已更新')
  } catch (failure) {
    error.value = isVersionConflict(failure)
      ? '其他管理员已更新配置。本次修改仍保留，请先复制需要保留的内容，再重新加载最新配置。'
      : apiErrorMessage(failure, '发布失败，修改已保留，请稍后重试')
  } finally { saving.value = false }
}

function beforeUnload(event) {
  if (dirty.value || saving.value) { event.preventDefault(); event.returnValue = '' }
}
onMounted(() => { load(); window.addEventListener('beforeunload', beforeUnload) })
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))
onBeforeRouteLeave(async () => saving.value ? false : confirmDiscard())
function groupActions() {
  return [
    { key: 'up', label: '板块上移', icon: ArrowUp, disabled: selectedIndex.value === 0, onClick: () => move(groups.value, selectedIndex.value, -1) },
    { key: 'down', label: '板块下移', icon: ArrowDown, disabled: selectedIndex.value === groups.value.length - 1, onClick: () => move(groups.value, selectedIndex.value, 1) },
    { key: 'cancel', label: '取消新增板块', icon: X, danger: true, visible: !savedGroups.value.has(selectedGroup.value.id), onClick: cancelNewGroup },
  ]
}
function itemActions(item, index) {
  return [
    { key: 'up', label: '上移项目', icon: ArrowUp, disabled: index === 0, onClick: () => move(selectedGroup.value.options, index, -1) },
    { key: 'down', label: '下移项目', icon: ArrowDown, disabled: index === selectedGroup.value.options.length - 1, onClick: () => move(selectedGroup.value.options, index, 1) },
    { key: 'cancel', label: '取消新增', icon: X, danger: true, visible: !savedItems.value.has(item.id), onClick: () => selectedGroup.value.options.splice(index, 1) },
  ]
}
</script>

<template>
  <section class="dashboard-section management-panel service-catalog-panel" aria-labelledby="service-catalog-title" :aria-busy="loading || saving">
    <div class="management-toolbar service-catalog-toolbar">
      <div class="homepage-panel-title">
        <strong id="service-catalog-title">服务板块</strong>
        <span>{{ groups.filter((group) => group.visible).length }} 个展示中 · {{ dirty ? '有未发布修改' : '已保存' }}</span>
      </div>
      <div class="toolbar-commands">
        <a class="secondary-command compact-command" href="/#works" target="_blank" rel="noopener"><ExternalLink :size="16" />查看官网</a>
        <button class="secondary-command compact-command" type="button" :disabled="loading || saving" @click="load"><RefreshCw :size="16" />重新加载服务</button>
        <button class="primary-command compact-command" type="button" :disabled="loading || saving || !dirty" @click="publish"><Save :size="16" />{{ saving ? '正在发布' : '发布服务配置' }}</button>
      </div>
    </div>
    <p class="service-catalog-help">编辑后点击「发布服务配置」更新官网。已发布的板块和项目可隐藏并随时恢复；隐藏不会删除已有案例。</p>
    <p v-if="error" class="service-catalog-error" role="alert">{{ error }}</p>
    <p v-if="loading" role="status" class="empty-table">正在加载服务配置…</p>
    <div v-else-if="version !== null" class="service-catalog-layout">
      <aside class="service-catalog-nav" aria-label="选择服务板块">
        <button v-for="(group, index) in groups" :key="group.id" type="button" :class="{ active: selectedId === group.id }" :aria-pressed="selectedId === group.id" :disabled="saving" @click="selectedId = group.id">
          <span>{{ String(index + 1).padStart(2, '0') }} · {{ group.label || '新板块' }}</span>
          <small>{{ group.visible ? '展示中' : '已隐藏' }} · {{ group.options.filter((item) => item.visible).length }} 项</small>
        </button>
        <button class="add-service-group" type="button" :disabled="saving || groups.length >= 20" @click="addGroup"><Plus :size="16" />新增板块</button>
      </aside>
      <div v-if="selectedGroup" class="service-catalog-editor">
        <div class="service-editor-heading">
          <h3>{{ selectedGroup.label || '新板块' }}</h3>
          <RowActions :label="selectedGroup.label || '新板块'" :actions="groupActions()" :busy="saving" />
        </div>
        <fieldset class="service-editor-fields" :disabled="saving">
          <label>板块名称<input v-model="selectedGroup.label" maxlength="100" placeholder="例如：商业活动" /></label>
          <label>英文副标题（选填）<input v-model="selectedGroup.english" maxlength="80" placeholder="例如：Business occasions" /></label>
          <label class="service-wide">板块介绍<textarea v-model="selectedGroup.description" rows="3" maxlength="500" placeholder="向客户说明这一类服务适合哪些场合"></textarea></label>
          <label class="service-visibility"><input v-model="selectedGroup.visible" type="checkbox" />在官网展示此板块</label>
          <div class="service-wide service-category-field">
            <label for="service-category-ids">关联案例分类（可多选）</label>
            <el-select id="service-category-ids" v-model="selectedGroup.categoryIds" multiple filterable collapse-tags :max-collapse-tags="2" :disabled="saving" placeholder="选择这个板块对应的作品分类" @change="linkGroup">
              <el-option v-for="category in categories" :key="category.id" :value="category.id" :label="`${categoryPath(category, categories)}${category.status === 'ACTIVE' ? '' : '（已停用）'}`" />
            </el-select>
            <small>板块只展示这里选中的分类。项目关联分类后，名称随分类同步。</small>
          </div>
        </fieldset>
        <div class="service-editor-heading service-items-heading">
          <div><h3>服务项目</h3><p>项目名称随关联分类同步，用来对应官网作品分类。</p></div>
          <button class="secondary-command compact-command" type="button" :disabled="saving || selectedGroup.options.length >= 50" @click="addItem"><Plus :size="16" />新增服务项目</button>
        </div>
        <fieldset v-for="(item, index) in selectedGroup.options" :key="item.id" class="service-item-editor" :disabled="saving">
          <div class="service-item-fields">
            <label>项目名称<input v-model="item.label" maxlength="100" :readonly="Boolean(item.categoryId)" placeholder="例如：开业盛典" /></label>
            <label>关联子分类<el-select v-model="item.categoryId" clearable filterable placeholder="选择后自动同步名称" @change="linkItem(item)"><el-option v-for="category in itemCategories" :key="category.id" :value="category.id" :label="categoryPath(category, categories)" /></el-select></label>
          </div>
          <div class="service-item-commands">
            <label class="service-visibility"><input v-model="item.visible" type="checkbox" />展示项目</label>
            <RowActions :label="item.label || `新项目 ${index + 1}`" :actions="itemActions(item, index)" :busy="saving" />
          </div>
        </fieldset>
        <p v-if="!selectedGroup.options.length" class="service-catalog-help">还没有服务项目，可以新增。板块仍可展示介绍和案例入口。</p>
        <div class="service-publish-footer">
          <span>{{ dirty ? '修改尚未发布' : '当前配置已保存' }}</span>
          <button class="primary-command compact-command" type="button" :disabled="saving || !dirty" @click="publish"><Save :size="16" />{{ saving ? '正在发布' : '发布服务配置' }}</button>
        </div>
      </div>
      <p v-else class="empty-table">点击新增板块，开始配置官网服务。</p>
    </div>
  </section>
</template>

<style scoped>
.service-catalog-panel { padding: 24px; min-width: 0; }
.service-catalog-toolbar { flex-wrap: wrap; gap: 16px; }
.service-catalog-help, .service-category-field small, .service-items-heading p { color: #747a71; font-size: 13px; line-height: 1.8; }
.service-catalog-help { margin: 16px 0 24px; }
.service-catalog-error { padding: 14px; background: #fff2ed; color: #933e2f; border: 1px solid #e9c5b7; font-size: 14px; line-height: 1.8; overflow-wrap: anywhere; }
.service-catalog-layout { display: grid; grid-template-columns: 220px minmax(0, 1fr); gap: 28px; }
.service-catalog-nav { display: flex; flex-direction: column; gap: 8px; align-self: start; }
.service-catalog-nav > button { min-height: 66px; padding: 12px 16px; border: 1px solid #e1e2d9; background: #f8f9f5; text-align: left; cursor: pointer; display: flex; flex-direction: column; gap: 6px; overflow-wrap: anywhere; }
.service-catalog-nav > button.active { border-color: #496a4d; background: #eef3e9; }
.service-catalog-nav small { font-size: 12px; color: #747a71; }
.service-catalog-nav > .add-service-group { flex-direction: row; align-items: center; min-height: 48px; }
.service-catalog-editor { min-width: 0; }
.service-editor-heading { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px; margin-bottom: 20px; }
.service-editor-heading h3 { margin: 0; font-size: 16px; overflow-wrap: anywhere; }
.service-editor-fields, .service-item-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18px; }
.service-editor-fields { margin: 0; padding: 0; border: 0; min-width: 0; }
.service-editor-fields label, .service-item-fields label { display: flex; flex-direction: column; gap: 8px; font-size: 13px; min-width: 0; }
.service-catalog-editor input:not([type="checkbox"]), .service-catalog-editor textarea, .service-catalog-editor select { width: 100%; min-width: 0; min-height: 44px; padding: 10px 12px; color: #2c382c; border: 1px solid #d8ddd1; border-radius: 4px; background: white; font: inherit; }
.service-catalog-editor textarea { resize: vertical; line-height: 1.7; }
.service-wide { grid-column: 1 / -1; }
.service-catalog-editor .service-visibility { display: inline-flex; flex-direction: row; align-items: center; gap: 8px; min-height: 44px; font-size: 13px; }
.service-visibility input { width: 18px; height: 18px; accent-color: #496a4d; }
.service-category-field { display: flex; flex-direction: column; gap: 8px; }
.service-category-field > label { font-size: 13px; }
.service-category-field :deep(.el-select__wrapper) { min-height: 44px; }
.service-items-heading { margin-top: 32px; margin-bottom: 16px; }
.service-items-heading p { margin: 8px 0 0; }
.service-item-editor { min-width: 0; margin: 12px 0; padding: 18px; border: 1px solid #e1e2d9; border-radius: 5px; background: #fbfcf9; }
.service-item-commands { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.service-publish-footer { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 14px; border-top: 1px solid #e1e2d9; padding-top: 20px; margin-top: 24px; }
.service-publish-footer span { font-size: 13px; color: #747a71; }
.service-catalog-panel button:disabled { opacity: .5; cursor: not-allowed; }
@media (max-width: 1200px) { .service-catalog-layout { grid-template-columns: minmax(0, 1fr); gap: 24px; } .service-catalog-nav { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 600px) { .service-catalog-panel { padding: 16px; } .service-editor-fields, .service-item-fields { grid-template-columns: minmax(0, 1fr); } .service-item-editor { padding: 12px; } .service-catalog-nav > button { padding: 10px; } }
</style>
