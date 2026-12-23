<template>
  <div class="range" :class="{ 'range--block': block }">
    <div class="range__body" :style="bodyStyle">
      <span v-if="defaultValue !== undefined" class="range__default" />
      <input
        :id="id"
        class="range__input"
        type="range"
        :min="min"
        :max="max"
        :step="step"
        :value="current"
        :disabled="disabled"
        :aria-label="label"
        :aria-valuetext="text"
        @input="onInput"
        @change="onChange"
        @dblclick="reset"
      />
    </div>
    <output v-if="!hideValue" class="range__value" :for="id">{{ text }}</output>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue: number
    min?: number
    max?: number
    step?: number
    id?: string
    label?: string
    defaultValue?: number
    format?: (value: number) => string
    lazy?: boolean
    block?: boolean
    hideValue?: boolean
    disabled?: boolean
  }>(),
  { min: 0, max: 100, step: 1 }
)
const emit = defineEmits<{ (e: 'update:modelValue', value: number): void }>()

const current = ref(props.modelValue)

watch(
  () => props.modelValue,
  (value) => {
    current.value = value
  }
)

const text = computed(() => (props.format ? props.format(current.value) : String(current.value)))

function fraction(value: number): number {
  const span = props.max - props.min
  return span > 0 ? Math.min(1, Math.max(0, (value - props.min) / span)) : 0
}

const bodyStyle = computed(() => ({
  '--range-fill': fraction(current.value),
  '--range-default': props.defaultValue === undefined ? undefined : fraction(props.defaultValue)
}))

function onInput(event: Event) {
  current.value = Number((event.target as HTMLInputElement).value)
  if (!props.lazy) emit('update:modelValue', current.value)
}

function onChange(event: Event) {
  current.value = Number((event.target as HTMLInputElement).value)
  if (props.lazy) emit('update:modelValue', current.value)
}

function reset() {
  if (props.defaultValue === undefined || props.disabled) return
  current.value = props.defaultValue
  emit('update:modelValue', props.defaultValue)
}
</script>
