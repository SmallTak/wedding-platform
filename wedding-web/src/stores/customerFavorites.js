import { ref } from 'vue'
import { defineStore } from 'pinia'
import { customerFavoriteApi } from '../api/customer'
import { useCustomerAuthStore } from './customerAuth'

export const useCustomerFavoritesStore = defineStore('customer-favorites', () => {
  const ids = ref([])
  const loaded = ref(false)
  const pending = ref({})
  let inflight = null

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

  function clear() {
    ids.value = []
    loaded.value = false
    pending.value = {}
  }

  return { ids, loaded, pending, refresh, isFavorite, toggle, clear }
})
