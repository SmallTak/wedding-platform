<script setup>
import BrandQuote from '../../components/BrandQuote.vue'
const brandYear = new Date().getFullYear() - 2015 + 1
const history = [
  ['2015', '糖诗私人定制工作室在周口成立，从化妆造型和新娘跟妆起步。'],
  ['2017', '加入婚纱礼服，升级为「糖诗婚纱礼服」，为新娘搭配妆容与嫁衣。'],
  ['2017 — 2025', '从婚礼走进日常，陆续推出色彩诊断、风格分析、服装搭配、摄影摄像和美甲美睫。'],
  ['2026', '品牌升级为「糖诗美学」，新增女子瑜伽、空间收纳、化妆培训和女性成长沙龙。'],
]
</script>
<template>
  <view class="about brand-copy">
    <view class="letter">
      <text class="eyebrow">SINCE 2015 · ZHOUKOU</text>
      <view class="brand-title">糖诗美学</view>
      <view class="tagline">重要场合找糖诗 · 糖诗一站式变美空间</view>
      <view class="intro">亲爱的你，欢迎来到糖诗美学。</view>
      <view class="paragraph">从一间化妆工作室到今天的糖诗美学，这是我们扎根周口的第 {{ brandYear }} 年。</view>
      <view class="paragraph">你可以为一场婚礼而来，也可以只为学会给自己画一个日常妆。</view>
      <view class="paragraph">在这里，试试适合你的颜色，找到喜欢的穿搭，或在一场沙龙里，认识聊得来的朋友。</view>
      <view class="paragraph">从形象到生活，再到成长，愿你在这里慢慢看见自己。</view>
    </view>
    <view class="brand-title heading">糖诗历程<text class="eyebrow">OUR JOURNEY</text></view>
    <view class="timeline">
      <view v-for="entry in history" :key="entry[0]" class="event">
        <view class="year">{{ entry[0] }}</view>{{ entry[1] }}
      </view>
    </view>
    <view class="note"><BrandQuote /></view>
  </view>
</template>
<style scoped>
.about { background:var(--paper); }
.letter { padding:36px 6.4%; background:linear-gradient(135deg,var(--surface),var(--paper)); }
.tagline { color:var(--accent); font-size:14px; letter-spacing:0; }
.letter .intro { margin-top:28px; font-weight:500; }
.paragraph { margin-top:14px; }
.heading { text-align:center; margin:24px 0 28px; font-size:22px; }
.heading .eyebrow { margin-top:6px; }
.timeline { margin:0 6.4% 36px 8%; border-left:1px solid var(--gold); }
.event { position:relative; padding:0 0 26px 20px; }
.event:last-child { padding-bottom:0; }
.event::before { content:""; position:absolute; left:-5px; top:10px; width:9px; height:9px; border-radius:50%; background:var(--gold); }
.year { font:22px/1.35 Georgia,serif; margin-bottom:6px; color:var(--accent); }
.note { background:var(--surface); padding:32px 6.4% calc(32px + env(safe-area-inset-bottom)); }
</style>
