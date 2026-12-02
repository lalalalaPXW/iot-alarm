<script setup>
/**
 * B 守望 —— 矮宽机身 + 单只大镜头 + 侧耳盘
 * 比例：宽 300 : 高 250（体型 1 : 0.84，很扁）
 */
defineProps({
  size: { type: Number, default: 260 },
  animate: { type: Boolean, default: true },
})
</script>

<template>
  <div
    class="bot-b"
    :class="{ 'is-anim': animate }"
    :style="{ width: size + 'px', height: size * 0.84 + 'px' }"
  >
    <svg viewBox="0 0 300 250" fill="none" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <linearGradient id="b-body" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#FDBA74" />
          <stop offset="0.44" stop-color="#FB923C" />
          <stop offset="1" stop-color="#B91C1C" />
        </linearGradient>
        <radialGradient id="b-hl" cx="0.3" cy="0.1" r="0.8">
          <stop offset="0" stop-color="#fff" stop-opacity="0.32" />
          <stop offset="1" stop-color="#fff" stop-opacity="0" />
        </radialGradient>
      </defs>

      <g class="b-wobble">
        <!-- 脚 -->
        <rect x="92" y="206" width="46" height="22" rx="10" fill="#B91C1C" />
        <rect x="162" y="206" width="46" height="22" rx="10" fill="#B91C1C" />

        <!-- 机身 -->
        <rect x="22" y="30" width="256" height="186" rx="94" fill="url(#b-body)" />
        <rect x="22" y="30" width="256" height="186" rx="94" fill="url(#b-hl)" />

        <!-- 侧耳盘 -->
        <circle cx="22" cy="112" r="20" fill="#B91C1C" />
        <circle cx="22" cy="112" r="10" fill="#FDE68A" opacity="0.55" />
        <circle cx="278" cy="112" r="20" fill="#B91C1C" />
        <circle cx="278" cy="112" r="10" fill="#FDE68A" opacity="0.55" />

        <!-- 大镜头眼 -->
        <g class="b-lens" style="transform-origin: 150px 110px">
          <circle cx="150" cy="110" r="54" fill="#14102A" />
          <circle cx="150" cy="110" r="43" stroke="#FDE68A" stroke-opacity="0.55" stroke-width="4" />
          <circle cx="150" cy="110" r="30" fill="#FDE68A" />
          <circle cx="150" cy="110" r="15" fill="#14102A" />
          <circle cx="136" cy="96" r="7" fill="#fff" fill-opacity="0.92" />
        </g>

        <!-- 嘴：三点 -->
        <circle cx="136" cy="186" r="4" fill="#FDE68A" />
        <circle cx="150" cy="186" r="4" fill="#F472B6" />
        <circle cx="164" cy="186" r="4" fill="#A78BFA" />

        <!-- 短臂 -->
        <path d="M40 158 L16 196" stroke="#B91C1C" stroke-width="16" stroke-linecap="round" />
        <circle cx="16" cy="196" r="11" fill="#FDE68A" />
        <path d="M260 158 L284 122" stroke="#B91C1C" stroke-width="16" stroke-linecap="round" />
        <circle cx="284" cy="122" r="12" fill="#FDE68A" />
      </g>
    </svg>
  </div>
</template>

<style scoped>
.bot-b {
  display: inline-block;
  line-height: 0;
  filter: var(--sh-bot);
}
.bot-b svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.is-anim .b-wobble {
  transform-box: fill-box;
  transform-origin: center bottom;
  animation: b-wobble 4s var(--ease-in-out) infinite alternate;
}
@keyframes b-wobble {
  from {
    transform: rotate(-1.5deg);
  }
  to {
    transform: rotate(1.5deg);
  }
}

.is-anim .b-lens {
  animation: b-focus 6s var(--ease-in-out) infinite;
}
@keyframes b-focus {
  0%,
  82%,
  100% {
    transform: scale(1);
  }
  90% {
    transform: scale(0.92);
  }
}
</style>
