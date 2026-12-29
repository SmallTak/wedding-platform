<script setup>
import { computed, getCurrentInstance, nextTick, ref } from 'vue'
import { onPullDownRefresh, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import HomeCover from '../../components/HomeCover.vue'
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
const projectIcons = {
  主题妆造: 'eye', 美妆私教: 'brush', 色彩分析: 'color', 风格诊断: 'face',
  服装搭配: 'hanger', 女子瑜伽: 'yoga', 摄影摄像: 'camera', 空间收纳: 'box',
  美甲美睫: 'nails', 女性成长主题沙龙: 'salon', 婚礼定制: 'bride',
}
const aliases = { 女子塑形: '女子瑜伽', 女子塑性: '女子瑜伽', 化妆培训: '美妆私教' }
const categories = ref([])
const projects = computed(() => {
  const items = [...(home.value?.about?.offerings || [])]
  // V47 hides the salon on the website. Only link it when publicly active.
  const salon = categories.value.find(item => item.name === '女性成长主题沙龙')
  if (salon && !items.some(item => item.id === salon.id)) items.push(salon)
  return items.map(item => {
    const name = aliases[item.name] || item.name
    return { id: item.id, name, icon: projectIcons[name] || 'eye' }
  }).sort((a, b) => Number(a.icon === 'bride') - Number(b.icon === 'bride'))
})

const studies = computed(() => {
  const ordinary = projects.value.filter(item => item.icon !== 'bride')
  const pairs = []
  for (let i = 0; i < ordinary.length; i += 2) pairs.push(ordinary.slice(i, i + 2))
  return pairs
})
const weddings = computed(() => projects.value.filter(item => item.icon === 'bride'))
let markTop = 18
// #ifdef MP-WEIXIN
const capsule = uni.getMenuButtonBoundingClientRect()
markTop = capsule.height ? capsule.top : (uni.getSystemInfoSync().statusBarHeight || 0) + 8
// #endif

function explore() { uni.pageScrollTo({ selector: '#projects', duration: 400 }) }
function about() { uni.switchTab({ url: '/pages/about/index' }) }

let loadVersion = 0
async function load() {
  const version = ++loadVersion
  loading.value = true
  error.value = ''
  try {
    const data = await request('/public/home')
    if (version !== loadVersion) return
    home.value = data
    if (!home.value.about?.offerings?.some(item => item.name === '女性成长主题沙龙')) {
      request('/public/content/categories').then(active => {
        if (version === loadVersion) categories.value = active
      }).catch(() => {})
    } else {
      categories.value = []
    }
  } catch (e) { if (version === loadVersion) error.value = e.message }
  finally { if (version === loadVersion) loading.value = false }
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
onPullDownRefresh(async () => {
  try {
    await load()
    if (error.value) uni.showToast({ title: '刷新失败，请重试', icon: 'none' })
  } finally {
    uni.stopPullDownRefresh()
  }
})
onShow(() => { load(); refreshFavorites().catch(() => {}); claimBirthday(); loadSolar() })
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="home-root">
    <HomeCover :pending="!home && !error" :photos="home ? (home.miniappCarousel || []) : undefined" @explore="explore" />
    <view id="projects" class="projects">
      <image class="project-mark" :style="{ top: markTop + 'px' }" src="/static/brand/tangshi-lockup-2026-light.png" mode="aspectFit" aria-label="糖诗美学" />
      <view class="heading" :style="{ paddingTop: (markTop + 58) + 'px' }">探索项目</view>
      <view class="english">SERVICES</view>
      <view v-if="loading && !home" class="empty">正在加载项目…</view>
      <view v-else-if="error && !home" class="empty">{{ error }}<button class="link" @tap="load">重新加载</button></view>
      <view v-else-if="!projects.length" class="empty">项目正在整理中</view>
      <view v-else class="composition">
        <view v-for="(pair, index) in studies" :key="pair[0].id" class="study" :class="{ returning: index % 2 === 1 }">
          <view v-if="index % 3 !== 1" class="sprig" aria-hidden="true"><view /><view /><view /></view>
          <view v-for="item in pair" :key="item.id" class="cell" role="button" :aria-label="item.name"
            hover-class="cell-pressed" :hover-stay-time="120" @tap="openCategory(item.id)">
            <image class="illustration" :class="item.icon" :src="'/static/services/' + item.icon + '.png'" mode="aspectFit" />
            <text class="service-name">{{ item.name }}</text>
          </view>
        </view>
        <view v-for="item in weddings" :key="item.id" class="cell wedding" role="button" :aria-label="item.name"
          hover-class="cell-pressed" :hover-stay-time="120" @tap="openCategory(item.id)">
          <image class="bride" src="/static/services/bride.png" mode="aspectFit" />
          <view class="wedding-copy">{{ item.name }}<view class="wedding-en">WEDDING PLANNING</view></view>
        </view>
      </view>
    </view>
    <view class="story brand-copy" hover-class="story-pressed" @tap="about" role="button">
      <view class="story-heading">
        <view class="brand-title">关于糖诗</view>
        <text class="read">糖诗历程 <text class="arrow">→</text></text>
      </view>
      <view class="story-line">从婚礼到日常，陪你找到自己的风格。</view>
      <view v-if="solar?.line" class="solar">{{ solar.name }} · {{ solar.line }}</view>
    </view>

  <view v-if="greetOpen" class="greet-veil"></view>
  <!-- #ifdef MP-WEIXIN -->
  <confetti id="fx" />
  <!-- #endif -->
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
.home-root { background:var(--paper); color:var(--ink); font-family:"Songti SC","STSong","Noto Serif CJK SC",serif; }
.projects,.story { background:#faf9f5; color:#384d40; }
.projects { position:relative; text-align:center; padding-bottom:22px; }
.project-mark { position:absolute; left:20px; width:114px; height:31px; }
.heading { font-size:26px; line-height:1.4; letter-spacing:.12em; }
.english { margin:2px 0 16px; font:11px/1.5 Baskerville,Georgia,serif; letter-spacing:.28em; }
.composition { max-width:560px; margin:auto; }
.study { position:relative; display:flex; align-items:flex-start; gap:10px; padding:4px 5% 8px; }
.study.returning { flex-direction:row-reverse; }
.study:nth-child(4n+1) { padding-right:20%; background:radial-gradient(ellipse at 20% 32%,#f7e9df 0%,transparent 37%); }
.study:nth-child(4n+2) { padding-left:22%; background:radial-gradient(ellipse at 83% 36%,#f5f0dc,transparent 46%); }
.study:nth-child(4n+3) { padding-right:14%; background:radial-gradient(ellipse at 25% 32%,#f8ebe5,transparent 45%); }
.study:nth-child(4n) { padding-left:10%; background:radial-gradient(ellipse at 70% 40%,#eef0e6,transparent 48%); }
.cell { display:flex; position:relative; flex:1; min-width:0; flex-direction:column; align-items:center; justify-content:center; font-size:16px; line-height:1.55; transition:opacity 120ms; }
.study .cell + .cell { margin-top:34px; }
.study .cell { max-width:52%; }
.illustration { width:100%; height:76px; }
.illustration.eye,.illustration.camera,.illustration.salon { height:92px; }
.illustration.brush,.illustration.hanger,.illustration.nails { height:66px; }
.service-name { max-width:100%; overflow-wrap:anywhere; }
.sprig { pointer-events:none; position:absolute; top:16px; right:7%; width:1px; height:49px; background:#c7ceb9; transform:rotate(42deg); }
.returning .sprig { right:auto; left:8%; transform:rotate(-38deg); }
.sprig view { position:absolute; left:0; top:0; width:6px; height:14px; border-radius:100% 0; background:#c7ceb9; }
.sprig view:nth-child(2) { top:14px; left:-6px; transform:scaleX(-1); }
.sprig view:last-child { top:25px; }
.cell.wedding { flex-direction:row; gap:8px; padding:12px 6%; margin-top:8px; background:radial-gradient(ellipse at 55% 55%,#f4e5d8,transparent 74%); }
.bride { width:58%; height:clamp(120px,36vw,170px); }
.wedding-copy { font-size:23px; letter-spacing:.08em; }
.wedding-en { font:10px/2 Baskerville,Georgia,serif; letter-spacing:.09em; }
.cell-pressed { opacity:.68; }
.story { padding:0 5% 30px; }
.story-heading { border-top:1px solid #deded4; padding-top:14px; }
.story-pressed { background:var(--surface); }
.story-heading { display:flex; justify-content:space-between; align-items:center; }
.read { display:flex; align-items:center; gap:8px; min-height:44px; color:var(--accent); font-size:14px; }
.arrow { font:20px Georgia,serif; }
.story-line,.solar { font-size:14px; color:var(--subtle); }
.solar { margin-top:12px; }
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,250,248,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:var(--card-surface);border:1rpx solid var(--rule);box-shadow:0 24rpx 70rpx rgba(37,37,37,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:var(--gold)}
.greet-word{color:var(--ink);font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
.greet-gift{color:var(--accent);font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
</style>
