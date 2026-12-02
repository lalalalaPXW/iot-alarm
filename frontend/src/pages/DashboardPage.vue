<script setup>
/**
 * 实时大屏 —— 六个区块，全部来自后端接口
 * /api/overview · /api/sensors · /api/stats/minute · /api/stats/sensor
 * /api/alarms/latest · /api/audit
 */
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { RouterLink } from 'vue-router'
import TrendChart from '@/components/TrendChart.vue'
import { useAlarmStream } from '@/composables/useAlarmStream'
import { useUserStore } from '@/stores/user'
import {
  getOverview,
  getDevices,
  getMinuteStats,
  getSensorStats,
  getLatestAlarms,
  getAuditLogs,
} from '@/api/dashboard'

const overview = ref(null)
const sensors = ref([])
const minutes = ref([])
const sensorStats = ref([])
const latest = ref([])
const audits = ref([])

const store = useUserStore()
const loading = ref(true)
const failed = ref(false)
const polling = ref(false) // SSE 连不上时的降级状态
let pollTimer = null

const STATUS_CN = {
  RUNNING: '运行',
  PENDING_REPAIR: '待维修',
  REPAIRING: '维修中',
  REPAIRED: '已修复',
  DISABLED: '停用',
}
const ACK_CN = { NONE: '未处置', ACKED: '已确认', PROCESSING: '处理中', CLOSED: '已关闭' }
const ACK_CLASS = { NONE: 'mute', ACKED: 'ok', PROCESSING: 'warn', CLOSED: 'mute' }
const TYPE_CN = { TEMP: '温度', HUM: '湿度' }
const LEVEL_CN = { WARNING: '一般', CRITICAL: '严重' }

const n = (v) => (v == null ? '—' : v)
const fixed = (v, d = 1) => (v == null ? '—' : Number(v).toFixed(d))
const comma = (v) => (v == null ? '—' : Number(v).toLocaleString('en-US'))

function shortTime(t) {
  if (!t) return '—'
  return String(t).slice(11, 19) || t
}

const kpis = computed(() => {
  const o = overview.value || {}
  return [
    { k: '报警率', v: fixed(o.alarmRate, 2), u: '%' },
    { k: '报文', v: comma(o.messageCount), u: '条' },
    { k: '当前告警', v: n(o.alarmingSensors), u: '台' },
    { k: '维修中', v: n(o.repairingSensors), u: '台' },
    { k: '在线', v: n(o.activeSensors), u: `/ ${sensors.value.length || 10}` },
  ]
})

const chartSeries = computed(() => [
  { name: '温度', color: '#2060d6', values: minutes.value.map((m) => m.tempCnt ?? 0) },
  { name: '湿度', color: '#96b0cc', values: minutes.value.map((m) => m.humCnt ?? 0) },
])
const chartLabels = computed(() => minutes.value.map((m) => m.minute))

const peak = computed(() => {
  const arr = minutes.value.map((m) => m.totalCnt ?? 0)
  return arr.length ? Math.max(...arr) : 0
})
const avg = computed(() => {
  const arr = minutes.value.map((m) => m.totalCnt ?? 0)
  if (!arr.length) return 0
  return Math.round((arr.reduce((a, b) => a + b, 0) / arr.length) * 10) / 10
})
const criticalRate = computed(() => {
  const o = overview.value
  if (!o || !o.alarmCount) return '—'
  return ((o.criticalCount / o.alarmCount) * 100).toFixed(1) + '%'
})

const ranks = computed(() => {
  const list = [...sensorStats.value].sort((a, b) => (b.totalCnt ?? 0) - (a.totalCnt ?? 0))
  return list.slice(0, 10)
})
const rankMax = computed(() => Math.max(1, ...ranks.value.map((r) => r.totalCnt ?? 0)))

/** AI 卡的判读：基于真实数据挑出最该关注的那台 */
const focusSensor = computed(() => {
  const alarming = sensors.value.filter((s) => s.alarming)
  if (alarming.length) {
    return alarming.sort((a, b) => (b.temperature ?? 0) - (a.temperature ?? 0))[0]
  }
  return sensors.value
    .filter((s) => s.status === 'REPAIRING' || s.status === 'PENDING_REPAIR')
    .at(0)
})

