package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.mapper.BizUserNotificationMapper;
import com.card.learn.module.learning.model.entity.BizUserNotification;
import com.card.learn.module.learning.model.vo.NotificationVO;
import com.card.learn.module.learning.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;

/**
 * 站内通知服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final int DEFAULT_PAGE_NUM = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int READ_FLAG = 1;

    private final BizUserNotificationMapper notificationMapper;

    @Override
    public Integer getUnreadCount(Long userId) {
        Integer count = notificationMapper.selectUnreadCount(userId);
        return count == null ? Integer.valueOf(0) : count;
    }

    @Override
    public Page<NotificationVO> pageNotifications(Long userId, Integer pageNum, Integer pageSize) {
        int num = pageNum == null || pageNum.intValue() < 1 ? DEFAULT_PAGE_NUM : pageNum.intValue();
        int size = pageSize == null || pageSize.intValue() < 1
                ? DEFAULT_PAGE_SIZE : Math.min(pageSize.intValue(), MAX_PAGE_SIZE);
        Page<NotificationVO> page = new Page<>(num, size);
        Page<NotificationVO> result = notificationMapper.selectNotificationPage(page, userId);
        if (result == null) {
            Page<NotificationVO> empty = new Page<>(num, size);
            empty.setRecords(new ArrayList<NotificationVO>());
            empty.setTotal(0L);
            return empty;
        }
        if (result.getRecords() == null) {
            result.setRecords(new ArrayList<NotificationVO>());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long userId, Long notificationId) {
        BizUserNotification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new BusinessException(AppMessages.NOTIFICATION_NOT_FOUND);
        }
        if (!userId.equals(notification.getUserId())) {
            throw new BusinessException(AppMessages.NOTIFICATION_NO_PERMISSION);
        }
        if (notification.getIsRead() != null && notification.getIsRead().intValue() == READ_FLAG) {
            return;
        }
        notificationMapper.markRead(notificationId, userId, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markAllRead(Long userId) {
        return notificationMapper.markAllRead(userId, LocalDateTime.now());
    }
}
