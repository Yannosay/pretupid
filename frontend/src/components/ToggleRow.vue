<template>
  <label class="setting-row">
    <span class="setting-row__text">
      <span class="setting-row__label">{{ label }}</span>
      <span v-if="$slots.default" class="setting-row__note"><slot /></span>
    </span>
    <span class="toggle">
      <input
        type="checkbox"
        class="toggle__input"
        :checked="modelValue"
        :disabled="disabled"
        @change="emit('update:modelValue', ($event.target as HTMLInputElement).checked)"
      />
      <span class="toggle__track" />
    </span>
  </label>
</template>

<script setup lang="ts">
defineProps<{ label: string; modelValue: boolean; disabled?: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void }>()
</script>
