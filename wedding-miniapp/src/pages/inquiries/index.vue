<script setup>
import { navigation as platform } from '../../lib/platform'
import { ref, watch } from 'vue'
import { onShow, onReachBottom, onUnload } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { inquiryStatuses, inquiryNextSteps, viewInquiry } from '../../lib/inquiries'
import { book } from '../../lib/references'
const items = ref([]), page = ref(0), pages = ref(0), loading = ref(false), error = ref('')
let sequence = 0, mounted = true
watch(() => session.generation, () => { sequence++; items.value = []; page.value = 0; pages.value = 0; loading.value = false; error.value = '' }, { flush: 'sync' })
async function load(reset = true) {
  if (!session.token || (loading.value && !reset)) return
  const attempt = reset ? ++sequence : sequence, generation = session.generation
  if (reset) { page.value = 0; items.value = [] }
  loading.value = true; error.value = ''
  try {
    const result = await request(`/customer/inquiries?page=${page.value}&size=15`, 'GET', undefined, true)
    if (!mounted || attempt !== sequence || generation !== session.generation) return
    items.value = reset ? result.content : [...items.value, ...result.content]; pages.value = result.totalPages; page.value++
  } catch (e) { if (mounted && attempt === sequence && generation === session.generation) error.value = e.message }
  finally { if (mounted && attempt === sequence && generation === session.generation) loading.value = false }
}
async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
onShow(() => load())
onReachBottom(() => { if (page.value < pages.value) load(false) })
onUnload(() => { mounted = false; sequence++ })
</script>
<template><view class="page"><text class="eyebrow">MY REQUESTS</text><view class="inquiries-heading"><text class="title">我的需求</text><button v-if="session.token && items.length" class="link new-inquiry" @tap="book()">提交新的需求</button></view><text class="muted">从想法到安排，每一步沟通都能在这里查看。</text>
  <button v-if="!session.token || !items.length" :class="[session.token ? 'primary' : 'secondary', 'section']" @tap="book()">提交新的需求</button>
  <view v-if="!session.token" class="empty">{{ session.notice || '登录后查看已提交的需求与沟通进度。' }}<button class="primary" @tap="signIn">微信登录</button></view>
  <template v-else><view class="section-head section"><text class="muted">我的沟通记录</text><button class="link" :disabled="loading" @tap="load()">刷新</button></view>
    <view v-for="item in items" :key="item.id" class="panel" @tap="viewInquiry(item.id)"><view class="row spread"><text class="subtitle">{{ item.serviceLabel }}</text><text class="badge">{{ inquiryStatuses[item.followStatus] || '处理中' }}</text></view><text class="muted">{{ item.eventDate || '日期待定' }} · {{ item.locationText || '场地待沟通' }}</text><text class="terms section">{{ item.customerMessage || inquiryNextSteps[item.followStatus] }}</text><text class="link">查看进度与消息 →</text></view>
    <view v-if="error" class="notice">{{ error }}<button class="link" @tap="load(!items.length)">重试</button></view><view v-else-if="loading" class="empty">正在读取需求…</view><view v-else-if="!items.length" class="empty">还没有需求，日期和场地未定也可以先聊聊。</view><button v-if="!loading && page < pages" class="secondary" @tap="load(false)">加载更多需求</button>
  </template>
</view></template>
<style scoped>.inquiries-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;margin:14rpx 0 22rpx}.inquiries-heading .title{flex:1;min-width:0;margin:0}.inquiries-heading .new-inquiry{flex-shrink:0;min-height:44px;padding:8px 0;font-size:14px;white-space:nowrap}.row{flex-wrap:wrap}.row .subtitle{min-width:0;overflow-wrap:anywhere}.terms.section{margin-top:20rpx}</style>
