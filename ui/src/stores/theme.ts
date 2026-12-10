import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { readStorage, writeStorage } from '../utils/storage'

const STORAGE_KEY = 'kagami-ui:dark'

function loadIsDark(): boolean {
  const saved = readStorage(STORAGE_KEY)
  if (saved !== null) {
    return saved === 'true'
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches
}

export const useThemeStore = defineStore('theme', () => {
  const isDark = ref(loadIsDark())

  // Apply to the root element so semantic tokens switch in one place.
  watch(
    isDark,
    (value) => {
      document.documentElement.classList.toggle('dark', value)
    },
    { immediate: true }
  )

  const toggleTheme = () => {
    isDark.value = !isDark.value
    writeStorage(STORAGE_KEY, String(isDark.value))
  }

  return { isDark, toggleTheme }
})
