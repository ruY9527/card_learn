package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.learning.audio.AudioPlaylistService;
import com.card.learn.module.learning.model.vo.AudioPlaylistItemVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 通勤听背播放队列控制器（v2.2）
 */
@RestController
@RequestMapping("/learning")
@Api(tags = "语音听背")
@RequiredArgsConstructor
public class AudioPlaylistController {

    private final AudioPlaylistService audioPlaylistService;

    @GetMapping("/audio-playlist")
    @ApiOperation("获取适合 TTS 朗读的听背播放队列")
    public Result<List<AudioPlaylistItemVO>> getPlaylist(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "chapterId", required = false) Long chapterId,
            @RequestParam(value = "limit", defaultValue = "20") Integer limit) {
        return Result.success(audioPlaylistService.buildPlaylist(subjectId, chapterId, limit));
    }
}