const aiLines = computed(() => {
  const s = focusSensor.value
  if (!s) return ['当前没有设备处于告警状态。', '十台传感器读数均在阈值内。']
  return [
    `${s.deviceId} 温度 ${fixed(s.temperature)}℃，`,
    `湿度 ${fixed(s.humidity)}%，位于${s.location || '—'}。`,
    `状态 ${STATUS_CN[s.status] || s.status}，最新上报 ${shortTime(s.lastEventTime)}。`,
  ]
})

async function load() {
  // 审计只有管理员能看，游客不请求，免得 401
  const jobs = [
    getOverview(),
    getDevices(),
    getMinuteStats(),
    getSensorStats(),
    getLatestAlarms(3),
  ]
  if (store.isAdmin) jobs.push(getAuditLogs(1, 4))

  const results = await Promise.allSettled(jobs)
  const [ov, se, mi, ss, la] = results
  const au = store.isAdmin ? results[5] : null

  if (ov.status === 'fulfilled') overview.value = ov.value
  if (se.status === 'fulfilled') sensors.value = se.value || []
  if (mi.status === 'fulfilled') minutes.value = mi.value || []
  if (ss.status === 'fulfilled') applyRanks(ss.value || [])
  if (la.status === 'fulfilled') latest.value = (la.value || []).slice(0, 5)
  if (au && au.status === 'fulfilled') audits.value = au.value?.list || []

  failed.value = results.every((r) => r.status === 'rejected')
  loading.value = false
}

/* ---------------- SSE 实时流 ---------------- */

/** 新到的报警先本地插一条，3 秒后再拉一次概览校准 */
let refreshTimer = null
function scheduleOverviewRefresh() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(async () => {
    try {
      overview.value = await getOverview()
      sensorStats.value = await getSensorStats()
    } catch {
      /* 静默，下一轮再说 */
    }
  }, 3000)
}

/** 收到一条新报警 */
function handleAlarm(a) {
  if (!a) return
  latest.value = [{ ...a, fresh: true }, ...latest.value].slice(0, 5)
  setTimeout(() => {
    const i = latest.value.findIndex((x) => x.id === a.id)
    if (i >= 0) latest.value[i] = { ...latest.value[i], fresh: false }
  }, 2600)
  if (overview.value) {
    overview.value = {
      ...overview.value,
      alarmCount: (overview.value.alarmCount || 0) + 1,
      tempCount: (overview.value.tempCount || 0) + (a.alarmType === 'TEMP' ? 1 : 0),
      humCount: (overview.value.humCount || 0) + (a.alarmType === 'HUM' ? 1 : 0),
      criticalCount: (overview.value.criticalCount || 0) + (a.alarmLevel === 'CRITICAL' ? 1 : 0),
    }
  }
  scheduleOverviewRefresh()
}

useAlarmStream({
  onSnapshot(payload) {
    if (payload?.overview) overview.value = payload.overview
    if (Array.isArray(payload?.latest)) latest.value = payload.latest.slice(0, 5)
    failed.value = false
  },
  onAlarm: handleAlarm,
  onStatus(s) {
    if (!s?.code) return
    const i = sensors.value.findIndex((x) => x.deviceId === s.deviceId)
    if (i >= 0) sensors.value[i] = { ...sensors.value[i], ...s }
  },
  onFallback(enabled) {
    polling.value = enabled
    clearInterval(pollTimer)
    pollTimer = enabled ? setInterval(load, 10000) : null
  },
})

/* MOCK 模式下每 6 秒造一条报警，用来预览滑入动效 */
let demo = null
if (import.meta.env.DEV && import.meta.env.VITE_MOCK === '1') {
  let n = 0
  demo = setInterval(() => {
    n += 1
    handleAlarm({
      id: `demo-${n}`,
      deviceId: 'sensor_003',
      alarmType: n % 2 ? 'TEMP' : 'HUM',
      metricValue: n % 2 ? 31.2 : 61.4,
      level: 'WARNING',
      eventTime: new Date().toISOString().slice(0, 19).replace('T', ' '),
      ackStatus: 'NONE',
    })
  }, 6000)
}

/** 数据是否已经停了：最新一条报警超过 2 分钟没有更新 */
const stale = ref(false)
let beat = null

/** 每次心跳只刷「概览 + 最新报警」，很轻 */
let tick = 0

/** 排行变化太慢，给每台设备算「比刚进页面时多了多少」，让增长看得见 */
const rankBase = ref({})

