import { reactive, watch } from 'vue'
import { session, notify } from './api'

// 购物车只存本地，按客户隔离：key 带用户 id，未登录用 guest。
export const cart = reactive({ items: [] })

function storageKey() {
  return `wedding_cart_${session.user?.id || 'guest'}`
}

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

function persist() {
  try { uni.setStorageSync(storageKey(), cart.items) } catch {}
}

watch(() => session.generation, loadCart, { flush: 'sync' })
loadCart()

export function cartCount() {
  return cart.items.reduce((sum, item) => sum + item.quantity, 0)
}

export function cartTotalAmount() {
  const total = cart.items.reduce((sum, item) => sum + (Number(item.price) || 0) * item.quantity, 0)
  return Math.round(total * 100) / 100
}

export function money(value) {
  return (Number(value) || 0).toFixed(2)
}

function sameItem(entry, productId, variantId) {
  return entry.productId === productId && (entry.variantId || null) === (variantId || null)
}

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

export function removeFromCart(productId, variantId = null) {
  cart.items = cart.items.filter(entry => !sameItem(entry, productId, variantId))
  persist()
}

export function clearCart() {
  cart.items = []
  persist()
}

export function openCart() {
  uni.navigateTo({ url: '/pages/cart/index' })
}
