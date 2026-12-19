package com.card.learn.module.community.model.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class StudyGroupCreateDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String groupName;
    private String description;
    private Long subjectId;
    private Integer maxMembers;
    private Integer dailyTargetCards;
    private Integer isPublic;
}