function applyRanks(list) {
  const base = rankBase.value
  const first = Object.keys(base).length === 0
  sensorStats.value = list.map((s) => {
    if (first) base[s.deviceId] = s.totalCnt
    const b = base[s.deviceId] ?? s.totalCnt
    return { ...s, delta: s.totalCnt - b }
  })
  if (first) rankBase.value = { ...base }
}

async function beat_() {
  tick += 1
  // 每 5 秒：顶部数字 + 最新报警 + 设备表（设备和读数也要跟着动）
  // 每 15 秒：趋势图和排行（变化慢，不用那么勤）
  const jobs = [getOverview(), getLatestAlarms(3), getDevices(), getMinuteStats()]
  const withSlow = tick % 3 === 0
  if (withSlow) jobs.push(getSensorStats())

  const results = await Promise.allSettled(jobs)
  const [ov, la, de, mi] = results

  if (ov.status === 'fulfilled') {
    overview.value = ov.value
    failed.value = false
  }

  if (de.status === 'fulfilled') {
    sensors.value = de.value || []
  }

  if (la.status === 'fulfilled') {
    latest.value = (la.value || []).slice(0, 5)
    const newest = latest.value[0]?.eventTime
    if (newest) {
      const t = new Date(String(newest).replace('T', ' ').replace(/-/g, '/')).getTime()
      stale.value = Date.now() - t > 120000
    }
  }

  if (mi.status === 'fulfilled') minutes.value = mi.value || []

  if (withSlow) {
    const ss = results[4]
    if (ss?.status === 'fulfilled') applyRanks(ss.value || [])
  }
}

onMounted(async () => {
  // 大屏是公开页，守卫不会去确认登录态；这里补一次，
  // 否则管理员登录后直接看大屏，右上角没名字、审计也拉不到
  await store.ensureLoaded()
  load()
  beat = setInterval(beat_, 5000)
})
onBeforeUnmount(() => {
  clearInterval(beat)
  clearInterval(pollTimer)
  clearTimeout(refreshTimer)
  clearInterval(demo)
})
</script>

