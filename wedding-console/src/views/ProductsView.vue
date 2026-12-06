<script setup>
import RowActions from '../components/RowActions.vue'
import TableSearch from '../components/TableSearch.vue'
import EmptyState from '../components/EmptyState.vue'
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, ChevronLeft, ChevronRight, ImagePlus, Images, Pencil, Plus, RefreshCw, Search, Trash2, X } from '@lucide/vue'
import { shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const tab = ref('products')
const loading = ref(false)
const saving = ref(false)
const products = ref([])
const categories = ref([])
const redemptions = ref([])
const categoryDialogVisible = ref(false)
const editingCategoryId = ref(null)
const categoryForm = reactive({ version: null, name: '', sortOrder: 0, status: 'ACTIVE' })
const statusFilter = ref('')
const categoryFilter = ref('')
const dialogVisible = ref(false)
const editingId = ref(null)
/**
 * 生成空白商品表单（新建与编辑回填的基底）。
 * @returns {Object} 空白商品表单对象
 */
const emptyForm = () => ({
  version: null,
  name: '',
  subtitle: '',
  summary: '',
  description: '',
  specification: '',
  usageNote: '',
  imagePaths: [],
  detailImagePaths: [],
  categoryId: null,
  variants: [],
  price: 1,
  stock: 0,
  sortOrder: 0,
  status: 'ACTIVE',
})
const form = reactive(emptyForm())
const statusLabels = { PENDING_PICKUP: '待自取', REDEEMED: '已取货', CANCELLED: '已取消' }
const query = ref('')
const redemptionQuery = ref('')
const productPage = ref(1)
const productPageSize = ref(20)
const productTotal = ref(0)
const redemptionPage = ref(1)
const redemptionPageSize = ref(20)
const redemptionTotal = ref(0)

let productSearchTimer = null
watch(query, () => {
  clearTimeout(productSearchTimer)
  productSearchTimer = setTimeout(() => { productPage.value = 1; loadProducts() }, 300)
})
let redemptionSearchTimer = null
watch(redemptionQuery, () => {
  clearTimeout(redemptionSearchTimer)
  redemptionSearchTimer = setTimeout(() => { redemptionPage.value = 1; loadRedemptions() }, 300)
})

onMounted(load)

/**
 * 并行加载商品、分类与兑换记录（页面首次与变更后刷新共用）。
 * @returns {Promise<void>}
 */
async function load() {
  loading.value = true
  try {
    const [, categoryResult] = await Promise.all([loadProducts(), shopApi.categories(), loadRedemptions()])
    categories.value = categoryResult.data
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '商品加载失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 按关键词/分类/状态与分页加载商品列表。
 * @returns {Promise<void>}
 */
async function loadProducts() {
  const { data } = await shopApi.products({
    page: productPage.value - 1,
    size: productPageSize.value,
    keyword: query.value.trim() || undefined,
    categoryId: categoryFilter.value || undefined,
    status: statusFilter.value || undefined,
  })
  products.value = data.content || []
  productTotal.value = data.totalElements || 0
}

/**
 * 按关键词与分页加载积分兑换记录。
 * @returns {Promise<void>}
 */
async function loadRedemptions() {
  const { data } = await shopApi.redemptions({
    page: redemptionPage.value - 1,
    size: redemptionPageSize.value,
    keyword: redemptionQuery.value.trim() || undefined,
  })
  redemptions.value = data.content || []
  redemptionTotal.value = data.totalElements || 0
}

/**
 * 商品筛选变更后回到第一页重新加载。
 */
function onProductFilterChange() {
  productPage.value = 1
  loadProducts()
}

/**
 * 切换商品分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onProductPageChange(next) {
  productPage.value = next
  loadProducts()
}

/**
 * 切换商品每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onProductSizeChange(next) {
  productPageSize.value = next
  productPage.value = 1
  loadProducts()
}

/**
 * 切换兑换记录分页并重新加载。
 * @param {number} next 目标页码（1 起）
 */
function onRedemptionPageChange(next) {
  redemptionPage.value = next
  loadRedemptions()
}

/**
 * 切换兑换记录每页条数并回到第一页重新加载。
 * @param {number} next 每页条数
 */
function onRedemptionSizeChange(next) {
  redemptionPageSize.value = next
  redemptionPage.value = 1
  loadRedemptions()
}

/**
 * 取商品主图列表（新字段优先，旧单图字段兜底成单元素数组）。
 * @param {Object} product 商品对象
 * @returns {Array} 主图路径数组
 */
function galleryOf(product) {
  if (product.imagePaths?.length) return product.imagePaths
  return product.imagePath ? [product.imagePath] : []
}

/**
 * 打开新建商品弹窗并重置表单（默认选第一个分类）。
 */
function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  form.imagePaths = []
  form.detailImagePaths = []
  form.variants = []
  form.categoryId = categories.value[0]?.id ?? null
  dialogVisible.value = true
}

/**
 * 取商品详情图列表（无详情图时返回空数组）。
 * @param {Object} product 商品对象
 * @returns {Array} 详情图路径数组
 */
function detailGalleryOf(product) {
  return product.detailImagePaths || []
}

/**
 * 打开新建商品分类弹窗（排序默认排到末尾）。
 */
function openCreateCategory() {
  editingCategoryId.value = null
  Object.assign(categoryForm, { version: null, name: '', sortOrder: categories.value.length, status: 'ACTIVE' })
  categoryDialogVisible.value = true
}

/**
 * 打开编辑商品分类弹窗并回填分类资料。
 * @param {Object} category 待编辑分类
 */
function openEditCategory(category) {
  editingCategoryId.value = category.id
  Object.assign(categoryForm, { version: category.version, name: category.name, sortOrder: category.sortOrder, status: category.status })
  categoryDialogVisible.value = true
}

/**
 * 保存商品分类：名称必填，编辑时带版本号，成功后刷新页面数据。
 * @returns {Promise<void>}
 */
async function saveCategory() {
  if (!categoryForm.name.trim()) {
    ElMessage.warning('请填写分类名称')
    return
  }
  saving.value = true
  const payload = { name: categoryForm.name.trim(), sortOrder: categoryForm.sortOrder, status: categoryForm.status }
  try {
    if (editingCategoryId.value) {
      payload.version = categoryForm.version
      await shopApi.updateCategory(editingCategoryId.value, payload)
    } else await shopApi.createCategory(payload)
    categoryDialogVisible.value = false
    ElMessage.success(editingCategoryId.value ? '分类已更新' : '分类已创建')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '分类保存失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 确认后删除商品分类（其下商品自动移到其他分类），成功后刷新页面数据。
 * @param {Object} category 待删除分类
 * @returns {Promise<void>}
 */
async function removeCategory(category) {
  try {
    await ElMessageBox.confirm(`确认删除分类「${category.name}」？该分类下的商品会自动移到其他分类。`, '删除分类', { type: 'warning' })
  } catch { return }
  try {
    await shopApi.removeCategory(category.id, category.version)
    ElMessage.success('分类已删除')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '分类删除失败'))
  }
}

/**
 * 组装商品分类行操作（编辑/删除）。
 * @param {Object} category 分类对象
 * @returns {Array} 行操作配置数组
 */
function categoryActions(category) {
  return [
    { key: 'edit', label: '编辑', icon: Pencil, primary: true, onClick: () => openEditCategory(category) },
    { key: 'delete', label: '删除', icon: Trash2, danger: true, onClick: () => removeCategory(category) },
  ]
}

/**
 * 给商品表单新增一行空规格（价格默认跟随商品价、排序排到末尾）。
 */
function addVariant() {
  form.variants.push({ id: null, name: '', price: form.price || 1, stock: 0, sortOrder: form.variants.length, status: 'ACTIVE', imagePath: '' })
}

/**
 * 上传指定规格的图片并保存路径到该规格行。
 * @param {number} index 规格行下标
 * @param {Event} event 文件 input 的 change 事件
 * @returns {Promise<void>}
 */
async function uploadVariantImage(index, event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  try {
    const { data } = await shopApi.upload(file)
    if (data.path) form.variants[index].imagePath = data.path
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '规格图上传失败'))
  }
}

