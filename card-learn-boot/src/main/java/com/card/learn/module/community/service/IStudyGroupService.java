package com.card.learn.module.community.service;

import com.card.learn.module.community.model.dto.StudyGroupCheckinDTO;
import com.card.learn.module.community.model.dto.StudyGroupCreateDTO;
import com.card.learn.module.community.model.vo.GroupRankingVO;
import com.card.learn.module.community.model.vo.StudyGroupVO;

import java.util.List;
import java.util.Map;

/**
 * 研友小组 / 自习室服务（v2.1）
 */
public interface IStudyGroupService {

    List<StudyGroupVO> listGroups(Long userId, Long subjectId, boolean mineOnly);

    StudyGroupVO createGroup(Long userId, StudyGroupCreateDTO dto);

    StudyGroupVO joinGroup(Long userId, Long groupId, String inviteCode);

    void leaveGroup(Long userId, Long groupId);

    Map<String, Object> checkin(Long userId, Long groupId, StudyGroupCheckinDTO dto);

    GroupRankingVO getWeeklyRanking(Long userId, Long groupId);
}
