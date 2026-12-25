<template>
  <div class="portal">
    <!-- 导航栏 -->
    <nav class="navbar" :class="{ scrolled }">
      <div class="nav-inner">
        <div class="nav-brand">
          <span class="brand-icon">📚</span>
          <span class="brand-text">Card Learn</span>
        </div>
        <div class="nav-links">
          <a href="#features">功能特色</a>
          <a href="#tech">技术架构</a>
          <a href="https://github.com" target="_blank">GitHub</a>
        </div>
        <div class="nav-actions">
          <el-button text class="nav-btn" @click="$router.push('/login')">登录</el-button>
          <el-button type="primary" class="nav-cta" @click="$router.push('/login?tab=register')">免费注册</el-button>
        </div>
      </div>
    </nav>

    <PortalHeroSection :animated-stats="animatedStats" @explore="scrollToFeatures" />
    <PortalFeatureGrid :features-visible="featuresVisible" />

    <!-- 页脚 -->
    <footer class="footer">
      <div class="footer-inner">
        <div class="footer-brand">
          <span class="brand-icon">📚</span>
          <span class="brand-text">Card Learn</span>
        </div>
        <div class="footer-links">
          <a href="https://github.com" target="_blank">GitHub</a>
          <span class="footer-sep">|</span>
          <span>MIT License</span>
        </div>
        <div class="footer-copy">&copy; 2026 Card Learn. Built for Graduate Exam Preparation.</div>
      </div>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import PortalHeroSection from './components/PortalHeroSection.vue'
import PortalFeatureGrid from './components/PortalFeatureGrid.vue'

const scrolled = ref(false)
const animatedStats = reactive<Record<string, number>>({})
const featuresVisible = ref([false, false, false, false])
const statsAnimated = ref(false)

const stats = [
  { key: 'cards', value: 500 },
  { key: 'subjects', value: 4 },
  { key: 'reviews', value: 10000 }
]

const handleScroll = () => {
  scrolled.value = window.scrollY > 50

  // 功能卡片滚动渐入
  const featureCards = document.querySelectorAll('.feature-card')
  featureCards.forEach((card, index) => {
    const rect = card.getBoundingClientRect()
    if (rect.top < window.innerHeight * 0.85) {
      featuresVisible.value[index] = true
    }
  })
}

const scrollToFeatures = () => {
  document.getElementById('features')?.scrollIntoView({ behavior: 'smooth' })
}

// 数字递增动画
const animateNumber = (key: string, target: number) => {
  const duration = 2000
  const startTime = Date.now()
  const step = () => {
    const elapsed = Date.now() - startTime
    const progress = Math.min(elapsed / duration, 1)
    // easeOutQuart
    const eased = 1 - Math.pow(1 - progress, 4)
    animatedStats[key] = Math.round(eased * target)
    if (progress < 1) {
      requestAnimationFrame(step)
    }
  }
  requestAnimationFrame(step)
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll)
  handleScroll()

  // Intersection Observer 触发数字动画
  const statsSection = document.querySelector('.stats-section')
  if (statsSection) {
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting && !statsAnimated.value) {
          statsAnimated.value = true
          stats.forEach((s) => animateNumber(s.key, s.value))
        }
      },
      { threshold: 0.3 }
    )
    observer.observe(statsSection)
  }
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})
</script>

<style scoped lang="scss">
.portal {
  min-height: 100vh;
  overflow-x: hidden;
}

// ========== 导航栏 ==========
.navbar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 100;
  padding: 0 40px;
  height: 64px;
  display: flex;
  align-items: center;
  transition: all 0.3s ease;

  &.scrolled {
    background: rgba(255, 255, 255, 0.72);
    backdrop-filter: blur(20px);
    border-bottom: 1px solid rgba(255, 255, 255, 0.2);
    box-shadow: 0 4px 30px rgba(0, 0, 0, 0.06);
  }
}

.nav-inner {
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.nav-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 20px;
  font-weight: 700;
  color: #fff;

  .scrolled & {
    color: #1a1a2e;
  }

  .brand-icon {
    font-size: 24px;
  }
}

.nav-links {
  display: flex;
  gap: 32px;

  a {
    color: rgba(255, 255, 255, 0.8);
    text-decoration: none;
    font-size: 14px;
    font-weight: 500;
    transition: color 0.3s;

    &:hover {
      color: #fff;
    }

    .scrolled & {
      color: #555;
      &:hover {
        color: #667eea;
      }
    }
  }
}

.nav-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nav-btn {
  color: rgba(255, 255, 255, 0.9) !important;
  font-weight: 500;

  .scrolled & {
    color: #555 !important;
  }
}

.nav-cta {
  border-radius: 20px;
  padding: 8px 24px;
  background: rgba(255, 255, 255, 0.2) !important;
  border: 1px solid rgba(255, 255, 255, 0.3) !important;
  color: #fff !important;
  font-weight: 500;
  backdrop-filter: blur(10px);

  .scrolled & {
    background: linear-gradient(135deg, #667eea, #764ba2) !important;
    border: none !important;
  }
}

// ========== 页脚 ==========
.footer {
  padding: 48px 40px;
  background: #1a1a2e;
  color: rgba(255, 255, 255, 0.6);
}

.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
  text-align: center;
}

.footer-brand {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  font-size: 20px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 16px;

  .brand-icon {
    font-size: 24px;
  }
}

.footer-links {
  margin-bottom: 12px;

  a {
    color: rgba(255, 255, 255, 0.7);
    text-decoration: none;
    transition: color 0.3s;

    &:hover {
      color: #667eea;
    }
  }

  .footer-sep {
    margin: 0 12px;
    opacity: 0.3;
  }
}

.footer-copy {
  font-size: 13px;
  opacity: 0.5;
}

// ========== 响应式 ==========
@media (max-width: 640px) {
  .navbar {
    padding: 0 16px;
  }

  .nav-links {
    display: none;
  }
}
</style>
