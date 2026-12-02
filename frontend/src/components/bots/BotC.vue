<script setup>
/**
 * C 信使 —— 小方块 + 波形屏 + 履带 + 螺旋桨
 * 比例：宽 230 : 高 250
 */
defineProps({
  size: { type: Number, default: 156 },
  animate: { type: Boolean, default: true },
})
</script>

<template>
  <div
    class="bot-c"
    :class="{ 'is-anim': animate }"
    :style="{ width: size + 'px', height: size * 1.09 + 'px' }"
  >
    <svg viewBox="0 0 230 250" fill="none" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <linearGradient id="c-body" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#67E8F9" />
          <stop offset="0.46" stop-color="#22D3EE" />
          <stop offset="1" stop-color="#1D4ED8" />
        </linearGradient>
        <radialGradient id="c-hl" cx="0.3" cy="0.1" r="0.8">
          <stop offset="0" stop-color="#fff" stop-opacity="0.32" />
          <stop offset="1" stop-color="#fff" stop-opacity="0" />
        </radialGradient>
      </defs>

      <g class="c-bob">
        <!-- 履带 -->
        <rect x="40" y="176" width="58" height="40" rx="16" fill="#1C182E" />
        <rect x="132" y="176" width="58" height="40" rx="16" fill="#1C182E" />
        <g fill="#fff" fill-opacity="0.32">
          <circle cx="56" cy="196" r="3.5" />
          <circle cx="69" cy="196" r="3.5" />
          <circle cx="82" cy="196" r="3.5" />
          <circle cx="148" cy="196" r="3.5" />
          <circle cx="161" cy="196" r="3.5" />
          <circle cx="174" cy="196" r="3.5" />
        </g>

        <!-- 机身 -->
        <rect x="36" y="46" width="158" height="134" rx="46" fill="url(#c-body)" />
        <rect x="36" y="46" width="158" height="134" rx="46" fill="url(#c-hl)" />

        <!-- 屏幕脸 -->
        <rect x="58" y="74" width="114" height="58" rx="14" fill="#121022" />
        <path
          class="c-wave"
          d="M70 103 q8 -16 16 0 t16 0 t16 0 t16 0 t16 0"
          stroke="#A5F3FC"
          stroke-width="4"
          stroke-linecap="round"
          fill="none"
        />

        <!-- 螺旋桨 -->
        <g class="c-prop">
          <line x1="92" y1="26" x2="138" y2="26" stroke="#A5F3FC" stroke-width="5" stroke-linecap="round" />
        </g>
        <line x1="115" y1="46" x2="115" y2="26" stroke="#1D4ED8" stroke-width="7" />
        <circle cx="115" cy="26" r="5" fill="#A5F3FC" />

        <!-- 手臂 -->
        <path d="M194 120 L214 96" stroke="#1D4ED8" stroke-width="13" stroke-linecap="round" />
        <circle cx="214" cy="96" r="10" fill="#A5F3FC" />
        <path d="M36 120 L16 142" stroke="#1D4ED8" stroke-width="13" stroke-linecap="round" />
        <circle cx="16" cy="142" r="9" fill="#A5F3FC" />
      </g>
    </svg>
  </div>
</template>

<style scoped>
.bot-c {
  display: inline-block;
  line-height: 0;
  filter: var(--sh-bot);
}
.bot-c svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.is-anim .c-bob {
  animation: c-bob var(--bot-float) var(--ease-in-out) infinite alternate;
}
@keyframes c-bob {
  from {
    transform: translateY(0);
  }
  to {
    transform: translateY(-6px);
  }
}

.is-anim .c-prop {
  transform-box: view-box;
  transform-origin: 115px 26px;
  animation: c-prop 0.6s linear infinite;
}
@keyframes c-prop {
  to {
    transform: rotate(360deg);
  }
}

.is-anim .c-wave {
  stroke-dasharray: 15 9;
  animation: c-wave 2s linear infinite;
}
@keyframes c-wave {
  to {
    stroke-dashoffset: -48;
  }
}
</style>
