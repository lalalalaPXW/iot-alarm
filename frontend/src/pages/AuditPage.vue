<script setup>
/**
 * 审计日志（阶段 5）
 * 后端只支持 page/size，先做分页表格，不做服务端筛选
 */
import { ref, computed, onMounted } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { listAudit, ACTION_CN, TARGET_CN } from '@/api/audit'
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

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const error = ref('')
const needRelogin = ref(false)

const pages = computed(() => Math.max(1, Math.ceil(total.value / size)))

async function load(p = page.value) {
  loading.value = true
  try {
    const data = await listAudit(p, size)
    rows.value = data?.list || []
    total.value = data?.total || 0
    page.value = data?.page || p
    error.value = ''
  } catch (e) {
    needRelogin.value = !!e.needLogin
    error.value = e.needLogin ? '登录已失效（后端重启过），请重新登录' : e.message
  } finally {
    loading.value = false
  }
}

function go(delta) {
  const next = page.value + delta
  if (next < 1 || next > pages.value) return
  load(next)
}

const fmt = (t) => (t ? String(t).replace('T', ' ') : '—')

onMounted(() => load(1))
</script>

<template>
  <div class="audit-page">
    <header class="nav">
      <span class="dot" />
      <b>OBSERVATORY</b>
      <span class="site">审计日志</span>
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
      <p class="sec-tag">10　审计日志　AUDIT</p>
      <h1 class="title">谁在什么时候改了什么</h1>
      <p class="sub">共 {{ total }} 条记录，按时间倒序</p>
    </section>

    <p v-if="error" class="err">
      {{ error }}
      <a v-if="needRelogin" class="relogin" @click="relogin">去登录 →</a>
    </p>

    <section class="table">
      <div class="thead">
        <span class="c-time">时间</span>
        <span class="c-who">操作人</span>
        <span class="c-act">动作</span>
        <span class="c-target">对象</span>
        <span class="c-flow">变化</span>
        <span class="c-reason">原因</span>
        <span class="c-ip">IP</span>
      </div>

      <div v-for="r in rows" :key="r.id" class="tr">
        <span class="c-time">{{ fmt(r.createdAt) }}</span>
        <span class="c-who">{{ r.sysName || '—' }}</span>
        <span class="c-act">
          <i class="kind" :class="r.action === 'ALARM_ACK' ? 'ack' : 'st'" />
          {{ ACTION_CN[r.action] || r.action }}
        </span>
        <span class="c-target">
          {{ TARGET_CN[r.targetType] || r.targetType }}　<span class="mono">{{ r.targetId }}</span>
        </span>
        <span class="c-flow">
          <template v-if="r.fromValue || r.toValue">
            <em>{{ r.fromValue || '—' }}</em>
            <span class="arrow">→</span>
            <b>{{ r.toValue || '—' }}</b>
          </template>
          <template v-else>—</template>
        </span>
        <span class="c-reason">{{ r.reason || '—' }}</span>
        <span class="c-ip">{{ r.ip || '—' }}</span>
      </div>

      <p v-if="loading" class="empty">加载中…</p>
      <p v-else-if="!rows.length" class="empty">暂无记录</p>
    </section>

    <footer class="pager">
      <button class="pg" :disabled="page <= 1" @click="go(-1)">上一页</button>
      <span class="pn">{{ page }} / {{ pages }}</span>
      <button class="pg" :disabled="page >= pages" @click="go(1)">下一页</button>
    </footer>
  </div>
</template>

<style scoped>
.audit-page {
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
  top: 268px;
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
  height: 48px;
  border-bottom: 1px solid var(--c-line-hair);
}
.c-time {
  width: 160px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-sub);
}
.c-who {
  width: 110px;
  font-family: var(--font-mono);
  font-size: 10px;
}
.c-act {
  width: 160px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.kind {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--c-violet);
}
.kind.ack {
  background: var(--c-cyan);
}
.c-target {
  width: 220px;
  color: var(--c-sub);
}
.mono {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--c-ink);
}
.c-flow {
  width: 260px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-dim);
}
.c-flow em {
  font-style: normal;
  color: var(--c-faint);
  text-decoration: line-through;
}
.c-flow b {
  color: var(--c-ink);
  font-weight: 600;
}
.arrow {
  margin: 0 8px;
  color: var(--c-faint);
}
.c-reason {
  flex: 1;
  color: var(--c-sub);
  font-size: 10px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding-right: 16px;
}
.c-ip {
  width: 110px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--c-faint);
}

.empty {
  padding: 20px 0;
  font-size: 10px;
  color: var(--c-faint);
}
.relogin {
  color: var(--c-violet);
  cursor: pointer;
  margin-left: 8px;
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
</style>
