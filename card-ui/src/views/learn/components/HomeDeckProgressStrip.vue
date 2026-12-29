<template>
  <section v-if="topDecks.length > 0" class="deck-strip-section">
    <div class="strip-head">
      <h3>我的专项卡组</h3>
      <el-button link type="primary" size="small" @click="$router.push('/learn/wrong-book')">管理全部卡组</el-button>
    </div>
    <div class="strip-grid">
      <div
        v-for="deck in topDecks"
        :key="deck.deckId"
        class="strip-card"
        @click="$router.push({ path: `/learn/study/deck/${deck.deckId}`, query: { deckName: deck.deckName } })"
      >
        <div class="strip-card-head">
          <span class="strip-name">{{ deck.deckName }}</span>
          <span class="strip-count">{{ deck.masteredCount || 0 }}/{{ deck.cardCount || 0 }}</span>
        </div>
        <el-progress :percentage="calcPercent(deck)" :stroke-width="6" :show-text="false" />
        <div class="strip-foot">
          <span>掌握率 {{ calcPercent(deck) }}%</span>
          <span class="go-link">开刷 →</span>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { UserDeckVO } from '@/api/deepStudy'

const props = defineProps<{
  decks: UserDeckVO[]
}>()

const topDecks = computed(() => props.decks.slice(0, 4))
const calcPercent = (deck: UserDeckVO) => {
  const total = deck.cardCount || 0
  if (total <= 0) return 0
  return Math.min(100, Math.round(((deck.masteredCount || 0) / total) * 100))
}
</script>

<style scoped lang="scss">
.deck-strip-section { max-width: min(1680px, 94vw); margin: 0 auto; padding: 24px 32px 0; }
.strip-head {
  display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;
  h3 { margin: 0; font-size: 16px; font-weight: 600; color: #1a1a2e; }
}
.strip-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; }
.strip-card {
  background: #fff; border: 1px solid #f0f0f0; border-radius: 14px; padding: 16px; cursor: pointer; transition: all 0.2s;
  &:hover { transform: translateY(-2px); box-shadow: 0 8px 24px rgba(0, 0, 0, 0.05); border-color: #4f63f040; }
}
.strip-card-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 10px; }
.strip-name { font-size: 14px; font-weight: 600; color: #1a1a2e; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.strip-count { font-size: 12px; color: #909399; flex-shrink: 0; }
.strip-foot { display: flex; justify-content: space-between; font-size: 12px; color: #606266; margin-top: 8px; }
.go-link { color: #4f63f0; font-weight: 500; }
@media (max-width: 768px) { .strip-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
