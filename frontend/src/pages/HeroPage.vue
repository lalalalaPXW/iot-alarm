<script setup>
/**
 * 首屏 —— 封面页
 * 不放任何数据模块；三只角色 + 标题 + 三条说明 + 页脚信息带
 */
import { RouterLink } from 'vue-router'
import Mark from '@/components/Mark.vue'
import BotA from '@/components/bots/BotA.vue'
import BotB from '@/components/bots/BotB.vue'
import BotC from '@/components/bots/BotC.vue'

import { useUserStore } from '@/stores/user'

const store = useUserStore()

const navs = ['总览', '设备', '问答', '审计']

const notes = [
  { no: '01', k: '实时', v: '每秒一条读数，三秒内判定' },
  { no: '02', k: '可追溯', v: '每条报警都能查到出处' },
  { no: '03', k: '会解释', v: 'AI 告诉你为什么，不只是多少' },
]

const footer = [{ k: '数据源', v: 'Kafka · Spark · MySQL · Redis' }]
</script>

<template>
  <div class="hero">
    <!-- 顶栏 -->
    <header class="nav">
      <div class="brand">
        <Mark :size="22" />
        <div class="brand-txt">
          <span class="brand-name">OBSERVATORY</span>
          <span class="brand-sub">SENSOR　JOURNAL</span>
        </div>
      </div>

      <nav class="links">
        <a v-for="(t, i) in navs" :key="t" :class="{ on: i === 0 }">{{ t }}</a>
      </nav>

      <span class="who">{{ store.user?.username }}</span>
      <RouterLink v-if="store.isLoggedIn" class="enter" to="/dashboard">进入控制台<i></i></RouterLink>
      <RouterLink v-else class="enter" to="/login">登录<i></i></RouterLink>
    </header>

    <!-- 标题 -->
    <section class="lead">
      <h1 class="t-display">
        让异常
        <span class="line2 grad">先于故障被看见</span>
      </h1>

      <div class="cta">
        <RouterLink class="btn" to="/dashboard">进入大屏</RouterLink>
        <RouterLink class="btn-ghost" to="/agent">问 KESTREL →</RouterLink>
      </div>
    </section>

    <!-- 三条说明 -->
    <ul class="notes">
      <li v-for="n in notes" :key="n.no">
        <span class="no">{{ n.no }}</span>
        <b>{{ n.k }}</b>
        <span class="nv">{{ n.v }}</span>
      </li>
    </ul>

    <!-- 三个角色 -->
    <div class="bots">
      <BotA class="bot bot-a" :size="400" />
      <BotB class="bot bot-b" :size="250" />
      <BotC class="bot bot-c" :size="156" />
    </div>

    <!-- 竖排 -->
    <p class="vertical">观测记录</p>


    <!-- 页脚信息带 -->
    <footer class="colophon">
      <div v-for="f in footer" :key="f.k" class="col">
        <span class="t-tag">{{ f.k }}</span>
        <span class="col-v">{{ f.v }}</span>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.hero {
  position: absolute;
  inset: 0;
}

/* ---------------- 顶栏 ---------------- */
.nav {
  position: absolute;
  left: 80px;
  right: 80px;
  top: 34px;
  height: 46px;
  display: flex;
  align-items: center;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand-txt {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.brand-name {
  font-family: var(--font-latin);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 3.6px;
}
.brand-sub {
  font-family: var(--font-latin);
  font-size: 8px;
  letter-spacing: 3px;
  color: var(--c-dim);
}

.links {
  margin-left: auto;
  display: flex;
  gap: 34px;
}
.links a {
  font-size: 11px;
  color: var(--c-dim);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out);
}
.links a.on,
.links a:hover {
  color: var(--c-ink);
}

.who {
  margin-left: 20px;
  font-size: 10px;
  color: var(--c-dim);
}

.enter {
  margin-left: 96px;
  font-size: 11px;
  position: relative;
  padding-bottom: 8px;
  cursor: pointer;
}
.enter i {
  display: none;
  position: absolute;
  left: 0;
  bottom: 0;
  width: 108px;
  height: 1.5px;
  background: var(--c-ink);
}

/* ---------------- 标题 ---------------- */
.lead {
  position: absolute;
  left: 76px;
  top: 148px;
}
.vol {
  margin-bottom: 12px;
}
.t-display {
  font-size: var(--t-display);
  line-height: 1.14;
  letter-spacing: 2px;
}
.line2 {
  display: block;
  margin-left: 74px;
}
.grad {
  background: linear-gradient(96deg, #9646dc 0%, #286ee9 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.sub {
  margin-top: 26px;
}
.cta {
  margin-top: 32px;
  display: flex;
  align-items: center;
  gap: 26px;
}
.hero .btn {
  text-decoration: none;
}
.btn-ghost {
  font-size: 12px;
  color: var(--c-violet);
  cursor: pointer;
}

/* ---------------- 三条说明 ---------------- */
.notes {
  position: absolute;
  left: 80px;
  top: 596px;
  width: 460px;
  list-style: none;
  margin: 0;
  padding: 16px 0 0;
  border-top: 1px solid var(--c-line);
}
.notes li {
  display: flex;
  align-items: baseline;
  gap: 10px;
  height: 52px;
}
.no {
  font-family: var(--font-mono);
  font-size: 8px;
  color: var(--c-faint);
  width: 18px;
}
.notes b {
  font-size: 12px;
  width: 62px;
}
.nv {
  font-size: 10px;
  color: var(--c-dim);
}

/* ---------------- 角色 ---------------- */
.bots {
  position: absolute;
  inset: 0;
  pointer-events: none;
}
.bot {
  position: absolute;
  transform: translate(-50%, -50%);
}
.bot-a {
  left: 1206px;
  top: 528px;
}
.bot-b {
  left: 1640px;
  top: 700px;
}
.bot-c {
  left: 1548px;
  top: 340px;
}

/* ---------------- 名牌 / 竖排 ---------------- */
.tag {
  position: absolute;
  font-size: 9px;
  color: var(--c-dim);
}
.tag-a {
  left: 980px;
  top: 768px;
  color: #7c4fd0;
}
.tag-b {
  left: 1742px;
  top: 812px;
  color: #c25537;
}
.tag-c {
  left: 1626px;
  top: 272px;
  color: #1c74b0;
}

.vertical {
  position: absolute;
  right: 56px;
  top: 300px;
  writing-mode: vertical-rl;
  font-size: 14px;
  letter-spacing: 16px;
  color: var(--c-dim);
}

/* ---------------- 页脚 ---------------- */
.colophon {
  position: absolute;
  left: 80px;
  right: 80px;
  bottom: 46px;
  padding-top: 18px;
  border-top: 1px solid var(--c-line-soft);
  display: flex;
  align-items: flex-start;
  gap: 120px;
}
.col {
  display: flex;
  flex-direction: column;
  gap: 7px;
  width: 420px;
}
.col-v {
  font-size: 10px;
  color: var(--c-sub);
}
.page-no {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 8px;
  color: var(--c-dim);
}
</style>
