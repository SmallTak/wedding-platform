<script setup>
import { computed, onActivated, onBeforeUnmount, onDeactivated, ref, watch } from 'vue'
import { media } from '../lib/api'
import { browse } from '../lib/references'

const props = defineProps({ slides: { type: Array, default: () => [] }, active: Boolean })
const current = ref(0)
const slides = computed(() => props.slides
  .map(slide => ({ ...slide, imageUrl: media(slide.previewUrl) || media(slide.thumbnailUrl) }))
  .filter(slide => slide.imageUrl)
  .slice(0, 5))

let timer = null, playing = false, touching = false
function clearTimer() { clearInterval(timer); timer = null }
function restartTimer() {
  clearTimer()
  if (playing && !touching && slides.value.length > 1) {
    timer = setInterval(() => { current.value = (current.value + 1) % slides.value.length }, 5000)
  }
}
function play() { playing = true; restartTimer() }
function pause() { playing = false; touching = false; clearTimer() }
function touchStart() { touching = true; clearTimer() }
function touchEnd() { touching = false; restartTimer() }
watch(() => slides.value.map(slide => slide.photoId).join(','), () => { current.value = 0; restartTimer() })
watch(() => props.active, active => active ? play() : pause(), { immediate: true })
onActivated(play)
onDeactivated(pause)
onBeforeUnmount(pause)
// Cached H5 pages can defer prop updates; page hooks also stop the timer directly.
defineExpose({ play, pause })
function change(event) {
  const index = event.detail.current
  if (Number.isInteger(index) && index >= 0 && index < slides.value.length) current.value = index
}
function position(value) {
  const number = Number(value ?? 50)
  return Number.isFinite(number) ? Math.min(100, Math.max(0, number)) : 50
}
function photoStyle(slide) {
  return { backgroundImage: `url(${JSON.stringify(slide.imageUrl)})`, backgroundPosition: `${position(slide.focalX)}% ${position(slide.focalY)}%` }
}
function open(slide) {
  if (slide.collectionId) uni.navigateTo({ url: `/pages/detail/index?id=${slide.collectionId}` })
  else browse()
}
</script>

<template>
  <view class="hero" :class="{ 'hero-empty': !slides.length }">
    <swiper v-if="slides.length" class="hero-swiper" :current="current" :autoplay="false" :duration="450" :circular="slides.length > 1" @change="change" @touchstart="touchStart" @touchend="touchEnd" @touchcancel="touchEnd">
      <swiper-item v-for="(slide, index) in slides" :key="slide.photoId" @tap="open(slide)">
        <view class="hero-photo" :style="photoStyle(slide)" />
        <view class="hero-copy">
          <text class="eyebrow">为每一份独特的心意</text>
          <text class="title">让重要的日子，<br/>成为心里的风景。</text>
          <text>从一份喜欢开始，定制属于你的仪式。</text>
          <view class="hero-footer">
            <button class="hero-link" :aria-label="`查看${slide.collectionTitle || '精选作品'}案例`" @tap.stop="open(slide)">{{ slide.collectionTitle || '查看作品' }} →</button>
            <text v-if="slides.length > 1" class="hero-count">{{ index + 1 }} / {{ slides.length }}</text>
          </view>
        </view>
      </swiper-item>
    </swiper>
    <view v-else class="hero-copy">
      <text class="eyebrow">为每一份独特的心意</text>
      <text class="title">让重要的日子，<br/>成为心里的风景。</text>
      <text>从一份喜欢开始，定制属于你的仪式。</text>
      <button class="hero-link hero-fallback" @tap="browse()">浏览糖诗妆造 →</button>
    </view>
  </view>
</template>

<style scoped>
.hero{background:#34493e}.hero-swiper{width:100%;height:100%}.hero-photo{position:absolute;inset:0;background-size:cover;background-repeat:no-repeat}.hero-footer{display:flex;align-items:center;justify-content:space-between;gap:20rpx;margin-top:30rpx;padding-top:18rpx;border-top:1px solid #ffffff50}.hero-link{margin:0;padding:6rpx 0;background:transparent;color:#fffef9;font-size:14px;text-align:left;line-height:1.5;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.hero-count{flex-shrink:0;color:#e2decb;font-size:12px;font-variant-numeric:tabular-nums}.hero-empty{background:linear-gradient(145deg,#d2d0b8,#294e43)}.hero-fallback{margin-top:30rpx}
</style>
