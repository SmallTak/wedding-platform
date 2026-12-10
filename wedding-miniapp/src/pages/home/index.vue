<script setup>
import { computed, getCurrentInstance, nextTick, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, session, ensureLogin } from '../../lib/api'
import { openCategory } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const birthday = ref(null)
const solar = ref(null)
const greetOpen = ref(false)
const greetWord = ref('生日快乐')
const giftLine = ref('')
let greetTimer = 0
let greetHideTimer = 0
let playStartedAt = 0
const pageProxy = getCurrentInstance()?.proxy
/**
 * 首页项目列表（后台「关于糖诗」配置的 offerings），无数据时为空数组。
 */
const offerings = computed(() => home.value?.about?.offerings || [])
const FALLBACK_ABOUT = '以东方美学为底，为重要场合而作。'
/**
 * 首页关于文案摘要：取 summary（或兜底文案）按句号切分，拼前两句且总长不超过 56 字，保证首页只展示短摘要。
 */
const aboutSummary = computed(() => {
  const text = (home.value?.about?.summary || FALLBACK_ABOUT).trim()
  const sentences = text.split('。').map(s => s.trim()).filter(Boolean)
  const picked = []
  for (const s of sentences) {
    if (picked.length >= 2 || picked.join('').length + s.length > 56) break
    picked.push(s)
  }
  return (picked.length ? picked : sentences.slice(0, 1)).join('。') + '。'
})

// 项目英文注脚（接口无英文字段，按名称映射，未映射的不显示）
const EN_NOTES = {
  '主题妆造': 'MAKEUP',
  '美妆私教': 'LESSON',
  '色彩分析': 'COLOR',
  '风格诊断': 'STYLE',
  '服装搭配': 'STYLING',
  '化妆培训': 'TRAINING',
  '女子塑形': 'SHAPING',
  '空间收纳': 'TIDYING',
  '摄影摄像': 'PHOTO',
  '美甲美睫': 'NAILS',
  '女性成长主题沙龙': 'SALON',
  '沙龙': 'SALON',
  '婚礼定制': 'WEDDING',
}
/**
 * 按项目名称映射英文注脚（见 EN_NOTES，未映射返回空字符串不显示）。
 * @param {object} item 项目对象
 * @returns {string} 英文注脚或空字符串
 */
function enNote(item) { return EN_NOTES[item?.name] || '' }

/**
 * 把导航栏刷成首页底色 #FAF7F2（黑字），失败静默忽略。
 */
function paintBar() {
  uni.setNavigationBarColor({ frontColor: '#000000', backgroundColor: '#FAF7F2', fail() {} })
}
/**
 * 点击首页项目：带分类跳到作品列表页（经 references.openCategory 传参）。
 * @param {object} item 项目对象
 */
function openOffering(item) { if (item?.id) openCategory(item.id) }
/**
 * 加载首页公开数据（/public/home：关于文案、项目列表等），失败存 error 供页面重试。
 */
