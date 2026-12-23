<template>
  <div class="wall" :style="style" aria-hidden="true" />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { Instance } from '@/types'
import { iconTextureName, textureUrl } from '@/utils/instanceIcon'

const props = withDefaults(defineProps<{ instance: Pick<Instance, 'id' | 'icon_url'> & { icon_style?: string | null }; tile?: number }>(), { tile: 48 })

const style = computed(() => {
  const picture = props.instance.icon_url
  const source = picture ?? textureUrl(iconTextureName(props.instance.icon_style, props.instance.id))
  if (!source) return undefined
  return {
    backgroundImage: `linear-gradient(var(--wall-shade), var(--wall-shade)), url("${source}")`,
    backgroundSize: picture ? 'auto, cover' : `auto, ${props.tile}px`,
    backgroundPosition: picture ? '0 0, center' : '0 0, 0 0',
    imageRendering: picture ? ('auto' as const) : ('pixelated' as const)
  }
})
</script>

<style scoped lang="scss">
.wall {
  --wall-shade: rgba(16, 12, 30, 0.34);
  background-color: var(--bg-tertiary);
}
</style>
