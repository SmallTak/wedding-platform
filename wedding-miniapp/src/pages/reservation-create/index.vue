<script setup>
import { inquiryStorage, navigation as platform } from '../../lib/platform'
import { computed, reactive, ref, watch } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { request, ensureLogin, notify, viewOrder, session } from '../../lib/api'
import { selections, toggleReference } from '../../lib/references'
import { money, dateToday } from '../../lib/domain'
import { legacyReservation, unknownLegacyRequest } from '../../lib/inquiries'
const defaults = { serviceId: '', contactName: '', contactPhone: '', eventDate: '', locationText: '', requirements: '' }
const form = reactive({ ...defaults })
const config = ref(null), services = ref([]), loading = ref(false), busy = ref(false), error = ref(''), accepted = ref(false)
const pending = ref(legacyReservation(inquiryStorage, session.user?.id))
const pendingKey = () => `wedding_reservation_submission_${session.user?.id}`
const unknownRequest = ref(unknownLegacyRequest(inquiryStorage)), lookupError = ref('')
let visible = true, active = true
onShow(() => { visible = true })
onHide(() => { visible = false })
onUnload(() => { active = false; visible = false })
async function findOldOrder() {
  if (busy.value) return
  busy.value = true; lookupError.value = ''
  try {
    await ensureLogin()
    const order = await request(`/customer/reservations/submissions/${unknownRequest.value}`, 'GET', undefined, true)
    if (active && visible) viewOrder(order.orderNo)
  } catch (e) { if (active) lookupError.value = e.status === 404 ? '当前账号未找到这笔旧预约，请切换原提交账号并核对预约记录。原提交快照仍保留在本机，不会重新创建或付款。' : e.message }
  finally { if (active) busy.value = false }
}
watch(() => session.generation, () => { pending.value = legacyReservation(inquiryStorage, session.user?.id); Object.assign(form, defaults, pending.value || {}); busy.value = false; accepted.value = Boolean(pending.value) }, { flush: 'sync' })
const selectedService = computed(() => services.value.find(s => s.id === form.serviceId))
const canSubmit = computed(() => Boolean(pending.value) && Boolean(session.token))
const pendingReferences = computed(() => (pending.value?.referenceIds || []).map(id => ({ id, title: `参考作品 #${id}` })))
async function load() { loading.value = true; error.value = ''; try { const [settings, home] = await Promise.all([request('/public/reservation-settings'), request('/public/home')]); config.value = settings; services.value = home.serviceGroups.flatMap(g => g.options); } catch (e) { error.value = e.message } finally { loading.value = false } }
onLoad(async options => { if (options.serviceId && !pending.value) form.serviceId = options.serviceId; if (pending.value) { for (const key of Object.keys(defaults)) form[key] = pending.value[key]; accepted.value = true } await load() })
async function submit() {
  if (busy.value || !canSubmit.value || !pending.value) return
  busy.value = true
  const recovering = Boolean(pending.value), owner = session.user?.id, generation = session.generation
  try {
    await ensureLogin()
    if (generation !== session.generation || owner !== session.user?.id || !pending.value) return
    uni.setStorageSync(pendingKey(), pending.value)
    const order = await request('/customer/reservations', 'POST', pending.value, true)
    if (generation !== session.generation || owner !== session.user?.id) return
    pending.value = null; uni.removeStorageSync(pendingKey()); uni.removeStorageSync('wedding_booking_submission'); uni.removeStorageSync('wedding_booking_submission_owner'); uni.removeStorageSync('wedding_booking_draft')
    if (active && visible) viewOrder(order.orderNo, !recovering)
  } catch (e) {
    if (generation !== session.generation || owner !== session.user?.id) return
    if (['VERSION_CONFLICT', 'REFERENCE_UNAVAILABLE', 'SERVICE_UNAVAILABLE', 'VALIDATION_ERROR'].includes(e.code)) error.value = '这笔旧提交无法恢复，请查看原预约订单或联系团队核对。原提交记录已保留，不会自动新建。'
    notify(e)
  } finally { if (generation === session.generation) busy.value = false }
}
</script>
<template><view class="page"><text class="eyebrow">PREVIOUS RESERVATION</text><text class="title">核对旧预约提交</text><text class="muted">此入口仅用于确认以前提交的付款预约，新需求请从“需求”提交。</text>
  <view v-if="unknownRequest && !pending" class="notice">本机保留了一份旧预约提交记录，无法确认所属账号。登录原账号后可查询是否已经生成订单，不会重新提交或扣款。<button class="primary" :disabled="busy" @tap="findOldOrder">查询当前账号的原订单</button><text v-if="lookupError" class="muted">{{ lookupError }}</text></view>
  <view v-else-if="!pending" class="notice">当前账号没有待恢复的预约提交。<button class="link" @tap="platform.navigateTo({ url: '/pages/orders/index' })">查看原预约订单</button></view>
  <view v-if="error" class="empty">{{ error }}<button class="secondary" @tap="load">重试</button></view><view v-else-if="loading" class="empty">正在加载预约信息…</view>
  <template v-if="config && pending"><view v-if="!canSubmit" class="notice">预约收款暂未开放，你可以先浏览作品并保存参考。</view><view v-if="pending" class="notice">上次提交结果尚待确认。重试会恢复同一笔预约，请先完成重试后再修改需求。</view>
    <view :class="{ 'form-disabled': busy || pending }"><view class="field"><text class="label">服务类型 *</text><picker :disabled="busy || !!pending" :range="services" range-key="label" @change="form.serviceId = services[Number($event.detail.value)].id"><view class="select">{{ selectedService?.label || '请选择需要的服务' }} ▾</view></picker></view>
    <view class="field"><text class="label">联系人 *</text><input :disabled="busy || !!pending" v-model="form.contactName" maxlength="100" placeholder="方便我们称呼你"/></view><view class="field"><text class="label">联系电话 *</text><input :disabled="busy || !!pending" v-model="form.contactPhone" type="number" maxlength="11" placeholder="请输入手机号"/></view>
    <view class="field"><text class="label">活动日期 *</text><picker :disabled="busy || !!pending" mode="date" :start="dateToday()" :value="form.eventDate" @change="form.eventDate = $event.detail.value"><view class="select">{{ form.eventDate || '选择期望日期' }} ▾</view></picker></view>
    <view class="field"><text class="label">活动城市 / 场地 *</text><input :disabled="busy || !!pending" v-model="form.locationText" maxlength="300" placeholder="如：杭州，场地待定"/></view><view class="field"><text class="label">预算与其他期待</text><textarea :disabled="busy || !!pending" v-model="form.requirements" maxlength="4000" placeholder="可以告诉我们预算范围、人数、喜欢的风格，或者任何想法。"/></view>
    <view class="field"><text class="label">原提交参考作品 · {{ pendingReferences.length }} / 12</text><view v-for="work in pendingReferences" :key="work.id" class="row spread panel"><text>{{ work.title }}</text></view><text v-if="!pendingReferences.length" class="muted">原提交未选择参考作品。</text></view></view>
    <view class="panel section"><text class="eyebrow">本次支付</text><text class="subtitle">{{ config.paymentLabel }}</text><text class="amount">{{ config.amountFen > 0 ? `¥ ${money(config.amountFen)}` : '金额待公布' }}</text><text class="muted">完整服务方案与总价需进一步沟通。</text><text class="subtitle section">收款及退改约定</text><text class="terms">{{ config.terms || '收款约定尚未公布，暂不可付款。' }}</text></view>
    <checkbox-group :class="{ 'form-disabled': busy || pending }" @change="accepted = $event.detail.value.includes('yes')"><label class="check-label"><checkbox :disabled="busy || !!pending" value="yes" :checked="accepted" color="#294e43"/><text>我已阅读并同意以上收款及退改约定</text></label></checkbox-group>
    <view class="sticky-actions"><button class="primary" :disabled="busy || !canSubmit" :loading="busy" @tap="submit">{{ !canSubmit ? '预约收款暂未开放' : pending ? '重试提交，恢复预约' : `提交预约并支付 ¥${money(config.amountFen)}` }}</button><text class="draft-note">付款前请核对日期、联系方式与收款约定。</text></view>
  </template>
</view></template>
