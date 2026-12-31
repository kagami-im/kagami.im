import { defineStore } from 'pinia'
import { ref } from 'vue'
import { backendEnabled } from '../config'
import * as authApi from '../data/api/auth'
import { AUTH_TOKEN_KEY, onUnauthorized } from '../data/api/client'
import { readStorage, removeStorage, writeStorage } from '../utils/storage'

export type AuthStatus = 'idle' | 'restoring' | 'authenticated' | 'anonymous'
export type AuthMode = 'login' | 'register'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(backendEnabled ? readStorage(AUTH_TOKEN_KEY) : null)
  const user = ref<authApi.UserMe | null>(null)
  const status = ref<AuthStatus>(backendEnabled ? 'idle' : 'anonymous')
  const sessionExpired = ref(false)

  const modalOpen = ref(false)
  const modalMode = ref<AuthMode>('login')

  let restoring = false

  const clearSession = () => {
    token.value = null
    user.value = null
    removeStorage(AUTH_TOKEN_KEY)
    status.value = 'anonymous'
  }

  const openModal = (mode: AuthMode = 'login', expired = false) => {
    if (!backendEnabled) {
      return
    }
    modalMode.value = mode
    sessionExpired.value = expired
    modalOpen.value = true
  }

  const closeModal = () => {
    modalOpen.value = false
  }

  const setToken = (value: string) => {
    token.value = value
    writeStorage(AUTH_TOKEN_KEY, value)
  }

  const loadMe = async () => {
    user.value = await authApi.fetchMe()
    status.value = 'authenticated'
  }

  const restore = async () => {
    if (!backendEnabled) {
      status.value = 'anonymous'
      return
    }
    if (!token.value) {
      status.value = 'anonymous'
      return
    }
    status.value = 'restoring'
    restoring = true
    try {
      await loadMe()
    } catch {
      // 10002 is cleared by the unauthorized handler; other failures (network,
      // 5xx) keep the token so a later reload can retry.
      if (status.value === 'restoring') {
        status.value = 'anonymous'
      }
    } finally {
      restoring = false
    }
  }

  const login = async (username: string, password: string) => {
    const response = await authApi.login({ username, password })
    setToken(response.accessToken)
    await loadMe()
    sessionExpired.value = false
    closeModal()
  }

  const register = async (username: string, password: string, nickname?: string) => {
    await authApi.register({ username, password, nickname })
    await login(username, password)
  }

  const logout = () => {
    clearSession()
    sessionExpired.value = false
  }

  onUnauthorized(() => {
    clearSession()
    // A stale token found at startup is cleared silently; only an active
    // request failing with 10002 prompts the user to sign in again.
    if (!restoring) {
      openModal('login', true)
    }
  })

  return {
    token,
    user,
    status,
    sessionExpired,
    modalOpen,
    modalMode,
    restore,
    login,
    register,
    logout,
    openModal,
    closeModal,
  }
})
