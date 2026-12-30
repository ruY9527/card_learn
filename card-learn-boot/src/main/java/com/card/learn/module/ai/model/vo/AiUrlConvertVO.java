package com.card.learn.module.ai.model.vo;

import com.card.learn.module.ai.model.dto.AiCardDTO;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * URL 智能抽卡响应 VO（v6.7）
 */
@Data
public class AiUrlConvertVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 自动提取的溯源资料对象（批量保存时自动挂载至卡片） */
    private CardResourceDTO sourceResource;

    /** 抓取状态：OK / DEGRADED / BROKEN */
    private String fetchStatus;

    private String fetchMessage;

    /** 抽取并质检后的候选卡片列表 */
    private List<AiCardDTO> cards = new ArrayList<AiCardDTO>();
}
