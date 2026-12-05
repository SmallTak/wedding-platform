<script setup>
import { computed } from 'vue'
import { ChevronDown } from '@lucide/vue'

const props = defineProps({
  label: { type: String, required: true },
  actions: { type: Array, default: () => [] },
  note: { type: String, default: '' },
  busy: { type: Boolean, default: false },
})

const available = computed(() => props.actions.filter((action) => action.visible !== false))
const primary = computed(() => available.value.find((action) => action.primary)
  || (available.value.length === 1 && !available.value[0].danger ? available.value[0] : null))
const secondary = computed(() => {
  const actions = available.value.filter((action) => action !== primary.value)
  return [...actions.filter((action) => !action.danger), ...actions.filter((action) => action.danger)]
})

/**
 * 执行指定行操作（按 key 查找），忙碌或该操作禁用时忽略点击。
 * @param {string} key 操作标识
 */
function runAction(key) {
  const action = available.value.find((item) => item.key === key)
  if (action && !props.busy && !action.disabled) action.onClick()
}
</script>

<template>
  <div class="row-commands managed-row-actions" data-label="操作" :aria-busy="busy">
    <button
      v-if="primary"
      class="row-primary-command"
      type="button"
      :aria-label="primary.label"
      :title="primary.label"
      :disabled="busy || primary.disabled"
      @click="runAction(primary.key)"
    >
      <component :is="primary.icon" v-if="primary.icon" :size="16" aria-hidden="true" />
      <span>{{ primary.shortLabel || primary.label }}</span>
    </button>
    <el-dropdown
      v-if="secondary.length"
      trigger="click"
      placement="bottom-end"
      popper-class="row-actions-popover"
      :persistent="false"
      :disabled="busy"
      @command="runAction"
    >
      <button class="row-more-command" type="button" :aria-label="`${label}的更多操作`" :aria-busy="busy" :disabled="busy">
        <span>更多</span><ChevronDown :size="14" aria-hidden="true" />
      </button>
      <template #dropdown>
        <el-dropdown-menu :aria-label="`${label}的操作`">
          <li v-if="note" class="row-actions-note" role="presentation">{{ note }}</li>
          <el-dropdown-item
            v-for="(action, index) in secondary"
            :key="action.key"
            :command="action.key"
            :icon="action.icon"
            :disabled="busy || action.disabled"
            :divided="index > 0 && action.danger && !secondary[index - 1].danger"
            :class="{ 'row-danger-action': action.danger }"
          >{{ action.label }}</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
    <span v-if="!available.length" class="row-actions-empty">暂无操作</span>
  </div>
</template>
