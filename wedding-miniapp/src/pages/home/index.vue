<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onShareAppMessage } from '@dcloudio/uni-app'
import { request, session } from '../../lib/api'
import { openCategory } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'

const home = ref(null), loading = ref(false), error = ref('')
const birthday = ref(null)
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
// 生日彩蛋：登录后打开首页时领取（幂等），生日当天显示祝福与到账积分
async function claimBirthday() {
  if (!session.token) { birthday.value = null; return }
  try { birthday.value = await request('/customer/birthday/claim', 'POST', {}, true) }
  catch { /* 静默失败，不打扰首页浏览 */ }
}
onLoad(load)
onShow(() => { refreshFavorites().catch(() => {}); paintBar(); claimBirthday() })
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="home-page">
    <!-- 左上 logo -->
    <view class="brandbar">
      <image class="brand-logo" src="/static/brand/tangshi-lockup-2026-light.png" mode="aspectFit" aria-label="糖诗·美学" />
      <view class="brand-est">
        <text>SUGAR</text>
        <text>AESTHETICS</text>
      </view>
    </view>

    <!-- 生日彩蛋：仅生日当天显示 -->
    <view v-if="birthday?.birthdayToday" class="birthday-banner">
      <text class="birthday-title">生日快乐，今天也要甜甜的</text>
      <text v-if="birthday.rewarded && birthday.points > 0" class="birthday-note">生日积分 +{{ birthday.points }} 已到账，去「我的」看看</text>
      <text v-else class="birthday-note">糖诗陪你过生日，愿新岁妆成如愿</text>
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
</template>

<style scoped>
.home-page{background:#FAF7F2;min-height:100vh;display:flex;flex-direction:column;box-sizing:border-box;font-family:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif;color:#26221E}
.brandbar{padding:calc(56rpx + env(safe-area-inset-top)) 56rpx 0;display:flex;align-items:flex-start;justify-content:space-between}
.brand-logo{width:224rpx;height:61rpx;display:block}
.brand-est{display:flex;flex-direction:column;align-items:flex-end;padding-top:12rpx;font-size:18rpx;letter-spacing:6rpx;color:#A39A8C;line-height:1.9}
.birthday-banner{margin:48rpx 56rpx 0;padding:36rpx 40rpx;border:1rpx solid #BFA05A;border-radius:16rpx;background:#FBF6E9;text-align:center}
.birthday-title{display:block;font-size:34rpx;letter-spacing:6rpx;color:#2E4A3E;line-height:1.6}
.birthday-note{display:block;margin-top:14rpx;font-size:24rpx;letter-spacing:3rpx;color:#8A7A52;line-height:1.7}
.letter{margin-top:88rpx;padding:0 56rpx;display:flex;gap:36rpx}
.letter-main{flex:1}
.letter-title{display:block;font-weight:400;font-size:82rpx;line-height:1.62;letter-spacing:15rpx}
.letter-sub{display:block;margin-top:52rpx;font-size:28rpx;line-height:2.1;letter-spacing:4rpx;color:#5C554A}
.letter-vertical{display:flex;flex-direction:column;align-items:center;padding-top:12rpx}
.letter-vertical text{font-size:22rpx;color:#2E4A3E;line-height:1.9}
.letter-vline{width:1rpx;height:104rpx;background:#BFA05A;margin-top:24rpx}
.slogan-zone{flex:1;display:flex;align-items:center;padding:48rpx 0}
.slogan{flex:1;padding:0 56rpx;display:flex;align-items:center;gap:36rpx}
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
