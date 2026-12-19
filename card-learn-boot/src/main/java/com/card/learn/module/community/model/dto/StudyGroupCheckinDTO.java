package com.card.learn.module.community.model.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class StudyGroupCheckinDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Integer studiedCards;
    private String note;
}
