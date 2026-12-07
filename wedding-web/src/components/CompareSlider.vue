<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ChevronsLeftRight } from '@lucide/vue'

const props = defineProps({
  beforeUrl: { type: String, required: true },
  afterUrl: { type: String, required: true },
  alt: { type: String, default: '妆前妆后对比' },
  line: { type: String, default: '' },
})

const root = ref(null)
const position = ref(50)
const dragging = ref(false)
const hinted = ref(false)
let hintTimer = null
let hintFrame = null

const clipStyle = computed(() => ({ clipPath: `inset(0 ${100 - position.value}% 0 0)` }))
const handleStyle = computed(() => ({ left: `${position.value}%` }))
const showLine = ref(false)

function syncLine() {
  if (!String(props.line || '').trim()) {
    showLine.value = false
    return
  }
  // 妆后在下层。滑杆拖到左边，画面大部分是妆后，句子才浮出来；拖回去就收起。
  if (position.value <= 38) showLine.value = true
  else if (position.value >= 55) showLine.value = false
}

onMounted(() => {
  // 预加载两张图，避免拖动时闪烁
  ;[props.beforeUrl, props.afterUrl].forEach((url) => {
    const img = new Image()
    img.src = url
  })
  // 首次进入自动轻晃一次，提示可拖动
  hintTimer = window.setTimeout(() => {
    const start = performance.now()
    /**
     * 入场提示动画单帧：让对比线左右轻晃一次（约 0.9 秒）提示可拖动，用户开始拖动则提前结束。
     * @param {number} now requestAnimationFrame 时间戳
     */
    const step = (now) => {
      const t = (now - start) / 900
      if (t >= 1 || dragging.value) {
        position.value = 50
        hinted.value = true
        return
      }
      position.value = 50 + Math.sin(t * Math.PI * 2) * 8 * (1 - t)
      hintFrame = requestAnimationFrame(step)
    }
    hintFrame = requestAnimationFrame(step)
  }, 500)
})

onUnmounted(() => {
  if (hintTimer) window.clearTimeout(hintTimer)
  if (hintFrame) cancelAnimationFrame(hintFrame)
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', onPointerUp)
  window.removeEventListener('pointercancel', onPointerUp)
})

/**
 * 按指针横坐标把对比线移到对应百分比位置（限制在 2%–98% 避免贴边看不见）。
 * @param {number} clientX 指针的 clientX
 */
function updateFromClientX(clientX) {
  const rect = root.value?.getBoundingClientRect()
  if (!rect || rect.width === 0) return
  const next = ((clientX - rect.left) / rect.width) * 100
  position.value = Math.min(98, Math.max(2, next))
  syncLine()
}

// 手势方向锁定：横向才拖对比线，竖向交给页面滚动（touch-action: pan-y 配合）
let startX = 0
let startY = 0
let lockAxis = ''

/**
 * 指针按下：记录起点并挂全局移动/抬起监听；鼠标直接进入拖动，触摸/笔等方向判定后再拖。
 * @param {PointerEvent} event 指针事件
 */
function onPointerDown(event) {
  hinted.value = true
  startX = event.clientX
  startY = event.clientY
  lockAxis = ''
  // 鼠标没有滚动冲突，直接进入拖动；触摸/笔先判方向
  if (event.pointerType === 'mouse') {
    dragging.value = true
    lockAxis = 'x'
    updateFromClientX(event.clientX)
  }
  window.addEventListener('pointermove', onPointerMove)
  window.addEventListener('pointerup', onPointerUp)
  window.addEventListener('pointercancel', onPointerUp)
}

/**
 * 指针移动：先按位移判定横/竖方向并锁定，横向才拖对比线，竖向留给页面滚动。
 * @param {PointerEvent} event 指针事件
 */
function onPointerMove(event) {
  if (!lockAxis) {
    const dx = event.clientX - startX
    const dy = event.clientY - startY
    if (Math.max(Math.abs(dx), Math.abs(dy)) < 8) return
    lockAxis = Math.abs(dx) >= Math.abs(dy) ? 'x' : 'y'
    if (lockAxis === 'x') dragging.value = true
  }
  if (lockAxis === 'x' && dragging.value) updateFromClientX(event.clientX)
}

/**
 * 指针抬起/取消：纯点按时把对比线移到点按位置，并解绑全局监听。
 * @param {PointerEvent} event 指针事件
 */
function onPointerUp(event) {
  // 没滑动过的点按：抬手时把对比线移到点按位置
  if (!lockAxis && event && typeof event.clientX === 'number') updateFromClientX(event.clientX)
  dragging.value = false
  lockAxis = ''
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', onPointerUp)
  window.removeEventListener('pointercancel', onPointerUp)
}

/**
 * 键盘左右方向键微调对比线位置（无障碍操作），步进 4%。
 * @param {KeyboardEvent} event 键盘事件
 */
function onKeydown(event) {
  if (event.key === 'ArrowLeft') position.value = Math.max(2, position.value - 4)
  if (event.key === 'ArrowRight') position.value = Math.min(98, position.value + 4)
  syncLine()
}
</script>

<template>
  <div
    ref="root"
    class="compare-slider"
    role="slider"
    tabindex="0"
    :aria-label="alt"
    :aria-valuemin="0"
    :aria-valuemax="100"
    :aria-valuenow="Math.round(position)"
    @pointerdown="onPointerDown"
    @keydown="onKeydown"
  >
    <img class="compare-image compare-after" :src="afterUrl" :alt="`${alt} · 妆后`" draggable="false" />
    <img
      class="compare-image compare-before"
      :src="beforeUrl"
      :alt="`${alt} · 妆前`"
      :style="clipStyle"
      draggable="false"
    />
    <span class="compare-label compare-label-before">妆前</span>
    <span class="compare-label compare-label-after">妆后</span>
    <div class="compare-handle" :style="handleStyle">
      <span class="compare-handle-knob">
        <ChevronsLeftRight :size="16" />
      </span>
    </div>
    <p v-if="showLine" class="compare-line">{{ line }}</p>
  </div>
</template>
