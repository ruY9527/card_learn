package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.vo.NotificationVO;
import com.card.learn.module.learning.service.NotificationService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知中心 Controller
 */
@RestController
@RequestMapping("/notification")
@Api(tags = "站内通知")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    private final SecurityUtils securityUtils;

    @GetMapping("/unread-count")
    @ApiOperation("获取当前用户未读通知数")
    public Result<Integer> getUnreadCount() {
        return Result.success(notificationService.getUnreadCount(requireUserId()));
    }

    @GetMapping("/list")
    @ApiOperation("分页查询当前用户通知列表")
    public Result<Page<NotificationVO>> list(@RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(notificationService.pageNotifications(requireUserId(), pageNum, pageSize));
    }

    @PutMapping("/{id}/read")
    @ApiOperation("标记单条通知已读")
    public Result<Void> markRead(@PathVariable("id") Long id) {
        notificationService.markRead(requireUserId(), id);
        return Result.success();
    }

    @PutMapping("/read-all")
    @ApiOperation("全部标记已读")
    public Result<Integer> markAllRead() {
        return Result.success(notificationService.markAllRead(requireUserId()));
    }

    private Long requireUserId() {
        Long userId = securityUtils.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException(AppMessages.PLEASE_LOGIN_FIRST);
        }
        return userId;
    }
}
