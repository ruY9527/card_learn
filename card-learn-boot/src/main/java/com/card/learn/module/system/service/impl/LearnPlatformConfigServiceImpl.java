package com.card.learn.module.system.service.impl;

import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.model.entity.SysConfig;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import com.card.learn.module.system.service.ISysConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 学习端全模块统一配置服务实现（v6.8）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LearnPlatformConfigServiceImpl implements ILearnPlatformConfigService {

    private final ISysConfigService sysConfigService;
    private final ObjectMapper objectMapper;

    private volatile LearnPlatformConfigDTO cachedConfig;

    @Override
    public LearnPlatformConfigDTO getConfig() {
        LearnPlatformConfigDTO local = cachedConfig;
        if (local != null) {
            return local;
        }
        LearnPlatformConfigDTO loaded = loadFromDb();
        cachedConfig = loaded;
        return loaded;
    }

    @Override
    public LearnPlatformConfigDTO saveConfig(LearnPlatformConfigDTO dto) {
        LearnPlatformConfigDTO normalized = normalize(dto);
        persistConfig(normalized);
        cachedConfig = normalized;
        return normalized;
    }

    @Override
    public LearnPlatformConfigDTO resetConfig() {
        LearnPlatformConfigDTO defaults = buildDefaultConfig();
        persistConfig(defaults);
        cachedConfig = defaults;
        return defaults;
    }

    @Override
    public LearnPlatformConfigDTO buildDefaultConfig() {
        LearnPlatformConfigDTO cfg = new LearnPlatformConfigDTO();

        List<LearnPlatformConfigDTO.ShortcutItem> shortcuts = new ArrayList<LearnPlatformConfigDTO.ShortcutItem>();
        shortcuts.add(shortcut("study", "/learn/study", "🎯", "开始刷卡片", "选择科目，开始高效学习", true, true, 1));
        shortcuts.add(shortcut("chapters", "/learn/chapters", "🌳", "按章节学习", "沿教材目录推进，查看章节掌握率", true, false, 2));
        shortcuts.add(shortcut("wrong-book", "/learn/wrong-book", "📕", "错题本与卡组", "错题清零、收藏与自建卡组", true, false, 3));
        shortcuts.add(shortcut("quiz", "/learn/quiz", "⏱️", "考前冲刺快测", "限时组卷，生成薄弱诊断报告", true, false, 4));
        shortcuts.add(shortcut("roadmap", "/learn/roadmap", "🧭", "自适应路线图", "按考期拆解周里程碑与今日任务", true, false, 5));
        shortcuts.add(shortcut("exam", "/learn/exam", "📝", "真题模考中心", "限时答题、自动判分与错题回流", true, false, 6));
        shortcuts.add(shortcut("question-bank", "/learn/question-bank", "🧩", "题库与真题专练", "按题源/年份刷题，双向溯源知识卡", true, false, 7));
        shortcuts.add(shortcut("sprint", "/learn/sprint", "⚠️", "考前风险预测", "定位高危遗忘考点并导出速查表", true, false, 8));
        shortcuts.add(shortcut("graph", "/learn/graph", "🕸️", "知识关联图谱", "前置依赖、易混对比与相似推荐", true, false, 9));
        shortcuts.add(shortcut("audio", "/learn/audio", "🎧", "通勤语音听背", "TTS 顺序朗读，碎片时间磨耳朵", true, false, 10));
        shortcuts.add(shortcut("plaza", "/learn/plaza", "👥", "卡组广场与自习室", "订阅公开卡组、组队打卡周榜", true, false, 11));
        shortcuts.add(shortcut("focus", "/learn/focus", "🍅", "专注番茄钟", "沉浸计时自习，有效时长奖励经验", true, false, 12));
        shortcuts.add(shortcut("ai-hub", "/learn/ai-hub", "🤖", "多模型 AI 工作台", "私教深聊、多 AI 圆桌协同与双模型竞技场", true, false, 13));
        cfg.setShortcuts(shortcuts);

        LearnPlatformConfigDTO.FocusRule focus = new LearnPlatformConfigDTO.FocusRule();
        focus.setMinAwardMinutes(10);
        focus.setDailyAwardLimit(4);
        focus.setAwardExp(20);
        focus.setDailyGoalMinutes(60);
        List<LearnPlatformConfigDTO.FocusPresetItem> presets = new ArrayList<LearnPlatformConfigDTO.FocusPresetItem>();
        presets.add(preset(20, "20m 通用"));
        presets.add(preset(25, "25m 初中"));
        presets.add(preset(30, "30m 大学/考证"));
        presets.add(preset(40, "40m 高中"));
        presets.add(preset(50, "50m 考研"));
        focus.setPresets(presets);
        cfg.setFocus(focus);

        LearnPlatformConfigDTO.QuizRule quiz = new LearnPlatformConfigDTO.QuizRule();
        quiz.setDefaultCount(10);
        quiz.setDefaultTimeLimitMinutes(15);
        quiz.setDefaultSyncToSm2(true);
        cfg.setQuiz(quiz);

        LearnPlatformConfigDTO.SprintRiskRule risk = new LearnPlatformConfigDTO.SprintRiskRule();
        risk.setDefaultTopK(20);
        risk.setCheatSheetTopK(30);
        risk.setHighRiskThreshold(70);
        risk.setMediumRiskThreshold(40);
        cfg.setSprintRisk(risk);

        LearnPlatformConfigDTO.AudioRule audio = new LearnPlatformConfigDTO.AudioRule();
        audio.setDefaultLimit(20);
        audio.setDefaultRate(1.0);
        audio.setDefaultPauseSeconds(4);
        audio.setSortStrategy("DIFFICULTY_DESC");
        cfg.setAudio(audio);

        LearnPlatformConfigDTO.RoadmapRule roadmap = new LearnPlatformConfigDTO.RoadmapRule();
        roadmap.setDefaultDailyNewCards(20);
        roadmap.setDefaultSprintReserveDays(14);
        List<LearnPlatformConfigDTO.RoadmapTemplateItem> templates = new ArrayList<LearnPlatformConfigDTO.RoadmapTemplateItem>();
        templates.add(template("kaoyan-408", "2027 考研 408 全程备考", "2026-12-19", 25, 21, "适合计算机 408 四科系统推进，考前预留 3 周冲刺复盘"));
        templates.add(template("cert-sprint", "职业考证 60 天突击", "2027-03-15", 30, 10, "高频考点高强度记忆，考前留 10 天刷真题与高危抢救"));
        templates.add(template("steady-daily", "日常稳健夯实计划", "2027-06-07", 15, 14, "适合高中/大学期中期末长期稳步积累，降低复习堆积"));
        roadmap.setTemplates(templates);
        cfg.setRoadmap(roadmap);

        LearnPlatformConfigDTO.CommunityRule community = new LearnPlatformConfigDTO.CommunityRule();
        community.setAllowPublicDeck(true);
        community.setAllowCreateGroup(true);
        community.setMaxCardsPerDeck(500);
        community.setDefaultGroupMaxMembers(50);
        cfg.setCommunity(community);

        return cfg;
    }

    private LearnPlatformConfigDTO loadFromDb() {
        try {
            String raw = sysConfigService.getConfigValue(CONFIG_KEY);
            if (raw != null && !raw.trim().isEmpty()) {
                LearnPlatformConfigDTO parsed = objectMapper.readValue(raw, LearnPlatformConfigDTO.class);
                return normalize(parsed);
            }
        } catch (Exception e) {
            log.warn("读取 learn_platform_config 失败，回退默认配置: {}", e.getMessage());
        }
        return buildDefaultConfig();
    }

    private void persistConfig(LearnPlatformConfigDTO dto) {
        try {
            String json = objectMapper.writeValueAsString(dto);
            SysConfig existing = sysConfigService.getConfigByKey(CONFIG_KEY);
            if (existing == null) {
                SysConfig entity = new SysConfig();
                entity.setConfigKey(CONFIG_KEY);
                entity.setConfigName("学习端全模块统一配置");
                entity.setConfigType("json");
                entity.setDescription("学习中心入口开关、番茄钟/快测/风险预测/听背/路线图/社区统一参数");
                entity.setConfigValue(json);
                sysConfigService.save(entity);
            } else {
                sysConfigService.updateConfigValue(CONFIG_KEY, json);
            }
        } catch (Exception e) {
            throw new IllegalStateException("保存学习端配置失败: " + e.getMessage(), e);
        }
    }

    private LearnPlatformConfigDTO normalize(LearnPlatformConfigDTO input) {
        LearnPlatformConfigDTO def = buildDefaultConfig();
        if (input == null) {
            return def;
        }
        LearnPlatformConfigDTO out = new LearnPlatformConfigDTO();

        // 1. Shortcuts
        if (input.getShortcuts() != null && !input.getShortcuts().isEmpty()) {
            List<LearnPlatformConfigDTO.ShortcutItem> list = new ArrayList<LearnPlatformConfigDTO.ShortcutItem>();
            int idx = 1;
            for (LearnPlatformConfigDTO.ShortcutItem item : input.getShortcuts()) {
                if (item == null || item.getPath() == null || item.getPath().trim().isEmpty()) {
                    continue;
                }
                LearnPlatformConfigDTO.ShortcutItem copy = new LearnPlatformConfigDTO.ShortcutItem();
                copy.setKey(item.getKey() == null || item.getKey().trim().isEmpty() ? "mod-" + idx : item.getKey().trim());
                copy.setPath(item.getPath().trim());
                copy.setIcon(item.getIcon() == null || item.getIcon().trim().isEmpty() ? "📌" : item.getIcon().trim());
                copy.setTitle(item.getTitle() == null || item.getTitle().trim().isEmpty() ? copy.getKey() : item.getTitle().trim());
                copy.setDesc(item.getDesc() == null ? "" : item.getDesc().trim());
                copy.setEnabled(item.isEnabled());
                copy.setPrimary(item.isPrimary());
                copy.setSortOrder(item.getSortOrder() > 0 ? item.getSortOrder() : idx);
                list.add(copy);
                idx++;
            }
            Collections.sort(list, new Comparator<LearnPlatformConfigDTO.ShortcutItem>() {
                @Override
                public int compare(LearnPlatformConfigDTO.ShortcutItem a, LearnPlatformConfigDTO.ShortcutItem b) {
                    return Integer.compare(a.getSortOrder(), b.getSortOrder());
                }
            });
            out.setShortcuts(list.isEmpty() ? def.getShortcuts() : list);
        } else {
            out.setShortcuts(def.getShortcuts());
        }

        // 2. Focus
        LearnPlatformConfigDTO.FocusRule fIn = input.getFocus() == null ? def.getFocus() : input.getFocus();
        LearnPlatformConfigDTO.FocusRule fOut = new LearnPlatformConfigDTO.FocusRule();
        fOut.setMinAwardMinutes(clamp(fIn.getMinAwardMinutes(), 1, 120, 10));
        fOut.setDailyAwardLimit(clamp(fIn.getDailyAwardLimit(), 1, 20, 4));
        fOut.setAwardExp(clamp(fIn.getAwardExp(), 0, 200, 20));
        fOut.setDailyGoalMinutes(clamp(fIn.getDailyGoalMinutes(), 10, 600, 60));
        List<LearnPlatformConfigDTO.FocusPresetItem> presets = new ArrayList<LearnPlatformConfigDTO.FocusPresetItem>();
        if (fIn.getPresets() != null) {
            for (LearnPlatformConfigDTO.FocusPresetItem p : fIn.getPresets()) {
                if (p != null && p.getMinutes() >= 1 && p.getMinutes() <= 180) {
                    String lbl = (p.getLabel() == null || p.getLabel().trim().isEmpty())
                            ? (p.getMinutes() + "m 专注") : p.getLabel().trim();
                    presets.add(preset(p.getMinutes(), lbl));
                }
            }
        }
        fOut.setPresets(presets.isEmpty() ? def.getFocus().getPresets() : presets);
        out.setFocus(fOut);

        // 3. Quiz
        LearnPlatformConfigDTO.QuizRule qIn = input.getQuiz() == null ? def.getQuiz() : input.getQuiz();
        LearnPlatformConfigDTO.QuizRule qOut = new LearnPlatformConfigDTO.QuizRule();
        qOut.setDefaultCount(clamp(qIn.getDefaultCount(), 5, 100, 10));
        qOut.setDefaultTimeLimitMinutes(clamp(qIn.getDefaultTimeLimitMinutes(), 3, 180, 15));
        qOut.setDefaultSyncToSm2(qIn.isDefaultSyncToSm2());
        out.setQuiz(qOut);

        // 4. SprintRisk
        LearnPlatformConfigDTO.SprintRiskRule rIn = input.getSprintRisk() == null ? def.getSprintRisk() : input.getSprintRisk();
        LearnPlatformConfigDTO.SprintRiskRule rOut = new LearnPlatformConfigDTO.SprintRiskRule();
        rOut.setDefaultTopK(clamp(rIn.getDefaultTopK(), 5, 100, 20));
        rOut.setCheatSheetTopK(clamp(rIn.getCheatSheetTopK(), 5, 100, 30));
        int high = clamp(rIn.getHighRiskThreshold(), 40, 95, 70);
        int med = clamp(rIn.getMediumRiskThreshold(), 15, high - 5, 40);
        rOut.setHighRiskThreshold(high);
        rOut.setMediumRiskThreshold(med);
        out.setSprintRisk(rOut);

        // 5. Audio
        LearnPlatformConfigDTO.AudioRule aIn = input.getAudio() == null ? def.getAudio() : input.getAudio();
        LearnPlatformConfigDTO.AudioRule aOut = new LearnPlatformConfigDTO.AudioRule();
        aOut.setDefaultLimit(clamp(aIn.getDefaultLimit(), 5, 100, 20));
        double rate = aIn.getDefaultRate();
        aOut.setDefaultRate((rate >= 0.5 && rate <= 2.0) ? rate : 1.0);
        aOut.setDefaultPauseSeconds(clamp(aIn.getDefaultPauseSeconds(), 1, 15, 4));
        String strat = aIn.getSortStrategy() == null ? "DIFFICULTY_DESC" : aIn.getSortStrategy().trim().toUpperCase();
        if (!"DIFFICULTY_DESC".equals(strat) && !"LATEST_DESC".equals(strat) && !"RANDOM".equals(strat)) {
            strat = "DIFFICULTY_DESC";
        }
        aOut.setSortStrategy(strat);
        out.setAudio(aOut);

        // 6. Roadmap
        LearnPlatformConfigDTO.RoadmapRule mIn = input.getRoadmap() == null ? def.getRoadmap() : input.getRoadmap();
        LearnPlatformConfigDTO.RoadmapRule mOut = new LearnPlatformConfigDTO.RoadmapRule();
        mOut.setDefaultDailyNewCards(clamp(mIn.getDefaultDailyNewCards(), 5, 200, 20));
        mOut.setDefaultSprintReserveDays(clamp(mIn.getDefaultSprintReserveDays(), 0, 60, 14));
        List<LearnPlatformConfigDTO.RoadmapTemplateItem> templates = new ArrayList<LearnPlatformConfigDTO.RoadmapTemplateItem>();
        if (mIn.getTemplates() != null) {
            int tidx = 1;
            for (LearnPlatformConfigDTO.RoadmapTemplateItem t : mIn.getTemplates()) {
                if (t == null || t.getTitle() == null || t.getTitle().trim().isEmpty()) {
                    continue;
                }
                LearnPlatformConfigDTO.RoadmapTemplateItem copy = new LearnPlatformConfigDTO.RoadmapTemplateItem();
                copy.setId(t.getId() == null || t.getId().trim().isEmpty() ? "tpl-" + tidx : t.getId().trim());
                copy.setTitle(t.getTitle().trim());
                copy.setTargetExamDate(t.getTargetExamDate() == null ? "2027-06-07" : t.getTargetExamDate().trim());
                copy.setDailyNewCards(clamp(t.getDailyNewCards(), 5, 200, 20));
                copy.setSprintReserveDays(clamp(t.getSprintReserveDays(), 0, 60, 14));
                copy.setDescription(t.getDescription() == null ? "" : t.getDescription().trim());
                templates.add(copy);
                tidx++;
            }
        }
        mOut.setTemplates(templates.isEmpty() ? def.getRoadmap().getTemplates() : templates);
        out.setRoadmap(mOut);

        // 7. Community
        LearnPlatformConfigDTO.CommunityRule cIn = input.getCommunity() == null ? def.getCommunity() : input.getCommunity();
        LearnPlatformConfigDTO.CommunityRule cOut = new LearnPlatformConfigDTO.CommunityRule();
        cOut.setAllowPublicDeck(cIn.isAllowPublicDeck());
        cOut.setAllowCreateGroup(cIn.isAllowCreateGroup());
        cOut.setMaxCardsPerDeck(clamp(cIn.getMaxCardsPerDeck(), 20, 2000, 500));
        cOut.setDefaultGroupMaxMembers(clamp(cIn.getDefaultGroupMaxMembers(), 5, 200, 50));
        out.setCommunity(cOut);

        return out;
    }

    private static int clamp(int val, int min, int max, int fallback) {
        if (val == 0 && min > 0) {
            return fallback;
        }
        return Math.max(min, Math.min(max, val));
    }

    private static LearnPlatformConfigDTO.ShortcutItem shortcut(
            String key, String path, String icon, String title, String desc,
            boolean enabled, boolean primary, int sortOrder) {
        LearnPlatformConfigDTO.ShortcutItem item = new LearnPlatformConfigDTO.ShortcutItem();
        item.setKey(key);
        item.setPath(path);
        item.setIcon(icon);
        item.setTitle(title);
        item.setDesc(desc);
        item.setEnabled(enabled);
        item.setPrimary(primary);
        item.setSortOrder(sortOrder);
        return item;
    }

    private static LearnPlatformConfigDTO.FocusPresetItem preset(int minutes, String label) {
        LearnPlatformConfigDTO.FocusPresetItem item = new LearnPlatformConfigDTO.FocusPresetItem();
        item.setMinutes(minutes);
        item.setLabel(label);
        return item;
    }

    private static LearnPlatformConfigDTO.RoadmapTemplateItem template(
            String id, String title, String date, int dailyNew, int reserveDays, String desc) {
        LearnPlatformConfigDTO.RoadmapTemplateItem item = new LearnPlatformConfigDTO.RoadmapTemplateItem();
        item.setId(id);
        item.setTitle(title);
        item.setTargetExamDate(date);
        item.setDailyNewCards(dailyNew);
        item.setSprintReserveDays(reserveDays);
        item.setDescription(desc);
        return item;
    }
}
