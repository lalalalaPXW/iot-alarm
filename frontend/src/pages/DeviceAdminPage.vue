<script setup>
/**
 * 设备管理（阶段 5）
 * 表格 + 变更状态弹层；只允许后端状态机认可的流转
 */
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  listDevices,
  changeDeviceStatus,
  TRANSITIONS,
  STATUS_CN,
} from '@/api/device'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const router = useRouter()

/** 退出登录：清会话后回首屏 */
async function quit() {
  await store.logout()
  router.push('/')
}
const route = useRoute()

const devices = ref([])
const loading = ref(true)
const error = ref('')
const toast = ref('')

/** 弹层状态 */
const target = ref(null) // 正在改的设备
const nextStatus = ref('')
const reason = ref('')
const submitting = ref(false)

const statusClass = (s) =>
  ({
    RUNNING: 'ok',
    PENDING_REPAIR: 'warn',
    REPAIRING: 'danger',
    REPAIRED: 'ok',
    DISABLED: 'mute',
  })[s] || 'mute'

const counts = computed(() => {
  const c = { RUNNING: 0, PENDING_REPAIR: 0, REPAIRING: 0, REPAIRED: 0, DISABLED: 0 }
  devices.value.forEach((d) => {
    if (c[d.status] != null) c[d.status] += 1
  })
  return c
})

const options = computed(() => (target.value ? TRANSITIONS[target.value.status] || [] : []))

