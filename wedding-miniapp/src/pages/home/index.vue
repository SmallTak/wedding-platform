<script setup>
import { computed, ref, reactive } from 'vue'
import { onLoad, onShow, onReady, onPageScroll, onShareAppMessage } from '@dcloudio/uni-app'
import { request } from '../../lib/api'
import { openCategory, selections } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const offerings = computed(() => home.value?.about?.offerings || [])
const FALLBACK_ABOUT = '一站式女性美学服务，陪你找到属于自己的美。'
const aboutSummary = computed(() => {
  const text = (home.value?.about?.summary || FALLBACK_ABOUT).trim()
  // 第一屏只留一两句核心介绍，其余留白
  const sentences = text.split('。').map(s => s.trim()).filter(Boolean)
  const picked = []
  for (const s of sentences) {
    if (picked.length >= 2 || picked.join('').length + s.length > 56) break
    picked.push(s)
  }
  return (picked.length ? picked : sentences.slice(0, 1)).join('。') + '。'
})

// 项目区只留大字名，说明文字已去掉，保持克制

// ---- 滚动动画：封面轻视差 + 元素淡入上浮 ----
const scrollY = ref(0)
let lastScrollAt = 0
onPageScroll((e) => {
  const now = Date.now()
  if (now - lastScrollAt < 16) return
  lastScrollAt = now
  scrollY.value = e.scrollTop
})
// 封面内容随滚动极轻微上移并淡出
const heroStyle = computed(() => {
  const y = Math.min(scrollY.value, 400)
  return `transform:translateY(${-y * 0.08}px);opacity:${1 - y / 900}`
})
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
      <view class="hero-inner" :style="heroStyle">
        <image class="cover-lockup" src="/static/brand/tangshi-lockup-light-transparent.png" mode="aspectFit" aria-label="糖诗·美学" />
        <text class="cover-name">糖诗·美学</text>
        <text class="cover-en">TANG POETRY AESTHETICS</text>
        <view class="cover-rule"></view>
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
          :style="{ transitionDelay: (i % 4) * 90 + 'ms' }"
          hover-class="project-row-hover"
          :hover-stay-time="120"
          @tap="openOffering(item)"
        >
          <text class="project-name">{{ item.name }}</text>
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
.cover-hero{position:relative;overflow:hidden;min-height:100vh;display:flex;align-items:center;justify-content:center;text-align:center;padding:calc(60rpx + env(safe-area-inset-top)) 48rpx 150rpx;box-sizing:border-box}
.hero-inner{position:relative;width:100%;will-change:transform,opacity}
.cover-lockup{display:block;width:460rpx;height:154rpx;margin:0 auto}
.cover-name{display:block;margin-top:56rpx;font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;font-size:34px;line-height:1.3;letter-spacing:16rpx;color:#294e43}
.cover-en{display:block;margin-top:22rpx;font-size:10px;letter-spacing:10rpx;color:#b3ab93}
.cover-rule{width:96rpx;height:1rpx;background:#d8d2bd;margin:54rpx auto 0}
.cover-slogan{display:block;margin-top:50rpx;font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;font-size:19px;letter-spacing:10rpx;color:#294e43}
.cover-about-text{display:block;margin:52rpx auto 0;max-width:520rpx;text-align:center;font-size:13px;line-height:2.2;letter-spacing:2rpx;color:#7a7668}
.scroll-hint{position:absolute;left:50%;bottom:calc(36rpx + env(safe-area-inset-bottom));transform:translateX(-50%);display:flex;flex-direction:column;align-items:center;will-change:opacity}
.hint-text{font-size:10px;letter-spacing:8rpx;color:#b3ab93}
.hint-line{margin-top:16rpx;width:1rpx;height:48rpx;background:linear-gradient(to bottom,#cfc7a8,transparent);animation:hint-flow 3.4s ease-in-out infinite}
@keyframes hint-flow{0%{transform:scaleY(.4);transform-origin:top;opacity:.4}50%{transform:scaleY(1);opacity:1}100%{transform:scaleY(.4);transform-origin:top;opacity:.4}}
.cover-projects{padding:24rpx 56rpx 8rpx}
.projects-eyebrow{display:block;text-align:center;font-size:11px;letter-spacing:8rpx;color:#a89e83}
.projects-title{display:block;text-align:center;margin:16rpx 0 48rpx;font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;font-size:24px;letter-spacing:12rpx;color:#294e43}
.projects-state{padding:56rpx 24rpx;text-align:center;color:#817d70;font-size:14px}
.projects-state .secondary{margin-top:24rpx}
.project-row{padding:46rpx 0 42rpx;border-top:1rpx solid #e7e2d4;text-align:center}
.project-row-hover{background:#f1eee2}
.project-name{display:block;font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;font-size:22px;line-height:1.4;letter-spacing:10rpx;color:#294e43}
.all-link{display:block;margin:36rpx auto 0;background:transparent;color:#294e43;font-size:14px;letter-spacing:4rpx;padding:16rpx 24rpx;min-height:44px}
.cover-footer{padding:76rpx 48rpx calc(60rpx + env(safe-area-inset-bottom));text-align:center}
.footer-brand{display:block;font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;font-size:15px;letter-spacing:10rpx;color:#294e43}
.footer-line{display:block;margin-top:14rpx;font-size:11px;letter-spacing:6rpx;color:#a89e83}
/* 滚动淡入上浮：慢而轻 */
.reveal{opacity:0;transform:translateY(16rpx);transition:opacity 1s cubic-bezier(.22,.61,.36,1),transform 1s cubic-bezier(.22,.61,.36,1)}
.reveal.revealed{opacity:1;transform:translateY(0)}
</style>
