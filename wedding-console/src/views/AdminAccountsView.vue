<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { KeyRound, Pencil, Power, Trash2, UserPlus } from '@lucide/vue'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const tab = ref('accounts')
const loading = ref(false)
const saving = ref(false)
const query = ref('')
const accounts = ref([])
const roles = ref([])
const permissions = ref([])
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const accountDialog = ref(false)
const roleDialog = ref(false)
const accountForm = reactive({ id: null, mobile: '', initialPassword: '', displayName: '', roleIds: [] })
const roleForm = reactive({ id: null, name: '', permissions: [], locked: false })

let searchTimer = null
watch(query, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => { page.value = 1; loadAccounts() }, 300)
})

onMounted(loadData)

/** 并行加载账号、角色与权限点。 */
async function loadData() {
  loading.value = true
  try {
    const [, roleResponse, permissionResponse] = await Promise.all([
      loadAccounts(),
      http.get('/admin/roles'),
      http.get('/admin/permissions'),
    ])
    roles.value = roleResponse.data
    permissions.value = permissionResponse.data
  } catch {
    ElMessage.error('账号管理加载失败')
  } finally {
    loading.value = false
  }
}

/** 按分页与关键词加载后台账号。 */
async function loadAccounts() {
  const { data } = await http.get('/admin/accounts', {
    params: { page: page.value - 1, size: pageSize.value, keyword: query.value.trim() || undefined },
  })
  accounts.value = data.content || []
  total.value = data.totalElements || 0
}

/** 切换分页。 */
function onPageChange(next) { page.value = next; loadAccounts() }
/** 切换每页条数。 */
function onSizeChange(next) { pageSize.value = next; page.value = 1; loadAccounts() }

/** 可分配给账号的角色（不含创作者）。 */
function assignableRoles() {
  return roles.value.filter((role) => role.code !== 'CREATOR' && role.code !== 'ADMIN')
}

/** 打开开通账号抽屉。 */
function openCreateAccount() {
  Object.assign(accountForm, { id: null, mobile: '', initialPassword: '', displayName: '', roleIds: [] })
  accountDialog.value = true
}

/** 打开编辑账号抽屉。 */
function openEditAccount(account) {
  Object.assign(accountForm, {
    id: account.id, mobile: account.mobile, initialPassword: '',
    displayName: account.displayName || '', roleIds: account.roles.map((role) => role.id),
  })
  accountDialog.value = true
}

/** 保存账号（开通或编辑）。 */
async function saveAccount() {
  saving.value = true
  try {
    if (accountForm.id) {
      await http.put(`/admin/accounts/${accountForm.id}`, {
        displayName: accountForm.displayName, roleIds: accountForm.roleIds,
      })
      ElMessage.success('账号已更新')
    } else {
      await http.post('/admin/accounts', accountForm)
      ElMessage.success('账号已开通，首次登录须修改密码')
    }
    accountDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error.response?.data?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

/** 启用/停用账号。 */
async function toggleStatus(account) {
  const status = account.accountStatus === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  const action = status === 'ACTIVE' ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(`确定${action}“${account.displayName || account.mobile}”吗？`, `${action}账号`, {
      confirmButtonText: action, cancelButtonText: '取消', type: 'warning',
    })
    await http.patch(`/admin/accounts/${account.id}/status`, { status })
    ElMessage.success(`账号已${action}`)
    await loadAccounts()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.response?.data?.message || `${action}失败`)
  }
}

/** 重置账号密码。 */
async function resetPassword(account) {
  try {
    const { value } = await ElMessageBox.prompt('设置新的初始密码，下次登录时必须修改。', '重置密码', {
      confirmButtonText: '确认重置', cancelButtonText: '取消', inputType: 'password',
      inputPattern: /^.{8,72}$/, inputErrorMessage: '密码长度需要为 8 至 72 位',
    })
    await http.post(`/admin/accounts/${account.id}/reset-password`, { initialPassword: value })
    ElMessage.success('密码已重置')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error('密码重置失败')
  }
}

/** 删除账号。 */
async function deleteAccount(account) {
  try {
    await ElMessageBox.confirm(`确认删除“${account.displayName || account.mobile}”？该账号将立即无法登录。`, '删除账号', {
      confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning',
    })
    await http.delete(`/admin/accounts/${account.id}`)
    ElMessage.success('账号已删除')
    await loadData()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.response?.data?.message || '删除失败')
  }
}

