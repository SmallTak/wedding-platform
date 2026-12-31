<script setup>
import { getCurrentInstance, onMounted, onUnmounted, ref } from 'vue'

defineProps({
  beforeUrl: { type: String, required: true },
  afterUrl: { type: String, required: true },
  line: { type: String, default: '' },
})

const instance = getCurrentInstance()
const bounds = ref({ left: 0, width: 0 })
function measure() {
  uni.createSelectorQuery().in(instance.proxy).select('.compare-slider').boundingClientRect(rect => {
    if (rect?.width) bounds.value = { left: rect.left, width: rect.width }
  }).exec()
}
onMounted(() => {
  measure()
  uni.onWindowResize(measure)
})
onUnmounted(() => uni.offWindowResize(measure))
</script>

<script module="drag" lang="wxs" src="./compare-drag.wxs"></script>

<template>
  <view class="compare-slider" :data-left="bounds.left" :data-width="bounds.width"
    @touchstart="drag.start" @touchmove="drag.move" @touchend="drag.end" @touchcancel="drag.cancel">
    <image class="compare-img" :src="afterUrl" mode="aspectFill" />
    <image class="compare-img compare-before-img" :src="beforeUrl" mode="aspectFill" />
    <text class="compare-tag compare-tag-before">妆前</text>
    <text class="compare-tag compare-tag-after">妆后</text>
    <view class="compare-handle" />
    <view class="compare-knob"><text>‹ ›</text></view>
    <text v-if="line.trim()" class="compare-line">{{ line }}</text>
  </view>
</template>

<style scoped>
.compare-slider {
  --split:50%; --knob-radius:38rpx;
  position:relative; width:100%; aspect-ratio:4/5; overflow:hidden;
  border-radius:16rpx; background:var(--rule);
  touch-action:pan-y; overscroll-behavior-x:none; user-select:none; -webkit-touch-callout:none;
}
.compare-img,.compare-tag,.compare-handle,.compare-knob,.compare-line { pointer-events:none; }
.compare-img { position:absolute; left:0; top:0; width:100%; height:100%; }
/* 两层始终同尺寸，只裁剪妆前层，拖动时不重新缩放照片。 */
.compare-before-img { clip-path:inset(0 calc(100% - var(--split)) 0 0); }
.compare-tag{position:absolute;top:20rpx;z-index:3;padding:6rpx 18rpx;border-radius:999rpx;background:var(--photo-label);color:var(--paper);font-size:22rpx}
.compare-tag-before{left:20rpx}
.compare-tag-after{right:20rpx}
.compare-handle{position:absolute;top:0;bottom:0;left:var(--split);width:4rpx;margin-left:-2rpx;background:rgba(250,250,248,.95);z-index:4}
.compare-knob {
  position:absolute; z-index:5; top:50%;
  left:clamp(var(--knob-radius),var(--split),calc(100% - var(--knob-radius)));
  transform:translate(-50%,-50%); width:76rpx; height:76rpx; border-radius:50%;
  background:var(--paper); color:var(--ink); display:flex; align-items:center;
  justify-content:center; font-size:28rpx; box-shadow:0 4rpx 16rpx rgba(37,37,37,.25);
}
.compare-line{display:var(--hint,none);position:absolute;left:50%;bottom:28rpx;transform:translateX(-50%);z-index:6;max-width:78%;padding:12rpx 22rpx;border-radius:999rpx;background:rgba(250,250,248,.92);color:var(--ink);font-size:24rpx;letter-spacing:2rpx;text-align:center;line-height:1.6}
</style>
