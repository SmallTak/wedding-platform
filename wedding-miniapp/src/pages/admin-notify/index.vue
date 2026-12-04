<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify } from '../../lib/api'

const bindCode = ref('')
const templateId = ref('')
const subscribed = ref(false)
const loading = ref(false)
const busy = ref(false)
const done = ref(false)

async function load() {
  loading.value = true
  try {
    const result = await request('/public/shop/notify-template')
    templateId.value = result.templateId || ''
  } catch {
    templateId.value = ''
  }
  if (session.token) {
    try {
      const status = await request('/customer/shop/notify/subscription', 'GET', undefined, true)
      subscribed.value = Boolean(status.subscribed)
      if (status.templateId) templateId.value = status.templateId
    } catch {
      // 未登录或登录恢复失败时按未订阅处理，点订阅时会走登录
    }
  }
  loading.value = false
}

async function subscribe() {
  if (busy.value) return
  if (!bindCode.value) { notify('请在后台扫码进入本页订阅'); return }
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
    await request('/customer/shop/notify/subscribe', 'POST', { bindCode: bindCode.value }, true)
    subscribed.value = true
    done.value = true
    notify('已订阅，新的购物车咨询会发到你的微信')
  } catch (e) { notify(e) }
  finally { busy.value = false }
}

onLoad((options) => {
  const scene = options?.scene ? decodeURIComponent(options.scene) : ''
  bindCode.value = scene.trim()
  load()
})
</script>

<template>
  <view class="page">
    <text class="eyebrow">ADMIN</text>
    <text class="title">咨询通知订阅</text>
    <text class="muted">管理员专用：扫码进来后点一次订阅，客户提交购物车咨询时会发一条微信消息提醒你。</text>

    <view v-if="loading" class="empty">正在读取配置…</view>
    <view v-else-if="!templateId" class="notice">后台还没有配置订阅消息模板 ID，先在公众平台申请模板，再到后台咨询单页填写。</view>
    <view v-else-if="!bindCode" class="notice">请在后台「购物车咨询」页扫小程序码进入本页订阅，这里不用输入绑定码。</view>

    <view v-if="subscribed" class="notice">你已订阅咨询通知。微信订阅消息是一次性的，收到提醒后记得再进来点一次订阅。</view>
    <button
      class="primary"
      :disabled="busy || !bindCode || !templateId"
      :loading="busy"
      @tap="subscribe"
    >{{ subscribed ? '再次订阅' : '订阅咨询通知' }}</button>
    <text v-if="done" class="muted section">订阅完成。微信订阅消息是一次性的，收到提醒后记得再进来点一次订阅。</text>
    <text v-if="!session.token" class="muted section">订阅前会先微信登录。</text>
  </view>
</template>