/**
 * 删除指定规格行。
 * @param {number} index 规格行下标
 */
function removeVariant(index) {
  form.variants.splice(index, 1)
}

/**
 * 切换商品上架/下架（带版本号），成功后刷新页面数据。
 * @param {Object} product 目标商品
 * @returns {Promise<void>}
 */
async function toggleStatus(product) {
  const target = product.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  try {
    await shopApi.updateProductStatus(product.id, { status: target, version: product.version })
    ElMessage.success(target === 'ACTIVE' ? '商品已上架' : '商品已下架')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '上下架失败'))
  }
}

/**
 * 打开编辑商品弹窗：回填商品资料、主图/详情图与多规格（复制一份避免改到列表原数据）。
 * @param {Object} product 待编辑商品
 */
function openEdit(product) {
  editingId.value = product.id
  Object.assign(form, {
    ...emptyForm(),
    version: product.version,
    name: product.name,
    subtitle: product.subtitle || '',
    summary: product.summary || '',
    description: product.description || '',
    specification: product.specification || '',
    usageNote: product.usageNote || '',
    price: product.price,
    stock: product.stock,
    sortOrder: product.sortOrder,
    status: product.status,
    categoryId: product.categoryId ?? null,
  })
  form.imagePaths = [...galleryOf(product)]
  form.detailImagePaths = [...detailGalleryOf(product)]
  form.variants = (product.variants || []).map((variant) => ({ ...variant }))
  dialogVisible.value = true
}

