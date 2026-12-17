<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, media, ensureLogin, notify, payShopOrder } from '../../lib/api'
import { addToCart, money } from '../../lib/cart'

const product = ref(null)
const loading = ref(false)
const error = ref('')
const busy = ref(false)
const selectedVariantId = ref(null)
let productId = ''

const swiperCurrent = ref(0)
/**
 * 商品轮播图：优先 imagePaths、否则单图 imagePath；选中带规格图的规格时把规格图提前到首位（见文件内注释）。
 */
const images = computed(() => {
  const item = product.value
  if (!item) return []
  const gallery = item.imagePaths?.length ? item.imagePaths : (item.imagePath ? [item.imagePath] : [])
  const variantImage = selectedVariant.value?.imagePath
  // 选了带规格图的规格时，轮播首图切到规格图，其余主图跟在后面
  if (variantImage) return [variantImage, ...gallery.filter(path => path !== variantImage)]
  return gallery
})
/**
 * 商品详情长图列表（detailImagePaths），无则为空数组。
 */
const detailImages = computed(() => product.value?.detailImagePaths || [])
/**
 * 商品规格列表（variants），无则为空数组。
 */
const variants = computed(() => product.value?.variants || [])
/**
 * 当前选中规格：先按 selectedVariantId 找，找不到时依次兜底为第一个有货在售规格、第一个在售规格、第一个规格。
 */
const selectedVariant = computed(() => {
  if (!variants.value.length) return null
  const picked = variants.value.find(variant => variant.id === selectedVariantId.value)
  if (picked) return picked
  return variants.value.find(variant => variant.status === 'ACTIVE' && variant.stock > 0)
    || variants.value.find(variant => variant.status === 'ACTIVE')
    || variants.value[0]
})
/**
 * 当前展示价格：有规格用规格价，否则用商品价。
 */
const currentPrice = computed(() => selectedVariant.value ? selectedVariant.value.price : product.value?.price)
/**
 * 当前库存：有规格用规格库存，否则用商品库存（缺省 0）。
 */
const currentStock = computed(() => selectedVariant.value ? selectedVariant.value.stock : (product.value?.stock ?? 0))
/**
 * 是否售罄：商品未加载或当前库存 <1 时为 true，禁用加购/立即购买。
 */
const soldOut = computed(() => !product.value || currentStock.value < 1)

/**
 * 按 productId 加载甄选商品详情（/public/shop/products/{id}），失败存 error。
 */
