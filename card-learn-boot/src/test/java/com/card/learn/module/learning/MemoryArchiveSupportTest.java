package com.card.learn.module.learning;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.learning.backup.MemoryArchiveSupport;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.MemoryArchivePayload;
import com.card.learn.module.learning.backup.MemoryArchiveSupport.ProgressItem;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v2.8 MemoryArchiveSupport 单测：序列化往返、版本校验与数量上限保护
 */
class MemoryArchiveSupportTest {

    private MemoryArchiveSupport support;

    @BeforeEach
    void setUp() {
        support = new MemoryArchiveSupport(new ObjectMapper());
    }

    @Test
    void serializeAndDeserializeRoundTrip() {
        MemoryArchivePayload payload = new MemoryArchivePayload();
        ProgressItem item = new ProgressItem();
        item.setCardId(42L);
        item.setFsrsStability(3.5);
        item.setFsrsDifficulty(5.2);
        item.setFsrsState("REVIEW");
        item.setStatus(2);
        payload.setProgresses(new ArrayList<ProgressItem>(Arrays.asList(item)));
        payload.setFavoriteCardIds(Arrays.asList(42L, 43L));

        String json = support.serialize(payload);
        assertTrue(json.contains("\"schemaVersion\":\"1.0\""));
        MemoryArchivePayload restored = support.deserialize(json);
        assertEquals("1.0", restored.getSchemaVersion());
        assertEquals(1, restored.getProgresses().size());
        assertEquals(3.5, restored.getProgresses().get(0).getFsrsStability());
        assertEquals(2, restored.getFavoriteCardIds().size());
    }

    @Test
    void rejectsUnsupportedSchemaVersion() {
        assertThrows(BusinessException.class, () -> support.deserialize("{\"schemaVersion\":\"9.9\"}"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(BusinessException.class, () -> support.deserialize("{not json"));
    }

    @Test
    void rejectsOversizedProgressList() {
        MemoryArchivePayload payload = new MemoryArchivePayload();
        List<ProgressItem> items = new ArrayList<ProgressItem>();
        for (int i = 0; i < MemoryArchiveSupport.MAX_PROGRESSES + 1; i++) {
            ProgressItem item = new ProgressItem();
            item.setCardId((long) i);
            items.add(item);
        }
        payload.setProgresses(items);
        assertThrows(BusinessException.class, () -> support.serialize(payload));
    }

    @Test
    void rejectsInvalidCardId() {
        MemoryArchivePayload payload = new MemoryArchivePayload();
        payload.setProgresses(new ArrayList<ProgressItem>(Arrays.asList(new ProgressItem())));
        assertThrows(BusinessException.class, () -> support.serialize(payload));
    }
}
