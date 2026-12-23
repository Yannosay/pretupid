<template>
  <img ref="image" :src="url ?? PLACEHOLDER" :alt="failed ? `${shot.file_name} could not be read` : shot.file_name" />
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { readScreenshot } from '@/api'
import type { Screenshot } from '@/types'

const PLACEHOLDER = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7'

const props = defineProps<{ shot: Screenshot; eager?: boolean }>()

const image = ref<HTMLImageElement | null>(null)
const url = ref<string | null>(null)
const failed = ref(false)
let observer: IntersectionObserver | null = null
let wanted = false

function release() {
  if (url.value) URL.revokeObjectURL(url.value)
  url.value = null
}

async function show() {
  wanted = true
  if (url.value || failed.value) return
  try {
    const bytes = await readScreenshot(props.shot.instance_id, props.shot.file_name)
    if (wanted && !url.value) url.value = URL.createObjectURL(new Blob([bytes], { type: 'image/png' }))
  } catch {
    failed.value = true
  }
}

function hide() {
  wanted = false
  release()
}

onMounted(() => {
  if (props.eager || !image.value) {
    show()
    return
  }
  observer = new IntersectionObserver((entries) => (entries[entries.length - 1].isIntersecting ? show() : hide()), { rootMargin: '300px' })
  observer.observe(image.value)
})

onBeforeUnmount(() => {
  observer?.disconnect()
  hide()
})
</script>
