import { ref } from 'vue'
import { defineStore } from 'pinia'
import { customerFavoriteApi } from '../api/customer'
import { useCustomerAuthStore } from './customerAuth'

/**
 * 客户收藏 store：缓存已收藏作品集 id 集合，提供刷新、判断与切换收藏，
 * 并用 pending 防止同一作品集重复点击、用 inflight 合并并发刷新。
 */
export const useCustomerFavoritesStore = defineStore('customer-favorites', () => {
  const ids = ref([])
  const loaded = ref(false)
  const pending = ref({})
  let inflight = null

  /**
   * 刷新已收藏 id 集合：未登录时清空；并发调用合并为同一次请求；失败静默保留旧状态。
   * @returns {Promise|undefined} 正在进行的刷新 Promise，未登录时无返回值
   */
  async function refresh() {
    const auth = useCustomerAuthStore()
    if (!auth.token) {
      ids.value = []
      loaded.value = false
      return
    }
    if (inflight) return inflight
    inflight = customerFavoriteApi.ids()
      .then(({ data }) => {
        ids.value = data.map(Number)
        loaded.value = true
      })
      .catch(() => {})
      .finally(() => { inflight = null })
    return inflight
  }

  /**
   * 判断作品集是否已收藏（id 统一转数字后比较）。
   * @param {number|string} collectionId 作品集 id
   * @returns {boolean} 是否已收藏
   */
  function isFavorite(collectionId) {
    return ids.value.includes(Number(collectionId))
  }

  /** 返回 { ok, favorited }；未登录时返回 { ok:false, needLogin:true } 由调用方引导登录。 */
  async function toggle(collectionId) {
    const auth = useCustomerAuthStore()
    const id = Number(collectionId)
    if (!auth.token) return { ok: false, needLogin: true }
    if (pending.value[id]) return { ok: false }
    pending.value[id] = true
    try {
      if (!loaded.value) await refresh()
      const next = !isFavorite(id)
      if (next) await customerFavoriteApi.add(id)
      else await customerFavoriteApi.remove(id)
      ids.value = next ? [...new Set([...ids.value, id])] : ids.value.filter((value) => value !== id)
      return { ok: true, favorited: next }
    } catch {
      return { ok: false }
    } finally {
      delete pending.value[id]
    }
  }

  /**
   * 清空收藏缓存（id 集合、已加载标记与进行中标记），退出或切换账号时使用。
   */
  function clear() {
    ids.value = []
    loaded.value = false
    pending.value = {}
  }

  return { ids, loaded, pending, refresh, isFavorite, toggle, clear }
})
