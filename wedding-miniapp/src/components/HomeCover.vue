<script setup>
import { computed, ref, watch } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
import { coverCache, coverStyle } from '../lib/cover-cache'
import { media } from '../lib/api'

const props = defineProps({ photos: Array, pending: Boolean })
defineEmits(['explore'])
const current = ref(0)
const visible = ref(true)
const failed = ref([])
const info = uni.getSystemInfoSync()
let top = (info.statusBarHeight || 0) + 14
let markHeight = 32
// #ifdef MP-WEIXIN
const capsule = uni.getMenuButtonBoundingClientRect()
if (capsule.height > 0) {
  top = capsule.top
  markHeight = capsule.height
}
// #endif
onShow(() => { visible.value = true })
onHide(() => { visible.value = false })
const items = ref(coverCache?.read() || [])
watch(() => props.photos, photos => {
  if (!Array.isArray(photos)) return
  failed.value = []
  const next = photos.slice(0, 5).map(photo => ({
    id: photo.photoId,
    collection: photo.collectionId,
    src: media(photo.previewUrl) || media(photo.thumbnailUrl),
    x: photo.focalX ?? 50, y: photo.focalY ?? 50,
  })).filter(item => item.src)
  const updated = coverCache?.sync(next) || next
  // Keep an already displayed remote image mounted during background refresh.
  for (const item of updated) {
    if (items.value.some(old => old.id === item.id && old.src === item.src && !old.local)) {
      delete item.local
    }
  }
  items.value = updated
}, { immediate: true })
const slides = computed(() => items.value.filter(item => !failed.value.includes(item.id)))

function save(slide) { coverCache?.save(slide) }
function retry(slide) {
  coverCache?.invalidate(slide.local)
  delete slide.local
}

const empty = computed(() => !props.pending && !slides.value.length)

watch(slides, (photos, previous) => {
  if (photos[current.value]?.id !== previous[current.value]?.id) {
    current.value = 0
  }
})

function discard(id) {
  failed.value.push(id)
  current.value = 0
}
function open(id) {
  if (id) uni.navigateTo({ url: '/pages/detail/index?id=' + id })
}
</script>

<template>
  <view class="cover" :class="{ emptyCover: empty }">
    <swiper v-if="slides.length" class="slides" :current="current" :circular="slides.length > 1"
      :autoplay="visible && slides.length > 1" :interval="6000" :duration="720" easing-function="easeInOutCubic"
      @change="current = $event.detail.current">
      <swiper-item class="frame" v-for="(slide, index) in slides" :key="slide.src" @tap="open(slide.collection)">
        <view class="lens" :class="{ focused: current === index && visible }">
          <image v-if="slide.local" class="localPhoto" :src="slide.local" mode="scaleToFill"
            :style="coverStyle(slide, info)" @error="retry(slide)" />
          <view v-else class="photo" :style="{ backgroundImage: 'url(' + slide.src + ')', backgroundPosition: slide.x + '% ' + slide.y + '%' }">
            <image class="probe" :src="slide.src" @load="save(slide)" @error="discard(slide.id)" />
          </view>
        </view>
      </swiper-item>
    </swiper>
    <view class="shade" />
    <image class="wordmark" src="/static/brand/tangshi-lockup-2026-light.png" mode="aspectFit" aria-label="糖诗美学"
      :style="{ top: top + 'px', height: markHeight + 'px', width: markHeight * 1600 / 434 + 'px' }" />
    <view class="caption" :style="{ paddingTop: empty ? (top + 84) + 'px' : '0px' }">重要场合，找糖诗<text>糖诗一站式变美空间</text></view>
    <view v-if="slides.length > 1" class="dots">
      <text>0{{ current + 1 }}</text>
      <view class="track"><view class="progress" :style="{ width: ((current + 1) / slides.length * 100) + '%' }" /></view>
      <text>0{{ slides.length }}</text>
    </view>
    <view v-if="!empty" class="guide" @tap="$emit('explore')" role="button" hover-class="guide-pressed">
      探索项目<view class="down" />
    </view>
  </view>
</template>

<style scoped>
.cover { position:relative; height:100vh; background:#252525; color:white; line-height:1.3; }
/* #ifdef H5 */
.cover { height:calc(100vh - var(--window-bottom)); height:calc(100dvh - var(--window-bottom)); }
/* #endif */
.cover.emptyCover { height:auto; }
.emptyCover .caption { position:relative; bottom:auto; left:auto; padding:0 6.4% 32px; }
.slides,.photo { width:100%; height:100%; background-size:cover; }

.frame { position:relative; overflow:hidden; }
.lens { position:relative; height:100%; width:100%; transition:transform .75s ease; }
.focused { transform:scale(1.035); transition:transform 7s linear; }
@media (prefers-reduced-motion:reduce) { .focused { transform:none; } }
.localPhoto { position:absolute; }
.probe { width:1px; height:1px; opacity:0; }
.shade,.wordmark,.caption,.dots { position:absolute; pointer-events:none; }
.shade {
  top:0; right:0; bottom:0; left:0;
  background:linear-gradient(to bottom,rgba(28,20,13,.48),transparent 24%,transparent 47%,rgba(0,0,0,.62)),
    radial-gradient(ellipse at left 78%,rgba(28,20,13,.3),transparent 52%);
}
.wordmark,.caption,.guide { text-shadow:0 1px 6px rgba(0,0,0,.38); }
.wordmark { left:20px; filter:brightness(0) invert(1); }
.caption { left:20px; bottom:90px; font-family:var(--brand-serif); font-size:min(52rpx,30px); line-height:1.35; letter-spacing:.06em; }
.caption text { display:block; font-size:14px; letter-spacing:.12em; margin-top:8px; }
.dots { display:flex; align-items:center; gap:9px; left:20px; bottom:40px; font:14px/18px Georgia,serif; }
.track { width:23vw; height:2px; background:rgba(255,255,255,.4); }
.progress { height:100%; background:white; transition:width .55s ease; }
.guide { position:absolute; bottom:22px; right:20px; display:flex; align-items:center; justify-content:center; font-size:14px; letter-spacing:4rpx; padding:16px 0; }
.guide-pressed { opacity:.7; }
.down { width:8px; height:8px; margin-left:7px; border:solid white; border-width:0 1px 1px 0; transform:translateY(-2px) rotate(45deg); }
</style>
