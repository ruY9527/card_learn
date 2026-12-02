package com.card.learn.module.content.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.card.learn.common.model.PageQueryDTO;

/**
 * 卡片审批分页查询DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("卡片审批查询参数")
public class AuditCardQueryDTO extends PageQueryDTO {

    @ApiModelProperty("审批状态：0待审批 1通过 2拒绝")
    private String auditStatus;
}
