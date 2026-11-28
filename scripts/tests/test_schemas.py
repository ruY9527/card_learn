"""数据契约测试：Pydantic 模型字段与 BizCard 对齐。"""

import json

from book_pipeline.schemas import (
    ChunkOutline,
    FlashCard,
    KnowledgePoint,
    PageRecord,
    QAResult,
    TextChunk,
)


def test_flashcard_to_biz_card_fields():
    card = FlashCard(
        subject_id=7,
        front_content="左心衰竭的典型临床表现有哪些？",
        back_content="呼吸困难、粉红色泡沫痰、两肺底湿啰音。",
        difficulty_level=4,
        audit_status="1",
        tags=["内科护理学", "临床表现"],
    )
    biz = card.to_biz_card()
    assert set(biz.keys()) == {
        "subject_id", "front_content", "back_content", "difficulty_level", "audit_status"
    }
    assert biz["subject_id"] == 7
    assert biz["audit_status"] == "1"
    row = card.to_import_row()
    assert row["tags"] == ["内科护理学", "临床表现"]


def test_flashcard_from_legacy():
    card = FlashCard.from_legacy({
        "subject_id": 1,
        "front_content": "计算机网络的功能有哪些？",
        "back_content": "数据通信、资源共享、分布式处理。",
        "difficulty_level": 2,
    })
    assert card.subject_id == 1
    assert card.difficulty_level == 2
    assert card.audit_status == "0"
    assert len(card.card_id) == 16


def test_page_and_chunk_models():
    page = PageRecord(page_no=1, source="x.md", content="hello")
    assert page.char_count == 5
    chunk = TextChunk(chunk_id="ch_0001", content="abc", chapter_path=["第一章"])
    assert chunk.char_count == 3
    assert chunk.chapter_path_text == "第一章"
    assert "第一章" in chunk.context_block()


def test_outline_and_qa_models():
    outline = ChunkOutline(chunk_id="ch_0001", knowledge_points=[
        KnowledgePoint(point_id="p1", title="测试考点")
    ])
    assert outline.knowledge_points[0].importance == 3
    qa = QAResult(card_id="x", scores={
        "faithfulness": 5, "atomicity": 4, "formatting": 5, "memorability": 4
    })
    assert qa.overall == 4.5
    assert json.loads(qa.model_dump_json())["verdict"] == "pass"
