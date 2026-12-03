<script setup>
import { computed, ref, reactive } from 'vue'
import { onLoad, onShow, onReady, onPageScroll, onShareAppMessage } from '@dcloudio/uni-app'
import { request } from '../../lib/api'
import { openCategory, selections } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const offerings = computed(() => home.value?.about?.offerings || [])
const FALLBACK_ABOUT = '糖诗美学，一站式女性美学服务。从主题妆造到风格诊断，从美甲美睫到女性成长沙龙，陪你找到属于自己的美。重要场合，找糖诗——其余的日子，也值得认真打扮。'
const aboutSummary = computed(() => home.value?.about?.summary || FALLBACK_ABOUT)

// 项目一句话说明（按分类名匹配，匹配不到就不显示）
const DESCRIPTIONS = {
  '主题妆造': '为重要场合定制妆容',
  '美妆私教': '一对一妆容教学',
  '色彩分析': '找到适合你的颜色',
  '风格诊断': '读懂你的风格气质',
  '服装搭配': '日常与场合穿搭',
  '女子塑形': '体态与线条管理',
  '摄影摄像': '记录重要时刻',
  '空间收纳': '让生活井井有条',
  '美甲美睫': '指尖与眼眸细节',
  '女性成长主题沙龙': '沙龙活动与成长分享',
  '婚礼定制': '婚礼全案定制',
}
function describe(item) { return DESCRIPTIONS[item?.name] || '' }
function pad(n) { return String(n).padStart(2, '0') }

// ---- 滚动动画：封面轻视差 + 元素淡入上浮 ----
const scrollY = ref(0)
let lastScrollAt = 0
onPageScroll((e) => {
  const now = Date.now()
  if (now - lastScrollAt < 16) return
  lastScrollAt = now
  scrollY.value = e.scrollTop
})
// 封面内容随滚动轻微上移并淡出，印章反向缓移，营造层次
const heroStyle = computed(() => {
  const y = Math.min(scrollY.value, 400)
  return `transform:translateY(${-y * 0.12}px);opacity:${1 - y / 700}`
})
const sealStyle = computed(() => `transform:translate(-50%,${scrollY.value * 0.18}px)`)
const hintStyle = computed(() => `opacity:${Math.max(0, 1 - scrollY.value / 120)}`)

const revealed = reactive(new Set())
function isRevealed(key) { return revealed.has(key) }
let observer = null
function setupReveal() {
  if (observer) observer.disconnect()
  observer = uni.createIntersectionObserver(null, { observeAll: true })
  observer.relativeToViewport({ bottom: -40 }).observe('.reveal', (res) => {
    const key = res.dataset && res.dataset.key
    if (key && res.intersectionRatio > 0) revealed.add(key)
  })
}
onReady(setupReveal)

function paintBar() {
  uni.setNavigationBarColor({ frontColor: '#000000', backgroundColor: '#f7f5ee', fail() {} })
}
function openOffering(item) { if (item?.id) openCategory(item.id) }
function openAll() {
  selections.filter = null
  selections.pendingCategoryId = null
  selections.browseVersion++
  uni.navigateTo({ url: '/pages/works/index' })
}
async function load() {
  loading.value = true
  error.value = ''
  try { home.value = await request('/public/home') }
  catch (e) { error.value = e.message }
  finally { loading.value = false; setTimeout(setupReveal, 120) }
}
onLoad(load)
onShow(() => { refreshFavorites().catch(() => {}); paintBar() })
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="cover-page">
    <!-- 第一屏：品牌封面 + 品牌介绍 -->
    <view class="cover-hero">
      <image class="cover-seal" :style="sealStyle" src="/static/brand/tangshi-seal-transparent.png" mode="aspectFit" aria-hidden="true" />
      <view class="hero-inner" :style="heroStyle">
        <image class="cover-lockup" src="/static/brand/tangshi-lockup-light-transparent.png" mode="aspectFit" aria-label="糖诗·美学" />
        <text class="cover-name">糖诗·美学</text>
        <text class="cover-en">TANG POETRY AESTHETICS</text>
        <view class="cover-rule"><view class="rule-line"></view><view class="rule-dot"></view><view class="rule-line"></view></view>
        <text class="cover-slogan">重要场合，找糖诗</text>
        <text class="cover-about-text">{{ aboutSummary }}</text>
      </view>
      <view class="scroll-hint" :style="hintStyle">
        <text class="hint-text">向下滑动</text>
        <view class="hint-line"></view>
      </view>
    </view>

    <!-- 项目区：居中大字入口，滚动淡入 -->
    <view class="cover-projects">
      <view class="reveal" data-key="projects-head" :class="{ revealed: isRevealed('projects-head') }">
        <text class="projects-eyebrow">OUR SERVICES</text>
        <text class="projects-title">我们的项目</text>
      </view>

      <view v-if="loading && !home" class="projects-state">正在准备美好…</view>
      <view v-else-if="error && !home" class="projects-state">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
      <template v-else>
        <view
          v-for="(item, i) in offerings"
          :key="item.id"
          class="project-row reveal"
          :data-key="'p' + i"
          :class="{ revealed: isRevealed('p' + i) }"
          hover-class="project-row-hover"
          :hover-stay-time="120"
          @tap="openOffering(item)"
        >
          <text class="project-index">{{ pad(i + 1) }}</text>
          <text class="project-name">{{ item.name }}</text>
          <text v-if="describe(item)" class="project-desc">{{ describe(item) }}</text>
        </view>
        <view v-if="!offerings.length" class="projects-state">项目正在整理中</view>
        <button v-else class="all-link reveal" data-key="all" :class="{ revealed: isRevealed('all') }" @tap="openAll">查看全部作品</button>
      </template>
    </view>

    <!-- 页脚 -->
    <view class="cover-footer reveal" data-key="footer" :class="{ revealed: isRevealed('footer') }">
      <text class="footer-brand">糖诗·美学</text>
      <text class="footer-line">重要场合，找糖诗</text>
    </view>
  </view>
