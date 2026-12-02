<script setup>
/**
 * D 门卫 —— 拱形机身 + 门镜 + 胸口钥匙孔 + 证件牌
 * 出场位置：登录页（从画框底部探头）
 *
 * keyLevel: 0~1，密码输入长度 → 钥匙孔亮度
 */
const props = defineProps({
  size: { type: Number, default: 330 },
  animate: { type: Boolean, default: true },
  keyLevel: { type: Number, default: 0.35 },
  look: { type: Number, default: 0 },
})
</script>

<template>
  <div
    class="bot-d"
    :class="{ 'is-anim': animate }"
    :style="{ width: size + 'px', height: size * 1.14 + 'px' }"
  >
    <svg viewBox="0 0 220 250" fill="none" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <linearGradient id="d-body" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#818CF8" />
          <stop offset="0.46" stop-color="#6366F1" />
          <stop offset="1" stop-color="#312E81" />
        </linearGradient>
        <radialGradient id="d-hl" cx="0.3" cy="0.1" r="0.75">
          <stop offset="0" stop-color="#fff" stop-opacity="0.3" />
          <stop offset="1" stop-color="#fff" stop-opacity="0" />
        </radialGradient>
      </defs>

      <g class="d-breathe">
        <!-- 基座 -->
        <rect x="6" y="232" width="208" height="14" rx="6" fill="#312E81" />

        <!-- 拱形机身 -->
        <path d="M22 232 V110 A88 88 0 0 1 198 110 V232 Z" fill="url(#d-body)" />
        <path d="M22 232 V110 A88 88 0 0 1 198 110 V232 Z" fill="url(#d-hl)" />

        <!-- 门楣帽檐 -->
        <rect x="24" y="116" width="172" height="10" rx="5" fill="#312E81" />
        <rect x="24" y="116" width="172" height="3" rx="1.5" fill="#fff" fill-opacity="0.18" />

        <!-- 门镜 -->
        <g class="d-eye" :style="{ transform: `translateX(${look * 4}px)` }">
          <circle cx="110" cy="72" r="21" fill="#14102A" />
          <circle cx="110" cy="72" r="15" stroke="#6EE7B7" stroke-width="3" />
          <circle cx="110" cy="72" r="8" fill="#6EE7B7" />
          <circle cx="106" cy="68" r="3" fill="#fff" fill-opacity="0.9" />
        </g>

        <!-- 钥匙孔 -->
        <circle cx="110" cy="168" r="24" stroke="#6EE7B7" stroke-opacity="0.35" stroke-width="2" />
        <circle class="d-key" cx="110" cy="166" r="18" fill="#100E20" />
        <path d="M101 170 h18 l6 34 h-30 z" fill="#100E20" />
        <circle
          class="d-key-light"
          cx="110"
          cy="166"
          r="9"
          fill="#6EE7B7"
          :style="{ opacity: 0.25 + keyLevel * 0.75 }"
        />

        <!-- 小臂 + 证件牌 -->
        <path d="M22 176 L6 198" stroke="#312E81" stroke-width="11" stroke-linecap="round" />
        <circle cx="6" cy="198" r="8" fill="#6EE7B7" />
        <path d="M198 176 L214 154" stroke="#312E81" stroke-width="11" stroke-linecap="round" />
        <g class="d-badge">
          <rect x="200" y="116" width="30" height="22" rx="4" fill="#fff" fill-opacity="0.95" />
          <rect x="205" y="123" width="20" height="2.5" rx="1.25" fill="#9A96AE" />
          <rect x="205" y="129" width="13" height="2.5" rx="1.25" fill="#C9C5D8" />
        </g>
      </g>
    </svg>
  </div>
</template>

<style scoped>
.bot-d {
  display: inline-block;
  line-height: 0;
  filter: var(--sh-bot);
}
.bot-d svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.is-anim .d-breathe {
  transform-box: fill-box;
  transform-origin: center bottom;
  animation: d-breathe var(--bot-breathe) var(--ease-in-out) infinite alternate;
}
@keyframes d-breathe {
  from {
    transform: scale(1);
  }
  to {
    transform: scale(1.012);
  }
}

.is-anim .d-eye {
  transition: transform var(--dur-base) var(--ease-out);
}

.is-anim .d-key-light {
  transition: opacity var(--dur-base) linear;
}

.is-anim .d-badge {
  transform-box: view-box;
  transform-origin: 215px 116px;
  animation: d-badge 2.4s var(--ease-in-out) infinite alternate;
}
@keyframes d-badge {
  from {
    transform: rotate(-2deg);
  }
  to {
    transform: rotate(2deg);
  }
}
</style>
