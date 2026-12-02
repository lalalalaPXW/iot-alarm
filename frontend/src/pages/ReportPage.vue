<script setup>
/**
 * 报告页 —— 一份「数据刊物」
 * 左：报告列表 + 生成按钮；右：正文（摘要数字 / 叙述 / 四章节）
 */
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { listReports, getReport, generateReport } from '@/api/report'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const router = useRouter()

/** 退出登录：清会话后回首屏 */
function relogin() {
  router.push('/login')
}

async function quit() {
  await store.logout()
  router.push('/')
}

const list = ref([])
const current = ref(null)
const loading = ref(false)
const generating = ref(false)
const error = ref('')
const needRelogin = ref(false)

const sectionIcon = { top: '01', critical: '02', repair: '03', trend: '04' }

const summaryItems = computed(() => {
  const s = current.value?.summary
  if (!s) return []
  return [
    { k: '报警总数', v: s.alarmCount ?? '—', u: '次' },
    { k: '严重报警', v: s.criticalCount ?? '—', u: '次' },
    { k: '报警设备', v: s.alarmingSensors ?? '—', u: '台' },
    { k: '维修中', v: s.repairingSensors ?? '—', u: '台' },
    { k: '报文', v: s.messageCount ?? '—', u: '条' },
    { k: '报警率', v: s.alarmRate != null ? Number(s.alarmRate).toFixed(2) : '—', u: '%' },
  ]
})

async function loadList(selectFirst = true) {
  try {
    const page = await listReports(1, 20)
    list.value = page?.list || []
    if (selectFirst && list.value.length) {
      await select(list.value[0].id)
    }
  } catch (e) {
    needRelogin.value = !!e.needLogin
    error.value = e.needLogin ? '登录已失效（后端重启过），请重新登录' : e.message
  }
}

async function select(id) {
  try {
    current.value = await getReport(id)
    error.value = ''
  } catch (e) {
    needRelogin.value = !!e.needLogin
    error.value = e.needLogin ? '登录已失效（后端重启过），请重新登录' : e.message
  }
}

async function generate() {
  if (generating.value) return
  generating.value = true
  error.value = ''
  try {
    const r = await generateReport()
    await loadList(false)
    current.value = r
    if (!list.value.find((x) => x.id === r.id)) {
      list.value.unshift({ id: r.id, title: r.title, reportDate: r.reportDate, type: r.type })
    }
  } catch (e) {
    needRelogin.value = !!e.needLogin
    error.value = e.needLogin ? '登录已失效（后端重启过），请重新登录' : e.message
  } finally {
    generating.value = false
  }
}

const maxTrend = computed(() => {
  const sec = (current.value?.sections || []).find((x) => x.key === 'trend')
  const arr = (sec?.data || []).map((d) => d.totalCnt || 0)
  return Math.max(1, ...arr)
})
function printIt() {
  window.print()
}

onMounted(() => loadList())
</script>

