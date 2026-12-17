<script setup>
import TableSearch from '../components/TableSearch.vue'
import RowActions from '../components/RowActions.vue'
import EmptyState from '../components/EmptyState.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ArrowDown,
  ArrowUp,
  GripVertical,
  HelpCircle,
  RefreshCw,
  Save,
  Star,
  Trash2,
} from '@lucide/vue'
import { homepageApi } from '../api/operations'
import { apiErrorMessage, formatDate } from '../utils/content'

const loading = ref(true)
const loaded = ref(false)
const activeSection = ref('carousel')
const saving = ref(false)
const carouselSaving = ref(false)
const activeTab = ref('FEEDBACK')
const feedback = ref([])
const configured = ref([])
const webCandidates = ref([])
const miniappCandidates = ref([])
const carouselCandidates = computed({
  get: () => miniapp.value ? miniappCandidates.value : webCandidates.value,
  set: items => {
    if (miniapp.value) miniappCandidates.value = items
    else webCandidates.value = items
  },
})
const miniapp = ref(false)
const channelName = computed(() => miniapp.value ? '小程序' : '官网')
const webItems = ref([])
const miniappItems = ref([])
const carouselItems = computed({
  get: () => miniapp.value ? miniappItems.value : webItems.value,
  set: (items) => {
    if (miniapp.value) miniappItems.value = items
    else webItems.value = items
  },
})
function showChannel(isMiniapp) {
  miniapp.value = isMiniapp
  carouselSearch.value = ''
  finishCarouselDrag()
}

async function reloadCarousel() {
  loading.value = true
  try {
    const { data } = await homepageApi.carouselOptions(miniapp.value)
    carouselItems.value = data.items
    carouselCandidates.value = data.candidates
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '轮播配置加载失败'))
  } finally {
    loading.value = false
  }
}

const carouselSearch = ref('')
const draggingPhotoId = ref(null)
const guidanceOpen = ref(false)
const aboutSummary = ref('')
const aboutOfferings = ref([])
const aboutVersion = ref(0)
const aboutSaving = ref(false)
const limits = {
  FEEDBACK: 6,
}

const filteredCarouselCandidates = computed(() => {
  const keyword = carouselSearch.value.trim().toLocaleLowerCase()
  if (!keyword) return carouselCandidates.value
  return carouselCandidates.value.filter((candidate) =>
    [
      candidate.collectionTitle,
      candidate.locationText,
      candidate.description,
    ].some((value) => value?.toLocaleLowerCase().includes(keyword)),
  )
})
const carouselPhotoIds = computed(() =>
  new Set(carouselItems.value.map((item) => item.photoId)),
)
const orderedCarouselItems = computed(() =>
  [...carouselItems.value].sort((left, right) => (
    left.sortOrder - right.sortOrder || left.photoId - right.photoId
  )),
)
const candidates = computed(() => {
  return feedback.value
})
const selectedCount = computed(() =>
  configured.value.filter((item) => item.targetType === activeTab.value && item.valid !== false).length,
)
const invalidFeatures = computed(() =>
  configured.value.filter((item) => item.targetType === 'FEEDBACK' && item.valid === false),
)
const autoDisplayedFeedback = computed(() =>
  configured.value.some((item) => item.targetType === 'FEEDBACK' && item.valid !== false) ? [] : candidates.value.slice(0, 3),
)
const activeLimit = computed(() => limits[activeTab.value])

onMounted(loadSettings)

/**
 * 并行加载首页运营三块配置：精选评价、作品轮播与关于文案（只保留评价类推荐项）。
 * @returns {Promise<void>}
 */
