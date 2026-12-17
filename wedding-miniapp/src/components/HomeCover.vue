<script setup>
import { computed, ref, watch } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
import { media } from '../lib/api'

const props = defineProps({ photos: Array })
defineEmits(['explore'])
const current = ref(0)
const visible = ref(true)
const failed = ref([])
const info = uni.getSystemInfoSync()
let top = (info.statusBarHeight || 0) + 14
// #ifdef MP-WEIXIN
top = uni.getMenuButtonBoundingClientRect().top
// #endif
onShow(() => { visible.value = true })
onHide(() => { visible.value = false })
watch(() => props.photos, (photos, previous) => {
  if (failed.value.length || photos?.[current.value]?.photoId !== previous?.[current.value]?.photoId) {
    current.value = 0
  }
  failed.value = []
})

const slides = computed(() => (props.photos || []).slice(0, 5).map(photo => ({
  id: photo.photoId,
  collection: photo.collectionId,
  src: media(photo.previewUrl) || media(photo.thumbnailUrl),
  position: (photo.focalX ?? 50) + '% ' + (photo.focalY ?? 50) + '%',
})).filter(item => item.src && !failed.value.includes(item.id)))

function discard(id) {
  failed.value.push(id)
  current.value = 0
}
function open(id) {
  if (id) uni.navigateTo({ url: '/pages/detail/index?id=' + id })
}
</script>

<template>
  <view class="cover">
    <swiper v-if="slides.length" class="slides" :current="current" :circular="slides.length > 1"
      :autoplay="visible && slides.length > 1" :interval="6000" :duration="550"
      @change="current = $event.detail.current">
      <swiper-item v-for="slide in slides" :key="slide.id" @tap="open(slide.collection)">
        <view class="photo" :style="{ backgroundImage: 'url(' + slide.src + ')', backgroundPosition: slide.position }">
          <image class="probe" :src="slide.src" @error="discard(slide.id)" />
        </view>
      </swiper-item>
    </swiper>
    <image v-else class="photo" mode="aspectFill" src="/static/brand/cover.jpg" />
    <view class="shade" />
    <view class="wordmark" :style="{ top: top + 'px' }">糖诗美学<text>TANGSHI</text></view>
    <view class="caption">重要场合<view>找糖诗</view><text>糖诗一站式变美空间</text></view>
    <view class="guide" @tap="$emit('explore')" role="button">
      <view v-if="slides.length > 1" class="dots">
        <view v-for="(slide, i) in slides" :key="slide.id" class="dot" :class="{ active: i === current }" />
      </view>
      探索项目 <view class="down" />
    </view>
  </view>
</template>

<style scoped>
.cover { position:relative; height:100vh; background:#252525; color:white; line-height:1.3; }
/* #ifdef H5 */
.cover { height:calc(100vh - var(--window-bottom)); height:calc(100dvh - var(--window-bottom)); }
/* #endif */
.slides,.photo { width:100%; height:100%; background-size:cover; }

.probe { width:1px; height:1px; opacity:0; }
.shade,.wordmark,.caption { position:absolute; pointer-events:none; text-shadow:0 1px 8px #0005; }
.shade { inset:0; background:linear-gradient(#0008,transparent 23%,transparent 47%,#0005 70%,#0009),linear-gradient(50deg,#0006,transparent 48%); }
.wordmark { left:6%; font-size:38rpx; letter-spacing:6rpx; }
.wordmark text { display:block; font:19rpx Georgia,serif; letter-spacing:9rpx; margin-top:5rpx; }
.caption { left:6%; bottom:17%; font-size:min(64rpx,8vh); letter-spacing:7rpx; }
.caption text { display:block; font-size:26rpx; letter-spacing:4rpx; margin-top:20rpx; }
.guide { position:absolute; bottom:1%; left:20%; width:60%; text-align:center; font-size:25rpx; letter-spacing:4rpx; padding:20px 0; }
.down { display:inline-block; width:9px; height:9px; border:solid white; border-width:0 1px 1px 0; transform:translateY(-3px) rotate(45deg); }
.dots { display:flex; justify-content:center; margin-bottom:16px; }
.dot { background:#ffffff65; height:3px; width:16px; margin:0 3px; border-radius:3px; }
.active { width:26px; background:white; }
</style>
