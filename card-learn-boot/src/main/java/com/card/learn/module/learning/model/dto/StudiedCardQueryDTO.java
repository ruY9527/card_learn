package com.card.learn.module.learning.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.card.learn.common.model.PageQueryDTO;

/**
 * 已学卡片查询DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("已学卡片查询参数")
public class StudiedCardQueryDTO extends PageQueryDTO {

    @ApiModelProperty("用户ID")
    private String userId;

    @ApiModelProperty("卡片内容关键词")
    private String keyword;
}