async function loadSettings() {
  loading.value = true
  try {
    const [featuresResponse, carouselResponse, miniappResponse, aboutResponse] = await Promise.all([
      homepageApi.options(),
      homepageApi.carouselOptions(),
      homepageApi.carouselOptions(true),
      homepageApi.about(),
    ])
    feedback.value = featuresResponse.data.feedback
    configured.value = featuresResponse.data.features
      .filter((item) => item.targetType === 'FEEDBACK')
      .map((item) => ({ ...item }))
    webCandidates.value = carouselResponse.data.candidates
    miniappCandidates.value = miniappResponse.data.candidates
    webItems.value = carouselResponse.data.items
    miniappItems.value = miniappResponse.data.items
    aboutSummary.value = aboutResponse.data.summary || ''
    aboutOfferings.value = [...(aboutResponse.data.offerings || [])]
    aboutVersion.value = aboutResponse.data.version
    loaded.value = true
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '首页运营配置加载失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 按照片 id 查找已选轮播项，未选返回 undefined。
 * @param {number} photoId 照片 id
 * @returns {Object|undefined} 轮播项或 undefined
 */
function carouselItemFor(photoId) {
  return carouselItems.value.find((item) => item.photoId === photoId)
}

/**
 * 勾选/取消轮播候选照片：新增时校验最多 5 张，并带默认焦点与排序加入已选。
 * @param {Object} candidate 候选照片
 * @param {boolean} selected 是否勾选
 */
function toggleCarouselCandidate(candidate, selected) {
  const existing = carouselItemFor(candidate.photoId)
  if (!selected && existing) {
    carouselItems.value = carouselItems.value.filter((item) => item !== existing)
    return
  }
  if (selected && !existing) {
    if (carouselItems.value.length >= 5) {
      ElMessage.warning('首页轮播最多选择 5 张照片')
      return
    }
    carouselItems.value.push({
      photoId: candidate.photoId,
      collectionTitle: candidate.collectionTitle,
      collectionId: candidate.collectionId,
      originalUrl: candidate.originalUrl,
      description: candidate.description,
      eventDate: candidate.eventDate,
      locationText: candidate.locationText,
      previewUrl: candidate.previewUrl,
      thumbnailUrl: candidate.thumbnailUrl,
      width: candidate.width,
      height: candidate.height,
      sortOrder: (carouselItems.value.length + 1) * 10,
      focalX: 50,
      focalY: 50,
      valid: true,
      invalidReason: null,
    })
  }
}

/**
 * 从已选轮播中移除指定项。
 * @param {Object} item 轮播项
 */
function removeCarouselItem(item) {
  carouselItems.value = carouselItems.value.filter((candidate) => candidate !== item)
}

/**
 * 判断轮播候选是否禁用（未选且已选满 5 张时禁用）。
 * @param {Object} candidate 候选照片
 * @returns {boolean} 是否禁用
 */
function carouselCandidateDisabled(candidate) {
  return !carouselPhotoIds.value.has(candidate.photoId) && carouselItems.value.length >= 5
}

/**
 * 生成轮播预览图的背景样式（图片地址与焦点对齐位置）。
 * @param {Object} item 轮播项
 * @returns {Object} 背景样式对象
 */
function carouselPreviewStyle(item) {
  const imageUrl = item.previewUrl || item.thumbnailUrl
  return {
    backgroundImage: imageUrl ? `url(${imageUrl})` : 'none',
    backgroundPosition: `${Number(item.focalX)}% ${Number(item.focalY)}%`,
  }
}

/**
 * 生成轮播焦点标记的位置样式（按焦点百分比定位）。
 * @param {Object} item 轮播项
 * @returns {Object} 位置样式对象
 */
function carouselFocusPointStyle(item) {
  return {
    left: `${Number(item.focalX)}%`,
    top: `${Number(item.focalY)}%`,
  }
}

/**
 * 把轮播失效原因枚举转成中文提示，未知原因给通用文案。
 * @param {string} reason 失效原因枚举
 * @returns {string} 失效提示文案
 */
function carouselInvalidText(reason) {
  return {
    COLLECTION_NOT_AVAILABLE: '作品已删除或不存在',
    COLLECTION_NOT_PUBLIC: '作品已下架、隐藏或审核状态发生变化',
    COLLECTION_COVER_REQUIRED: '作品集未设置封面',
    COLLECTION_COVER_NOT_AVAILABLE: '作品照片已删除或未通过审核',
    ASSET_NOT_AVAILABLE: '图片处理失败或不可用',
  }[reason] || '作品当前不可用于首页轮播'
}

/**
 * 拼轮播项的地点与日期文案，都没有时显示占位提示。
 * @param {Object} item 轮播项
 * @returns {string} 地点日期文案
 */
function carouselDateLocation(item) {
  return [
    item.locationText,
    item.eventDate ? formatDate(item.eventDate) : null,
  ].filter(Boolean).join(' · ') || '未填写作品集地点和日期'
}

/**
 * 把轮播项排序重排为 10、20、30… 的间隔序号，便于后续插入与拖拽。
 * @param {Array} items 轮播项数组（按目标顺序）
 * @returns {Array} 重排后的轮播项数组
 */
function normalizeCarouselOrder(items) {
  return items.map((item, index) => ({
    ...item,
    sortOrder: (index + 1) * 10,
  }))
}

/**
 * 把轮播项上/下移一位并重排序号（越界忽略）。
 * @param {Object} item 轮播项
 * @param {number} direction 移动方向（-1 上移、1 下移）
 */
function moveCarouselItem(item, direction) {
  const items = [...orderedCarouselItems.value]
  const index = items.findIndex((candidate) => candidate.photoId === item.photoId)
  const nextIndex = index + direction
  if (index < 0 || nextIndex < 0 || nextIndex >= items.length) return
  const [moved] = items.splice(index, 1)
  items.splice(nextIndex, 0, moved)
  carouselItems.value = normalizeCarouselOrder(items)
}

/**
 * 开始拖拽轮播项：记录被拖照片 id 并写入拖拽数据。
 * @param {Object} item 轮播项
 * @param {DragEvent} event 拖拽事件
 */
function startCarouselDrag(item, event) {
  draggingPhotoId.value = item.photoId
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(item.photoId))
}

/**
 * 放下拖拽的轮播项：把被拖项移到目标项位置并重排序号。
 * @param {Object} targetItem 放下位置的目标轮播项
 * @param {DragEvent} event 拖拽事件
 */
function dropCarouselItem(targetItem, event) {
  event.preventDefault()
  const sourceId = Number(event.dataTransfer.getData('text/plain'))
  if (!sourceId || sourceId === targetItem.photoId) return
  const items = [...orderedCarouselItems.value]
  const sourceIndex = items.findIndex((item) => item.photoId === sourceId)
  const targetIndex = items.findIndex((item) => item.photoId === targetItem.photoId)
  if (sourceIndex < 0 || targetIndex < 0) return
  const [moved] = items.splice(sourceIndex, 1)
  items.splice(targetIndex, 0, moved)
  carouselItems.value = normalizeCarouselOrder(items)
  draggingPhotoId.value = null
}

/**
 * 结束轮播拖拽并清除拖拽状态。
 */
function finishCarouselDrag() {
  draggingPhotoId.value = null
}

/**
 * 按目标 id 查找当前页签下已配置的推荐项，未配置返回 undefined。
 * @param {number} targetId 目标内容 id
 * @returns {Object|undefined} 推荐配置项或 undefined
 */
function featureFor(targetId) {
  return configured.value.find(
    (item) => item.targetType === activeTab.value && item.targetId === targetId,
  )
}

/**
 * 勾选/取消精选评价候选：新增时校验当前类型上限，并按顺序追加配置。
 * @param {Object} candidate 候选评价
 * @param {boolean} selected 是否勾选
 */
function toggleCandidate(candidate, selected) {
  const existing = featureFor(candidate.id)
  if (!selected && existing) {
    configured.value = configured.value.filter((item) => item !== existing)
    return
  }
  if (selected && !existing) {
    const current = configured.value.filter((item) => item.targetType === activeTab.value)
    if (current.length >= activeLimit.value) {
      ElMessage.warning(`当前类型最多推荐 ${activeLimit.value} 条内容`)
      return
    }
    configured.value.push({
      targetType: activeTab.value,
      targetId: candidate.id,
      sortOrder: (current.length + 1) * 10,
      pinned: false,
    })
  }
}

/**
 * 判断候选是否禁用（未选且已达当前类型上限时禁用）。
 * @param {Object} candidate 候选评价
 * @returns {boolean} 是否禁用
 */
function candidateDisabled(candidate) {
  return !featureFor(candidate.id) && selectedCount.value >= activeLimit.value
}

/**
 * 生成候选标题文案（评价类显示客户与创作者，其余显示标题）。
 * @param {Object} candidate 候选内容
 * @returns {string} 标题文案
 */
function candidateTitle(candidate) {
  if (activeTab.value === 'FEEDBACK') {
    return `${candidate.customerDisplayName} · ${candidate.creatorDisplayName || '创作者'}`
  }
  return candidate.title
}

/**
 * 生成候选副文案（评价内容）。
 * @param {Object} candidate 候选内容
 * @returns {string} 副文案
 */
function candidateMeta(candidate) {
  return candidate.content
}

/**
 * 发布首页轮播配置：按当前顺序重排序号后整体提交，并以服务端结果刷新候选与已选。
 * @returns {Promise<void>}
 */
async function saveCarousel() {
  if (carouselSaving.value) return
  carouselSaving.value = true
  try {
    const items = normalizeCarouselOrder(orderedCarouselItems.value).map(({
      photoId,
      sortOrder,
      focalX,
      focalY,
    }) => ({
      photoId,
      sortOrder,
      focalX,
      focalY,
    }))
    const { data } = await homepageApi.replaceCarousel(items, miniapp.value)
    carouselCandidates.value = data.candidates
    carouselItems.value = data.items.map((item) => ({ ...item }))
    ElMessage.success(channelName.value + '首页轮播已发布')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '首页轮播配置保存失败'))
  } finally {
    carouselSaving.value = false
  }
}

