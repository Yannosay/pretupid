<template>
  <section class="diagnose">
    <div class="diagnose__part">
      <header class="diagnose__header">
        <h2 class="diagnose__title">Mod check</h2>
        <button class="btn btn--secondary btn--small" :disabled="checking" @click="check">{{ checking ? 'Checking' : 'Check again' }}</button>
      </header>
      <div v-if="checkError" class="form-error form-error--block">{{ checkError }}</div>
      <p v-else-if="report && report.issues.length === 0" class="diagnose__ok">
        <AppIcon name="check" :size="16" />
        {{ report.checked === 0 ? 'There are no enabled mods to check.' : `No problems found in ${report.checked} ${report.checked === 1 ? 'mod' : 'mods'}.` }}
      </p>
      <div v-else-if="report" class="rows">
        <div v-for="issue in report.issues" :key="issue.kind + issue.message" class="row">
          <AppIcon name="alert" :size="18" class="diagnose__alert" />
          <span class="row__text">
            <span class="diagnose__issue">{{ ISSUES[issue.kind] }}</span>
            <span class="row__meta">{{ issue.message }}</span>
          </span>
          <RouterLink
            v-if="issue.search"
            :to="{ path: '/browse', query: { type: 'mod', q: issue.search, instance: instanceId } }"
            class="btn btn--secondary btn--small"
          >
            Find mod
          </RouterLink>
        </div>
      </div>
    </div>

    <div class="diagnose__part">
      <h2 class="diagnose__title">Crash finder</h2>
      <div v-if="finderError" class="form-error form-error--block">{{ finderError }}</div>
      <div v-if="finder" class="panel diagnose__finder">
        <template v-if="finder.phase === 'idle'">
          <p>Finds the mod that crashes your game. Half of your mods are switched off, you start the game, and each answer narrows the search.</p>
          <button class="btn" :disabled="busy || locked" @click="act(() => startCrashFinder(instanceId))">Start search</button>
        </template>
        <template v-else-if="finder.phase === 'testing'">
          <p class="diagnose__round">
            Round {{ finder.round }}, {{ finder.rounds_left <= 1 ? 'last one' : `about ${finder.rounds_left} to go` }}
          </p>
          <p>{{ finder.active }} mods are on and {{ finder.suspects.length }} are still suspects. Play until the crash would normally happen, then answer.</p>
          <div class="diagnose__actions">
            <PlayButton :instance-id="instanceId" />
            <button class="btn btn--danger" :disabled="busy || locked" @click="act(() => answerCrashFinder(instanceId, true))">It crashed</button>
            <button class="btn btn--success" :disabled="busy || locked" @click="act(() => answerCrashFinder(instanceId, false))">It worked</button>
            <button class="btn btn--ghost" :disabled="busy || locked" @click="act(() => finishCrashFinder(instanceId, false))">Stop search</button>
          </div>
        </template>
        <template v-else-if="finder.phase === 'found'">
          <p>{{ finder.suspects.length === 1 ? 'This mod causes the crash:' : 'The crash comes from one of these mods, which depend on each other:' }}</p>
          <ul class="diagnose__suspects">
            <li v-for="suspect in finder.suspects" :key="suspect.id">
              <img v-if="suspect.icon_url" :src="suspect.icon_url" alt="" />
              <AppIcon v-else name="puzzle" :size="24" />
              {{ suspect.title }}
            </li>
          </ul>
          <div class="diagnose__actions">
            <button class="btn" :disabled="busy || locked" @click="act(() => finishCrashFinder(instanceId, true))">
              {{ finder.suspects.length === 1 ? 'Disable it and finish' : 'Disable them and finish' }}
            </button>
            <button class="btn btn--ghost" :disabled="busy || locked" @click="act(() => finishCrashFinder(instanceId, false))">Keep all mods on</button>
          </div>
        </template>
        <template v-else>
          <p>No single mod could be blamed. The crash may need several mods together or have another cause.</p>
          <button class="btn" :disabled="busy || locked" @click="act(() => finishCrashFinder(instanceId, false))">Finish</button>
        </template>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import PlayButton from '@/components/PlayButton.vue'
import { answerCrashFinder, checkInstanceHealth, crashFinderState, finishCrashFinder, startCrashFinder } from '@/api'
import type { CrashFinderState, HealthIssue, HealthReport } from '@/types'

const props = defineProps<{ instanceId: string; locked: boolean }>()

const ISSUES: Record<HealthIssue['kind'], string> = {
  damaged: 'Damaged file',
  duplicate: 'Installed twice',
  loader: 'Wrong loader',
  conflict: 'Incompatible mods',
  missing: 'Missing requirement'
}

const report = ref<HealthReport | null>(null)
const checking = ref(false)
const checkError = ref<string | null>(null)
const finder = ref<CrashFinderState | null>(null)
const finderError = ref<string | null>(null)
const busy = ref(false)

async function check() {
  const id = props.instanceId
  checking.value = true
  checkError.value = null
  try {
    const result = await checkInstanceHealth(id)
    if (id === props.instanceId) report.value = result
  } catch (e) {
    if (id === props.instanceId) checkError.value = String(e)
  } finally {
    checking.value = false
  }
}

async function act(action: () => Promise<CrashFinderState>) {
  busy.value = true
  finderError.value = null
  try {
    finder.value = await action()
  } catch (e) {
    finderError.value = String(e)
  } finally {
    busy.value = false
  }
}

watch(
  () => props.instanceId,
  (id) => {
    report.value = null
    finder.value = null
    check()
    act(() => crashFinderState(id))
  },
  { immediate: true }
)
</script>

<style scoped>
.diagnose {
  display: flex;
  flex-direction: column;
  gap: 1.75rem;
}

.diagnose__part {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

.diagnose__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.diagnose__title {
  font-size: 1rem;
}

.diagnose__ok {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.diagnose__ok svg {
  color: var(--success);
}

.diagnose__alert {
  flex-shrink: 0;
  color: var(--warning);
}

.diagnose__issue,
.diagnose__round {
  font-weight: 600;
}

.diagnose__finder {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.9rem;
}

.diagnose__finder p {
  max-width: 68ch;
}

.diagnose__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.6rem;
}

.diagnose__suspects {
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  padding: 0;
  font-weight: 600;
  list-style: none;
}

.diagnose__suspects li {
  display: flex;
  align-items: center;
  gap: 0.6rem;
}

.diagnose__suspects img {
  width: 28px;
  height: 28px;
  border-radius: calc(var(--edge-radius) / 2);
}
</style>
