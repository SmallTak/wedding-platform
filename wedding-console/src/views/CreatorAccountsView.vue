<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { KeyRound, Pencil, Power, Search, Trash2, UserPlus } from '@lucide/vue'
import http from '../api/http'

const loading = ref(false)
const saving = ref(false)
const deletingId = ref(null)
const dialogVisible = ref(false)
const roleDialogVisible = ref(false)
const query = ref('')
const creators = ref([])
const professionalRoles = ref([])
const form = reactive({ mobile: '', initialPassword: '', displayName: '', professionalRoleIds: [] })
const roleForm = reactive({ id: null, version: null, name: '', professionalRoleIds: [] })

const page = ref(1)
const pageSize = ref(20)
const total = ref(0)


let searchTimer = null
watch(query, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => { page.value = 1; loadCreators() }, 300)
})

/**
 * 切换创作者分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onPageChange(next) {
  page.value = next
  loadCreators()
}
/**
 * 切换每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onSizeChange(next) {
  pageSize.value = next
  page.value = 1
  loadCreators()
}

onMounted(loadData)

/**
 * 并行加载创作者分页与职业角色选项（页面首次数据）。
 * @returns {Promise<void>}
 */
async function loadData() {
  loading.value = true
  try {
    const [, roleResponse] = await Promise.all([
      loadCreators(),
      http.get('/admin/professional-roles'),
    ])
    professionalRoles.value = roleResponse.data
  } catch {
    ElMessage.error('创作者账号加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 按当前分页与关键词（防抖搜索）加载创作者账号列表。
 * @returns {Promise<void>}
 */
async function loadCreators() {
  const { data } = await http.get('/admin/creators', {
    params: {
      page: page.value - 1,
      size: pageSize.value,
      keyword: query.value.trim() || undefined,
    },
  })
  creators.value = data.content || []
  total.value = data.totalElements || 0
}

/**
 * 打开开通创作者账号弹窗并清空表单。
 */
function openCreateDialog() {
  Object.assign(form, { mobile: '', initialPassword: '', displayName: '', professionalRoleIds: [] })
  dialogVisible.value = true
}

/**
 * 打开职业角色调整弹窗并回填该创作者已选角色。
 * @param {Object} creator 目标创作者
 */
function openRoleDialog(creator) {
  Object.assign(roleForm, {
    id: creator.id,
    version: creator.version,
    name: creator.displayName || creator.mobile,
    professionalRoleIds: creator.professionalRoles.map((role) => role.id),
  })
  roleDialogVisible.value = true
}

/**
 * 保存职业角色调整（至少选一个），成功后就地更新列表中的该行。
 * @returns {Promise<void>}
 */
async function saveRoles() {
  if (!roleForm.professionalRoleIds.length) {
    ElMessage.warning('请至少选择一个职业角色')
    return
  }
  saving.value = true
  try {
    const { data } = await http.put(`/admin/creators/${roleForm.id}/professional-roles`, {
      version: roleForm.version,
      professionalRoleIds: roleForm.professionalRoleIds,
    })
    const index = creators.value.findIndex((item) => item.id === data.id)
    if (index >= 0) creators.value[index] = data
    roleDialogVisible.value = false
    ElMessage.success('职业角色已更新')
  } catch {
    ElMessage.error('职业角色更新失败，请重新加载后再试')
  } finally {
    saving.value = false
  }
}

/**
 * 开通创作者账号，成功后把新账号插入列表头部；手机号已存在时单独提示。
 * @returns {Promise<void>}
 */
async function createCreator() {
  saving.value = true
  try {
    const { data } = await http.post('/admin/creators', form)
    creators.value.unshift(data)
    dialogVisible.value = false
    ElMessage.success('创作者账号已开通')
  } catch (error) {
    const code = error.response?.data?.code
    ElMessage.error(code === 'MOBILE_EXISTS' ? '该手机号已存在' : (error.response?.data?.message || '账号开通失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 确认后启用/停用创作者账号，并就地同步列表行状态。
 * @param {Object} creator 目标创作者
 * @returns {Promise<void>}
 */
async function toggleStatus(creator) {
  const status = creator.accountStatus === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  const action = status === 'ACTIVE' ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(`确定${action}“${creator.displayName || creator.mobile}”吗？`, `${action}账号`, {
      confirmButtonText: action,
      cancelButtonText: '取消',
      type: status === 'ACTIVE' ? 'success' : 'warning',
    })
    const { data } = await http.patch(`/admin/creators/${creator.id}/status`, { status })
    Object.assign(creator, data)
    ElMessage.success(`账号已${action}`)
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(`${action}失败`)
  }
}

/**
 * 弹窗输入新初始密码（8–72 位）后重置，创作者下次登录必须修改。
 * @param {Object} creator 目标创作者
 * @returns {Promise<void>}
 */
async function resetPassword(creator) {
  try {
    const { value } = await ElMessageBox.prompt('设置新的初始密码，创作者下次登录时必须修改。', '重置密码', {
      confirmButtonText: '确认重置',
      cancelButtonText: '取消',
      inputType: 'password',
      inputPattern: /^.{8,72}$/,
      inputErrorMessage: '密码长度需要为 8 至 72 位',
    })
    const { data } = await http.post(`/admin/creators/${creator.id}/reset-password`, { initialPassword: value })
    Object.assign(creator, data)
    ElMessage.success('密码已重置')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error('密码重置失败')
  }
}

/**
 * 确认后删除创作者账号（立即无法登录、历史记录保留），版本冲突时刷新列表。
 * @param {Object} creator 目标创作者
 * @returns {Promise<void>}
 */
async function deleteCreator(creator) {
  const label = creator.displayName || creator.mobile
  try {
    await ElMessageBox.confirm(
      `确认删除“${label}”？该账号将立即无法登录，但历史作品集和审计记录会保留。`,
      '删除创作者账号',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
  } catch {
    return
  }

  deletingId.value = creator.id
  try {
    await http.delete(`/admin/creators/${creator.id}`, { params: { version: creator.version } })
    creators.value = creators.value.filter((item) => item.id !== creator.id)
    ElMessage.success('创作者账号已删除')
  } catch (error) {
    const code = error.response?.data?.code
    if (code === 'CREATOR_VERSION_CONFLICT') await loadData()
    ElMessage.error(code === 'CREATOR_VERSION_CONFLICT'
      ? '账号已被其他人修改，请刷新后重试'
      : (error.response?.data?.message || '创作者账号删除失败'))
  } finally {
    deletingId.value = null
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
 * 组装创作者行操作（调角色/重置密码/启停/删除）。
 * @param {Object} creator 创作者对象
 * @returns {Array} 行操作配置数组
 */
function creatorActions(creator) {
  return [
    { key: 'roles', label: '调整职业角色', shortLabel: '调整角色', icon: Pencil, primary: true, onClick: () => openRoleDialog(creator) },
    { key: 'password', label: '重置密码', icon: KeyRound, onClick: () => resetPassword(creator) },
    { key: 'status', label: creator.accountStatus === 'ACTIVE' ? '停用账号' : '启用账号', icon: Power, onClick: () => toggleStatus(creator) },
    { key: 'delete', label: '删除账号', icon: Trash2, danger: true, onClick: () => deleteCreator(creator) },
  ]
}

</script>

<template>
  <main class="dashboard-content management-content account-content" v-loading="loading">


    <section class="dashboard-section management-panel account-section">
      <div class="management-toolbar">
        <TableSearch v-model="query" placeholder="搜索姓名、手机号或职业" aria-label="搜索创作者" />
        <div class="toolbar-commands">
          <button class="primary-command compact-command" type="button" @click="openCreateDialog">
            <UserPlus :size="17" />开通账号
          </button>
        </div>
      </div>

      <div class="creator-table" role="table" aria-label="创作者账号">
        <div class="creator-row creator-table-head" role="row">
          <span>创作者</span><span>职业角色</span><span>首次登录</span><span>状态</span><span>开通时间</span><span>操作</span>
        </div>
        <article v-for="creator in creators" :key="creator.id" class="creator-row" role="row">
          <div class="creator-identity" data-label="创作者">
            <img loading="lazy" v-if="creator.avatarPath" :src="creator.avatarPath" alt="" />
            <span v-else>{{ (creator.displayName || creator.mobile).slice(0, 1) }}</span>
            <div><strong :title="creator.displayName || ''">{{ creator.displayName || '未填写姓名' }}</strong><small>{{ creator.mobile }}</small></div>
          </div>
          <div class="role-list" data-label="职业角色">
            <span v-for="role in creator.professionalRoles" :key="role.id">{{ role.name }}</span>
          </div>
          <span data-label="首次登录" :class="['setup-state', { complete: !creator.setupRequired }]">
            {{ creator.setupRequired ? '待完成' : '已完成' }}
          </span>
          <span data-label="状态" :class="['account-state', { disabled: creator.accountStatus !== 'ACTIVE' }]">
            {{ creator.accountStatus === 'ACTIVE' ? '正常' : '已停用' }}
          </span>
          <time data-label="开通时间">{{ formatDate(creator.createdAt) }}</time>
          <RowActions :label="creator.displayName || creator.mobile" :actions="creatorActions(creator)" :busy="deletingId === creator.id" />
        </article>
        <EmptyState v-if="!loading && creators.length === 0" text="暂无匹配的创作者账号" />
      </div>
      <el-pagination
        v-if="total > 0"
        class="management-pagination"
        background
        layout="total, sizes, prev, pager, next"
        :pager-count="5"
        :page-sizes="[10, 20, 50]"
        :current-page="page"
        :page-size="pageSize"
        :total="total"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </section>

    <el-drawer v-model="dialogVisible" title="开通创作者账号" size="min(520px, 94vw)" class="form-drawer account-dialog">
      <form id="creator-form" class="dialog-form" @submit.prevent="createCreator">
        <label>手机号<el-input v-model="form.mobile" maxlength="11" inputmode="numeric" required /></label>
        <label>初始密码<el-input v-model="form.initialPassword" type="password" minlength="8" maxlength="72" show-password required /></label>
        <label>姓名<el-input v-model="form.displayName" maxlength="100" placeholder="可由创作者首次登录时补充" /></label>
        <fieldset>
          <legend>职业角色</legend>
          <el-checkbox-group v-model="form.professionalRoleIds">
            <el-checkbox v-for="role in professionalRoles" :key="role.id" :value="role.id">{{ role.name }}</el-checkbox>
          </el-checkbox-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="creator-form" :loading="saving" :disabled="form.professionalRoleIds.length === 0">确认开通</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="roleDialogVisible" title="调整职业角色" size="min(520px, 94vw)" class="form-drawer account-dialog">
      <form id="creator-role-form" class="dialog-form" @submit.prevent="saveRoles">
        <p>{{ roleForm.name }}</p>
        <fieldset>
          <legend>职业角色</legend>
          <el-checkbox-group v-model="roleForm.professionalRoleIds">
            <el-checkbox v-for="role in professionalRoles" :key="role.id" :value="role.id">{{ role.name }}</el-checkbox>
          </el-checkbox-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="creator-role-form" :loading="saving" :disabled="roleForm.professionalRoleIds.length === 0">保存角色</el-button>
      </template>
    </el-drawer>
  </main>
</template>