/**
 * 移除一条已失效的首页推荐配置（保存时一并生效）。
 * @param {Object} item 失效推荐项
 */
function removeInvalidFeature(item) {
  configured.value = configured.value.filter((candidate) => candidate !== item)
}

/**
 * 发布首页精选评价配置：过滤失效项后整体提交，并以服务端结果刷新配置。
 * @returns {Promise<void>}
 */
async function saveFeatures() {
  saving.value = true
  try {
    const items = configured.value
      .filter((item) => item.valid !== false)
      .map(({ targetType, targetId, sortOrder, pinned }) => ({
      targetType,
      targetId,
      sortOrder,
      pinned,
    }))
    const { data } = await homepageApi.replace(items)
    configured.value = data.features
      .filter((item) => item.targetType === 'FEEDBACK')
      .map((item) => ({ ...item }))
    ElMessage.success('首页推荐配置已发布')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '首页推荐配置保存失败'))
  } finally {
    saving.value = false
  }
}
/**
 * 发布首页关于文案：介绍必填，带版本号提交并同步最新文案与版本号。
 * @returns {Promise<void>}
 */
async function saveAbout() {
  const summary = aboutSummary.value.trim()
  if (!summary) {
    ElMessage.warning('请填写介绍')
    return
  }
  aboutSaving.value = true
  try {
    const { data } = await homepageApi.replaceAbout({
      version: aboutVersion.value,
      summary,
    })
    aboutSummary.value = data.summary
    aboutOfferings.value = [...(data.offerings || [])]
    aboutVersion.value = data.version
    ElMessage.success('介绍已发布')
  } catch (error) {
    ElMessage.error(apiErrorMessage(error, '介绍发布失败'))
  } finally {
    aboutSaving.value = false
  }
}

