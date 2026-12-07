<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, session } from '../../lib/api'
import { openCategory } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const birthday = ref(null)
const solar = ref(null)
const paperOpen = ref(false)
const bursts = [
  { id: 'a', left: '18%', top: '22%', delay: 0 },
  { id: 'b', left: '78%', top: '18%', delay: 160 },
  { id: 'c', left: '48%', top: '34%', delay: 80 },
]
const SPARK_COLORS = ['#F4D58D', '#E7B3A1', '#F7F1DE', '#C9856A', '#D7E4DC']
function raysOf(burst) {
  const count = 14
  return Array.from({ length: count }, (_, index) => ({
    id: `${burst.id}-${index}`,
    rotate: `rotate(${index * (360 / count)}deg)`,
    color: SPARK_COLORS[index % SPARK_COLORS.length],
    delay: `${burst.delay + (index % 3) * 40}ms`,
    tall: index % 2 === 0,
  }))
}
function holdPaper() {}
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
function birthdayPaperKey() {
  const year = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric' }).format(new Date())
  // 旧版糖纸嵌在页面里，点过「收下」不能挡住这次礼花，所以换一把钥匙。
  return `tangshi-birthday-burst-${year}`
}
// 生日当天打开首页领取积分（幂等），并炸开一束礼花，糖纸从中间弹出。一年只弹一次。订阅消息等认证后再接。
async function claimBirthday() {
  if (!session.token) { birthday.value = null; paperOpen.value = false; return }
  try {
    birthday.value = await request('/customer/birthday/claim', 'POST', {}, true)
    if (!birthday.value?.birthdayToday) { paperOpen.value = false; return }
    paperOpen.value = !uni.getStorageSync(birthdayPaperKey())
  } catch { /* 静默失败，不打扰首页浏览 */ }
}
function closePaper() {
  try { uni.setStorageSync(birthdayPaperKey(), '1') } catch { /* 存不下也先收起 */ }
  paperOpen.value = false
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

    <!-- slogan（在文案与网格之间的空白区垂直居中） -->
    <view class="slogan-zone">
      <view class="slogan">
        <view class="slogan-rule"></view>
        <text class="slogan-text">重要场合，找糖诗</text>
        <view class="slogan-rule"></view>
      </view>
      <text v-if="solar?.line" class="solar-line">{{ solar.name }} · {{ solar.line }}</text>
    </view>

    <!-- 项目网格（锚定底部） -->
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

  <view v-if="paperOpen" class="paper-mask" @touchmove.stop.prevent="holdPaper">
    <view v-for="burst in bursts" :key="burst.id" class="burst" :style="{ left: burst.left, top: burst.top }">
      <view class="burst-core" :style="{ animationDelay: burst.delay + 'ms' }"></view>
      <view v-for="ray in raysOf(burst)" :key="ray.id" class="ray" :class="ray.tall ? 'ray-long' : 'ray-short'" :style="{ transform: ray.rotate }">
        <view class="ray-body" :style="{ background: ray.color, animationDelay: ray.delay }"></view>
      </view>
    </view>
    <view class="paper-wrap paper-pop">
      <view class="paper-twist"></view>
      <view class="paper">
        <text class="paper-kicker">糖纸</text>
        <text class="paper-title">生日快乐</text>
        <text class="paper-line">今天也要甜甜的</text>
        <text v-if="birthday?.rewarded && birthday.points > 0" class="paper-note">生日积分 +{{ birthday.points }} 已到账</text>
        <text v-else class="paper-note">糖诗陪你过生日</text>
        <button class="paper-btn" @tap="closePaper">收下</button>
      </view>
      <view class="paper-twist"></view>
    </view>
  </view>
  </view>
</template>

<style scoped>
.home-root{min-height:100vh}
.home-page{background:#FAF7F2;min-height:100vh;display:flex;flex-direction:column;box-sizing:border-box;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif;color:#26221E}
.brandbar{padding:calc(56rpx + env(safe-area-inset-top)) 56rpx 0;display:flex;align-items:flex-start;justify-content:space-between}
.brand-logo{width:224rpx;height:61rpx;display:block}
.brand-est{display:flex;flex-direction:column;align-items:flex-end;padding-top:12rpx;font-size:18rpx;letter-spacing:6rpx;color:#A39A8C;line-height:1.9}
.solar-line{padding:0 56rpx;text-align:center;font-size:24rpx;letter-spacing:4rpx;color:#8A7A52;line-height:1.7}
.paper-mask{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9999;background:rgba(38,34,30,.5);display:flex;align-items:center;justify-content:center;padding:48rpx;box-sizing:border-box;overflow:visible}
.burst{position:absolute;width:24rpx;height:24rpx;margin-left:-12rpx;margin-top:-12rpx;overflow:visible;z-index:1}
.burst-core{position:absolute;left:0;top:0;width:24rpx;height:24rpx;border-radius:50%;background:#FFF6D8;animation:core 1.1s ease-out infinite}
.ray{position:absolute;left:6rpx;width:12rpx;overflow:visible;transform-origin:center bottom}
.ray-long{top:-148rpx;height:160rpx}
.ray-short{top:-100rpx;height:112rpx}
.ray-body{width:100%;height:100%;border-radius:12rpx;transform-origin:center bottom;opacity:1;animation:shoot 1.15s ease-out infinite}
.paper-wrap{position:relative;z-index:2;display:flex;align-items:center;width:100%;opacity:1}
.paper-pop{animation:paper-in .55s ease-out}
@keyframes shoot{0%{transform:scaleY(.2);opacity:1}100%{transform:scaleY(1.35);opacity:0}}
@keyframes core{0%{transform:scale(.4);opacity:1}100%{transform:scale(6);opacity:0}}
@keyframes paper-in{0%{transform:scale(.4) rotate(-10deg)}100%{transform:scale(1) rotate(0)}}
.paper-twist{width:28rpx;height:64rpx;background:#F3E6C4;border-radius:8rpx;flex-shrink:0}
.paper{flex:1;margin:0 -8rpx;padding:64rpx 36rpx 48rpx;background:#FBF6E9;border:1rpx solid #BFA05A;text-align:center}
.paper-kicker{display:block;font-size:22rpx;letter-spacing:8rpx;color:#BFA05A}
.paper-title{display:block;margin-top:28rpx;font-size:56rpx;letter-spacing:10rpx;color:#2E4A3E}
.paper-line{display:block;margin-top:24rpx;font-size:30rpx;letter-spacing:4rpx;color:#26221E}
.paper-note{display:block;margin-top:18rpx;font-size:24rpx;letter-spacing:2rpx;color:#8A7A52}
.paper-btn{margin-top:40rpx;background:#2E4A3E;color:#FBF6E9;border-radius:999rpx;font-size:28rpx;letter-spacing:6rpx}
.letter{margin-top:88rpx;padding:0 56rpx;display:flex;gap:36rpx}
.letter-main{flex:1}
.letter-title{display:block;font-weight:400;font-size:82rpx;line-height:1.62;letter-spacing:15rpx}
.letter-sub{display:block;margin-top:52rpx;font-size:28rpx;line-height:2.1;letter-spacing:4rpx;color:#5C554A}
.letter-vertical{display:flex;flex-direction:column;align-items:center;padding-top:12rpx}
.letter-vertical text{font-size:22rpx;color:#2E4A3E;line-height:1.9}
.letter-vline{width:1rpx;height:104rpx;background:#BFA05A;margin-top:24rpx}
.slogan-zone{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:28rpx;padding:48rpx 0}
.slogan{width:100%;box-sizing:border-box}
.slogan{flex:none;width:100%;padding:0 56rpx;display:flex;align-items:center;gap:36rpx}
.slogan-rule{flex:1;height:1rpx;background:#BFA05A;opacity:.75}
.slogan-text{font-size:26rpx;letter-spacing:12rpx;white-space:nowrap}
.bottom-block{padding-bottom:8rpx}
.grid{margin:0 56rpx;display:flex;flex-wrap:wrap;border-top:1rpx solid #E4DDCE;border-left:1rpx solid #E4DDCE}
.cell{width:20%;box-sizing:border-box;border-right:1rpx solid #E4DDCE;border-bottom:1rpx solid #E4DDCE;padding:44rpx 4rpx 36rpx;text-align:center;display:flex;flex-direction:column;justify-content:center}
.cell-hover{background:#F3EEE3}
.cell-name{display:block;font-size:28rpx;letter-spacing:1rpx;line-height:1.5;word-break:break-all}
.cell-en{display:block;margin-top:16rpx;font-size:13rpx;letter-spacing:2rpx;color:#A39A8C;white-space:nowrap}
.grid-state{margin:0 56rpx;padding:64rpx 24rpx;text-align:center;color:#817d70;font-size:28rpx;border:1rpx solid #E4DDCE}
.grid-state .secondary{margin-top:24rpx}
</style>
