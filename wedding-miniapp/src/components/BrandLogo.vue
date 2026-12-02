<script setup>
defineProps({ compact: Boolean })
</script>
<template>
  <view class="zhixi-brand" :class="{ compact }" aria-label="糖诗·美学">
    <image v-if="compact" class="zhixi-brand-image" src="/static/brand/tangshi-seal-transparent.png" mode="aspectFit" aria-label="糖诗·美学" />
    <image v-else class="zhixi-brand-image" src="/static/brand/tangshi-lockup-light-transparent.png" mode="aspectFit" aria-label="糖诗·美学" />
  </view>
</template>
<style scoped>
.zhixi-brand{display:flex;align-items:center;min-height:116rpx}
.zhixi-brand-image{width:330rpx;height:110rpx;display:block}
.zhixi-brand.compact{width:100%;height:100%;min-height:0}
.compact .zhixi-brand-image{width:100%;height:100%}
</style>
