<template>
  <div>
    <div class="toolbar">
      <el-button type="primary" @click="emit('create')">新建卡组</el-button>
      <el-input
        :model-value="shareCode"
        placeholder="输入他人分享码预览/克隆"
        style="width: 260px"
        @update:model-value="emit('update:shareCode', $event)"
      />
      <el-button @click="emit('preview')">预览</el-button>
      <el-button type="primary" @click="emit('clone')">克隆</el-button>
    </div>
    <div class="deck-grid">
      <el-card v-for="deck in decks" :key="deck.deckId" class="deck-card" shadow="hover">
        <template #header>
          <div class="deck-head">
            <span>{{ deck.deckName }}</span>
            <el-tag v-if="deck.isPublic === 1" size="small" type="success">公开</el-tag>
          </div>
        </template>
        <div class="deck-desc">{{ deck.description || '暂无简介' }}</div>
        <div class="deck-stats">
          卡片 {{ deck.cardCount }} 张 · 已掌握 {{ deck.masteredCount }} 张
        </div>
        <div v-if="deck.shareCode" class="deck-share">分享码 {{ deck.shareCode }}</div>
        <div class="deck-actions">
          <el-button link type="primary" @click="goStudyDeck(deck)">开刷</el-button>
          <el-button link type="primary" @click="goQuizDeck(deck)">快测</el-button>
          <el-button link type="primary" @click="emit('openCards', deck)">卡片</el-button>
          <el-button link type="primary" @click="emit('edit', deck)">编辑</el-button>
          <el-button link type="primary" @click="emit('merge', deck)">合并</el-button>
          <el-button link type="warning" @click="emit('prune', deck)">瘦身</el-button>
          <el-button link type="primary" @click="goPrintDeck(deck)">打印</el-button>
          <el-button link type="success" @click="emit('export', deck, 'MARKDOWN')">MD</el-button>
          <el-button link type="warning" @click="emit('export', deck, 'ANKI_TSV')">Anki</el-button>
          <el-button link type="danger" @click="emit('delete', deck)">删除</el-button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import type { UserDeckVO } from '@/api/deepStudy'

const router = useRouter()

defineProps<{
  decks: UserDeckVO[]
  shareCode: string
}>()

const goStudyDeck = (deck: UserDeckVO) => {
  router.push({
    path: `/learn/study/deck/${deck.deckId}`,
    query: { deckName: deck.deckName }
  })
}

const goQuizDeck = (deck: UserDeckVO) => {
  router.push({
    path: '/learn/quiz',
    query: { mode: 'DECK', deckId: String(deck.deckId) }
  })
}

const goPrintDeck = (deck: UserDeckVO) => {
  router.push({
    path: '/learn/wrong-book/print',
    query: { mode: 'deck', deckId: String(deck.deckId), deckName: deck.deckName }
  })
}

const emit = defineEmits<{
  (e: 'update:shareCode', value: string): void
  (e: 'create'): void
  (e: 'edit', deck: UserDeckVO): void
  (e: 'merge', deck: UserDeckVO): void
  (e: 'prune', deck: UserDeckVO): void
  (e: 'preview'): void
  (e: 'clone'): void
  (e: 'openCards', deck: UserDeckVO): void
  (e: 'export', deck: UserDeckVO, format: 'MARKDOWN' | 'ANKI_TSV' | 'JSON'): void
  (e: 'delete', deck: UserDeckVO): void
}>()
</script>

<style scoped lang="scss">
.toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; flex-wrap: wrap; }
.deck-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; }
.deck-head { display: flex; justify-content: space-between; align-items: center; }
.deck-desc { font-size: 13px; color: #606266; min-height: 36px; }
.deck-stats { font-size: 12px; color: #909399; margin-top: 8px; }
.deck-share { font-size: 12px; color: #4f63f0; margin-top: 6px; }
.deck-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; margin-top: 10px; }
</style>
