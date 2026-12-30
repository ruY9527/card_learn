package com.card.learn.module.ai.tutor.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 私教会话设置更新请求（v7.0：支持会话中途无损切换模型、教学模式或重命名）
 */
@Data
public class TutorSessionSettingsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 切换后的模型档案ID（传 0 或 null 表示跟随系统场景默认路由） */
    private Long profileId;

    /** 教学模式：SOCRATIC / QA / EXAMPLE */
    private String mode;

    /** 可选更新会话标题 */
    private String title;
}
