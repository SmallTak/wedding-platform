<script setup>
import BrandQuote from '../../components/BrandQuote.vue'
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
      <view class="heading">探索项目</view>
      <view class="english">EXPLORE</view>
      <view v-if="loading && !home" class="empty">正在加载项目…</view>
      <view v-else-if="error && !home" class="empty">{{ error }}<button class="link" @tap="load">重新加载</button></view>
      <view v-else-if="!projects.length" class="empty">项目正在整理中</view>
      <view v-else class="grid">
        <view v-for="item in projects" :key="item.id" class="cell" :class="{ wedding: item.icon === 'bride' }" role="button"
          hover-class="cell-pressed" :hover-start-time="0" :hover-stay-time="0" @tap="openCategory(item.id)">
          <image :class="item.icon" :src="'/static/services/' + item.icon + '.png'" mode="aspectFit" />
          <view v-if="item.icon === 'bride'" class="wedding-copy">
            <view>{{ item.name }}</view>
            <view class="wedding-en">WEDDING PLANNING</view>
          </view>
          <text v-else>{{ item.name }}</text>
        </view>
      </view>
    </view>
    <view class="story brand-copy" hover-class="story-pressed" @tap="about" role="button">
      <view class="eyebrow">SINCE 2015</view>
      <view class="brand-title">关于糖诗</view>
      <view class="summary">{{ home?.about?.summary || '从周口出发，陪你探索形象、生活与成长。' }}</view>
      <BrandQuote />
      <text class="read">糖诗历程 →</text>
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
.projects { padding:calc(54rpx + var(--status-bar-height, 0px)) 5% 28px; text-align:center; background:var(--paper); color:var(--ink); }
.heading { font-size:22px; line-height:1.4; letter-spacing:.12em; padding-left:.12em; }
.english { margin:2px 0 14px; color:var(--accent); font:13px/1.5 Georgia,serif; letter-spacing:.36em; padding-left:.18em; }
.grid { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); }
.cell { -webkit-tap-highlight-color:transparent; display:flex; flex-direction:column; align-items:center; justify-content:center; min-height:clamp(92px,196rpx,108px); padding:10px 4px; line-height:1.5; font-size:clamp(14px,30rpx,16px); letter-spacing:.04em; }
.cell text { transition:opacity 120ms ease-out; margin-top:7px; padding-left:.04em; }
.cell:last-child:nth-child(odd) { grid-column:1 / -1; }
.cell image { transition:transform 120ms ease-out; width:clamp(44px,98rpx,54px); height:clamp(33px,74rpx,41px); }
.cell .salon { width:clamp(54px,122rpx,68px); }
.cell.wedding {
  grid-column:1 / -1; flex-direction:row; margin:16px -5.55% -28px; padding:0;
  background:linear-gradient(155deg,transparent 22%,#f7ebe4 85%,#f3e1d8);
}
.cell .bride { width:48%; height:clamp(108px,31vw,168px); transform-origin:bottom; }
.wedding-copy { flex:1; font-size:clamp(19px,42rpx,26px); letter-spacing:.12em; }
.wedding-en { font:clamp(9px,2.5vw,12px)/2 Georgia,serif; letter-spacing:.15em; color:var(--accent); }
.wedding::after { content:"→"; margin-right:5%; font-size:19px; color:var(--accent); }
.cell-pressed image { transform:scale(.92); }
.cell-pressed text { opacity:.72; }
.story { padding:36px 6.4%; background:var(--surface); }
.story-pressed { background:#edece7; }
.summary { margin-bottom:20px; white-space:pre-line; }
.read { display:inline-block; margin-top:20px; border-bottom:1px solid var(--gold); padding-bottom:4px; font-size:15px; letter-spacing:.05em; }
.solar { font-size:13px; margin-top:40rpx; color:var(--subtle); }
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,250,248,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:var(--card-surface);border:1rpx solid var(--rule);box-shadow:0 24rpx 70rpx rgba(37,37,37,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:var(--gold)}
.greet-word{color:var(--ink);font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
.greet-gift{color:var(--accent);font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
</style>
