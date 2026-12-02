<script setup>
import { inquiryStorage, navigation as platform } from '../../lib/platform'
import { ref, watch } from 'vue'
import { onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'
import { inquiryStatuses, inquiryNextSteps } from '../../lib/inquiries'
import { chinaTime } from '../../lib/domain'
import { book } from '../../lib/references'
import { viewService } from '../../lib/service-workflow'
const detail = ref(null), error = ref(''), loading = ref(false), submitted = ref(false)
let id = '', sequence = 0, mounted = true, ready = false
watch(() => session.generation, () => { sequence++; detail.value = null; error.value = ''; loading.value = false; submitted.value = false }, { flush: 'sync' })
async function load() {
  if (!session.token || !id) return
  const attempt = ++sequence, generation = session.generation
  loading.value = true; error.value = ''
  try { const data = await request(`/customer/inquiries/${id}`, 'GET', undefined, true); if (mounted && attempt === sequence && generation === session.generation) detail.value = data }
  catch (e) { if (mounted && attempt === sequence && generation === session.generation) error.value = e.code === 'INQUIRY_NOT_FOUND' ? '这份需求不存在或不属于当前账号，请返回我的需求查看。' : e.message }
  finally { if (mounted && attempt === sequence && generation === session.generation) loading.value = false }
}
async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
onLoad(options => { id = /^[1-9]\d*$/.test(options.id || '') ? options.id : ''; submitted.value = options.submitted === '1'; if (!id) error.value = '需求链接无效，请返回我的需求。'; else load(); ready = true })
onShow(() => { if (ready) load() })
onUnload(() => { mounted = false; sequence++ })
</script>
<template><view class="page">
  <view v-if="!session.token" class="empty">{{ session.notice || '登录后查看需求与沟通进度。' }}<button class="primary" @tap="signIn">微信登录</button></view>
  <view v-if="error && session.token" class="notice">{{ error }}<button v-if="id" class="link" :disabled="loading" @tap="load">重试</button></view>
  <view v-if="loading && !detail" class="empty">正在读取需求…</view>
  <template v-if="detail && session.token">
    <text class="eyebrow">YOUR REQUEST</text><text class="title">{{ submitted ? '需求已收到' : detail.serviceLabel }}</text><view v-if="submitted" class="notice">无需付款，你的需求已成功提交。可随时回到“需求”查看进度。</view>
    <text class="badge">{{ inquiryStatuses[detail.followStatus] || '处理中' }}</text>
    <view class="panel section"><view class="progress-heading"><text class="subtitle">接下来</text><button class="link" :disabled="loading" @tap="load">刷新进度</button></view><text class="terms">{{ inquiryNextSteps[detail.followStatus] }}</text><text v-if="detail.customerMessage" class="label section">团队最新消息</text><text v-if="detail.customerMessage" class="terms">{{ detail.customerMessage }}</text></view>
    <view class="service-entry section"><button class="primary" @tap="viewService(detail.id)">查看方案与服务安排</button><text class="muted">方案确认、档期核实、执行进度及改期售后集中在服务安排中查看。</text></view>
    <view class="panel section"><text class="subtitle">你的需求</text><view class="detail-line"><text>服务</text><text>{{ detail.serviceLabel }}</text></view><view class="detail-line"><text>联系人</text><text>{{ detail.contactName }}</text></view><view class="detail-line"><text>联系电话</text><text>{{ detail.contactPhone }}</text></view><view class="detail-line"><text>期望日期</text><text>{{ detail.eventDate || '日期待定' }}</text></view><view class="detail-line"><text>城市 / 场地</text><text>{{ detail.locationText || '待沟通' }}</text></view><text class="terms section">{{ detail.requirements || '其他需求待沟通补充' }}</text><text class="label section">参考作品</text><text v-for="work in detail.references || []" :key="work.id" class="muted">· {{ work.title }}</text><text v-if="!detail.references?.length" class="muted">未选择参考作品</text></view>
    <view class="panel"><text class="subtitle">沟通进度</text><view v-for="item in detail.history || []" :key="item.id" class="timeline-item"><text class="label">{{ inquiryStatuses[item.followStatus] || '进度更新' }}</text><text class="muted small">{{ chinaTime(item.createdAt) }}（北京时间）</text><text class="terms">{{ item.message || '进度已更新' }}</text></view><text v-if="!detail.history?.length" class="muted">需求已提交，后续沟通消息会显示在这里。</text></view>
    <text class="muted small wrap">需求编号 {{ detail.referenceCode }}</text><text class="muted small">提交于 {{ chinaTime(detail.createdAt) }}（北京时间）</text>
    <button v-if="['COMPLETED', 'INVALID'].includes(detail.followStatus)" class="secondary section" @tap="book()">提交新的需求</button>
  </template>
  <button class="secondary section" @tap="platform.switchTab({ url: '/pages/inquiries/index' })">返回我的需求</button>
</view></template>
<style scoped>.progress-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}.progress-heading .subtitle{margin:0}.progress-heading .link{flex-shrink:0;min-height:44px;padding:8px 0}.service-entry>.muted{margin-top:10px}.timeline-item{border-left:3rpx solid #ccd5c8;padding:12rpx 0 26rpx 24rpx;margin-top:18rpx}.timeline-item .terms{display:block;margin-top:12rpx}.terms{overflow-wrap:anywhere}</style>
