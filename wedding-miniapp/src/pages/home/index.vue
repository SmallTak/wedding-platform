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
const artSlots = {
  '主题妆造': { art: 'eye', imageStyle: 'left:22.2414%;top:6.6107%;width:20.6897%;height:8.1847%', labelStyle: 'left:7.7586%;top:9.2340%;width:15.0000%;height:4.1973%' },
  '美妆私教': { art: 'brush', imageStyle: 'left:52.9310%;top:2.6233%;width:33.6207%;height:8.6044%', labelStyle: 'left:65.3448%;top:8.7093%;width:15.1724%;height:4.0923%' },
  '色彩分析': { art: 'palette', imageStyle: 'left:68.4483%;top:13.4313%;width:24.4828%;height:9.4439%', labelStyle: 'left:82.0690%;top:20.2518%;width:14.8276%;height:3.7775%' },
  '风格诊断': { art: 'portrait', imageStyle: 'left:30.1724%;top:16.3694%;width:36.8966%;height:14.3757%', labelStyle: 'left:60.3448%;top:30.2204%;width:15.8621%;height:4.1973%' },
  '服装搭配': { art: 'dress', imageStyle: 'left:2.0690%;top:20.5666%;width:25.6897%;height:20.5666%', labelStyle: 'left:20.5172%;top:37.2508%;width:14.8276%;height:3.9874%' },
  '女子瑜伽': { art: 'yoga', imageStyle: 'left:63.4483%;top:31.8993%;width:28.9655%;height:9.8636%', labelStyle: 'left:81.7241%;top:41.1333%;width:15.3448%;height:3.9874%' },
  '摄影摄像': { art: 'camera', imageStyle: 'left:3.6207%;top:45.9601%;width:29.8276%;height:12.8017%', labelStyle: 'left:33.2759%;top:50.0525%;width:15.1724%;height:4.0923%' },
  '空间收纳': { art: 'basket', imageStyle: 'left:55.5172%;top:49.5278%;width:26.7241%;height:10.2833%', labelStyle: 'left:81.3793%;top:51.9412%;width:15.3448%;height:4.1973%' },
  '美甲美睫': { art: 'nails', imageStyle: 'left:4.8276%;top:60.9654%;width:30.3448%;height:13.9559%', labelStyle: 'left:23.6207%;top:68.2057%;width:15.3448%;height:4.3022%' },
  '女性成长主题沙龙': { art: 'salon', imageStyle: 'left:48.9655%;top:66.9465%;width:32.9310%;height:14.6905%', labelStyle: 'left:81.5517%;top:70.7240%;width:15.3448%;height:6.7156%' },
  '婚礼定制': { art: 'rings', imageStyle: 'left:30.0000%;top:81.8468%;width:28.4483%;height:10.1784%', labelStyle: 'left:40.5172%;top:88.6674%;width:15.6897%;height:4.0923%' },
}
const aliases = { 女子塑形: '女子瑜伽', 女子塑性: '女子瑜伽', 化妆培训: '美妆私教' }
const categories = ref([])
const projects = computed(() => {
  const items = [...(home.value?.about?.offerings || [])]
  // V47 hides the salon on the website. Only link it when publicly active.
  const salon = categories.value.find(item => item.name === '女性成长主题沙龙')
  if (salon && !items.some(item => item.id === salon.id)) items.push(salon)
  return items.filter(item => item.id != null).map(item => {
    const name = aliases[item.name] || item.name
    return { id: item.id, name, slot: artSlots[name] }
  })
})
const illustrated = computed(() => projects.value.filter(item => item.slot))
const additional = computed(() => projects.value.filter(item => !item.slot))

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
    categories.value = []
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
    <view id="projects" class="explore-section">
      <view class="projects">
        <view v-if="loading && !home" class="empty">正在加载项目…</view>
        <view v-else-if="error && !home" class="empty">{{ error }}<button @tap="load">重新加载</button></view>
        <view v-else-if="!projects.length" class="empty">项目正在整理中</view>
        <view v-else class="painting">
          <image class="paper" src="/static/home-art/paper.jpg" mode="scaleToFill" />
          <view class="heading">探索项目 <text>SERVICES</text></view>
          <block v-for="item in illustrated" :key="item.id">
            <view class="illustration" :style="item.slot.imageStyle">
              <image v-if="item.slot.art !== 'portrait'" :src="'/static/home-art/' + item.slot.art + '.jpg'" mode="scaleToFill" />
              <view class="hotspot" :class="item.slot.art" role="button" :aria-label="item.name" @tap="openCategory(item.id)" />
            </view>
            <view class="art-label" :style="item.slot.labelStyle" role="button" @tap="openCategory(item.id)">{{ item.slot.art === 'salon' ? '女性成长\n主题沙龙' : item.name }}</view>
          </block>
        </view>
        <view v-for="item in additional" :key="item.id" class="extra" role="button" @tap="openCategory(item.id)">{{ item.name }} →</view>
      </view>
      <view class="story" hover-class="story-pressed" @tap="about" role="button">
        <image class="story-art" src="/static/home-art/story.jpg" mode="aspectFit" />
        <view class="story-heading"><text class="seal">糖</text> │ 关于糖诗 <text class="year">ZHOUKOU · 2015</text></view>
        <view class="story-line">从一袭嫁衣，到每天的穿搭</view>
        <view class="read">糖诗历程 →</view>
        <view v-if="solar?.line" class="solar">{{ solar.name }} · {{ solar.line }}</view>
      </view>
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
.explore-section { min-height:100vh; background:#fbf3e9; }
/* #ifdef H5 */
.explore-section { min-height:calc(100vh - var(--window-bottom)); min-height:calc(100dvh - var(--window-bottom)); }
/* #endif */
.projects,.story { background:#fbf3e9; color:#263f36; }
.painting { position:relative; width:100%; height:1232.33rpx; }
.paper,.illustration image { display:block; width:100%; height:100%; }
.heading,.illustration,.hotspot,.art-label { position:absolute; }
.hotspot { inset:12%; }
.hotspot.brush { inset:15% 18% 30% 10%; }
.hotspot.palette { inset:8% 6% 30%; }
.hotspot.yoga { inset:28% 8% 9%; }
.hotspot.dress { inset:6% 10% 22%; }
.hotspot.nails { inset:7% 7% 52%; }
.hotspot.rings { inset:8% 7% 34%; }
.heading { top:1.4%; left:4%; font-size:34rpx; letter-spacing:3rpx; }
.heading text,.year { font: bold 14rpx Georgia,serif; letter-spacing:4rpx; }
.art-label { white-space:pre-line; z-index:1; display:flex; align-items:center; justify-content:center; text-align:center; line-height:1.16; font-size:23rpx; font-weight:600; }
.empty,.extra { padding:32rpx; }
.story { position:relative; padding:26rpx 32rpx; min-height:162rpx; overflow:hidden; }
.story-art { position:absolute; right:0; top:0; width:35%; height:215rpx; }
.story-heading,.story-line,.solar,.read { position:relative; }
.story-heading { font-size:22rpx; }
.seal { background:#a23d25; color:#fff5da; border-radius:5rpx; padding:1rpx 4rpx; }
.year { font-size:11rpx; letter-spacing:2rpx; }
.story-line { margin:18rpx 0 10rpx; font-size:34rpx; }
.read { font-size:19rpx; text-decoration:underline; }
.solar { margin-top:12rpx; max-width:64%; font-size:18rpx; }
.story-pressed,.hotspot:active,.art-label:active { opacity:.83; }
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,250,248,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:var(--card-surface);border:1rpx solid var(--rule);box-shadow:0 24rpx 70rpx rgba(37,37,37,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:var(--gold)}
.greet-word{color:var(--ink);font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
.greet-gift{color:var(--accent);font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
</style>
