<script setup>
/**
 * 标识：被斜切一刀的圆环
 * 两段弧沿 -34° 切开，第二段沿法线错开一点
 */
import { computed } from 'vue'

const props = defineProps({
  size: { type: Number, default: 22 },
  color: { type: String, default: 'var(--c-ink)' },
})

const R = 17
const CX = 24
const CY = 24
const OFF = 3.2
const ANG = -34
const GAP = 6

const rad = (d) => (d * Math.PI) / 180

function pt(r, deg) {
  return [CX + r * Math.cos(rad(deg)), CY + r * Math.sin(rad(deg))]
}

function arc(r, a0, a1) {
  const [x1, y1] = pt(r, a0)
  const [x2, y2] = pt(r, a1)
  return `M${x1.toFixed(2)} ${y1.toFixed(2)} A${r} ${r} 0 0 1 ${x2.toFixed(2)} ${y2.toFixed(2)}`
}

const upper = computed(() => arc(R, ANG + GAP, ANG + 180 - GAP))
const lower = computed(() => arc(R, ANG + 180 + GAP, ANG + 360 - GAP))
const shift = `${(Math.sin(rad(ANG)) * OFF).toFixed(2)},${(-Math.cos(rad(ANG)) * OFF).toFixed(2)}`
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 48 48"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    class="mark"
  >
    <path :d="upper" :stroke="color" stroke-width="5.4" stroke-linecap="round" />
    <path
      :d="lower"
      :stroke="color"
      stroke-width="5.4"
      stroke-linecap="round"
      :transform="`translate(${shift})`"
    />
  </svg>
</template>

<style scoped>
.mark {
  display: block;
  overflow: visible;
}
</style>
