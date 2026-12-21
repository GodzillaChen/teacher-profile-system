<script setup>
// @author skye17
// 登录页：沿用旧版左右分栏（左侧深蓝品牌区 + 右侧白色表单）
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const router = useRouter()
const route = useRoute()

const userId = ref('')
const password = ref('')
const loading = ref(false)

const canSubmit = computed(() => userId.value.trim() && password.value.trim() && !loading.value)

async function submit() {
    if (!canSubmit.value) {
        ui.warn('请输入工号与密码')
        return
    }
    loading.value = true
    try {
        await auth.login(userId.value.trim(), password.value.trim())
        const redirect = route.query.redirect
        router.replace(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : auth.homePath)
    } catch (e) {
        ui.error(e.message)
    } finally {
        loading.value = false
    }
}
</script>

<template>
  <div class="login">
    <!-- 左侧品牌区：深蓝底 + 装饰圆 -->
    <section class="login__brand">
      <div class="login__bubble login__bubble--a"></div>
      <div class="login__bubble login__bubble--b"></div>

      <div class="login__brand-inner">
        <h1 class="login__title">
          青年教师数字画像评价系统
        </h1>
        <p class="login__sub">
          数字化评价 · 精准化诊断 · 专业化成长
        </p>

        <ul class="login__points">
          <li><i></i>五大维度综合能力画像</li>
          <li><i></i>三级预警智能识别</li>
          <li><i></i>校 / 部门 / 教师三级权限</li>
        </ul>
      </div>
    </section>

    <!-- 右侧表单区 -->
    <section class="login__form-wrap">
      <form
        class="login__form"
        @submit.prevent="submit"
      >
        <div class="login__form-head">
          <h2>账号登录</h2>
          <p>请使用工号登录系统</p>
        </div>

        <div class="login__field">
          <label for="login-id">工号</label>
          <input
            id="login-id"
            v-model="userId"
            placeholder="请输入工号"
            autocomplete="username"
          >
        </div>
        <div class="login__field">
          <label for="login-pwd">密码</label>
          <input
            id="login-pwd"
            v-model="password"
            type="password"
            placeholder="请输入密码"
            autocomplete="current-password"
          >
        </div>

        <div class="login__demo">
          <div class="login__demo-title">
            演示账号
          </div>
          <div>部门管理者：dept01 / 123456</div>
          <div>青年教师：teacher01 / 123456</div>
        </div>

        <button
          type="submit"
          class="login__submit"
          :disabled="loading"
        >
          {{ loading ? '登录中...' : '登 录' }}
        </button>

        <div class="login__foot">
          © 2026 青年教师数字画像评价系统
        </div>
      </form>
    </section>
  </div>
</template>

<style scoped>
.login {
    display: flex;
    min-height: 100vh;
    min-height: 100dvh;
    background: var(--surface);
}

/* ---------- 品牌区 ---------- */
.login__brand {
    position: relative;
    width: 50%;
    overflow: hidden;
    background: var(--navy);
    display: flex;
    align-items: center;
    padding: 0 clamp(32px, 4.5vw, 88px);
}

.login__bubble {
    position: absolute;
    border-radius: 50%;
    background: #fff;
    opacity: .08;
}

.login__bubble--a {
    width: 256px;
    height: 256px;
    top: 80px;
    left: 80px;
    animation: float 6s ease-in-out infinite;
}

.login__bubble--b {
    width: 384px;
    height: 384px;
    right: -40px;
    bottom: 40px;
    animation: float 9s ease-in-out infinite reverse;
}

@keyframes float {

    0%,
    100% {
        transform: translateY(0);
    }

    50% {
        transform: translateY(-16px);
    }
}

.login__brand-inner {
    position: relative;
    z-index: 1;
    animation: motion-enter var(--dur-slow) var(--ease-enter) both;
}

.login__title {
    max-width: 12em;
    color: #fff;
    font-size: clamp(30px, 1.6vw + 12px, 44px);
    font-weight: 700;
    line-height: 1.4;
}

