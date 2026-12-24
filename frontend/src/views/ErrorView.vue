<template>
  <div class="error-view">
    <header class="page-header">
      <div>
        <h1 class="page-header__title">{{ message ? 'This page crashed' : cleared ? 'Page still not found' : 'Page not found' }}</h1>
        <p v-if="message" class="error-view__message">{{ message }}</p>
      </div>
      <div class="page-header__actions">
        <button class="btn" @click="leave">Go to Home</button>
      </div>
    </header>
    <BlockPlayground :label="message ? '500' : '404'" @cleared="cleared = true" />
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import BlockPlayground from '@ui/BlockPlayground.vue'

defineProps<{ message?: string }>()
const emit = defineEmits<{ (e: 'leave'): void }>()

const router = useRouter()
const cleared = ref(false)

async function leave() {
  await router.push('/').catch(() => void 0)
  emit('leave')
}
</script>

<style scoped>
.error-view {
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.error-view__message {
  margin: 0.4rem 0 0;
  overflow-wrap: anywhere;
  color: var(--text-secondary);
  user-select: text;
}
</style>