<template>
  <div class="board">
    <!-- 顶栏 -->
    <header class="nav">
      <span class="dot" />
      <b>OBSERVATORY</b>
      <span class="site">一号站</span>
      <nav class="links">
        <RouterLink to="/dashboard">大屏</RouterLink>
        <RouterLink v-if="store.isLoggedIn" to="/agent">问答</RouterLink>
        <RouterLink v-if="store.isLoggedIn" to="/reports">报告</RouterLink>
        <RouterLink v-if="store.isLoggedIn" to="/alarms">报警处置</RouterLink>
        <RouterLink v-if="store.isAdmin" to="/admin/devices">设备</RouterLink>
        <RouterLink v-if="store.isAdmin" to="/admin/audit">审计</RouterLink>
        <RouterLink v-if="!store.isLoggedIn" to="/login">登录</RouterLink>
      </nav>
      <span class="clock">{{ overview?.date || '—' }}</span>
      <span class="nav-user">{{ store.isLoggedIn ? store.user?.username + ' · ' + (store.isAdmin ? '管理员' : '值班员') : '游客' }}</span>
      <span class="live" :class="{ degraded: polling || stale, stale }">
        {{ stale ? '数据已停' : polling ? '轮询 10s' : 'LIVE' }}
      </span>
    </header>

    <p v-if="failed" class="banner">接口未连通，正在显示空状态（启动后端后自动恢复）</p>

    <!-- KPI -->
    <section class="kpi">
      <p class="sec-tag">01　今日　TODAY</p>
      <div class="big t-num">{{ comma(overview?.alarmCount) }}</div>
      <p class="big-sub">次　严重 {{ comma(overview?.criticalCount) }}　·　温度 {{ comma(overview?.tempCount) }}　湿度 {{ comma(overview?.humCount) }}</p>

      <div class="stats">
        <div v-for="(s, i) in kpis" :key="s.k" class="stat" :class="{ first: i === 0 }">
          <span class="sk">{{ s.k }}</span>
          <span class="sv t-num">{{ s.v }}<i>{{ s.u }}</i></span>
        </div>
      </div>
    </section>

    <hr class="rule" />

    <!-- 左：设备档案 -->
    <section class="block devices">
      <p class="sec-tag">02　设备档案　DEVICES</p>
      <div class="thead">
        <span class="c-name">编号</span>
        <span class="c-temp">温度</span>
        <span class="c-hum">湿度</span>
        <span class="c-time">上报</span>
        <span class="c-stat">状态</span>
      </div>
      <hr class="hair" />
      <ul class="rows">
        <li v-for="s in sensors" :key="s.deviceId">
          <span class="c-name">
            <i class="led" :class="{ alarm: s.alarming, off: s.status === 'DISABLED' }" />
            {{ s.deviceId }}
          </span>
          <span class="c-temp t-num" :class="{ hot: s.temperature > 30 }">{{ fixed(s.temperature) }}</span>
          <span class="c-hum t-num" :class="{ hot: s.humidity > 60 }">{{ fixed(s.humidity) }}</span>
          <span class="c-time">{{ shortTime(s.lastEventTime) }}</span>
          <span class="c-stat" :class="{ warn: s.status === 'REPAIRING' || s.status === 'PENDING_REPAIR' }">
            {{ STATUS_CN[s.status] || s.status }}
          </span>
        </li>
        <li v-if="!sensors.length" class="empty">暂无数据</li>
      </ul>
    </section>

    <!-- 左：最近报警 -->
    <section class="block recent">
      <p class="sec-tag">03　最近报警　LOG</p>
      <ul class="log">
        <li v-for="a in latest" :key="a.id" :class="{ fresh: a.fresh }">
          <span class="lt">{{ shortTime(a.eventTime) }}</span>
          <span class="ln">{{ a.deviceId }}</span>
          <span class="lk">{{ TYPE_CN[a.alarmType] || a.alarmType }}</span>
          <span class="lv t-num" :class="{ hot: a.alarmLevel === 'CRITICAL' }">{{ fixed(a.metricValue) }}</span>
          <span class="ll" :class="{ hot: a.alarmLevel === 'CRITICAL' }">{{ LEVEL_CN[a.alarmLevel] || a.alarmLevel }}</span>
          <span class="la" :class="ACK_CLASS[a.ackStatus]">{{ ACK_CN[a.ackStatus] || '未处置' }}</span>
        </li>
        <li v-if="!latest.length" class="empty">暂无报警</li>
      </ul>
    </section>

    <!-- 中：趋势 -->
    <section class="block trend">
      <p class="sec-tag">04　报警趋势　TREND / 60 MIN</p>
      <TrendChart :series="chartSeries" :labels="chartLabels" :height="196" />
      <p class="trend-note">
        峰值 {{ peak }}　·　均值 {{ avg }}　·　严重占比 {{ criticalRate }}
      </p>
    </section>

    <!-- 中：排行 -->
    <section class="block ranking">
      <p class="sec-tag">05　累计报警排行　RANKING</p>
      <ul class="rank">
        <li v-for="r in ranks" :key="r.deviceId">
          <span class="rn">{{ r.deviceId }}</span>
          <span class="rv t-num">
            {{ comma(r.totalCnt) }}
            <em v-if="r.delta > 0" class="grow">+{{ r.delta }}</em>
          </span>
          <span class="rbar">
            <i class="rfill" :style="{ width: ((r.totalCnt / rankMax) * 100) + '%' }" :class="{ top: r === ranks[0] }" />
          </span>
        </li>
      </ul>
      <p v-if="!ranks.length" class="empty sm">暂无统计</p>
    </section>

    <!-- 右：AI 判读 -->
    <section class="block ai">
      <p class="sec-tag">06　KESTREL</p>
      <div class="ai-body">
        <p class="ai-t">AI 助手　只读，不改状态</p>
        <p v-for="(l, i) in aiLines" :key="i" class="ai-l">{{ l }}</p>
        <RouterLink class="ai-btn" to="/agent">进入对话</RouterLink>
      </div>
    </section>

    <!-- 右：审计 -->
    <section class="block audit">
      <p class="sec-tag">07　审计轨迹　AUDIT　<RouterLink v-if="store.isAdmin" class="audit-more" to="/admin/audit">全部 →</RouterLink></p>
      <ul class="logs">
        <li v-for="a in audits" :key="a.id">
          <i class="pt" />
          <span class="at">{{ shortTime(a.createdAt) }}</span>
          <span class="aw">{{ a.sysName }}</span>
          <span class="ax">{{ a.reason || `${a.fromValue || ''} → ${a.toValue || ''}` }}</span>
        </li>
        <li v-if="!audits.length" class="empty">暂无记录</li>
      </ul>
    </section>

    <footer class="foot">
      <span>OBSERVATORY　SENSOR JOURNAL　·　02 实时大屏</span>
      <span class="right">02 / 04</span>
    </footer>
  </div>
