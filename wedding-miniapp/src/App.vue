<script>
import { restoreSession } from './lib/api'
/**
 * 应用生命周期：每次 onShow（切回前台）静默恢复/续期登录会话，失败不打扰用户浏览。
 */
export default { onShow() { restoreSession().catch(() => {}) } }
</script>
<style>
page {
  /* #ifdef H5 */
  min-height:calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px));
  /* #endif */
  --brand-serif:"Songti SC","STSong","Noto Serif CJK SC",serif;
  --paper:#fafaf8;
  --card-surface:#fff;
  --ink:#252525;
  --subtle:#66645f;
  --accent:#76654e;
  --gold:#b5a184;
  --surface:#f2f1ed;
  --rule:#eae9e6;
  --border:#d9d8d4;
  --disabled:#92918d;
  --photo-label:rgba(37,37,37,.84);
}
page{background:var(--paper);color:var(--ink);font-family:-apple-system,BlinkMacSystemFont,"PingFang SC",sans-serif;font-size:15px;line-height:1.7}view,text,input,textarea,button{box-sizing:border-box}button{min-width:0;white-space:normal;overflow-wrap:anywhere;font-size:15px;min-height:44px;border-radius:10rpx;margin:0;line-height:1.5;padding:22rpx 28rpx;font-weight:500}button::after{border:0}button[disabled]{opacity:.45}input,textarea{width:100%;font-size:15px;color:var(--ink);background:var(--card-surface);padding:24rpx;border:1px solid var(--border);border-radius:8rpx}input{height:92rpx;min-height:46px;padding:0 12px}textarea{height:180rpx}.page{max-width:880rpx;margin:0 auto;padding:40rpx 36rpx 64rpx}.brand{font-family:serif;font-size:46rpx;letter-spacing:8rpx;color:var(--ink)}.eyebrow{display:block;font-size:12px;letter-spacing:.13em;line-height:1.5;color:var(--accent);margin-bottom:6px}.title{display:block;font-family:var(--brand-serif);font-size:25px;line-height:1.4;margin:8px 0 10px}.subtitle{display:block;font-size:18px;font-weight:500;margin:12rpx 0}.muted{display:block;color:var(--subtle);font-size:14px;line-height:1.75}.section{margin-top:56rpx}.section-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:24rpx;gap:20rpx}.section-head .subtitle{margin:0}.primary{background:var(--ink);color:var(--paper)}.secondary{background:var(--surface);color:var(--ink)}.link{color:var(--accent);background:transparent;padding:12rpx 0;font-size:14px}.danger{background:#f2e6df;color:#964d39}.row{display:flex;gap:18rpx;align-items:center}.row>button{flex:1}.spread{justify-content:space-between}.panel{background:var(--card-surface);border:1px solid var(--rule);padding:30rpx;border-radius:12rpx;margin-bottom:24rpx}.hero{position:relative;margin:32rpx -36rpx 0;height:750rpx;background:var(--rule);overflow:hidden}.hero image{width:100%;height:100%}.hero-copy{position:absolute;bottom:0;left:0;right:0;padding:100rpx 36rpx 38rpx;color:#fff;background:linear-gradient(transparent,rgba(20,30,23,.72))}.hero-copy .eyebrow{color:#e2decb}.hero-copy .title{font-size:28px}.work-card{overflow:hidden;background:var(--card-surface);margin-bottom:28rpx;border-radius:10rpx}.work-image{width:100%;height:460rpx;display:block;background:var(--rule)}.work-caption{padding:26rpx}.work-title{display:block;font-size:18px;margin:8rpx 0 12rpx;font-family:serif}.placeholder{display:flex;align-items:center;justify-content:center;color:var(--accent);letter-spacing:5rpx}.chips{display:flex;flex-wrap:wrap;gap:14rpx;margin:24rpx 0}.chip{padding:12rpx 24rpx;background:var(--surface);border-radius:50rpx;font-size:14px;min-height:44px;display:inline-flex;align-items:center;justify-content:center;line-height:1.5}.chip.active{background:var(--ink);color:var(--paper)}.empty{padding:64rpx 24rpx;text-align:center;color:var(--subtle)}.empty button{margin-top:24rpx}.field{margin:28rpx 0}.label{display:block;margin-bottom:12rpx;font-size:14px;color:var(--subtle)}.select{background:var(--card-surface);border:1px solid var(--border);border-radius:8rpx;padding:10px 12px;min-height:46px;line-height:1.6}.terms{display:block;white-space:pre-wrap;word-break:break-word;font-size:14px;line-height:1.8}.amount{font-family:serif;font-size:30px;color:var(--accent)}.badge{display:inline-block;background:var(--surface);color:var(--accent);font-size:12px;line-height:1.6;padding:6rpx 16rpx;border-radius:40rpx}.notice{display:block;overflow-wrap:anywhere;background:var(--surface);color:var(--accent);padding:22rpx 26rpx;border-radius:8rpx;font-size:14px;line-height:1.75;margin:20rpx 0}.detail-line{display:flex;justify-content:space-between;gap:24rpx;padding:16rpx 0;border-bottom:1px solid var(--rule);word-break:break-word}.detail-line>text:first-child{color:var(--subtle);flex-shrink:0}.detail-line>text:last-child{min-width:0;overflow-wrap:anywhere;text-align:right}.small{font-size:12px}.wrap{word-break:break-all}.gallery-image{width:100%;display:block;margin:20rpx 0;background:var(--rule)}.sticky-actions{position:relative;background:var(--paper);padding:22rpx 0 calc(22rpx + env(safe-area-inset-bottom));border-top:1px solid var(--border)}.form-disabled{pointer-events:none}.check-label{display:flex;align-items:flex-start;gap:12rpx;font-size:14px;line-height:1.7}.draft-note{font-size:13px;line-height:1.7;color:var(--subtle);margin:18rpx 0}

/* Shared mobile text and controls stay readable independently of the viewport's rpx scale. */
text,.title,.subtitle,.work-title,.muted,.label{overflow-wrap:anywhere}
textarea{min-height:120px;line-height:1.7}
.page{padding-bottom:calc(32px + env(safe-area-inset-bottom))}
.row>text,.section-head>view{min-width:0}
.section-head{flex-wrap:wrap}
.section-head>.link{flex-shrink:0}
.sticky-actions{margin-top:24px}
.notice>button{margin-top:12px}.notice>.muted{margin-top:12px}
.primary[disabled],.secondary[disabled]{opacity:1;background:var(--rule);color:var(--disabled)}
.form-disabled input,.form-disabled textarea{background:var(--surface);color:var(--subtle)}
.brand-copy {
  color:var(--ink);
  font-family:-apple-system,BlinkMacSystemFont,"PingFang SC","Microsoft YaHei",sans-serif;
  font-size:16px;
  line-height:1.8;
  letter-spacing:0;
  overflow-wrap:anywhere;
}
.brand-title {
  font-family:var(--brand-serif);
  font-size:25px;
  line-height:1.4;
  font-weight:500;
  letter-spacing:.06em;
  margin:8px 0 12px;
}
</style>
