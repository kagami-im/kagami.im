<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useAuthStore } from '../stores/auth'
import { ApiError, friendlyMessage } from '../data/api/client'

const authStore = useAuthStore()
const { modalOpen, modalMode, sessionExpired } = storeToRefs(authStore)

const username = ref('')
const password = ref('')
const nickname = ref('')
const error = ref('')
const submitting = ref(false)
const usernameInput = ref<HTMLInputElement | null>(null)

const isLoginMode = computed(() => modalMode.value === 'login')
const submitLabel = computed(() => {
  if (submitting.value) return isLoginMode.value ? '登录中…' : '注册中…'
  return isLoginMode.value ? '登录' : '注册并登录'
})

const resetForm = () => {
  username.value = ''
  password.value = ''
  nickname.value = ''
  error.value = ''
  submitting.value = false
}

const focusFirst = () => {
  nextTick(() => usernameInput.value?.focus())
}

watch([modalOpen, modalMode], () => {
  if (modalOpen.value) {
    resetForm()
    focusFirst()
  }
})

const switchMode = () => {
  authStore.openModal(isLoginMode.value ? 'register' : 'login')
}

const dismiss = () => {
  if (!submitting.value) authStore.closeModal()
}

const validate = (): string | null => {
  const name = username.value.trim()
  if (!name) return '请输入用户名'
  // Login only checks presence: existing accounts may predate the registration
  // length rules, so enforcing those here would lock them out.
  if (isLoginMode.value) {
    if (!password.value) return '请输入密码'
    return null
  }
  if (name.length < 3 || name.length > 32) return '用户名需为 3–32 个字符'
  if (password.value.length < 8 || password.value.length > 64) return '密码需为 8–64 个字符'
  if (nickname.value.trim().length > 32) return '昵称不能超过 32 个字符'
  return null
}

const handleSubmit = async () => {
  if (submitting.value) return
  const validationError = validate()
  if (validationError) {
    error.value = validationError
    return
  }
  error.value = ''
  submitting.value = true
  try {
    const name = username.value.trim()
    if (isLoginMode.value) {
      await authStore.login(name, password.value)
    } else {
      const nick = nickname.value.trim()
      await authStore.register(name, password.value, nick || undefined)
    }
  } catch (e) {
    error.value = e instanceof ApiError ? friendlyMessage(e.code, e.message) : '操作失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

const handleKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Escape' && modalOpen.value && !submitting.value) {
    authStore.closeModal()
  }
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeydown))
</script>

<template>
  <Transition name="auth-modal">
    <div
      v-if="modalOpen"
      class="auth-backdrop"
      @click.self="dismiss"
      @dblclick.stop
    >
      <section
        class="auth-panel"
        role="dialog"
        aria-modal="true"
        :aria-label="isLoginMode ? '登录' : '注册'"
        @dblclick.stop
      >
        <header class="auth-head">
          <h2 class="auth-title">{{ isLoginMode ? '登录' : '注册' }}</h2>
          <button
            type="button"
            class="auth-close"
            aria-label="关闭"
            :disabled="submitting"
            @click="dismiss"
          >
            <svg viewBox="0 0 20 20" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.6">
              <path d="M5 5l10 10M15 5 5 15" stroke-linecap="round" />
            </svg>
          </button>
        </header>

        <p v-if="sessionExpired && isLoginMode" class="auth-notice">登录已过期，请重新登录</p>
        <p v-if="error" class="auth-error" role="alert">{{ error }}</p>

        <form class="auth-form" @submit.prevent="handleSubmit">
          <label class="field">
            <span class="field-label">用户名</span>
            <input
              ref="usernameInput"
              v-model="username"
              class="field-input"
              type="text"
              name="username"
              autocomplete="username"
              maxlength="32"
              :disabled="submitting"
              placeholder="3–32 个字符"
            />
          </label>

          <label v-if="!isLoginMode" class="field">
            <span class="field-label">昵称 <span class="field-optional">（可选）</span></span>
            <input
              v-model="nickname"
              class="field-input"
              type="text"
              name="nickname"
              maxlength="32"
              :disabled="submitting"
              placeholder="留空则使用用户名"
            />
          </label>

          <label class="field">
            <span class="field-label">密码</span>
            <input
              v-model="password"
              class="field-input"
              type="password"
              :name="isLoginMode ? 'password' : 'new-password'"
              :autocomplete="isLoginMode ? 'current-password' : 'new-password'"
              :maxlength="isLoginMode ? 128 : 64"
              :disabled="submitting"
              :placeholder="isLoginMode ? '请输入密码' : '8–64 个字符'"
            />
          </label>

          <button type="submit" class="auth-submit" :disabled="submitting">
            {{ submitLabel }}
          </button>
        </form>

        <footer class="auth-foot">
          <span class="auth-switch-hint">{{ isLoginMode ? '还没有账号？' : '已有账号？' }}</span>
          <button type="button" class="auth-switch" :disabled="submitting" @click="switchMode">
            {{ isLoginMode ? '注册' : '登录' }}
          </button>
        </footer>
      </section>
    </div>
  </Transition>
