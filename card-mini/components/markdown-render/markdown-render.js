// components/markdown-render/markdown-render.js
/**
 * 轻量 Markdown 渲染组件（原生小程序 rich-text nodes 实现）
 *
 * 支持：标题(#)、粗体、斜体、行内代码、代码块、
 *       无序/有序列表、引用(>)、链接、段落与换行。
 *
 * LaTeX：小程序原生 rich-text 无法真正排版 LaTeX 公式。本组件把 $...$ / $$...$$
 *        渲染成带样式的占位文本（显示 [公式] 与原始表达式），保证内容不丢失。
 *        v1.6 起：先于挖空语法抽取 LaTeX，确保 {{c1::\frac{a}{b}}} 中的单层大括号不被误伤。
 *
 * Cloze（v1.6）：
 *        clozeMode=true 时，{{c1::答案}} / {{c1::答案::提示}} / {{答案}} 渲染为高亮胶囊；
 *        revealed=false 显示 [提示] 或 [点击查看]，revealed=true 显示高亮答案。
 *        卡片页翻转或点击「揭晓」后切换 revealed。
 *
 * 视觉规范（与 app.wxss Design Tokens 对齐）：
 *        正文 30rpx / 行高 1.75 / #252936（比纯黑更护眼）
 *        行内代码 #EEF1FF 底 + #3B4CD9 字
 *        代码块 #F6F8FC 底 + 左侧 6rpx #4F63F0 竖条 + 等宽字体
 *        引用块 #F7F8FC 底 + 左侧 6rpx #4F63F0 竖条
 *        标题 #1A1D26 加粗，公式与高亮词 #4F63F0
 */

// ---------- 统一色板（避免散落魔法值） ----------
const INK = '#1A1D26'
const BODY = '#252936'
const MUTED = '#525866'
const BRAND = '#4F63F0'
const BRAND_STRONG = '#3B4CD9'
const BRAND_SOFT = '#EEF1FF'
const SUBTLE = '#F6F8FC'
const QUOTE_BG = '#F7F8FC'
const HAIRLINE = 'rgba(26,29,38,0.06)'
const MONO = "ui-monospace,'SF Mono',Menlo,Consolas,monospace"
const CLOZE_OK = '#1E9B58'
const CLOZE_OK_SOFT = 'rgba(34,168,97,0.12)'

// 控制字符：作为 LaTeX / Cloze 占位符的定界符，避免与正文冲突
const TOKEN = '\u0001'

/**
 * 一次性抽取 LaTeX 与挖空片段，替换为占位符。
 * 正则交替顺序：块公式 → 行内公式 → 挖空（双大括号）。
 * 挖空的答案/提示内部禁止出现单层大括号，与后端 ClozeSyntaxUtil 保持一致。
 */
const extractTokens = (content, clozeMode, revealed) => {
  const latex = []
  const clozes = []
  const source = String(content == null ? '' : content).replace(/\\n/g, '\n')
  const pattern = /\$\$([\s\S]+?)\$\$|\$([^$\n]+?)\$|\{\{\s*(?:(?:c\d+)\s*::\s*)?([^{}]+?)(?:\s*::\s*([^{}]*?))?\s*\}\}/g
  const text = source.replace(pattern, (match, blockExpr, inlineExpr, answer, hint) => {
    if (blockExpr !== undefined || inlineExpr !== undefined) {
      const expr = (blockExpr !== undefined ? blockExpr : inlineExpr).trim()
      const idx = latex.push({ expr, display: blockExpr !== undefined }) - 1
      return TOKEN + 'L' + idx + TOKEN
    }
    // clozeMode=false 时把挖空按普通文本原样输出，避免教育卡片被意外遮挡
    if (!clozeMode) return match
    const resolvedAnswer = String(answer == null ? '' : answer).trim()
    const resolvedHint = hint == null || hint === undefined ? '' : String(hint).trim()
    const idx = clozes.push({ answer: resolvedAnswer, hint: resolvedHint }) - 1
    return TOKEN + 'C' + idx + TOKEN
  })
  return { text, latex, clozes, revealed: !!revealed }
}

// ---------- 行内解析：返回 rich-text 节点数组 ----------
const findClose = (text, start, delim) => text.indexOf(delim, start)