async function load() {
  if (!productId) return
  loading.value = true
  error.value = ''
  try { product.value = await request(`/public/shop/products/${productId}`) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}

/**
 * 预览轮播图：把当前轮播图片转完整地址后调 uni.previewImage，从点击的那张开始。
 * @param {number} index 点击的图片下标
 */
function preview(index) {
  const urls = images.value.map(path => media(path)).filter(Boolean)
  if (!urls.length) return
  uni.previewImage({ current: urls[index] || urls[0], urls })
}

/**
 * 预览详情长图：逻辑同 preview，数据源换成 detailImages。
 * @param {number} index 点击的图片下标
 */
function previewDetail(index) {
  const urls = detailImages.value.map(path => media(path)).filter(Boolean)
  if (!urls.length) return
  uni.previewImage({ current: urls[index] || urls[0], urls })
}

/**
 * 选择规格：仅在售且有库存的规格可选，选中后轮播回到第一张（规格图）。
 * @param {object} variant 被点击的规格
 */
function selectVariant(variant) {
  if (variant.status !== 'ACTIVE' || variant.stock < 1) return
  selectedVariantId.value = variant.id
  swiperCurrent.value = 0
}

/**
 * 把当前商品+选中规格加入购物车（售罄时不处理），数量固定 1。
 */
function addCurrentToCart() {
  if (soldOut.value) return
  addToCart(product.value, 1, selectedVariant.value)
}

// 支付前请求一次订阅授权，支付成功后才能收到订单通知；拒绝也不影响支付。
async function requestSubscribeAuth() {
  // #ifdef MP-WEIXIN
  try {
    const subscription = await request('/customer/shop/notify/subscription', 'GET', null, true)
    if (subscription?.templateId) {
      await new Promise((resolve) => uni.requestSubscribeMessage({
        tmplIds: [subscription.templateId],
        complete: resolve,
      }))
    }
  } catch (e) { /* 授权失败不阻塞下单 */ }
  // #endif
}

/**
 * 立即购买：确保登录→请求订阅授权→单品建单→微信支付；支付成功弹框跳订单详情，建单后支付失败则提示订单已保存可继续付，未建单失败走 toast。
 */
async function buyNow() {
  if (busy.value || soldOut.value) return
  busy.value = true
  let order = null
  try {
    await ensureLogin()
    await requestSubscribeAuth()
    order = await request('/customer/shop/orders', 'POST', {
      items: [{ productId: product.value.id, variantId: selectedVariant.value?.id || null, quantity: 1 }],
    }, true)
    await payShopOrder(order.id)
    uni.showModal({
      title: '支付成功',
      content: `订单 ${order.orderNo} 已支付，赠送积分已到账。`,
      showCancel: false,
      success: () => uni.redirectTo({ url: `/pages/shop-order/index?id=${order.id}` }),
    })
  } catch (e) {
    if (order) {
      uni.showModal({
        title: '订单已生成',
        content: `${e?.message || '支付未完成'}。订单 ${order.orderNo} 已保存，可在「我的订单」继续支付。`,
        showCancel: false,
      })
    } else {
      notify(e)
    }
  } finally { busy.value = false }
}

onLoad((query) => { productId = query.id || ''; load() })
onShow(() => { if (product.value) load() })
onShareAppMessage(() => ({
  title: product.value?.name ? `${product.value.name}｜糖诗甄选` : '糖诗甄选',
  path: `/pages/product/index?id=${productId}`,
}))
</script>

<template>
  <view class="page product-page">
    <view v-if="loading && !product" class="empty">正在准备这件彩妆…</view>
    <view v-else-if="error && !product" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
    <template v-else-if="product">
      <swiper v-if="images.length" class="gallery" :current="swiperCurrent" @change="swiperCurrent = $event.detail.current" :indicator-dots="images.length > 1" indicator-color="rgba(255,255,255,.45)" indicator-active-color="#ffffff" :circular="images.length > 1" :autoplay="images.length > 1" interval="4200">
        <swiper-item v-for="(path, index) in images" :key="path">
          <image :src="media(path)" mode="aspectFill" @tap="preview(index)" />
        </swiper-item>
      </swiper>
      <view v-else class="gallery placeholder">糖诗甄选</view>

      <text v-if="product.subtitle" class="eyebrow">{{ product.subtitle }}</text>
      <text class="title">{{ product.name }}</text>
      <view class="price-row">
        <text class="amount">¥{{ money(currentPrice) }}</text>
        <text class="muted stock">库存 {{ currentStock }}</text>
      </view>
      <text class="muted">可加入购物车或立即支付，微信支付成功后按金额赠送积分。</text>

      <view v-if="variants.length" class="variant-block">
        <text class="variant-label">规格</text>
        <view class="variant-list">
          <text
            v-for="variant in variants"
            :key="variant.id"
            class="variant-chip"
            :class="{ selected: selectedVariant?.id === variant.id, disabled: variant.status !== 'ACTIVE' || variant.stock < 1 }"
            @tap="selectVariant(variant)"
          >{{ variant.name }}</text>
        </view>
      </view>

      <view class="params-block">
        <text class="subtitle">商品参数</text>
        <view v-if="product.categoryName" class="detail-line"><text>分类</text><text>{{ product.categoryName }}</text></view>
        <view v-if="selectedVariant" class="detail-line"><text>规格</text><text>{{ selectedVariant.name }}</text></view>
        <view v-else-if="product.specification" class="detail-line"><text>规格</text><text>{{ product.specification }}</text></view>
        <view class="detail-line"><text>库存</text><text>{{ currentStock }}</text></view>
      </view>

      <view v-if="product.summary" class="block">
        <text class="subtitle">简介</text>
        <text class="terms">{{ product.summary }}</text>
      </view>
      <view v-if="product.description" class="block">
        <text class="subtitle">详情</text>
        <text class="terms">{{ product.description }}</text>
      </view>
      <view v-if="product.usageNote" class="block">
        <text class="subtitle">使用说明</text>
        <text class="terms">{{ product.usageNote }}</text>
      </view>

      <view v-if="detailImages.length" class="detail-gallery">
        <image v-for="(path, index) in detailImages" :key="path" class="detail-image" :src="media(path)" mode="widthFix" @tap="previewDetail(index)" />
      </view>
    </template>

    <view v-if="product" class="buybar">
      <view>
        <text class="buy-points">¥{{ money(currentPrice) }}</text>
        <text class="muted small">微信支付</text>
      </view>
      <view class="buy-actions">
        <button class="secondary add-cart" :disabled="busy || soldOut" @tap="addCurrentToCart">{{ soldOut ? '暂无库存' : '加购物车' }}</button>
        <button class="primary buy-now" :disabled="busy || soldOut" :loading="busy" @tap="buyNow">立即支付</button>
      </view>
    </view>
  </view>
</template>

<style scoped>
.product-page { padding-bottom: calc(150rpx + env(safe-area-inset-bottom)); }
.gallery { height: 750rpx; margin: -40rpx -36rpx 28rpx; background: var(--rule); }
.gallery image { width: 100%; height: 750rpx; display: block; }
.price-row { display: flex; align-items: baseline; gap: 10rpx; margin: 8rpx 0 16rpx; }
.price-row .amount { line-height: 1; }
.price-unit { color: var(--accent); font-size: 14px; }
.stock { margin-left: auto; }
.variant-block { margin-top: 28rpx; }
.variant-label { display: block; color: var(--ink); font-size: 14px; margin-bottom: 12rpx; }
.variant-list { display: flex; flex-wrap: wrap; gap: 12rpx; }
.variant-chip { padding: 12rpx 22rpx; border: 1px solid var(--border); border-radius: 999rpx; font-size: 13px; color: var(--ink); background: var(--card-surface); }
.variant-chip.selected { border-color: var(--ink); color: var(--ink); background: var(--surface); font-weight: 600; }
.variant-chip.disabled { color: var(--disabled); border-color: var(--rule); background: var(--surface); text-decoration: line-through; }
.params-block { margin-top: 32rpx; }
.params-block .subtitle { margin-bottom: 8rpx; }
.block { margin-top: 36rpx; }
.block .subtitle { margin-bottom: 8rpx; }
.detail-gallery { margin: 36rpx -36rpx 0; }
.detail-image { width: 100%; display: block; }
.buybar {
  position: fixed; left: 0; right: 0; bottom: 0; z-index: 5;
  display: flex; align-items: center; justify-content: space-between; gap: 24rpx;
  padding: 18rpx 36rpx calc(18rpx + env(safe-area-inset-bottom));
  background: var(--card-surface); border-top: 1px solid var(--rule);
}
.buy-points { display: block; font-family: serif; font-size: 22px; line-height: 1.2; color: var(--accent); }
.buy { flex: 0 0 auto; min-width: 200rpx; }
.buy-actions { display: flex; gap: 12rpx; flex-shrink: 0; }
.add-cart, .buy-now { min-width: 154rpx; padding-left: 18rpx; padding-right: 18rpx; }
</style>
