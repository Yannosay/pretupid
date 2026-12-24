<template>
  <div
    class="skin-slot-card"
    :class="{ 'skin-slot-card--active': active, 'skin-slot-card--over': over }"
    draggable="true"
    role="button"
    tabindex="0"
    :aria-pressed="active"
    :aria-label="slot.name"
    @dragstart="$emit('drag-start', slot)"
    @dragenter.prevent="over = true"
    @dragover.prevent="over = true"
    @dragleave="over = false"
    @drop.prevent="drop"
    @click="$emit('select')"
    @keydown.enter.self.prevent="$emit('select')"
    @keydown.space.self.prevent="$emit('select')"
  >
    <div class="skin-slot-card__preview">
      <SkinFigure :texture="texture" :model="slot.model_type" class="skin-slot-card__figure" />
      <div class="skin-slot-card__actions">
        <button class="icon-btn icon-btn--small" title="Export PNG" aria-label="Export PNG" @click.stop="$emit('export')">
          <AppIcon name="download" :size="14" />
        </button>
        <button class="icon-btn icon-btn--small skin-slot-card__remove" title="Remove" aria-label="Remove skin" @click.stop="$emit('delete')">
          <AppIcon name="trash" :size="14" />
        </button>
      </div>
    </div>
    <div class="skin-slot-card__body">
      <span class="skin-slot-card__name" :title="slot.name">{{ slot.name }}</span>
      <span class="skin-slot-card__meta">{{ slot.model_type === 'slim' ? 'Slim' : 'Classic' }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import SkinFigure from '@/components/SkinFigure.vue'
import type { SkinSlotDto } from '@/types/profile'

const props = defineProps<{
  slot: SkinSlotDto
  active: boolean
  previewUrl: string
}>()

const emit = defineEmits<{
  (e: 'select'): void
  (e: 'export'): void
  (e: 'delete'): void
  (e: 'drag-start', slot: SkinSlotDto): void
  (e: 'drop', slot: SkinSlotDto): void
}>()

const over = ref(false)
const texture = computed(() => props.slot.data_url || props.previewUrl)

function drop() {
  over.value = false
  emit('drop', props.slot)
}
</script>

<style scoped lang="scss">
.skin-slot-card {
  display: flex;
  flex-direction: column;
  background-color: var(--bg-tertiary);
  border-radius: var(--edge-radius);
  overflow: hidden;
  cursor: pointer;

  &:hover {
    background-color: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--text-primary);
    outline-offset: 2px;
  }
}

.skin-slot-card--active {
  box-shadow: 0 0 0 2px var(--accent);
}

.skin-slot-card--over {
  box-shadow: 0 0 0 2px var(--text-primary);
}

.skin-slot-card__preview {
  position: relative;
  display: flex;
  justify-content: center;
  padding: 1rem 0;
  background-color: var(--well-bg);
}

.skin-slot-card__figure {
  width: 80px;
  height: 160px;
}

.skin-slot-card__actions {
  position: absolute;
  top: 0.4rem;
  right: 0.4rem;
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  opacity: 0;

  .skin-slot-card:hover &,
  .skin-slot-card:focus-within & {
    opacity: 1;
  }
}

.skin-slot-card__remove:hover {
  color: var(--danger);
}

.skin-slot-card__body {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 0.5rem;
  min-width: 0;
  padding: 0.6rem 0.75rem;
}

.skin-slot-card__name {
  min-width: 0;
  font-weight: 600;
  font-size: 0.9rem;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.skin-slot-card__meta {
  flex-shrink: 0;
  font-size: 0.8rem;
  color: var(--text-secondary);
}
</style>
