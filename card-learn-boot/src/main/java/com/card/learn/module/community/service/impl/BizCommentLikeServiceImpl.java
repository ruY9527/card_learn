package com.card.learn.module.community.service.impl;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.community.model.entity.BizCardComment;
import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.community.model.entity.BizCommentLike;
import com.card.learn.module.community.mapper.BizCardCommentMapper;
import com.card.learn.module.community.mapper.BizCardReplyMapper;
import com.card.learn.module.community.mapper.BizCommentLikeMapper;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.card.learn.module.community.service.IBizCardReplyService;
import com.card.learn.module.community.service.IBizCommentLikeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 点赞Service实现
 */
@Service
@RequiredArgsConstructor
public class BizCommentLikeServiceImpl extends ServiceImpl<BizCommentLikeMapper, BizCommentLike> implements IBizCommentLikeService {

    private final BizCommentLikeMapper likeMapper;

    private final BizCardCommentMapper commentMapper;

    private final BizCardReplyMapper replyMapper;

    private final IBizCardCommentService commentService;

    private final IBizCardReplyService replyService;

    /** likeType 只能是 1(喜欢)/2(不喜欢) */
    private boolean isValidLikeType(Integer likeType) {
        return likeType != null && (likeType == 1 || likeType == 2);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleCommentLike(Long commentId, Long userId, Integer likeType) {
        if (!isValidLikeType(likeType)) {
            return 0;
        }
        LambdaQueryWrapper<BizCommentLike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizCommentLike::getCommentId, commentId)
               .eq(BizCommentLike::getUserId, userId);
        BizCommentLike existing = getOne(wrapper);

        BizCardComment comment = commentService.getById(commentId);
        if (comment == null) {
            throw new BusinessException(AppMessages.COMMENT_NOT_FOUND);
        }

        if (existing == null) {
            // 无记录 -> 新增，原子增加计数
            BizCommentLike like = new BizCommentLike();
            like.setCommentId(commentId);
            like.setUserId(userId);
            like.setLikeType(likeType);
            like.setCreateBy(userId);
            like.setUpdateBy(userId);
            save(like);

            if (likeType == 1) {
                commentMapper.incrLikeCount(commentId, 1);
            } else {
                commentMapper.incrDislikeCount(commentId, 1);
            }
            return likeType;
        } else if (existing.getLikeType().equals(likeType)) {
            // 同类型 -> 取消，原子减少计数
            removeById(existing.getLikeId());

            if (likeType == 1) {
                commentMapper.incrLikeCount(commentId, -1);
            } else {
                commentMapper.incrDislikeCount(commentId, -1);
            }
            return 0;
        } else {
            // 不同类型 -> 切换：旧类型-1，新类型+1
            Integer oldType = existing.getLikeType();
            existing.setLikeType(likeType);
            existing.setUpdateBy(userId);
            updateById(existing);

            if (oldType != null && oldType == 1) {
                commentMapper.incrLikeCount(commentId, -1);
            } else if (oldType != null && oldType == 2) {
                commentMapper.incrDislikeCount(commentId, -1);
            }
            if (likeType == 1) {
                commentMapper.incrLikeCount(commentId, 1);
            } else {
                commentMapper.incrDislikeCount(commentId, 1);
            }
            return likeType;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleReplyLike(Long replyId, Long userId, Integer likeType) {
        if (!isValidLikeType(likeType)) {
            return 0;
        }
        LambdaQueryWrapper<BizCommentLike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizCommentLike::getReplyId, replyId)
               .eq(BizCommentLike::getUserId, userId);
        BizCommentLike existing = getOne(wrapper);

        BizCardReply reply = replyService.getById(replyId);
        if (reply == null) {
            throw new BusinessException(AppMessages.REPLY_NOT_FOUND);
        }

        if (existing == null) {
            // 无记录 -> 新增，原子增加计数
            BizCommentLike like = new BizCommentLike();
            like.setReplyId(replyId);
            like.setUserId(userId);
            like.setLikeType(likeType);
            like.setCreateBy(userId);
            like.setUpdateBy(userId);
            save(like);

            if (likeType == 1) {
                replyMapper.incrLikeCount(replyId, 1);
            } else {
                replyMapper.incrDislikeCount(replyId, 1);
            }
            return likeType;
        } else if (existing.getLikeType().equals(likeType)) {
            // 同类型 -> 取消，原子减少计数
            removeById(existing.getLikeId());

            if (likeType == 1) {
                replyMapper.incrLikeCount(replyId, -1);
            } else {
                replyMapper.incrDislikeCount(replyId, -1);
            }
            return 0;
        } else {
            // 不同类型 -> 切换：旧类型-1，新类型+1
            Integer oldType = existing.getLikeType();
            existing.setLikeType(likeType);
            existing.setUpdateBy(userId);
            updateById(existing);

            if (oldType != null && oldType == 1) {
                replyMapper.incrLikeCount(replyId, -1);
            } else if (oldType != null && oldType == 2) {
                replyMapper.incrDislikeCount(replyId, -1);
            }
            if (likeType == 1) {
                replyMapper.incrLikeCount(replyId, 1);
            } else {
                replyMapper.incrDislikeCount(replyId, 1);
            }
            return likeType;
        }
    }
}
