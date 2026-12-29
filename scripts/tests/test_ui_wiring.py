# -*- coding: utf-8 -*-
"""Regression tests for quality_gate ui-wiring advisory check."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import quality_gate as qg


def test_ui_wiring_is_advisory_and_reports_all_platforms():
    res = qg.check_ui_wiring()
    assert res.name == "ui-wiring"
    assert res.advisory is True
    assert res.passed is True
    assert len(res.details) == 4
    joined = "\n".join(res.details)
    for platform in ("mini", "ios", "android", "harmony"):
        assert platform in joined
    assert "wired 6/6" in joined
