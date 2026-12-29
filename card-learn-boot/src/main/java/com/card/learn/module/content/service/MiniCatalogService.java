package com.card.learn.module.content.service;

import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.content.model.dto.MiniCardQueryDTO;
import com.card.learn.module.content.model.dto.MiniMajorDTO;
import com.card.learn.module.content.model.dto.MiniSubjectDTO;
import com.card.learn.module.content.model.vo.LearningStageVO;
import com.card.learn.module.system.model.dto.SprintConfigDTO;
import com.card.learn.common.model.PageResultVO;

import java.util.List;

/**
 * 小程序目录服务（专业、科目、卡片浏览）
 */
public interface MiniCatalogService {

    /**
     * 获取全学段列表（v6.0）
     */
    List<LearningStageVO> listStages();

    /**
     * 获取专业/学习方向列表（不传 stageCode 时返回全部，兼容旧端）
     */
    List<MiniMajorDTO> listMajors();

    /**
     * 按学段筛选专业/学习方向列表（v6.0）
     */
    List<MiniMajorDTO> listMajors(String stageCode);

    /**
     * 获取科目列表
     *
     * @param majorId 专业ID，可为空
     */
    List<MiniSubjectDTO> listSubjects(Long majorId);

    /**
     * 分页获取卡片列表
     */
    PageResultVO<MiniCardDTO> pageCards(MiniCardQueryDTO queryDTO);

    /**
     * 获取卡片详情
     */
    MiniCardDTO getCardDetail(Long cardId);

    /**
     * 获取今日推荐卡片（每个科目随机 2 条）
     *
     * @param majorId 专业ID，可为空
     */
    List<MiniCardDTO> listRecommendCards(Long majorId);

    /**
     * 获取冲刺配置
     */
    SprintConfigDTO getSprintConfig();
}