</template>

<style scoped>
.cover-page{background:#f7f5ee;min-height:100vh}
.cover-hero{position:relative;overflow:hidden;min-height:100vh;display:flex;align-items:center;justify-content:center;text-align:center;padding:calc(60rpx + env(safe-area-inset-top)) 48rpx 120rpx;box-sizing:border-box}
.cover-seal{position:absolute;left:50%;top:60rpx;width:560rpx;height:560rpx;opacity:.07;will-change:transform}
.hero-inner{position:relative;width:100%;will-change:transform,opacity}
.cover-lockup{display:block;width:460rpx;height:154rpx;margin:0 auto}
.cover-name{display:block;margin-top:44rpx;font-family:serif;font-size:34px;line-height:1.3;letter-spacing:12rpx;color:#294e43}
.cover-en{display:block;margin-top:18rpx;font-size:11px;letter-spacing:8rpx;color:#a89e83}
.cover-rule{display:flex;align-items:center;width:240rpx;margin:46rpx auto 0}
.rule-line{flex:1;height:1rpx;background:#d8d2bd}
.rule-dot{width:9rpx;height:9rpx;border-radius:50%;background:#cf9a90;margin:0 16rpx}
.cover-slogan{display:block;margin-top:42rpx;font-family:serif;font-size:19px;letter-spacing:8rpx;color:#294e43}
.cover-about-text{display:block;margin:40rpx auto 0;max-width:560rpx;text-align:justify;font-size:13px;line-height:2.1;letter-spacing:2rpx;color:#6b675a}
.scroll-hint{position:absolute;left:50%;bottom:calc(36rpx + env(safe-area-inset-bottom));transform:translateX(-50%);display:flex;flex-direction:column;align-items:center;will-change:opacity}
.hint-text{font-size:11px;letter-spacing:6rpx;color:#a89e83}
.hint-line{margin-top:16rpx;width:1rpx;height:56rpx;background:linear-gradient(to bottom,#cfc7a8,transparent);animation:hint-flow 2.2s ease-in-out infinite}
@keyframes hint-flow{0%{transform:scaleY(.4);transform-origin:top;opacity:.4}50%{transform:scaleY(1);opacity:1}100%{transform:scaleY(.4);transform-origin:top;opacity:.4}}
.cover-projects{padding:24rpx 56rpx 8rpx}
.projects-eyebrow{display:block;text-align:center;font-size:11px;letter-spacing:8rpx;color:#a89e83}
.projects-title{display:block;text-align:center;margin:16rpx 0 40rpx;font-family:serif;font-size:24px;letter-spacing:10rpx;color:#294e43}
.projects-state{padding:56rpx 24rpx;text-align:center;color:#817d70;font-size:14px}
.projects-state .secondary{margin-top:24rpx}
.project-row{padding:36rpx 0 32rpx;border-top:1rpx solid #e7e2d4;text-align:center}
.project-row-hover{background:#f1eee2}
.project-index{display:block;margin-bottom:12rpx;font-size:11px;letter-spacing:6rpx;color:#bdb294}
.project-name{display:block;font-family:serif;font-size:21px;line-height:1.4;letter-spacing:8rpx;color:#294e43}
.project-desc{display:block;margin-top:12rpx;font-size:12px;letter-spacing:3rpx;color:#9a9584}
.all-link{display:block;margin:36rpx auto 0;background:transparent;color:#294e43;font-size:14px;letter-spacing:4rpx;padding:16rpx 24rpx;min-height:44px}
.cover-footer{padding:76rpx 48rpx calc(60rpx + env(safe-area-inset-bottom));text-align:center}
.footer-brand{display:block;font-family:serif;font-size:15px;letter-spacing:8rpx;color:#294e43}
.footer-line{display:block;margin-top:14rpx;font-size:11px;letter-spacing:6rpx;color:#a89e83}
/* 滚动淡入上浮 */
.reveal{opacity:0;transform:translateY(28rpx);transition:opacity .7s ease,transform .7s ease}
.reveal.revealed{opacity:1;transform:translateY(0)}
</style>
