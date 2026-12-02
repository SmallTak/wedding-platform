<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { inquiryApi } from '../api/operations'
import { inquiryReferences, followUpLabel, isFollowUpOverdue } from '../utils/inquiries'
import { apiErrorMessage } from '../utils/content'

const data = ref(null)
const loading = ref(false)
const error = ref('')
let requestSequence = 0
const groups = computed(() => data.value ? [
  { key: 'NEW', title: '新咨询', note: '尚未开始跟进', action: 'follow', ...data.value.newInquiries },
  { key: 'FOLLOW_UP', title: '待跟进', note: '已联系或跟进中的咨询', action: 'follow', ...data.value.followUps },
  { key: 'VISIT', title: '勘场待办', note: '待安排、已到期及未来 7 天 · 北京时间', action: 'visit', ...data.value.siteVisits },
] : [])
onMounted(load)
onUnmounted(() => { requestSequence++ })
async function load() {
  const sequence = ++requestSequence
  loading.value = true
  error.value = ''
  try {
    const response = await inquiryApi.tasks()
    if (sequence === requestSequence) data.value = response.data
  } catch (failure) {
    if (sequence === requestSequence) error.value = apiErrorMessage(failure, '咨询待办加载失败，请重试')
  } finally {
    if (sequence === requestSequence) loading.value = false
  }
}
function visitLabel(lead) {
  if (lead.siteVisitStatus === 'REQUESTED' || !lead.siteVisitAt) return '待安排'
  // Server timestamps without offsets are Beijing wall-clock times.
  const asInstant = value => /(?:Z|[+-]\d{2}:\d{2})$/.test(value) ? value : `${value}+08:00`
  const due = Date.parse(asInstant(lead.siteVisitAt)) <= Date.parse(asInstant(data.value.generatedAt))
  return `${due ? '已到期' : '未来 7 天'} · ${lead.siteVisitAt.replace('T', ' ').slice(0, 16)}`
}
</script>

<template>
  <section class="dashboard-section inquiry-tasks" aria-labelledby="inquiry-tasks-title" :aria-busy="loading">
    <div class="tasks-heading">
      <div><h2 id="inquiry-tasks-title">咨询与勘场待办</h2><p>每类显示前 5 条，数量为全部符合条件的咨询。</p></div>
      <button class="secondary-command" type="button" :disabled="loading" @click="load">{{ loading ? '正在刷新' : '刷新待办' }}</button>
    </div>
    <p v-if="error" class="tasks-error" role="alert">{{ error }} <button type="button" :disabled="loading" @click="load">重试</button></p>
    <p v-else-if="!data" role="status">正在读取咨询待办…</p>
    <div v-else class="tasks-grid">
      <section v-for="group in groups" :key="group.key" class="task-group" :aria-label="group.title">
        <div class="task-title"><h3>{{ group.title }}</h3><strong>{{ group.total }}</strong></div>
        <p class="task-note">{{ group.note }}</p>
        <ul v-if="group.items.length">
          <li v-for="lead in group.items" :key="lead.id">
            <strong>{{ lead.name }}</strong>
            <span>{{ lead.serviceLabel || lead.serviceNeeds }}</span>
            <span>{{ lead.assignedAdminName || '未分配负责人' }}</span>
            <span v-for="(reference, index) in inquiryReferences(lead)" :key="`${reference.id}-${index}`">参考作品：{{ reference.title }}</span>
            <span v-if="lead.nextAction">下一步：{{ lead.nextAction }}</span>
            <span v-if="lead.nextFollowUpAt">{{ isFollowUpOverdue(lead, Date.parse(data.generatedAt)) ? '已逾期 · ' : '' }}跟进：{{ followUpLabel(lead.nextFollowUpAt) }}（北京时间）</span>
            <span v-if="group.key === 'VISIT'">{{ visitLabel(lead) }}</span>
            <RouterLink :to="{ name: 'inquiries', query: { leadId: String(lead.id), action: group.action } }" :aria-label="`${group.action === 'visit' ? '安排勘场' : '跟进'}：${lead.name}`">{{ group.action === 'visit' ? '安排勘场' : '跟进' }}</RouterLink>
          </li>
        </ul>
        <p v-else class="task-empty">暂无{{ group.title }}</p>
        <RouterLink class="task-all" :to="{ name: 'inquiries', query: { task: group.key } }">查看全部{{ group.title }}</RouterLink>
      </section>
    </div>
  </section>
</template>

<style scoped>
.inquiry-tasks { min-width: 0; }
.tasks-heading, .task-title { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.tasks-heading h2, .task-title h3 { margin: 0; }
.tasks-heading p, .task-note, .task-empty { font-size: 13px; line-height: 1.6; color: #6c746e; }
.tasks-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; margin-top: 20px; }
.task-group { min-width: 0; padding: 18px; border: 1px solid #e2e7df; border-radius: 12px; }
.task-title strong { font-size: 24px; }
.task-group ul { margin: 0; padding: 0; list-style: none; }
.task-group li { display: grid; gap: 6px; min-width: 0; padding: 14px 0; border-bottom: 1px solid #edf0e9; overflow-wrap: anywhere; font-size: 13px; }
.task-group li > span { color: #6c746e; line-height: 1.5; }
.task-group a, .tasks-error button { display: inline-flex; align-items: center; min-height: 44px; color: #315b49; text-underline-offset: 4px; }
.task-all { margin-top: 12px; }
.tasks-error { color: #984339; }
.tasks-error button { border: 0; background: transparent; text-decoration: underline; cursor: pointer; }
.inquiry-tasks a:focus-visible, .inquiry-tasks button:focus-visible { outline: 2px solid #315b49; outline-offset: 3px; }
@media (max-width: 1100px) { .tasks-grid { grid-template-columns: 1fr; } }
</style>
