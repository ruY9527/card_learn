package com.card.learn.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.entity.BizCardComment;
import com.card.learn.vo.CommentVO;
import com.card.learn.vo.NoteVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 闪卡评论Mapper接口
 */
@Mapper
public interface BizCardCommentMapper extends BaseMapper<BizCardComment> {

    /**
     * 分页查询评论列表（关联卡片信息）
     */
    Page<CommentVO> selectCommentsWithCardInfo(
            Page<CommentVO> page,
            @Param("cardId") Long cardId,
            @Param("commentType") String commentType,
            @Param("status") String status,
            @Param("userId") Long userId
    );

    /**
     * 获取卡片评论统计
     */
    CommentStats selectCommentStats(@Param("cardId") Long cardId);

    /**
     * 分页查询用户的笔记列表
     */
    Page<NoteVO> selectMyNotes(
            Page<NoteVO> page,
            @Param("userId") Long userId,
            @Param("username") String username,
            @Param("subjectId") Long subjectId,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("cardId") Long cardId,
            @Param("keyword") String keyword
    );

    /** 原子增减回复数（并发安全） */
    @Update("UPDATE biz_card_comment SET reply_count = reply_count + #{delta} WHERE comment_id = #{commentId} AND reply_count + #{delta} >= 0")
    int incrReplyCount(@Param("commentId") Long commentId, @Param("delta") int delta);

    /** 原子增减喜欢数 */
    @Update("UPDATE biz_card_comment SET like_count = like_count + #{delta} WHERE comment_id = #{commentId} AND like_count + #{delta} >= 0")
    int incrLikeCount(@Param("commentId") Long commentId, @Param("delta") int delta);

    /** 原子增减不喜欢数 */
    @Update("UPDATE biz_card_comment SET dislike_count = dislike_count + #{delta} WHERE comment_id = #{commentId} AND dislike_count + #{delta} >= 0")
    int incrDislikeCount(@Param("commentId") Long commentId, @Param("delta") int delta);
}
