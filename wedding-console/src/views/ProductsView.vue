<script setup>
import RowActions from '../components/RowActions.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, Images, Pencil, Plus, RefreshCw, Search, Trash2, X } from '@lucide/vue'
import { shopApi } from '../api/operations'
import { apiErrorMessage, formatDateTime } from '../utils/content'

const tab = ref('products')
const loading = ref(false)
const saving = ref(false)
const products = ref([])
const redemptions = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const emptyForm = () => ({
  version: null,
  name: '',
  subtitle: '',
  summary: '',
  description: '',
  specification: '',
  usageNote: '',
  imagePaths: [],
  pointsPrice: 1,
  stock: 0,
  sortOrder: 0,
  status: 'ACTIVE',
})
const form = reactive(emptyForm())
const statusLabels = { PENDING_PICKUP: '待自取', REDEEMED: '已取货', CANCELLED: '已取消' }
const query = ref('')
const redemptionQuery = ref('')
const PAGE_SIZE = 20
const productPage = ref(1)
const redemptionPage = ref(1)
const filteredProducts = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  if (!keyword) return products.value
  return products.value.filter((product) =>
    [product.name, product.subtitle, product.summary].filter(Boolean)
      .some((value) => value.toLowerCase().includes(keyword)),
  )
})
const pagedProducts = computed(() =>
  filteredProducts.value.slice((productPage.value - 1) * PAGE_SIZE, productPage.value * PAGE_SIZE),
)
const filteredRedemptions = computed(() => {
  const keyword = redemptionQuery.value.trim().toLowerCase()
  if (!keyword) return redemptions.value
  return redemptions.value.filter((order) =>
    [order.productName, order.customerName, order.orderNo, order.pickupCode].filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(keyword)),
  )
})
const pagedRedemptions = computed(() =>
  filteredRedemptions.value.slice((redemptionPage.value - 1) * PAGE_SIZE, redemptionPage.value * PAGE_SIZE),
)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [productResult, redemptionResult] = await Promise.all([shopApi.products(), shopApi.redemptions()])
    products.value = productResult.data
    redemptions.value = redemptionResult.data
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '积分商品加载失败'))
  } finally {
    loading.value = false
  }
}

function galleryOf(product) {
  if (product.imagePaths?.length) return product.imagePaths
  return product.imagePath ? [product.imagePath] : []
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  form.imagePaths = []
  dialogVisible.value = true
}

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
    pointsPrice: product.pointsPrice,
    stock: product.stock,
    sortOrder: product.sortOrder,
    status: product.status,
  })
  form.imagePaths = [...galleryOf(product)]
  dialogVisible.value = true
}

function moveImage(index, step) {
  const next = index + step
  if (next < 0 || next >= form.imagePaths.length) return
  const paths = [...form.imagePaths]
  const [item] = paths.splice(index, 1)
  paths.splice(next, 0, item)
  form.imagePaths = paths
}

async function uploadImages(event) {
  const files = [...(event.target.files || [])]
  event.target.value = ''
  const room = 8 - form.imagePaths.length
  if (!files.length || room <= 0) {
    if (room <= 0) ElMessage.warning('最多 8 张图片')
    return
  }
  const accepted = files.slice(0, room)
  if (files.length > room) ElMessage.warning('最多 8 张图片，多出的没有上传')
  saving.value = true
  try {
    for (const file of accepted) {
      const { data } = await shopApi.upload(file)
      if (data.path && !form.imagePaths.includes(data.path)) form.imagePaths.push(data.path)
    }
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '图片上传失败'))
  } finally {
    saving.value = false
  }
}

async function saveProduct() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写商品名称')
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
    pointsPrice: form.pointsPrice,
    stock: form.stock,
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

async function verify(order) {
  try {
    await shopApi.verify(order.id)
    ElMessage.success('已标记取货')
    await load()
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '核销失败'))
  }
}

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