/**
 * 把商品主图在表单中前/后移一位（首张即封面展示图）。
 * @param {number} index 主图下标
 * @param {number} step 移动步长（-1 前移、1 后移）
 */
function moveImage(index, step) {
  const next = index + step
  if (next < 0 || next >= form.imagePaths.length) return
  const paths = [...form.imagePaths]
  const [item] = paths.splice(index, 1)
  paths.splice(next, 0, item)
  form.imagePaths = paths
}

const dragOver = ref('')

/**
 * 批量上传图片到指定图集：按剩余名额截断、逐张上传并去重，超限时提示多出的未上传。
 * @param {File[]} files 待上传文件
 * @param {Array} target 目标图集路径数组（主图或详情图）
 * @param {number} limit 图集上限张数
 * @param {string} limitMessage 超限提示文案
 * @returns {Promise<void>}
 */
async function uploadImageFiles(files, target, limit, limitMessage) {
  const room = limit - target.length
  if (!files.length || room <= 0) {
    if (room <= 0) ElMessage.warning(limitMessage)
    return
  }
  const accepted = files.slice(0, room)
  if (files.length > room) ElMessage.warning(`${limitMessage}，多出的没有上传`)
  saving.value = true
  try {
    for (const file of accepted) {
      const { data } = await shopApi.upload(file)
      if (data.path && !target.includes(data.path)) target.push(data.path)
    }
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '图片上传失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 文件选择上传商品主图（上限 8 张）。
 * @param {Event} event 文件 input 的 change 事件
 */
function uploadImages(event) {
  const files = [...(event.target.files || [])]
  event.target.value = ''
  uploadImageFiles(files, form.imagePaths, 8, '最多 8 张图片')
}

/**
 * 文件选择上传商品详情图（上限 12 张）。
 * @param {Event} event 文件 input 的 change 事件
 */
function uploadDetailImages(event) {
  const files = [...(event.target.files || [])]
  event.target.value = ''
  uploadImageFiles(files, form.detailImagePaths, 12, '详情图片最多 12 张')
}

/**
 * 拖放上传商品主图（上限 8 张），并清除拖放高亮。
 * @param {DragEvent} event 拖放事件
 */
function onDropImages(event) {
  dragOver.value = ''
  uploadImageFiles([...(event.dataTransfer?.files || [])], form.imagePaths, 8, '最多 8 张图片')
}

/**
 * 拖放上传商品详情图（上限 12 张），并清除拖放高亮。
 * @param {DragEvent} event 拖放事件
 */
function onDropDetailImages(event) {
  dragOver.value = ''
  uploadImageFiles([...(event.dataTransfer?.files || [])], form.detailImagePaths, 12, '详情图片最多 12 张')
}

/**
 * 把商品详情图在表单中前/后移一位。
 * @param {number} index 详情图下标
 * @param {number} step 移动步长（-1 前移、1 后移）
 */
function moveDetailImage(index, step) {
  const next = index + step
  if (next < 0 || next >= form.detailImagePaths.length) return
  const paths = [...form.detailImagePaths]
  const [item] = paths.splice(index, 1)
  paths.splice(next, 0, item)
  form.detailImagePaths = paths
}

/**
 * 保存商品：名称/主图/规格名与价格校验后组装提交（有规格时商品价取最低规格价、库存取规格之和）。
 * @returns {Promise<void>}
 */
async function saveProduct() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写商品名称')
    return
  }
  if (!form.imagePaths.length) {
    ElMessage.warning('请上传至少一张商品主图')
    return
  }
  const variants = form.variants
    .filter((variant) => variant.name.trim())
    .map((variant, index) => ({
      id: variant.id || null,
      name: variant.name.trim(),
      price: variant.price,
      stock: variant.stock,
      sortOrder: variant.sortOrder ?? index,
      status: variant.status || 'ACTIVE',
      imagePath: variant.imagePath || null,
    }))
  if (form.variants.length && variants.length !== form.variants.length) {
    ElMessage.warning('每个规格都要填写规格名')
    return
  }
  if (variants.some((variant) => !(Number(variant.price) > 0))) {
    ElMessage.warning('每个规格都要填写大于 0 的价格')
    return
  }
  if (!variants.length && !(Number(form.price) > 0)) {
    ElMessage.warning('请填写大于 0 的商品价格')
    return
  }
  saving.value = true
  const payload = {
    name: form.name.trim(),
    subtitle: form.subtitle.trim(),
    summary: form.summary.trim(),
    description: form.description.trim(),
    specification: form.specification.trim(),
    usageNote: form.usageNote.trim(),
    imagePath: form.imagePaths[0] || '',
    imagePaths: [...form.imagePaths],
    detailImagePaths: [...form.detailImagePaths],
    categoryId: form.categoryId,
    variants,
    price: variants.length ? Math.min(...variants.map((variant) => variant.price)) : form.price,
    stock: variants.length ? variants.reduce((sum, variant) => sum + variant.stock, 0) : form.stock,
    sortOrder: form.sortOrder,
    status: form.status,
  }
  try {
    if (editingId.value) {
      payload.version = form.version
      await shopApi.update(editingId.value, payload)
    } else await shopApi.create(payload)
    dialogVisible.value = false
    ElMessage.success(editingId.value ? '商品已更新' : '商品已创建')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '商品保存失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 确认后删除商品（已有兑换记录保留名称快照），成功后刷新页面数据。
 * @param {Object} product 待删除商品
 * @returns {Promise<void>}
 */
async function removeProduct(product) {
  try {
    await ElMessageBox.confirm(`确认删除「${product.name}」？已有兑换记录仍保留商品名称。`, '删除商品', { type: 'warning' })
  } catch { return }
  try {
    await shopApi.remove(product.id, product.version)
    ElMessage.success('商品已删除')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '商品删除失败'))
  }
}

