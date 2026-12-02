package com.card.learn.module.community.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 评论提交 DTO：仅暴露客户端可写字段，防止 Mass Assignment
 * （userId / status / likeCount / isNote 等由服务端决定）
 */
@Data
@ApiModel("评论提交参数")
public class CommentSubmitDTO {

    @NotNull(message = "卡片ID不能为空")
    @ApiModelProperty("卡片ID")
    private Long cardId;

    @NotBlank(message = "评论内容不能为空")
    @ApiModelProperty("评论内容")
    private String content;

    @ApiModelProperty("评分")
    private Integer rating;

    @ApiModelProperty("评论类型：QUALITY/POOR/NEUTRAL")
    private String commentType;

    @ApiModelProperty("是否作为笔记（1是，0否）")
    private Integer isNote;
}
