import { reactive, watch } from 'vue'
import { session, request, ensureLogin, notify } from './api'

export const favorites = reactive({ ids: [], loaded: false, pending: {} })
let revision = 0, inFlight = null
watch(() => session.generation, () => {
  revision++; inFlight = null; favorites.ids = []; favorites.loaded = false; favorites.pending = {}
}, { flush: 'sync' })
export const isFavorite = id => favorites.ids.includes(Number(id))
export async function refreshFavorites() {
  if (!session.token) return
  if (inFlight) return inFlight
  const ownerGeneration = session.generation, version = revision
  const current = request('/customer/favorites/ids', 'GET', undefined, true).then(ids => {
    if (ownerGeneration === session.generation && version === revision) { favorites.ids = ids; favorites.loaded = true }
  })
  inFlight = current
  try { await current } finally { if (inFlight === current) inFlight = null }
}
export async function setFavorite(id, enabled) {
  id = Number(id)
  if (favorites.pending[id]) return false
  favorites.pending[id] = true
  let ownerGeneration = session.generation
  try {
    await ensureLogin(); ownerGeneration = session.generation; favorites.pending[id] = true
    if (!favorites.loaded) await refreshFavorites()
    if (ownerGeneration !== session.generation) throw new Error('登录状态已变化，请重新操作')
    const next = enabled ?? !isFavorite(id)
    revision++
    await request(`/customer/favorites/${id}`, next ? 'PUT' : 'DELETE', undefined, true)
    if (ownerGeneration !== session.generation) return false
    revision++
    favorites.ids = next ? [...new Set([...favorites.ids, id])] : favorites.ids.filter(value => value !== id)
    notify(next ? '已收藏，可在“我的”查看' : '已取消收藏')
    return true
  } catch (e) { notify(e); return false } finally { if (ownerGeneration === session.generation) delete favorites.pending[id] }
}
