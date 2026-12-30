package com.card.learn.module.learning.audio;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.model.vo.AudioPlaylistItemVO;
import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 通勤听背播放队列服务（v2.2 / v6.8 支持管理后台策略配置）
 */
@Service
@RequiredArgsConstructor
public class AudioPlaylistService {

    private final IBizCardService cardService;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    public List<AudioPlaylistItemVO> buildPlaylist(Long subjectId, Long chapterId, Integer limit) {
        LearnPlatformConfigDTO.AudioRule rule = (platformConfigService != null && platformConfigService.getConfig() != null)
                ? platformConfigService.getConfig().getAudio() : null;
        int defaultMax = rule != null ? rule.getDefaultLimit() : 20;
        String strategy = rule != null && rule.getSortStrategy() != null ? rule.getSortStrategy() : "DIFFICULTY_DESC";
        int max = limit == null ? defaultMax : Math.max(1, Math.min(100, limit));
        LambdaQueryWrapper<BizCard> qw = new LambdaQueryWrapper<BizCard>()
                .eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode());
        if (subjectId != null) {
            qw.eq(BizCard::getSubjectId, subjectId);
        }
        if (chapterId != null) {
            qw.eq(BizCard::getChapterId, chapterId);
        }
        if ("LATEST_DESC".equalsIgnoreCase(strategy)) {
            qw.orderByDesc(BizCard::getCreateTime);
        } else {
            qw.orderByDesc(BizCard::getDifficultyLevel);
        }
        qw.last("LIMIT " + max);

        List<BizCard> cards = cardService.list(qw);
        if ("RANDOM".equalsIgnoreCase(strategy) && cards.size() > 1) {
            Collections.shuffle(cards);
        }
        List<AudioPlaylistItemVO> playlist = new ArrayList<AudioPlaylistItemVO>(cards.size());
        for (BizCard c : cards) {
            String front = TtsTextSanitizer.toSpeechText(c.getFrontContent());
            String back = TtsTextSanitizer.toSpeechText(c.getBackContent());
            if (front.isEmpty()) {
                continue;
            }
            AudioPlaylistItemVO item = new AudioPlaylistItemVO();
            item.setCardId(c.getCardId());
            item.setSubjectId(c.getSubjectId());
            item.setChapterId(c.getChapterId());
            item.setFrontSpeech(front);
            item.setBackSpeech(back);
            int pause = rule != null && rule.getDefaultPauseSeconds() > 0
                    ? rule.getDefaultPauseSeconds()
                    : TtsTextSanitizer.suggestPauseSeconds(front);
            item.setPauseSeconds(pause);
            playlist.add(item);
        }
        return playlist;
    }
}
