"""pytest 公共配置：确保 book_pipeline 包可导入，并定位仓库根目录。"""

from __future__ import annotations

import sys
from pathlib import Path

import pytest

SCRIPTS_DIR = Path(__file__).resolve().parents[1]
REPO_ROOT = SCRIPTS_DIR.parent
sys.path.insert(0, str(SCRIPTS_DIR))


@pytest.fixture(scope="session")
def repo_root() -> Path:
    return REPO_ROOT


@pytest.fixture(scope="session")
def good_cards_path(repo_root: Path) -> Path:
    return repo_root / "sql" / "json" / "cn" / "network_第一章_概述.json"


@pytest.fixture(scope="session")
def dirty_cards_path(repo_root: Path) -> Path:
    return repo_root / "sql" / "json" / "archive" / "308_raw_drafts" / "nursing_knowledge_points_clean.json"