/**
 * 核销兑换单（标记已取货），成功后刷新页面数据。
 * @param {Object} order 兑换单
 * @returns {Promise<void>}
 */
async function verify(order) {
  try {
    await shopApi.verify(order.id)
    ElMessage.success('已标记取货')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '核销失败'))
  }
}

/**
 * 确认后取消兑换单（服务端退回积分与库存），成功后刷新页面数据。
 * @param {Object} order 兑换单
 * @returns {Promise<void>}
 */
async function cancel(order) {
  try {
    await ElMessageBox.confirm(`取消后会退回 ${order.pointsCost} 积分和 1 件库存。`, '取消兑换', { type: 'warning' })
  } catch { return }
  try {
    await shopApi.cancel(order.id)
    ElMessage.success('兑换已取消')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '取消失败'))
  }
}

/**
 * 组装商品行操作（编辑/上下架/删除）。
 * @param {Object} product 商品对象
 * @returns {Array} 行操作配置数组
 */
function productActions(product) {
  return [
    { key: 'edit', label: '编辑', icon: Pencil, primary: true, onClick: () => openEdit(product) },
    { key: 'toggle', label: product.status === 'ACTIVE' ? '下架' : '上架', icon: Check, onClick: () => toggleStatus(product) },
    { key: 'delete', label: '删除', icon: Trash2, danger: true, onClick: () => removeProduct(product) },
  ]
}
/**
 * 组装兑换单行操作（仅待自取时提供核销/取消）。
 * @param {Object} order 兑换单
 * @returns {Array} 行操作配置数组
 */
