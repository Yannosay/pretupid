<template>
  <div class="faq">
    <div v-for="(item, index) in items" :key="index" class="faq__item">
      <button class="faq__question" :aria-expanded="openIndex === index" @click="openIndex = openIndex === index ? -1 : index">
        {{ item.question }}
        <SiteIcon :name="openIndex === index ? 'minus' : 'plus'" :size="18" class="faq__icon" />
      </button>
      <div v-if="openIndex === index" class="faq__answer">
        {{ item.answer }}
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
defineProps<{
  items: Array<{ question: string; answer: string }>
}>()

const openIndex = ref(-1)
</script>

<style scoped lang="scss">
.faq {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.faq__item {
  background-color: var(--bg-secondary);
  border-radius: var(--edge-radius);
  box-shadow: var(--ledge);
  overflow: hidden;
}

.faq__question {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  width: 100%;
  padding: 1rem 1.25rem;
  font-family: var(--font-body);
  font-size: 1.0625rem;
  font-weight: 600;
  text-align: left;
  color: var(--text-primary);
  background: none;
  border: none;
  cursor: pointer;

  &:hover {
    background-color: var(--bg-tertiary);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.faq__icon {
  color: var(--accent);
}

.faq__answer {
  max-width: 44rem;
  padding: 0 1.25rem 1.25rem;
  color: var(--text-secondary);
}
</style>