.login__sub {
    margin-top: 16px;
    color: rgba(255, 255, 255, .8);
    font-size: clamp(15px, .5vw + 12px, 19px);
}

.login__points {
    margin: 36px 0 0;
    padding: 0;
    list-style: none;
    display: flex;
    flex-direction: column;
    gap: 14px;
    color: rgba(255, 255, 255, .72);
    font-size: 14px;
}

.login__points li {
    display: flex;
    align-items: center;
    gap: 10px;
    animation: motion-enter var(--dur-slow) var(--ease-enter) both;
    animation-delay: calc(var(--dur-reveal-gap) * 3);
}

.login__points li:nth-child(2) {
    animation-delay: calc(var(--dur-reveal-gap) * 4);
}

.login__points li:nth-child(3) {
    animation-delay: calc(var(--dur-reveal-gap) * 5);
}

.login__points i {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: var(--brass);
}

/* ---------- 表单区 ---------- */
.login__form-wrap {
    width: 50%;
    display: grid;
    place-items: center;
    padding: clamp(24px, 4vh, 56px) 24px;
    overflow-y: auto;
}

.login__form {
    width: clamp(360px, 30vw, 440px);
    max-width: 100%;
    animation: motion-enter var(--dur-slow) var(--ease-enter) both;
    animation-delay: calc(var(--dur-reveal-gap) * 2);
}

.login__form-head {
    margin-bottom: 32px;
    text-align: center;
}

.login__form-head h2 {
    color: var(--navy);
    font-size: 24px;
    font-weight: 700;
}

.login__form-head p {
    margin-top: 6px;
    color: var(--ink-3);
    font-size: 13px;
}

.login__field {
    margin-bottom: 18px;
}

.login__field label {
    display: block;
    margin-bottom: 6px;
    color: var(--ink-2);
    font-size: 14px;
}

.login__field input {
    width: 100%;
    height: 44px;
    padding: 0 14px;
    border: 1px solid var(--rule);
    border-radius: var(--radius);
    background: var(--surface);
    color: var(--ink);
    transition: border-color var(--dur-fast) var(--ease-standard);
}

.login__field input:focus {
    outline: none;
    border-color: var(--navy);
}

.login__field input::placeholder {
    color: var(--ink-4);
}

.login__demo {
    padding: 12px;
    margin-bottom: 20px;
    border-radius: var(--radius);
    background: var(--paper);
    color: var(--ink-3);
    font-size: 12px;
    line-height: 1.9;
}

.login__demo-title {
    color: var(--ink-2);
    font-weight: 600;
}

.login__submit {
    width: 100%;
    height: 44px;
    border: 0;
    border-radius: var(--radius);
    background: var(--navy);
    color: #fff;
    font-size: 16px;
    font-weight: 500;
    transition: background var(--dur) var(--ease-standard),
        transform var(--dur) var(--ease-standard),
        box-shadow var(--dur) var(--ease-standard);
}

.login__submit:hover:not(:disabled) {
    background: var(--navy-2);
    transform: translateY(-2px);
    box-shadow: 0 10px 24px -10px rgba(0, 51, 102, .55);
}

.login__submit:disabled {
    opacity: .6;
    cursor: not-allowed;
}

.login__foot {
    margin-top: 40px;
    text-align: center;
    color: var(--ink-4);
    font-size: 12px;
}

/* 小笔记本：品牌区略收窄，表单仍保持舒适宽度 */
@media (max-width: 1180px) {
    .login__brand {
        width: 44%;
    }

    .login__form-wrap {
        flex: 1;
        width: auto;
    }
}

/* 短屏（1366×768 等）：压缩纵向留白，避免登录按钮落到折叠线以下 */
@media (max-height: 780px) and (min-width: 901px) {
    .login__points {
        margin-top: 24px;
    }

    .login__form-head {
        margin-bottom: 24px;
    }

    .login__foot {
        margin-top: 28px;
    }
}

@media (max-width: 900px) {
    .login__brand {
        display: none;
    }

    .login__form-wrap {
        width: 100%;
        min-height: 100dvh;
        padding: 24px 20px;
    }
}
</style>