const parseInline = (text, ctx) => {
  const nodes = []
  let buf = ''
  const flush = () => {
    if (buf.length > 0) {
      nodes.push({ type: 'text', text: buf })
      buf = ''
    }
  }

  let i = 0
  while (i < text.length) {
    const ch = text[i]

    // v1.6 占位符：LaTeX(L) / Cloze(C)
    if (ch === TOKEN) {
      const end = text.indexOf(TOKEN, i + 1)
      if (end > i) {
        const token = text.slice(i + 1, end)
        const type = token.charAt(0)
        const idx = parseInt(token.slice(1), 10)
        if (type === 'L' && ctx.latex[idx]) {
          flush()
          const item = ctx.latex[idx]
          nodes.push({
            type: 'node',
            name: 'text',
            attrs: {
              class: 'md-latex',
              style: `color:${BRAND};font-style:italic;background:${BRAND_SOFT};padding:2rpx 8rpx;border-radius:6rpx;`
            },
            children: [{ type: 'text', text: (item.display ? '[公式] ' : '[公式]') + item.expr }]
          })
          i = end + 1
          continue
        }
        if (type === 'C' && ctx.clozes[idx]) {
          flush()
          const blank = ctx.clozes[idx]
          const shown = ctx.revealed
          const label = shown
            ? blank.answer
            : (blank.hint ? '[' + blank.hint + ']' : '[点击查看]')
          nodes.push({
            type: 'node',
            name: 'text',
            attrs: {
              class: 'md-cloze' + (shown ? ' is-revealed' : ''),
              style: shown
                ? `color:${CLOZE_OK};background:${CLOZE_OK_SOFT};padding:2rpx 12rpx;border-radius:8rpx;font-weight:600;`
                : `color:${BRAND};background:${BRAND_SOFT};padding:2rpx 12rpx;border-radius:8rpx;font-weight:600;`
            },
            children: [{ type: 'text', text: label }]
          })
          i = end + 1
          continue
        }
      }
    }

    // LaTeX 兜底（未经过 extractTokens 的直连调用）
    if (ch === '$') {
      const isDouble = text[i + 1] === '$'
      const delim = isDouble ? '$$' : '$'
      const start = i + delim.length
      const closeIdx = findClose(text, start, delim)
      if (closeIdx > start) {
        flush()
        const expr = text.slice(start, closeIdx).trim()
        nodes.push({
          type: 'node',
          name: 'text',
          attrs: {
            class: 'md-latex',
            style: `color:${BRAND};font-style:italic;background:${BRAND_SOFT};padding:2rpx 8rpx;border-radius:6rpx;`
          },
          children: [{ type: 'text', text: (isDouble ? '[公式] ' : '[公式]') + expr }]
        })
        i = closeIdx + delim.length
        continue
      }
    }

    // 粗体 **...** 或 __...__
    if ((ch === '*' && text[i + 1] === '*') || (ch === '_' && text[i + 1] === '_')) {
      const delim = ch + ch
      const start = i + 2
      const closeIdx = findClose(text, start, delim)
      if (closeIdx > start) {
        flush()
        nodes.push({
          type: 'node',
          name: 'text',
          attrs: { style: `font-weight:700;color:${INK};` },
          children: parseInline(text.slice(start, closeIdx), ctx)
        })
        i = closeIdx + 2
        continue
      }
    }

    // 斜体 *...* 或 _..._
    if (ch === '*' || ch === '_') {
      const start = i + 1
      const closeIdx = findClose(text, start, ch)
      if (closeIdx > start) {
        flush()
        nodes.push({
          type: 'node',
          name: 'text',
          attrs: { style: 'font-style:italic;' },
          children: parseInline(text.slice(start, closeIdx), ctx)
        })
        i = closeIdx + 1
        continue
      }
    }

    // 行内代码 `...`
    if (ch === '`') {
      const start = i + 1
      const closeIdx = findClose(text, start, '`')
      if (closeIdx > start) {
        flush()
        nodes.push({
          type: 'node',
          name: 'text',
          attrs: {
            class: 'md-code',
            style: `background:${BRAND_SOFT};color:${BRAND_STRONG};padding:2rpx 10rpx;border-radius:6rpx;font-family:${MONO};font-size:26rpx;`
          },
          children: [{ type: 'text', text: text.slice(start, closeIdx) }]
        })
        i = closeIdx + 1
        continue
      }
    }

    // 链接 [text](url)
    if (ch === '[') {
      const closeBracket = text.indexOf(']', i + 1)
      if (closeBracket > i + 1 && text[closeBracket + 1] === '(') {
        const closeParen = text.indexOf(')', closeBracket + 2)
        if (closeParen > closeBracket + 2) {
          flush()
          nodes.push({
            type: 'node',
            name: 'a',
            attrs: { href: text.slice(closeBracket + 2, closeParen), style: `color:${BRAND};` },
            children: parseInline(text.slice(i + 1, closeBracket), ctx)
          })
          i = closeParen + 1
          continue
        }
      }
    }

    buf += ch
    i++
  }
  flush()
  return nodes
}

