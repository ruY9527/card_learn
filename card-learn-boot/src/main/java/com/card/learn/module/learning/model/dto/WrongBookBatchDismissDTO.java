package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 错题本批量移出请求（v3.8）
 */
@Data
public class WrongBookBatchDismissDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<Long> cardIds;
}
