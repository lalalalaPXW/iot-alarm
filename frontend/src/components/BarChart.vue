<script setup>
/**
 * 极简柱状图（SVG）—— 用于 Agent 返回的 chart
 * chart: { type:'bar', title, xAxis:[], series:[{name,data:[]}] }
 */
import { computed } from 'vue'

const props = defineProps({
  chart: { type: Object, required: true },
  height: { type: Number, default: 150 },
})

const max = computed(() => {
  const d = props.chart?.series?.[0]?.data || []
  return Math.max(1, ...d)
})

const bars = computed(() => {
  const labels = props.chart?.xAxis || []
  const data = props.chart?.series?.[0]?.data || []
  const n = Math.max(labels.length, data.length)
  const gap = 18
  const bw = n > 0 ? (100 - (gap / 10) * (n - 1)) / n : 0
  return data.map((v, i) => ({
    label: labels[i] ?? '',
    value: v,
    x: i * (bw + gap / 10),
    w: bw,
    h: (v / max.value) * 100,
  }))
})
</script>

<template>
  <figure class="bar">
    <figcaption>{{ chart.title || '图表' }}</figcaption>
    <div class="bars" :style="{ height: height + 'px' }">
      <i class="base" />
      <div v-for="(b, i) in bars" :key="i" class="bar-item" :style="{ left: b.x + '%', width: b.w + '%' }">
        <span class="bar-v">{{ b.value }}</span>
        <i class="bar-fill" :style="{ height: b.h + '%' }" />
        <span class="bar-l">{{ b.label }}</span>
      </div>
    </div>
  </figure>
</template>

<style scoped>
.bar {
  margin: 0;
  padding: 16px 18px 8px;
  background: var(--c-panel);
  border: 1px solid var(--c-line-soft);
}
figcaption {
  font-size: 10px;
  color: var(--c-dim);
  margin-bottom: 14px;
}
.bars {
  position: relative;
}
.base {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 22px;
  height: 1px;
  background: var(--c-line);
}
.bar-item {
  position: absolute;
  bottom: 22px;
  top: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
}
.bar-fill {
  display: block;
  width: 100%;
  background: linear-gradient(180deg, #a78bfa, #6d3fd0);
  border-radius: 2px 2px 0 0;
  transition: height var(--dur-slow) var(--ease-out);
}
.bar-v {
  font-size: 9px;
  color: var(--c-sub);
  margin-bottom: 4px;
}
.bar-l {
  position: absolute;
  bottom: -18px;
  font-size: 8px;
  color: var(--c-dim);
  white-space: nowrap;
  font-family: var(--font-mono);
}
</style>
