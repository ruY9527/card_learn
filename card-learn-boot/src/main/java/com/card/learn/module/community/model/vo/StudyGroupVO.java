package com.card.learn.module.community.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class StudyGroupVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long groupId;
    private String groupName;
    private String description;
    private Long subjectId;
    private String inviteCode;
    private Long ownerId;
    private Integer maxMembers;
    private Integer memberCount;
    private Integer dailyTargetCards;
    private Integer isPublic;
    private boolean joined;
    private LocalDateTime createTime;
}
