<script setup>
import { computed, ref } from 'vue'
import { Heart } from '@lucide/vue'

const props = defineProps({
  photo: { type: Object, required: true },
  photos: { type: Array, required: true },
  collection: { type: Object, required: true },
  config: { type: Object, required: true },
  saving: Boolean,
  disabled: Boolean,
})
const emit = defineEmits(['close', 'save'])
const sameCover = props.photo.id === props.collection.coverPhotoId
const source = ref(props.photo.previewUrl || props.photo.thumbnailUrl)
const ratio = ref(0)
const initial = props.config
const focus = ref(sameCover && initial.coverFocusX != null && initial.coverFocusY != null
  ? { x: initial.coverFocusX, y: initial.coverFocusY } : null)
const heroId = ref(initial.heroPhotoId ?? null)
const hero = computed(() => props.photos.find(photo => photo.id === heroId.value))
const heroUrl = computed(() => hero.value?.previewUrl || hero.value?.thumbnailUrl)
const heroReady = ref(false)
const heroFailed = ref(false)
const choosing = ref(false)
const landscapes = computed(() => props.photos.filter(photo =>
  photo.height > 0 && photo.width > photo.height && (photo.previewUrl || photo.thumbnailUrl)))
const mobileHero = ref(false)
const formats = computed(() => [
  '官网竖卡 3:4', '官网窄屏 4:5',
  mobileHero.value ? '官网详情 · 390×844' : '官网详情 · 宽屏',
  '小程序画廊 · 原比例',
])
const x = computed(() => focus.value?.x ?? .5)
const y = computed(() => focus.value?.y ?? .5)
const position = computed(() => `${x.value * 100}% ${y.value * 100}%`)

// object-position 的百分比作用于原图与裁切框的尺寸差。
const frame = computed(() => {
  const width = Math.min(1, .75 / ratio.value)
  const height = Math.min(1, ratio.value / .75)
  return {
    width: width * 100 + '%', height: height * 100 + '%',
    left: (1 - width) * x.value * 100 + '%', top: (1 - height) * y.value * 100 + '%',
  }
})

function handleCoverError() {
  const thumbnail = props.photo.thumbnailUrl
  if (thumbnail && thumbnail !== source.value) source.value = thumbnail
  else ratio.value = -1
}

function moveFocus(event) {
  const box = event.currentTarget
  if (props.saving || ratio.value <= 0 || !event.isPrimary) return
  if (event.type === 'pointerdown' && event.button === 0) box.setPointerCapture(event.pointerId)
  if (!box.hasPointerCapture(event.pointerId)) return
  const rect = box.getBoundingClientRect()
  const clamp = value => Math.round(Math.max(0, Math.min(1, value)) * 1000) / 1000
  focus.value = { x: clamp((event.clientX - rect.left) / rect.width), y: clamp((event.clientY - rect.top) / rect.height) }
}

function chooseHero(id) {
  if (id !== heroId.value) {
    heroReady.value = false
    heroFailed.value = false
    heroId.value = id
  }
  choosing.value = false
}

function save() {
  const changes = {}
  if (focus.value || (sameCover && initial.coverFocusX != null)) {
    changes.coverFocusX = focus.value?.x ?? null
    changes.coverFocusY = focus.value?.y ?? null
  }
  if (heroId.value !== (initial.heroPhotoId ?? null)) changes.heroPhotoId = heroId.value
  emit('save', changes)
}
</script>

