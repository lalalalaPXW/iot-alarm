<script setup>
/**
 * AI 助手页
 * 访谈体排版：问 → 答（结论句 + 正文）→ 工具调用 → 图表
 * 角色：C 信使挂在左栏底部作「在线状态」，不占操作区
 */
import { ref, computed, nextTick, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import BotC from '@/components/bots/BotC.vue'
import BarChart from '@/components/BarChart.vue'
import { sendChat } from '@/api/agent'

const route = useRoute()
const sessionId = ref(`u-local-${Date.now()}`)

/** messages: { role:'user'|'ai', text, sources?, chart?, error?, at } */
const messages = ref([])
const question = ref('')
const loading = ref(false)
const errorTip = ref('')
const scroller = ref(null)

const suggestions = [
  '现在哪台设备最危险？',
  '今天报警集中在几点？',
  '生成一份今日运维日报',
  '007 和 008 有什么差别？',
]

/** 左栏会话列表：取最近问过的四个问题 */
const history = computed(() =>
  messages.value
    .filter((m) => m.role === 'user')
    .slice(-4)
    .reverse(),
)

const capList = [
  { k: '读数据', v: '设备 / 报警 / 统计' },
  { k: '写报告', v: '日报 / 周报 / 复盘' },
  { k: '给建议', v: '排查方向与优先级' },
  { k: '不操作', v: '只读，不改任何状态' },
]

function at() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}`
}

function ask(q) {
  if (q) question.value = q
  send()
}

async function send() {
  const q = question.value.trim()
  if (!q || loading.value) return

  errorTip.value = ''
  messages.value.push({ role: 'user', text: q, at: at() })
  question.value = ''
  loading.value = true

  try {
    const res = await sendChat({ message: q })
    messages.value.push({
      role: 'ai',
      text: res?.answer || '（没有返回内容）',
      sources: res?.sources || [],
      chart: res?.chart || null,
      at: at(),
    })
  } catch (e) {
    errorTip.value = e.message
    messages.value.push({ role: 'ai', text: e.message, error: true, at: at() })
  } finally {
    loading.value = false
    await nextTick()
    if (scroller.value) scroller.value.scrollTop = scroller.value.scrollHeight
  }
}

function reset() {
  sessionId.value = `u-local-${Date.now()}`
  messages.value = []
  errorTip.value = ''
}

/** 模型偶尔还是会带 Markdown，这里兜底洗一遍：去掉 ## ** | ` 之类的符号 */
function plain(text) {
  return String(text)
    .replace(/^```[\s\S]*?```$/gm, '')
    .replace(/^#{1,6}\s*/gm, '') // 标题井号
    .replace(/\*\*(.+?)\*\*/g, '$1') // 粗体
    .replace(/__(.+?)__/g, '$1')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/^\s*\|?[\s:|-]{5,}\|?\s*$/gm, '') // 表格分隔线
    .replace(/^\s*\|(.+)\|\s*$/gm, (m) =>
      // 表格行 → 「a · b · c」
      m
        .split('|')
        .map((c) => c.trim())
        .filter(Boolean)
        .join('　·　'),
    )
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

/** 回答按段落拆，第一段当结论句放大 */
function splitAnswer(text) {
  const parts = plain(text)
    .split(/\n{2,}/)
    .filter((p) => p.trim())
  return { lead: parts[0] || '', rest: parts.slice(1) }
}

watch(messages, () => {
  if (scroller.value) scroller.value.scrollTop = scroller.value.scrollHeight
})

/** 支持 /agent?q=xxx 直接带问题进来（可分享） */
onMounted(() => {
  const q = route.query.q
  if (typeof q === 'string' && q.trim()) {
    ask(q.trim())
  }
})
</script>

<template>
  <div class="agent">
    <!-- 左栏 -->
    <aside class="side">
      <p class="sec-tag">03　智能问答　ASK</p>

      <button class="new" @click="reset">＋　新建对话</button>

      <p class="sub-tag">会话</p>
      <ul class="hist">
        <li v-for="(h, i) in history" :key="i" :class="{ on: i === 0 }">
          <span class="ht">{{ h.text }}</span>
          <span class="ha">{{ h.at }}</span>
        </li>
        <li v-if="!history.length" class="empty">还没有对话</li>
      </ul>

      <hr class="hair" />
      <p class="sub-tag">NOTE</p>
      <p class="note">回答只读数据，<br />不修改设备状态，<br />每条结论都带工具调用记录。</p>

      <!-- 角色：在线状态 -->
      <div class="status">
        <BotC :size="58" />
        <div class="status-txt">
          <b>KESTREL</b>
          <span class="on">在线 · {{ loading ? '检索中' : '待命中' }}</span>
          <span class="ro">只读，不改状态</span>
        </div>
      </div>
    </aside>

    <!-- 中间对话 -->
    <main class="chat">
      <div ref="scroller" class="scroll">
        <!-- 空状态 -->
        <div v-if="!messages.length" class="welcome">
          <p class="wq">问它任何问题。</p>
          <p class="wp">它读过你的设备、报警和统计，回答里带着出处。</p>
          <div class="chips">
            <button v-for="s in suggestions" :key="s" class="chip" @click="ask(s)">{{ s }}</button>
          </div>
        </div>

        <!-- 消息流 -->
        <template v-for="(m, i) in messages" :key="i">
          <section v-if="m.role === 'user'" class="qa">
            <p class="qtag">问</p>
            <h2 class="qtext">{{ m.text }}</h2>
            <hr class="hair" />
          </section>

          <section v-else class="aa">
            <p class="atag">
              答　KESTREL
              <span class="meta">·　{{ m.at }}</span>
            </p>

            <template v-if="!m.error">
              <p v-if="splitAnswer(m.text).lead" class="lead">{{ splitAnswer(m.text).lead }}</p>
              <p v-for="(p, k) in splitAnswer(m.text).rest" :key="k" class="body">{{ p }}</p>

              <div v-if="m.sources?.length" class="tools">
                <p class="tools-t">它查了 {{ m.sources.length }} 项</p>
                <div v-for="(s, k) in m.sources" :key="k" class="tool">
                  <i class="dot" />
                  <span class="tn">{{ s }}</span>
                </div>
              </div>

              <BarChart v-if="m.chart" :chart="m.chart" />
            </template>

            <p v-else class="err">{{ m.text }}</p>
          </section>
        </template>

        <p v-if="loading" class="thinking">KESTREL 正在查数据…</p>
      </div>

      <!-- 输入 -->
      <form class="composer" @submit.prevent="send">
        <input
          v-model="question"
          type="text"
          placeholder="问 KESTREL…"
          :disabled="loading"
          @keyup.enter.prevent="send"
        />
        <span class="hint">回车发送　·　只读数据</span>
        <button class="send" type="submit" :disabled="loading || !question.trim()">发送</button>
      </form>
      <p v-if="errorTip" class="tip">{{ errorTip }}</p>
    </main>

    <!-- 右栏 -->
    <aside class="persona">
      <p class="sec-tag">05　人格　PERSONA</p>
      <h2 class="pname">KESTREL</h2>
      <p class="prole">AI 助手 · 只读数据，不改状态</p>

      <hr class="hair" />
      <ul class="caps">
        <li v-for="(c, i) in capList" :key="c.k">
          <span class="no">0{{ i + 1 }}</span>
          <b>{{ c.k }}</b>
          <span class="cv">{{ c.v }}</span>
        </li>
      </ul>

      <hr class="hair" />
      <p class="sub-tag">METHOD　它读什么</p>
      <p class="mth">设备档案 · 报警记录 · 分钟统计</p>
      <p class="mth">每条结论都可通过工具调用回溯</p>

      <hr class="hair" />
      <p class="sub-tag">可以这样问</p>
      <ul class="asks">
        <li v-for="s in suggestions" :key="s" @click="ask(s)">— {{ s }}</li>
      </ul>
    </aside>
  </div>
</template>

<style scoped>
.agent {
  position: absolute;
  inset: 0;
}
.sec-tag {
  font-size: 9px;
  letter-spacing: 2.4px;
  color: var(--c-dim);
}
.sub-tag {
  font-size: 9px;
  letter-spacing: 2px;
  color: var(--c-dim);
  margin-top: 18px;
}
.hair {
  height: 1px;
  border: 0;
  background: var(--c-line-soft);
  margin: 18px 0;
}

/* ---------- 左栏 ---------- */
.side {
  position: absolute;
  left: 80px;
  top: 118px;
  width: 220px;
  bottom: 60px;
}
.new {
  width: 100%;
  height: 40px;
  margin-top: 22px;
  border: 1px solid var(--c-line);
  background: rgba(255, 255, 255, 0.7);
  font-size: 11px;
  text-align: left;
  padding: 0 14px;
  transition: background var(--dur-fast) var(--ease-out);
}
.new:hover {
  background: #fff;
}
.hist {
  list-style: none;
  margin: 10px 0 0;
  padding: 0;
}
.hist li {
  position: relative;
  padding: 10px 0 10px 12px;
  border-bottom: 1px solid var(--c-line-hair);
  font-size: 11px;
  cursor: pointer;
}
.hist li.on {
  color: var(--c-ink);
}
.hist li.on::before {
  content: '';
  position: absolute;
  left: 0;
  top: 12px;
  width: 2px;
  height: 16px;
  background: var(--c-violet);
}
.ht {
  display: block;
  color: inherit;
}
.ha {
  position: absolute;
  right: 0;
  top: 10px;
  font-family: var(--font-mono);
  font-size: 8px;
  color: var(--c-faint);
}
.note {
  font-size: 9px;
  line-height: 2;
  color: var(--c-dim);
}
.empty {
  font-size: 10px;
  color: var(--c-faint);
  padding: 10px 0;
}

.status {
  position: absolute;
  left: 0;
  bottom: 0;
  padding-top: 14px;
  border-top: 1px solid var(--c-line-soft);
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}
.status-txt {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.status-txt b {
  font-family: var(--font-latin);
  font-size: 9px;
  letter-spacing: 2.2px;
}
.on {
  font-size: 9px;
  color: var(--c-ok);
}
.ro {
  font-size: 8px;
  color: var(--c-faint);
}

/* ---------- 中间 ---------- */
.chat {
  position: absolute;
  left: 400px;
  top: 118px;
  width: 900px;
  bottom: 56px;
  display: flex;
  flex-direction: column;
}
.scroll {
  flex: 1;
  overflow-y: auto;
  padding-right: 18px;
  scrollbar-width: thin;
  scrollbar-color: var(--c-line) transparent;
}
.scroll::-webkit-scrollbar {
  width: 4px;
}
.scroll::-webkit-scrollbar-thumb {
  background: var(--c-line);
  border-radius: 2px;
}

/* 空状态 */
.welcome {
  padding-top: 60px;
}
.wq {
  font-size: 44px;
  font-weight: 700;
  letter-spacing: 1px;
}
.wp {
  margin-top: 14px;
  font-size: 12px;
  color: var(--c-sub);
}
.chips {
  margin-top: 40px;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.chip {
  padding: 9px 16px;
  border: 1px solid var(--c-line);
  border-radius: var(--r-pill);
  font-size: 10px;
  color: var(--c-sub);
  background: rgba(255, 255, 255, 0.6);
  transition: all var(--dur-fast) var(--ease-out);
}
.chip:hover {
  border-color: var(--c-violet);
  color: var(--c-violet);
  background: #fff;
}

/* 问答 */
.qa {
  padding-top: 18px;
}
.qtag {
  font-size: 10px;
  letter-spacing: 2px;
  color: var(--c-violet);
}
.qtext {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: 0.5px;
}
.aa {
  padding-top: 22px;
}
.atag {
  font-size: 9px;
  letter-spacing: 1.4px;
  color: var(--c-dim);
  margin-bottom: 12px;
}
.meta {
  font-family: var(--font-mono);
}
.lead {
  font-size: 17px;
  font-weight: 700;
  line-height: 1.7;
}
.body {
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.9;
  color: var(--c-sub);
  white-space: pre-wrap;
}
.err {
  font-size: 12px;
  color: var(--c-danger);
}

.tools {
  margin-top: 18px;
}
.tools-t {
  font-size: 8px;
  color: var(--c-dim);
  margin-bottom: 8px;
}
.tool {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 24px;
  font-size: 9px;
}
.dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--c-cyan);
}
.tn {
  font-family: var(--font-mono);
  color: var(--c-ink);
}
.ta {
  font-family: var(--font-mono);
  color: var(--c-faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 420px;
}
.tc {
  margin-left: auto;
  font-family: var(--font-mono);
  color: var(--c-ok);
}

.thinking {
  padding: 16px 0;
  font-size: 11px;
  color: var(--c-violet);
  animation: blink 1.4s var(--ease-in-out) infinite alternate;
}
@keyframes blink {
  from {
    opacity: 0.4;
  }
  to {
    opacity: 1;
  }
}

/* 输入 */
.composer {
  position: relative;
  margin-top: 18px;
  height: 54px;
  border-radius: var(--r-pill);
  background: var(--c-panel);
  border: 1px solid var(--c-line-soft);
  display: flex;
  align-items: center;
  padding: 0 8px 0 26px;
}
.composer input {
  flex: 1;
  height: 100%;
  border: 0;
  background: none;
  outline: none;
  font: inherit;
  font-size: 12px;
}
.composer input::placeholder {
  color: var(--c-faint);
}
.hint {
  font-size: 8px;
  color: var(--c-faint);
  margin-right: 14px;
}
.send {
  height: 38px;
  padding: 0 26px;
  border-radius: var(--r-pill);
  background: var(--c-ink);
  color: #fff;
  font-size: 10px;
  transition: opacity var(--dur-fast);
}
.send:disabled {
  opacity: 0.35;
  cursor: default;
}
.tip {
  margin-top: 8px;
  font-size: 9px;
  color: var(--c-danger);
}

/* ---------- 右栏 ---------- */
.persona {
  position: absolute;
  left: 1360px;
  top: 118px;
  width: 480px;
  bottom: 56px;
}
.pname {
  font-family: var(--font-latin);
  font-size: 40px;
  font-weight: 600;
  letter-spacing: 6px;
  margin-top: 14px;
}
.prole {
  margin-top: 10px;
  font-size: 10px;
  color: var(--c-dim);
}
.caps {
  list-style: none;
  margin: 0;
  padding: 0;
}
.caps li {
  display: grid;
  grid-template-columns: 28px 96px 1fr;
  align-items: baseline;
  height: 54px;
  border-bottom: 1px solid var(--c-line-hair);
}
.no {
  font-family: var(--font-mono);
  font-size: 8px;
  color: var(--c-faint);
}
.caps b {
  font-size: 13px;
}
.cv {
  font-size: 10px;
  color: var(--c-dim);
}
.mth {
  font-size: 9px;
  color: var(--c-dim);
  line-height: 2;
}
.asks {
  list-style: none;
  margin: 10px 0 0;
  padding: 0;
}
.asks li {
  font-size: 10px;
  color: var(--c-sub);
  line-height: 2.2;
  cursor: pointer;
  transition: color var(--dur-fast);
}
.asks li:hover {
  color: var(--c-violet);
}
</style>
