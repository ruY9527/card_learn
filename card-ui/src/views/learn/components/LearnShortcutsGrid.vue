<template>
  <section class="shortcuts-section">
    <div class="shortcuts-grid">
      <div v-for="item in shortcuts" :key="item.path" class="shortcut-card" :class="{ primary: item.primary }" @click="router.push(item.path)">
        <div class="shortcut-icon">{{ item.icon }}</div>
        <div class="shortcut-info">
          <div class="shortcut-title">{{ item.title }}</div>
          <div class="shortcut-desc">{{ item.desc }}</div>
        </div>
        <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'

interface ShortcutItem {
  path: string
  icon: string
  title: string
  desc: string
  primary?: boolean
}

const router = useRouter()
const shortcuts: ShortcutItem[] = [
  { path: '/learn/study', icon: '🎯', title: '开始刷卡片', desc: '选择科目，开始高效学习', primary: true },
  { path: '/learn/chapters', icon: '🌳', title: '按章节学习', desc: '沿教材目录推进，查看章节掌握率' },
  { path: '/learn/wrong-book', icon: '📕', title: '错题本与卡组', desc: '错题清零、收藏与自建卡组' },
  { path: '/learn/quiz', icon: '⏱️', title: '考前冲刺快测', desc: '限时组卷，生成薄弱诊断报告' },
  { path: '/learn/roadmap', icon: '🧭', title: '自适应路线图', desc: '按考期拆解周里程碑与今日任务' },
  { path: '/learn/exam', icon: '📝', title: '真题模考中心', desc: '限时答题、自动判分与错题回流' },
  { path: '/learn/sprint', icon: '⚠️', title: '考前风险预测', desc: '定位高危遗忘考点并导出速查表' },
  { path: '/learn/graph', icon: '🕸️', title: '知识关联图谱', desc: '前置依赖、易混对比与相似推荐' },
  { path: '/learn/audio', icon: '🎧', title: '通勤语音听背', desc: 'TTS 顺序朗读，碎片时间磨耳朵' },
  { path: '/learn/plaza', icon: '👥', title: '卡组广场与自习室', desc: '订阅公开卡组、组队打卡周榜' },
  { path: '/learn/focus', icon: '⏱️', title: '专注番茄钟', desc: '沉浸计时自习，有效时长奖励经验' }
]
</script>

<style scoped lang="scss">
.shortcuts-section {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 32px;
}
.shortcuts-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
}
.shortcut-card {
  background: #fff;
  border-radius: 16px;
  padding: 28px;
  display: flex;
  align-items: center;
  gap: 20px;
  border: 1px solid #f0f0f0;
  cursor: pointer;
  transition: all 0.3s;
  &.primary {
    background: linear-gradient(135deg, #667eea10, #764ba210);
    border-color: #667eea30;
    &:hover {
      transform: translateY(-4px);
      box-shadow: 0 12px 40px rgba(102, 126, 234, 0.15);
      border-color: #667eea60;
    }
  }
  &.disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}
.shortcut-icon {
  font-size: 36px;
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f8f9fd;
  border-radius: 16px;
  flex-shrink: 0;
}
.shortcut-info { flex: 1; }
.shortcut-title {
  font-size: 17px;
  font-weight: 600;
  color: #1a1a2e;
  margin-bottom: 4px;
}
.shortcut-desc { font-size: 13px; color: #999; }
.shortcut-arrow { color: #667eea; font-size: 20px; }
.coming-soon {
  font-size: 12px;
  color: #bbb;
  background: #f5f5f5;
  padding: 4px 12px;
  border-radius: 10px;
}
@media (max-width: 768px) {
  .shortcuts-section { padding: 0 16px; }
  .shortcuts-grid { grid-template-columns: 1fr; }
}
</style>
