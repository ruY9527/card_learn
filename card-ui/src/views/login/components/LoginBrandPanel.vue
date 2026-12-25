<template>
  <div class="brand-side">
    <div class="brand-content">
      <div class="brand-icon">
        <span>📚</span>
      </div>
      <h1 class="brand-title">考研知识点学习卡片</h1>
      <p class="brand-subtitle">高效记忆 · 科学复习 · 轻松备考</p>
      <div class="brand-features">
        <div class="feature-item">
          <span class="feature-icon">🎯</span>
          <span>智能间隔重复算法</span>
        </div>
        <div class="feature-item">
          <span class="feature-icon">📊</span>
          <span>学习数据可视化</span>
        </div>
        <div class="feature-item">
          <span class="feature-icon">🏆</span>
          <span>成就激励系统</span>
        </div>
      </div>
    </div>
    <div class="brand-bg-decor"></div>
  </div>
</template>

<script setup lang="ts">
// 左侧品牌展示面板
</script>

<style scoped lang="scss">
.brand-side {
  flex: 1;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  padding: 60px;

  .brand-content {
    position: relative;
    z-index: 2;
    color: #fff;
    max-width: 420px;
  }

  .brand-icon {
    font-size: 64px;
    margin-bottom: 24px;
    filter: drop-shadow(0 4px 12px rgba(0, 0, 0, 0.2));
  }

  .brand-title {
    font-size: 36px;
    font-weight: 700;
    margin: 0 0 12px;
    line-height: 1.3;
    letter-spacing: 2px;
  }

  .brand-subtitle {
    font-size: 16px;
    opacity: 0.85;
    margin: 0 0 40px;
    letter-spacing: 4px;
  }

  .brand-features {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }

  .feature-item {
    display: flex;
    align-items: center;
    gap: 12px;
    font-size: 15px;
    opacity: 0.9;
    background: rgba(255, 255, 255, 0.12);
    padding: 12px 20px;
    border-radius: 12px;
    backdrop-filter: blur(8px);
    transition: background 0.3s;

    &:hover {
      background: rgba(255, 255, 255, 0.2);
    }

    .feature-icon {
      font-size: 20px;
    }
  }

  .brand-bg-decor {
    position: absolute;
    top: -20%;
    right: -10%;
    width: 500px;
    height: 500px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.06);
    z-index: 1;
  }
}

@media (max-width: 900px) {
  .brand-side {
    display: none;
  }
}
</style>
