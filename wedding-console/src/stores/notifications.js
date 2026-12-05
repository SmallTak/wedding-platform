import { ref } from 'vue'
import { defineStore } from 'pinia'
import { notificationApi } from '../api/operations'

/**
 * 后台未读消息 store：只维护未读计数，供布局导航角标展示。
 */
export const useNotificationStore = defineStore('notifications', () => {
  const unreadCount = ref(0)

  /**
   * 从接口拉取最新未读数并更新角标。
   * @returns {Promise<number>} 最新未读数
   */
  async function refreshUnreadCount() {
    const { data } = await notificationApi.unreadCount()
    unreadCount.value = data.unreadCount
    return unreadCount.value
  }

  /**
   * 直接设置未读数（如列表接口顺带返回时同步），负数与非数字按 0 处理。
   * @param {number|string} value 未读数
   */
  function setUnreadCount(value) {
    unreadCount.value = Math.max(0, Number(value) || 0)
  }

  /**
   * 未读数减一（单条消息标记已读后本地同步），不低于 0。
   */
  function decreaseUnreadCount() {
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }

  return {
    unreadCount,
    refreshUnreadCount,
    setUnreadCount,
    decreaseUnreadCount,
  }
})
