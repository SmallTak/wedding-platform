<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ChevronsLeftRight } from '@lucide/vue'

const props = defineProps({
  beforeUrl: { type: String, required: true },
  afterUrl: { type: String, required: true },
  alt: { type: String, default: '妆前妆后对比' },
})

const root = ref(null)
const position = ref(50)
const dragging = ref(false)
const hinted = ref(false)
let hintTimer = null
let hintFrame = null

const clipStyle = computed(() => ({ clipPath: `inset(0 ${100 - position.value}% 0 0)` }))
const handleStyle = computed(() => ({ left: `${position.value}%` }))

onMounted(() => {
  // 预加载两张图，避免拖动时闪烁
  ;[props.beforeUrl, props.afterUrl].forEach((url) => {
    const img = new Image()
    img.src = url
  })
  // 首次进入自动轻晃一次，提示可拖动
  hintTimer = window.setTimeout(() => {
    const start = performance.now()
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
})

function updateFromClientX(clientX) {
  const rect = root.value?.getBoundingClientRect()
  if (!rect || rect.width === 0) return
  const next = ((clientX - rect.left) / rect.width) * 100
  position.value = Math.min(98, Math.max(2, next))
}

function onPointerDown(event) {
  dragging.value = true
  hinted.value = true
  updateFromClientX(event.clientX)
  window.addEventListener('pointermove', onPointerMove)
  window.addEventListener('pointerup', onPointerUp)
}

function onPointerMove(event) {
  if (dragging.value) updateFromClientX(event.clientX)
}

function onPointerUp() {
  dragging.value = false
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', onPointerUp)
}

function onKeydown(event) {
  if (event.key === 'ArrowLeft') position.value = Math.max(2, position.value - 4)
  if (event.key === 'ArrowRight') position.value = Math.min(98, position.value + 4)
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
  </div>
</template>
