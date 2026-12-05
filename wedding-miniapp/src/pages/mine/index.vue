<script setup>
import { computed, ref, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { session, login, logout, notify, ensureLogin, refreshProfile, media, request } from '../../lib/api'
import { favorites, refreshFavorites } from '../../lib/favorites'
import { cartCount } from '../../lib/cart'

const busy = ref(false), error = ref('')
const points = ref(null), pointsError = ref('')
const favoriteTotal = ref(null)
const savedWorks = ref([])
const pending = ref([])
const pendingCount = ref(0)
let pointsGeneration = 0
let shelfGeneration = 0

watch(() => session.generation, () => {
  pointsGeneration++
  shelfGeneration++
  points.value = null
  pointsError.value = ''
  error.value = ''
  favoriteTotal.value = null
  savedWorks.value = []
  pending.value = []
  pendingCount.value = 0
}, { flush: 'sync' })

/**
 * 我的页展示名：优先昵称，其次 displayName，未登录/无名时兜底欢迎语。
 */
const displayName = computed(() => session.user?.nickname || session.user?.displayName || '欢迎来到糖诗美学')
/**
 * 我的页副信息行：已登录时把城市与出生日期用「 · 」拼接，缺项自动跳过。
 */
const metaLine = computed(() => {
  if (!session.token) return ''
  return [session.user?.city, session.user?.birthDate].filter(Boolean).join(' · ')
})
/**
 * 收藏总数：优先用收藏接口返回的 totalElements，未拉到时用全局收藏 ids 长度，再没有返回 null 表示未知。
 */
const favoriteCount = computed(() => {
  if (favoriteTotal.value != null) return favoriteTotal.value
  return favorites.loaded ? favorites.ids.length : null
})
// 灵感册进度（攒满 6 件生成，与官网口径一致）
const INSPIRATION_MIN = 6
/**
 * 灵感册进度文案：按收藏数生成「已生成/再收藏 X 件生成/还没有收藏」等提示（满 6 件生成）。
 */
const inspirationNote = computed(() => {
  if (!session.token) return '喜欢的妆造会留在这里'
  const count = favoriteCount.value
  if (count == null) return '喜欢的妆造会留在这里'
  if (count >= INSPIRATION_MIN) return `灵感册已生成 · ${count} 份喜欢`
  if (!count) return '还没有收藏'
  return `已收藏 ${count} 件，再收藏 ${INSPIRATION_MIN - count} 件生成灵感册`
})
/**
 * 兑换入口右侧文案：未登录提示登录，已登录按待自取笔数展示「X 笔待自取」或「查看记录」。
 */
const redemptionSide = computed(() => {
  if (!session.token) return '登录后查看'
  if (!pendingCount.value) return '查看记录'
  return pendingCount.value === 1 ? '1 笔待自取' : `${pendingCount.value} 笔待自取`
})
/**
 * 积分入口右侧文案：按登录/加载中/加载失败/已加载四种状态展示余额或提示。
 */
const pointsNote = computed(() => {
  if (!session.token) return '登录后查看'
  if (pointsError.value) return '暂未加载'
  if (points.value == null) return '正在读取'
  return `余额 ${points.value}`
})

/**
 * 刷新积分余额（/customer/points）；用 pointsGeneration 防旧请求覆盖新结果，失败存 pointsError。
 */
async function refreshPoints() {
  if (!session.token) return
  const current = ++pointsGeneration
  pointsError.value = ''
  try {
    const result = await request('/customer/points', 'GET', null, true)
    if (current === pointsGeneration) points.value = result.balance
  } catch (e) {
    if (current === pointsGeneration) pointsError.value = e.message
  }
}

/**
 * 刷新我的页货架数据：并行取最近收藏（3 条取前 2 展示）与兑换单，统计待自取笔数并取前 2 条展示；失败清空展示数据。
 */
async function refreshShelf() {
  if (!session.token) return
  const current = ++shelfGeneration
  try {
    const [fav, orders] = await Promise.all([
      request('/customer/favorites?page=0&size=3', 'GET', undefined, true),
      request('/customer/shop/redemptions', 'GET', null, true),
    ])
    if (current !== shelfGeneration) return
    favoriteTotal.value = fav.totalElements
    savedWorks.value = (fav.content || []).filter((item) => item.available && item.collection).slice(0, 2)
    const waiting = (Array.isArray(orders) ? orders : []).filter((order) => order.status === 'PENDING_PICKUP')
    pendingCount.value = waiting.length
    pending.value = waiting.slice(0, 2)
  } catch {
    if (current === shelfGeneration) {
      savedWorks.value = []
      pending.value = []
      pendingCount.value = 0
    }
  }
}

/**
 * 我的页整体刷新：并行刷新用户资料、收藏 ids、积分与货架数据，任一失败且仍是同一登录代次时展示错误。
 */
async function refresh() {
  if (!session.token) return
  error.value = ''
  const current = session.generation
  try {
    await Promise.all([refreshProfile(), refreshFavorites(), refreshPoints(), refreshShelf()])
  } catch (e) {
    if (session.token && current === session.generation) error.value = e.message
  }
}

/**
 * 我的页点登录：微信登录后整体刷新并提示成功；busy 防重复点击。
 */
async function signIn() {
  if (busy.value) return
  busy.value = true
  try {
    await login()
    await refresh()
    notify('登录成功')
  } catch (e) { notify(e) }
  finally { busy.value = false }
}

/**
 * 点编辑资料：确保登录后跳个人资料页。
 */
async function editProfile() {
  try {
    await ensureLogin()
    uni.navigateTo({ url: '/pages/profile/index' })
  } catch (e) { notify(e) }
}

/**
 * 我的页通用入口跳转：确保登录后按页面名拼 /pages/{page}/index 跳转。
 * @param {string} page 目标页面目录名，如 favorites、points
 */
async function open(page) {
  try {
    await ensureLogin()
    uni.navigateTo({ url: `/pages/${page}/index` })
  } catch (e) { notify(e) }
}

/**
 * 开启生日祝福订阅：确保登录后取生日模板 id，微信端拉 requestSubscribeMessage 授权并按用户选择提示；未配置模板或非微信环境给出对应提示。
 */
async function enableBirthdayBlessing() {
  try {
    await ensureLogin()
    const result = await request('/public/shop/birthday-template', 'GET', null, false)
    const templateId = result?.templateId
    if (!templateId) {
      notify('商家还没配置生日祝福，敬请期待')
      return
    }
    // #ifdef MP-WEIXIN
    uni.requestSubscribeMessage({
      tmplIds: [templateId],
      success: (res) => {
        notify(res[templateId] === 'accept' ? '已开启，生日当天会收到祝福' : '未开启授权，生日当天收不到祝福')
      },
      fail: () => notify('开启失败，请稍后再试'),
    })
    // #endif
    // #ifndef MP-WEIXIN
    notify('请在微信小程序中开启生日祝福提醒')
    // #endif
  } catch (e) { notify(e) }
}

/**
 * 点击我的页收藏作品缩略，跳作品详情页。
 * @param {number|string} id 作品 id
 */
function openWork(id) {
  uni.navigateTo({ url: `/pages/detail/index?id=${id}` })
}

/**
 * 退出登录：先弹确认框（说明收藏/兑换记录保留在账号里），确认后调 logout 并清错误状态。
 */
function signOut() {
  uni.showModal({
    title: '退出登录',
    content: '收藏和兑换记录会留在账号里。',
    success: (result) => { if (result.confirm) { logout(); error.value = '' } },
  })
}

onShow(refresh)
</script>

<template>
  <view class="page mine-page">
    <view v-if="!session.token && session.notice" class="notice">{{ session.notice }}</view>
    <view v-if="error" class="notice" @tap="refresh">资料暂未刷新，点击重试</view>

    <view class="profile">
      <view class="avatar-wrap" @tap="editProfile">
        <view class="avatar">
          <image v-if="session.user?.avatarPath" :src="media(session.user.avatarPath)" mode="aspectFill" />
          <text v-else>糖</text>
        </view>
        <view v-if="session.token" class="avatar-edit">✎</view>
      </view>
      <view class="profile-copy" @tap="editProfile">
        <text class="name">{{ displayName }}</text>
        <text v-if="metaLine" class="meta">{{ metaLine }}</text>
        <text v-else-if="!session.token" class="meta">登录后，收藏和兑换会留在这里</text>
      </view>
    </view>

    <button v-if="!session.token" class="login-button" :loading="busy" :disabled="busy" @tap="signIn">微信登录</button>

    <view v-if="pending.length" class="list">
      <view class="list-label">待取货</view>
      <view v-for="order in pending" :key="order.id" class="row" @tap="open('redemptions')">
        <view class="row-copy">
          <text class="row-title">{{ order.productName }}</text>
          <text class="row-note">取货码 {{ order.pickupCode }} · {{ order.pointsCost }} 积分</text>
        </view>
        <text class="chevron">›</text>
      </view>
    </view>

    <view class="list">
      <view class="row" @tap="open('points')">
        <view class="row-copy">
          <text class="row-title">会员积分</text>
          <text class="row-note">{{ pointsNote }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="open('favorites')">
        <view class="row-copy">
          <text class="row-title">收藏作品</text>
          <text class="row-note">{{ inspirationNote }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="open('cart')">
        <view class="row-copy">
          <text class="row-title">购物车</text>
          <text class="row-note">{{ cartCount() ? `${cartCount()} 件待结算` : '把喜欢的彩妆先放进来' }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="open('shop-orders')">
        <view class="row-copy">
          <text class="row-title">我的订单</text>
          <text class="row-note">支付成功赠积分</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="open('redemptions')">
        <view class="row-copy">
          <text class="row-title">我的兑换</text>
          <text class="row-note">{{ redemptionSide }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="enableBirthdayBlessing">
        <view class="row-copy">
          <text class="row-title">生日祝福提醒</text>
          <text class="row-note">开启后，生日当天收到微信祝福</text>
        </view>
        <text class="chevron">›</text>
      </view>
    </view>

    <view v-if="savedWorks.length" class="list">
      <view class="list-label">最近收藏</view>
      <view v-for="item in savedWorks" :key="item.collectionId" class="row work-row" @tap="openWork(item.collection.id)">
        <image
          v-if="item.collection.coverPreviewUrl || item.collection.coverThumbnailUrl"
          class="thumb"
          :src="media(item.collection.coverPreviewUrl || item.collection.coverThumbnailUrl)"
          mode="aspectFill"
        />
        <view v-else class="thumb thumb-empty">糖</view>
        <view class="row-copy">
          <text class="row-title">{{ item.collection.title }}</text>
          <text class="row-note">{{ item.collection.category?.name || item.collection.locationText || '婚礼定制' }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
      <view class="row" @tap="open('favorites')">
        <view class="row-copy">
          <text class="row-title">查看全部收藏</text>
          <text class="row-note">{{ favoriteCount ? `${favoriteCount} 份喜欢` : '喜欢的妆造会留在这里' }}</text>
        </view>
        <text class="chevron">›</text>
      </view>
    </view>

    <view v-if="session.token" class="list quiet">
      <view class="row" @tap="signOut">
        <text class="row-title signout">退出登录</text>
      </view>
    </view>
  </view>
</template>

<style scoped>
.profile { display: flex; align-items: center; gap: 32rpx; padding: 20rpx 4rpx 12rpx; }
.avatar-wrap { position: relative; flex-shrink: 0; }
.avatar { width: 124rpx; height: 124rpx; border-radius: 50%; overflow: hidden; background: #294e43; color: #f6f3ea; display: flex; align-items: center; justify-content: center; font-family: "Songti SC", "STSong", "SimSun", serif; font-size: 26px; box-shadow: 0 0 0 1px #e5e1d5; }
.avatar image { width: 100%; height: 100%; }
.avatar-edit { position: absolute; right: -2rpx; bottom: -2rpx; width: 40rpx; height: 40rpx; border-radius: 50%; background: #294e43; color: #f6f3ea; border: 3rpx solid #f7f5ee; display: flex; align-items: center; justify-content: center; font-size: 11px; line-height: 1; }
.profile-copy { flex: 1; min-width: 0; }
.name { display: block; font-family: "Songti SC", "STSong", "SimSun", serif; font-weight: 400; font-size: 24px; line-height: 1.35; letter-spacing: 3rpx; color: #294e43; word-break: break-word; }
.meta { display: block; margin-top: 10rpx; color: #97917f; font-size: 13px; line-height: 1.5; letter-spacing: 1rpx; }
.login-button { margin-top: 32rpx; background: #294e43; color: #f6f3ea; }
.list { margin-top: 28rpx; background: #fffef9; border-radius: 18rpx; overflow: hidden; }
.list-label { padding: 22rpx 28rpx 0; color: #857b67; font-size: 12px; letter-spacing: 2rpx; }
.row { display: flex; align-items: center; gap: 20rpx; padding: 28rpx; border-bottom: 1px solid #eee9dd; }
.row:last-child { border-bottom: 0; }
.row-copy { flex: 1; min-width: 0; }
.row-title { display: block; font-size: 16px; line-height: 1.45; color: #302f29; }
.row-note { display: block; margin-top: 6rpx; color: #817d70; font-size: 13px; line-height: 1.5; }
.chevron { flex-shrink: 0; color: #b7b1a4; font-size: 22px; line-height: 1; }
.thumb { flex-shrink: 0; width: 96rpx; height: 96rpx; border-radius: 12rpx; background: #e7efe6; }
.thumb-empty { display: flex; align-items: center; justify-content: center; color: #294e43; font-family: serif; }
.quiet .signout { color: #817d70; }
</style>
