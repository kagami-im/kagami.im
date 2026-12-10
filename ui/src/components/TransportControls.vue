<script setup lang="ts">
withDefaults(
  defineProps<{
    isPlaying: boolean
    variant?: 'desk' | 'stage'
  }>(),
  {
    variant: 'desk',
  }
)

defineEmits<{
  prev: []
  toggle: []
  next: []
}>()
</script>

<template>
  <div class="transport-controls" :class="`is-${variant}`">
    <button type="button" class="transport-btn" aria-label="上一首" @click="$emit('prev')">
      <svg viewBox="0 0 20 20" width="15" height="15" fill="currentColor">
        <path d="M5 4.5h1.6v11H5v-11Zm2.6 5.5 7.4-5v10l-7.4-5Z" />
      </svg>
    </button>
    <button
      type="button"
      class="transport-btn is-primary"
      :aria-label="isPlaying ? '暂停' : '播放'"
      @click="$emit('toggle')"
    >
      <svg v-if="isPlaying" viewBox="0 0 20 20" width="15" height="15" fill="currentColor">
        <rect x="5.5" y="4.5" width="3.2" height="11" rx="1" />
        <rect x="11.3" y="4.5" width="3.2" height="11" rx="1" />
      </svg>
      <svg v-else viewBox="0 0 20 20" width="15" height="15" fill="currentColor">
        <path d="M6.4 4.3 15.6 10l-9.2 5.7V4.3Z" />
      </svg>
    </button>
    <button type="button" class="transport-btn" aria-label="下一首" @click="$emit('next')">
      <svg viewBox="0 0 20 20" width="15" height="15" fill="currentColor">
        <path d="M13.4 4.5H15v11h-1.6v-11ZM5 5l7.4 5-7.4 5V5Z" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
.transport-controls {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
}

.transport-controls.is-stage {
  gap: var(--space-3);
}

.transport-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 1px solid var(--color-border);
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  transition:
    background-color var(--duration-fast) ease,
    border-color var(--duration-fast) ease,
    color var(--duration-fast) ease,
    transform var(--duration-fast) var(--ease-out);
}

.is-stage .transport-btn {
  background: var(--color-surface-glass);
}

.transport-btn:hover {
  background: var(--color-surface-muted);
  border-color: var(--color-border-strong);
  color: var(--color-text);
}

.transport-btn.is-primary {
  width: 40px;
  height: 40px;
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: var(--color-on-accent);
}

.transport-btn.is-primary:hover {
  opacity: 0.92;
  transform: scale(1.03);
}

.is-stage .transport-btn.is-primary:hover {
  transform: scale(1.04);
}

.transport-btn:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 2px;
}
</style>
