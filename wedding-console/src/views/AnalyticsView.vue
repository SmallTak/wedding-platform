<script setup>
import { computed, onMounted, ref } from 'vue'
import { RefreshCw } from '@lucide/vue'
import { analyticsApi } from '../api/operations'
import { apiErrorMessage } from '../utils/content'

const loading = ref(false)
const loaded = ref(false)
const errorMessage = ref('')
const days = ref(30)
const overview = ref({
  days: 30,
  startDate: null,
  endDate: null,
  summary: {
    pageViews: 0,
    uniqueVisitors: 0,
    collectionViews: 0,
    inquiryCount: 0,
    creatorUploadCount: 0,
    pendingContent: 0,
    rejectedContent: 0,
    publishedContent: 0,
    offlineContent: 0,
  },
  totals: {
    totalPageViews: 0,
    todayPageViews: 0,
    todayUniqueVisitors: 0,
    totalCollections: 0,
    publicCollections: 0,
    totalFavorites: 0,
    totalCustomers: 0,
    totalFeedback: 0,
    totalPointsIssued: 0,
  },
  trend: [],
  topCollections: [],
  categories: [],
})

const totalsCards = computed(() => {
  const t = overview.value.totals || {}
  const s = overview.value.summary
  return [
    { label: '总访问量', value: t.totalPageViews, note: '官网累计有效访问', tone: 'ink' },
    { label: '今日访问', value: t.todayPageViews, note: `今日独立访客 ${formatNumber(t.todayUniqueVisitors)}`, tone: 'green' },
    { label: '作品集', value: t.totalCollections, note: `其中公开 ${formatNumber(t.publicCollections)}`, tone: 'amber' },
    { label: '总收藏', value: t.totalFavorites, note: '客户累计收藏次数', tone: 'red' },
    { label: '客户数', value: t.totalCustomers, note: '注册客户账号', tone: 'ink' },
    { label: '评价数', value: t.totalFeedback, note: '累计客户评价', tone: 'green' },
    { label: '积分发放总量', value: t.totalPointsIssued, note: '累计发放积分', tone: 'amber' },
    { label: `近 ${days.value} 天访客`, value: s.uniqueVisitors, note: `近 ${days.value} 天访问 ${formatNumber(s.pageViews)}`, tone: 'red' },
  ]
})

const businessMetrics = computed(() => [
  { label: '咨询线索', value: overview.value.summary.inquiryCount, note: `近 ${days.value} 天` },
  { label: '创作者上传', value: overview.value.summary.creatorUploadCount, note: `近 ${days.value} 天图片` },
  { label: '待审核内容', value: overview.value.summary.pendingContent, note: '当前作品集' },
  { label: '被驳回内容', value: overview.value.summary.rejectedContent, note: '当前部分驳回' },
  { label: '已发布内容', value: overview.value.summary.publishedContent, note: '当前作品集' },
  { label: '已下架内容', value: overview.value.summary.offlineContent, note: '当前作品集' },
])

/**
 * 把图表最大值向上取整到 1/2/5/10 的整齐刻度（最小 4），避免 Y 轴刻度零碎。
 * @param {number} value 原始最大值
 * @returns {number} 取整后的刻度上限
 */
function niceCeil(value) {
  if (value <= 4) return 4
  const magnitude = 10 ** Math.floor(Math.log10(value))
  const normalized = value / magnitude
  const step = normalized <= 1 ? 1 : normalized <= 2 ? 2 : normalized <= 5 ? 5 : 10
  return step * magnitude
}

const chartMaximum = computed(() => niceCeil(Math.max(
  1,
  ...overview.value.trend.flatMap((item) => [item.pageViews, item.collectionViews]),
)))

const yTicks = computed(() => [1, 0.75, 0.5, 0.25, 0].map((ratio) => ({
  ratio,
  label: formatNumber(Math.round(chartMaximum.value * ratio)),
})))

const hasTraffic = computed(() =>
  overview.value.trend.some((item) => item.pageViews > 0 || item.collectionViews > 0),
)

const visibleCategories = computed(() =>
  (overview.value.categories || []).filter((item) => item.collectionCount > 0),
)

const categoryMaximum = computed(() => Math.max(
  1,
  ...visibleCategories.value.map((item) => item.collectionCount),
))

onMounted(loadOverview)

/**
 * 按当前天数加载统计概览（汇总、趋势、热门作品与分类分布），失败时展示错误提示。
 * @returns {Promise<void>}
 */
async function loadOverview() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await analyticsApi.overview(days.value)
    overview.value = data
    loaded.value = true
  } catch (error) {
    errorMessage.value = apiErrorMessage(error, '统计数据加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 切换统计周期并重新加载（天数未变时忽略）。
 * @param {number} value 统计天数
 */
function changeDays(value) {
  if (days.value === value) return
  days.value = value
  loadOverview()
}

/**
 * 按图表上限把趋势值换算成柱高百分比（非零时最小 4% 保证可见）。
 * @param {number} value 趋势数值
 * @returns {string} CSS 高度百分比
 */
function barHeight(value) {
  if (!value) return '0%'
  return `${Math.max(4, (value / chartMaximum.value) * 100)}%`
}

/**
 * 按分类最大值把作品数换算成条形宽度百分比（最小 3% 保证可见）。
 * @param {Object} item 分类统计项
 * @returns {string} CSS 宽度百分比
 */
function categoryWidth(item) {
  return `${Math.max(3, (item.collectionCount / categoryMaximum.value) * 100)}%`
}

/**
 * 把数字格式化为带千分位的中文数字，空值按 0 处理。
 * @param {number} value 数值
 * @returns {string} 格式化后的数字
 */
function formatNumber(value) {
  return new Intl.NumberFormat('zh-CN').format(value || 0)
}

/**
 * 把趋势日期格式化为月-日短日期，空值返回空串。
 * @param {string} value 日期字符串（YYYY-MM-DD）
 * @returns {string} 短日期文案
 */
function formatDay(value) {
  if (!value) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
  }).format(new Date(`${value}T00:00:00`))
}
</script>

