<script setup>
import { getCurrentInstance, onMounted, onUnmounted, ref } from 'vue'

const props = defineProps({
  beforeUrl: { type: String, required: true },
  afterUrl: { type: String, required: true },
})

const ratio = ref(0.5)
const widthPx = ref(0)
const instance = getCurrentInstance()
let wiggleTimer = null

function measure() {
  uni.createSelectorQuery().in(instance)
    .select('.compare-slider')
    .boundingClientRect((rect) => {
      if (rect) widthPx.value = rect.width
    })
    .exec()
}

function updateFromTouch(event) {
  const touch = event.touches?.[0] || event.changedTouches?.[0]
  if (!touch) return
  uni.createSelectorQuery().in(instance)
    .select('.compare-slider')
    .boundingClientRect((rect) => {
      if (!rect || !rect.width) return
      widthPx.value = rect.width
      ratio.value = Math.min(1, Math.max(0, (touch.clientX - rect.left) / rect.width))
    })
    .exec()
}

function stopWiggle() {
  if (wiggleTimer) {
    clearInterval(wiggleTimer)
    wiggleTimer = null
  }
}

function onTouchStart(event) {
  stopWiggle()
  updateFromTouch(event)
}

onMounted(() => {
  measure()
  // 首次进入自动轻晃一次提示可拖动
  const steps = [0.42, 0.34, 0.42, 0.5, 0.58, 0.66, 0.58, 0.5]
  let index = 0
  wiggleTimer = setInterval(() => {
    if (index >= steps.length) {
      stopWiggle()
      return
    }
    ratio.value = steps[index]
    index += 1
  }, 110)
})

onUnmounted(stopWiggle)
</script>

<template>
  <view class="compare-slider" @touchstart="onTouchStart" @touchmove.stop="updateFromTouch">
    <image class="compare-img" :src="afterUrl" mode="aspectFill" />
    <view class="compare-before-layer" :style="{ width: `${ratio * 100}%` }">
      <image class="compare-img compare-before-img" :src="beforeUrl" mode="aspectFill" :style="{ width: widthPx ? `${widthPx}px` : '100%' }" />
    </view>
    <text class="compare-tag compare-tag-before">妆前</text>
    <text class="compare-tag compare-tag-after">妆后</text>
    <view class="compare-handle" :style="{ left: `${ratio * 100}%` }">
      <view class="compare-knob"><text>‹ ›</text></view>
    </view>
  </view>
</template>

<style scoped>
.compare-slider{position:relative;width:100%;aspect-ratio:4/5;overflow:hidden;border-radius:16rpx;background:#e8e3d7}
.compare-img{position:absolute;left:0;top:0;width:100%;height:100%}
.compare-before-layer{position:absolute;left:0;top:0;bottom:0;overflow:hidden}
.compare-before-img{position:absolute;left:0;top:0;height:100%}
.compare-tag{position:absolute;top:20rpx;z-index:3;padding:6rpx 18rpx;border-radius:999rpx;background:rgba(28,33,29,.55);color:#fffdf8;font-size:22rpx}
.compare-tag-before{left:20rpx}
.compare-tag-after{right:20rpx}
.compare-handle{position:absolute;top:0;bottom:0;width:4rpx;margin-left:-2rpx;background:rgba(255,253,248,.95);z-index:4}
.compare-knob{position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);width:64rpx;height:64rpx;border-radius:50%;background:#fffdf8;color:#254b39;display:flex;align-items:center;justify-content:center;font-size:26rpx;box-shadow:0 4rpx 16rpx rgba(28,33,29,.25)}
</style>
