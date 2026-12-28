package com.card.learn.module.learning.model.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人卡组文本一键入库结果 VO（v5.1）
 */
@Data
@ApiModel("卡组文本一键入库结果")
public class DeckImportTextResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("实际识别到的格式")
    private String detectedFormat;

    @ApiModelProperty("成功创建并加入卡组的卡片数")
    private Integer createdCount;

    @ApiModelProperty("因重复或空内容跳过的卡片数")
    private Integer skippedCount;

    @ApiModelProperty("导入后卡组总卡片数")
    private Integer totalInDeck;

    @ApiModelProperty("是否触发了单卡组 500 张上限截断")
    private Boolean truncated;

    @ApiModelProperty("解析或校验告警信息")
    private List<String> errors = new ArrayList<String>();
}
