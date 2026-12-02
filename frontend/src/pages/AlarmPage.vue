<script setup>
/**
 * 报警处置（阶段 6）
 * 列表 + 处置弹层；按 (deviceId, alarmType, eventTime) 三键定位一条报警
 */
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  listAlarms,
  ackAlarm,
  TYPE_CN,
  LEVEL_CN,
  ACK_CN,
  ACK_ACTIONS,
} from '@/api/alarm'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const router = useRouter()

/** 退出登录：清会话后回首屏 */
async function quit() {
  await store.logout()
  router.push('/')
}
const route = useRoute()

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const error = ref('')
const toast = ref('')

/** 弹层 */
const target = ref(null)
const status = ref('ACKED')
const note = ref('')
const submitting = ref(false)

const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const ackClass = (s) =>
  ({ NONE: 'mute', ACKED: 'ok', PROCESSING: 'warn', CLOSED: 'done' })[s] || 'mute'

async function load(p = page.value) {
  loading.value = true
  try {
    const data = await listAlarms(p, size)
    rows.value = data?.list || []
    total.value = data?.total || 0
    page.value = data?.page || p
    error.value = ''
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

function go(delta) {
  const next = page.value + delta
  if (next < 1 || next > pages.value) return
  load(next)
}

function open(a) {
  if (!store.isLoggedIn) {
    toast.value = '请先登录后再处置报警'
    return
  }
  target.value = a
  // 已有处置状态就默认选中当前，否则默认「确认」
  status.value = a.ackStatus && a.ackStatus !== 'NONE' ? a.ackStatus : 'ACKED'
  note.value = a.ackNote || ''
}

function close() {
  target.value = null
  note.value = ''
}

async function submit() {
  if (!target.value) return
  submitting.value = true
  try {
    await ackAlarm({
      deviceId: target.value.deviceId,
      alarmType: target.value.alarmType,
      eventTime: target.value.eventTime,
      status: status.value,
      note: note.value.trim() || null,
    })
    const t = target.value
    close()
    await load()
    toast.value = `${t.deviceId} · ${TYPE_CN[t.alarmType] || t.alarmType} 已标记为「${ACK_CN[status.value]}」`
    setTimeout(() => (toast.value = ''), 3200)
  } catch (e) {
    toast.value = e.message
  } finally {
    submitting.value = false
  }
}

const short = (t) => (t ? String(t).replace('T', ' ') : '—')

onMounted(async () => {
  await load(1)
  // 支持 /alarms?open=100 直接打开某条报警的处置弹层
  const openId = Number(route.query.open)
  if (openId) {
    const a = rows.value.find((x) => x.id === openId)
    if (a) open(a)
  }
})
</script>

<template>
  <div class="alarms">
    <header class="nav">
      <span class="dot" />
      <b>OBSERVATORY</b>
      <span class="site">报警处置</span>
      <nav class="links">
        <RouterLink to="/dashboard">大屏</RouterLink>
        <RouterLink to="/agent">问答</RouterLink>
        <RouterLink to="/reports">报告</RouterLink>
        <RouterLink v-if="store.isAdmin" to="/admin/devices">设备</RouterLink>
        <RouterLink v-if="store.isAdmin" to="/admin/audit">审计</RouterLink>
      </nav>
      <span class="who">
        {{ store.user?.username || '游客' }}
        <em v-if="store.isLoggedIn">{{ store.isAdmin ? '管理员' : '值班员' }}</em>
        <a v-if="store.isLoggedIn" class="quit" @click="quit">退出</a>
      </span>
    </header>

    <section class="head">
      <p class="sec-tag">11　报警处置　ALARMS</p>
      <h1 class="title">逐条处置</h1>
      <p class="sub">共 {{ total }} 条，按时间倒序　·　处置会写入审计</p>
    </section>

    <p v-if="error" class="err">{{ error }}</p>

    <section class="table">
      <div class="thead">
        <span class="c-time">时间</span>
        <span class="c-dev">设备</span>
        <span class="c-type">类型</span>
        <span class="c-val">实测</span>
        <span class="c-th">阈值</span>
        <span class="c-lv">等级</span>
        <span class="c-ack">处置</span>
        <span class="c-note">备注</span>
        <span class="c-op">操作</span>
      </div>

      <div v-for="a in rows" :key="a.id" class="tr">
        <span class="c-time">{{ short(a.eventTime) }}</span>
        <span class="c-dev">{{ a.deviceId }}</span>
        <span class="c-type">{{ TYPE_CN[a.alarmType] || a.alarmType }}</span>
        <span class="c-val t-num" :class="{ hot: a.alarmLevel === 'CRITICAL' }">{{ a.metricValue }}</span>
        <span class="c-th">{{ a.threshold }}</span>
        <span class="c-lv" :class="{ hot: a.alarmLevel === 'CRITICAL' }">
          {{ LEVEL_CN[a.alarmLevel] || a.alarmLevel }}
        </span>
        <span class="c-ack" :class="ackClass(a.ackStatus)">{{ ACK_CN[a.ackStatus] || '未处置' }}</span>
        <span class="c-note">{{ a.ackNote || '—' }}</span>
        <span class="c-op">
          <button class="op" @click="open(a)">处置</button>
        </span>
      </div>

      <p v-if="loading" class="empty">加载中…</p>
      <p v-else-if="!rows.length" class="empty">暂无报警</p>
    </section>

    <footer class="pager">
      <button class="pg" :disabled="page <= 1" @click="go(-1)">上一页</button>
      <span class="pn">{{ page }} / {{ pages }}</span>
      <button class="pg" :disabled="page >= pages" @click="go(1)">下一页</button>
    </footer>

    <!-- 处置弹层 -->
    <div v-if="target" class="mask" @click.self="close">
      <div class="dialog">
        <p class="dtag">ALARM ACK</p>
        <h2 class="dtitle">处置这条报警</h2>

        <div class="facts">
          <div><span>设备</span><b>{{ target.deviceId }}</b></div>
          <div><span>类型</span><b>{{ TYPE_CN[target.alarmType] }}</b></div>
          <div><span>实测</span><b>{{ target.metricValue }}</b></div>
          <div><span>阈值</span><b>{{ target.threshold }}</b></div>
          <div><span>时间</span><b class="mono">{{ short(target.eventTime) }}</b></div>
          <div>
            <span>等级</span>
            <b :class="{ hot: target.alarmLevel === 'CRITICAL' }">
              {{ LEVEL_CN[target.alarmLevel] }}
            </b>
          </div>
        </div>

        <p class="lab">处置动作</p>
        <div class="opts">
          <button
            v-for="s in ACK_ACTIONS"
            :key="s.value"
            class="opt"
            :class="{ on: status === s.value }"
            @click="status = s.value"
          >
            <b>{{ s.label }}</b>
            <span>{{ s.hint }}</span>
          </button>
        </div>

        <p class="lab">备注（可选，≤ 200 字）</p>
        <textarea v-model="note" rows="3" maxlength="200" placeholder="例：已联系运维，等待现场确认" />
        <p class="counter">{{ note.length }} / 200</p>

        <div class="dacts">
          <button class="ghost" @click="close">取消</button>
          <button class="primary" :disabled="submitting" @click="submit">
            {{ submitting ? '提交中…' : '提交处置' }}
          </button>
        </div>
      </div>
    </div>

    <p v-if="toast" class="toast">{{ toast }}</p>
  </div>
</template>

<style scoped>
.alarms {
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
  gap: 24px;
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
  margin-left: 30px;
  font-size: 11px;
  color: var(--c-sub);
}

.head {
  position: absolute;
  left: 56px;
  top: 110px;
}
.sec-tag {
  font-size: 9px;
  letter-spacing: 2.4px;
  color: var(--c-dim);
}
.title {
  margin-top: 10px;
  font-size: 44px;
  font-weight: 700;
  letter-spacing: 1px;
}
.sub {
  margin-top: 10px;
  font-size: 10px;
  color: var(--c-dim);
}

.table {
  position: absolute;
  left: 56px;
  right: 56px;
  top: 262px;
  bottom: 110px;
  overflow-y: auto;
}
.thead,
.tr {
  display: flex;
  align-items: center;
  font-size: 11px;
}
.thead {
  font-size: 9px;
  color: var(--c-dim);
  padding-bottom: 10px;
  border-bottom: 1px solid var(--c-line);
}
.tr {
  height: 46px;
  border-bottom: 1px solid var(--c-line-hair);
}
.c-time {
  width: 158px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-sub);
}
.c-dev {
  width: 130px;
  font-family: var(--font-mono);
}
.c-type {
  width: 64px;
  color: var(--c-sub);
}
.c-val {
  width: 80px;
  font-size: 13px;
}
.c-th {
  width: 70px;
  color: var(--c-faint);
  font-size: 10px;
}
.c-lv {
  width: 74px;
  color: var(--c-sub);
}
.c-ack {
  width: 90px;
  font-size: 10px;
}
.c-ack.ok {
  color: var(--c-ok);
}
.c-ack.warn {
  color: var(--c-warn);
}
.c-ack.done {
  color: var(--c-faint);
}
.c-ack.mute {
  color: var(--c-danger);
}
.c-note {
  flex: 1;
  font-size: 10px;
  color: var(--c-dim);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding-right: 16px;
}
.c-op {
  width: 90px;
  text-align: right;
}
.hot {
  color: var(--c-danger);
}
.op {
  height: 28px;
  padding: 0 16px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 10px;
  color: var(--c-sub);
  transition: all var(--dur-fast) var(--ease-out);
}
.op:hover {
  border-color: var(--c-violet);
  color: var(--c-violet);
  background: #fff;
}

.empty {
  padding: 20px 0;
  font-size: 10px;
  color: var(--c-faint);
}
.err {
  position: absolute;
  right: 56px;
  top: 112px;
  font-size: 11px;
  color: var(--c-danger);
}

.pager {
  position: absolute;
  left: 56px;
  bottom: 46px;
  display: flex;
  align-items: center;
  gap: 18px;
}
.pg {
  height: 34px;
  padding: 0 20px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 10px;
  color: var(--c-sub);
}
.pg:disabled {
  opacity: 0.35;
  cursor: default;
}
.pn {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--c-dim);
}

