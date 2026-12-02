<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow, onHide, onUnload, onPageScroll, onShareAppMessage } from '@dcloudio/uni-app'
import { request } from '../../lib/api'
import { openCategory } from '../../lib/references'
import { refreshFavorites } from '../../lib/favorites'
import WorkCard from '../../components/WorkCard.vue'
import HomeCarousel from '../../components/HomeCarousel.vue'

const home = ref(null), loading = ref(false), error = ref('')
const homeVisible = ref(false)
const carousel = ref(null)
const immersed = ref(true)
const works = computed(() => home.value?.collections || [])
const lead = computed(() => works.value[0] || null)
const pair = computed(() => works.value.length >= 3 ? works.value.slice(1, 3) : [])
const rest = computed(() => works.value.slice(works.value.length >= 3 ? 3 : 1))
const quote = computed(() => (home.value?.feedback || []).find(item => item?.content) || null)
const about = computed(() => home.value?.about || { summary: '', offerings: [] })

function paintBar() {
  uni.setNavigationBarColor({
    frontColor: immersed.value ? '#ffffff' : '#000000',
    backgroundColor: immersed.value ? '#294e43' : '#f7f5ee',
    fail() {},
  })
}
function openWorks() { uni.switchTab({ url: '/pages/works/index' }) }
function openOffering(item) { if (item?.id) openCategory(item.id) }
function openQuote() {
  if (quote.value?.collectionId) uni.navigateTo({ url: `/pages/detail/index?id=${quote.value.collectionId}` })
}
async function load() {
  loading.value = true
  error.value = ''
  try { home.value = await request('/public/home') }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
onLoad(load)
onShow(() => { homeVisible.value = true; carousel.value?.play(); refreshFavorites().catch(() => {}); paintBar() })
onHide(() => { homeVisible.value = false; carousel.value?.pause() })
onUnload(() => { homeVisible.value = false; carousel.value?.pause() })
onPageScroll((event) => {
  const next = event.scrollTop < 460
  if (next === immersed.value) return
  immersed.value = next
  paintBar()
})
onShareAppMessage(() => ({ title: '糖诗美学｜重要场合 找糖诗', path: '/pages/home/index' }))
</script>

<template>
  <view class="home-page">
    <view v-if="loading && !home" class="home-state">正在准备美好…</view>
    <view v-else-if="error && !home" class="home-state">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>
    <template v-if="home">
      <HomeCarousel ref="carousel" :slides="home.carousel || []" :active="homeVisible" />
      <view class="page home-sheet">
        <view class="folio">
          <text class="eyebrow">Selected stories</text>
          <view class="folio-row">
            <text class="folio-title">妆造</text>
            <button class="link" @tap="openWorks">全部作品</button>
          </view>
          <text class="muted">从现场的细节，读懂每一份心意。</text>
        </view>
        <view v-if="lead" class="lead"><WorkCard :work="lead" /></view>
        <view v-if="pair.length" class="pair">
          <WorkCard v-for="work in pair" :key="work.id" :work="work" compact :show-favorite="false" />
        </view>
        <view v-if="quote" class="voice" @tap="openQuote">
          <text class="voice-mark">“</text>
          <text class="voice-text">{{ quote.content }}</text>
          <text class="voice-name">{{ quote.customerDisplayName }}<text v-if="quote.collectionTitle"> · {{ quote.collectionTitle }}</text></text>
        </view>
        <WorkCard v-for="work in rest" :key="work.id" :work="work" />
        <view v-if="!works.length" class="empty">新的妆造正在整理中</view>
        <view v-if="about.summary || about.offerings?.length" class="about">
          <text class="eyebrow">About</text>
          <text class="about-title">关于糖诗</text>
          <text v-if="about.summary" class="about-copy">{{ about.summary }}</text>
          <view v-if="about.offerings?.length" class="offerings">
            <text v-for="item in about.offerings" :key="item.id" class="offering" @tap="openOffering(item)">{{ item.name }}</text>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<style scoped>
.home-page{background:#f7f5ee;min-height:100vh}
.home-page :deep(.hero){margin:0;width:100%;height:1040rpx}
.home-state{padding:calc(160rpx + env(safe-area-inset-top)) 36rpx 80rpx;text-align:center;color:#817d70}
.home-state .secondary{margin-top:24rpx}
.home-sheet{margin-top:-40rpx;border-radius:32rpx 32rpx 0 0;background:#f7f5ee;position:relative}
.folio{margin-bottom:12rpx}
.folio-row{display:flex;align-items:flex-end;justify-content:space-between;gap:24rpx}
.folio-title{font-family:serif;font-size:30px;line-height:1.2;color:#294e43}
.folio .muted{margin-top:8rpx}
.folio .link{flex-shrink:0;padding:8rpx 0 10rpx;font-size:14px}
.lead :deep(.work-image){height:640rpx}
.lead :deep(.work-card){margin-bottom:20rpx}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:16rpx;margin-bottom:8rpx}
.pair :deep(.work-card){margin-bottom:0}
.pair :deep(.work-image){height:300rpx}
.pair :deep(.work-title){font-size:15px;margin-bottom:0}
.voice{margin:12rpx 0 28rpx;padding:28rpx 30rpx 24rpx;background:#fffef9;border-radius:12rpx;border-left:8rpx solid #294e43}
.voice-mark{display:block;font-family:serif;font-size:42px;line-height:.8;color:#857b67}
.voice-text{display:block;margin-top:8rpx;font-family:serif;font-size:17px;line-height:1.75;color:#302f29}
.voice-name{display:block;margin-top:16rpx;color:#817d70;font-size:13px;line-height:1.6}
.about{margin-top:48rpx;padding-top:36rpx;border-top:1px solid #e4e1d6}
.about-title{display:block;margin:8rpx 0 16rpx;font-family:serif;font-size:28px;line-height:1.25;color:#294e43}
.about-copy{display:block;color:#5d5a52;font-size:15px;line-height:1.8}
.offerings{display:flex;flex-wrap:wrap;gap:16rpx;margin-top:28rpx}
.offering{padding:12rpx 22rpx;border:1px solid #dcded2;border-radius:999px;background:#fffef9;color:#294e43;font-size:13px;line-height:1.4}
</style>
