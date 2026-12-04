<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { session, request, ensureLogin, notify, media } from '../../lib/api'
import { money } from '../../lib/cart'

const inquiry = ref(null)
const loading = ref(false)
const error = ref('')
let inquiryId = ''
const labels = { PENDING: '待联系', CONTACTED: '已联系', DONE: '已完成', CANCELLED: '已取消' }

async function load() {
  if (!inquiryId) return
  loading.value = true
  error.value = ''
  try {
    await ensureLogin()
    inquiry.value = await request(`/customer/shop/inquiries/${inquiryId}`, 'GET', null, true)
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}

function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function callPhone(phone) {
  if (!phone) return
  uni.makePhoneCall({ phoneNumber: phone, fail: () => notify('暂时无法拨号') })
}

onLoad((query) => { inquiryId = query.id || ''; load() })
</script>

<template>
  <view class="page">
    <text class="eyebrow">INQUIRY</text>
    <text class="title">咨询单</text>

    <view v-if="loading && !inquiry" class="empty">正在读取咨询单…</view>
    <view v-else-if="error && !inquiry" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>

    <template v-else-if="inquiry">
      <view class="panel">
        <view class="row spread">
          <text class="subtitle">{{ inquiry.orderNo }}</text>
          <text class="badge">{{ labels[inquiry.status] || inquiry.status }}</text>
        </view>
        <text class="muted">{{ formatTime(inquiry.createdAt) }} 提交 · 共 {{ inquiry.itemCount }} 件 · ¥{{ money(inquiry.totalAmount) }}</text>
        <view class="detail-line"><text>客户</text><text>{{ inquiry.customerName }}</text></view>
        <view v-if="inquiry.contactPhone || inquiry.mobile" class="detail-line">
          <text>联系电话</text>
          <text class="phone" @tap="callPhone(inquiry.contactPhone || inquiry.mobile)">{{ inquiry.contactPhone || inquiry.mobile }}</text>
        </view>
        <text v-else class="muted section">客户还没有留下电话，可在小程序客服里回复。</text>
      </view>

      <view v-for="item in inquiry.items" :key="item.productId" class="panel cart-row">
        <image v-if="item.imagePath" class="cart-image" :src="media(item.imagePath)" mode="aspectFill" />
        <view v-else class="cart-image cart-image-empty">糖</view>
        <view class="cart-copy">
          <text class="subtitle cart-name">{{ item.productName }}</text>
          <text class="muted">¥{{ money(item.price) }} × {{ item.quantity }} · 小计 ¥{{ money(item.subtotal) }}</text>
        </view>
      </view>

      <text class="muted">提交咨询不付款。糖诗顾问确认后线下支付。</text>
    </template>
  </view>
</template>

<style scoped>
.cart-row { display: flex; gap: 24rpx; align-items: flex-start; }
.cart-image { width: 140rpx; height: 140rpx; border-radius: 12rpx; background: #edece2; flex-shrink: 0; }
.cart-image-empty { display: flex; align-items: center; justify-content: center; color: #294e43; font-family: serif; }
.cart-copy { flex: 1; min-width: 0; }
.cart-name { margin-top: 0; }
.phone { color: #294e43; }
</style>