/** 组装账号行操作，自己不显示停用/删除。 */
function accountActions(account) {
  const actions = [
    { key: 'edit', label: '编辑账号与角色', shortLabel: '编辑', icon: Pencil, primary: true, onClick: () => openEditAccount(account) },
    { key: 'password', label: '重置密码', icon: KeyRound, onClick: () => resetPassword(account) },
  ]
  if (account.id !== auth.user?.id) {
    actions.push(
      { key: 'status', label: account.accountStatus === 'ACTIVE' ? '停用账号' : '启用账号', icon: Power, onClick: () => toggleStatus(account) },
      { key: 'delete', label: '删除账号', icon: Trash2, danger: true, onClick: () => deleteAccount(account) },
    )
  }
  return actions
}

/** 打开新建角色抽屉。 */
function openCreateRole() {
  Object.assign(roleForm, { id: null, name: '', permissions: [], locked: false })
  roleDialog.value = true
}

/** 打开编辑角色抽屉。 */
function openEditRole(role) {
  Object.assign(roleForm, { id: role.id, name: role.name, permissions: [...role.permissions], locked: role.locked })
  roleDialog.value = true
}

/** 保存角色。 */
async function saveRole() {
  saving.value = true
  try {
    if (roleForm.id) await http.put(`/admin/roles/${roleForm.id}`, roleForm)
    else await http.post('/admin/roles', roleForm)
    ElMessage.success('角色已保存')
    roleDialog.value = false
    await loadData()
  } catch (error) {
    ElMessage.error(error.response?.data?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

/** 删除角色。 */
async function deleteRole(role) {
  try {
    await ElMessageBox.confirm(`确认删除角色“${role.name}”吗？`, '删除角色', {
      confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning',
    })
    await http.delete(`/admin/roles/${role.id}`)
    ElMessage.success('角色已删除')
    await loadData()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.response?.data?.message || '删除失败')
  }
}

/** 组装角色行操作，内置角色不可删、超级管理员不可改。 */
function roleActions(role) {
  const actions = []
  if (!role.locked) {
    actions.push({ key: 'edit', label: '编辑角色与权限', shortLabel: '编辑', icon: Pencil, primary: true, onClick: () => openEditRole(role) })
  }
  if (!role.builtin) {
    actions.push({ key: 'delete', label: '删除角色', icon: Trash2, danger: true, onClick: () => deleteRole(role) })
  }
  return actions
}

/** 权限点名称。 */
function permissionName(resource) {
  return permissions.value.find((item) => item.resource === resource)?.name || resource
}

/** 格式化日期。 */
function formatDate(value) {
  return value ? new Intl.DateTimeFormat('zh-CN').format(new Date(value)) : '-'
}
</script>

<template>
  <main class="dashboard-content management-content account-content" v-loading="loading">
    <section class="dashboard-section management-panel account-section">
      <div class="management-toolbar">
        <el-tabs v-model="tab" class="account-tabs">
          <el-tab-pane label="账号列表" name="accounts" />
          <el-tab-pane label="角色管理" name="roles" />
        </el-tabs>
        <TableSearch v-if="tab === 'accounts'" v-model="query" placeholder="搜索姓名、手机号或角色" aria-label="搜索后台账号" />
        <div class="toolbar-commands">
          <button v-if="tab === 'accounts'" class="primary-command compact-command" type="button" @click="openCreateAccount">
            <UserPlus :size="17" />开通账号
          </button>
          <button v-else class="primary-command compact-command" type="button" @click="openCreateRole">
            <UserPlus :size="17" />新建角色
          </button>
        </div>
      </div>

      <div v-if="tab === 'accounts'" class="creator-table" role="table" aria-label="后台账号">
        <div class="creator-row creator-table-head" role="row">
          <span>账号</span><span>角色</span><span>状态</span><span>最近登录</span><span>开通时间</span><span>操作</span>
        </div>
        <article v-for="account in accounts" :key="account.id" class="creator-row" role="row">
          <div class="creator-identity" data-label="账号">
            <span>{{ (account.displayName || account.mobile).slice(0, 1) }}</span>
            <div><strong>{{ account.displayName || '未填写姓名' }}</strong><small>{{ account.mobile }}</small></div>
          </div>
          <div class="role-list" data-label="角色">
            <span v-for="role in account.roles" :key="role.id">{{ role.name }}</span>
            <span v-if="!account.roles.length">未分配</span>
          </div>
          <span data-label="状态" :class="['account-state', { disabled: account.accountStatus !== 'ACTIVE' }]">
            {{ account.accountStatus === 'ACTIVE' ? '正常' : '已停用' }}
          </span>
          <time data-label="最近登录">{{ formatDate(account.lastLoginAt) }}</time>
          <time data-label="开通时间">{{ formatDate(account.createdAt) }}</time>
          <RowActions :label="account.displayName || account.mobile" :actions="accountActions(account)" />
        </article>
        <EmptyState v-if="!loading && accounts.length === 0" text="暂无匹配的后台账号" />
      </div>
      <el-pagination
        v-if="tab === 'accounts' && total > 0"
        class="management-pagination" background layout="total, sizes, prev, pager, next"
        :pager-count="5" :page-sizes="[10, 20, 50]" :current-page="page" :page-size="pageSize" :total="total"
        @current-change="onPageChange" @size-change="onSizeChange"
      />

      <div v-if="tab === 'roles'" class="creator-table" role="table" aria-label="角色管理">
        <div class="creator-row creator-table-head" role="row">
          <span>角色</span><span>权限</span><span>账号数</span><span>类型</span><span>编码</span><span>操作</span>
        </div>
        <article v-for="role in roles" :key="role.id" class="creator-row" role="row">
          <div class="creator-identity" data-label="角色">
            <span>{{ role.name.slice(0, 1) }}</span>
            <div><strong>{{ role.name }}</strong><small>{{ role.locked ? '权限锁定' : '可维护' }}</small></div>
          </div>
          <div class="role-list" data-label="权限">
            <span v-for="resource in role.permissions" :key="resource">{{ permissionName(resource) }}</span>
            <span v-if="!role.permissions.length">无权限</span>
          </div>
          <span data-label="账号数">{{ role.userCount }}</span>
          <span data-label="类型">{{ role.builtin ? '内置' : '自定义' }}</span>
          <span data-label="编码">{{ role.code }}</span>
          <RowActions :label="role.name" :actions="roleActions(role)" />
        </article>
        <EmptyState v-if="!loading && roles.length === 0" text="暂无角色" />
      </div>
    </section>

    <el-drawer v-model="accountDialog" :title="accountForm.id ? '编辑后台账号' : '开通后台账号'" size="min(520px, 94vw)" class="form-drawer account-dialog">
      <form id="admin-account-form" class="dialog-form" @submit.prevent="saveAccount">
        <label>手机号（登录账号）<el-input v-model="accountForm.mobile" maxlength="11" inputmode="numeric" :disabled="Boolean(accountForm.id)" required /></label>
        <label v-if="!accountForm.id">初始密码<el-input v-model="accountForm.initialPassword" type="password" minlength="8" maxlength="72" show-password required /></label>
        <label>姓名<el-input v-model="accountForm.displayName" maxlength="100" placeholder="可选" /></label>
        <fieldset>
          <legend>角色</legend>
          <el-checkbox-group v-model="accountForm.roleIds">
            <el-checkbox v-for="role in assignableRoles()" :key="role.id" :value="role.id">{{ role.name }}</el-checkbox>
          </el-checkbox-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="accountDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="admin-account-form" :loading="saving" :disabled="!accountForm.roleIds.length">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="roleDialog" :title="roleForm.id ? '编辑角色' : '新建角色'" size="min(520px, 94vw)" class="form-drawer account-dialog">
      <form id="admin-role-form" class="dialog-form" @submit.prevent="saveRole">
        <label>角色名称<el-input v-model="roleForm.name" maxlength="100" required /></label>
        <fieldset>
          <legend>权限（菜单与接口同步生效）</legend>
          <el-checkbox-group v-model="roleForm.permissions">
            <el-checkbox v-for="permission in permissions" :key="permission.resource" :value="permission.resource">
              {{ permission.name }}
            </el-checkbox>
          </el-checkbox-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="admin-role-form" :loading="saving">保存</el-button>
      </template>
    </el-drawer>
  </main>
</template>

<style scoped>
.creator-table > .empty-state {
  background: var(--surface);
}
</style>
