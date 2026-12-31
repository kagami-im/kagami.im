<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { backendEnabled } from '../config'
import { useThemeStore } from '../stores/theme'
import { useAuthStore } from '../stores/auth'

const pendingNavItems = ['文章', '归档', '标签']

const route = useRoute()
const themeStore = useThemeStore()
const { isDark } = storeToRefs(themeStore)
const authStore = useAuthStore()
const { status, user } = storeToRefs(authStore)

const isScrolled = ref(false)
const isElevated = computed(() => route.name !== 'home' || isScrolled.value)
const isAuthenticated = computed(() => status.value === 'authenticated' && user.value !== null)
const userInitial = computed(() => (user.value?.nickname || user.value?.username || '?').trim().charAt(0).toUpperCase())

const menuOpen = ref(false)
const userMenuRef = ref<HTMLElement | null>(null)

const handleScroll = () => {
  isScrolled.value = window.scrollY > 16
}

const handleDocumentClick = (event: MouseEvent) => {
  if (menuOpen.value && !userMenuRef.value?.contains(event.target as Node)) {
    menuOpen.value = false
  }
}

const handleKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Escape' && menuOpen.value) {
    menuOpen.value = false
  }
}

const handleLogout = () => {
  menuOpen.value = false
  authStore.logout()
}

onMounted(() => {
  handleScroll()
  window.addEventListener('scroll', handleScroll, { passive: true })
  document.addEventListener('click', handleDocumentClick)
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', handleScroll)
  document.removeEventListener('click', handleDocumentClick)
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <header class="app-header" :class="{ 'is-elevated': isElevated }" @dblclick.stop>
    <div class="header-inner">
      <RouterLink to="/" class="brand">
        <img src="/favicon.svg" class="brand-mark" alt="" aria-hidden="true" />
        <span class="brand-name">kagami</span>
      </RouterLink>

      <nav class="site-nav" aria-label="主导航">
        <RouterLink to="/" class="nav-link" exact-active-class="is-active">首页</RouterLink>
        <span
          v-for="item in pendingNavItems"
          :key="item"
          class="nav-link is-pending"
          aria-disabled="true"
          title="即将上线"
        >
          {{ item }}
        </span>
      </nav>

      <div class="header-actions">
        <template v-if="backendEnabled">
          <div v-if="status === 'restoring'" class="icon-button is-placeholder" aria-hidden="true" />

          <div v-else-if="isAuthenticated" ref="userMenuRef" class="user-menu">
            <button
              type="button"
              class="icon-button user-avatar"
              :aria-label="`${user?.nickname || user?.username} 的账户菜单`"
              :aria-expanded="menuOpen"
              aria-haspopup="menu"
              @click="menuOpen = !menuOpen"
            >
              {{ userInitial }}
            </button>
            <div v-if="menuOpen" class="user-dropdown" role="menu" @dblclick.stop>
              <div class="user-identity">
                <span class="user-nickname">{{ user?.nickname || user?.username }}</span>
                <span class="user-handle">@{{ user?.username }}</span>
              </div>
              <button type="button" class="user-logout" role="menuitem" @click="handleLogout">
                退出登录
              </button>
            </div>
          </div>

          <button
            v-else
            type="button"
            class="icon-button"
            aria-label="登录"
            title="登录 / 注册"
            @click="authStore.openModal('login')"
          >
            <svg viewBox="0 0 20 20" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.6">
              <circle cx="10" cy="6.8" r="3.1" />
              <path d="M4.2 16.4a5.8 5.8 0 0 1 11.6 0" stroke-linecap="round" />
            </svg>
          </button>
        </template>

        <button
          type="button"
          class="icon-button is-disabled"
          aria-label="搜索（即将上线）"
          title="搜索即将上线"
          disabled
        >
          <svg viewBox="0 0 20 20" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.6">
            <circle cx="9" cy="9" r="5.5" />
            <path d="M13.2 13.2L16.5 16.5" stroke-linecap="round" />
          </svg>
        </button>
        <button
          type="button"
          class="icon-button"
          :aria-label="isDark ? '切换为日间' : '切换为暮色'"
          :title="isDark ? '切换为日间' : '切换为暮色'"
          @click="themeStore.toggleTheme()"
        >
          <svg
            v-if="isDark"
            viewBox="0 0 20 20"
            width="16"
            height="16"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
          >
            <path
              d="M15.4 11.9A6 6 0 0 1 8.1 4.6a6.2 6.2 0 1 0 7.3 7.3Z"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </svg>
          <svg
            v-else
            viewBox="0 0 20 20"
            width="16"
            height="16"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
          >
            <circle cx="10" cy="10" r="3.4" />
            <path
              d="M10 2.8v1.6M10 15.6v1.6M2.8 10h1.6M15.6 10h1.6M4.9 4.9l1.1 1.1M14 14l1.1 1.1M15.1 4.9 14 6M6 14l-1.1 1.1"
              stroke-linecap="round"
            />
          </svg>
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 20;
  background: transparent;
  border-bottom: 1px solid transparent;
  transition:
    background-color var(--duration-base) ease,
    border-color var(--duration-base) ease,
    backdrop-filter var(--duration-base) ease;
}

.app-header.is-elevated {
  background: var(--color-header-bg);
  border-bottom-color: var(--color-border);
  backdrop-filter: blur(14px);
}

.header-inner {
  width: 100%;
  max-width: var(--layout-max-width);
  margin-inline: auto;
  display: flex;
  align-items: center;
  gap: var(--space-4);
  min-height: 58px;
  padding: var(--space-2) var(--space-6);
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
  color: var(--color-text);
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.brand-mark {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  opacity: 0.9;
}

.site-nav {
  display: flex;
  flex: 1 1 auto;
  flex-wrap: wrap;
  justify-content: center;
  align-items: center;
  gap: var(--space-6);
}

.nav-link {
  position: relative;
  padding-block: var(--space-1);
  color: var(--color-text-muted);
  font-size: 13.5px;
  letter-spacing: 0.03em;
  transition: color var(--duration-fast) ease;
}

.nav-link:hover,
.nav-link:focus-visible,
.nav-link.is-active {
  color: var(--color-text);
}

.nav-link.is-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -2px;
  height: 1.5px;
  background: var(--color-primary);
  border-radius: var(--radius-pill);
}

.nav-link.is-pending {
  color: var(--color-text-faint);
  cursor: default;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-left: auto;
}

.icon-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  transition:
    background-color var(--duration-fast) ease,
    border-color var(--duration-fast) ease,
    color var(--duration-fast) ease;
}

