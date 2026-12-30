package com.card.learn.module.community;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.community.controller.MiniCommentController;
import com.card.learn.module.community.service.IBizCardCommentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MiniCommentController 笔记编辑体兼容性测试
 */
class MiniCommentControllerNoteTest {

    @Test
    void editNoteSupportsJsonObjectJsonStringAndPlainText() {
        IBizCardCommentService commentService = mock(IBizCardCommentService.class);
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        when(securityUtils.getCurrentUserId()).thenReturn(42L);
        MiniCommentController controller = new MiniCommentController(commentService, securityUtils, new ObjectMapper());

        controller.editNote(10L, null, "{\"content\":\"**易错点**：注意边界条件\"}");
        verify(commentService).editNote(10L, 42L, "**易错点**：注意边界条件");

        controller.editNote(11L, null, "\"纯JSON字符串笔记\"");
        verify(commentService).editNote(11L, 42L, "纯JSON字符串笔记");

        controller.editNote(12L, null, "旧版纯文本笔记内容");
        verify(commentService).editNote(12L, 42L, "旧版纯文本笔记内容");

        assertThrows(BusinessException.class, () -> controller.editNote(13L, null, "{\"content\":\"   \"}"));
    }
}