<template>
  <main class="dashboard-content analytics-content" v-loading="loading">
    <section class="metric-grid" aria-label="站内概览">
      <article v-for="metric in totalsCards" :key="metric.label" class="metric-item">
        <span :class="['metric-indicator', metric.tone, { muted: !metric.value }]"></span>
        <p>{{ metric.label }}</p>
        <strong>{{ loaded ? formatNumber(metric.value) : '—' }}</strong>
        <small>{{ metric.note }}</small>
      </article>
    </section>

    <p v-if="errorMessage" class="dashboard-error">{{ errorMessage }}<button class="dashboard-retry" type="button" @click="loadOverview">重试</button></p>

    <section class="dashboard-section">
      <div class="section-title-row analytics-section-heading">
        <div>
          <p>Traffic trend</p>
          <h2>访问趋势</h2>
        </div>
        <div class="analytics-heading-actions">
          <div class="segmented-control" aria-label="统计周期">
            <button :class="{ active: days === 7 }" type="button" @click="changeDays(7)">近 7 天</button>
            <button :class="{ active: days === 30 }" type="button" @click="changeDays(30)">近 30 天</button>
          </div>
          <button class="icon-command" type="button" aria-label="刷新统计" title="刷新统计" @click="loadOverview">
            <RefreshCw :size="17" />
          </button>
        </div>
      </div>

      <div class="analytics-legend" aria-label="趋势图图例">
        <span><i class="page"></i>官网访问</span>
        <span><i class="content"></i>作品浏览</span>
      </div>
      <div v-if="!loading && !hasTraffic" class="dashboard-empty analytics-empty">
        <span>当前周期暂无访问数据，官网有访问后会在这里显示趋势</span>
      </div>
      <div v-else class="analytics-chart-wrap">
        <div class="analytics-yaxis" aria-hidden="true">
          <span v-for="tick in yTicks" :key="tick.ratio" :style="{ bottom: `calc(${tick.ratio * 100}% - 7px)` }">{{ tick.label }}</span>
        </div>
        <div class="analytics-chart-scroll">
          <div
            class="analytics-chart"
            :style="{ '--analytics-columns': overview.trend.length || 1 }"
          >
            <div class="analytics-gridlines" aria-hidden="true">
              <i v-for="tick in yTicks" :key="tick.ratio" :style="{ bottom: `${tick.ratio * 100}%` }"></i>
            </div>
            <div v-for="item in overview.trend" :key="item.date" class="analytics-chart-column">
              <div class="analytics-chart-bars">
                <i
                  class="page"
                  :style="{ height: barHeight(item.pageViews) }"
                  :title="`${item.date} 官网访问 ${item.pageViews}，独立访客 ${item.uniqueVisitors}`"
                ></i>
                <i
                  class="content"
                  :style="{ height: barHeight(item.collectionViews) }"
                  :title="`${item.date} 作品浏览 ${item.collectionViews}`"
                ></i>
              </div>
              <span>{{ formatDay(item.date) }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="dashboard-section">
      <div class="section-title-row">
        <div>
          <p>Business overview</p>
          <h2>业务概览</h2>
        </div>
      </div>
      <div class="analytics-business-grid">
        <div v-for="metric in businessMetrics" :key="metric.label">
          <span>{{ metric.label }}</span>
          <strong>{{ loaded ? formatNumber(metric.value) : '—' }}</strong>
          <small>{{ metric.note }}</small>
        </div>
      </div>
    </section>

    <section class="dashboard-split analytics-popular-grid">
      <div class="dashboard-section compact-section">
        <div class="section-title-row">
          <div><p>Popular collections</p><h2>热门作品</h2></div>
        </div>
        <div v-if="overview.topCollections.length" class="analytics-ranking">
          <article v-for="(item, index) in overview.topCollections" :key="item.targetId">
            <span>{{ index + 1 }}</span>
            <img v-if="item.coverThumbnailUrl" class="analytics-thumb" :src="item.coverThumbnailUrl" :alt="item.title" loading="lazy" />
            <div v-else class="analytics-thumb analytics-thumb-empty"></div>
            <div>
              <strong>{{ item.title }}</strong>
              <small>收藏 {{ formatNumber(item.favoriteCount) }} · 访问 {{ formatNumber(item.views) }} · 访客 {{ formatNumber(item.uniqueVisitors) }}</small>
            </div>
            <b>{{ formatNumber(item.favoriteCount) }}</b>
          </article>
        </div>
        <div v-else class="dashboard-empty">暂无收藏或浏览数据，有客户收藏、浏览作品后会在这里排行</div>
      </div>

      <div class="dashboard-section compact-section">
        <div class="section-title-row">
          <div><p>Categories</p><h2>分类分布</h2></div>
        </div>
        <div v-if="visibleCategories.length" class="analytics-categories">
          <article v-for="item in visibleCategories" :key="item.categoryId">
            <div class="analytics-category-head">
              <strong>{{ item.categoryName }}</strong>
              <small>{{ formatNumber(item.collectionCount) }} 个 · 公开 {{ formatNumber(item.publicCount) }}</small>
            </div>
            <div class="analytics-category-bar"><i :style="{ width: categoryWidth(item) }"></i></div>
          </article>
        </div>
        <div v-else class="dashboard-empty">暂无作品分类数据</div>
      </div>
    </section>
  </main>
</template>
