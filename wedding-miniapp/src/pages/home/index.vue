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

// 项目英文注脚与一句小注（接口无此字段，按名称映射，未映射的不显示）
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
const TAGLINES = {
  '主题妆造': '为重要场合而妆',
  '美妆私教': '把适合自己的妆，学会',
  '色彩分析': '找到属于你的颜色',
  '风格诊断': '先认识自己，再改变',
  '服装搭配': '让衣橱彼此呼应',
  '女子塑形': '柔软，也有力量',
  '摄影摄像': '把这一刻留下来',
  '空间收纳': '让生活回到秩序',
  '美甲美睫': '细节里的小心思',
  '婚礼定制': '这一天，只属于你',
}
// 圆圈细线 icon 的单字标记（按项目名映射，未映射用「诗」）
const ICON_MARKS = {
  '主题妆造': '妆', '美妆私教': '教', '色彩分析': '色', '风格诊断': '风',
  '服装搭配': '衣', '女子塑形': '形', '摄影摄像': '影', '空间收纳': '纳',
  '美甲美睫': '甲', '婚礼定制': '婚', '女性成长主题沙龙': '沙', '化妆培训': '训',
}
/**
 * 按项目名称映射英文注脚（见 EN_NOTES，未映射返回空字符串不显示）。
 * @param {object} item 项目对象
 * @returns {string} 英文注脚或空字符串
 */
function enNote(item) { return EN_NOTES[item?.name] || '' }
/**
 * 按项目名称映射一句小注（见 TAGLINES，未映射返回空字符串不显示）。
 * @param {object} item 项目对象
 * @returns {string} 小注或空字符串
 */
function tagline(item) { return TAGLINES[item?.name] || '' }
/**
 * 按项目名称映射圆圈 icon 单字标记（见 ICON_MARKS，未映射用「诗」）。
 * @param {object} item 项目对象
 * @returns {string} 单字标记
 */
function iconMark(item) { return ICON_MARKS[item?.name] || '诗' }
/**
 * 项目序号补零（01、02…）。
 * @param {number} i 下标
 * @returns {string} 两位序号
 */
function num(i) { return String(i + 1).padStart(2, '0') }

/**
 * 把导航栏刷成首页底色 #F6F1EA（黑字），失败静默忽略。
 */
