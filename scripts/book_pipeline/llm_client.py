"""OpenAI 兼容异步 LLM 客户端：限流、指数退避重试、JSON 纠错、Token 统计。"""

from __future__ import annotations

import asyncio
import json
import logging
import re
from dataclasses import dataclass, field
from typing import Any, Iterable

from tenacity import (
    AsyncRetrying,
    retry_if_exception_type,
    stop_after_attempt,
    wait_exponential,
)

from .config import LLMConfig

logger = logging.getLogger(__name__)


@dataclass
class TokenStats:
    """累计 Prompt/Completion Token 消耗。"""
    prompt_tokens: int = 0
    completion_tokens: int = 0
    total_tokens: int = 0
    calls: int = 0

    def add(self, usage: Any | None) -> None:
        if usage is None:
            return
        pt = getattr(usage, "prompt_tokens", 0) or 0
        ct = getattr(usage, "completion_tokens", 0) or 0
        tt = getattr(usage, "total_tokens", 0) or (pt + ct)
        self.prompt_tokens += int(pt)
        self.completion_tokens += int(ct)
        self.total_tokens += int(tt)
        self.calls += 1

    def as_dict(self) -> dict[str, int]:
        return {
            "prompt_tokens": self.prompt_tokens,
            "completion_tokens": self.completion_tokens,
            "total_tokens": self.total_tokens,
            "calls": self.calls,
        }


class JSONParseError(ValueError):
    """LLM 输出无法解析为合法 JSON。"""


def extract_json(text: str) -> Any:
    """从可能带 Markdown 代码块/前后缀的文本中提取首个完整 JSON 值。

    依次尝试：整体解析 -> ```json 代码块 -> 首个 { 或 [ 到匹配结尾。
    """
    if text is None:
        raise JSONParseError("空输出")
    raw = text.strip()
    if not raw:
        raise JSONParseError("空输出")

    # 去掉 Markdown 代码块围栏
    fence = re.search(r"```(?:json|JSON)?\s*(.*?)\s*```", raw, re.DOTALL)
    candidates: list[str] = [raw]
    if fence:
        candidates.insert(0, fence.group(1).strip())

    for cand in candidates:
        try:
            return json.loads(cand)
        except (json.JSONDecodeError, TypeError):
            pass

    # 截取首个 JSON 结构（支持嵌套，按括号计数，忽略字符串内的括号）
    for start_char, close_char in (("{", "}"), ("[", "]")):
        start = raw.find(start_char)
        if start == -1:
            continue
        depth = 0
        in_str = False
        escape = False
        for i in range(start, len(raw)):
            ch = raw[i]
            if escape:
                escape = False
                continue
            if ch == "\\" and in_str:
                escape = True
                continue
            if ch == '"':
                in_str = not in_str
                continue
            if in_str:
                continue
            if ch == start_char:
                depth += 1
            elif ch == close_char:
                depth -= 1
                if depth == 0:
                    snippet = raw[start:i + 1]
                    try:
                        return json.loads(snippet)
                    except json.JSONDecodeError:
                        break
    raise JSONParseError(f"无法从输出提取 JSON：{raw[:200]}")


