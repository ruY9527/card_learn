package com.card.learn.module.community.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 研友自习室实时专注成员视图（v3.0）
 * <p>严格仅暴露昵称/头像/专注状态/剩余分钟数，绝不返回邮箱或手机号等隐私字段。</p>
 */
@Data
public class GroupPresenceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long groupId;

    private int focusingCount;

    private List<FocusMemberVO> members = new ArrayList<FocusMemberVO>();

    @Data
    public static class FocusMemberVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long userId;

        private String nickname;

        private String avatar;

        private Long subjectId;

        /** 专注中状态，如 FOCUSING */
        private String status;

        /** 剩余分钟数（按 plannedMinutes 与开始时间推算，最小 0） */
        private int remainingMinutes;

        /** 计划专注分钟数 */
        private int plannedMinutes;

        /** 累计收到加油次数（近 24 小时） */
        private int cheerCount;
    }
}
