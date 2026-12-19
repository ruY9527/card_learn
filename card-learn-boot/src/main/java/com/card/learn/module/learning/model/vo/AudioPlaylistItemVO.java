package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 语音听背播放项 VO（v2.2）
 */
@Data
public class AudioPlaylistItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long cardId;
    private Long subjectId;
    private Long chapterId;
    private String frontSpeech;
    private String backSpeech;
    private int pauseSeconds;
}
