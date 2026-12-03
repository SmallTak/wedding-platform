<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request } from '../../lib/api'
import { openCategory, selections } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const offerings = computed(() => home.value?.about?.offerings || [])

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
  finally { loading.value = false }
}
onLoad(load)
onShow(() => { refreshFavorites().catch(() => {}); paintBar() })
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="cover-page">
    <!-- 封面区：品牌居中 -->
    <view class="cover-hero">
      <image class="cover-seal" src="/static/brand/tangshi-seal-transparent.png" mode="aspectFit" aria-hidden="true" />
      <image class="cover-lockup" src="/static/brand/tangshi-lockup-light-transparent.png" mode="aspectFit" aria-label="糖诗·美学" />
      <text class="cover-name">糖诗·美学</text>
      <text class="cover-en">TANG POETRY AESTHETICS</text>
      <view class="cover-rule"><view class="rule-line"></view><view class="rule-dot"></view><view class="rule-line"></view></view>
      <text class="cover-slogan">重要场合，找糖诗</text>
      <text class="cover-sub">以东方美学为底，定制独一无二的美</text>
    </view>

    <!-- 项目区：居中大字入口 -->
    <view class="cover-projects">
      <text class="projects-eyebrow">OUR SERVICES</text>
      <text class="projects-title">我们的项目</text>

      <view v-if="loading && !home" class="projects-state">正在准备美好…</view>
      <view v-else-if="error && !home" class="projects-state">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
      <template v-else>
        <view
          v-for="(item, i) in offerings"
          :key="item.id"
          class="project-row"
          hover-class="project-row-hover"
          :hover-stay-time="120"
          @tap="openOffering(item)"
        >
          <text class="project-index">{{ pad(i + 1) }}</text>
          <text class="project-name">{{ item.name }}</text>
          <text v-if="describe(item)" class="project-desc">{{ describe(item) }}</text>
        </view>
        <view v-if="!offerings.length" class="projects-state">项目正在整理中</view>
        <button v-else class="all-link" @tap="openAll">查看全部作品</button>
      </template>
    </view>

    <!-- 页脚 -->
    <view class="cover-footer">
      <text class="footer-brand">糖诗·美学</text>
      <text class="footer-line">重要场合，找糖诗</text>
    </view>
  </view>
</template>

<style scoped>
.cover-page{background:#f7f5ee;min-height:100vh}
.cover-hero{position:relative;overflow:hidden;text-align:center;padding:calc(110rpx + env(safe-area-inset-top)) 48rpx 84rpx}
.cover-seal{position:absolute;left:50%;top:30rpx;width:560rpx;height:560rpx;transform:translateX(-50%);opacity:.07}
.cover-lockup{position:relative;display:block;width:460rpx;height:154rpx;margin:0 auto}
.cover-name{position:relative;display:block;margin-top:44rpx;font-family:serif;font-size:34px;line-height:1.3;letter-spacing:12rpx;color:#294e43}
.cover-en{position:relative;display:block;margin-top:18rpx;font-size:11px;letter-spacing:8rpx;color:#a89e83}
.cover-rule{position:relative;display:flex;align-items:center;width:240rpx;margin:46rpx auto 0}
.rule-line{flex:1;height:1rpx;background:#d8d2bd}
.rule-dot{width:9rpx;height:9rpx;border-radius:50%;background:#cf9a90;margin:0 16rpx}
.cover-slogan{position:relative;display:block;margin-top:42rpx;font-family:serif;font-size:19px;letter-spacing:8rpx;color:#294e43}
.cover-sub{position:relative;display:block;margin-top:20rpx;font-size:12px;letter-spacing:4rpx;color:#9a9584}
.cover-projects{padding:16rpx 56rpx 8rpx}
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
</style>
