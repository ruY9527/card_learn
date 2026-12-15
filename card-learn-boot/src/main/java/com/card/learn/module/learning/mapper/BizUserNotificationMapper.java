package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.entity.BizUserNotification;
import com.card.learn.module.learning.model.vo.NotificationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 站内通知 Mapper
 */
@Mapper
public interface BizUserNotificationMapper extends BaseMapper<BizUserNotification> {

    /**
     * 当前用户未读通知数
     */
    Integer selectUnreadCount(@Param("userId") Long userId);

    /**
     * 分页查询当前用户通知列表
     */
    Page<NotificationVO> selectNotificationPage(Page<NotificationVO> page, @Param("userId") Long userId);

    /**
     * 标记单条通知已读（校验归属用户）
     */
    int markRead(@Param("id") Long id, @Param("userId") Long userId, @Param("readTime") LocalDateTime readTime);

    /**
     * 标记当前用户全部通知已读
     */
    int markAllRead(@Param("userId") Long userId, @Param("readTime") LocalDateTime readTime);
}
