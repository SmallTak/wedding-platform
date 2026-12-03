<script setup>
import lockupLightBg from '../assets/brand/tangshi-lockup-light-transparent.png'
import lockupDarkBg from '../assets/brand/tangshi-lockup-dark-horizontal.png'
import sealMark from '../assets/brand/tangshi-seal-transparent.png'

defineProps({
  light: {
    type: Boolean,
    default: false,
  },
  compact: {
    type: Boolean,
    default: false,
  },
})
</script>

<template>
  <span :class="['brand-lockup', { 'is-compact': compact, 'is-light': light }]" role="img" aria-label="糖诗美学">
    <img class="tangshi-logo-img" :src="light ? lockupDarkBg : lockupLightBg" alt="" />
    <img class="tangshi-logo-seal" :src="sealMark" alt="" />
  </span>
</template>

<style scoped>
.tangshi-logo-img {
  height: 40px;
  width: auto;
  max-width: 100%;
  display: block;
}
.tangshi-logo-seal {
  height: 40px;
  width: auto;
  display: none;
}
.is-compact .tangshi-logo-img { display: none; }
.is-compact .tangshi-logo-seal { display: block; }
</style>