</template>

<style scoped>
.board {
  position: absolute;
  inset: 0;
}

/* ---------- 顶栏 ---------- */
.nav {
  position: absolute;
  left: 56px;
  right: 56px;
  top: 34px;
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
}
.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--c-ink);
}
.site {
  color: var(--c-dim);
  font-size: 11px;
}
.nav-user {
  margin-left: 14px;
  font-size: 10px;
  color: var(--c-dim);
}
.links {
  margin-left: 48px;
  display: flex;
  gap: 26px;
  font-size: 11px;
  color: var(--c-dim);
}
.links a {
  color: inherit;
  text-decoration: none;
}
.links a.router-link-active {
  color: var(--c-ink);
}
.clock {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--c-sub);
}
.live {
  font-family: var(--font-latin);
  font-size: 9px;
  letter-spacing: 2px;
  color: var(--c-ok);
}
.live.stale {
  color: var(--c-danger);
}
.live.stale::before {
  background: var(--c-danger);
}
.live.degraded {
  color: var(--c-warn);
}

.banner {
  position: absolute;
  left: 56px;
  top: 62px;
  font-size: 10px;
  color: var(--c-warn);
}

/* ---------- KPI ---------- */
.kpi {
  position: absolute;
  left: 56px;
  top: 118px;
  right: 56px;
}
.sec-tag {
  font-size: 9px;
  letter-spacing: 2.4px;
  color: var(--c-dim);
}
.big {
  font-size: 92px;
  margin-top: 8px;
  letter-spacing: -1px;
}
.big-sub {
  margin-top: 6px;
  font-size: 10px;
  color: var(--c-sub);
}
.stats {
  position: absolute;
  left: 500px;
  top: 26px;
  display: flex;
  gap: 0;
}
.stat {
  width: 232px;
  padding-left: 26px;
  border-left: 1px solid var(--c-line);
}
.stat.first {
  border-left: 0;
}
.sk {
  display: block;
  font-size: 10px;
  color: var(--c-dim);
}
.sv {
  display: block;
  margin-top: 6px;
  font-size: 34px;
}
.sv i {
  font-family: var(--font-cn);
  font-style: normal;
  font-size: 9px;
  color: var(--c-dim);
  margin-left: 4px;
}

.rule {
  position: absolute;
  left: 56px;
  right: 56px;
  top: 278px;
  height: 1px;
  border: 0;
  background: var(--c-line);
}

/* ---------- 区块通用 ---------- */
.block {
  position: absolute;
}
.hair {
  height: 1px;
  border: 0;
  background: var(--c-line-soft);
  margin: 10px 0 0;
}
.empty {
  font-size: 10px;
  color: var(--c-faint);
  padding: 12px 0;
}
.empty.sm {
  padding: 4px 0;
}

/* ---------- 设备档案 ---------- */
.devices {
  left: 56px;
  top: 300px;
  width: 600px;
}
.thead,
.rows li {
  display: flex;
  align-items: center;
  font-size: 10px;
}
.thead {
  margin-top: 22px;
  color: var(--c-dim);
  font-size: 9px;
}
.c-name {
  width: 196px;
}
.c-temp {
  width: 68px;
}
.c-hum {
  width: 76px;
}
.c-time {
  width: 92px;
  color: var(--c-dim);
  font-family: var(--font-mono);
  font-size: 9px;
}
.c-stat {
  width: 80px;
  color: var(--c-sub);
}
.rows {
  list-style: none;
  margin: 0;
  padding: 0;
}
.rows li {
  height: 40px;
  border-bottom: 1px solid var(--c-line-hair);
}
.c-temp,
.c-hum {
  font-size: 14px;
}
.hot {
  color: var(--c-danger);
}
.led {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-right: 8px;
  background: var(--c-ok);
}
.led.alarm {
  background: var(--c-danger);
}
.led.off {
  background: var(--c-faint);
}
.c-stat.warn {
  color: var(--c-danger);
}