function redemptionActions(order) {
  if (order.status !== 'PENDING_PICKUP') return []
  return [
    { key: 'verify', label: '核销', icon: Check, primary: true, onClick: () => verify(order) },
    { key: 'cancel', label: '取消', icon: X, danger: true, onClick: () => cancel(order) },
  ]
}
</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <section class="dashboard-section management-panel">
      <div class="management-toolbar">
        <h2 class="category-heading">糖诗甄选</h2>
        <TableSearch v-if="tab === 'products'" v-model="query" placeholder="搜索商品名称或简介" aria-label="搜索商品" />
        <TableSearch v-else v-model="redemptionQuery" placeholder="搜索商品、客户或取货码" aria-label="搜索兑换单" />
        <template v-if="tab === 'products'">
          <el-select v-model="categoryFilter" class="filter-select" placeholder="全部分类" clearable @change="onProductFilterChange">
            <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.id" />
          </el-select>
          <el-select v-model="statusFilter" class="filter-select" placeholder="全部状态" clearable @change="onProductFilterChange">
            <el-option label="上架" value="ACTIVE" />
            <el-option label="下架" value="DISABLED" />
          </el-select>
        </template>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
          <button v-if="tab === 'products'" class="primary-command compact-command" type="button" @click="openCreate"><Plus :size="17" />新建商品</button>
          <button v-if="tab === 'categories'" class="primary-command compact-command" type="button" @click="openCreateCategory"><Plus :size="17" />新建分类</button>
        </div>
      </div>
      <el-tabs v-model="tab">
        <el-tab-pane label="商品" name="products">
          <div class="management-table shop-management-table" role="table" aria-label="糖诗甄选">
            <div class="management-row management-table-head" role="row">
              <span>商品</span><span>价格</span><span>库存</span><span>排序</span><span>状态</span><span>操作</span>
            </div>
            <article v-for="product in products" :key="product.id" class="management-row" role="row">
              <div class="primary-cell collection-title-cell" data-label="商品">
                <img v-if="galleryOf(product).length" class="collection-cover-thumb" :src="galleryOf(product)[0]" alt="" loading="lazy" />
                <span v-else class="collection-cover-placeholder"><Images :size="19" /></span>
                <div>
                  <strong>{{ product.name }}</strong>
                  <small>{{ product.categoryName || '未分类' }} · {{ product.subtitle || product.summary || '未写简介' }} · {{ galleryOf(product).length }} 张主图</small>
                  <span v-if="product.variants?.length" class="status-tag variant-count-tag">{{ product.variants.length }} 个规格</span>
                </div>
              </div>
              <span data-label="价格">¥{{ Number(product.price || 0).toFixed(2) }}</span>
              <span data-label="库存">{{ product.stock }}</span>
              <span data-label="排序">{{ product.sortOrder }}</span>
              <span data-label="状态">{{ product.status === 'ACTIVE' ? '上架' : '下架' }}</span>
              <RowActions :label="product.name" :actions="productActions(product)" />
            </article>
            <EmptyState v-if="!loading && !products.length" text="暂无商品" />
          </div>
          <el-pagination
            v-if="productTotal > 0"
            class="management-pagination"
            background
            layout="total, sizes, prev, pager, next"
            :pager-count="5"
            :page-sizes="[10, 20, 50]"
            :current-page="productPage"
            :page-size="productPageSize"
            :total="productTotal"
            @current-change="onProductPageChange"
            @size-change="onProductSizeChange"
          />
        </el-tab-pane>
        <el-tab-pane label="分类" name="categories">
          <div class="management-table category-management-table" role="table" aria-label="商品分类">
            <div class="management-row management-table-head" role="row">
              <span>分类</span><span>商品数</span><span>排序</span><span>状态</span><span>操作</span>
            </div>
            <article v-for="category in categories" :key="category.id" class="management-row" role="row">
              <div class="primary-cell" data-label="分类"><strong>{{ category.name }}</strong></div>
              <span data-label="商品数">{{ category.productCount }}</span>
              <span data-label="排序">{{ category.sortOrder }}</span>
              <span data-label="状态">{{ category.status === 'ACTIVE' ? '启用' : '停用' }}</span>
              <RowActions :label="category.name" :actions="categoryActions(category)" />
            </article>
            <EmptyState v-if="!loading && !categories.length" text="暂无分类" />
          </div>
        </el-tab-pane>
        <el-tab-pane label="兑换单" name="redemptions">
          <div class="management-table shop-management-table" role="table" aria-label="兑换单">
            <div class="management-row management-table-head" role="row">
              <span>兑换</span><span>客户</span><span>积分</span><span>取货码</span><span>状态</span><span>操作</span>
            </div>
            <article v-for="order in redemptions" :key="order.id" class="management-row" role="row">
              <div class="primary-cell" data-label="兑换">
                <strong>{{ order.productName }}</strong>
                <small>{{ order.orderNo }} · {{ formatDateTime(order.createdAt) }}</small>
              </div>
              <span data-label="客户">{{ order.customerName || '客户' }}</span>
              <span data-label="积分">{{ order.pointsCost }}</span>
              <span data-label="取货码">{{ order.pickupCode }}</span>
              <span data-label="状态">{{ statusLabels[order.status] || order.status }}</span>
              <RowActions :label="order.orderNo" :actions="redemptionActions(order)" />
            </article>
            <EmptyState v-if="!loading && !redemptions.length" text="暂无兑换单" />
          </div>
          <el-pagination
            v-if="redemptionTotal > 0"
            class="management-pagination"
            background
            layout="total, sizes, prev, pager, next"
            :pager-count="5"
            :page-sizes="[10, 20, 50]"
            :current-page="redemptionPage"
            :page-size="redemptionPageSize"
            :total="redemptionTotal"
            @current-change="onRedemptionPageChange"
            @size-change="onRedemptionSizeChange"
          />
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-drawer v-model="dialogVisible" :title="editingId ? '编辑商品' : '新建商品'" size="min(980px, 96vw)" class="form-drawer product-dialog">
      <form id="product-form" class="dialog-form product-form" @submit.prevent="saveProduct">
        <section class="form-section">
          <h3 class="form-section-title">基础信息</h3>
          <div class="form-grid-2">
            <label class="span-2">名称<el-input v-model="form.name" maxlength="100" /><span class="field-count">{{ form.name.length }} / 100</span></label>
            <label>短句<el-input v-model="form.subtitle" maxlength="80" placeholder="例如：一抹暖杏，贴着皮肤" /><span class="field-count">{{ form.subtitle.length }} / 80</span></label>
            <label>所属分类
              <el-select v-model="form.categoryId" placeholder="选择分类" style="width: 100%">
                <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.id" />
              </el-select>
            </label>
            <label>价格（元）<el-input-number v-model="form.price" :min="0.01" :max="1000000" :precision="2" :step="0.01" controls-position="right" :disabled="form.variants.length > 0" /></label>
            <label>库存<el-input-number v-model="form.stock" :min="0" :max="1000000" controls-position="right" :disabled="form.variants.length > 0" /></label>
            <label>排序<el-input-number v-model="form.sortOrder" :min="0" :max="999999" controls-position="right" /></label>
            <label>上架状态
              <el-radio-group v-model="form.status">
                <el-radio-button value="ACTIVE">上架</el-radio-button>
                <el-radio-button value="DISABLED">下架</el-radio-button>
              </el-radio-group>
            </label>
            <label>规格说明<el-input v-model="form.specification" maxlength="120" placeholder="可选，如净含量 4.5 g" /><span class="field-count">{{ form.specification.length }} / 120</span></label>
          </div>
          <p v-if="form.variants.length" class="form-note">已添加规格，价格与库存以规格为准（上方价格 / 库存已锁定）。</p>
        </section>
        <section class="form-section">
          <h3 class="form-section-title">规格<span class="form-section-sub">可选，如色号 / 容量；不填时用基础信息里的价格与库存</span></h3>
          <div v-if="form.variants.length" class="variant-table-wrap">
            <div class="variant-table">
              <div class="variant-table-head">
                <span>规格图</span><span>规格名</span><span>价格（元）</span><span>库存</span><span>状态</span><span>操作</span>
              </div>
              <div v-for="(variant, index) in form.variants" :key="index" class="variant-table-row">
                <span class="variant-image-cell">
                  <label class="variant-image-thumb" :title="variant.imagePath ? '点击换图' : '点击上传规格图'">
                    <img loading="lazy" v-if="variant.imagePath" :src="variant.imagePath" alt="规格图" />
                    <ImagePlus v-else :size="17" />
                    <input type="file" accept="image/jpeg,image/png" hidden @change="uploadVariantImage(index, $event)" />
                  </label>
                  <button v-if="variant.imagePath" type="button" class="variant-image-clear" @click="variant.imagePath = ''">去掉</button>
                </span>
                <el-input v-model="variant.name" maxlength="100" placeholder="如：自然色 N21 35g" />
                <el-input-number v-model="variant.price" :min="0.01" :max="1000000" :precision="2" :step="0.01" controls-position="right" />
                <el-input-number v-model="variant.stock" :min="0" :max="1000000" controls-position="right" />
                <el-select v-model="variant.status" style="width: 92px">
                  <el-option label="上架" value="ACTIVE" />
                  <el-option label="下架" value="DISABLED" />
                </el-select>
                <button type="button" class="variant-remove" @click="removeVariant(index)">删除</button>
              </div>
            </div>
            <p class="variant-summary">共 {{ form.variants.length }} 个规格 · 最低价 ¥{{ Math.min(...form.variants.map((v) => v.price || 0)).toFixed(2) }} · 总库存 {{ form.variants.reduce((s, v) => s + (v.stock || 0), 0) }}</p>
          </div>
          <p v-else class="variant-empty">还没有规格。商品有色号、容量等区别时，点下方按钮添加。</p>
          <button type="button" class="variant-add" @click="addVariant">＋ 添加规格</button>
        </section>
        <section class="form-section">
          <h3 class="form-section-title">商品图片</h3>