/* ---------- 弹层 ---------- */
.mask {
  position: absolute;
  inset: 0;
  background: rgba(20, 18, 34, 0.28);
  backdrop-filter: blur(2px);
  display: grid;
  place-items: center;
  z-index: 20;
}
.dialog {
  width: 600px;
  padding: 40px 44px 30px;
  background: #fff;
  box-shadow: 0 40px 80px -40px rgba(40, 26, 90, 0.5);
}
.dtag {
  font-family: var(--font-latin);
  font-size: 8px;
  letter-spacing: 3px;
  color: var(--c-dim);
}
.dtitle {
  margin-top: 8px;
  font-size: 24px;
  font-weight: 700;
}
.facts {
  margin-top: 22px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px 20px;
  padding: 18px 0;
  border-top: 1px solid var(--c-line-soft);
  border-bottom: 1px solid var(--c-line-soft);
}
.facts span {
  display: block;
  font-size: 9px;
  color: var(--c-dim);
}
.facts b {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  font-weight: 600;
}
.facts b.mono {
  font-family: var(--font-mono);
  font-size: 10px;
}
.lab {
  margin-top: 20px;
  font-size: 9px;
  color: var(--c-dim);
}
.opts {
  margin-top: 10px;
  display: flex;
  gap: 10px;
}
.opt {
  flex: 1;
  padding: 12px 14px;
  border: 1px solid var(--c-line);
  text-align: left;
  transition: all var(--dur-fast) var(--ease-out);
}
.opt b {
  display: block;
  font-size: 12px;
}
.opt span {
  display: block;
  margin-top: 4px;
  font-size: 9px;
  color: var(--c-dim);
}
.opt.on {
  border-color: var(--c-violet);
  background: rgba(139, 92, 246, 0.06);
}
.opt.on b {
  color: var(--c-violet);
}
textarea {
  width: 100%;
  margin-top: 10px;
  padding: 12px 14px;
  font: inherit;
  font-size: 11px;
  line-height: 1.7;
  color: var(--c-ink);
  background: var(--c-field);
  border: 1px solid transparent;
  border-radius: var(--r-none);
  outline: none;
  resize: none;
}
textarea:focus {
  background: #fff;
  border-color: var(--c-violet);
}
.counter {
  margin-top: 6px;
  font-size: 9px;
  color: var(--c-faint);
  text-align: right;
}
.dacts {
  margin-top: 22px;
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
.ghost {
  height: 44px;
  padding: 0 26px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 11px;
  color: var(--c-sub);
}
.primary {
  height: 44px;
  padding: 0 30px;
  border-radius: var(--r-pill);
  background: var(--c-ink);
  color: #fff;
  font-size: 11px;
}
.primary:disabled {
  opacity: 0.4;
  cursor: default;
}

.toast {
  position: absolute;
  left: 50%;
  bottom: 48px;
  transform: translateX(-50%);
  padding: 12px 26px;
  background: var(--c-ink);
  color: #fff;
  font-size: 11px;
  border-radius: var(--r-pill);
  animation: toast-in 300ms var(--ease-out);
  z-index: 30;
}
@keyframes toast-in {
  from {
    opacity: 0;
    transform: translate(-50%, 8px);
  }
  to {
    opacity: 1;
    transform: translate(-50%, 0);
  }
}
</style>
