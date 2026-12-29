# -*- coding: utf-8 -*-
"""Regression tests for v6.1 cross-stage pack support in import_json_cli."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import import_json_cli as cli


def test_stage_pack_preserves_item_subject_ids():
    cards = cli.load_subject_cards("middle")
    assert len(cards) == 15
    assert {c["subject_id"] for c in cards} == {101, 102, 103}


def test_cert_and_general_stage_packs_load_cleanly():
    cert = cli.load_subject_cards("cert")
    general = cli.load_subject_cards("general")
    assert len(cert) == 15 and {c["subject_id"] for c in cert} == {401}
    assert len(general) == 15 and {c["subject_id"] for c in general} == {501}
