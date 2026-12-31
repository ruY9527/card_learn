package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.entity.BizAiModelProfile;
import com.card.learn.module.ai.model.entity.BizAiUsageLog;
import com.card.learn.module.ai.model.vo.AiModelAnalyticsVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 多模型调用性能、场景分布与成本估算聚合计算器
 */
public final class AiModelAnalyticsSupport {

    private AiModelAnalyticsSupport() {
    }

    public static AiModelAnalyticsVO buildAnalytics(int safeDays,
                                                    List<BizAiUsageLog> logs,
                                                    List<BizAiModelProfile> profiles) {
        Map<String, BizAiModelProfile> priceByModel = new HashMap<String, BizAiModelProfile>();
        Map<Long, BizAiModelProfile> profileById = new HashMap<Long, BizAiModelProfile>();
        if (profiles != null) {
            for (BizAiModelProfile p : profiles) {
                profileById.put(p.getProfileId(), p);
                if (p.getModelName() != null) {
                    priceByModel.put(p.getModelName(), p);
                }
            }
        }

        AiModelAnalyticsVO vo = new AiModelAnalyticsVO();
        vo.setDays(safeDays);
        Map<String, AiModelAnalyticsVO.ModelMetricItem> modelMap = new LinkedHashMap<String, AiModelAnalyticsVO.ModelMetricItem>();
        Map<String, long[]> modelLatencyAcc = new HashMap<String, long[]>();
        Map<String, AiModelAnalyticsVO.SceneMetricItem> sceneMap = new LinkedHashMap<String, AiModelAnalyticsVO.SceneMetricItem>();
        Map<String, long[]> sceneAcc = new HashMap<String, long[]>();

        long totalReq = 0;
        long totalSuccess = 0;
        long totalTok = 0;
        long fallbackCnt = 0;
        double totalCost = 0.0;

        if (logs != null) {
            for (BizAiUsageLog item : logs) {
                totalReq++;
                boolean ok = Integer.valueOf(1).equals(item.getSuccess());
                if (ok) {
                    totalSuccess++;
                }
                if (Integer.valueOf(1).equals(item.getFallbackUsed())) {
                    fallbackCnt++;
                }
                int pt = item.getPromptTokens() == null ? 0 : Math.max(0, item.getPromptTokens());
                int ct = item.getCompletionTokens() == null ? 0 : Math.max(0, item.getCompletionTokens());
                int tt = item.getTotalTokens() == null ? (pt + ct) : Math.max(0, item.getTotalTokens());
                int lat = item.getLatencyMs() == null ? 0 : Math.max(0, item.getLatencyMs());
                totalTok += tt;

                String mName = isBlank(item.getModelName()) ? "unknown" : item.getModelName().trim();
                BizAiModelProfile prof = item.getProfileId() != null ? profileById.get(item.getProfileId()) : priceByModel.get(mName);
                double cost = estimateCost(prof, pt, ct);
                totalCost += cost;

                AiModelAnalyticsVO.ModelMetricItem mItem = modelMap.get(mName);
                if (mItem == null) {
                    mItem = new AiModelAnalyticsVO.ModelMetricItem();
                    mItem.setProfileId(item.getProfileId());
                    mItem.setModelName(mName);
                    modelMap.put(mName, mItem);
                    modelLatencyAcc.put(mName, new long[]{0L, 0L});
                }
                mItem.setRequests(mItem.getRequests() + 1);
                if (ok) {
                    mItem.setSuccessCount(mItem.getSuccessCount() + 1);
                }
                mItem.setPromptTokens(mItem.getPromptTokens() + pt);
                mItem.setCompletionTokens(mItem.getCompletionTokens() + ct);
                mItem.setTotalTokens(mItem.getTotalTokens() + tt);
                mItem.setEstimatedCost(round4(mItem.getEstimatedCost() + cost));
                modelLatencyAcc.get(mName)[0] += lat;
                modelLatencyAcc.get(mName)[1] += 1;

                String sc = isBlank(item.getScene()) ? "OTHER" : item.getScene().trim().toUpperCase();
                AiModelAnalyticsVO.SceneMetricItem sItem = sceneMap.get(sc);
                if (sItem == null) {
                    sItem = new AiModelAnalyticsVO.SceneMetricItem();
                    sItem.setScene(sc);
                    sceneMap.put(sc, sItem);
                    sceneAcc.put(sc, new long[]{0L, 0L, 0L});
                }
                sItem.setRequests(sItem.getRequests() + 1);
                sItem.setTotalTokens(sItem.getTotalTokens() + tt);
                sceneAcc.get(sc)[0] += ok ? 1 : 0;
                sceneAcc.get(sc)[1] += lat;
                sceneAcc.get(sc)[2] += 1;
            }
        }

        List<AiModelAnalyticsVO.ModelMetricItem> modelList = new ArrayList<AiModelAnalyticsVO.ModelMetricItem>();
        for (Map.Entry<String, AiModelAnalyticsVO.ModelMetricItem> e : modelMap.entrySet()) {
            AiModelAnalyticsVO.ModelMetricItem m = e.getValue();
            long[] acc = modelLatencyAcc.get(e.getKey());
            m.setAvgLatencyMs(acc[1] > 0 ? acc[0] / acc[1] : 0);
            m.setSuccessRate(m.getRequests() > 0 ? Math.round(m.getSuccessCount() * 1000.0 / m.getRequests()) / 10.0 : 0.0);
            modelList.add(m);
        }
        Collections.sort(modelList, new Comparator<AiModelAnalyticsVO.ModelMetricItem>() {
            @Override
            public int compare(AiModelAnalyticsVO.ModelMetricItem a, AiModelAnalyticsVO.ModelMetricItem b) {
                return Long.compare(b.getRequests(), a.getRequests());
            }
        });

        List<AiModelAnalyticsVO.SceneMetricItem> sceneList = new ArrayList<AiModelAnalyticsVO.SceneMetricItem>();
        for (Map.Entry<String, AiModelAnalyticsVO.SceneMetricItem> e : sceneMap.entrySet()) {
            AiModelAnalyticsVO.SceneMetricItem s = e.getValue();
            long[] acc = sceneAcc.get(e.getKey());
            s.setSuccessRate(acc[2] > 0 ? Math.round(acc[0] * 1000.0 / acc[2]) / 10.0 : 0.0);
            s.setAvgLatencyMs(acc[2] > 0 ? acc[1] / acc[2] : 0);
            sceneList.add(s);
        }

        vo.setTotalRequests(totalReq);
        vo.setTotalTokens(totalTok);
        vo.setFallbackCount(fallbackCnt);
        vo.setOverallSuccessRate(totalReq > 0 ? Math.round(totalSuccess * 1000.0 / totalReq) / 10.0 : 100.0);
        vo.setEstimatedCost(round4(totalCost));
        vo.setByModel(modelList);
        vo.setByScene(sceneList);
        return vo;
    }

    private static double estimateCost(BizAiModelProfile profile, int promptTokens, int completionTokens) {
        if (profile == null) {
            return 0.0;
        }
        double inPrice = profile.getInputPricePer1m() == null ? 0.0 : profile.getInputPricePer1m().doubleValue();
        double outPrice = profile.getOutputPricePer1m() == null ? 0.0 : profile.getOutputPricePer1m().doubleValue();
        return (promptTokens * inPrice + completionTokens * outPrice) / 1_000_000.0;
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
