<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import BrandLogo from './BrandLogo.vue'
import { homeHeaderLayout } from '../lib/home-header'

const layout = ref(homeHeaderLayout())
const statusPadding = ref('env(safe-area-inset-top, 0px)')
function measure() {
  let info = {}, capsule = null
  try { info = uni.getWindowInfo ? uni.getWindowInfo() : uni.getSystemInfoSync() } catch { /* Use the fallback layout. */ }
  // #ifdef MP-WEIXIN
  try { capsule = uni.getMenuButtonBoundingClientRect() } catch { /* Some tools report no capsule. */ }
  info.statusBarHeight = Number.isFinite(info.statusBarHeight) ? info.statusBarHeight : 20
  // #endif
  layout.value = homeHeaderLayout(info, capsule)
  // #ifdef MP-WEIXIN
  statusPadding.value = `${layout.value.statusHeight}px`
  // #endif
}
measure()
onMounted(() => { uni.onWindowResize?.(measure) })
onBeforeUnmount(() => { uni.offWindowResize?.(measure) })
</script>
<template>
  <view class="home-header" :style="{ paddingTop: statusPadding }">
    <view class="home-header-row" :style="{ height: `${layout.rowHeight}px`, paddingTop: `${layout.logoTop}px`, paddingLeft: `${layout.gutter}px` }">
      <view class="home-header-logo" :style="{ width: `${layout.logoWidth}px`, height: `${layout.logoHeight}px` }"><BrandLogo compact /></view>
    </view>
  </view>
</template>
<style scoped>
.home-header{position:sticky;top:0;z-index:20;background:#f7f5ee}
.home-header-row{box-sizing:border-box}
</style>
