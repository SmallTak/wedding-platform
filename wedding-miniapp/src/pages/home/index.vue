<script setup>
import { computed, getCurrentInstance, nextTick, ref } from 'vue'
import { onPageScroll, onPullDownRefresh, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import HomeCover from '../../components/HomeCover.vue'
import { request, session, ensureLogin } from '../../lib/api'
import { buildHomeCatalog } from '../../lib/home-catalog'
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
const categories = ref([])
const catalog = computed(() => buildHomeCatalog(home.value?.about?.offerings || [], categories.value))

// 自定义导航栏：让标题在微信胶囊左侧对齐，滑出深色封面后改用深色状态栏文字。
let headingStyle = {}
// #ifdef MP-WEIXIN
const capsule = uni.getMenuButtonBoundingClientRect()
const screen = uni.getSystemInfoSync()
if (capsule.height > 0) {
  headingStyle = {
    paddingTop: capsule.top + 'px',
    paddingRight: (screen.windowWidth - capsule.left + 8) + 'px',
    lineHeight: capsule.height + 'px',
  }
}
let darkText = false
onPageScroll(({ scrollTop }) => {
  const next = scrollTop >= screen.windowHeight - screen.statusBarHeight
  if (next === darkText) return
  darkText = next
  uni.setNavigationBarColor({
    frontColor: next ? '#000000' : '#ffffff',
    backgroundColor: next ? '#faf7f1' : '#252525',
  })
})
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
    categories.value = []
    home.value = data
    if (!home.value.about?.offerings?.some(item => item.name === '女性成长主题沙龙')) {
      request('/public/content/categories').then(active => {
        if (version === loadVersion) categories.value = active
      }).catch(() => {})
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
        <view v-else-if="!catalog.sections.length && !catalog.additional.length" class="empty">项目正在整理中</view>
        <template v-else>
          <view class="heading" :style="headingStyle">探索项目<text>SERVICES</text></view>
          <view v-for="(group, index) in catalog.sections" :key="group.title" class="project-group" :class="group.title">
            <view class="photos">
              <view v-for="photo in group.photos" :key="photo.asset" class="photo" :class="photo.asset"
                :role="photo.id != null ? 'button' : 'img'" :aria-label="photo.name"
                @tap="photo.id != null && openCategory(photo.id)">
                <image :src="'/static/home-art/' + photo.asset + '.jpg'" mode="aspectFill" />
              </view>
            </view>
            <view class="links">
              <view class="chapter"><text>0{{ index + 1 }}</text>{{ group.title }}</view>
              <view v-for="item in group.links" :key="item.id" class="project" role="button"
                hover-class="pressed" @tap="openCategory(item.id)">{{ item.name }}<view class="arrow" /></view>
            </view>
          </view>
          <view v-for="item in catalog.additional" :key="item.id" class="project extra" role="button"
            hover-class="pressed" @tap="openCategory(item.id)">{{ item.name }}<view class="arrow" /></view>
        </template>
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
.explore-section { min-height:100vh; background:#faf7f1; color:#293e34; }
.projects { min-height:100vh; padding:0 38rpx 46rpx; }
/* #ifdef H5 */
.explore-section,.projects { min-height:calc(100vh - var(--window-bottom)); min-height:calc(100dvh - var(--window-bottom)); }
/* #endif */
.heading {
  position:sticky; top:0; z-index:2; padding:49px 0 50rpx; background:#faf7f1;
  font-size:42rpx; font-weight:500; letter-spacing:4rpx; line-height:32px; white-space:nowrap;
}
.heading text { margin-left:24rpx; font:16rpx Georgia,serif; letter-spacing:3rpx; color:#81745e; }
.project-group { display:flex; align-items:center; }
.project-group + .project-group { margin-top:42rpx; }
.photos { flex:none; width:360rpx; height:383rpx; margin-right:47rpx; }
.photo,.photo image { display:block; width:100%; height:100%; }
.Style { flex-direction:row-reverse; }
.Style .photos { display:flex; align-items:flex-end; width:429rpx; height:336rpx; margin:0 0 0 26rpx; }
.swatches { width:162rpx; height:208rpx; margin-right:12rpx; }
.gown { width:255rpx; }
.Life .photos { width:323rpx; height:368rpx; margin-right:44rpx; }
.links { flex:1; min-width:0; }
.chapter { margin-bottom:13rpx; font:italic 35rpx/1.2 "Baskerville",Georgia,serif; color:#8c7153; }
.chapter text { margin-right:20rpx; font:20rpx Georgia,serif; letter-spacing:1rpx; }
.project { display:flex; align-items:center; min-height:76rpx; font-size:28rpx; letter-spacing:1.4rpx; line-height:1.4; font-weight:500; }
.arrow { flex:none; width:14rpx; height:14rpx; margin-left:18rpx; border:solid #9b8364; border-width:1px 1px 0 0; position:relative; }
.arrow::before { content:""; position:absolute; right:0; top:0; width:19rpx; height:1px; background:#9b8364; transform-origin:right top; transform:rotate(-45deg); }
@media (max-width:345px) {
  .project-group + .project-group { margin-top:32rpx; }
  .heading { padding-bottom:30rpx; }
  .project { min-height:34px; font-size:13px; }
  .chapter { margin-bottom:10rpx; }
}
.empty { padding:32rpx; }
.extra { margin-top:16rpx; }
.pressed,.photo:active { opacity:.6; }
.story { position:relative; background:#fbf3e9; color:#263f36; padding:46rpx 38rpx; line-height:1.4; min-height:222rpx; overflow:hidden; }
.story-art { position:absolute; right:0; top:0; width:35%; height:215rpx; }
.story-heading,.story-line,.solar,.read { position:relative; }
.story-heading { font-size:22rpx; }
.seal { background:#a23d25; color:#fff5da; border-radius:5rpx; padding:1rpx 4rpx; }
.year { font-size:11rpx; letter-spacing:2rpx; }
.story-line { margin:18rpx 0 10rpx; font-size:34rpx; }
.read { font-size:19rpx; text-decoration:underline; }
.solar { margin-top:12rpx; max-width:64%; font-size:18rpx; }
.story-pressed { opacity:.83; }
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,250,248,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:var(--card-surface);border:1rpx solid var(--rule);box-shadow:0 24rpx 70rpx rgba(37,37,37,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:var(--gold)}
.greet-word{color:var(--ink);font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
.greet-gift{color:var(--accent);font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
</style>