async function load() {
  loading.value = true
  error.value = ''
  try { home.value = await request('/public/home') }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
function findConfetti() {
  const page = getCurrentPages().slice(-1)[0]
  const hosts = [page, page && page.$scope, page && page.$vm, pageProxy, pageProxy && pageProxy.$scope]
  for (let i = 0; i < hosts.length; i++) {
    const host = hosts[i]
    if (!host || typeof host.selectComponent !== 'function') continue
    const fx = host.selectComponent('#fx')
    if (fx && typeof fx.celebrate === 'function') return fx
  }
  return null
}
function playConfetti(left = 20) {
  nextTick(() => {
    const fx = findConfetti()
    if (fx) {
      fx.celebrate()
      clearTimeout(greetTimer)
      clearTimeout(greetHideTimer)
      greetOpen.value = false
      // 礼花与祝福弹窗一起出，画布未就绪也不挡祝福。
      greetTimer = setTimeout(() => {
        greetOpen.value = true
        greetHideTimer = setTimeout(() => { greetOpen.value = false }, 3200)
      }, 420)
    } else if (left > 0) {
      setTimeout(() => playConfetti(left - 1), 100)
    }
  })
}
// 生日当天每次进首页都放礼花并弹祝福。积分仍一年只领一次。
async function claimBirthday(retry = true) {
  // 游客不自动登录；曾登录过但令牌已失效/被清时，静默恢复登录再领生日礼花。
  if (!session.token) {
    if (!session.user) { birthday.value = null; greetOpen.value = false; return }
    try { await ensureLogin() } catch { return }
  }
  try {
    birthday.value = await request('/customer/birthday/claim', 'POST', {}, true)
    if (!birthday.value?.birthdayToday) { greetOpen.value = false; return }
    const greeting = String(birthday.value.greeting || '').trim()
    greetWord.value = greeting || '生日快乐'
    const gift = String(birthday.value.gift || '').trim()
    const points = Number(birthday.value.points || 0)
    giftLine.value = gift || (points > 0 ? `生日赠送 ${points} 积分` : '')
    if (Date.now() - playStartedAt < 800) return
    playStartedAt = Date.now()
    playConfetti()
  } catch (e) {
    // claim 是 POST，请求层遇 401 不自动重放；这里恢复登录后只重试一次。
    if (retry && e?.status === 401) {
      try { await ensureLogin(); return claimBirthday(false) } catch { /* 静默失败，不打扰首页浏览 */ }
    }
  }
}
async function loadSolar() {
  try { solar.value = await request('/public/home/solar-term') }
  catch { solar.value = null }
}
onLoad(() => { load(); loadSolar() })
onShow(() => { refreshFavorites().catch(() => {}); paintBar(); claimBirthday(); loadSolar() })
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="home-root">
  <view class="home-page">
    <!-- 左上 logo -->
    <view class="brandbar">
      <image class="brand-logo" src="/static/brand/tangshi-lockup-2026-light.png" mode="aspectFit" aria-label="糖诗·美学" />
      <view class="brand-est">
        <text>SUGAR</text>
        <text>AESTHETICS</text>
      </view>
    </view>

    <!-- 寄语 -->
    <view class="letter">
      <view class="letter-main">
        <text class="letter-title">取糖之甜</text>
        <text class="letter-title">诗之意</text>
        <text class="letter-sub">{{ aboutSummary }}</text>
      </view>
      <view class="letter-vertical">
        <text>糖</text>
        <text>诗</text>
        <text>寄</text>
        <text>语</text>
        <view class="letter-vline"></view>
      </view>
    </view>

    <!-- 口号和节气落在文案与项目格之间，空白由这一组占住 -->
    <view class="between">
      <view class="slogan-zone">
        <view class="slogan">
          <view class="slogan-rule"></view>
          <text class="slogan-text">重要场合，找糖诗</text>
          <view class="slogan-rule"></view>
        </view>
        <text v-if="solar?.line" class="solar-line">{{ solar.name }} · {{ solar.line }}</text>
      </view>
    </view>

    <!-- 项目网格 -->
    <view class="bottom-block">
      <view v-if="loading && !home" class="grid-state">正在准备美好…</view>
      <view v-else-if="error && !home" class="grid-state">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
      <view v-else-if="!offerings.length" class="grid-state">项目正在整理中</view>
      <view v-else class="grid">
        <view
          v-for="item in offerings"
          :key="item.id"
          class="cell"
          hover-class="cell-hover"
          :hover-stay-time="120"
          @tap="openOffering(item)"
        >
          <text class="cell-name">{{ item.name }}</text>
          <text v-if="enNote(item)" class="cell-en">{{ enNote(item) }}</text>
        </view>
      </view>
    </view>
  </view>

  <view v-if="greetOpen" class="greet-veil"></view>
  <confetti id="fx" />
  <view v-if="greetOpen" class="greet">
    <view class="greet-card">
      <view class="greet-rule"></view>
      <text class="greet-word">{{ greetWord }}</text>
      <text v-if="giftLine" class="greet-gift">{{ giftLine }}</text>
    </view>
  </view>
  </view>
</template>

<style scoped>
.home-root{min-height:100vh}
.home-page{background:#FAF7F2;min-height:100vh;display:flex;flex-direction:column;justify-content:flex-start;box-sizing:border-box;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif;color:#26221E}
.brandbar{padding:calc(8rpx + env(safe-area-inset-top)) 40rpx 0 56rpx;display:flex;align-items:flex-start;justify-content:space-between}
.brand-logo{width:224rpx;height:61rpx;display:block}
.brand-est{display:flex;flex-direction:column;align-items:flex-end;padding-top:12rpx;font-size:16rpx;letter-spacing:4rpx;color:#A39A8C;line-height:1.9}
.solar-line{padding:0 56rpx;text-align:center;font-size:24rpx;letter-spacing:4rpx;color:#8A7A52;line-height:1.7}
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,247,242,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:#FFFEF9;border:1rpx solid #E4DDCE;box-shadow:0 24rpx 70rpx rgba(38,34,30,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:#BFA05A}
.greet-word{color:#26221E;font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
.greet-gift{color:#8A7A52;font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
.letter{margin-top:120rpx;padding:0 72rpx 0 56rpx;display:flex;gap:28rpx}
.letter-main{flex:1}
.letter-title{display:block;font-weight:400;font-size:76rpx;line-height:1.28;letter-spacing:10rpx}
.letter-sub{display:block;margin-top:48rpx;font-size:28rpx;line-height:1.8;letter-spacing:2rpx;color:#5C554A}
.letter-vertical{display:flex;flex-direction:column;align-items:center;padding-top:8rpx}
.letter-vertical text{font-size:22rpx;color:#2E4A3E;line-height:1.75}
.letter-vline{width:1rpx;height:120rpx;background:#BFA05A;margin-top:16rpx}
.slogan-zone{width:100%;display:flex;flex-direction:column;align-items:center;gap:16rpx}
.slogan{flex:none;width:100%;box-sizing:border-box;padding:0 56rpx;display:flex;align-items:center;gap:24rpx}
.slogan-rule{flex:1;height:1rpx;background:#BFA05A;opacity:.75}
.slogan-text{font-size:28rpx;letter-spacing:10rpx;white-space:nowrap}
.between{flex:1;margin:0;display:flex;align-items:center;justify-content:center}
.bottom-block{padding-bottom:88rpx}
.grid{margin:0 56rpx;display:flex;flex-wrap:wrap;border-top:1rpx solid #E4DDCE;border-left:1rpx solid #E4DDCE}
.cell{width:20%;box-sizing:border-box;border-right:1rpx solid #E4DDCE;border-bottom:1rpx solid #E4DDCE;padding:40rpx 6rpx 34rpx;text-align:center;display:flex;flex-direction:column;justify-content:center}
.cell-hover{background:#F3EEE3}
.cell-name{display:block;font-size:28rpx;letter-spacing:1rpx;line-height:1.5;word-break:break-all}
.cell-en{display:block;margin-top:8rpx;font-size:13rpx;letter-spacing:2rpx;color:#A39A8C;white-space:nowrap}
.grid-state{margin:0 56rpx;padding:64rpx 24rpx;text-align:center;color:#817d70;font-size:28rpx;border:1rpx solid #E4DDCE}
.grid-state .secondary{margin-top:24rpx}
</style>