.icon-button:hover:not(:disabled) {
  background: var(--color-surface-muted);
  border-color: var(--color-border);
  color: var(--color-text);
}

.icon-button.is-disabled {
  color: var(--color-text-faint);
  cursor: default;
  opacity: 0.65;
}

.icon-button:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 2px;
}

.icon-button.is-placeholder {
  cursor: default;
}

.user-menu {
  position: relative;
}

.user-avatar {
  border-color: var(--color-border);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-family: var(--font-serif);
  font-size: 13px;
  font-weight: 600;
}

.user-dropdown {
  position: absolute;
  top: calc(100% + var(--space-2));
  right: 0;
  min-width: 168px;
  padding: var(--space-2);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-glass);
  box-shadow: var(--shadow-soft);
  backdrop-filter: blur(14px);
  z-index: 30;
}

.user-identity {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-2) var(--space-3) var(--space-3);
  border-bottom: 1px solid var(--color-border);
}

.user-nickname {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-handle {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--color-text-faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-logout {
  display: block;
  width: 100%;
  margin-top: var(--space-2);
  padding: var(--space-2) var(--space-3);
  border: 0;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--color-text-muted);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--duration-fast) ease,
    color var(--duration-fast) ease;
}

.user-logout:hover {
  background: var(--color-accent-warm-soft);
  color: var(--color-accent-warm);
}

.user-logout:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 1px;
}

@media (max-width: 767px) {
  .header-inner {
    flex-wrap: wrap;
    gap: var(--space-2);
    padding: var(--space-2) var(--space-4);
  }

  .site-nav {
    order: 3;
    flex-basis: 100%;
    justify-content: flex-start;
    gap: var(--space-4);
    padding-bottom: var(--space-1);
  }
}
</style>