class LLMClient:
    """统一异步 LLM 客户端。

    通过 ``client`` 参数可注入任意实现了 ``chat.completions.create`` 的对象
    （测试中使用 Mock），不影响 Token 统计与 JSON 纠错逻辑。
    """

    def __init__(
        self,
        config: LLMConfig | None = None,
        client: Any | None = None,
        model: str | None = None,
    ) -> None:
        self.config = config or LLMConfig.from_env()
        self.token_stats = TokenStats()
        self._semaphore = asyncio.Semaphore(self.config.concurrency)
        self._client = client
        self._owns_client = client is None
        self.default_model = model or self.config.model_extract
        if self._client is None:
            try:
                from openai import AsyncOpenAI
            except ImportError as exc:  # pragma: no cover - 依赖缺失路径
                raise RuntimeError("需要安装 openai：pip install openai") from exc
            self._client = AsyncOpenAI(
                base_url=self.config.base_url or None,
                api_key=self.config.api_key or "EMPTY",
                timeout=float(self.config.timeout),
            )

    # ---------- 底层调用 ----------
    async def _raw_chat(
        self,
        messages: list[dict[str, Any]],
        model: str | None = None,
        temperature: float = 0.2,
        max_tokens: int | None = None,
        response_format: dict[str, Any] | None = None,
    ) -> Any:
        """带信号量与指数退避重试的原始 chat.completions 调用。"""
        kwargs: dict[str, Any] = {
            "model": model or self.default_model,
            "messages": messages,
            "temperature": temperature,
        }
        if max_tokens is not None:
            kwargs["max_tokens"] = max_tokens
        if response_format is not None:
            kwargs["response_format"] = response_format

        last_exc: Exception | None = None
        async with self._semaphore:
            async for attempt in AsyncRetrying(
                stop=stop_after_attempt(self.config.max_retries),
                wait=wait_exponential(
                    multiplier=self.config.retry_min_wait,
                    max=self.config.retry_max_wait,
                ),
                retry=retry_if_exception_type(Exception),
                reraise=False,
            ):
                with attempt:
                    try:
                        resp = await self._client.chat.completions.create(**kwargs)
                        self.token_stats.add(getattr(resp, "usage", None))
                        return resp
                    except Exception as exc:  # noqa: BLE001 - 统一退避重试
                        last_exc = exc
                        logger.warning(
                            "LLM 调用失败（第 %s 次）：%s", attempt.retry_state.attempt_number, exc
                        )
                        raise
        raise RuntimeError(f"LLM 调用重试耗尽：{last_exc}")

    @staticmethod
    def _text_of(resp: Any) -> str:
        try:
            content = resp.choices[0].message.content
        except (AttributeError, IndexError, KeyError, TypeError):
            content = None
        if content is None and isinstance(resp, dict):
            try:
                content = resp["choices"][0]["message"]["content"]
            except (KeyError, IndexError, TypeError):
                content = None
        return content or ""

    # ---------- 公开 API ----------
    async def chat(
        self,
        messages: list[dict[str, Any]],
        model: str | None = None,
        temperature: float = 0.2,
        max_tokens: int | None = None,
    ) -> str:
        resp = await self._raw_chat(messages, model=model, temperature=temperature, max_tokens=max_tokens)
        return self._text_of(resp)

    async def chat_json(
        self,
        prompt: str,
        model: str | None = None,
        system: str = "你是严格的 JSON 输出助手，只输出合法 JSON，不要任何解释。",
        temperature: float = 0.1,
        expect: type | None = None,
    ) -> Any:
        """调用 LLM 并解析 JSON；解析失败时自动带错误反馈重试修复。"""
        messages = [
            {"role": "system", "content": system},
            {"role": "user", "content": prompt},
        ]
        last_error: Exception | None = None
        for attempt_no in range(self.config.json_repair_retries + 1):
            text = await self.chat(messages, model=model, temperature=temperature)
            try:
                data = extract_json(text)
                if expect is not None and not isinstance(data, expect):
                    raise JSONParseError(f"期望 {expect.__name__}，实际 {type(data).__name__}")
                return data
            except JSONParseError as exc:
                last_error = exc
                logger.warning("JSON 解析失败（第 %s 次）：%s", attempt_no + 1, exc)
                messages = [
                    {"role": "system", "content": system},
                    {"role": "user", "content": prompt},
                    {"role": "assistant", "content": text},
                    {
                        "role": "user",
                        "content": (
                            f"上面的输出不是合法 JSON（错误：{exc}）。"
                            "请只重新输出修正后的合法 JSON，不要任何解释文字或代码块标记。"
                        ),
                    },
                ]
        raise JSONParseError(f"JSON 纠错重试耗尽：{last_error}")

    async def chat_vision(
        self,
        prompt: str,
        image_path: str,
        model: str | None = None,
    ) -> str:
        """VLM 模式：将单页图片编码为 data URL 传给多模态模型。"""
        import base64
        import mimetypes
        from pathlib import Path

        path = Path(image_path)
        if not path.exists():
            raise FileNotFoundError(f"页图不存在：{image_path}")
        mime = mimetypes.guess_type(path.name)[0] or "image/png"
        b64 = base64.b64encode(path.read_bytes()).decode("ascii")
        messages = [{
            "role": "user",
            "content": [
                {"type": "text", "text": prompt},
                {"type": "image_url", "image_url": {"url": f"data:{mime};base64,{b64}"}},
            ],
        }]
        return await self.chat(messages, model=model or self.config.model_vlm)

    async def embed(self, texts: Iterable[str], model: str | None = None) -> list[list[float]]:
        """调用 Embedding 接口；未配置模型时抛出 RuntimeError 由调用方降级。"""
        embed_model = model or self.config.model_embedding
        if not embed_model:
            raise RuntimeError("未配置 EMBEDDING_MODEL")
        items = list(texts)
        if not items:
            return []
        resp = await self._client.embeddings.create(model=embed_model, input=items)
        return [list(getattr(d, "embedding", d.get("embedding", []))) for d in resp.data]

    @staticmethod
    def render_prompt(template: str, **kwargs: Any) -> str:
        """渲染提示词模板：仅替换已知占位符，缺失的填空字符串。"""
        out = template
        for key, value in kwargs.items():
            out = out.replace("{" + key + "}", str(value) if value is not None else "")
        # 转义的 {{ }} 还原为 { }
        out = out.replace("{{", "{").replace("}}", "}")
        return out
