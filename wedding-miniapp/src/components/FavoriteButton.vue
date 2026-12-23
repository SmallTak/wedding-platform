<script setup>
import { computed } from 'vue'
import { favorites, isFavorite, setFavorite } from '../lib/favorites'

const props = defineProps({
  workId: { type: [Number, String], required: true },
  iconOnly: Boolean,
  removeOnly: Boolean,
})
const emit = defineEmits(['removed'])
const saved = computed(() => props.removeOnly || isFavorite(props.workId))
async function toggle() {
  const success = await setFavorite(props.workId, props.removeOnly ? false : undefined)
  if (success && props.removeOnly) emit('removed')
}
</script>

<template>
  <button class="favorite" :class="{ saved, compact: iconOnly }"
    :disabled="!!favorites.pending[workId]" :aria-label="saved ? '取消收藏' : '收藏作品'"
    hover-class="pressed" :hover-start-time="0" :hover-stay-time="80" @tap.stop="toggle">
    <image class="symbol" mode="aspectFit" :src="saved ? '/static/line/heart-filled.svg' : '/static/line/heart.svg'" />
    <text v-if="!iconOnly">{{ removeOnly ? '取消收藏' : saved ? '已收藏' : '收藏作品' }}</text>
  </button>
</template>

<style scoped>
.favorite {
  display:flex; align-items:center; justify-content:center; gap:6px;
  min-width:44px; height:44px; margin:0; padding:0 6px;
  background:transparent; color:#695e58; font-size:14px;
  font-weight:400; line-height:1.4; white-space:nowrap;
}
.compact { width:44px; justify-content:flex-end; padding:0 3px 0 0; }
.saved { color:#ad4057; }
.symbol { width:21px; height:21px; transition:transform .15s ease-out; }
.pressed .symbol { transform:scale(.86); }
</style>
