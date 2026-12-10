<script setup>
import { ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { request, ensureLogin, notify, media, payShopOrder } from '../../lib/api'
import { money } from '../../lib/cart'

const order = ref(null)
const loading = ref(false)
const error = ref('')
const busy = ref(false)
let orderId = ''
const labels = { UNPAID: '待支付', PAID: '已支付·待核销', PARTIALLY_REFUNDED: '部分退款', REDEEMED: '已核销', COMPLETED: '已完成', REFUNDED: '已全额退款', CANCELLED: '已取消' }

/**
 * 加载订单详情：确保登录后先调 sync 主动同步支付状态（支付回调未到的兜底），sync 失败再退回普通 GET 查询。
 */
async function load() {
  if (!orderId) return
  loading.value = true
  error.value = ''
  try {
    await ensureLogin()
    // 打开详情时主动查一次支付状态（回调未到时的兜底）
    order.value = await request(`/customer/shop/orders/${orderId}/sync`, 'POST', {}, true)
  } catch (e) {
    try {
      order.value = await request(`/customer/shop/orders/${orderId}`, 'GET', null, true)
    } catch (e2) { error.value = e2.message }
  } finally { loading.value = false }
}

/**
 * 订单详情继续支付：调 payShopOrder 拉起微信支付并同步状态，成功 toast 提示；busy 防重复点击。
 */
async function pay() {
  if (busy.value || !order.value) return
  busy.value = true
  try {
    order.value = await payShopOrder(order.value.id)
    uni.showToast({ title: '支付成功', icon: 'success' })
  } catch (e) { notify(e) }
  finally { busy.value = false }
}

/**
 * 取消订单：先弹确认框，确认后调 cancel 接口并用返回的订单刷新页面。
 */
function cancel() {
  if (busy.value || !order.value) return
  uni.showModal({
    title: '取消订单',
    content: `取消订单 ${order.value.orderNo}？`,
    success: async (result) => {
      if (!result.confirm) return
      busy.value = true
      try {
        order.value = await request(`/customer/shop/orders/${order.value.id}/cancel`, 'POST', {}, true)
      } catch (e) { notify(e) }
      finally { busy.value = false }
    },
  })
}

/**
 * 把订单时间格式化为 "YYYY-MM-DD HH:mm"（本地时区、补零），空值/非法返回空字符串。
 * @param {string} value 时间字符串
 * @returns {string} 格式化时间
 */
function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/**
 * 拨打商家电话（uni.makePhoneCall），无号码不处理，拨号失败 toast 提示。
 * @param {string} phone 电话号码
 */
function callPhone(phone) {
  if (!phone) return
  uni.makePhoneCall({ phoneNumber: phone, fail: () => notify('暂时无法拨号') })
}

/**
 * 复制核销码到剪贴板，成功 toast 提示；无码时不处理。
 */
function copyVerifyCode() {
  if (!order.value?.verifyCode) return
  uni.setClipboardData({
    data: order.value.verifyCode,
    success: () => uni.showToast({ title: '核销码已复制', icon: 'success' }),
    fail: () => notify('复制失败，请长按核销码手动复制'),
  })
}

onLoad((query) => { orderId = query.id || '' })
onShow(load)
</script>

<template>
  <view class="page">
    <text class="eyebrow">ORDER</text>
    <text class="title">订单详情</text>

    <view v-if="loading && !order" class="empty">正在读取订单…</view>
    <view v-else-if="error && !order" class="empty">{{ error }}<button class="secondary" @tap="load">重新加载</button></view>

    <template v-else-if="order">
      <view class="panel">
        <view class="row spread">
          <text class="subtitle">{{ order.orderNo }}</text>
          <text class="badge">{{ labels[order.status] || order.status }}</text>
        </view>
        <text class="muted">{{ formatTime(order.createdAt) }} 下单 · 共 {{ order.itemCount }} 件 · ¥{{ money(order.totalAmount) }}</text>
        <view v-if="order.paidAt" class="detail-line"><text>支付时间</text><text>{{ formatTime(order.paidAt) }}</text></view>
        <view v-if="order.pointsAwarded" class="detail-line"><text>赠送积分</text><text>{{ order.pointsAwarded }} 积分</text></view>
        <view class="detail-line"><text>客户</text><text>{{ order.customerName }}</text></view>
        <view v-if="order.contactPhone || order.mobile" class="detail-line">
          <text>联系电话</text>
          <text class="phone" @tap="callPhone(order.contactPhone || order.mobile)">{{ order.contactPhone || order.mobile }}</text>
        </view>
      </view>

      <view v-for="item in order.items" :key="item.productId + '-' + (item.variantId || '')" class="panel cart-row">
        <image v-if="item.imagePath" class="cart-image" :src="media(item.imagePath)" mode="aspectFill" />
        <view v-else class="cart-image cart-image-empty">糖</view>
        <view class="cart-copy">
          <text class="subtitle cart-name">{{ item.productName }}</text>
          <text v-if="item.variantName" class="muted variant-name">{{ item.variantName }}</text>
          <text class="muted">¥{{ money(item.price) }} × {{ item.quantity }} · 小计 ¥{{ money(item.subtotal) }}</text>
        </view>
      </view>

      <template v-if="order.status === 'UNPAID'">
        <button class="primary pay-btn" :disabled="busy" :loading="busy" @tap="pay">立即支付 ¥{{ money(order.totalAmount) }}</button>
        <button class="secondary cancel-btn" :disabled="busy" @tap="cancel">取消订单</button>
      </template>
      <view v-if="(order.status === 'PAID' || order.status === 'PARTIALLY_REFUNDED') && order.verifyCode" class="panel verify-panel">
        <text class="verify-title">线下核销码</text>
        <text class="verify-code" :selectable="true">{{ order.verifyCode }}</text>
        <text class="muted">到店报这串数字</text>
        <button class="secondary verify-copy" @tap="copyVerifyCode">复制核销码</button>
      </view>
      <view v-else-if="order.status === 'REDEEMED' || order.status === 'COMPLETED'" class="panel receipt">
        <text class="receipt-kicker">糖诗小票</text>
        <text v-for="item in order.items" :key="item.productId + '-' + (item.variantId || '')" class="receipt-name">{{ item.productName }}<text v-if="item.quantity > 1"> ×{{ item.quantity }}</text></text>
        <view class="receipt-row"><text>实付</text><text>¥{{ money(order.totalAmount) }}</text></view>
        <view class="receipt-row"><text>赠送积分</text><text>{{ order.pointsAwarded || 0 }}</text></view>
        <text class="receipt-foot">已交到你手里</text>
      </view>
      <text v-if="order.status === 'PAID'" class="muted">取走之后，这里换成一张小票。</text>
      <text v-else-if="order.status === 'CANCELLED'" class="muted">订单已取消。</text>
    </template>
  </view>
</template>

<style scoped>
.cart-row { display: flex; gap: 24rpx; align-items: flex-start; }
.cart-image { width: 140rpx; height: 140rpx; border-radius: 12rpx; background: #edece2; flex-shrink: 0; }
.cart-image-empty { display: flex; align-items: center; justify-content: center; color: #26221E; font-family: serif; }
.cart-copy { flex: 1; min-width: 0; }
.cart-name { margin-top: 0; }
.variant-name { display: block; margin-top: 4rpx; }
.phone { color: #26221E; }
.pay-btn { margin-top: 32rpx; }
.cancel-btn { margin-top: 16rpx; }
.verify-panel { display: flex; flex-direction: column; align-items: center; gap: 12rpx; text-align: center; }
.verify-title { font-size: 28rpx; color: #26221E; letter-spacing: 4rpx; }
.verify-code { font-size: 64rpx; font-weight: 700; letter-spacing: 10rpx; color: #26221e; }
.verify-copy { margin-top: 8rpx; }
.receipt { align-items: stretch; text-align: left; background: #FBF6E9; border: 1rpx dashed #BFA05A; }
.receipt-kicker { display: block; text-align: center; letter-spacing: 6rpx; color: #8A7A52; font-size: 22rpx; }
.receipt-name { display: block; margin-top: 18rpx; text-align: center; font-size: 30rpx; color: #26221E; }
.receipt-row { display: flex; justify-content: space-between; margin-top: 16rpx; font-size: 26rpx; color: #5C554A; }
.receipt-foot { display: block; margin-top: 28rpx; text-align: center; letter-spacing: 4rpx; color: #2E4A3E; font-size: 28rpx; }
</style>
