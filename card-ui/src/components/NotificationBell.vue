<template>
  <el-popover
    v-model:visible="visible"
    placement="bottom-end"
    :width="360"
    trigger="click"
    popper-class="notification-popover"
    @show="loadList"
  >
    <template #reference>
      <button class="notify-bell" type="button" aria-label="通知中心">
        <el-badge :value="unreadCount" :hidden="unreadCount <= 0" :max="99">
          <el-icon :size="19"><Bell /></el-icon>
        </el-badge>
      </button>
    </template>

    <div class="notify-panel">
      <div class="notify-head">
        <span class="notify-title">通知中心</span>
        <el-button
          link
          type="primary"
          size="small"
          :disabled="unreadCount <= 0"
          @click="handleReadAll"
        >
          全部已读
        </el-button>
      </div>

      <div v-if="loading" class="notify-empty">加载中...</div>
      <div v-else-if="notifications.length === 0" class="notify-empty">暂无通知</div>
      <div v-else class="notify-list">
        <div
          v-for="item in notifications"
          :key="item.id"
          class="notify-item"
          :class="{ unread: item.isRead === 0 }"
          @click="handleRead(item)"
        >
          <div class="notify-item-title">
            <span v-if="item.isRead === 0" class="notify-dot"></span>
            <span class="notify-item-text">{{ item.title }}</span>
          </div>
          <div class="notify-item-content">{{ item.content }}</div>
          <div class="notify-item-time">{{ item.createTime }}</div>
        </div>
      </div>
    </div>
  </el-popover>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Bell } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  getUnreadNotificationCount,
  getNotificationList,
  markNotificationRead,
  markAllNotificationsRead
} from '@/api/learn'
import type { NotificationVO } from '@/api/learn'

const visible = ref(false)
const loading = ref(false)
const unreadCount = ref(0)
const notifications = ref<NotificationVO[]>([])

const fetchUnreadCount = async () => {
  try {
    const res = await getUnreadNotificationCount()
    unreadCount.value = Number(res.data || 0)
  } catch {
    unreadCount.value = 0
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const res = await getNotificationList(1, 20)
    notifications.value = res.data?.records || []
    await fetchUnreadCount()
  } catch {
    notifications.value = []
  } finally {
    loading.value = false
  }
}

const handleRead = async (item: NotificationVO) => {
  if (item.isRead === 0) {
    try {
      await markNotificationRead(item.id)
      item.isRead = 1
      if (unreadCount.value > 0) {
        unreadCount.value--
      }
    } catch {
      // 错误已由拦截器提示
    }
  }
}

const handleReadAll = async () => {
  try {
    await markAllNotificationsRead()
    notifications.value.forEach((item) => {
      item.isRead = 1
    })
    unreadCount.value = 0
    ElMessage.success('已全部标记为已读')
  } catch {
    // 错误已由拦截器提示
  }
}

onMounted(() => {
  fetchUnreadCount()
})
</script>

<style scoped>
.notify-bell {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1px solid #e8ebf5;
  background: #fff;
  color: #525866;
  cursor: pointer;
  transition: all 0.2s ease;
}

.notify-bell:hover {
  color: #4f63f0;
  border-color: #c7cffb;
  background: #f4f6ff;
}

.notify-panel {
  padding: 2px 2px 4px;
}

.notify-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid #f0f2f7;
}

.notify-title {
  font-size: 14px;
  font-weight: 600;
  color: #1a1d26;
}

.notify-empty {
  padding: 28px 0;
  text-align: center;
  font-size: 13px;
  color: #909399;
}

.notify-list {
  max-height: 360px;
  overflow-y: auto;
}

.notify-item {
  padding: 12px 8px;
  border-bottom: 1px solid #f5f6fa;
  cursor: pointer;
  border-radius: 8px;
  transition: background-color 0.2s ease;
}

.notify-item:hover {
  background: #f7f8fd;
}

.notify-item:last-child {
  border-bottom: none;
}

.notify-item.unread {
  background: #f5f7ff;
}

.notify-item-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #1a1d26;
}

.notify-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f56c6c;
  flex-shrink: 0;
}

.notify-item-text {
  word-break: break-word;
}

.notify-item-content {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: #606266;
  word-break: break-word;
}

.notify-item-time {
  margin-top: 6px;
  font-size: 11px;
  color: #a0a4b0;
}
</style>
