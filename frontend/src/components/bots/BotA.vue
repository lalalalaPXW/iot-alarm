<script setup>
/**
 * A 探针 —— 高瘦胶囊 + 横向扫描条 + 单臂指认
 * 比例：宽 400 : 高 520（体型 1 : 1.3，别做太瘦）
 */
defineProps({
  size: { type: Number, default: 400 },
  animate: { type: Boolean, default: true },
})
</script>

<template>
  <div
    class="bot-a"
    :class="{ 'is-anim': animate }"
    :style="{ width: size + 'px', height: size * 1.3 + 'px' }"
  >
    <svg viewBox="0 0 400 520" fill="none" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <linearGradient id="a-body" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#A78BFA" />
          <stop offset="0.42" stop-color="#8B5CF6" />
          <stop offset="1" stop-color="#4C1D95" />
        </linearGradient>
        <radialGradient id="a-hl" cx="0.3" cy="0.1" r="0.8">
          <stop offset="0" stop-color="#fff" stop-opacity="0.32" />
          <stop offset="1" stop-color="#fff" stop-opacity="0" />
        </radialGradient>
      </defs>

      <g class="a-float">
        <!-- 天线 -->
        <line x1="200" y1="46" x2="200" y2="20" stroke="#4C1D95" stroke-width="8" />
        <circle class="a-tip" cx="200" cy="14" r="13" fill="#67E8F9" opacity="0.25" />
        <circle cx="200" cy="14" r="8" fill="#67E8F9" />

        <!-- 腿 -->
        <g stroke="#4C1D95" stroke-width="16" stroke-linecap="round">
          <line x1="168" y1="448" x2="164" y2="490" />
          <line x1="232" y1="448" x2="236" y2="490" />
        </g>
        <circle cx="164" cy="494" r="11" fill="#67E8F9" />
        <circle cx="236" cy="494" r="11" fill="#67E8F9" />

        <!-- 机身 -->
        <rect x="88" y="44" width="224" height="408" rx="112" fill="url(#a-body)" />
        <rect x="88" y="44" width="224" height="408" rx="112" fill="url(#a-hl)" />

        <!-- 面罩 -->
        <rect x="116" y="106" width="168" height="88" rx="26" fill="#16122A" />
        <rect
          x="117"
          y="107"
          width="166"
          height="86"
          rx="25"
          stroke="#fff"
          stroke-opacity="0.16"
        />

        <!-- 扫描条 -->
        <g class="a-scan">
          <rect x="140" y="144" width="120" height="7" rx="3.5" fill="#67E8F9" opacity="0.9" />
          <circle cx="200" cy="147" r="9" fill="#fff" />
        </g>

        <!-- 肩灯 -->
        <circle cx="108" cy="212" r="6" fill="#67E8F9" />
        <circle cx="292" cy="212" r="6" fill="#67E8F9" />

        <!-- 左臂 -->
        <path d="M88 216 L56 266" stroke="#4C1D95" stroke-width="20" stroke-linecap="round" />
        <circle cx="56" cy="266" r="14" fill="#67E8F9" />

        <!-- 右臂：指认 -->
        <g class="a-arm">
          <path
            d="M312 216 L356 166 L382 186"
            stroke="#4C1D95"
            stroke-width="20"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
          <circle cx="382" cy="186" r="16" fill="#67E8F9" />
        </g>
      </g>
    </svg>
  </div>
</template>

<style scoped>
.bot-a {
  display: inline-block;
  line-height: 0;
  filter: var(--sh-bot);
}
.bot-a svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.is-anim .a-float {
  animation: a-float var(--bot-float) var(--ease-in-out) infinite alternate;
}
@keyframes a-float {
  from {
    transform: translateY(0);
  }
  to {
    transform: translateY(-7px);
  }
}

.is-anim .a-tip {
  transform-box: fill-box;
  transform-origin: center;
  animation: a-tip 2.4s var(--ease-in-out) infinite alternate;
}
@keyframes a-tip {
  from {
    transform: scale(1);
    opacity: 0.22;
  }
  to {
    transform: scale(1.55);
    opacity: 0.5;
  }
}

.is-anim .a-scan {
  transform-box: view-box;
  animation: a-scan 12s linear infinite alternate;
}
@keyframes a-scan {
  from {
    transform: translateX(-16px);
  }
  to {
    transform: translateX(16px);
  }
}

.is-anim .a-arm {
  transform-box: view-box;
  transform-origin: 312px 216px;
  animation: a-point 5s var(--ease-in-out) infinite;
}
@keyframes a-point {
  0%,
  66%,
  100% {
    transform: rotate(0deg);
  }
  76% {
    transform: rotate(-9deg);
  }
  86% {
    transform: rotate(2deg);
  }
}
</style>
