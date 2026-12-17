<script setup>
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { request, media } from '../../lib/api'
import { money } from '../../lib/cart'
const products = ref([]), categories = ref([]), loading = ref(false), error = ref('')
const loaded = ref(false)
const activeCategory = ref(null)
/**
 * 甄选列表当前可见商品：未选分类时全部，选了分类按 categoryId 过滤。
 */
const visibleProducts = computed(() => activeCategory.value == null
  ? products.value
  : products.value.filter(product => product.categoryId === activeCategory.value))
/**
 * 加载甄选商品与分类（并行请求，分类失败兜底空数组不阻塞商品展示），成功后置 loaded。
 */
async function load() {
  loading.value = true; error.value = ''
  try {
    const [productResult, categoryResult] = await Promise.all([
      request('/public/shop/products'),
      request('/public/shop/categories').catch(() => []),
    ])
    products.value = productResult
    categories.value = categoryResult
    loaded.value = true
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
/**
 * 点击商品跳商品详情页。
 * @param {object} product 商品对象
 */
function openProduct(product) { uni.navigateTo({ url: `/pages/product/index?id=${product.id}` }) }
/**
 * 切换甄选分类筛选（只改本地 activeCategory，不重新请求）。
 * @param {number|string|null} id 分类 id，null 表示全部
 */
function selectCategory(id) { activeCategory.value = id }
// 只在首次进入时请求；从详情返回时页面实例保留，直接恢复原列表与滚动位置，不再重拉、不闪 loading
onLoad(() => { if (!loaded.value) load() })
</script>
<template>
  <view class="page">
    <text class="eyebrow">TANGSHI SELECT</text>
    <text class="title">糖诗甄选</text>
    <text class="muted">彩妆产品，微信支付。</text>
    <scroll-view v-if="categories.length" class="category-bar" scroll-x :show-scrollbar="false">
      <view class="category-track">
        <text class="category-item" :class="{ active: activeCategory === null }" @tap="selectCategory(null)">全部</text>
        <text v-for="category in categories" :key="category.id" class="category-item" :class="{ active: activeCategory === category.id }" @tap="selectCategory(category.id)">{{ category.name }}</text>
      </view>
    </scroll-view>
    <view v-if="error" class="notice">{{ error }}<button class="link" @tap="load">重试</button></view>
    <view v-else-if="loading && !products.length" class="empty">正在读取糖诗甄选…</view>
    <view v-else-if="!visibleProducts.length" class="empty">{{ products.length ? '这个分类暂时没有商品' : '暂时没有上架的彩妆' }}</view>
    <view v-for="product in visibleProducts" :key="product.id" class="panel section product-card" @tap="openProduct(product)">
      <image v-if="product.imagePath" class="product-image" :src="media(product.imagePath)" mode="aspectFill" />
      <text class="subtitle">{{ product.name }}</text>
      <text v-if="product.subtitle || product.summary" class="muted product-intro">{{ product.subtitle || product.summary }}</text>
      <view class="product-meta">
        <text>¥{{ money(product.price) }}<text v-if="product.variants?.length"> 起</text> · 库存 {{ product.stock }}</text>
        <text v-if="product.variants?.length" class="variant-count">{{ product.variants.length }} 个规格</text>
      </view>
    </view>
  </view>
</template>
<style scoped>
.category-bar { width: calc(100% + 72rpx); margin: 16px -36rpx 4px; border-top: 1px solid var(--rule); border-bottom: 1px solid var(--rule); }
.category-track { display: inline-flex; gap: 22px; padding: 0 36rpx; white-space: nowrap; }
.category-item { flex: none; white-space: nowrap; overflow-wrap: normal; line-height: 22px; padding: 11px 0; font-size: 14px; color: var(--subtle); border-bottom: 3rpx solid transparent; }
.category-item.active { color: var(--ink); border-bottom-color: var(--ink); }
.product-card { margin-top: 16px; padding: 14px; }
.product-card .subtitle { line-height: 1.5; margin-bottom: 6px; }
.product-image { display: block; width: 100%; height: 420rpx; border-radius: 12rpx; margin-bottom: 16rpx; background: var(--rule); }
.product-intro { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.product-meta { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; margin-top: 12rpx; color: var(--subtle); font-size: 14px; }
.variant-count { color: var(--accent); }
</style>