function paintBar() {
  uni.setNavigationBarColor({ frontColor: '#000000', backgroundColor: '#F6F1EA', fail() {} })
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
    <!-- 开头大图：生成图占位，以后有真图替换 /static/brand/home-hero.webp -->
    <view class="hero">
      <image class="hero-img" src="/static/brand/home-hero.webp" mode="aspectFill" aria-label="糖诗·美学" />
      <view class="hero-veil"></view>
      <view class="hero-body">
        <view class="brandbar">
          <view class="brand-left">
            <text class="brand-ts">TS</text>
            <view class="brand-name">
              <text class="brand-cn">糖诗·美学</text>
              <text class="brand-en">SUGAR AESTHETICS</text>
            </view>
          </view>
        </view>
        <view class="hero-title-zone">
          <text class="hero-title">重要场合</text>
          <text class="hero-title">找<text class="hero-title-em">糖诗</text></text>
          <text class="hero-sub">糖诗一站式变美空间</text>
          <text class="hero-sub">取糖之甜 · 诗之意</text>
          <text v-if="solar?.line" class="solar-line">{{ solar.name }} · {{ solar.line }}</text>
        </view>
        <view class="hero-foot">
          <view>
            <text class="hero-foot-en">MAKEUP · COLOR · STYLE</text>
            <text class="hero-foot-slogan">形象 · 生活 · 成长</text>
          </view>
          <text class="hero-scroll">↓</text>
        </view>
      </view>
    </view>

    <!-- 美学服务：项目走 offerings 接口，圆圈细线 icon 左右错落，不用表格 -->
    <view class="section">
      <view class="sec-head">
        <view>
          <text class="sec-en">AESTHETIC SERVICES</text>
          <text class="sec-title">美学服务</text>
        </view>
        <text class="sec-note">十个项目\n慢慢看</text>
      </view>
      <view class="rule"><view class="rule-bar"></view></view>
      <view v-if="loading && !home" class="grid-state">正在准备美好…</view>
      <view v-else-if="error && !home" class="grid-state">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
      <view v-else-if="!offerings.length" class="grid-state">项目正在整理中</view>
      <view v-else>
        <view
          v-for="(item, i) in offerings"
          :key="item.id"
          class="svc"
          :class="[i % 2 ? 'svc-reverse' : '', i % 4 === 1 ? 'svc-offset' : '', i % 4 === 3 ? 'svc-offset-r' : '']"
          hover-class="svc-hover"
          :hover-stay-time="120"
          @tap="openOffering(item)"
        >
          <view class="ico"><text class="ico-mark">{{ iconMark(item) }}</text></view>
          <view class="svc-text">
            <text class="svc-num">{{ num(i) }}</text>
            <text class="svc-name">{{ item.name }}</text>
            <text v-if="enNote(item)" class="svc-en">{{ enNote(item) }}</text>
            <text v-if="tagline(item)" class="svc-tag">{{ tagline(item) }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 关于糖诗 -->
    <view class="about">
      <text class="about-en">ABOUT TANGSHI</text>
      <text class="about-big">ABOUT US</text>
      <text class="about-title">关于糖诗</text>
      <view class="letter">
        <text class="letter-hello">亲爱的你，欢迎来到糖诗美学</text>
        <text class="letter-p">我们不是一家传统的美妆店，也不是一间只做婚礼的婚纱馆。糖诗美学是一个围绕女性「形象—生活—成长」打造的一站式美学空间。</text>
        <text class="letter-p">从你走进糖诗的那一刻起，无论是想化一次妆、做一次美甲，还是想找到最适合自己的风格、学会给自己化妆、认识一群同频的朋友，这里都能接得住。</text>
        <text class="letter-p">十个板块，你可以按需选择，也可以把它们串联成一段属于自己的变美旅程。</text>
      </view>
      <view class="timeline">
        <view class="tl"><text class="tl-yr">2015</text><text class="tl-p">糖诗私人定制工作室成立，主营化妆造型、新娘跟妆，以技术和服务在周口本地积累第一批客户口碑。</text></view>
        <view class="tl"><text class="tl-yr">2017</text><text class="tl-p">增加婚纱礼服业务，品牌升级为「糖诗婚纱礼服」，形成「妆容 + 婚纱」的婚礼美学服务模式。</text></view>
        <view class="tl"><text class="tl-yr">2017—2025</text><text class="tl-p">陆续增加色彩诊断、风格分析、服装搭配、摄影摄像、美甲美睫等项目，从单一婚礼服务向综合女性美学服务延伸。</text></view>
        <view class="tl"><text class="tl-yr">2026</text><text class="tl-p">品牌正式转型为「糖诗美学」，新增女子瑜伽、空间收纳、化妆培训、女性主题成长沙龙，形成十大项目模块，升级为女性一站式美学与成长平台。</text></view>
      </view>
      <view class="quote">
        <text class="quote-mark">“</text>
        <text class="quote-p">我做的不是生意，\n而是让更多的女性去看见自己。</text>
        <text class="quote-by">主理人 · 东艳</text>
      </view>
    </view>

    <view class="footer">
      <text class="footer-brand">糖诗·美学</text>
      <text class="footer-slogan">取糖之甜 · 诗之意</text>
      <text class="footer-en">SUGAR AESTHETICS</text>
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
.home-root{min-height:100vh;background:#F6F1EA}
.home-page{background:#F6F1EA;min-height:100vh;box-sizing:border-box;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif;color:#2B211B}
/* hero */
.hero{position:relative;height:1280rpx;overflow:hidden}
.hero-img{position:absolute;left:0;top:0;width:100%;height:100%}
.hero-veil{position:absolute;left:0;top:0;width:100%;height:100%;background:linear-gradient(90deg,rgba(246,241,234,.55) 0%,rgba(246,241,234,.12) 52%,rgba(246,241,234,0) 75%),linear-gradient(0deg,#F6F1EA 0%,rgba(246,241,234,0) 18%)}
.hero-body{position:relative;height:100%;display:flex;flex-direction:column;padding:calc(24rpx + env(safe-area-inset-top)) 56rpx 80rpx;box-sizing:border-box}
.brandbar{display:flex;justify-content:space-between;align-items:center}
.brand-left{display:flex;gap:20rpx;align-items:center}
.brand-ts{font-size:60rpx;line-height:1}
.brand-name{display:flex;flex-direction:column}
.brand-cn{font-size:30rpx;letter-spacing:6rpx;font-weight:600}
.brand-en{font-size:14rpx;letter-spacing:6rpx;color:#8A6A55;margin-top:6rpx}
.hero-title-zone{margin-top:auto;display:flex;flex-direction:column}
.hero-title{font-size:80rpx;line-height:1.35;letter-spacing:6rpx;font-weight:600}
.hero-title-em{color:#C99A92}
.hero-sub{font-size:26rpx;line-height:2;color:#6D5947;letter-spacing:2rpx}
.solar-line{margin-top:16rpx;font-size:24rpx;letter-spacing:4rpx;color:#8A7A52;line-height:1.7}
.hero-foot{margin-top:68rpx;display:flex;justify-content:space-between;align-items:flex-end;border-top:1rpx solid rgba(58,42,34,.22);padding-top:36rpx}
.hero-foot-en{display:block;font-size:18rpx;letter-spacing:6rpx;color:#8A6A55}
.hero-foot-slogan{display:block;margin-top:20rpx;font-size:28rpx;letter-spacing:10rpx}
.hero-scroll{font-size:32rpx;color:#8A6A55}
/* services */
.section{padding:104rpx 56rpx 16rpx}
.sec-head{display:flex;justify-content:space-between;align-items:flex-end}
.sec-en{display:block;font-size:18rpx;letter-spacing:6rpx;color:#8A6A55}
.sec-title{display:block;font-size:54rpx;font-weight:600;letter-spacing:6rpx;margin-top:16rpx}
.sec-note{font-size:22rpx;color:#8A6A55;letter-spacing:3rpx;text-align:right;line-height:1.9;white-space:pre-line}
.rule{height:1rpx;background:#DDD0C2;margin:44rpx 0 12rpx;position:relative}
.rule-bar{position:absolute;left:0;top:-2rpx;width:88rpx;height:5rpx;background:#B08D63}
.svc{display:flex;align-items:center;gap:36rpx;padding:42rpx 0;border-bottom:1rpx solid #E7DCCF}
.svc-reverse{flex-direction:row-reverse}
.svc-reverse .svc-text{align-items:flex-end;text-align:right}
.svc-offset{margin-left:68rpx}
.svc-offset-r{margin-right:68rpx}
.svc-hover{opacity:.75}
.ico{flex:none;width:124rpx;height:124rpx;border:1rpx solid #B08D63;border-radius:50%;background:#FBF8F3;display:flex;align-items:center;justify-content:center}
.ico-mark{font-size:44rpx;color:#3A2A22}
.svc-text{display:flex;flex-direction:column}
.svc-num{font-size:24rpx;color:#B08D63;letter-spacing:3rpx}
.svc-name{font-size:38rpx;font-weight:600;letter-spacing:6rpx;margin-top:6rpx}
.svc-en{font-size:18rpx;letter-spacing:6rpx;color:#8A6A55;margin-top:8rpx}
.svc-tag{font-size:23rpx;color:#8B7663;margin-top:10rpx;letter-spacing:1rpx}
.grid-state{padding:64rpx 24rpx;text-align:center;color:#817D70;font-size:28rpx}
.grid-state .secondary{margin-top:24rpx}
/* about */
.about{background:#3A2A22;color:#F3E9DC;margin-top:112rpx;padding:112rpx 56rpx 104rpx}
.about-en{display:block;font-size:18rpx;letter-spacing:6rpx;color:#CBB59D}
.about-big{display:block;font-size:68rpx;letter-spacing:8rpx;margin-top:20rpx}
.about-title{display:block;font-size:40rpx;letter-spacing:12rpx;font-weight:600;margin-top:8rpx}
.letter{margin-top:60rpx}
.letter-hello{display:block;font-size:32rpx;letter-spacing:3rpx;color:#FFFFFF;font-weight:600}
.letter-p{display:block;margin-top:28rpx;font-size:27rpx;line-height:2.2;color:#E8D9C6}
.timeline{margin-top:80rpx;border-top:1rpx solid rgba(243,233,220,.22)}
.tl{display:flex;gap:40rpx;padding:44rpx 0;border-bottom:1rpx solid rgba(243,233,220,.14)}
.tl-yr{flex:none;width:172rpx;font-size:30rpx;letter-spacing:2rpx;color:#C99A92}
.tl-p{flex:1;font-size:25rpx;line-height:2;color:#E4D5C3}
.quote{margin-top:88rpx;text-align:center}
.quote-mark{display:block;font-size:68rpx;color:#C99A92;line-height:1}
.quote-p{display:block;font-size:38rpx;line-height:1.9;letter-spacing:4rpx;margin-top:28rpx;white-space:pre-line}
.quote-by{display:block;margin-top:36rpx;font-size:22rpx;letter-spacing:10rpx;color:#CBB59D}
/* footer */
.footer{padding:88rpx 56rpx 160rpx;text-align:center;display:flex;flex-direction:column;align-items:center}
.footer-brand{font-size:30rpx;letter-spacing:14rpx}
.footer-slogan{font-size:22rpx;color:#8A6A55;letter-spacing:8rpx;margin-top:24rpx}
.footer-en{font-size:18rpx;letter-spacing:6rpx;color:#8A6A55;margin-top:32rpx}
/* birthday greet (unchanged) */
.greet-veil{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:9998;background:rgba(250,247,242,.78);pointer-events:none}
.greet{position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:10000;display:flex;align-items:center;justify-content:center;padding:0 48rpx 8vh;box-sizing:border-box;pointer-events:none}
.greet-card{width:640rpx;max-width:100%;padding:52rpx 40rpx 44rpx;display:flex;flex-direction:column;align-items:center;gap:20rpx;background:#FFFEF9;border:1rpx solid #E4DDCE;box-shadow:0 24rpx 70rpx rgba(38,34,30,.12);animation:greet-in .45s ease-out}
.greet-rule{width:72rpx;height:1rpx;background:#BFA05A}
.greet-word{color:#26221E;font-size:46rpx;letter-spacing:2rpx;line-height:1.5;text-align:center}
.greet-gift{color:#8A7A52;font-size:28rpx;letter-spacing:2rpx;line-height:1.5;text-align:center}
@keyframes greet-in{0%{transform:scale(.3)}100%{transform:scale(1)}}
</style>
