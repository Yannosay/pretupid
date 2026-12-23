<template>
  <div class="wardrobe">
    <div class="wardrobe__stage">
      <canvas ref="canvasRef" class="wardrobe__canvas" aria-label="A player wearing the cosmetics you picked. Drag to turn." />
      <div class="wardrobe__emotes">
        <button v-for="emote in emotes" :key="emote.id" type="button" class="btn btn--secondary btn--small" @click="stage?.play(emote.animation)">
          {{ emote.name }}
        </button>
      </div>
    </div>

    <div class="wardrobe__chest">
      <div v-for="group in groups" :key="group.kind" class="wardrobe__group">
        <h3 class="wardrobe__label">{{ group.label }}</h3>
        <div class="wardrobe__slots" role="group" :aria-label="group.label">
          <button
            v-for="item in group.items"
            :key="item.id"
            type="button"
            class="wardrobe__slot"
            :class="{ 'wardrobe__slot--worn': worn[group.kind] === item.id }"
            :aria-pressed="worn[group.kind] === item.id"
            :aria-label="item.name"
            :title="item.name"
            @click="toggle(group.kind, item.id)"
            @mouseenter="hovered = item"
            @mouseleave="hovered = null"
            @focus="hovered = item"
            @blur="hovered = null"
          >
            <img v-if="icons[`${group.kind}/${item.id}`]" :src="icons[`${group.kind}/${item.id}`]" alt="" width="48" height="48" />
          </button>
        </div>
      </div>
      <div class="wardrobe__foot">
        <p class="wardrobe__info">
          <template v-if="described">
            <strong>{{ described.name }}</strong>
            <span>{{ described.description }}</span>
          </template>
        </p>
        <button type="button" class="btn" @click="randomise">Random outfit</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
interface CatalogWearable {
  id: string
  kind: WearableKind
  name: string
  description: string
  model: PreviewModel
  texture: { url: string } | null
}

export interface WardrobeCatalog {
  wearables: CatalogWearable[]
  emotes: { id: string; name: string; animation: StageEmote }[]
}

const props = defineProps<{ catalog: WardrobeCatalog }>()

const KINDS: { kind: WearableKind; label: string; first: string }[] = [
  { kind: 'hat', label: 'Hats', first: 'crown' },
  { kind: 'back', label: 'Back', first: 'angel_wings' },
  { kind: 'pet', label: 'Pets', first: 'baby_dragon' }
]

const canvasRef = ref<HTMLCanvasElement | null>(null)
const icons = ref<Record<string, string>>({})
const worn = reactive<Record<WearableKind, string>>({ hat: '', back: '', pet: '' })
const hovered = ref<CatalogWearable | null>(null)
const last = ref<CatalogWearable | null>(null)
const described = computed(() => hovered.value ?? last.value)
const emotes = computed(() => props.catalog.emotes)
const groups = computed(() =>
  KINDS.map((entry) => ({ ...entry, items: props.catalog.wearables.filter((item) => item.kind === entry.kind) })).filter((group) => group.items.length > 0)
)

let stage: WearableStage | null = null

function staged(item: CatalogWearable): StageWearable {
  return { kind: item.kind, model: item.model, textureUrl: item.texture?.url ?? null }
}

function dress() {
  const outfit = props.catalog.wearables.filter((item) => worn[item.kind] === item.id)
  void stage?.wear(outfit.map(staged)).catch(() => undefined)
}

function toggle(kind: WearableKind, id: string) {
  const removing = worn[kind] === id
  worn[kind] = removing ? '' : id
  last.value = removing ? null : (props.catalog.wearables.find((item) => item.kind === kind && item.id === id) ?? null)
  dress()
}

function randomise() {
  for (const group of groups.value) {
    const others = group.items.filter((item) => item.id !== worn[group.kind])
    if (others.length > 0) {
      worn[group.kind] = others[Math.floor(Math.random() * others.length)]!.id
    }
  }
  last.value = null
  dress()
}

onMounted(async () => {
  if (!canvasRef.value) return
  for (const group of groups.value) {
    worn[group.kind] = (group.items.find((item) => item.id === group.first) ?? group.items[0]!).id
  }
  stage = new WearableStage(canvasRef.value, false, window.matchMedia('(prefers-reduced-motion: reduce)').matches)
  dress()
  const items = props.catalog.wearables
  const rendered = await renderWearableIcons(items.map(staged), 96)
  icons.value = Object.fromEntries(items.map((item, index) => [`${item.kind}/${item.id}`, rendered[index] ?? '']))
})

onBeforeUnmount(() => {
  stage?.dispose()
  stage = null
})
</script>

<style scoped lang="scss">
.wardrobe {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
  gap: 1.5rem;
}

.wardrobe__stage,
.wardrobe__chest {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: var(--ledge);
}

.wardrobe__canvas {
  flex: 1;
  width: 100%;
  min-height: 26rem;
  background-color: var(--well-bg);
  box-shadow: var(--well);
  cursor: grab;

  &:active {
    cursor: grabbing;
  }
}

.wardrobe__emotes {
  display: flex;
  gap: 0.4rem;
  padding: 0.75rem;
  overflow-x: auto;
  scrollbar-width: thin;

  .btn {
    flex: none;
  }
}

.wardrobe__chest {
  gap: 1.25rem;
  padding: 1.25rem;
}

.wardrobe__group {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.wardrobe__label {
  margin: 0;
  font-family: var(--font-pixel);
  font-size: calc(1.875rem * var(--pixel-scale));
  font-weight: 400;
  line-height: 1;
}

.wardrobe__slots {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.wardrobe__slot {
  display: grid;
  place-items: center;
  width: 60px;
  height: 60px;
  padding: 0;
  background-color: var(--well-bg);
  border: 2px solid transparent;
  border-radius: var(--edge-radius);
  box-shadow: var(--well);
  cursor: pointer;

  &:hover {
    background-color: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--text-primary);
    outline-offset: 1px;
  }
}

.wardrobe__slot--worn,
.wardrobe__slot--worn:hover {
  background-color: color-mix(in srgb, var(--accent) 24%, var(--well-bg));
  border-color: var(--accent);
}

.wardrobe__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  margin-top: auto;
}

.wardrobe__info {
  display: flex;
  flex-direction: column;
  min-height: 3.2rem;
  margin: 0;
  line-height: 1.5;
  color: var(--text-secondary);

  strong {
    color: var(--text-primary);
  }
}

.wardrobe__foot .btn {
  flex: none;
}

@media (max-width: 900px) {
  .wardrobe {
    grid-template-columns: minmax(0, 1fr);
  }

  .wardrobe__canvas {
    min-height: 0;
    aspect-ratio: 1;
  }
}

@media (max-width: 480px) {
  .wardrobe__slot {
    width: 52px;
    height: 52px;
  }

  .wardrobe__foot {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
