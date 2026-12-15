package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.vo.NotificationVO;

/**
 * 站内通知服务
 */
public interface NotificationService {

    /**
     * 获取当前用户未读通知数
     */
    Integer getUnreadCount(Long userId);

    /**
     * 分页查询当前用户通知列表
     */
    Page<NotificationVO> pageNotifications(Long userId, Integer pageNum, Integer pageSize);

    /**
     * 标记单条通知已读（校验归属当前用户）
     */
    void markRead(Long userId, Long notificationId);

    /**
     * 标记当前用户全部通知已读，返回更新条数
     */
    int markAllRead(Long userId);
}
