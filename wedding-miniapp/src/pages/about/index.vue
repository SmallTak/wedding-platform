<script setup>
const history = [
  ['2015', '糖诗私人定制工作室在周口成立，从化妆造型和新娘跟妆起步。'],
  ['2017', '加入婚纱礼服，升级为「糖诗婚纱礼服」，为新娘搭配妆容与嫁衣。'],
  ['2017 — 2025', '从婚礼走进日常，陆续推出色彩诊断、风格分析、服装搭配、摄影摄像和美甲美睫。'],
  ['2026', '品牌升级为「糖诗美学」，新增女子瑜伽、空间收纳、化妆培训和女性成长沙龙。'],
]
</script>
<template>
  <view class="about">
    <view class="letter">
      <text class="eyebrow">SINCE 2015 · ZHOUKOU</text>
      <view class="name">关于糖诗</view>
      <view>重要场合找糖诗 · 糖诗一站式变美空间</view>
      <view class="intro">亲爱的你，欢迎来到糖诗美学。</view>
      <view>你可以为一场婚礼而来，也可以只为学会给自己画一个日常妆。</view>
      <view>在这里，试试适合你的颜色，找到喜欢的穿搭，或在一场沙龙里，认识聊得来的朋友。</view>
      <view>从形象到生活，再到成长，愿你在这里慢慢看见自己。</view>
    </view>
    <view class="heading">糖诗的故事<text class="eyebrow">OUR STORY</text></view>
    <view class="timeline">
      <view v-for="entry in history" :key="entry[0]" class="event">
        <view class="year">{{ entry[0] }}</view>{{ entry[1] }}
      </view>
    </view>
    <view class="note">“我做的不是生意，而是让更多的女性去看见自己。”<view>—— 主理人 东艳</view></view>
  </view>
</template>
<style scoped>
.about { background:var(--paper); color:var(--ink); font:30rpx/1.95 "Songti SC",serif; letter-spacing:2rpx; }
.letter { padding:72rpx 50rpx; background:linear-gradient(135deg,var(--surface),var(--paper)); }
.letter view { margin-top:22rpx; }
.letter .intro { margin-top:60rpx; }
.name { font-size:64rpx; line-height:1.3; }
.heading { text-align:center; font-size:46rpx; margin:0 0 48rpx; }
.timeline { margin:0 54rpx 70rpx 70rpx; border-left:1px solid var(--gold); }
.event { position:relative; padding:0 0 36rpx 38rpx; }
.event::before { content:""; position:absolute; left:-5px; top:22rpx; width:9px; height:9px; border-radius:50%; background:var(--gold); }
.year { font:italic 46rpx Georgia,serif; margin-bottom:14rpx; }
.note { background:var(--ink); color:var(--paper); padding:66rpx 50rpx; font-size:36rpx; }
.note view { text-align:right; margin-top:28rpx; font-size:28rpx; }
</style>
