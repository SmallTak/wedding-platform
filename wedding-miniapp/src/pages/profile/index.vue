<script setup>
import { reactive, ref, watch } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { session, ensureLogin, refreshProfile, updateSessionUser, request, uploadAvatar, media, notify } from '../../lib/api'
import { dateToday } from '../../lib/domain'
const defaults = { nickname: '', avatarPath: '', contactPhone: '', city: '', birthDate: '', version: null }
const form = reactive({ ...defaults })
const loading = ref(false), saving = ref(false), uploading = ref(false), error = ref(''), ready = ref(false)
let owner = ''
watch(() => session.generation, () => { ready.value = false; Object.assign(form, defaults) }, { flush: 'sync' })
/**
 * 加载个人资料到表单：刷新 /auth/me 后回填昵称/头像/手机号/城市/生日/版本；期间换号丢弃结果，ready 标记表单可编辑。
 */
async function load() {
  if (!session.token || loading.value) return
  loading.value = true; ready.value = false; error.value = ''; const ownerGeneration = session.generation
  try {
    const user = await refreshProfile()
    if (!user || ownerGeneration !== session.generation) return
    Object.assign(form, { nickname: user.nickname || user.displayName || '', avatarPath: user.avatarPath || '', contactPhone: user.contactPhone || '', city: user.city || '', birthDate: user.birthDate || '', version: user.version })
    owner = ownerGeneration; ready.value = true
  } catch (e) { error.value = e.message } finally { loading.value = false }
}
/**
 * 未登录点登录：微信登录后重新加载资料。
 */
async function signIn() { try { await ensureLogin(); await load() } catch (e) { notify(e) } }
/**
 * 头像选择回调（微信 chooseAvatar 或 H5 相册选图统一走这里）：上传头像并在仍是同一账号时回填 avatarPath。
 * @param {object} event 含 detail.avatarUrl 的事件
 */
async function chooseAvatar(event) {
  if (uploading.value || saving.value || !ready.value) return
  uploading.value = true
  try { const path = await uploadAvatar(event.detail.avatarUrl); if (owner === session.generation) form.avatarPath = path }
  catch (e) { notify(e) } finally { uploading.value = false }
}
// #ifdef H5
/**
 * H5 端选头像：调相册选一张压缩图，复用 chooseAvatar 的上传逻辑（仅 H5 编译，见 #ifdef）。
 */
function chooseLocalAvatar() { uni.chooseImage({ count: 1, sizeType: ['compressed'], success: result => chooseAvatar({ detail: { avatarUrl: result.tempFilePaths[0] } }) }) }
// #endif
/**
 * 保存个人资料：校验昵称必填、手机号格式、生日不能是未来日期后提交 PUT；成功同步 session 并返回，409 版本冲突时置表单不可编辑并展示错误。
 * @param {object} event 表单提交事件（含 detail.value）
 */
