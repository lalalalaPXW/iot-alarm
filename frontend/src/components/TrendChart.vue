<script setup>
/**
 * 极简折线图（SVG）
 * 不引图表库：只需要一条线 + 一条底轴，够用且画面干净
 *
 * series: [{ name, color, values: number[] }]
 * labels: 与 values 等长的 X 轴标签（可为空）
 */
import { computed } from 'vue'

const props = defineProps({
  series: { type: Array, default: () => [] },
  labels: { type: Array, default: () => [] },
  height: { type: Number, default: 200 },
  strokeWidth: { type: Number, default: 2 },
})

const W = 1000 // 逻辑宽度，靠 viewBox 拉伸
const H = computed(() => props.height)
const PAD = 2

const count = computed(() => props.series[0]?.values?.length || 0)

const max = computed(() => {
  let m = 0
  for (const s of props.series) {
    for (const v of s.values || []) m = Math.max(m, v)
  }
  return m > 0 ? m * 1.15 : 1
})

function pathOf(values) {
  const n = values.length
  if (!n) return ''
  const stepX = (W - PAD * 2) / Math.max(n - 1, 1)
  return values
    .map((v, i) => {
      const x = PAD + i * stepX
      const y = PAD + (H.value - PAD * 2) * (1 - v / max.value)
      return `${i === 0 ? 'M' : 'L'}${x.toFixed(1)} ${y.toFixed(1)}`
    })
    .join(' ')
}

const paths = computed(() =>
  props.series.map((s) => ({ color: s.color, d: pathOf(s.values || []) })),
)

const firstLabel = computed(() => props.labels[0] ?? '')
const lastLabel = computed(() => props.labels[props.labels.length - 1] ?? '')
</script>

<template>
  <div class="chart" :style="{ '--h': height + 'px' }">
    <svg :viewBox="`0 0 ${W} ${H}`" preserveAspectRatio="none" fill="none">
      <!-- 四道横线 -->
      <line
        v-for="k in 4"
        :key="k"
        :x1="0"
        :x2="W"
        :y1="PAD + ((H - PAD * 2) * (k - 1)) / 3"
        :y2="PAD + ((H - PAD * 2) * (k - 1)) / 3"
        stroke="rgba(20,18,34,.08)"
        stroke-width="1"
        vector-effect="non-scaling-stroke"
      />
      <path
        v-for="(p, i) in paths"
        :key="i"
        :d="p.d"
        :stroke="p.color"
        :stroke-width="strokeWidth"
        stroke-linecap="round"
        stroke-linejoin="round"
        vector-effect="non-scaling-stroke"
      />
    </svg>

    <div v-if="labels.length" class="axis">
      <span>{{ firstLabel }}</span>
      <span>{{ lastLabel }}</span>
    </div>
  </div>
</template>

<style scoped>
.chart {
  position: relative;
  width: 100%;
}
.chart svg {
  display: block;
  width: 100%;
  height: var(--h);
  overflow: visible;
}
.axis {
  display: flex;
  justify-content: space-between;
  margin-top: 8px;
  font-size: 9px;
  color: var(--c-dim);
}
</style>
