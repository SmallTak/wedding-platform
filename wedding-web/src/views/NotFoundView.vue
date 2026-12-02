<script setup>
import { ArrowLeft } from '@lucide/vue'
import BrandLogo from '../components/BrandLogo.vue'
</script>

<template>
  <div class="site-shell">
    <header class="site-header detail-header">
      <RouterLink class="brand" to="/" aria-label="糖诗美学首页"><BrandLogo /></RouterLink>
      <RouterLink class="detail-back-link" to="/"><ArrowLeft :size="17" />返回首页</RouterLink>
    </header>
    <main class="detail-state not-found-state">
      <p class="section-kicker">404</p>
      <h1>页面暂时找不到了</h1>
      <p>链接可能已变更。<br />回到首页，继续寻找喜欢的作品。</p>
      <RouterLink class="text-link state-retry" to="/">返回首页 <ArrowLeft :size="16" /></RouterLink>
    </main>
  </div>
</template>