<div class="upload-field">
          <span class="upload-field-label">主图（轮播）</span>
          <label
            class="upload-dropzone compact"
            :class="{ 'is-disabled': form.imagePaths.length >= 8, 'is-dragover': dragOver === 'images' }"
            @dragover.prevent="dragOver = 'images'"
            @dragleave="dragOver = ''"
            @drop.prevent="onDropImages"
          >
            <ImagePlus class="upload-dropzone-icon" :size="26" />
            <span class="upload-dropzone-text">
              <span class="upload-dropzone-title">{{ saving ? '正在上传…' : '点击或拖拽上传主图' }}</span>
              <span class="upload-dropzone-hint">JPG 或 PNG，单张不超过 5 MB，最多 8 张（已选 {{ form.imagePaths.length }} / 8）</span>
            </span>
            <input type="file" accept="image/jpeg,image/png" multiple :disabled="form.imagePaths.length >= 8" @change="uploadImages" />
          </label>
          <div v-if="form.imagePaths.length" class="upload-thumb-grid">
            <div v-for="(path, index) in form.imagePaths" :key="path" class="upload-thumb">
              <img loading="lazy" :src="path" alt="" />
              <span class="upload-thumb-badge" :class="{ 'is-cover': index === 0 }">{{ index === 0 ? '封面' : `第 ${index + 1} 张` }}</span>
              <span class="upload-thumb-actions">
                <button type="button" title="前移" :disabled="index === 0" @click="moveImage(index, -1)"><ChevronLeft :size="15" /></button>
                <button type="button" title="后移" :disabled="index === form.imagePaths.length - 1" @click="moveImage(index, 1)"><ChevronRight :size="15" /></button>
                <button type="button" class="danger" title="移除" @click="form.imagePaths.splice(index, 1)"><X :size="15" /></button>
              </span>
            </div>
          </div>
          <small class="upload-field-hint">第一张是封面，悬停图片可调整顺序或移除。</small>
        </div>
        <div class="upload-field">
          <span class="upload-field-label">详情图（长图区）</span>
          <label
            class="upload-dropzone compact"
            :class="{ 'is-disabled': form.detailImagePaths.length >= 12, 'is-dragover': dragOver === 'detail' }"
            @dragover.prevent="dragOver = 'detail'"
            @dragleave="dragOver = ''"
            @drop.prevent="onDropDetailImages"
          >
            <ImagePlus class="upload-dropzone-icon" :size="26" />
            <span class="upload-dropzone-text">
              <span class="upload-dropzone-title">{{ saving ? '正在上传…' : '点击或拖拽上传详情图' }}</span>
              <span class="upload-dropzone-hint">详情页主图下方整幅展示，最多 12 张（已选 {{ form.detailImagePaths.length }} / 12）</span>
            </span>
            <input type="file" accept="image/jpeg,image/png" multiple :disabled="form.detailImagePaths.length >= 12" @change="uploadDetailImages" />
          </label>
          <div v-if="form.detailImagePaths.length" class="upload-thumb-grid">
            <div v-for="(path, index) in form.detailImagePaths" :key="path" class="upload-thumb">
              <img loading="lazy" :src="path" alt="" />
              <span class="upload-thumb-badge">详情图 {{ index + 1 }}</span>
              <span class="upload-thumb-actions">
                <button type="button" title="前移" :disabled="index === 0" @click="moveDetailImage(index, -1)"><ChevronLeft :size="15" /></button>
                <button type="button" title="后移" :disabled="index === form.detailImagePaths.length - 1" @click="moveDetailImage(index, 1)"><ChevronRight :size="15" /></button>
                <button type="button" class="danger" title="移除" @click="form.detailImagePaths.splice(index, 1)"><X :size="15" /></button>
              </span>
            </div>
          </div>
        </div>
        </section>
        <section class="form-section">
          <h3 class="form-section-title">文案</h3>
          <div class="text-fields">
            <label>简介<el-input v-model="form.summary" type="textarea" :rows="3" maxlength="300" /><span class="field-count">{{ form.summary.length }} / 300</span></label>
            <label>详情<el-input v-model="form.description" type="textarea" :rows="5" maxlength="4000" /><span class="field-count">{{ form.description.length }} / 4000</span></label>
            <label>使用说明<el-input v-model="form.usageNote" type="textarea" :rows="3" maxlength="500" /><span class="field-count">{{ form.usageNote.length }} / 500</span></label>
          </div>
        </section>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="product-form" :loading="saving">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="categoryDialogVisible" :title="editingCategoryId ? '编辑分类' : '新建分类'" size="min(440px, 94vw)" class="form-drawer">
      <form id="category-form" class="dialog-form" @submit.prevent="saveCategory">
        <label>名称<el-input v-model="categoryForm.name" maxlength="50" /><span class="field-count">{{ categoryForm.name.length }} / 50</span></label>
        <label>排序<el-input-number v-model="categoryForm.sortOrder" :min="0" :max="999999" controls-position="right" /></label>
        <fieldset>
          <legend>状态</legend>
          <el-radio-group v-model="categoryForm.status">
            <el-radio-button value="ACTIVE">启用</el-radio-button>
            <el-radio-button value="DISABLED">停用</el-radio-button>
          </el-radio-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="categoryDialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="category-form" :loading="saving">保存</el-button>
      </template>
    </el-drawer>
  </main>
