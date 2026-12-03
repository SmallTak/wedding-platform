<script setup>
import { Inbox } from '@lucide/vue'

defineProps({
  text: { type: String, default: '暂无数据' },
})
</script>

<template>
  <div class="empty-state" role="status">
    <Inbox :size="28" />
    <span>{{ text }}</span>
  </div>
</template>
