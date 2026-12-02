<script setup>
/**
 * 登录页
 * 角色：D 门卫 —— 从画框底部探头，钥匙孔随密码长度点亮
 */
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute, RouterLink } from 'vue-router'
import Mark from '@/components/Mark.vue'
import BotD from '@/components/bots/BotD.vue'
import { useUserStore } from '@/stores/user'
import { getOverview } from '@/api/dashboard'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

const username = ref('admin')
const password = ref('')
const loading = ref(false)
const error = ref('')

/** login = 登录，register = 注册 */
const mode = ref('login')
const confirm = ref('')
const role = ref('VIEWER')

const isRegister = computed(() => mode.value === 'register')

/** 从受保护页面被弹回来时，告诉用户为什么 */
const fromRedirect = computed(() => typeof route.query.redirect === 'string')

/** 演示账号，直接点就填进去 */
const demoAccounts = [
  { name: 'admin', pass: 'admin123', role: '管理员' },
  { name: 'viewer', pass: 'viewer123', role: '值班员' },
]

function useDemo(a) {
  mode.value = 'login'
  username.value = a.name
  password.value = a.pass
  error.value = ''
}

function switchMode() {
  mode.value = isRegister.value ? 'login' : 'register'
  error.value = ''
  confirm.value = ''
  username.value = isRegister.value ? '' : 'admin'
  password.value = ''
}

/** 密码越长，门卫胸口的钥匙孔越亮 */
const keyLevel = computed(() => Math.min(password.value.length / 8, 1))

/** 聚焦哪个框，门卫的眼睛就偏向哪边 */
const focus = ref('')
const look = computed(() => (focus.value === 'password' ? 1 : focus.value === 'user' ? -1 : 0))

/** 左上角三个数字走真实概览，不再写死 */
const ov = ref(null)


const today = computed(() => {
  const d = ov.value?.date || new Date().toISOString().slice(0, 10)
  return d.replace(/-/g, '.')
})

onMounted(async () => {
  try {
    ov.value = await getOverview()
  } catch {
    /* 概览拿不到就显示 —，不影响登录 */
  }
})