<template>
  <div class="report-page">
    <header class="nav">
      <span class="dot" />
      <b>OBSERVATORY</b>
      <span class="site">报告</span>
      <nav class="links">
        <RouterLink to="/dashboard">大屏</RouterLink>
        <RouterLink to="/agent">问答</RouterLink>
        <RouterLink to="/reports">报告</RouterLink>
      </nav>
      <span class="who">
        {{ store.user?.username || '游客' }}
        <em v-if="store.isLoggedIn">{{ store.isAdmin ? '管理员' : '值班员' }}</em>
        <a v-if="store.isLoggedIn" class="quit" @click="quit">退出</a>
      </span>
    </header>

    <!-- 左：列表 -->
    <aside class="side">
      <p class="sec-tag">08　分析报告　REPORTS</p>

      <div class="actions">
        <button class="gen" :disabled="generating || !store.isAdmin" @click="generate">
          {{ generating ? '生成中…' : '生成今日报告' }}
        </button>
        <p v-if="!store.isAdmin" class="ro">需要管理员权限</p>
      </div>

      <ul class="list">
        <li
          v-for="r in list"
          :key="r.id"
          :class="{ on: current?.id === r.id }"
          @click="select(r.id)"
        >
          <span class="ld">{{ r.reportDate }}</span>
          <span class="lt">{{ r.title }}</span>
          <span class="lg">{{ r.generator === 'AI' ? 'AI' : '模板' }}</span>
        </li>
        <li v-if="!list.length" class="empty">还没有报告</li>
      </ul>
    </aside>

    <!-- 右：正文 -->
    <main class="doc">
      <p v-if="error" class="err">
        {{ error }}
        <a v-if="needRelogin" class="relogin" @click="relogin">去登录 →</a>
      </p>

      <template v-if="current">
        <div class="doc-head">
          <p class="eyebrow t-tag">
            {{ current.type === 'DAILY' ? 'DAILY REPORT' : 'REPORT' }}　·　{{ current.reportDate }}
          </p>
          <h1 class="doc-title">{{ current.title }}</h1>
          <p class="doc-meta">
            {{ current.createdByName || '—' }}　·　{{ current.createdAt }}　·　{{
              current.generator === 'AI' ? 'AI 生成' : '模板生成'
            }}
          </p>
          <button class="print" @click="printIt">打印 / 存 PDF</button>
        </div>

        <hr class="rule" />

        <!-- 摘要数字 -->
        <div class="summary">
          <div v-for="s in summaryItems" :key="s.k" class="sm">
            <span class="sk">{{ s.k }}</span>
            <span class="sv t-num">{{ s.v }}<i>{{ s.u }}</i></span>
          </div>
        </div>

        <!-- 叙述 -->
        <p v-if="current.narrative" class="narrative">{{ current.narrative }}</p>

        <!-- 章节 -->
        <section v-for="(sec, i) in current.sections" :key="sec.key" class="chapter">
          <h2 class="ch-title">
            <span class="ch-no">{{ String(i + 1).padStart(2, '0') }}</span>
            {{ sec.title }}
          </h2>

          <p v-if="!sec.data || !sec.data.length" class="ch-empty">本章节暂无数据</p>

          <!-- 排行 -->
          <ul v-else-if="sec.key === 'top'" class="rows">
            <li v-for="(d, k) in sec.data" :key="k">
              <span class="rn">{{ k + 1 }}</span>
              <span class="rd">{{ d.deviceId }}</span>
              <span class="rname">{{ d.name }}</span>
              <span class="rv t-num">{{ d.totalCnt }}</span>
            </li>
          </ul>

          <!-- 严重报警 -->
          <ul v-else-if="sec.key === 'critical'" class="rows">
            <li v-for="(d, k) in sec.data" :key="k">
              <span class="rn">{{ k + 1 }}</span>
              <span class="rd">{{ d.deviceId }}</span>
              <span class="rname">{{ d.alarmType === 'TEMP' ? '温度' : '湿度' }} {{ d.metricValue }}</span>
              <span class="rv">{{ String(d.eventTime).slice(11, 19) }}</span>
            </li>
          </ul>

          <!-- 维修 -->
          <ul v-else-if="sec.key === 'repair'" class="rows">
            <li v-for="(d, k) in sec.data" :key="k">
              <span class="rn">{{ k + 1 }}</span>
              <span class="rd">{{ d.deviceId }}</span>
              <span class="rname">{{ d.location }}　·　{{ d.status }}</span>
              <span class="rv small">{{ d.reason || '—' }}</span>
            </li>
          </ul>

          <!-- 趋势（迷你条形） -->
          <div v-else-if="sec.key === 'trend'" class="spark">
            <i
              v-for="(d, k) in sec.data"
              :key="k"
              :style="{ height: Math.max(2, Math.min(100, (d.totalCnt / maxTrend) * 100)) + '%' }"
              :title="d.minute + ' · ' + d.totalCnt"
            />
          </div>
        </section>
      </template>

      <p v-else-if="!error" class="empty-doc">左侧选一份报告，或点「生成今日报告」</p>
    </main>
  </div>
</template>



<style scoped>
.report-page {
  position: absolute;
  inset: 0;
}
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
.links {
  margin-left: auto;
  display: flex;
  gap: 26px;
  font-size: 11px;
  color: var(--c-dim);
}
.links a.router-link-active {
  color: var(--c-ink);
}
.who em {
  font-style: normal;
  margin-left: 8px;
  color: var(--c-faint);
  font-size: 10px;
}
.quit {
  margin-left: 10px;
  color: var(--c-violet);
  cursor: pointer;
  font-size: 10px;
}
.who {
  margin-left: 34px;
  font-size: 11px;
  color: var(--c-sub);
}

