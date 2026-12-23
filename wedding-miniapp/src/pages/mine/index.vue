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
}, { flush: 'sync' })

/**
 * 我的页展示名：优先昵称，其次 displayName，未登录/无名时兜底欢迎语。
 */
const displayName = computed(() => session.user?.nickname || session.user?.displayName || '欢迎来到糖诗美学')
/**
 * 我的页副信息行：优先展示脱敏联系手机。
 */
const metaLine = computed(() => {
  if (!session.token) return ''
  const phone = session.user?.contactPhone?.trim()
  if (/^1\d{10}$/.test(phone)) return phone.slice(0, 3) + '****' + phone.slice(-4)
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
  if (!count) return '灵感册还是空的'
  return `已收藏 ${count} 件，再收藏 ${INSPIRATION_MIN - count} 件生成灵感册`
})
/**
 * 积分入口右侧文案：按登录/加载中/加载失败/已加载四种状态展示余额或提示。
 */
const pointsNote = computed(() => {
  if (!session.token) return '登录后查看'
  if (pointsError.value) return '暂未加载'
  if (points.value == null) return '正在读取'
  return String(points.value)
})

const menu = computed(() => [
  { page: 'favorites', label: '收藏作品', value: favoriteCount.value },
  { page: 'points', label: '会员积分', value: pointsNote.value },
  { page: 'shop-orders', label: '我的订单' },
  { page: 'cart', label: '购物车', value: cartCount() || '' },
  { page: 'redemptions', label: '兑换记录' },
  { page: 'profile', label: '个人资料' },
])
const brandTop = (uni.getSystemInfoSync().statusBarHeight || 0) + 12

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
 * 刷新我的页最近收藏（3 条取前 2 展示）；失败清空展示数据。
 */
async function refreshShelf() {
  if (!session.token) return
  const current = ++shelfGeneration
  try {
    const fav = await request('/customer/favorites?page=0&size=3', 'GET', undefined, true)
    if (current !== shelfGeneration) return
    favoriteTotal.value = fav.totalElements
    savedWorks.value = (fav.content || []).filter((item) => item.available && item.collection).slice(0, 2)
  } catch {
    if (current === shelfGeneration) savedWorks.value = []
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
 * 点击我的页收藏作品缩略，跳作品详情页。
 * @param {number|string} id 作品 id
 */
function openWork(id) {
  uni.navigateTo({ url: `/pages/detail/index?id=${id}` })
}

/**
 * 退出登录：先弹确认框（说明收藏和积分保留在账号里），确认后调 logout 并清错误状态。
 */
function signOut() {
  uni.showModal({
    title: '退出登录',
    content: '收藏和积分会留在账号里。',
    success: (result) => { if (result.confirm) { logout(); error.value = '' } },
  })
}

onShow(refresh)
</script>

<template>
  <view class="page mine-page" :style="{ paddingTop: brandTop + 'px' }">
    <view class="signature">TANGSHI</view>
    <view v-if="!session.token && session.notice" class="notice">{{ session.notice }}</view>
    <view v-if="error" class="notice" @tap="refresh">资料暂未刷新，点击重试</view>

    <view class="profile">
      <view class="avatar-wrap" @tap="editProfile">
        <view class="avatar">
          <image v-if="session.user?.avatarPath" :src="media(session.user.avatarPath)" mode="aspectFill" />
          <text v-else>糖</text>
        </view>

      </view>
      <view class="profile-copy" @tap="editProfile">
        <view class="name">{{ displayName }}<image v-if="session.token" class="edit" src="/static/line/edit.svg" /></view>
        <text v-if="metaLine" class="meta">{{ metaLine }}</text>
        <text v-else-if="!session.token" class="meta">登录后，收藏和积分会留在这里</text>
      </view>
    </view>

    <button v-if="!session.token" class="login-button" :loading="busy" :disabled="busy" @tap="signIn">微信登录</button>

    <view class="divider" />
    <view class="list">
      <view v-for="item in menu" :key="item.page" class="row" role="button" @tap="open(item.page)">
        <image class="icon" :src="'/static/line/' + item.page + '.svg'" />
        <text class="row-copy">{{ item.label }}</text>
        <text class="value">{{ item.value }}</text>
        <view class="chevron" />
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
        <view class="chevron" />
      </view>
      <view class="row" @tap="open('favorites')">
        <view class="row-copy">
          <text class="row-title">查看全部收藏</text>
          <text class="row-note">{{ inspirationNote }}</text>
        </view>
        <view class="chevron" />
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
.mine-page { font-family:var(--brand-serif); }
.signature { font:15px/32px Georgia,serif; letter-spacing:.36em; }
.profile { text-align:center; padding-top:clamp(28px,6vh,62px); }
.avatar { width:clamp(108px,264rpx,144px); height:clamp(108px,264rpx,144px); margin:auto; border-radius:50%; overflow:hidden; background:var(--surface); color:var(--accent); display:flex; align-items:center; justify-content:center; font-size:34px; }
.avatar image { width:100%; height:100%; }
.name { margin-top:16px; font-size:23px; line-height:1.5; overflow-wrap:anywhere; }
.edit { width:17px; height:17px; margin-left:10px; }
.meta,.value { color:var(--subtle); font-size:15px; }
.meta { display:block; margin-top:4px; }
.login-button { margin:20px auto 0; width:65%; background:var(--ink); color:var(--paper); }
.divider { width:26px; height:1px; background:var(--gold); margin:36px auto 16px; }
.icon { width:21px; height:21px; }
.list + .list { margin-top:36px; }
.list-label { color:var(--accent); font-size:14px; }
.row { min-height:clamp(52px,106rpx,62px); gap:14px; padding:10px 4px; border-bottom:1rpx solid var(--rule); font-size:17px; }
.chevron { width:8px; height:8px; border:solid var(--subtle); border-width:1px 1px 0 0; transform:rotate(45deg); }
.row-copy { flex: 1; min-width: 0; }
.row-title { display: block; font-size: 16px; line-height: 1.45; color: var(--ink); }
.row-note { display: block; margin-top: 6rpx; color: var(--subtle); font-size: 13px; line-height: 1.5; }

.thumb { flex-shrink: 0; width: 96rpx; height: 96rpx; border-radius: 12rpx; background: var(--rule); }
.thumb-empty { display: flex; align-items: center; justify-content: center; color: var(--accent); font-family: serif; }
.quiet .signout { color: var(--subtle); }
</style>
