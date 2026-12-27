package com.card.learn.module.learning.audio;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.CardAuditStatus;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.model.vo.AudioPlaylistItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 通勤听背播放队列服务（v2.2）
 */
@Service
@RequiredArgsConstructor
public class AudioPlaylistService {

    private final IBizCardService cardService;

    public List<AudioPlaylistItemVO> buildPlaylist(Long subjectId, Long chapterId, Integer limit) {
        int max = limit == null ? 20 : Math.max(1, Math.min(100, limit));
        LambdaQueryWrapper<BizCard> qw = new LambdaQueryWrapper<BizCard>()
                .eq(BizCard::getAuditStatus, CardAuditStatus.APPROVED.getCode());
        if (subjectId != null) {
            qw.eq(BizCard::getSubjectId, subjectId);
        }
        if (chapterId != null) {
            qw.eq(BizCard::getChapterId, chapterId);
        }
        qw.orderByDesc(BizCard::getDifficultyLevel).last("LIMIT " + max);

        List<BizCard> cards = cardService.list(qw);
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
            item.setPauseSeconds(TtsTextSanitizer.suggestPauseSeconds(front));
            playlist.add(item);
        }
        return playlist;
    }
}
