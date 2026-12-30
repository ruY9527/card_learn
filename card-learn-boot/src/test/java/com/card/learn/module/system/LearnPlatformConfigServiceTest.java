package com.card.learn.module.system;

import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ISysConfigService;
import com.card.learn.module.system.service.impl.LearnPlatformConfigServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * v6.8 LearnPlatformConfigService 单测：默认配置、越界钳制、持久化与重置
 */
@ExtendWith(MockitoExtension.class)
class LearnPlatformConfigServiceTest {

    @Mock
    private ISysConfigService sysConfigService;

    private LearnPlatformConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LearnPlatformConfigServiceImpl(sysConfigService, new ObjectMapper());
    }

    @Test
    void defaultsCoverAllElevenShortcutsAndRules() {
        when(sysConfigService.getConfigValue("learn_platform_config")).thenReturn(null);
        LearnPlatformConfigDTO cfg = service.getConfig();
        assertEquals(11, cfg.getShortcuts().size());
        assertEquals(10, cfg.getFocus().getMinAwardMinutes());
        assertEquals(4, cfg.getFocus().getDailyAwardLimit());
        assertEquals(20, cfg.getFocus().getAwardExp());
        assertEquals(60, cfg.getFocus().getDailyGoalMinutes());
        assertTrue(cfg.getRoadmap().getTemplates().size() >= 3);
        assertTrue(cfg.getCommunity().isAllowPublicDeck());
    }

    @Test
    void saveClampsOutOfRangeValuesAndPersists() {
        LearnPlatformConfigDTO dto = service.buildDefaultConfig();
        dto.getFocus().setMinAwardMinutes(999);
        dto.getFocus().setDailyAwardLimit(50);
        dto.getFocus().setAwardExp(500);
        dto.getSprintRisk().setHighRiskThreshold(120);
        dto.getSprintRisk().setMediumRiskThreshold(110);
        dto.getAudio().setSortStrategy("INVALID");
        dto.getCommunity().setAllowPublicDeck(false);

        when(sysConfigService.getConfigByKey("learn_platform_config")).thenReturn(null);
        LearnPlatformConfigDTO saved = service.saveConfig(dto);

        assertEquals(120, saved.getFocus().getMinAwardMinutes());
        assertEquals(20, saved.getFocus().getDailyAwardLimit());
        assertEquals(200, saved.getFocus().getAwardExp());
        assertEquals(95, saved.getSprintRisk().getHighRiskThreshold());
        assertEquals(90, saved.getSprintRisk().getMediumRiskThreshold());
        assertEquals("DIFFICULTY_DESC", saved.getAudio().getSortStrategy());
        assertFalse(saved.getCommunity().isAllowPublicDeck());
        verify(sysConfigService).save(any());
    }
}