/**
 * 组装轮播项行操作（上移/下移/移除），首尾项禁用对应方向。
 * @param {Object} item 轮播项
 * @returns {Array} 行操作配置数组
 */
function carouselActions(item) {
  return [
    { key: 'up', label: '上移', icon: ArrowUp, disabled: orderedCarouselItems.value[0] === item, onClick: () => moveCarouselItem(item, -1) },
    { key: 'down', label: '下移', icon: ArrowDown, disabled: orderedCarouselItems.value[orderedCarouselItems.value.length - 1] === item, onClick: () => moveCarouselItem(item, 1) },
    { key: 'remove', label: '移除轮播作品', icon: Trash2, danger: true, onClick: () => removeCarouselItem(item) },
  ]
}
</script>

<template>
  <main class="dashboard-content management-content" v-loading="loading">
    <nav class="homepage-section-tabs" aria-label="首页运营内容">
      <button type="button" :aria-pressed="activeSection === 'carousel'" @click="activeSection = 'carousel'">作品轮播</button>
      <button type="button" :aria-pressed="activeSection === 'feedback'" @click="activeSection = 'feedback'">客户评价</button>
      <button type="button" :aria-pressed="activeSection === 'about'" @click="activeSection = 'about'">关于糖诗</button>
    </nav>


    <div v-if="!loaded" class="homepage-skeleton" role="status" aria-label="正在加载首页运营配置">
      <div class="homepage-skeleton-bar"></div>
      <div class="homepage-skeleton-bar short"></div>
      <div class="homepage-skeleton-block"></div>
    </div>

    <section :inert="carouselSaving" v-show="loaded && activeSection === 'carousel'" class="dashboard-section management-panel homepage-carousel-panel">
      <div class="channel-switch" role="group" aria-label="轮播发布位置">
        <button type="button" :disabled="loading || carouselSaving" :aria-pressed="!miniapp" @click="showChannel(false)">官网轮播</button>
        <button type="button" :disabled="loading || carouselSaving" :aria-pressed="miniapp" @click="showChannel(true)">小程序轮播</button>
      </div>
      <p class="homepage-inline-help">{{ miniapp ? '推荐使用 9:16 竖图（1080 × 1920 像素）。横图和方图也可使用，全屏展示时边缘可能被裁切，请预览并调整焦点。' : '建议使用 16:9 横图，同时预览手机浏览器的取景。' }}只发布当前端，切换时保留另一端草稿。</p>
      <div class="management-toolbar homepage-toolbar">
        <div class="homepage-panel-title">
          <strong>{{ channelName }}首页</strong>
          <span>{{ carouselItems.length }} / 5</span>
        </div>
        <div class="toolbar-commands">
          <button
            class="icon-command"
            type="button"
            aria-label="查看填写说明"
            title="查看填写说明"
            :aria-expanded="guidanceOpen"
            @click="guidanceOpen = !guidanceOpen"
          >
            <HelpCircle :size="17" />
          </button>
          <button class="icon-command" type="button" aria-label="重新加载" title="重新加载" :disabled="carouselSaving" @click="reloadCarousel">
            <RefreshCw :size="17" />
          </button>
          <button
            class="primary-command compact-command"
            type="button"
            :disabled="carouselSaving"
            @click="saveCarousel"
          >
            <Save :size="17" />发布{{ channelName }}轮播
          </button>
        </div>
      </div>

      <div v-if="guidanceOpen" class="homepage-guidance">
        <strong>填写说明</strong>
        <span>只能选择已审核、已发布、公开且图片通过审核的作品照片。</span>
        <span>地点、日期和摘要来自作品集；需要修改时请回到作品集编辑页。</span>
        <span>官网和小程序分别设置照片、顺序和焦点。只有超出画框的方向能移动，实际取景随屏幕比例变化。</span>
      </div>

      <div v-if="orderedCarouselItems.length" class="carousel-selection-list">
        <article
          v-for="item in orderedCarouselItems"
          :key="channelName + item.photoId"
          :class="[
            'carousel-selection-item',
            {
              invalid: !item.valid,
              dragging: draggingPhotoId === item.photoId,
            },
          ]"
          @dragover.prevent
          @drop="dropCarouselItem(item, $event)"
          @dragend="finishCarouselDrag"
        >
          <div class="carousel-item-actions">
            <button
              class="icon-command drag-handle"
              type="button"
              draggable="true"
              aria-label="拖动排序"
              title="拖动排序"
              @dragstart="startCarouselDrag(item, $event)"
            >
              <GripVertical :size="17" />
            </button>

          </div>
          <div class="carousel-selection-copy">
            <strong>{{ item.collectionTitle || `作品集 #${item.photoId}` }}</strong>
            <span>{{ carouselDateLocation(item) }}</span>
            <span v-if="item.description" class="carousel-description">{{ item.description }}</span>
            <span v-if="!item.valid" class="negative-text">{{ carouselInvalidText(item.invalidReason) }}，请移除后发布</span>
          </div>
          <div class="carousel-preview-pair" :aria-label="channelName + '取景预览'">
            <div v-if="!miniapp" class="carousel-preview-box">
              <span>桌面</span>
              <div class="carousel-selection-preview desktop" :style="carouselPreviewStyle(item)">
                <i :style="carouselFocusPointStyle(item)"></i>
              </div>
            </div>
            <div class="carousel-preview-box">
              <span>{{ miniapp ? '小程序' : '手机网页' }}</span>
              <div class="carousel-selection-preview mobile" :style="carouselPreviewStyle(item)">
                <i :style="carouselFocusPointStyle(item)"></i>
              </div>
            </div>
          </div>
          <label class="carousel-focus-control">
            <span>水平焦点 <strong>{{ Number(item.focalX) }}%</strong></span>
            <el-slider :disabled="carouselSaving" v-model="item.focalX" :min="0" :max="100" />
          </label>
          <label class="carousel-focus-control">
            <span>垂直焦点 <strong>{{ Number(item.focalY) }}%</strong></span>
            <el-slider :disabled="carouselSaving" v-model="item.focalY" :min="0" :max="100" />
          </label>
          <RowActions class="carousel-row-actions" :label="item.collectionTitle || `轮播图片 ${item.photoId}`" :actions="carouselActions(item)" :busy="carouselSaving" />
        </article>
      </div>
      <EmptyState v-else text="未手动选择时，自动展示最近发布的公开作品封面" />

      <div class="carousel-candidate-toolbar">
        <TableSearch v-model="carouselSearch" placeholder="搜索作品集" aria-label="搜索轮播候选作品集" />
        <span class="section-count">可选作品 {{ filteredCarouselCandidates.length }}</span>
      </div>
      <div class="carousel-candidate-grid">
        <article
          v-for="candidate in filteredCarouselCandidates"
          :key="candidate.photoId"
          :class="[
            'carousel-candidate',
            {
              selected: carouselPhotoIds.has(candidate.photoId),
              disabled: carouselCandidateDisabled(candidate),
            },
          ]"
        >
          <div class="carousel-candidate-image">
            <img
              v-if="candidate.thumbnailUrl || candidate.previewUrl"
              :src="candidate.thumbnailUrl || candidate.previewUrl"
              :alt="candidate.collectionTitle"
              loading="lazy"
            />
            <span v-else class="carousel-candidate-empty">暂无图片</span>
            <el-checkbox
              :model-value="carouselPhotoIds.has(candidate.photoId)"
              :disabled="carouselCandidateDisabled(candidate)"
              :aria-label="`选择${candidate.collectionTitle}作品`"
              @change="toggleCarouselCandidate(candidate, $event)"
            />
          </div>
          <strong>{{ candidate.collectionTitle }}</strong>
          <span>{{ candidate.locationText || '未填写作品集地点' }}</span>
          <small v-if="candidate.eventDate">{{ formatDate(candidate.eventDate) }}</small>
        </article>
        <EmptyState v-if="!loading && filteredCarouselCandidates.length === 0" class="carousel-empty" text="当前没有可选的公开作品" />
      </div>
    </section>

    <section v-show="loaded && activeSection === 'feedback'" class="dashboard-section management-panel">
      <div class="management-toolbar homepage-toolbar">
        <div class="segmented-control" aria-label="首页内容类型">
          <button type="button" :class="{ active: activeTab === 'FEEDBACK' }" @click="activeTab = 'FEEDBACK'">
            客户评价
          </button>
        </div>
        <div class="toolbar-commands">
          <span class="section-count">当前选择 {{ selectedCount }} / {{ activeLimit }}</span>
          <button class="icon-command" type="button" aria-label="重新加载" title="重新加载" :disabled="carouselSaving" @click="loadSettings">
            <RefreshCw :size="17" />
          </button>
          <button class="primary-command compact-command" type="button" :disabled="saving" @click="saveFeatures">
            <Save :size="17" />发布配置
          </button>
        </div>
      </div>

      <p class="homepage-inline-help">
        勾选后再发布，首页就只显示这些评价。一条都没选时，首页会显示最新的公开评价。排序数字越小越靠前，置顶的排在前面。
      </p>
      <p v-if="autoDisplayedFeedback.length" class="homepage-inline-help">
        <strong>当前首页实际展示（未手动选择，自动取最新公开评价）：</strong>
        <span v-for="(candidate, index) in autoDisplayedFeedback" :key="candidate.id">
          {{ index + 1 }}. {{ candidateTitle(candidate) }}{{ index < autoDisplayedFeedback.length - 1 ? '；' : '' }}
        </span>
      </p>

      <div v-if="invalidFeatures.length" class="homepage-invalid-list">
        <article v-for="item in invalidFeatures" :key="`invalid-${item.targetId}`" class="homepage-invalid-item">
          <strong>{{ item.title || `评价 #${item.targetId}` }}</strong>
          <span>{{ item.invalidReason || '该评价已取消公开，首页不会展示' }}，发布配置时将自动移除</span>
          <button type="button" @click="removeInvalidFeature(item)">移除</button>
        </article>
      </div>

      <div class="homepage-candidate-list">
        <article v-for="candidate in candidates" :key="candidate.id" class="homepage-candidate">
          <el-checkbox
            :model-value="Boolean(featureFor(candidate.id))"
            :disabled="candidateDisabled(candidate)"
            :aria-label="`推荐${candidateTitle(candidate)}`"
            @change="toggleCandidate(candidate, $event)"
          />
          <img
            v-if="activeTab !== 'FEEDBACK' && (candidate.coverThumbnailUrl || candidate.coverPreviewUrl)"
            :src="candidate.coverThumbnailUrl || candidate.coverPreviewUrl"
            alt=""
            loading="lazy"
          />
          <div v-else class="homepage-candidate-icon">
            <Star :size="18" />
          </div>
          <div class="homepage-candidate-copy">
            <strong>{{ candidateTitle(candidate) }}</strong>
            <span>{{ candidateMeta(candidate) }}</span>
          </div>
          <template v-if="featureFor(candidate.id)">
            <label class="homepage-order">
              排序
              <el-input-number
                v-model="featureFor(candidate.id).sortOrder"
                :min="0"
                :max="999999"
                controls-position="right"
              />
            </label>
            <label class="homepage-pin">
              置顶
              <el-switch v-model="featureFor(candidate.id).pinned" />
            </label>
          </template>
        </article>
        <EmptyState v-if="!loading && candidates.length === 0" text="当前没有可推荐的公开内容" />
      </div>
    </section>

    <section v-show="loaded && activeSection === 'about'" class="dashboard-section management-panel">
      <div class="management-toolbar homepage-toolbar">
        <div class="homepage-panel-title">
          <strong>关于糖诗</strong>
        </div>
        <div class="toolbar-commands">
          <button class="icon-command" type="button" aria-label="重新加载" title="重新加载" :disabled="carouselSaving" @click="loadSettings">
            <RefreshCw :size="17" />
          </button>
          <button class="primary-command compact-command" type="button" :disabled="aboutSaving" @click="saveAbout">
            <Save :size="17" />发布介绍
          </button>
        </div>
      </div>
      <p class="homepage-inline-help">这段介绍显示在官网和小程序首页的「关于糖诗」区域。项目名称就是已公开的作品分类，在「作品分类」里调整顺序和名称。点一个名称会打开这一类的作品。</p>
      <label class="brand-about-summary">
        介绍
        <textarea v-model="aboutSummary" maxlength="400" rows="4" />
      </label>
      <div class="brand-about-names">
        <span v-for="item in aboutOfferings" :key="item.id">{{ item.name }}</span>
        <p v-if="!aboutOfferings.length">还没有公开的作品分类。</p>
      </div>
    </section>
  </main>
</template>

<style scoped>
.channel-switch {
  display: inline-flex;
  justify-self: start;
  padding: 4px;
  gap: 4px;
  background: var(--soft);
  border-radius: 6px;
}
.channel-switch button {
  font-size: 14px;
  line-height: 20px;
  padding: 10px 18px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--ink);
  cursor: pointer;
}
.channel-switch button[aria-pressed="true"] {
  background: var(--ink);
  color: white;
}
@media (max-width: 760px) {
  .channel-switch { display: grid; grid-template-columns: 1fr 1fr; justify-self: stretch; }
  .channel-switch button { padding-inline: 4px; min-height: 44px; }
  .homepage-toolbar { align-items: stretch; }
  .homepage-panel-title { justify-content: space-between; }
}
</style>
