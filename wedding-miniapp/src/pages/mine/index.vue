<script setup>
import { ref, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import BrandLogo from '../../components/BrandLogo.vue'
import { session, login, logout, notify, ensureLogin, refreshProfile, media, request } from '../../lib/api'
import { favorites, refreshFavorites } from '../../lib/favorites'

const busy = ref(false), error = ref('')
const points = ref(null), pointsError = ref('')
let pointsGeneration = 0
watch(() => session.generation, () => {
  pointsGeneration++
  points.value = null
  pointsError.value = ''
  error.value = ''
}, { flush: 'sync' })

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

async function refresh() {
  if (!session.token) return
  error.value = ''
  const current = session.generation
  try {
    await Promise.all([refreshProfile(), refreshFavorites(), refreshPoints()])
  } catch (e) {
    if (session.token && current === session.generation) error.value = e.message
  }
}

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

async function open(page) {
  try {
    await ensureLogin()
    uni.navigateTo({ url: `/pages/${page}/index` })
  } catch (e) { notify(e) }
}

function openShop() { uni.switchTab({ url: '/pages/shop/index' }) }

function signOut() {
  uni.showModal({
    title: '退出登录',
    content: '收藏和基本信息会保留在账号中。',
    success: (result) => { if (result.confirm) { logout(); error.value = '' } },
  })
}

onShow(refresh)
</script>

<template>
  <view class="page mine-page">
    <BrandLogo />
    <view v-if="!session.token && session.notice" class="notice">{{ session.notice }}</view>
    <view v-if="error" class="notice" @tap="refresh">资料暂未刷新，点击重试</view>

    <view class="member">
      <view class="member-top">
        <view class="avatar" @tap="open('profile')">
          <image v-if="session.user?.avatarPath" :src="media(session.user.avatarPath)" mode="aspectFill" />
          <text v-else>唐</text>
        </view>
        <view class="member-copy">
          <text class="eyebrow">会员</text>
          <text class="member-name">{{ session.user?.nickname || session.user?.displayName || '欢迎来到唐诗美学' }}</text>
          <text class="muted">{{ session.token ? (session.user?.city || '每一份喜欢，都为下一次相遇。') : '登录后，收藏和积分会留在这里。' }}</text>
        </view>
      </view>
      <view class="points-band" @tap="open('redemptions')">
        <view>
          <text class="eyebrow">会员积分</text>
          <text class="points-number">{{ session.token ? (points ?? '—') : '—' }}</text>
        </view>
        <text class="points-link">兑换记录</text>
      </view>
      <text class="points-note">积分由店里登记，可以兑换糖诗甄选，到店出示取货码。</text>
      <button v-if="pointsError" class="points-retry" @tap.stop="refreshPoints">积分暂未加载，点击重试</button>
      <button v-if="!session.token" class="login-button" :loading="busy" :disabled="busy" @tap="signIn">微信登录</button>
    </view>

    <view class="menu">
      <button @tap="open('favorites')">
        <text class="menu-label">收藏作品</text>
        <text class="menu-count">{{ session.token && favorites.loaded ? favorites.ids.length : '♡' }}</text>
      </button>
      <button @tap="open('redemptions')">
        <text class="menu-label">我的兑换</text>
        <text class="menu-side">取货码与记录</text>
      </button>
      <button @tap="openShop">
        <text class="menu-label">糖诗甄选</text>
        <text class="menu-side">彩妆 · 到店自取</text>
      </button>
      <button @tap="open('profile')">
        <text class="menu-label">基本信息</text>
        <text class="menu-side">头像、昵称、城市</text>
      </button>
    </view>

    <button v-if="session.token" class="link signout" @tap="signOut">退出登录</button>
  </view>
</template>

<style scoped>
.member { margin-top: 28rpx; padding: 36rpx 32rpx 32rpx; border-radius: 28rpx; background: #294e43; color: #f6f3ea; }
.member-top { display: flex; gap: 24rpx; align-items: center; }
.avatar { flex-shrink: 0; width: 120rpx; height: 120rpx; border-radius: 50%; overflow: hidden; background: #e7efe6; color: #294e43; display: flex; align-items: center; justify-content: center; font-family: serif; font-size: 22px; }
.avatar image { width: 100%; height: 100%; }
.member-copy { flex: 1; min-width: 0; }
.member .eyebrow { color: #d5ddd2; }
.member-name { display: block; font-family: serif; font-size: 26px; line-height: 1.3; color: #f6f3ea; word-break: break-word; }
.member .muted { color: #d7e0d4; margin-top: 8rpx; }
.points-band { display: flex; align-items: flex-end; justify-content: space-between; gap: 20rpx; margin-top: 32rpx; padding-top: 24rpx; border-top: 1px solid rgba(255, 254, 249, .18); }
.points-number { display: block; margin-top: 6rpx; font-family: serif; font-size: 40px; line-height: 1; color: #f6f3ea; font-variant-numeric: tabular-nums; }
.points-link { color: #f6f3ea; font-size: 14px; padding-bottom: 6rpx; }
.points-note { display: block; margin-top: 16rpx; color: #d7e0d4; font-size: 12px; line-height: 1.7; }
.points-retry { margin-top: 16rpx; background: transparent; color: #f6f3ea; text-align: left; padding: 8rpx 0; font-size: 12px; }
.login-button { margin-top: 28rpx; background: #f6f3ea; color: #294e43; }
.menu { margin-top: 28rpx; background: #fffef9; border: 1px solid #e7e2d6; border-radius: 18rpx; overflow: hidden; }
.menu button { display: flex; width: 100%; align-items: center; justify-content: space-between; gap: 20rpx; background: transparent; color: #302f29; border-radius: 0; border-bottom: 1px solid #eee9dd; text-align: left; }
.menu button:last-child { border-bottom: 0; }
.menu-label { font-size: 16px; }
.menu-side { color: #817d70; font-size: 13px; }
.menu-count { color: #294e43; font-family: serif; font-size: 22px; line-height: 1; }
.signout { margin: 40rpx auto 0; color: #817d70; }
</style>
