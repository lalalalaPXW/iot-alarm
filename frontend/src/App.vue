<script setup>
/**
 * 1920 × 1080 固定舞台，等比缩放到视口
 * 所有页面按设计稿坐标写死，靠这一层缩放适配
 */
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { RouterView } from 'vue-router'

const scale = ref(1)

function fit() {
  scale.value = Math.min(window.innerWidth / 1920, window.innerHeight / 1080)
}

onMounted(() => {
  fit()
  window.addEventListener('resize', fit)
})

onBeforeUnmount(() => window.removeEventListener('resize', fit))
</script>

<template>
  <div class="stage-wrap">
    <!-- 背景铺满整个视口，缩放后的留白也是同一片流光，不会露出黑边 -->
    <div class="mesh" />
    <div class="stage" :style="{ '--stage-scale': scale }">
      <RouterView />
    </div>
  </div>
</template>

<style scoped>
.stage-wrap {
  background: var(--c-bg);
}
</style>
