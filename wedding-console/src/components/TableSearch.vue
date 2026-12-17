<script setup>
import { ref } from 'vue'
import { Search, X } from '@lucide/vue'

defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '搜索' },
  ariaLabel: { type: String, default: '搜索' },
})
const field = ref(null)
const emit = defineEmits(['update:modelValue', 'input', 'clear', 'enter'])

/**
 * 搜索框输入：同步 v-model 值并把原生 input 事件透传给父组件（供防抖搜索）。
 * @param {Event} event 输入事件
 */
function onInput(event) {
  emit('update:modelValue', event.target.value)
  emit('input', event)
}

/**
 * 清空搜索框并通知父组件已清除。
 */
function clear() {
  emit('update:modelValue', '')
  emit('clear')
  field.value?.focus()
}
</script>

<template>
  <div class="table-search">
    <Search :size="17" aria-hidden="true" />
    <input
      ref="field"
      enterkeyhint="search"
      :value="modelValue"
      type="text"
      :placeholder="placeholder"
      :aria-label="ariaLabel"
      @input="onInput"
      @keydown.esc="modelValue && !$event.isComposing && clear()"
      @keyup.enter="!$event.isComposing && emit('enter')"
    />
    <button v-if="modelValue" type="button" class="table-search-clear" aria-label="清除搜索" title="清除" @click="clear">
      <X :size="15" />
    </button>
  </div>
</template>
