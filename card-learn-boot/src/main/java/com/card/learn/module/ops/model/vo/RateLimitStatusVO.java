package com.card.learn.module.ops.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 频控状态视图（v3.1）
 */
@Data
public class RateLimitStatusVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int limitPerMinute;
    private int windowSeconds;
    private int blockedLast1Hour;
    private long failOpenTotal;
    private List<String> protectedPaths = new ArrayList<String>();
}
