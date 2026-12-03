<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'

const bindCode = ref('')
const templateId = ref('')
const loading = ref(false)
const busy = ref(false)
const done = ref(false)

async function loadTemplate() {
  loading.value = true
  try {
    const result = await request('/public/shop/notify-template')
    templateId.value = result.templateId || ''
  } catch {
    templateId.value = ''
  } finally { loading.value = false }
}

async function subscribe() {
  if (busy.value) return
  if (!bindCode.value.trim()) { notify('请输入管理员绑定码'); return }
  busy.value = true
  try {
    await ensureLogin()
    // #ifdef MP-WEIXIN
    if (templateId.value) {
      await new Promise((resolve, reject) => uni.requestSubscribeMessage({
        tmplIds: [templateId.value],
        success: (result) => {
          if (result[templateId.value] === 'accept') resolve()
          else reject(new Error('需要点「允许」才能收到咨询通知'))
        },
        fail: () => reject(new Error('订阅未完成，请重试')),
      }))
    }
    // #endif
    await request('/customer/shop/notify/subscribe', 'POST', { bindCode: bindCode.value.trim() }, true)
    done.value = true
    notify('已订阅，新的购物车咨询会发到你的微信')
  } catch (e) { notify(e) }
  finally { busy.value = false }
}

onLoad(loadTemplate)
</script>

<template>
  <view class="page">
    <text class="eyebrow">ADMIN</text>
    <text class="title">咨询通知订阅</text>
    <text class="muted">管理员专用：输入后台「咨询单」页里的绑定码，点订阅后，客户提交购物车咨询时会发一条微信消息提醒你。</text>

    <view v-if="loading" class="empty">正在读取配置…</view>
    <view v-else-if="!templateId" class="notice">后台还没有配置订阅消息模板 ID，先在公众平台申请模板，再到后台咨询单页填写。</view>

    <view class="field">
      <text class="label">管理员绑定码</text>
      <input v-model="bindCode" placeholder="输入绑定码" maxlength="32" />
    </view>
    <button class="primary" :disabled="busy" :loading="busy" @tap="subscribe">订阅咨询通知</button>
    <text v-if="done" class="muted section">订阅完成。微信订阅消息是一次性的，收到提醒后记得再进来点一次订阅。</text>
    <text v-if="!session.token" class="muted section">订阅前会先微信登录。</text>
  </view>
</template>
