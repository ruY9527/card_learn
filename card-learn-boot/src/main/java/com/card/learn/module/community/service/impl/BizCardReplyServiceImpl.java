package com.card.learn.module.community.service.impl;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.community.model.entity.BizCardComment;
import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.community.mapper.BizCardCommentMapper;
import com.card.learn.module.community.mapper.BizCardReplyMapper;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.module.community.service.IBizCardReplyService;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.module.community.model.vo.ReplyVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.card.learn.common.constant.CommentStatus;

/**
 * 评论回复Service实现
 */
@Service
@RequiredArgsConstructor
public class BizCardReplyServiceImpl extends ServiceImpl<BizCardReplyMapper, BizCardReply> implements IBizCardReplyService {

    private final BizCardReplyMapper replyMapper;

    private final BizCardCommentMapper commentMapper;

    private final IBizCardCommentService commentService;

    private final ISysUserService userService;

    @Override
    public Page<ReplyVO> pageReplies(Long commentId, Long userId, Integer pageNum, Integer pageSize) {
        Page<ReplyVO> page = new Page<>(pageNum, pageSize);
        return replyMapper.selectRepliesByCommentId(page, commentId, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizCardReply submitReply(BizCardReply reply) {
        // 从父评论获取card_id
        BizCardComment comment = commentService.getById(reply.getCommentId());
        if (comment == null) {
            throw new BusinessException(AppMessages.COMMENT_NOT_FOUND);
        }

        // 设置用户昵称
        if (reply.getUserNickname() == null || reply.getUserNickname().isEmpty()) {
            SysUser user = userService.getById(reply.getUserId());
            if (user != null) {
                reply.setUserNickname(user.getNickname() != null ? user.getNickname() : user.getUsername());
            }
        }

        reply.setCardId(comment.getCardId());
        reply.setStatus(CommentStatus.PENDING.getCode());
        reply.setLikeCount(0);
        reply.setDislikeCount(0);
        reply.setCreateBy(reply.getUserId());
        reply.setUpdateBy(reply.getUserId());
        save(reply);

        // 原子自增评论回复数（避免并发丢失更新）
        commentMapper.incrReplyCount(comment.getCommentId(), 1);

        return reply;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteReply(Long replyId, Long userId) {
        BizCardReply reply = getById(replyId);
        if (reply == null || !reply.getUserId().equals(userId)) {
            return;
        }
        // 幂等：已删除的回复不再重复扣减计数
        if ("1".equals(reply.getStatus())) {
            return;
        }
        // 条件更新，仅正常状态可置为删除，防止并发重复扣减
        Long commentId = reply.getCommentId();
        LambdaUpdateWrapper<BizCardReply> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(BizCardReply::getReplyId, replyId)
                .eq(BizCardReply::getStatus, "0")
                .set(BizCardReply::getStatus, "1")
                .set(BizCardReply::getUpdateBy, userId);
        if (!update(null, updateWrapper)) {
            return;
        }

        // 原子自减评论回复数
        commentMapper.incrReplyCount(commentId, -1);
    }

    @Override
    public List<ReplyVO> getChildrenReplies(Long parentReplyId, Long userId) {
        // 查询子回复
        LambdaQueryWrapper<BizCardReply> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizCardReply::getParentReplyId, parentReplyId)
               .eq(BizCardReply::getStatus, "0")
               .orderByAsc(BizCardReply::getCreateTime);
        List<BizCardReply> replies = list(wrapper);

        // 批量查询用户昵称
        List<Long> userIds = replies.stream()
                .map(BizCardReply::getUserId)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, String> nicknameMap = userIds.stream()
                .collect(Collectors.toMap(
                        uid -> uid,
                        uid -> {
                            SysUser user = userService.getById(uid);
                            if (user != null) {
                                return user.getNickname() != null ? user.getNickname() : user.getUsername();
                            }
                            return AppMessages.ANONYMOUS_USER;
                        }
                ));

        // 转换为VO
        return replies.stream().map(r -> {
            ReplyVO vo = new ReplyVO();
            vo.setReplyId(r.getReplyId());
            vo.setCommentId(r.getCommentId());
            vo.setUserId(r.getUserId());
            vo.setUserNickname(r.getUserNickname() != null ? r.getUserNickname() : nicknameMap.getOrDefault(r.getUserId(), AppMessages.ANONYMOUS_USER));
            vo.setContent(r.getContent());
            vo.setLikeCount(r.getLikeCount());
            vo.setDislikeCount(r.getDislikeCount());
            vo.setParentReplyId(r.getParentReplyId());
            vo.setCreateTime(r.getCreateTime());
            vo.setHasMoreChildren(false);
            return vo;
        }).collect(Collectors.toList());
    }
}
