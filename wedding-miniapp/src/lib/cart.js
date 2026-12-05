import { reactive, watch } from 'vue'
import { session, notify } from './api'

// 购物车只存本地，按客户隔离：key 带用户 id，未登录用 guest。
export const cart = reactive({ items: [] })

/**
 * 购物车本地存储 key：按当前用户 id 隔离，未登录时用 guest，避免换号后串车。
 * @returns {string} 如 wedding_cart_123 或 wedding_cart_guest
 */
function storageKey() {
  return `wedding_cart_${session.user?.id || 'guest'}`
}

/**
 * 从本地存储恢复当前账号的购物车；过滤无 productId 的脏数据，并兼容旧版 pointsPrice 字段迁移到 price。
 */
function loadCart() {
  try {
    const saved = uni.getStorageSync(storageKey())
    cart.items = Array.isArray(saved)
      ? saved.filter(item => item && item.productId).map(item => ({ ...item, price: item.price ?? item.pointsPrice ?? 0 }))
      : []
  } catch {
    cart.items = []
  }
}

/**
 * 把当前购物车 items 写入本地存储；写入失败静默忽略，不阻塞加购流程。
 */
function persist() {
  try { uni.setStorageSync(storageKey(), cart.items) } catch {}
}

watch(() => session.generation, loadCart, { flush: 'sync' })
loadCart()

/**
 * 购物车商品总件数（各条目 quantity 之和），供角标/合计展示。
 * @returns {number} 总件数
 */
export function cartCount() {
  return cart.items.reduce((sum, item) => sum + item.quantity, 0)
}

/**
 * 购物车金额合计（元）：单价 × 数量求和后四舍五入到分，避免浮点误差。
 * @returns {number} 合计金额（元，保留两位小数精度）
 */
export function cartTotalAmount() {
  const total = cart.items.reduce((sum, item) => sum + (Number(item.price) || 0) * item.quantity, 0)
  return Math.round(total * 100) / 100
}

/**
 * 金额格式化：把元金额转成两位小数字符串，非法值按 0 处理。
 * @param {number|string} value 金额（元）
 * @returns {string} 如 "12.50"
 */
export function money(value) {
  return (Number(value) || 0).toFixed(2)
}

/**
 * 判断购物车条目是否与给定商品+规格相同（规格都按 null 归一后比较）。
 * @param {object} entry 购物车条目
 * @param {number|string} productId 商品 id
 * @param {number|string|null} variantId 规格 id
 * @returns {boolean} 是否同一商品同一规格
 */
function sameItem(entry, productId, variantId) {
  return entry.productId === productId && (entry.variantId || null) === (variantId || null)
}

/**
 * 加入购物车：已有同商品同规格则累加数量（上限 99）并刷新价格/名称/图片，没有则新增条目；成功后持久化并提示。
 * @param {object} product 商品对象（含 id、name、price、imagePath）
 * @param {number} [quantity] 加入数量，默认 1
 * @param {object|null} [variant] 所选规格，无规格传 null
 * @returns {boolean} 商品无效返回 false，成功返回 true
 */
export function addToCart(product, quantity = 1, variant = null) {
  if (!product?.id) return false
  const variantId = variant?.id || null
  const price = variant ? variant.price : product.price
  const existing = cart.items.find(item => sameItem(item, product.id, variantId))
  if (existing) {
    existing.quantity = Math.min(99, existing.quantity + quantity)
    existing.price = price
    existing.name = product.name
    existing.variantName = variant?.name || existing.variantName || ''
    existing.imagePath = product.imagePath || existing.imagePath
  } else {
    cart.items.push({
      productId: product.id,
      variantId,
      variantName: variant?.name || '',
      name: product.name,
      imagePath: product.imagePath || (product.imagePaths?.[0] || ''),
      price,
      quantity: Math.min(99, Math.max(1, quantity)),
    })
  }
  persist()
  notify('已加入购物车')
  return true
}

/**
 * 设置购物车某条目数量：数量 <1 时直接移除该条目，否则上限 99；改完持久化。
 * @param {number|string} productId 商品 id
 * @param {number} quantity 目标数量
 * @param {number|string|null} [variantId] 规格 id
 */
export function setCartQuantity(productId, quantity, variantId = null) {
  const item = cart.items.find(entry => sameItem(entry, productId, variantId))
  if (!item) return
  if (quantity < 1) {
    cart.items = cart.items.filter(entry => !sameItem(entry, productId, variantId))
  } else {
    item.quantity = Math.min(99, quantity)
  }
  persist()
}

/**
 * 从购物车移除指定商品+规格的条目并持久化。
 * @param {number|string} productId 商品 id
 * @param {number|string|null} [variantId] 规格 id
 */
export function removeFromCart(productId, variantId = null) {
  cart.items = cart.items.filter(entry => !sameItem(entry, productId, variantId))
  persist()
}

/**
 * 清空购物车（下单成功后调用）并持久化空数组。
 */
export function clearCart() {
  cart.items = []
  persist()
}

/**
 * 跳转到购物车页 /pages/cart/index。
 */
export function openCart() {
  uni.navigateTo({ url: '/pages/cart/index' })
}
