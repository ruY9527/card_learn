package com.card.learn.module.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.community.model.vo.ReplyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 评论回复Mapper接口
 */
@Mapper
public interface BizCardReplyMapper extends BaseMapper<BizCardReply> {

    /**
     * 分页查询评论的回复列表（含用户点赞状态）
     */
    Page<ReplyVO> selectRepliesByCommentId(
            Page<ReplyVO> page,
            @Param("commentId") Long commentId,
            @Param("userId") Long userId
    );

    /**
     * 原子增减喜欢数（并发安全）
     */
    int incrLikeCount(@Param("replyId") Long replyId, @Param("delta") int delta);

    /**
     * 原子增减不喜欢数（并发安全）
     */
    int incrDislikeCount(@Param("replyId") Long replyId, @Param("delta") int delta);
}
