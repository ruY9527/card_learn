package com.card.learn.module.ai.support;

import com.card.learn.module.ai.model.vo.AiCompanionVO;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.vo.KnowledgeGraphVO;
import com.card.learn.module.content.model.vo.SimilarCardVO;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IKnowledgeGraphService;
import com.card.learn.module.content.util.CardResourceUrlUtil;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.service.IBizUserProgressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * AI 伴学 RAG 上下文召回器（v2.0）
 *
 * <p>聚合「图谱邻接点 + 语义相似卡片 + 用户个人笔记」，输出受长度约束的参考上下文与可溯源引用标签。</p>
 */
@Component
@RequiredArgsConstructor
public class RagContextRetriever {

    private static final int MAX_CONTEXT_CHARS = 1800;
    private static final int MAX_SOURCES = 6;
    private static final int MAX_RESOURCE_CONTEXT_ITEMS = 3;

    private final IKnowledgeGraphService knowledgeGraphService;
    private final IBizUserProgressService progressService;
    private final IBizCardResourceService cardResourceService;

    public static final class RagBundle {
        private final String contextText;
        private final List<AiCompanionVO.RagSourceVO> sources;

        public RagBundle(String contextText, List<AiCompanionVO.RagSourceVO> sources) {
            this.contextText = contextText;
            this.sources = sources;
        }

        public String getContextText() {
            return contextText;
        }

        public List<AiCompanionVO.RagSourceVO> getSources() {
            return sources;
        }
    }

    public RagBundle retrieve(Long userId, Long cardId) {
        if (cardId == null) {
            return new RagBundle("", new ArrayList<AiCompanionVO.RagSourceVO>());
        }
        StringBuilder context = new StringBuilder();
        List<AiCompanionVO.RagSourceVO> sources = new ArrayList<AiCompanionVO.RagSourceVO>();
        Set<Long> seen = new HashSet<Long>();
        seen.add(cardId);

        if (userId != null) {
            BizUserProgress progress = progressService.getByUserIdAndCardId(userId, cardId);
            if (progress != null && progress.getFailStreak() != null && progress.getFailStreak() > 0) {
                appendLimited(context, "【用户学情预警】该卡片已连续不熟 " + progress.getFailStreak()
                        + " 次，请重点拆解易错原因并给出记忆锚点\n");
            }
        }

        try {
            List<BizCardResource> resources = cardResourceService.listVisibleEntities(cardId, userId);
            if (resources != null && !resources.isEmpty()) {
                int added = 0;
                for (BizCardResource res : resources) {
                    if (added >= MAX_RESOURCE_CONTEXT_ITEMS) {
                        break;
                    }
                    String summary = res.getExtractedSummary() == null ? "" : res.getExtractedSummary().trim();
                    String title = res.getTitle() == null ? "" : res.getTitle().trim();
                    if (title.isEmpty() && summary.isEmpty()) {
                        continue;
                    }
                    String type = res.getResourceType() == null ? "ARTICLE" : res.getResourceType();
                    String timeHint = (res.getStartSeconds() != null && res.getStartSeconds() > 0)
                            ? "（" + CardResourceUrlUtil.formatTimestamp(res.getStartSeconds()) + "）" : "";
                    String line = "【卡片延伸资料-" + type + "】" + title + timeHint;
                    if (!summary.isEmpty()) {
                        String brief = summary.length() > 220 ? summary.substring(0, 220) + "..." : summary;
                        line = line + "：" + brief;
                    }
                    appendLimited(context, line + "\n");
                    if (sources.size() < MAX_SOURCES) {
                        AiCompanionVO.RagSourceVO src = new AiCompanionVO.RagSourceVO();
                        src.setCardId(cardId);
                        String displayTitle = title.length() > 48 ? title.substring(0, 48) + "..." : title;
                        src.setFrontTitle(displayTitle + timeHint);
                        src.setRelationType("RESOURCE_" + type);
                        sources.add(src);
                    }
                    added++;
                }
            }
        } catch (Exception ignored) {
            // 扩展资料不可用时优雅降级
        }

        try {
            KnowledgeGraphVO graph = knowledgeGraphService.getCardGraph(userId, cardId, 1, 12);
            if (graph != null && graph.getNodes() != null) {
                for (KnowledgeGraphVO.GraphNodeVO node : graph.getNodes()) {
                    if (sources.size() >= MAX_SOURCES || !seen.add(node.getCardId())) {
                        continue;
                    }
                    String rel = findEdgeType(graph.getEdges(), cardId, node.getCardId());
                    appendSource(context, sources, node.getCardId(), node.getTitle(), rel);
                }
            }
        } catch (Exception ignored) {
            // 图谱不可用时优雅降级
        }

        if (sources.size() < MAX_SOURCES) {
            try {
                List<SimilarCardVO> similars = knowledgeGraphService.findSimilarCards(cardId, MAX_SOURCES);
                for (SimilarCardVO s : similars) {
                    if (sources.size() >= MAX_SOURCES || !seen.add(s.getCardId())) {
                        continue;
                    }
                    appendSource(context, sources, s.getCardId(), s.getFrontContent(), "SIMILAR");
                }
            } catch (Exception ignored) {
                // 相似度不可用时优雅降级
            }
        }

        return new RagBundle(context.toString().trim(), sources);
    }

    private String findEdgeType(List<KnowledgeGraphVO.GraphEdgeVO> edges, Long a, Long b) {
        if (edges == null) {
            return "RELATED";
        }
        for (KnowledgeGraphVO.GraphEdgeVO e : edges) {
            boolean match = (a.equals(e.getSourceCardId()) && b.equals(e.getTargetCardId()))
                    || (b.equals(e.getSourceCardId()) && a.equals(e.getTargetCardId()));
            if (match && e.getEdgeType() != null) {
                return e.getEdgeType();
            }
        }
        return "RELATED";
    }

    private void appendSource(
            StringBuilder context,
            List<AiCompanionVO.RagSourceVO> sources,
            Long cardId,
            String rawTitle,
            String relationType) {
        String title = rawTitle == null ? "" : rawTitle.replaceAll("[\\r\\n]+", " ").trim();
        if (title.length() > 48) {
            title = title.substring(0, 48) + "...";
        }
        AiCompanionVO.RagSourceVO src = new AiCompanionVO.RagSourceVO();
        src.setCardId(cardId);
        src.setFrontTitle(title);
        src.setRelationType(relationType);
        sources.add(src);
        appendLimited(context, "【关联考点-" + relationType + "】" + title + "\n");
    }

    private void appendLimited(StringBuilder sb, String line) {
        if (sb.length() >= MAX_CONTEXT_CHARS) {
            return;
        }
        int remaining = MAX_CONTEXT_CHARS - sb.length();
        sb.append(line.length() > remaining ? line.substring(0, remaining) : line);
    }
}
