<script setup>
import RowActions from '../components/RowActions.vue'
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowUpRight,
  Bell,
  Check,
  CheckCheck,
  ChevronLeft,
  ChevronRight,
  Images,
  Inbox,
  MessageSquareText,
  RefreshCw,
  ShieldCheck,
} from '@lucide/vue'
import { notificationApi } from '../api/operations'
import { useAuthStore } from '../stores/auth'
import { useNotificationStore } from '../stores/notifications'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const router = useRouter()
const auth = useAuthStore()
const notificationStore = useNotificationStore()
const loading = ref(false)
const saving = ref(false)
const errorMessage = ref('')
const notifications = ref([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const unreadOnly = ref(false)

const typeLabels = {
  COLLECTION_REVIEW_TASK: '作品审核',
  COLLECTION_REVIEW_APPROVED: '作品审核',
  COLLECTION_REVIEW_REJECTED: '作品审核',
  COLLECTION_PARTICIPANT_ADDED: '参与关系',
  COLLECTION_PARTICIPANT_REMOVED: '参与关系',
  COLLECTION_PUBLISHED: '内容发布',
  COLLECTION_OFFLINE: '内容发布',
  CUSTOMER_FEEDBACK_NEW: '客户评价',
  FEEDBACK_APPROVED: '客户评价',
  FEEDBACK_REJECTED: '客户评价',
  FEEDBACK_OFFLINE: '客户评价',
  FEEDBACK_REPLY_SUBMITTED: '评价回复',
  FEEDBACK_REPLY_APPROVED: '评价回复',
  FEEDBACK_REPLY_REJECTED: '评价回复',
  CONSULTATION_NEW: '咨询线索',
}

onMounted(loadNotifications)

watch(unreadOnly, () => {
  page.value = 0
  loadNotifications()
})

/**
 * 分页加载后台站内消息（可只看未读），并用接口返回的未读数同步角标。
 * @returns {Promise<void>}
 */
async function loadNotifications() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await notificationApi.list({
      page: page.value,
      size: 15,
      unreadOnly: unreadOnly.value,
    })
    notifications.value = data.content
    totalPages.value = data.totalPages
    totalElements.value = data.totalElements
    notificationStore.setUnreadCount(data.unreadCount)
  } catch (error) {
    errorMessage.value = apiErrorMessage(error, '站内消息加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 把单条消息标记为已读并同步未读角标；版本冲突时刷新列表并提示重操作。
 * @param {Object} item 消息记录
 * @returns {Promise<boolean>} 是否标记成功（已读或新标记成功为 true）
 */
async function markRead(item) {
  if (item.readAt) return true
  if (saving.value) return false
  saving.value = true
  errorMessage.value = ''
  try {
    const { data } = await notificationApi.markRead(item.id, item.version)
    Object.assign(item, data)
    notificationStore.decreaseUnreadCount()
    if (unreadOnly.value) await loadNotifications()
    return true
  } catch (error) {
    if (error.response?.data?.code === 'USER_NOTIFICATION_VERSION_CONFLICT') {
      await loadNotifications()
      errorMessage.value = '消息状态已变化，请重新操作'
    } else {
      errorMessage.value = apiErrorMessage(error, '消息标记失败')
    }
    return false
  } finally {
    saving.value = false
  }
}

/**
 * 一键把全部消息标记为已读并刷新列表。
 * @returns {Promise<void>}
 */
async function markAllRead() {
  if (!notificationStore.unreadCount || saving.value) return
  saving.value = true
  errorMessage.value = ''
  try {
    await notificationApi.markAllRead()
    notificationStore.setUnreadCount(0)
    await loadNotifications()
  } catch (error) {
    errorMessage.value = apiErrorMessage(error, '全部已读失败')
  } finally {
    saving.value = false
  }
}

/**
 * 打开消息：先标记已读，再按关联业务跳转到对应页面。
 * @param {Object} item 消息记录
 * @returns {Promise<void>}
 */
async function openNotification(item) {
  const read = await markRead(item)
  if (!read) return
  const destination = destinationFor(item)
  if (destination) await router.push(destination)
}

/**
 * 按消息关联类型算跳转目标（创作者去作品集、管理员去审核中心等），无目标返回 null。
 * @param {Object} item 消息记录
 * @returns {Object|null} 路由对象或 null
 */
function destinationFor(item) {
  if (item.relatedType === 'COLLECTION_REVIEW') {
    return auth.user?.accountType === 'CREATOR' ? { name: 'collections' } : { name: 'reviews' }
  }
  if (item.relatedType === 'COLLECTION_REVIEW') {
    return { name: 'reviews' }
  }
  if (item.relatedType === 'COLLECTION') return { name: 'collections' }
  if (item.relatedType === 'FEEDBACK' || item.relatedType === 'FEEDBACK_REPLY') {
    return { name: 'feedback' }
  }
  return null
}

/**
 * 判断是否为已下线的咨询类消息（页面据此隐藏跳转入口）。
 * @param {Object} item 消息记录
 * @returns {boolean} 是否为下线咨询消息
 */
function isRetiredInquiry(item) {
  return item.relatedType === 'INQUIRY' || item.type === 'CONSULTATION_NEW'
}

/**
 * 按消息关联类型返回列表图标组件，默认铃铛。
 * @param {Object} item 消息记录
 * @returns {Object} 图标组件
 */
function iconFor(item) {
  if (item.relatedType === 'COLLECTION_REVIEW') return ShieldCheck
  if (item.relatedType === 'COLLECTION') return Images
  if (item.relatedType === 'FEEDBACK' || item.relatedType === 'FEEDBACK_REPLY') return MessageSquareText
  if (item.relatedType === 'INQUIRY') return Inbox
  return Bell
}

/**
 * 切换消息分页（越界忽略）。
 * @param {number} nextPage 目标页码（0 起）
 */
function changePage(nextPage) {
  if (nextPage < 0 || nextPage >= totalPages.value) return
  page.value = nextPage
  loadNotifications()
}
/**
 * 组装消息行操作（查看相关业务/标为已读），无跳转目标时隐藏查看。
 * @param {Object} item 消息记录
 * @returns {Array} 行操作配置数组
 */
function notificationActions(item) {
  return [
    { key: 'open', label: '查看相关业务', shortLabel: '查看', icon: ArrowUpRight, primary: true, visible: Boolean(destinationFor(item)), onClick: () => openNotification(item) },
    { key: 'read', label: '标记为已读', shortLabel: '标为已读', icon: Check, visible: !item.readAt, onClick: () => markRead(item) },
  ]
}
</script>

<template>
  <main class="dashboard-content management-content notification-content" v-loading="loading">


    <p v-if="errorMessage" class="dashboard-error">{{ errorMessage }}<button class="dashboard-retry" type="button" @click="loadNotifications">重试</button></p>

    <section class="dashboard-section management-panel">
      <div class="section-title-row notification-section-heading">
        <div><p>Messages</p><h2>消息记录</h2></div>
        <div class="notification-toolbar">
          <label>
            <input v-model="unreadOnly" type="checkbox" />
            <span>只看未读</span>
          </label>
          <button
            class="secondary-command"
            type="button"
            :disabled="!notificationStore.unreadCount || saving"
            @click="markAllRead"
          >
            <CheckCheck :size="16" />
            全部已读
          </button>
          <button class="icon-command" type="button" aria-label="刷新消息" title="刷新消息" @click="loadNotifications">
            <RefreshCw :size="17" />
          </button>
        </div>
      </div>

      <div v-if="notifications.length" class="workbench-notification-list">
        <article
          v-for="item in notifications"
          :key="item.id"
          :class="{ unread: !item.readAt }"
        >
          <div class="workbench-notification-icon">
            <component :is="iconFor(item)" :size="18" />
          </div>
          <button class="workbench-notification-body" type="button" @click="openNotification(item)">
            <div>
              <span>{{ typeLabels[item.type] || '系统消息' }}</span>
              <time>{{ formatDateTime(item.createdAt) }}</time>
            </div>
            <h3>{{ item.title }}</h3>
            <p>{{ item.content }}</p>
            <p v-if="isRetiredInquiry(item)">咨询入口已关闭，这条消息只留作记录。</p>
          </button>
          <RowActions class="notification-row-actions" :label="item.title" :actions="notificationActions(item)" :busy="saving" />
        </article>
      </div>
      <div v-else-if="!loading" class="dashboard-empty">
        {{ unreadOnly ? '暂无未读消息' : '暂无站内消息' }}
      </div>

      <nav v-if="totalPages > 1" class="notification-pagination" aria-label="消息分页">
        <button class="icon-command" type="button" aria-label="上一页" :disabled="page === 0" @click="changePage(page - 1)">
          <ChevronLeft :size="17" />
        </button>
        <span>{{ page + 1 }} / {{ totalPages }}</span>
        <button class="icon-command" type="button" aria-label="下一页" :disabled="page + 1 >= totalPages" @click="changePage(page + 1)">
          <ChevronRight :size="17" />
        </button>
      </nav>
    </section>
  </main>
</template>

<style scoped>
.workbench-notification-body p {
  overflow-wrap: anywhere;
}
.workbench-notification-body > div {
  flex-wrap: wrap;
}
</style>
