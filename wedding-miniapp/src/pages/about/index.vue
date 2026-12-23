<script setup>
import BrandQuote from '../../components/BrandQuote.vue'

const brandYear = new Date().getFullYear() - 2015 + 1
const history = [
  { year: '2015', title: '从新娘跟妆起步', body: '糖诗私人定制工作室在周口成立，为新娘设计妆容和造型。' },
  { year: '2017', title: '为新娘选一袭嫁衣', body: '工作室升级为「糖诗婚纱礼服」，开始为新娘搭配婚纱、礼服与妆容。' },
  { year: '2017 – 2025', title: '从婚礼走进日常', body: '我们陆续开设色彩诊断、风格分析和服装搭配，也做摄影摄像与美甲美睫。' },
  { year: '2026', title: '糖诗美学', body: '这一年，我们有了新名字，也有了女子瑜伽、空间收纳、化妆培训和女性成长沙龙。' },
]
</script>

<template>
  <view class="about brand-copy">
    <view class="letter">
      <image class="mark" src="/static/brand/tangshi-mark-2026-light.png" mode="aspectFit" />
      <view class="brand-title name">糖诗美学</view>
      <view class="caption">ZHOUKOU · SINCE 2015</view>
      <view class="intro">
        <view>亲爱的你，欢迎来到糖诗。</view>
        <view class="paragraph">这是糖诗扎根周口的第 {{ brandYear }} 年。</view>
        <view class="paragraph">你可以为一场婚礼而来，也可以只为学会给自己画个日常妆。试一试平时少穿的颜色，或来沙龙坐坐，认识几位聊得来的朋友。</view>
      </view>
    </view>
    <view class="journey">
      <view class="heading">
        <view class="brand-title">糖诗历程</view>
        <text class="caption">OUR JOURNEY</text>
      </view>
      <view v-for="entry in history" :key="entry.year" class="event">
        <view class="year">{{ entry.year }}</view>
        <view class="milestone">{{ entry.title }}</view>
        <view class="body">{{ entry.body }}</view>
      </view>
    </view>
    <view class="note"><BrandQuote /></view>
  </view>
</template>

<style scoped>
.about { background:var(--paper); font-size:15px; line-height:1.85; }
.letter {
  text-align:center;
  padding:32px 7% 28px;
  background:linear-gradient(165deg,#f4ede5, var(--paper) 72%);
}
.mark { display:block; margin:auto; width:48px; height:48px; }
.name { margin:12px 0 6px; font-size:26px; letter-spacing:.16em; padding-left:.16em; }
.caption { font:11px/1.5 Georgia,serif; color:var(--accent); letter-spacing:.18em; }
.intro,.journey { max-width:520px; margin:auto; }
.intro { text-align:left; margin-top:28px; font:18px/1.6 var(--brand-serif); }
.paragraph,.body { color:#514b47; font:15px/1.85 -apple-system,BlinkMacSystemFont,"PingFang SC","Microsoft YaHei",sans-serif; }
.paragraph { margin-top:10px; }
.journey { width:86%; padding-bottom:32px; }
.heading { display:flex; align-items:baseline; gap:12px; padding:24px 0; border-top:1px solid var(--border); }
.event { position:relative; margin-left:4px; padding:0 0 24px 20px; }
.event:not(:last-child)::before { content:""; position:absolute; left:0; top:10px; height:100%; width:1px; background:var(--border); }
.event::after { content:""; position:absolute; left:-3px; top:7px; width:7px; height:7px; background:var(--accent); border-radius:50%; }
.event:last-child { padding-bottom:0; }
.year { font:16px/21px Georgia,serif; letter-spacing:.06em; color:var(--accent); }
.milestone { margin:5px 0 4px; font:18px/1.55 var(--brand-serif); }
.body { font-size:14px; }
.note { background:var(--surface); padding:28px 7% calc(28px + env(safe-area-inset-bottom)); }
</style>