async function submit() {
  if (loading.value) return
  error.value = ''
  if (!username.value || !password.value) {
    error.value = '请填写用户名和密码'
    return
  }
  if (isRegister.value) {
    if (password.value.length < 6) {
      error.value = '密码至少 6 位'
      return
    }
    if (password.value !== confirm.value) {
      error.value = '两次输入的密码不一样'
      return
    }
  }
  loading.value = true
  try {
    if (isRegister.value) {
      await store.register({
        username: username.value.trim(),
        password: password.value,
        role: role.value,
      })
    } else {
      await store.login({ username: username.value, password: password.value })
    }
    const back = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.push(back)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <!-- 左：刊头 + 标题 + 数据 -->
    <div class="brand">
      <Mark :size="24" />
      <div class="brand-txt">
        <span class="brand-name">OBSERVATORY</span>
        <span class="brand-sub">SENSOR　JOURNAL</span>
      </div>
    </div>

    <div class="lead">
      <p class="vol t-tag">{{ today }}</p>
      <h1 class="t-h1">每一次登录</h1>
      <h1 class="t-h1 grad">都是一次观测</h1>


    </div>

    <!-- 门卫：出画探头 -->
    <BotD class="guard" :size="330" :key-level="keyLevel" :look="look" />

    <!-- 右：表单 -->
    <form class="panel form" @submit.prevent="submit">
      <p class="form-tag t-tag">{{ isRegister ? 'SIGN UP　注册' : 'SIGN IN　登录' }}</p>
      <h2 class="form-title">{{ isRegister ? '创建新账号' : '登录观察台' }}</h2>
      <p v-if="fromRedirect" class="notice">这个页面需要登录才能看。登录后会自动带你回去。</p>
      <p class="roles">
        游客无需登录即可看大屏；<b>值班员</b>／<b>管理员</b>登录后才能处置报警、变更设备状态。
      </p>
      <hr class="hair" />

      <label class="field">
        <span class="lab">用户名</span>
        <input
          v-model="username"
          type="text"
          autocomplete="username"
          :placeholder="isRegister ? '3-20 个字符' : 'admin 或 viewer'"
          @focus="focus = 'user'"
          @blur="focus = ''"
        />
      </label>

      <label class="field">
        <span class="lab">密码</span>
        <input
          v-model="password"
          type="password"
          :autocomplete="isRegister ? 'new-password' : 'current-password'"
          :placeholder="isRegister ? '至少 6 位' : ''"
          @focus="focus = 'password'"
          @blur="focus = ''"
        />
      </label>

      <template v-if="isRegister">
        <label class="field">
          <span class="lab">再输一次密码</span>
          <input v-model="confirm" type="password" autocomplete="new-password" />
        </label>

        <div class="field">
          <span class="lab">角色</span>
          <div class="role-pick">
            <button
              type="button"
              class="role-btn"
              :class="{ on: role === 'VIEWER' }"
              @click="role = 'VIEWER'"
            >
              值班员
            </button>
            <button
              type="button"
              class="role-btn"
              :class="{ on: role === 'ADMIN' }"
              @click="role = 'ADMIN'"
            >
              管理员
            </button>
          </div>
        </div>
      </template>

      <p v-if="error" class="err">{{ error }}</p>

      <button class="submit" type="submit" :disabled="loading">
        {{ loading ? '处理中…' : isRegister ? '注 册' : '登 录' }}
      </button>

      <p class="switch">
        {{ isRegister ? '已经有账号了？' : '还没有账号？' }}
        <a @click="switchMode">{{ isRegister ? '去登录' : '注册一个' }}</a>
      </p>

      <hr class="hair hair--soft" />

      <template v-if="!isRegister">
        <p class="lab demo-lab">演示账号（点一下自动填入）</p>
        <div class="demo">
          <button
            v-for="a in demoAccounts"
            :key="a.name"
            type="button"
            class="demo-btn"
            @click="useDemo(a)"
          >
            <b>{{ a.name }}</b>
            <span>{{ a.pass }}　{{ a.role }}</span>
          </button>
        </div>
      </template>

      <RouterLink class="guest" to="/dashboard">以游客身份浏览大屏 →</RouterLink>
      <p class="ver t-tag">OBSERVATORY　v1.0</p>
    </form>
  </div>
</template>

<style scoped>
.login {
  position: absolute;
  inset: 0;
}

/* ---------- 左上刊头 ---------- */
.brand {
  position: absolute;
  left: 80px;
  top: 44px;
  display: flex;
  align-items: center;
  gap: 14px;
}
.brand-txt {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.brand-name {
  font-family: var(--font-latin);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 3.4px;
}
.brand-sub {
  font-family: var(--font-latin);
  font-size: 8px;
  letter-spacing: 3px;
  color: var(--c-dim);
}

/* ---------- 标题 ---------- */
.lead {
  position: absolute;
  left: 76px;
  top: 180px;
}
.vol {
  margin-bottom: 12px;
}
.t-h1 {
  letter-spacing: 2px;
  line-height: 1.2;
}
.grad {
  margin-left: 44px;
  background: linear-gradient(96deg, #9646dc 0%, #286ee9 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.stats {
  margin-top: 42px;
  padding-top: 18px;
  border-top: 1px solid var(--c-line);
  display: flex;
  gap: 62px;
  width: 484px;
}
.stat {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.sk {
  font-size: 9px;
  color: var(--c-dim);
}
.sv {
  font-size: 28px;
}

/* ---------- 门卫 ---------- */
.guard {
  position: absolute;
  left: 462px;
  top: 868px;
  transform: translate(-50%, -50%);
}

/* ---------- 表单 ---------- */
.form {
  position: absolute;
  left: 1080px;
  top: 196px;
  width: 740px;
  padding: 42px 48px 34px;
  background: var(--c-panel);
}
.form-tag {
  margin-bottom: 10px;
}
.notice {
  margin: 10px 0 0;
  padding: 8px 12px;
  font-size: 10px;
  line-height: 1.7;
  color: var(--c-violet);
  background: rgba(139, 92, 246, 0.08);
}
.roles {
  margin: -8px 0 20px;
  font-size: 10px;
  line-height: 1.9;
  color: var(--c-dim);
}
.roles b {
  color: var(--c-ink);
  font-weight: 600;
}
.form-title {
  font-size: 28px;
  font-weight: 700;
  margin-bottom: 22px;
}
.field {
  display: block;
  margin-top: 20px;
}
.lab {
  display: block;
  font-size: 9px;
  color: var(--c-dim);
  margin-bottom: 8px;
}
.field input {
  width: 100%;
  height: 50px;
  padding: 0 16px;
  font: inherit;
  font-size: 12px;
  color: var(--c-ink);
  background: var(--c-field);
  border: 1px solid transparent;
  border-radius: var(--r-none);
  outline: none;
  transition: border-color var(--dur-fast) var(--ease-out),
    background var(--dur-fast) var(--ease-out);
}
.field input:focus {
  background: #fff;
  border-color: var(--c-violet);
  box-shadow: 0 0 0 3px rgba(139, 92, 246, 0.12);
}

.err {
  margin-top: 14px;
  font-size: 10px;
  color: var(--c-danger);
}

.submit {
  width: 100%;
  height: 52px;
  margin-top: 30px;
  border-radius: var(--r-pill);
  background: var(--c-ink);
  color: #fff;
  font-size: 12px;
  letter-spacing: 2px;
  transition: transform var(--dur-fast) var(--ease-out), opacity var(--dur-fast);
}
.submit:hover:not(:disabled) {
  transform: translateY(-1px);
}
.submit:disabled {
  opacity: 0.6;
  cursor: default;
}

.hair {
  margin: 34px 0 20px;
}
.hair--soft {
  margin: 26px 0 18px;
  background: var(--c-line-soft);
}
.switch {
  margin-top: 16px;
  font-size: 10px;
  color: var(--c-dim);
}
.switch a {
  color: var(--c-violet);
  cursor: pointer;
  margin-left: 4px;
}
.demo-lab {
  margin-top: 0;
}
.demo {
  display: flex;
  gap: 10px;
  margin: 8px 0 16px;
}
.demo-btn {
  flex: 1;
  padding: 10px 12px;
  border: 1px solid var(--c-line);
  text-align: left;
  transition: all var(--dur-fast) var(--ease-out);
}
.demo-btn:hover {
  border-color: var(--c-violet);
}
.demo-btn b {
  display: block;
  font-family: var(--font-mono);
  font-size: 11px;
}
.demo-btn span {
  display: block;
  margin-top: 3px;
  font-size: 9px;
  color: var(--c-dim);
}
.role-pick {
  display: flex;
  gap: 10px;
  margin-top: 8px;
}
.role-btn {
  flex: 1;
  height: 40px;
  border: 1px solid var(--c-line);
  font-size: 11px;
  color: var(--c-sub);
}
.role-btn.on {
  border-color: var(--c-violet);
  color: var(--c-violet);
  background: rgba(139, 92, 246, 0.06);
}
.guest {
  font-size: 11px;
  color: var(--c-violet);
  cursor: pointer;
}
.hint {
  margin-top: 12px;
  font-size: 10px;
  color: var(--c-dim);
}
.ver {
  margin-top: 44px;
}
</style>