</template>

<style scoped>
.category-heading { margin: 0; font-size: 16px; }
.shop-management-table .management-row {
  display: grid;
  grid-template-columns: minmax(180px, 1.5fr) minmax(80px, 0.6fr) 72px 90px 80px 150px;
  gap: 12px;
  align-items: center;
}

.filter-select { width: 140px; flex-shrink: 0; }
.category-management-table .management-row {
  display: grid;
  grid-template-columns: minmax(160px, 1.4fr) 90px 90px 90px 150px;
  gap: 12px;
  align-items: center;
}
.product-form { gap: 24px; }
.form-section { display: grid; gap: 14px; }
.form-section-title { margin: 0; padding-bottom: 8px; border-bottom: 1px solid #e4ddce; font-size: 14px; font-weight: 650; color: #2f3a33; display: flex; align-items: baseline; gap: 10px; flex-wrap: wrap; }
.form-section-sub { font-size: 12px; font-weight: 400; color: #817d70; }
.form-grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 14px 18px; }
.form-grid-2 > label, .text-fields > label { display: grid; gap: 8px; color: #4c514b; font-size: 13px; font-weight: 550; min-width: 0; }
.form-grid-2 > .span-2 { grid-column: span 2; }
.form-grid-2 .el-input-number { width: 100%; }
.text-fields { display: grid; gap: 14px; }
.form-note { margin: 0; font-size: 12px; color: #817d70; }
.variant-table-wrap { display: grid; gap: 8px; overflow-x: auto; }
.variant-table { display: grid; gap: 8px; min-width: 640px; }
.variant-table-head, .variant-table-row { display: grid; grid-template-columns: 96px minmax(170px, 1.6fr) 150px 130px 100px 52px; gap: 10px; align-items: center; }
.variant-table-head { font-size: 12px; color: #817d70; padding: 0 10px; }
.variant-table-row { padding: 8px 10px; border: 1px solid #e4ddce; border-radius: 8px; background: #fdfcf8; }
.variant-table-row .el-input-number { width: 100%; }
.variant-summary { margin: 2px 0 0; font-size: 12px; color: #4c514b; }
.variant-empty { margin: 0; font-size: 12px; color: #817d70; }
.variant-remove { border: 0; background: transparent; color: #b3543f; cursor: pointer; padding: 4px 2px; flex-shrink: 0; }
.variant-remove:hover { text-decoration: underline; }
.variant-add { justify-self: start; border: 1px dashed #c9c2ae; background: transparent; color: #294e43; border-radius: 6px; padding: 7px 14px; cursor: pointer; transition: border-color .18s ease, background .18s ease; }
.variant-add:hover { border-color: #315f4b; background: #f2f7f3; }
@media (max-width: 720px) {
  .form-grid-2 { grid-template-columns: 1fr; }
  .form-grid-2 > .span-2 { grid-column: auto; }
}
.variant-count-tag { margin-top: 4px; }
.variant-image-cell { display: inline-flex; align-items: center; gap: 8px; flex-shrink: 0; }
.variant-image-thumb { width: 44px; height: 44px; display: grid; place-items: center; border: 1.5px dashed #c9c2ae; border-radius: 8px; background: #fbfaf6; color: #b9b29c; cursor: pointer; overflow: hidden; transition: border-color .18s ease, color .18s ease, background .18s ease; }
.variant-image-thumb:hover { border-color: #315f4b; color: #315f4b; background: #f2f7f3; }
.variant-image-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.variant-image-clear { border: 0; background: transparent; color: #9b3b45; cursor: pointer; padding: 4px 2px; font-size: 12px; white-space: nowrap; }
.variant-image-clear:hover { text-decoration: underline; }

/* 操作列固定在最右侧：行改为 flex，操作列 sticky 右固定，横滚时始终可见 */
.shop-management-table .management-row,
.category-management-table .management-row { display: flex; }
.shop-management-table .management-row > *,
.category-management-table .management-row > * { min-width: 0; }
/* 商品/兑换单：首列/第二列/第三列/第四列/状态/操作 */
.shop-management-table .management-row > :nth-child(1) { flex: 1.5 1 180px; }
.shop-management-table .management-row > :nth-child(2) { flex: 0.6 1 80px; }
.shop-management-table .management-row > :nth-child(3) { flex: 0 0 72px; }
.shop-management-table .management-row > :nth-child(4) { flex: 0 0 90px; }
.shop-management-table .management-row > :nth-child(5) { flex: 0 0 80px; }
.shop-management-table .management-row > :nth-child(6) { flex: 0 0 150px; }
/* 商品分类：分类/商品数/排序/状态/操作 */
.category-management-table .management-row > :nth-child(1) { flex: 1.4 1 160px; }
.category-management-table .management-row > :nth-child(2) { flex: 0 0 90px; }
.category-management-table .management-row > :nth-child(3) { flex: 0 0 90px; }
.category-management-table .management-row > :nth-child(4) { flex: 0 0 90px; }
.category-management-table .management-row > :nth-child(5) { flex: 0 0 150px; }
.shop-management-table .management-row > :last-child,
.category-management-table .management-row > :last-child {
  position: sticky; right: 0; z-index: 6; align-self: stretch; align-items: center;
  background: var(--surface, #fff); box-shadow: -12px 0 12px -12px rgba(38, 34, 30, 0.18);
}
@media (max-width: 1100px) {
  .shop-management-table .management-row,
  .category-management-table .management-row { display: grid; }
  .shop-management-table .management-row > :last-child,
  .category-management-table .management-row > :last-child { position: static; align-self: auto; background: transparent; box-shadow: none; }
}
</style>
