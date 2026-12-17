<script setup>
import { getCurrentInstance, onMounted, onUnmounted, ref } from 'vue'

const props = defineProps({
  beforeUrl: { type: String, required: true },
  afterUrl: { type: String, required: true },
  line: { type: String, default: '' },
})

const ratio = ref(0.5)
const showLine = ref(false)
const widthPx = ref(0)
const instance = getCurrentInstance()
let wiggleTimer = null
// 手势状态：先判方向，横向才拖对比线，竖向放行给页面滚动
let rectCache = null
let startX = 0
let startY = 0
let lastX = 0
let lockAxis = '' // '' 未定 / 'x' 横向拖动 / 'y' 竖向滚动

/**
 * 测量滑块容器在页面中的位置与宽度并缓存（rectCache），供触摸坐标换算对比比例；测量后可回调。
 * @param {Function} [callback] 测量完成回调，参数为缓存的 rect
 */
function measure(callback) {
  uni.createSelectorQuery().in(instance)
    .select('.compare-slider')
    .boundingClientRect((rect) => {
      if (rect && rect.width) {
        rectCache = rect
        widthPx.value = rect.width
      }
      if (callback) callback(rectCache)
    })
    .exec()
}

/**
 * 按触摸横坐标把对比线位置换算成 0~1 比例（相对容器左边缘/宽度，越界钳制）。
 * @param {number} clientX 触摸点的 clientX
 */
function syncLine() {
  if (!String(props.line || '').trim()) {
    showLine.value = false
    return
  }
  // 妆后在下层。滑杆拖到左边，画面大部分是妆后，句子才浮出来；拖回去就收起。
  if (ratio.value <= 0.38) showLine.value = true
  else if (ratio.value >= 0.55) showLine.value = false
}

function applyRatio(clientX) {
  if (!rectCache || !rectCache.width) return
  ratio.value = Math.min(1, Math.max(0, (clientX - rectCache.left) / rectCache.width))
  syncLine()
}

/**
 * 停止首次进入时的自动轻晃动画定时器（用户开始触摸或组件卸载时调用）。
 */
function stopWiggle() {
  if (wiggleTimer) {
    clearInterval(wiggleTimer)
    wiggleTimer = null
  }
}

/**
 * 触摸开始：停掉轻晃、记录起点坐标并重新测量容器，为后续判方向做准备。
 * @param {object} event touchstart 事件
 */
function onTouchStart(event) {
  stopWiggle()
  const touch = event.touches?.[0]
  if (!touch) return
  startX = touch.clientX
  startY = touch.clientY
  lastX = touch.clientX
  lockAxis = ''
  measure()
}

/**
 * 触摸移动：先按位移判方向（阈值 8px）——横向锁定拖对比线，竖向放行给页面滚动（见文件内注释）。
 * @param {object} event touchmove 事件
 */
function onTouchMove(event) {
  const touch = event.touches?.[0]
  if (!touch) return
  lastX = touch.clientX
  if (!lockAxis) {
    const dx = touch.clientX - startX
    const dy = touch.clientY - startY
    if (Math.max(Math.abs(dx), Math.abs(dy)) < 8) return
    lockAxis = Math.abs(dx) >= Math.abs(dy) ? 'x' : 'y'
  }
  if (lockAxis === 'x') applyRatio(touch.clientX)
  // lockAxis === 'y' 时什么都不做，页面正常下滑
}

/**
 * 触摸结束：若是没滑动的点按，把对比线移到点按位置；最后重置方向锁定。
 */
function onTouchEnd() {
  // 没滑动过的点按：抬手时把对比线移到点按位置
  if (!lockAxis) applyRatio(lastX)
  lockAxis = ''
}

/**
 * 挂载后先测量容器，再自动轻晃一次对比线（steps 序列），提示用户可左右拖动。
 */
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
  <view class="compare-slider" @touchstart="onTouchStart" @touchmove="onTouchMove" @touchend="onTouchEnd">
    <image class="compare-img" :src="afterUrl" mode="aspectFill" />
    <view class="compare-before-layer" :style="{ width: `${ratio * 100}%` }">
      <image class="compare-img compare-before-img" :src="beforeUrl" mode="aspectFill" :style="{ width: widthPx ? `${widthPx}px` : '100%' }" />
    </view>
    <text class="compare-tag compare-tag-before">妆前</text>
    <text class="compare-tag compare-tag-after">妆后</text>
    <view class="compare-handle" :style="{ left: `${ratio * 100}%` }">
      <view class="compare-knob"><text>‹ ›</text></view>
    </view>
    <text v-if="showLine" class="compare-line">{{ line }}</text>
  </view>
</template>

<style scoped>
.compare-slider{position:relative;width:100%;aspect-ratio:4/5;overflow:hidden;border-radius:16rpx;background:var(--rule)}
.compare-img{position:absolute;left:0;top:0;width:100%;height:100%}
.compare-before-layer{position:absolute;left:0;top:0;bottom:0;overflow:hidden}
.compare-before-img{position:absolute;left:0;top:0;height:100%}
.compare-tag{position:absolute;top:20rpx;z-index:3;padding:6rpx 18rpx;border-radius:999rpx;background:var(--photo-label);color:var(--paper);font-size:22rpx;pointer-events:none}
.compare-tag-before{left:20rpx}
.compare-tag-after{right:20rpx}
.compare-handle{position:absolute;top:0;bottom:0;width:4rpx;margin-left:-2rpx;background:rgba(250,250,248,.95);z-index:4;pointer-events:none}
.compare-knob{position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);width:76rpx;height:76rpx;border-radius:50%;background:var(--paper);color:var(--ink);display:flex;align-items:center;justify-content:center;font-size:28rpx;box-shadow:0 4rpx 16rpx rgba(37,37,37,.25)}
.compare-line{position:absolute;left:50%;bottom:28rpx;transform:translateX(-50%);z-index:6;max-width:78%;padding:12rpx 22rpx;border-radius:999rpx;background:rgba(250,250,248,.92);color:var(--ink);font-size:24rpx;letter-spacing:2rpx;text-align:center;line-height:1.6;pointer-events:none}
</style>
