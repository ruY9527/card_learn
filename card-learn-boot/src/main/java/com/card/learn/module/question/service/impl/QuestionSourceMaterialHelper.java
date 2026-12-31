package com.card.learn.module.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.service.IBizSubjectService;
import com.card.learn.module.question.converter.QuestionConverter;
import com.card.learn.module.question.mapper.BizQuestionMapper;
import com.card.learn.module.question.mapper.BizQuestionMaterialMapper;
import com.card.learn.module.question.mapper.BizQuestionSourceMapper;
import com.card.learn.module.question.model.dto.QuestionMaterialSaveDTO;
import com.card.learn.module.question.model.dto.QuestionSourceSaveDTO;
import com.card.learn.module.question.model.entity.BizQuestion;
import com.card.learn.module.question.model.entity.BizQuestionMaterial;
import com.card.learn.module.question.model.entity.BizQuestionSource;
import com.card.learn.module.question.model.vo.QuestionMaterialVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.support.QuestionHydrationSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 题源字典与共享材料/病例库领域服务组件
 */
@Component
@RequiredArgsConstructor
public class QuestionSourceMaterialHelper {

    private static final Set<String> VALID_SOURCE_TYPES = new HashSet<String>(Arrays.asList(
            "UNIFIED_EXAM", "SCHOOL_EXAM", "TEXTBOOK", "WORKBOOK", "MOCK_PAPER", "AI_VARIANT", "USER_CUSTOM"
    ));

    private final BizQuestionSourceMapper sourceMapper;
    private final BizQuestionMaterialMapper materialMapper;
    private final BizQuestionMapper questionMapper;
    private final QuestionConverter questionConverter;
    private final IBizSubjectService subjectService;
    private final QuestionHydrationSupport hydrationSupport;

    public List<QuestionSourceVO> listSources(Long subjectId, String sourceType, String keyword, boolean onlyEnabled) {
        LambdaQueryWrapper<BizQuestionSource> qw = new LambdaQueryWrapper<BizQuestionSource>();
        if (subjectId != null) {
            qw.and(w -> w.eq(BizQuestionSource::getSubjectId, subjectId)
                    .or().isNull(BizQuestionSource::getSubjectId)
                    .or().eq(BizQuestionSource::getSubjectId, 0L));
        }
        if (StringUtils.hasText(sourceType)) {
            qw.eq(BizQuestionSource::getSourceType, sourceType.trim().toUpperCase(Locale.ROOT));
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(BizQuestionSource::getSourceName, kw)
                    .or().like(BizQuestionSource::getOrganization, kw)
                    .or().like(BizQuestionSource::getEditionOrRegion, kw));
        }
        if (onlyEnabled) {
            qw.eq(BizQuestionSource::getStatus, "0");
        }
        qw.orderByDesc(BizQuestionSource::getAuthorityLevel)
                .orderByDesc(BizQuestionSource::getExamYear)
                .orderByDesc(BizQuestionSource::getSourceId);

