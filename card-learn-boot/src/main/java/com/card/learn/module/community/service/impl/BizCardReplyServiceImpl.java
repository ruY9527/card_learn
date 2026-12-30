package com.card.learn.module.community.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.CommentStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.community.converter.CommunityConverter;
import com.card.learn.module.community.mapper.BizCardCommentMapper;
import com.card.learn.module.community.mapper.BizCardReplyMapper;
import com.card.learn.module.community.model.entity.BizCardComment;
import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.community.model.vo.ReplyVO;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.module.community.service.IBizCardReplyService;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
        BizCardComment comment = commentService.getById(reply.getCommentId());
        if (comment == null) {
            throw new BusinessException(AppMessages.COMMENT_NOT_FOUND);
        }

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
        if ("1".equals(reply.getStatus())) {
            return;
        }
        Long commentId = reply.getCommentId();
        LambdaUpdateWrapper<BizCardReply> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(BizCardReply::getReplyId, replyId)
                .eq(BizCardReply::getStatus, "0")
                .set(BizCardReply::getStatus, "1")
                .set(BizCardReply::getUpdateBy, userId);
        if (!update(null, updateWrapper)) {
            return;
        }
        commentMapper.incrReplyCount(commentId, -1);
    }

    @Override
    public List<ReplyVO> getChildrenReplies(Long parentReplyId, Long userId) {
        LambdaQueryWrapper<BizCardReply> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizCardReply::getParentReplyId, parentReplyId)
               .eq(BizCardReply::getStatus, "0")
               .orderByAsc(BizCardReply::getCreateTime);
        List<BizCardReply> replies = list(wrapper);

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

        return replies.stream().map(r -> {
            String resolvedNickname = r.getUserNickname() != null
                    ? r.getUserNickname()
                    : nicknameMap.getOrDefault(r.getUserId(), AppMessages.ANONYMOUS_USER);
            return CommunityConverter.INSTANCE.toReplyVO(r, resolvedNickname);
        }).collect(Collectors.toList());
    }
}
