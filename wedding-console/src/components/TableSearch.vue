<script setup>
import { Search, X } from '@lucide/vue'

defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '搜索' },
  ariaLabel: { type: String, default: '搜索' },
})
const emit = defineEmits(['update:modelValue', 'input', 'clear', 'enter'])

function onInput(event) {
  emit('update:modelValue', event.target.value)
  emit('input', event)
}

function clear() {
  emit('update:modelValue', '')
  emit('clear')
}
</script>

<template>
  <div class="table-search">
    <Search :size="17" />
    <input
      :value="modelValue"
      type="text"
      :placeholder="placeholder"
      :aria-label="ariaLabel"
      @input="onInput"
      @keyup.enter="emit('enter')"
    />
    <button v-if="modelValue" type="button" class="table-search-clear" aria-label="清除搜索" title="清除" @click="clear">
      <X :size="15" />
    </button>
  </div>
</template>