// ---------- 块级解析 ----------
const isBlockStart = (line) =>
  /^\s*(#{1,6}\s|```|[*+-]\s|\d+\.\s|>\s?)/.test(line)

const renderMarkdown = (content, clozeMode, revealed) => {
  const ctx = extractTokens(content, clozeMode, revealed)
  const lines = ctx.text.split('\n')
  const nodes = []
  let i = 0

  while (i < lines.length) {
    const line = lines[i]

    // 空行
    if (!line.trim()) {
      i++
      continue
    }

    // 代码块 ```
    if (/^\s*```/.test(line)) {
      const codeLines = []
      i++
      while (i < lines.length && !/^\s*```/.test(lines[i])) {
        codeLines.push(lines[i])
        i++
      }
      if (i < lines.length) i++ // 跳过结束 ```
      nodes.push({
        type: 'node',
        name: 'view',
        attrs: {
          class: 'md-code-block',
          style: `background:${SUBTLE};border:1rpx solid ${HAIRLINE};border-left:6rpx solid ${BRAND};padding:20rpx 22rpx;border-radius:12rpx;margin:16rpx 0;white-space:pre-wrap;word-break:break-all;font-family:${MONO};font-size:26rpx;line-height:1.7;color:${BODY};`
        },
        children: [{ type: 'text', text: codeLines.join('\n') }]
      })
      continue
    }

    // 标题 # ~ ######
    const heading = line.match(/^\s*(#{1,6})\s+(.*)$/)
    if (heading) {
      const level = heading[1].length
      const size = Math.max(32, 46 - level * 4)
      const marginTop = level === 1 ? 28 : 22
      nodes.push({
        type: 'node',
        name: 'view',
        attrs: {
          class: 'md-h md-h' + level,
          style: `font-size:${size}rpx;font-weight:700;color:${INK};margin:${marginTop}rpx 0 12rpx;line-height:1.45;`
        },
        children: parseInline(heading[2], ctx)
      })
      i++
      continue
    }

    // 列表（- / * / + 或 1. ）
    if (/^\s*([-*+]|\d+\.)\s+/.test(line)) {
      const ordered = /^\s*\d+\./.test(line)
      const items = []
      while (i < lines.length && /^\s*([-*+]|\d+\.)\s+/.test(lines[i])) {
        const itemText = lines[i].replace(/^\s*([-*+]|\d+\.)\s+/, '')
        items.push({
          type: 'node',
          name: 'view',
          attrs: { class: 'md-li', style: `margin:8rpx 0;padding-left:12rpx;color:${BODY};line-height:1.75;` },
          children: parseInline(itemText, ctx)
        })
        i++
      }
      nodes.push({
        type: 'node',
        name: 'view',
        attrs: { class: ordered ? 'md-ol' : 'md-ul', style: 'margin:12rpx 0;padding-left:8rpx;' },
        children: items
      })
      continue
    }

    // 引用 >
    if (/^\s*>\s?/.test(line)) {
      const quoteLines = []
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quoteLines.push(lines[i].replace(/^\s*>\s?/, ''))
        i++
      }
      nodes.push({
        type: 'node',
        name: 'view',
        attrs: {
          class: 'md-quote',
          style: `background:${QUOTE_BG};border-left:6rpx solid ${BRAND};border-radius:0 12rpx 12rpx 0;padding:18rpx 22rpx;margin:16rpx 0;color:${MUTED};`
        },
        children: parseInline(quoteLines.join('\n'), ctx)
      })
      continue
    }

    // 普通段落：连续非块级行合并
    const paraLines = []
    while (i < lines.length && lines[i].trim() && !isBlockStart(lines[i])) {
      paraLines.push(lines[i])
      i++
    }
    if (paraLines.length === 0) {
      // 兜底：防死循环
      paraLines.push(lines[i])
      i++
    }
    nodes.push({
      type: 'node',
      name: 'view',
      attrs: {
        class: 'md-p',
        style: `margin:10rpx 0;white-space:pre-wrap;line-height:1.75;color:${BODY};`
      },
      children: parseInline(paraLines.join('\n'), ctx)
    })
  }

  return nodes
}

Component({
  properties: {
    content: {
      type: String,
      value: ''
    },
    // v1.6：是否启用挖空卡渲染
    clozeMode: {
      type: Boolean,
      value: false
    },
    // v1.6：是否揭晓全部挖空（卡片翻转 / 点击「揭晓」时置 true）
    revealed: {
      type: Boolean,
      value: false
    }
  },

  data: {
    nodes: []
  },

  observers: {
    'content, clozeMode, revealed': function (content, clozeMode, revealed) {
      this.setData({ nodes: renderMarkdown(content, clozeMode, revealed) })
    }
  },

  lifetimes: {
    attached() {
      this.setData({
        nodes: renderMarkdown(this.properties.content, this.properties.clozeMode, this.properties.revealed)
      })
    }
  }
})