</template>

<style scoped>
.auth-backdrop {
  position: fixed;
  inset: 0;
  z-index: 60;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
  background: var(--color-header-bg);
  backdrop-filter: blur(8px);
}

.auth-panel {
  width: 100%;
  max-width: 360px;
  padding: var(--space-6);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-glass);
  box-shadow: var(--shadow-cover);
  backdrop-filter: blur(16px);
}

.auth-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--space-4);
}

.auth-title {
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--color-text);
}

.auth-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  transition:
    background-color var(--duration-fast) ease,
    color var(--duration-fast) ease;
}

.auth-close:hover:not(:disabled) {
  background: var(--color-surface-muted);
  color: var(--color-text);
}

.auth-close:disabled {
  opacity: 0.5;
  cursor: default;
}

.auth-notice,
.auth-error {
  margin-bottom: var(--space-4);
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius-xs);
  font-size: 13px;
  line-height: 1.5;
}

.auth-notice {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.auth-error {
  background: var(--color-accent-warm-soft);
  color: var(--color-accent-warm);
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.field-label {
  font-size: 13px;
  color: var(--color-text-muted);
}

.field-optional {
  color: var(--color-text-faint);
}

.field-input {
  width: 100%;
  padding: var(--space-3);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 14px;
  user-select: text;
  transition:
    border-color var(--duration-fast) ease,
    background-color var(--duration-base) ease;
}

.field-input::placeholder {
  color: var(--color-text-faint);
}

.field-input:focus {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 1px;
  border-color: var(--color-primary);
}

.field-input:disabled {
  opacity: 0.7;
}

.auth-submit {
  margin-top: var(--space-2);
  padding: var(--space-3) var(--space-4);
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: var(--color-primary);
  color: var(--color-on-accent);
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition: opacity var(--duration-fast) ease;
}

.auth-submit:hover:not(:disabled) {
  opacity: 0.88;
}

.auth-submit:disabled {
  opacity: 0.6;
  cursor: default;
}

.auth-submit:focus-visible,
.auth-switch:focus-visible,
.auth-close:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 2px;
}

.auth-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-1);
  margin-top: var(--space-5);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border);
  font-size: 13px;
}

.auth-switch-hint {
  color: var(--color-text-muted);
}

.auth-switch {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
}

.auth-switch:hover:not(:disabled) {
  text-decoration: underline;
}

.auth-switch:disabled {
  cursor: default;
  opacity: 0.6;
}

.auth-modal-enter-active,
.auth-modal-leave-active {
  transition: opacity var(--duration-base) ease;
}

.auth-modal-enter-from,
.auth-modal-leave-to {
  opacity: 0;
}

.auth-modal-enter-active .auth-panel,
.auth-modal-leave-active .auth-panel {
  transition: transform var(--duration-base) var(--ease-out);
}

.auth-modal-enter-from .auth-panel,
.auth-modal-leave-to .auth-panel {
  transform: translateY(8px);
}

@media (prefers-reduced-motion: reduce) {
  .auth-modal-enter-active,
  .auth-modal-leave-active,
  .auth-modal-enter-active .auth-panel,
  .auth-modal-leave-active .auth-panel {
    transition: none;
  }
}
</style>