/* ---------- 左 ---------- */
.side {
  position: absolute;
  left: 56px;
  top: 118px;
  width: 300px;
  bottom: 50px;
}
.sec-tag {
  font-size: 9px;
  letter-spacing: 2.4px;
  color: var(--c-dim);
}
.actions {
  margin: 20px 0 18px;
}
.gen {
  width: 100%;
  height: 42px;
  border-radius: var(--r-pill);
  background: var(--c-ink);
  color: #fff;
  font-size: 11px;
}
.gen:disabled {
  opacity: 0.35;
  cursor: default;
}
.ro {
  margin-top: 8px;
  font-size: 9px;
  color: var(--c-faint);
}

.list {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 640px;
  overflow-y: auto;
}
.list li {
  position: relative;
  padding: 12px 0 12px 12px;
  border-bottom: 1px solid var(--c-line-hair);
  cursor: pointer;
}
.list li.on::before {
  content: '';
  position: absolute;
  left: 0;
  top: 14px;
  width: 2px;
  height: 16px;
  background: var(--c-violet);
}
.ld {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-dim);
}
.lt {
  display: block;
  margin-top: 4px;
  font-size: 11px;
}
.lg {
  position: absolute;
  right: 0;
  top: 12px;
  font-size: 8px;
  color: var(--c-faint);
}
.empty {
  font-size: 10px;
  color: var(--c-faint);
  padding: 12px 0;
}

/* ---------- 右 ---------- */
.doc {
  position: absolute;
  left: 400px;
  right: 56px;
  top: 118px;
  bottom: 40px;
  overflow-y: auto;
  padding-right: 18px;
}
.doc-head {
  position: relative;
}
.eyebrow {
  letter-spacing: 3.2px;
}
.doc-title {
  margin-top: 12px;
  font-size: 40px;
  font-weight: 700;
  letter-spacing: 1px;
}
.doc-meta {
  margin-top: 10px;
  font-size: 10px;
  color: var(--c-dim);
}
.print {
  position: absolute;
  right: 0;
  top: 0;
  height: 34px;
  padding: 0 18px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 10px;
  color: var(--c-sub);
}
.rule {
  height: 1px;
  border: 0;
  background: var(--c-line);
  margin: 22px 0 0;
}

.summary {
  display: flex;
  gap: 0;
  margin-top: 24px;
}
.sm {
  flex: 1;
  padding-left: 20px;
  border-left: 1px solid var(--c-line);
}
.sm:first-child {
  padding-left: 0;
  border-left: 0;
}
.sk {
  display: block;
  font-size: 9px;
  color: var(--c-dim);
}
.sv {
  display: block;
  margin-top: 6px;
  font-size: 26px;
}
.sv i {
  font-family: var(--font-cn);
  font-style: normal;
  font-size: 9px;
  color: var(--c-dim);
  margin-left: 3px;
}

.narrative {
  margin-top: 30px;
  font-size: 13px;
  line-height: 2.1;
  color: var(--c-sub);
  max-width: 1100px;
}

.chapter {
  margin-top: 34px;
}
.ch-title {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.5px;
  margin-bottom: 12px;
}
.ch-no {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-faint);
  margin-right: 10px;
}
.ch-empty {
  font-size: 10px;
  color: var(--c-faint);
}

.rows {
  list-style: none;
  margin: 0;
  padding: 0;
}
.rows li {
  display: flex;
  align-items: center;
  height: 36px;
  border-bottom: 1px solid var(--c-line-hair);
  font-size: 11px;
}
.rn {
  width: 26px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-faint);
}
.rd {
  width: 120px;
  font-family: var(--font-mono);
}
.rname {
  flex: 1;
  color: var(--c-sub);
}
.rv {
  font-size: 13px;
  color: var(--c-ink);
}
.rv.small {
  font-size: 9px;
  color: var(--c-dim);
}

.spark {
  display: flex;
  align-items: flex-end;
  gap: 2px;
  height: 90px;
  padding-top: 10px;
  border-bottom: 1px solid var(--c-line);
}
.spark i {
  flex: 1;
  background: linear-gradient(180deg, #a78bfa, #6d3fd0);
  border-radius: 1px 1px 0 0;
  opacity: 0.85;
}

.relogin {
  color: var(--c-violet);
  cursor: pointer;
  margin-left: 8px;
}
.err {
  font-size: 11px;
  color: var(--c-danger);
}
.empty-doc {
  margin-top: 120px;
  font-size: 12px;
  color: var(--c-faint);
  text-align: center;
}

@media print {
  .side,
  .nav,
  .print {
    display: none !important;
  }
  .doc {
    position: static;
    overflow: visible;
    padding: 0;
  }
}
</style>
