import { reactive, watch } from 'vue'
import { session, request, ensureLogin, notify } from './api'

/**
 * 全局收藏状态：ids 已收藏作品 id 列表、loaded 是否已从后端拉取、pending 正在提交的收藏操作（防重复点）。
 */
export const favorites = reactive({ ids: [], loaded: false, pending: {} })
let revision = 0, inFlight = null
watch(() => session.generation, () => {
  revision++; inFlight = null; favorites.ids = []; favorites.loaded = false; favorites.pending = {}
}, { flush: 'sync' })
/**
 * 判断作品是否已收藏（id 统一转 Number 后查全局 ids）。
 * @param {number|string} id 作品 id
 * @returns {boolean} 是否已收藏
 */
export const isFavorite = id => favorites.ids.includes(Number(id))
/**
 * 从后端拉取已收藏 id 列表并同步到全局状态；并发调用复用同一在途请求，期间换号/有新收藏操作时丢弃旧结果。
 * @returns {Promise<void>}
 */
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
/**
 * 收藏/取消收藏作品：先确保登录并补齐收藏列表，再调 PUT/DELETE 接口，成功后本地同步 ids 并提示；pending 防重复点击，期间换号则不写本地。
 * @param {number|string} id 作品 id
 * @param {boolean} [enabled] true 收藏、false 取消，不传则取反当前状态
 * @returns {Promise<boolean>} 是否操作成功
 */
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