/* ---------- 最近报警 ---------- */
.recent {
  left: 56px;
  top: 812px;
  width: 600px;
}
.log {
  list-style: none;
  margin: 14px 0 0;
  padding: 0;
  /* 固定 5 行高度，多的裁掉，避免压到页脚 */
  max-height: 200px;
  overflow: hidden;
}
.log li {
  display: flex;
  align-items: center;
  height: 40px;
  border-bottom: 1px solid var(--c-line-hair);
  font-size: 10px;
}
/* 新报警滑入 */
.log li.fresh {
  animation: alarm-in 420ms var(--ease-out) both;
}
@keyframes alarm-in {
  from {
    opacity: 0;
    transform: translateX(-14px);
    background: rgba(139, 92, 246, 0.16);
  }
  60% {
    background: rgba(139, 92, 246, 0.12);
  }
  to {
    opacity: 1;
    transform: translateX(0);
    background: transparent;
  }
}
.lt {
  width: 84px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-dim);
}
.ln {
  width: 112px;
  font-family: var(--font-mono);
}
.lk {
  width: 52px;
  color: var(--c-sub);
}
.lv {
  width: 58px;
  font-size: 13px;
}
.ll {
  width: 52px;
  color: var(--c-sub);
}
.ll.hot {
  color: var(--c-danger);
}
.la {
  margin-left: auto;
  font-size: 9px;
}
.la.ok {
  color: var(--c-ok);
}
.la.warn {
  color: var(--c-warn);
}
.la.mute {
  color: var(--c-faint);
}

/* ---------- 趋势 ---------- */
.trend {
  left: 700px;
  top: 300px;
  width: 660px;
}
.trend-note {
  margin-top: 10px;
  font-size: 9px;
  color: var(--c-sub);
}

/* ---------- 排行 ---------- */
.ranking {
  left: 700px;
  top: 640px;
  width: 660px;
}
.rank {
  list-style: none;
  margin: 22px 0 0;
  padding: 0;
}
.rank li {
  display: flex;
  align-items: center;
  height: 26px;
  font-size: 9px;
}
.rn {
  width: 120px;
  font-family: var(--font-mono);
}
.rv {
  width: 74px;
  font-size: 12px;
  color: var(--c-sub);
  text-align: right;
  padding-right: 16px;
}
.rbar {
  flex: 1;
  height: 5px;
  border-radius: 3px;
  background: rgba(20, 18, 34, 0.07);
  overflow: hidden;
}
.grow {
  margin-left: 6px;
  font-family: var(--font-mono);
  font-size: 9px;
  font-style: normal;
  color: var(--c-ok);
}
.rfill {
  display: block;
  height: 100%;
  background: var(--c-violet);
  transition: width var(--dur-slow) var(--ease-out);
}
.rfill.top {
  background: var(--c-danger);
}

/* ---------- AI ---------- */
.ai {
  left: 1420px;
  top: 300px;
  width: 444px;
}
.ai-body {
  margin-top: 14px;
  padding: 20px 22px 18px;
  border-left: 3px solid var(--c-violet);
  background: var(--c-panel);
}
.ai-t {
  font-size: 11px;
  font-weight: 700;
  margin-bottom: 12px;
}
.ai-l {
  font-size: 11px;
  line-height: 1.8;
  color: var(--c-sub);
}
.ai-btn {
  display: block;
  margin-top: 18px;
  height: 38px;
  line-height: 38px;
  text-align: center;
  border-radius: var(--r-pill);
  background: var(--c-ink);
  color: #fff;
  font-size: 10px;
}

/* ---------- 审计 ---------- */
.audit-more {
  color: var(--c-violet);
  margin-left: 8px;
  text-decoration: none;
}
.audit {
  left: 1420px;
  top: 640px;
  width: 444px;
}
.logs {
  list-style: none;
  margin: 18px 0 0;
  padding: 0;
}
.logs li {
  position: relative;
  padding: 0 0 16px 16px;
  border-left: 1px solid var(--c-line-soft);
  font-size: 10px;
}
.pt {
  position: absolute;
  left: -3.5px;
  top: 4px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--c-violet);
}
.at {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-dim);
  margin-right: 10px;
}
.aw {
  color: var(--c-violet);
  font-family: var(--font-mono);
}
.ax {
  display: block;
  margin-top: 4px;
  color: var(--c-sub);
}

/* ---------- 页脚 ---------- */
.foot {
  position: absolute;
  left: 56px;
  right: 56px;
  bottom: 44px;
  padding-top: 16px;
  border-top: 1px solid var(--c-line-soft);
  display: flex;
  justify-content: space-between;
  font-size: 8px;
  letter-spacing: 2.4px;
  color: var(--c-dim);
  font-family: var(--font-latin);
}
</style>