async function load() {
  loading.value = true
  try {
    devices.value = (await listDevices()) || []
    error.value = ''
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

function open(device) {
  if (!store.isAdmin) {
    toast.value = '只有管理员可以变更设备状态'
    return
  }
  target.value = device
  nextStatus.value = (TRANSITIONS[device.status] || [])[0] || ''
  reason.value = ''
}

function close() {
  target.value = null
  nextStatus.value = ''
  reason.value = ''
}

async function submit() {
  if (!target.value || !nextStatus.value) return
  const r = reason.value.trim()
  if (r.length < 2) {
    toast.value = '原因至少 2 个字'
    return
  }
  submitting.value = true
  try {
    await changeDeviceStatus(target.value.deviceId, { status: nextStatus.value, reason: r })
    const name = target.value.deviceId
    const to = STATUS_CN[nextStatus.value]
    close()
    await load()
    toast.value = `${name} 已变更为「${to}」，审计已记录`
    setTimeout(() => (toast.value = ''), 3200)
  } catch (e) {
    toast.value = e.message
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await load()
  // 支持 /admin/devices?open=sensor_007 直接打开某台设备的弹层
  const openId = route.query.open
  if (typeof openId === 'string') {
    const d = devices.value.find((x) => x.deviceId === openId)
    if (d) open(d)
  }
})
</script>

<template>
  <div class="admin">
    <header class="nav">
      <span class="dot" />
      <b>OBSERVATORY</b>
      <span class="site">设备管理</span>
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

    <!-- 标题 + 统计 -->
    <section class="head">
      <p class="sec-tag">09　设备管理　DEVICES</p>
      <h1 class="title">十台传感器的状态</h1>
      <ul class="counts">
        <li><b>{{ counts.RUNNING }}</b><span>运行</span></li>
        <li><b>{{ counts.PENDING_REPAIR }}</b><span>待维修</span></li>
        <li><b>{{ counts.REPAIRING }}</b><span>维修中</span></li>
        <li><b>{{ counts.REPAIRED }}</b><span>已修复</span></li>
        <li><b>{{ counts.DISABLED }}</b><span>停用</span></li>
      </ul>
    </section>

    <p v-if="error" class="err">{{ error }}</p>

    <!-- 表格 -->
    <section class="table">
      <div class="thead">
        <span class="c-id">编号</span>
        <span class="c-loc">位置</span>
        <span class="c-num">温度</span>
        <span class="c-num">湿度</span>
        <span class="c-st">状态</span>
        <span class="c-reason">原因</span>
        <span class="c-time">最近上报</span>
        <span class="c-op">操作</span>
      </div>

      <div v-for="d in devices" :key="d.deviceId" class="tr">
        <span class="c-id">
          <i class="led" :class="statusClass(d.status)" />
          {{ d.deviceId }}
        </span>
        <span class="c-loc">{{ d.location || '—' }}</span>
        <span class="c-num t-num" :class="{ hot: d.temperature > 30 }">{{ d.temperature ?? '—' }}</span>
        <span class="c-num t-num" :class="{ hot: d.humidity > 60 }">{{ d.humidity ?? '—' }}</span>
        <span class="c-st" :class="statusClass(d.status)">{{ STATUS_CN[d.status] || d.status }}</span>
        <span class="c-reason">{{ d.statusReason || '—' }}</span>
        <span class="c-time">{{ String(d.lastEventTime || '').slice(11, 19) || '—' }}</span>
        <span class="c-op">
          <button class="op" :disabled="!store.isAdmin" @click="open(d)">变更状态</button>
        </span>
      </div>

      <p v-if="loading" class="empty">加载中…</p>
      <p v-else-if="!devices.length" class="empty">暂无数据</p>
    </section>

    <!-- 变更弹层 -->
    <div v-if="target" class="mask" @click.self="close">
      <div class="dialog">
        <p class="dtag">CHANGE STATUS</p>
        <h2 class="dtitle">变更 {{ target.deviceId }} 的状态</h2>

        <div class="flow">
          <span class="pill" :class="statusClass(target.status)">{{ STATUS_CN[target.status] }}</span>
          <span class="arrow">→</span>
          <span class="pill" :class="statusClass(nextStatus)">{{ STATUS_CN[nextStatus] || '选择' }}</span>
        </div>

        <p class="lab">目标状态（只列出允许的流转）</p>
        <div class="opts">
          <button
            v-for="s in options"
            :key="s"
            class="opt"
            :class="{ on: nextStatus === s }"
            @click="nextStatus = s"
          >
            {{ STATUS_CN[s] }}
          </button>
          <span v-if="!options.length" class="none">当前状态没有可流转的目标</span>
        </div>

        <p class="lab">变更原因（2–200 字，会写进审计）</p>
        <textarea v-model="reason" rows="3" maxlength="200" placeholder="例：温度持续超过 40℃，疑似散热故障" />

        <p class="counter">{{ reason.trim().length }} / 200</p>

        <div class="dacts">
          <button class="ghost" @click="close">取消</button>
          <button class="primary" :disabled="submitting || !nextStatus" @click="submit">
            {{ submitting ? '提交中…' : '确认变更' }}
          </button>
        </div>
      </div>
    </div>

    <p v-if="toast" class="toast">{{ toast }}</p>
  </div>
</template>

<style scoped>
.admin {
  position: absolute;
  inset: 0;
}

/* ---------- nav ---------- */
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

/* ---------- 标题 ---------- */
.head {
  position: absolute;
  left: 56px;
  top: 110px;
  right: 56px;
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
.counts {
  position: absolute;
  right: 0;
  top: 34px;
  display: flex;
  gap: 40px;
  list-style: none;
  margin: 0;
  padding: 0;
}
.counts li {
  text-align: right;
}
.counts b {
  display: block;
  font-family: var(--font-serif);
  font-size: 26px;
}
.counts span {
  font-size: 9px;
  color: var(--c-dim);
}

/* ---------- 表格 ---------- */
.table {
  position: absolute;
  left: 56px;
  right: 56px;
  top: 268px;
  bottom: 60px;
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
  height: 48px;
  border-bottom: 1px solid var(--c-line-hair);
}
.c-id {
  width: 160px;
  font-family: var(--font-mono);
}
.c-loc {
  width: 200px;
  color: var(--c-sub);
}
.c-num {
  width: 90px;
  font-size: 13px;
}
.c-st {
  width: 100px;
}
.c-reason {
  flex: 1;
  color: var(--c-dim);
  font-size: 10px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding-right: 20px;
}
.c-time {
  width: 100px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-dim);
}
.c-op {
  width: 110px;
  text-align: right;
}
.op {
  height: 28px;
  padding: 0 14px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 10px;
  color: var(--c-sub);
  transition: all var(--dur-fast) var(--ease-out);
}
.op:hover:not(:disabled) {
  border-color: var(--c-violet);
  color: var(--c-violet);
  background: #fff;
}
.op:disabled {
  opacity: 0.35;
  cursor: default;
}

.led {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-right: 8px;
  background: var(--c-ok);
}
.led.warn {
  background: var(--c-warn);
}
.led.danger {
  background: var(--c-danger);
}
.led.mute {
  background: var(--c-faint);
}

.c-st.ok {
  color: var(--c-ok);
}
.c-st.warn {
  color: var(--c-warn);
}
.c-st.danger {
  color: var(--c-danger);
}
.c-st.mute {
  color: var(--c-faint);
}
.hot {
  color: var(--c-danger);
}
.empty {
  padding: 20px 0;
  font-size: 10px;
  color: var(--c-faint);
}
.err {
  position: absolute;
  left: 56px;
  top: 240px;
  font-size: 11px;
  color: var(--c-danger);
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
  width: 560px;
  padding: 40px 44px 32px;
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
.flow {
  margin-top: 22px;
  display: flex;
  align-items: center;
  gap: 14px;
}
.pill {
  padding: 6px 16px;
  border-radius: var(--r-pill);
  font-size: 11px;
  background: rgba(20, 18, 34, 0.06);
  color: var(--c-sub);
}
.pill.ok {
  background: rgba(12, 118, 100, 0.1);
  color: var(--c-ok);
}
.pill.warn {
  background: rgba(172, 112, 22, 0.12);
  color: var(--c-warn);
}
.pill.danger {
  background: rgba(186, 46, 44, 0.1);
  color: var(--c-danger);
}
.arrow {
  color: var(--c-faint);
}
.lab {
  margin-top: 22px;
  font-size: 9px;
  color: var(--c-dim);
}
.opts {
  margin-top: 10px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.opt {
  height: 34px;
  padding: 0 18px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 11px;
  color: var(--c-sub);
}
.opt.on {
  border-color: var(--c-violet);
  color: var(--c-violet);
  background: rgba(139, 92, 246, 0.06);
}
.none {
  font-size: 10px;
  color: var(--c-faint);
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
  margin-top: 26px;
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

/* ---------- toast ---------- */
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