        List<BizQuestionSource> entities = sourceMapper.selectList(qw);
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, Integer> countMap = hydrationSupport.loadSourceQuestionCounts();
        Map<Long, String> subjectNameMap = hydrationSupport.loadSubjectNameMap();
        List<QuestionSourceVO> result = new ArrayList<QuestionSourceVO>(entities.size());
        for (BizQuestionSource entity : entities) {
            QuestionSourceVO vo = questionConverter.toSourceVO(entity);
            vo.setQuestionCount(countMap.getOrDefault(entity.getSourceId(), 0));
            if (entity.getSubjectId() != null) {
                vo.setSubjectName(subjectNameMap.get(entity.getSubjectId()));
            }
            result.add(vo);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionSourceVO createSource(Long userId, QuestionSourceSaveDTO dto) {
        validateSourceDTO(dto);
        BizQuestionSource entity = new BizQuestionSource();
        applySourceFields(entity, dto);
        entity.setCreateBy(userId);
        entity.setDelFlag("0");
        sourceMapper.insert(entity);
        return buildSourceVO(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionSourceVO updateSource(Long sourceId, QuestionSourceSaveDTO dto) {
        BizQuestionSource existing = sourceMapper.selectById(sourceId);
        if (existing == null) {
            throw new BusinessException("题目来源不存在");
        }
        validateSourceDTO(dto);
        applySourceFields(existing, dto);
        sourceMapper.updateById(existing);
        return buildSourceVO(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSource(Long sourceId) {
        if (sourceMapper.selectById(sourceId) == null) {
            throw new BusinessException("题目来源不存在");
        }
        Long refCount = questionMapper.selectCount(new LambdaQueryWrapper<BizQuestion>()
                .eq(BizQuestion::getSourceId, sourceId));
        if (refCount != null && refCount > 0) {
            throw new BusinessException("该题源下仍关联 " + refCount + " 道题目，请先迁移或解绑后再删除");
        }
        sourceMapper.deleteById(sourceId);
    }

    public List<QuestionMaterialVO> listMaterials(Long subjectId, Long sourceId) {
        LambdaQueryWrapper<BizQuestionMaterial> qw = new LambdaQueryWrapper<BizQuestionMaterial>();
        if (subjectId != null) {
            qw.eq(BizQuestionMaterial::getSubjectId, subjectId);
        }
        if (sourceId != null) {
            qw.eq(BizQuestionMaterial::getSourceId, sourceId);
        }
        qw.orderByDesc(BizQuestionMaterial::getMaterialId);
        List<BizQuestionMaterial> list = materialMapper.selectList(qw);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> sourceIds = new HashSet<Long>();
        for (BizQuestionMaterial m : list) {
            if (m.getSourceId() != null) {
                sourceIds.add(m.getSourceId());
            }
        }
        Map<Long, String> subjectMap = hydrationSupport.loadSubjectNameMap();
        Map<Long, BizQuestionSource> sourceMap = hydrationSupport.loadSourcesByIds(sourceIds);
        Map<Long, Integer> materialCounts = hydrationSupport.loadMaterialQuestionCounts();

        List<QuestionMaterialVO> result = new ArrayList<QuestionMaterialVO>(list.size());
        for (BizQuestionMaterial item : list) {
            QuestionMaterialVO vo = questionConverter.toMaterialVO(item);
            if (item.getSubjectId() != null) {
                vo.setSubjectName(subjectMap.get(item.getSubjectId()));
            }
            if (item.getSourceId() != null && sourceMap.containsKey(item.getSourceId())) {
                vo.setSourceName(sourceMap.get(item.getSourceId()).getSourceName());
            }
            vo.setQuestionCount(materialCounts.getOrDefault(item.getMaterialId(), 0));
            result.add(vo);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionMaterialVO createMaterial(Long userId, QuestionMaterialSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getMaterialContent())) {
            throw new BusinessException("材料标题与正文不能为空");
        }
        BizQuestionMaterial entity = new BizQuestionMaterial();
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceId(dto.getSourceId());
        entity.setTitle(dto.getTitle().trim());
        entity.setMaterialType(StringUtils.hasText(dto.getMaterialType())
                ? dto.getMaterialType().trim().toUpperCase(Locale.ROOT) : "CLINICAL_CASE");
        entity.setMaterialContent(dto.getMaterialContent().trim());
        entity.setCreateBy(userId);
        entity.setDelFlag("0");
        materialMapper.insert(entity);
        return questionConverter.toMaterialVO(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public QuestionMaterialVO updateMaterial(Long materialId, QuestionMaterialSaveDTO dto) {
        BizQuestionMaterial entity = materialMapper.selectById(materialId);
        if (entity == null) {
            throw new BusinessException("共享材料不存在");
        }
        if (dto == null || !StringUtils.hasText(dto.getTitle()) || !StringUtils.hasText(dto.getMaterialContent())) {
            throw new BusinessException("材料标题与正文不能为空");
        }
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceId(dto.getSourceId());
        entity.setTitle(dto.getTitle().trim());
        if (StringUtils.hasText(dto.getMaterialType())) {
            entity.setMaterialType(dto.getMaterialType().trim().toUpperCase(Locale.ROOT));
        }
        entity.setMaterialContent(dto.getMaterialContent().trim());
        materialMapper.updateById(entity);
        return questionConverter.toMaterialVO(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMaterial(Long materialId) {
        if (materialMapper.selectById(materialId) == null) {
            throw new BusinessException("共享材料不存在");
        }
        materialMapper.deleteById(materialId);
    }

    private void validateSourceDTO(QuestionSourceSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getSourceName())) {
            throw new BusinessException("题源名称不能为空");
        }
        String type = dto.getSourceType() == null ? "" : dto.getSourceType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_SOURCE_TYPES.contains(type)) {
            throw new BusinessException("不支持的题源类型：" + dto.getSourceType());
        }
    }

    private void applySourceFields(BizQuestionSource entity, QuestionSourceSaveDTO dto) {
        entity.setSourceType(dto.getSourceType().trim().toUpperCase(Locale.ROOT));
        entity.setStageCode(StringUtils.hasText(dto.getStageCode()) ? dto.getStageCode().trim() : "KAOYAN");
        entity.setSubjectId(dto.getSubjectId());
        entity.setSourceName(dto.getSourceName().trim());
        entity.setExamYear(dto.getExamYear());
        entity.setOrganization(dto.getOrganization() != null ? dto.getOrganization().trim() : null);
        entity.setEditionOrRegion(dto.getEditionOrRegion() != null ? dto.getEditionOrRegion().trim() : null);
        int auth = dto.getAuthorityLevel() == null ? 3 : Math.max(1, Math.min(5, dto.getAuthorityLevel()));
        entity.setAuthorityLevel(auth);
        entity.setReferenceUrl(dto.getReferenceUrl() != null ? dto.getReferenceUrl().trim() : null);
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        entity.setVisibility(StringUtils.hasText(dto.getVisibility()) ? dto.getVisibility().trim().toUpperCase(Locale.ROOT) : "PUBLIC");
        entity.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim() : "0");
    }

    private QuestionSourceVO buildSourceVO(BizQuestionSource entity) {
        QuestionSourceVO vo = questionConverter.toSourceVO(entity);
        Map<Long, Integer> countMap = hydrationSupport.loadSourceQuestionCounts();
        vo.setQuestionCount(countMap.getOrDefault(entity.getSourceId(), 0));
        if (entity.getSubjectId() != null) {
            BizSubject subject = subjectService.getById(entity.getSubjectId());
            if (subject != null) {
                vo.setSubjectName(subject.getSubjectName());
            }
        }
        return vo;
    }
}
