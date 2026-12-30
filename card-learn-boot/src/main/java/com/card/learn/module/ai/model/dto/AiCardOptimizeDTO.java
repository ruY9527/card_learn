package com.card.learn.module.ai.model.dto;

import lombok.Data;

import javax.validation.constraints.Size;
import java.io.Serializable;
import java.util.List;

/**
 * AI 结合扩展资料优化卡片请求 DTO（v6.7）
 */
@Data
public class AiCardOptimizeDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 可选卡片ID（提供时自动加载原卡片正反面及已挂载扩展资料） */
    private Long cardId;

    /** 正面内容（可覆盖数据库中的原正面，或用于新建卡优化） */
    @Size(max = 4000, message = "正面内容不能超过 4000 字")
    private String frontContent;

    /** 反面内容（可覆盖数据库中的原反面） */
    @Size(max = 8000, message = "反面内容不能超过 8000 字")
    private String backContent;

    /** 指定参与优化的已挂载资料ID列表（留空且传了 cardId 时默认使用该卡全部可见资料） */
    private List<Long> resourceIds;

    /** 临时补充参考的文章/视频 URL 列表（最多 5 条） */
    private List<String> extraUrls;

    /** 可选优化偏好提示，如“补充易错点与生活类比”“精简为高密度考点” */
    @Size(max = 300, message = "优化偏好不能超过 300 字")
    private String focusHint;
}
