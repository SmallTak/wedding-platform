<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Heart } from '@lucide/vue'
import { useCustomerFavoritesStore } from '../stores/customerFavorites'

const props = defineProps({
  collectionId: { type: [Number, String], required: true },
  variant: { type: String, default: 'overlay' }, // overlay: 卡片角标 | inline: 详情页按钮
  showLabel: { type: Boolean, default: false },
})

const router = useRouter()
const route = useRoute()
const favorites = useCustomerFavoritesStore()

const favorited = computed(() => favorites.isFavorite(props.collectionId))
const busy = computed(() => Boolean(favorites.pending[Number(props.collectionId)]))

/**
 * 点击收藏按钮：阻止冒泡与默认跳转后切换收藏；未登录时跳登录页并带回跳地址。
 * @param {Event} event 点击事件
 */
async function onToggle(event) {
  event.preventDefault()
  event.stopPropagation()
  const result = await favorites.toggle(props.collectionId)
  if (result.needLogin) {
    router.push({ name: 'customer-login', query: { redirect: route.fullPath } })
  }
}
</script>

<template>
  <button
    type="button"
    :class="['favorite-button', `favorite-button-${variant}`, { saved: favorited }]"
    :disabled="busy"
    :aria-label="favorited ? '取消收藏' : '收藏作品'"
    :aria-pressed="favorited"
    :title="favorited ? '取消收藏' : '收藏作品'"
    @click="onToggle"
  >
    <Heart :size="variant === 'inline' ? 17 : 16" :fill="favorited ? 'currentColor' : 'none'" />
    <span v-if="showLabel">{{ favorited ? '已收藏' : '收藏' }}</span>
  </button>
</template>
