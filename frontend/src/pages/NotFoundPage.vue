<script setup>
/**
 * 404 —— 找不到这个观测点
 */
import { RouterLink } from 'vue-router'
import Mark from '@/components/Mark.vue'
</script>

<template>
  <div class="nf">
    <div class="brand">
      <Mark :size="24" />
      <span>OBSERVATORY</span>
    </div>

    <div class="body">
      <p class="code t-num">404</p>
      <h1 class="t">这个观测点不存在</h1>
      <p class="sub">你要找的页面可能被移走了，或者地址拼错了。</p>

      <div class="acts">
        <RouterLink class="btn" to="/dashboard">回大屏</RouterLink>
        <RouterLink class="ghost" to="/">回首屏</RouterLink>
      </div>
    </div>

    <p class="foot">SENSOR JOURNAL　·　STATION 01</p>
  </div>
</template>

<style scoped>
.nf {
  position: absolute;
  inset: 0;
}
.brand {
  position: absolute;
  left: 80px;
  top: 44px;
  display: flex;
  align-items: center;
  gap: 14px;
  font-family: var(--font-latin);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 3.4px;
}
.body {
  position: absolute;
  left: 80px;
  top: 280px;
}
.code {
  font-size: 180px;
  line-height: 1;
  color: var(--c-ink);
  opacity: 0.08;
}
.t {
  margin-top: -40px;
  font-size: 44px;
  font-weight: 700;
  letter-spacing: 1px;
}
.sub {
  margin-top: 18px;
  font-size: 12px;
  color: var(--c-sub);
}
.acts {
  margin-top: 34px;
  display: flex;
  align-items: center;
  gap: 26px;
}
.ghost {
  font-size: 12px;
  color: var(--c-violet);
}
.foot {
  position: absolute;
  left: 80px;
  bottom: 48px;
  font-family: var(--font-latin);
  font-size: 8px;
  letter-spacing: 2.6px;
  color: var(--c-dim);
}
</style>
