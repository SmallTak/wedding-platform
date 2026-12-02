<script setup>
defineProps({ title: String, description: String, loading: Boolean, error: String })
defineEmits(['retry'])
</script>

<template>
  <section class="business-section" :aria-busy="loading">
    <header>
      <div><h2>{{ title }}</h2><p v-if="description">{{ description }}</p></div>
      <slot name="actions" />
    </header>
    <div v-if="error" class="business-error" role="alert">{{ error }} <button type="button" :disabled="loading" @click="$emit('retry')">重新读取</button></div>
    <p v-if="loading" role="status">正在读取…</p>
    <slot v-else />
  </section>
</template>

<style scoped>
.business-section { min-width: 0; padding: 24px; border: 1px solid #e2e7df; border-radius: 14px; background: white; }
header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; margin-bottom: 20px; }
h2 { margin: 0; font-size: 19px; }
header p { margin: 8px 0 0; color: #6c746e; font-size: 13px; line-height: 1.7; }
.business-error { padding: 12px; color: #984339; background: #fff5f2; border-radius: 8px; overflow-wrap: anywhere; }
.business-error button { border: 0; background: transparent; color: inherit; text-decoration: underline; cursor: pointer; min-height: 44px; }
@media (max-width: 600px) { .business-section { padding: 18px; } }
</style>