<template>
  <el-dialog
    :model-value="true" title="封面构图" width="min(1120px, 94vw)" top="6vh"
    :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving"
    @close="emit('close')"
  >
    <p class="cover-name">#{{ collection.id }}　/　{{ collection.title }}</p>
    <div class="cover-layout">
      <div>
        <h4>原图 · 点击或拖动焦点</h4>
        <div class="cover-source" @pointerdown="moveFocus" @pointermove="moveFocus">
          <img v-if="source" :src="source" alt="待选封面" draggable="false"
            @load="ratio = $event.target.naturalWidth / $event.target.naturalHeight"
            @error="handleCoverError" />
          <template v-if="ratio > 0">
            <span :style="frame"></span>
            <i :style="{ left: x * 100 + '%', top: y * 100 + '%' }"></i>
          </template>
        </div>
        <p v-if="!source || ratio < 0" role="alert">无法加载预览，请检查照片或重新选择。</p>
        <p v-else-if="!ratio">正在加载预览…</p>
        <template v-else>
          <div class="focus-caption">
            <p>白框为官网竖卡可见区域</p>
            <el-button text :disabled="saving" @click="focus = null">重置焦点</el-button>
          </div>
          <div class="focus-controls">
            <label>水平 <input type="range" min="0" max="1" step="0.001" :value="x" :disabled="saving"
              @input="focus = { x: $event.target.valueAsNumber, y }" /></label>
            <label>垂直 <input type="range" min="0" max="1" step="0.001" :value="y" :disabled="saving"
              @input="focus = { x, y: $event.target.valueAsNumber }" /></label>
          </div>
        </template>
      </div>
      <div v-if="ratio > 0">
        <div class="preview-heading">
          <h4>前台预览</h4>
          <el-switch v-model="mobileHero" active-text="手机详情" />
        </div>
        <div class="cover-formats" :class="{ mobile: mobileHero }">
          <figure v-for="(label, index) in formats" :key="label">
            <div>
              <img v-if="index === 2 && heroId != null" :key="heroId" :src="heroUrl" alt="详情横图"
                @load="heroReady = true" @error="heroFailed = true" />
              <img v-else :src="source" alt="" :style="{ objectPosition: index === 3 ? 'center' : position }" />
              <span v-if="index === 2 && !(mobileHero && Array.from(collection.title || '').length > 12)">{{ collection.title }}</span>
              <Heart v-if="index < 3" :size="16" />
            </div>
            <figcaption>{{ label }}</figcaption>
          </figure>
        </div>
        <div class="hero-actions">
          <el-button :disabled="saving" :aria-expanded="choosing" @click="choosing = !choosing">
            {{ choosing ? '收起横图' : '另选详情横图' }}
          </el-button>
          <el-button v-if="heroId != null" text :disabled="saving" @click="chooseHero(null)">清除横图</el-button>
        </div>
        <p v-if="heroId != null && (!heroUrl || heroFailed)" role="alert">横图不可用，请重新选择或清除。</p>
        <p v-else>{{ heroId == null ? '详情沿用主封面焦点' : '独立横图居中展示，审核通过后生效' }}</p>
        <div v-if="choosing" class="hero-options">
          <p v-if="!landscapes.length">本作品暂无横向照片</p>
          <button v-for="item in landscapes" :key="item.id" type="button" :aria-pressed="heroId === item.id"
            :disabled="saving" @click="chooseHero(item.id)">
            <img :src="item.thumbnailUrl || item.previewUrl" :alt="item.originalName || '照片 ' + item.id" loading="lazy" />
          </button>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button :disabled="saving" @click="emit('close')">取消</el-button>
      <el-button type="primary" :loading="saving"
        :disabled="disabled || ratio <= 0 || (heroId != null && !heroReady)"
        @click="save">保存封面</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.cover-name { overflow-wrap: anywhere; margin: 0; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
.cover-layout { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 28px; }
.cover-layout h4 { margin: 20px 0 14px; }
.cover-layout p, .cover-layout figcaption { color: var(--muted); font-size: 12px; margin-top: 10px; }
.cover-source { touch-action: none; cursor: crosshair; position: relative; overflow: hidden; width: fit-content; margin: auto; }
.cover-source img { display: block; max-width: 100%; max-height: 50vh; }
.cover-source span {
  position: absolute;
  pointer-events: none;
  border: 2px solid white;
  box-shadow: 0 0 0 100vmax #0005;
}
.cover-source i {
  position: absolute;
  transform: translate(-50%, -50%);
  width: 22px;
  height: 22px;
  border: 2px solid white;
  border-radius: 50%;
  background: radial-gradient(white 2px, #0005 3px);
  box-shadow: 0 0 3px #0009;
  pointer-events: none;
}
.preview-heading, .focus-caption, .focus-controls, .hero-actions { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.focus-controls label { display: flex; align-items: center; gap: 6px; flex: 1; font-size: 12px; }
.focus-controls input { min-width: 0; width: 0; flex: 1; accent-color: var(--accent); }
.hero-actions { justify-content: start; margin-top: 14px; flex-wrap: wrap; }
.hero-options { display: grid; grid-template-columns: repeat(3, 1fr); max-height: 180px; overflow: auto; gap: 8px; }
.hero-options p { grid-column: 1 / -1; }
.hero-options button { border: 2px solid transparent; background: var(--canvas); padding: 2px; cursor: pointer; }
.hero-options button[aria-pressed=true], .hero-options button:hover { border-color: var(--accent); }
.hero-options img { width: 100%; aspect-ratio: 2; object-fit: contain; display: block; }
.cover-formats { display: grid; grid-template-columns: 1fr 1.067fr 1.32fr; gap: 14px; }
.cover-formats figure { min-width: 0; margin: 0; }
.cover-formats figure:nth-child(-n+2) { grid-row: span 2; }
.cover-formats figure > div { position: relative; }
.cover-formats img { display: block; width: 100%; object-fit: cover; aspect-ratio: 3/4; }
.cover-formats figure:nth-child(2) img { aspect-ratio: 4/5; }
.cover-formats figure:nth-child(3) img { aspect-ratio: 2.1; }
/* 官网手机详情图高 68vh，这里以 390 × 844 视口示意。 */
.cover-formats.mobile figure:nth-child(3) img { aspect-ratio: 390 / 573.92; }
.cover-formats figure:last-child img { aspect-ratio: auto; max-height: 24vh; object-fit: contain; }
.cover-formats svg { position: absolute; right: 5%; bottom: 6%; background: white; border-radius: 50%; padding: 3px; }
.cover-formats span { position: absolute; inset: auto 0 0; padding: 12% 25% 5% 5%; color: white; background: linear-gradient(transparent,#000b); white-space: nowrap; text-overflow: ellipsis; overflow: hidden; font-size: 11px; }
@media (max-width: 760px) {
  .cover-layout { grid-template-columns: 100%; gap: 0; }
  .cover-source img { max-height: 32vh; }
  .cover-formats { gap: 8px; }
}
</style>
