<template>
  <Transition :name="`page-${transition}`" :mode="transition === 'none' ? undefined : 'out-in'" :css="transition !== 'none'">
    <slot />
  </Transition>
</template>

<script setup lang="ts">
import { watch } from 'vue'
import { useTransition } from '@/composables/useTransition'

const props = defineProps<{ index: number }>()

const transition = useTransition()

watch(
  () => props.index,
  (next, previous) => document.documentElement.style.setProperty('--page-direction', next < previous ? '-1' : '1'),
  { flush: 'sync' }
)
</script>
