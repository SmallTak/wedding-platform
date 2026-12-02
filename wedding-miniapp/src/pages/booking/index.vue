<script setup>
import { inquiryStorage, navigation as platform } from '../../lib/platform'
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { request, ensureLogin, notify, session } from '../../lib/api'
import { selections, toggleReference } from '../../lib/references'
import { requestId } from '../../lib/domain'
import { inquiryToday, inquiryDefaults, inquiryErrors, inquiryStore, viewInquiry } from '../../lib/inquiries'
const store = inquiryStore(inquiryStorage)
const form = reactive(inquiryDefaults()), errors = ref({}), services = ref([]), loading = ref(false), loadError = ref(''), submitError = ref(''), busy = ref(false)
const pending = ref(null), sourceNotice = ref(''), selectedService = computed(() => services.value.find(item => item.id === form.serviceId))
const selectedServiceIndex = computed(() => Math.max(0, services.value.findIndex(item => item.id === form.serviceId)))
const referenceList = computed(() => pending.value
  ? pending.value.referenceIds.map(id => ({ id, title: store.pendingReferences(owner).find(item => item.id === id)?.title || `参考作品 #${id}（已随这次提交保存）` }))
  : selections.items)
let owner = session.user?.id ?? null, hydrating = false, visible = true, sequence = 0, mounted = true
function prefill() {
  if (pending.value) return
  if (!form.contactPhone) form.contactPhone = session.user?.contactPhone || ''
  if (!form.locationText) form.locationText = session.user?.city || ''
}
function hydrate(nextOwner, guestDraft = null) {
  hydrating = true; owner = nextOwner
  pending.value = store.pending(owner)
  const saved = pending.value || store.draft(owner) || guestDraft || {}
  for (const key of Object.keys(inquiryDefaults())) form[key] = saved[key] ?? ''
  errors.value = {}; submitError.value = ''; busy.value = false
  hydrating = false; prefill()
}
hydrate(owner)
watch(form, () => { if (!hydrating && !pending.value) store.saveDraft(owner, form) }, { deep: true, flush: 'sync' })
watch(() => session.user?.id ?? null, (nextOwner, previousOwner) => {
  sequence++
  const guestDraft = previousOwner == null && nextOwner != null ? { ...form } : null
  hydrate(nextOwner, guestDraft)
  if (guestDraft) { store.saveDraft(nextOwner, form); store.clearDraft(null) }
}, { flush: 'sync' })
watch(() => session.generation, () => { sequence++; busy.value = false }, { flush: 'sync' })
watch(() => session.user, prefill)
async function load() {
  loading.value = true; loadError.value = ''
  try { const home = await request('/public/home'); if (mounted) services.value = home.serviceGroups.flatMap(group => group.options) }
  catch (e) { if (mounted) loadError.value = '服务类型暂未加载，请重试。已填写内容会保留。' }
  finally { if (mounted) loading.value = false }
}
async function addSource(id) {
  if (!/^[1-9]\d*$/.test(id || '') || pending.value || busy.value) return
  const attempt = sequence, generation = session.generation
  const current = () => mounted && attempt === sequence && generation === session.generation && !pending.value && !busy.value
  try {
    const detail = await request(`/public/mini/collections/${id}`)
    if (!current()) return
    if (!selections.items.some(item => item.id === detail.collection.id)) {
      if (selections.items.length >= 12) { sourceNotice.value = `已有 12 份参考，请先移除一份，再点击“加入当前作品”：${detail.collection.title}`; sourceWork.value = detail.collection; return }
      toggleReference(detail.collection)
    }
  } catch { if (current()) sourceNotice.value = '这份参考作品暂不可用，可以继续填写需求或返回选择其他作品。' }
}
const sourceWork = ref(null)
function includeSource() { if (pending.value || busy.value || !sourceWork.value) return; try { toggleReference(sourceWork.value); sourceWork.value = null; sourceNotice.value = '' } catch (e) { sourceNotice.value = e.message } }
onLoad(async options => { if (options.serviceId && !pending.value) form.serviceId = options.serviceId; await load(); if (options.sourceId && !pending.value) await addSource(options.sourceId) })
onShow(() => { visible = true; prefill() })
onHide(() => { visible = false })
onUnload(() => { visible = false; mounted = false; sequence++ })
async function focusError() {
  await nextTick()
  const field = Object.keys(errors.value)[0]
  if (field) uni.pageScrollTo({ selector: `#inquiry-${field}`, duration: 200 })
}
async function signIn() { try { await ensureLogin(); prefill() } catch (e) { notify(e) } }
async function submit() {
  if (busy.value) return
  if (!session.token) { await signIn(); return }
  errors.value = pending.value ? {} : inquiryErrors(form, inquiryToday())
  if (Object.keys(errors.value).length) return focusError()
  const currentOwner = session.user.id, generation = session.generation, attempt = ++sequence
  const current = () => mounted && attempt === sequence && generation === session.generation && String(session.user?.id) === String(currentOwner)
  busy.value = true; submitError.value = ''
  try {
    await ensureLogin()
    if (!current()) return
    if (!pending.value) {
      pending.value = { ...form, contactName: form.contactName.trim(), contactPhone: form.contactPhone.trim(), eventDate: form.eventDate || null, locationText: form.locationText.trim(), requirements: form.requirements.trim(), referenceIds: selections.items.map(work => work.id), requestId: requestId() }
      store.savePending(currentOwner, pending.value, selections.items)
    }
    const result = await request('/customer/inquiries', 'POST', pending.value, true)
    // A confirmed response clears only its original account's snapshot, even after leaving.
    if (current()) {
      store.clearPending(currentOwner); store.clearDraft(currentOwner); pending.value = null
      hydrating = true; Object.assign(form, inquiryDefaults()); hydrating = false; prefill()
      if (visible) viewInquiry(result.id, true)
    }
  } catch (e) {
    if (!current()) return
    if (['SERVICE_UNAVAILABLE', 'REFERENCE_UNAVAILABLE', 'INVALID_REFERENCES', 'VALIDATION_ERROR'].includes(e.code)) {
      store.clearPending(currentOwner); pending.value = null
      submitError.value = e.code === 'SERVICE_UNAVAILABLE' ? '所选服务已调整，请重新选择服务后提交。' : e.code === 'REFERENCE_UNAVAILABLE' ? '部分参考作品已无法使用，请移除或重新选择后提交。' : e.message
      if (e.code === 'SERVICE_UNAVAILABLE') form.serviceId = ''
      await load()
    } else submitError.value = '提交结果尚未确认。请重试以查询并恢复同一份需求，或前往“我的需求”查看；请勿重复新建。'
  } finally { if (current()) busy.value = false }
}
</script>
<template><view class="page">
  <text class="eyebrow">LET US KNOW YOUR PLAN</text><text class="title">先说说你的想法。</text>
  <text class="muted">提交需求无需付款，日期和场地可以待定。我们会联系你沟通方案，再确认具体安排。</text>
  <view v-if="loadError" class="notice">{{ loadError }}<button class="link" :disabled="loading" @tap="load">重新加载服务</button></view>
  <view v-if="pending" class="notice">这份需求正在确认提交结果，暂时保留原内容，避免重复创建。</view>
  <view :class="{ 'form-disabled': busy || pending }">
    <view id="inquiry-serviceId" class="field"><text class="label">需要的服务 *</text><picker :value="selectedServiceIndex" :range="services" range-key="label" :disabled="loading || busy || !!pending" @change="form.serviceId = services[Number($event.detail.value)].id; errors.serviceId = ''"><view class="select">{{ selectedService?.label || (loading ? '正在加载服务…' : '请选择需要的服务') }} ▾</view></picker><text v-if="errors.serviceId" class="field-error">{{ errors.serviceId }}</text></view>
    <view id="inquiry-contactName" class="field"><text class="label">怎么称呼你 *</text><input :disabled="busy || !!pending" v-model="form.contactName" maxlength="100" placeholder="方便我们称呼你" @input="errors.contactName = ''"/><text v-if="errors.contactName" class="field-error">{{ errors.contactName }}</text></view>
    <view id="inquiry-contactPhone" class="field"><text class="label">联系电话 *</text><input :disabled="busy || !!pending" v-model="form.contactPhone" type="number" maxlength="11" placeholder="请输入手机号" @input="errors.contactPhone = ''"/><text v-if="errors.contactPhone" class="field-error">{{ errors.contactPhone }}</text></view>
    <view id="inquiry-eventDate" class="field"><view class="field-heading"><text class="label">期望日期 · 可待定</text><button v-if="form.eventDate" :disabled="busy || !!pending" class="link field-action" @tap="form.eventDate = ''; errors.eventDate = ''">改为日期待定</button></view><picker :disabled="busy || !!pending" mode="date" :start="inquiryToday()" :value="form.eventDate" @change="form.eventDate = $event.detail.value; errors.eventDate = ''"><view class="select">{{ form.eventDate || '日期待定，先沟通方案' }} ▾</view></picker><text v-if="errors.eventDate" class="field-error">{{ errors.eventDate }}</text></view>
    <view class="field"><text class="label">活动城市 / 场地 · 可待定</text><input :disabled="busy || !!pending" v-model="form.locationText" maxlength="300" placeholder="如：杭州，场地待定"/></view>
    <view class="field"><text class="label">预算与其他期待 · 选填</text><textarea :disabled="busy || !!pending" v-model="form.requirements" maxlength="4000" placeholder="喜欢的风格、预算、人数，或者任何想法。"/></view>
    <view class="field"><text class="label">参考作品 · {{ referenceList.length }} / 12</text><view v-for="work in referenceList" :key="work.id" class="row spread panel"><text>{{ work.title }}</text><button v-if="!pending" :disabled="busy || !!pending" class="link" @tap="toggleReference(work)">移除</button></view><text v-if="!referenceList.length" class="muted">没有参考也可以提交，之后再一起讨论。</text></view>
    <view v-if="sourceNotice" class="notice">{{ sourceNotice }}<button v-if="sourceWork" :disabled="busy || !!pending" class="link" @tap="includeSource">加入当前作品</button></view>
  </view>
  <view v-if="submitError" class="notice" role="alert">{{ submitError }}</view>
  <view class="sticky-actions"><button class="primary" :disabled="busy || loading" :loading="busy" @tap="submit">{{ !session.token ? '微信登录后提交需求' : pending ? '重试，恢复这份需求' : '免费提交需求' }}</button><text class="draft-note">提交后可在“需求”查看进度；档期与报价需双方进一步确认。</text></view>
  <view class="related-links"><button class="link" @tap="platform.switchTab({ url: '/pages/inquiries/index' })">查看我的需求</button></view>
</view></template>
<style scoped>
.field-error{display:block;color:#a04432;font-size:14px;margin-top:12rpx}.panel>text{min-width:0;overflow-wrap:anywhere}.panel>.link{flex:0 0 auto}.field-error:empty{display:none}
.field-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;min-height:44px;margin-bottom:8px}
.field-heading .label{margin:0;min-width:0}
.field-action{flex-shrink:0;padding:8px 0 8px 8px;font-size:13px}
.related-links{display:flex;justify-content:center;flex-wrap:wrap;gap:0 20px;margin-top:12px}
.related-links .link{font-size:13px;padding:10px 0}
</style>
