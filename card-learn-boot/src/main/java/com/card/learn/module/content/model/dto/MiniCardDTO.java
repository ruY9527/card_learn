package com.card.learn.module.content.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序卡片DTO
 */
@Data
public class MiniCardDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private String subjectName;
    private Long chapterId;
    private String cardType;
    private Integer clozeCount;
    private String frontContent;
    private String backContent;
    private Integer difficultyLevel;
    private List<String> tags;
    private Integer status; // 学习状态：0未学/1模糊/2掌握
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 学习/更新时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastStudyTime; // 上次设置当前状态的时间

}