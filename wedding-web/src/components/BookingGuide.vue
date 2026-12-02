<script setup>
import { ArrowUpRight } from '@lucide/vue'

const steps = [
  { title: '留下需求', description: '从喜欢的案例开始，留下联系方式和对活动的期待。' },
  { title: '沟通日期与场地', description: '一起梳理服务内容、活动日期和场地条件，确认后续安排。' },
  { title: '按需安排勘场', description: '如需现场沟通，再与团队确认勘场时间、地点和执行人员。' },
]
</script>

<template>
  <section id="booking-guide" class="booking-guide" aria-labelledby="booking-guide-title">
    <div class="booking-guide-heading">
      <div>
        <p class="section-kicker">Before we begin</p>
        <h2 id="booking-guide-title">预约前，先了解这些。</h2>
      </div>
      <a class="text-link" href="#contact">开始咨询 <ArrowUpRight :size="17" /></a>
    </div>

    <div class="booking-guide-answers">
      <article>
        <h3>哪些地区可以安排服务？</h3>
        <p>告诉我们活动所在城市与场地，我们会结合档期和现场条件，沟通确认可以安排的服务范围。</p>
      </article>
      <article>
        <h3>需要提前多久联系？</h3>
        <p>有了大致日期，就可以先聊需求。具体档期和准备时间，会结合活动规模、服务内容与场地条件确认。</p>
      </article>
    </div>

    <ol class="booking-guide-steps" aria-label="咨询与勘场流程">
      <li v-for="(step, index) in steps" :key="step.title">
        <span class="booking-guide-number" aria-hidden="true">{{ String(index + 1).padStart(2, '0') }}</span>
        <div>
          <h3>{{ step.title }}</h3>
          <p>{{ step.description }}</p>
        </div>
      </li>
    </ol>
    <p class="booking-guide-note">暂未确定的细节可以后续补充。提交咨询或填写期望日期后，仍需与团队沟通确认安排。</p>
  </section>
</template>

<style scoped>
.booking-guide {
  padding: 64px clamp(24px, 8vw, 124px);
  border-top: 1px solid var(--line);
  background: var(--paper);
  scroll-margin-top: 24px;
}

.booking-guide-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 20px;
}

.booking-guide-heading h2 {
  margin: 10px 0 0;
  font-family: var(--serif);
  font-size: clamp(25px, 3vw, 36px);
  font-weight: 500;
  line-height: 1.4;
}

.booking-guide-heading a {
  min-height: 44px;
}

.booking-guide-answers {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px 48px;
  margin: 32px 0;
}

.booking-guide h3 {
  margin: 0;
  color: var(--pine-deep);
  font-size: 16px;
  font-weight: 600;
  line-height: 1.6;
}

.booking-guide-answers p,
.booking-guide-steps p {
  margin: 10px 0 0;
  color: var(--ink-soft);
  font-size: 14px;
  line-height: 1.9;
}

.booking-guide-steps {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
  margin: 0;
  padding: 28px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  list-style: none;
}

.booking-guide-steps li {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
}

.booking-guide-number {
  color: var(--cinnabar);
  font-family: var(--serif);
  font-size: 22px;
  line-height: 1.2;
}

.booking-guide-note {
  margin: 18px 0 0;
  color: var(--ink-soft);
  font-size: 12px;
  line-height: 1.8;
}

@media (max-width: 760px) {
  .booking-guide {
    padding: 40px 24px;
  }

  .booking-guide-answers,
  .booking-guide-steps {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
