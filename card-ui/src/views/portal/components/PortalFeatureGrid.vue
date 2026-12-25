<template>
  <!-- 功能特色 -->
  <section id="features" class="features-section">
    <div class="section-header">
      <h2 class="section-title">功能特色</h2>
      <p class="section-desc">专为考研复习设计的智能学习工具</p>
    </div>
    <div class="features-grid">
      <div
        v-for="(feature, index) in features"
        :key="feature.title"
        class="feature-card"
        :class="{ visible: featuresVisible[index] }"
      >
        <div class="feature-icon">{{ feature.icon }}</div>
        <h3 class="feature-title">{{ feature.title }}</h3>
        <p class="feature-desc">{{ feature.desc }}</p>
      </div>
    </div>
  </section>

  <!-- 技术架构与多端展示 -->
  <section id="tech" class="tech-section">
    <div class="section-header">
      <h2 class="section-title">技术架构</h2>
      <p class="section-desc">现代化全栈技术驱动</p>
    </div>
    <div class="tech-grid">
      <div v-for="tech in techStack" :key="tech.name" class="tech-item">
        <div class="tech-icon">{{ tech.icon }}</div>
        <div class="tech-info">
          <div class="tech-name">{{ tech.name }}</div>
          <div class="tech-role">{{ tech.role }}</div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  featuresVisible: boolean[]
}>()

const features = [
  {
    icon: '🧠',
    title: '智能学习',
    desc: '基于艾宾浩斯遗忘曲线的间隔重复算法，自动规划最佳复习时间，让记忆更持久。'
  },
  {
    icon: '📊',
    title: '数据驱动',
    desc: '详细的学习数据统计，清晰掌握各科目学习进度，精准定位薄弱环节。'
  },
  {
    icon: '🏆',
    title: '成就激励',
    desc: '丰富的成就系统和排行榜，用游戏化的方式保持学习动力，每天进步一点点。'
  },
  {
    icon: '📱',
    title: '多端同步',
    desc: '支持 Web、微信小程序、iOS 客户端，随时随地利用碎片时间学习。'
  }
]

const techStack = [
  { icon: '☕', name: 'Spring Boot', role: '后端框架' },
  { icon: '🟢', name: 'Vue 3', role: 'Web 前端' },
  { icon: '🍎', name: 'Swift', role: 'iOS 客户端' },
  { icon: '💬', name: '微信小程序', role: '小程序端' },
  { icon: '🗄️', name: 'MySQL 8', role: '关系数据库' },
  { icon: '⚡', name: 'Redis', role: '缓存与会话' }
]
</script>

<style scoped lang="scss">
// ========== 功能特色 ==========
.features-section {
  padding: 120px 40px;
  max-width: 1200px;
  margin: 0 auto;
}

.section-header {
  text-align: center;
  margin-bottom: 60px;
}

.section-title {
  font-size: 36px;
  font-weight: 700;
  color: #1a1a2e;
  margin: 0 0 12px;
}

.section-desc {
  font-size: 16px;
  color: #888;
  margin: 0;
}

.features-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 24px;
}

.feature-card {
  background: rgba(255, 255, 255, 0.6);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 20px;
  padding: 36px 28px;
  text-align: center;
  transition: all 0.6s cubic-bezier(0.4, 0, 0.2, 1);
  opacity: 0;
  transform: translateY(40px);

  &.visible {
    opacity: 1;
    transform: translateY(0);
  }

  &:nth-child(1) { transition-delay: 0s; }
  &:nth-child(2) { transition-delay: 0.1s; }
  &:nth-child(3) { transition-delay: 0.2s; }
  &:nth-child(4) { transition-delay: 0.3s; }

  &:hover {
    transform: translateY(-8px);
    box-shadow: 0 20px 60px rgba(102, 126, 234, 0.12);
    border-color: rgba(102, 126, 234, 0.2);
  }
}

.feature-icon {
  font-size: 48px;
  margin-bottom: 20px;
}

.feature-title {
  font-size: 20px;
  font-weight: 700;
  color: #1a1a2e;
  margin: 0 0 12px;
}

.feature-desc {
  font-size: 14px;
  color: #777;
  line-height: 1.7;
  margin: 0;
}

// ========== 技术架构 ==========
.tech-section {
  padding: 80px 40px 120px;
  max-width: 1000px;
  margin: 0 auto;
}

.tech-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
}

.tech-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px 24px;
  background: #fff;
  border-radius: 16px;
  border: 1px solid #f0f0f0;
  transition: all 0.3s;

  &:hover {
    border-color: #667eea40;
    box-shadow: 0 8px 30px rgba(102, 126, 234, 0.08);
  }
}

.tech-icon {
  font-size: 32px;
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea10, #764ba210);
  border-radius: 12px;
  flex-shrink: 0;
}

.tech-name {
  font-size: 15px;
  font-weight: 600;
  color: #1a1a2e;
}

.tech-role {
  font-size: 13px;
  color: #999;
  margin-top: 2px;
}

// ========== 响应式 ==========
@media (max-width: 1024px) {
  .features-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .tech-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .features-grid {
    grid-template-columns: 1fr;
  }

  .tech-grid {
    grid-template-columns: 1fr;
  }
}
</style>
