<template>
  <view class="brand-quote">
    <view class="quote-text">“我做的不是生意，而是让更多的女性去看见自己。”</view>
    <view class="signature">主理人 东艳</view>
  </view>
</template>

<style scoped>
.brand-quote {
  padding-left: 16px;
  border-left: 1px solid var(--gold);
  color: var(--ink);
  font-family: var(--brand-serif);
  font-size: 16px;
  line-height: 1.8;
}
.quote-text {
  text-indent: -.5em;
}
.signature {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin-top: 12px;
  font-size: 14px;
  color: var(--subtle);
}
.signature::before {
  content: "";
  width: 26px;
  height: 1px;
  background: var(--gold);
  margin-right: 10px;
}
</style>