function productActions(product) {
  return [
    { key: 'edit', label: '编辑', icon: Pencil, primary: true, onClick: () => openEdit(product) },
    { key: 'delete', label: '删除', icon: Trash2, danger: true, onClick: () => removeProduct(product) },
  ]
}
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
        <h2 class="category-heading">积分商品</h2>
        <div v-if="tab === 'products'" class="table-search">
          <Search :size="17" />
          <input v-model="query" type="search" placeholder="搜索商品名称或简介" aria-label="搜索积分商品" @input="productPage = 1" />
        </div>
        <div v-else class="table-search">
          <Search :size="17" />
          <input v-model="redemptionQuery" type="search" placeholder="搜索商品、客户或取货码" aria-label="搜索兑换单" @input="redemptionPage = 1" />
        </div>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="刷新" @click="load"><RefreshCw :size="17" /></button>
          <button v-if="tab === 'products'" class="primary-command compact-command" type="button" @click="openCreate"><Plus :size="17" />新建商品</button>
        </div>
      </div>
      <el-tabs v-model="tab">
        <el-tab-pane label="商品" name="products">
          <div class="management-table shop-management-table" role="table" aria-label="积分商品">
            <div class="management-row management-table-head" role="row">
              <span>商品</span><span>积分</span><span>库存</span><span>排序</span><span>状态</span><span>操作</span>
            </div>
            <article v-for="product in pagedProducts" :key="product.id" class="management-row" role="row">
              <div class="primary-cell collection-title-cell" data-label="商品">
                <img v-if="galleryOf(product).length" class="collection-cover-thumb" :src="galleryOf(product)[0]" alt="" loading="lazy" />
                <span v-else class="collection-cover-placeholder"><Images :size="19" /></span>
                <div>
                  <strong>{{ product.name }}</strong>
                  <small>{{ product.subtitle || product.summary || '未写简介' }} · {{ galleryOf(product).length }} 张图片</small>
                </div>
              </div>
              <span data-label="积分">{{ product.pointsPrice }}</span>
              <span data-label="库存">{{ product.stock }}</span>
              <span data-label="排序">{{ product.sortOrder }}</span>
              <span data-label="状态">{{ product.status === 'ACTIVE' ? '上架' : '下架' }}</span>
              <RowActions :label="product.name" :actions="productActions(product)" />
            </article>
            <EmptyState v-if="!loading && !filteredProducts.length" text="暂无商品" />
          </div>
          <el-pagination
            v-if="filteredProducts.length > PAGE_SIZE"
            class="management-pagination"
            background
            layout="prev, pager, next"
            :pager-count="5"
            :current-page="productPage"
            :page-size="PAGE_SIZE"
            :total="filteredProducts.length"
            @current-change="productPage = $event"
          />
        </el-tab-pane>
        <el-tab-pane label="兑换单" name="redemptions">
          <div class="management-table shop-management-table" role="table" aria-label="兑换单">
            <div class="management-row management-table-head" role="row">
              <span>兑换</span><span>客户</span><span>积分</span><span>取货码</span><span>状态</span><span>操作</span>
            </div>
            <article v-for="order in pagedRedemptions" :key="order.id" class="management-row" role="row">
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
            <EmptyState v-if="!loading && !filteredRedemptions.length" text="暂无兑换单" />
          </div>
          <el-pagination
            v-if="filteredRedemptions.length > PAGE_SIZE"
            class="management-pagination"
            background
            layout="prev, pager, next"
            :pager-count="5"
            :current-page="redemptionPage"
            :page-size="PAGE_SIZE"
            :total="filteredRedemptions.length"
            @current-change="redemptionPage = $event"
          />
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑商品' : '新建商品'" width="680px" class="management-dialog">
      <form id="product-form" class="dialog-form" @submit.prevent="saveProduct">
        <label>名称<el-input v-model="form.name" maxlength="100" /><span class="field-count">{{ form.name.length }} / 100</span></label>
        <label>短句<el-input v-model="form.subtitle" maxlength="80" placeholder="例如：一抹暖杏，贴着皮肤" /><span class="field-count">{{ form.subtitle.length }} / 80</span></label>
        <label>规格<el-input v-model="form.specification" maxlength="120" placeholder="例如：4.5 g" /><span class="field-count">{{ form.specification.length }} / 120</span></label>
        <label>简介<el-input v-model="form.summary" type="textarea" :rows="3" maxlength="300" /><span class="field-count">{{ form.summary.length }} / 300</span></label>
        <label>详情<el-input v-model="form.description" type="textarea" :rows="5" maxlength="4000" /><span class="field-count">{{ form.description.length }} / 4000</span></label>
        <label>使用说明<el-input v-model="form.usageNote" type="textarea" :rows="3" maxlength="500" /><span class="field-count">{{ form.usageNote.length }} / 500</span></label>
        <label>图片
          <input type="file" accept="image/jpeg,image/png" multiple :disabled="form.imagePaths.length >= 8" @change="uploadImages" />
          <small>JPG 或 PNG，单张不超过 5 MB，最多 8 张。第一张是封面，可调整顺序。</small>
        </label>
        <div v-if="form.imagePaths.length" class="product-photos">
          <div v-for="(path, index) in form.imagePaths" :key="path" class="product-photo">
            <img :src="path" alt="" />
            <div>
              <strong>{{ index === 0 ? '封面' : `第 ${index + 1} 张` }}</strong>
              <div class="product-photo-actions">
                <button type="button" :disabled="index === 0" @click="moveImage(index, -1)">上移</button>
                <button type="button" :disabled="index === form.imagePaths.length - 1" @click="moveImage(index, 1)">下移</button>
                <button type="button" @click="form.imagePaths.splice(index, 1)">移除</button>
              </div>
            </div>
          </div>
        </div>
        <label>积分价格<el-input-number v-model="form.pointsPrice" :min="1" :max="1000000" controls-position="right" /></label>
        <label>库存<el-input-number v-model="form.stock" :min="0" :max="1000000" controls-position="right" /></label>
        <label>排序<el-input-number v-model="form.sortOrder" :min="0" :max="999999" controls-position="right" /></label>
        <fieldset>
          <legend>上架状态</legend>
          <el-radio-group v-model="form.status">
            <el-radio-button value="ACTIVE">上架</el-radio-button>
            <el-radio-button value="DISABLED">下架</el-radio-button>
          </el-radio-group>
        </fieldset>
      </form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="product-form" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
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
.product-photos { display: flex; flex-direction: column; gap: 10px; margin: 4px 0 12px; }
.product-photo { display: flex; gap: 12px; align-items: center; }
.product-photo img { width: 72px; height: 72px; object-fit: cover; border-radius: 8px; background: #edece2; }
.product-photo-actions { display: flex; gap: 8px; margin-top: 4px; }
.product-photo-actions button { border: 0; background: transparent; color: #294e43; padding: 0; cursor: pointer; }
.product-photo-actions button:disabled { color: #b7b2a6; cursor: default; }
</style>