async function save(event) {
  if (saving.value || uploading.value || !ready.value || owner !== session.generation) return
  const nickname = (event.detail.value.nickname ?? form.nickname).trim()
  if (!nickname) return notify('请填写昵称')
  if (form.contactPhone.trim() && !/^1\d{10}$/.test(form.contactPhone.trim())) return notify('请填写正确的联系手机号')
  if (form.birthDate && form.birthDate > dateToday()) return notify('出生日期不能是未来日期')
  saving.value = true; const ownerGeneration = session.generation
  try {
    const user = await request('/account/customer-profile', 'PUT', { ...form, nickname, contactPhone: form.contactPhone.trim(), city: form.city.trim() }, true)
    if (updateSessionUser(user, ownerGeneration)) { Object.assign(form, { nickname: user.nickname, version: user.version }); notify('基本信息已保存'); uni.navigateBack() }
  } catch (e) { if (e.status === 409) { ready.value = false; error.value = e.message } notify(e) } finally { saving.value = false }
}
onLoad(load)
</script>
<template><view class="page profile-page"><text class="eyebrow">A LITTLE ABOUT YOU</text><text class="title">用户基本信息</text><text class="muted">认识你，让每一次沟通更亲切。</text>
  <view v-if="!session.token" class="empty"><text>{{ session.notice || '登录后完善你的资料' }}</text><button class="primary" @tap="signIn">微信登录</button></view>
  <view v-else-if="loading" class="empty">正在加载资料…</view>
  <view v-else-if="error" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载资料</button></view>
  <form v-else-if="ready" @submit="save">
    <view class="avatar-field">
      <!-- #ifdef MP-WEIXIN -->
      <button class="avatar-button" open-type="chooseAvatar" :disabled="uploading || saving" @chooseavatar="chooseAvatar"><image v-if="form.avatarPath" :src="media(form.avatarPath)" mode="aspectFill"/><text v-else>糖诗</text></button>
      <!-- #endif -->
      <!-- #ifdef H5 -->
      <button class="avatar-button" :disabled="uploading || saving" @tap="chooseLocalAvatar"><image v-if="form.avatarPath" :src="media(form.avatarPath)" mode="aspectFill"/><text v-else>糖诗</text></button>
      <!-- #endif -->
      <text class="muted">{{ uploading ? '头像上传中…' : '点击更换头像' }}</text>
    </view>
    <view class="field"><text class="label">昵称</text><input v-model="form.nickname" name="nickname" type="nickname" maxlength="100" placeholder="你希望我们怎么称呼你" :disabled="saving"/></view>
    <view class="field"><text class="label">联系手机 · 选填</text><input v-model="form.contactPhone" name="contactPhone" type="number" maxlength="11" placeholder="方便联系" :disabled="saving"/><text class="muted small field-note">仅作为联系信息，保存不会更改登录方式。</text></view>
    <view class="field"><text class="label">所在城市 · 选填</text><input v-model="form.city" name="city" maxlength="100" placeholder="例如：西藏拉萨" :disabled="saving"/></view>
    <view class="field"><view class="field-heading"><text class="label">出生日期 · 选填</text><button v-if="form.birthDate" :disabled="saving" class="link field-action" @tap="form.birthDate = ''">清除</button></view><picker mode="date" :end="dateToday()" :value="form.birthDate" :disabled="saving" @change="form.birthDate = $event.detail.value"><view class="select">{{ form.birthDate || '请选择出生日期' }} ▾</view></picker><text class="muted small field-note">按身份证上的阳历选，生日按阴历过</text></view>
    <button class="primary section" form-type="submit" :loading="saving" :disabled="saving || uploading">保存基本信息</button>
  </form>
</view></template>
<style scoped>
.title{font-family:"Songti SC","STSong","SimSun",serif;font-weight:400;letter-spacing:4rpx;color:var(--ink)}
.field{margin:40rpx 0}
.label{font-size:12px;letter-spacing:3rpx;color:var(--accent);margin-bottom:6rpx}
input{background:transparent;border:0;border-bottom:1px solid var(--border);border-radius:0;padding:18rpx 2rpx;height:88rpx;font-size:16px}
.select{background:transparent;border:0;border-bottom:1px solid var(--border);border-radius:0;padding:18rpx 2rpx;min-height:88rpx;display:flex;align-items:center;font-size:16px}
.avatar-field{display:flex;flex-direction:column;align-items:center;gap:16rpx;margin:44rpx 0 8rpx}.avatar-button{padding:0;width:132rpx;height:132rpx;border-radius:50%;background:var(--surface);color:var(--ink);display:flex;align-items:center;justify-content:center;font-family:"Songti SC","STSong","SimSun",serif;font-size:18px;box-shadow:0 0 0 1px var(--border)}.avatar-button image{width:100%;height:100%}.avatar-field .muted{font-size:12px;letter-spacing:2rpx;color:var(--subtle)}.field-note{margin-top:12rpx}
.field-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;min-height:44px;margin-bottom:8px}.field-heading .label{margin-bottom:0}.field-action{flex-shrink:0;padding:8px 0 8px 8px;font-size:13px}
</style>
