<template>
  <div ref="rootRef" class="notify">
    <button
      type="button"
      class="notify__trigger"
      :title="store.unreadCount > 0 ? `${store.unreadCount} new notifications` : 'Notifications'"
      aria-label="Notifications"
      :class="{ 'notify__trigger--open': store.open }"
      aria-haspopup="true"
      :aria-expanded="store.open"
      @click.stop="store.toggle()"
    >
      <span class="notify__icon" aria-hidden="true">
        <AppIcon name="bell" :size="18" />
      </span>
      <span v-if="store.unreadCount > 0" class="notify__badge">{{ store.unreadCount > 9 ? '9+' : store.unreadCount }}</span>
    </button>

    <Teleport to="body">
    <Transition name="notify-panel">
      <div v-if="store.open" ref="panelRef" class="notify__panel" role="dialog" aria-label="Notifications">
        <header class="notify__panel-header">
          <h3 class="notify__panel-title">Notifications</h3>
          <div class="notify__panel-actions">
            <button type="button" class="notify__panel-action" :disabled="!store.hasItems" @click="store.markAllRead()">Mark read</button>
            <button type="button" class="notify__panel-action" :disabled="!store.hasItems" @click="store.clearAll()">Clear</button>
          </div>
        </header>

        <div v-if="!store.hasItems" class="notify__empty">
          <AppIcon name="bell" :size="24" class="notify__empty-icon" />
          <p class="notify__empty-text">All caught up.</p>
        </div>

        <ul v-else class="notify__list">
          <li
            v-for="item in store.items"
            :key="item.id"
            class="notify__item"
            :class="[`notify__item--${item.kind}`, { 'notify__item--unread': !item.read }]"
          >
            <span class="notify__item-icon" aria-hidden="true"><AppIcon :name="ICONS[item.kind]" :size="14" /></span>
            <div class="notify__item-body">
              <p class="notify__item-title">{{ item.title }}</p>
              <p class="notify__item-message">{{ item.message }}</p>
              <button
                v-if="item.actionLabel && item.actionHandler"
                type="button"
                class="notify__item-action"
                @click="runAction(item)"
              >
                {{ item.actionLabel }}
              </button>
            </div>
            <button
              type="button"
              class="notify__item-dismiss"
              aria-label="Dismiss notification"
              @click="store.dismiss(item.id)"
            >
              <AppIcon name="x" :size="14" />
            </button>
          </li>
        </ul>
      </div>
    </Transition>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import AppIcon, { type IconName } from '@/components/AppIcon.vue'
import { useNotificationsStore, type AppNotification, type NotificationKind } from '@/stores/notifications'

const store = useNotificationsStore()
const rootRef = ref<HTMLElement | null>(null)
const panelRef = ref<HTMLElement | null>(null)

const ICONS: Record<NotificationKind, IconName> = {
  info: 'news',
  success: 'check',
  warning: 'alert',
  error: 'x'
}

function runAction(item: AppNotification) {
  if (item.actionHandler) {
    item.actionHandler()
  }
  store.dismiss(item.id)
}

function onDocumentClick(event: MouseEvent) {
  if (!store.open) return
  const root = rootRef.value
  if (!root) return
  const target = event.target as Node
  if (!root.contains(target) && !panelRef.value?.contains(target)) {
    store.close()
  }
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && store.open) {
    store.close()
  }
}

onMounted(() => {
  document.addEventListener('click', onDocumentClick)
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  document.removeEventListener('keydown', onKeydown)
})
</script>