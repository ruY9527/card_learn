// components/markdown-render/markdown-render.js
/**
 * 轻量 Markdown 渲染组件（原生小程序 rich-text nodes 实现）
 *
 * 支持：标题(#)、粗体、斜体、行内代码、代码块、
 *       无序/有序列表、引用(>)、链接、段落与换行。
 *
 * LaTeX：小程序原生 rich-text 无法真正排版 LaTeX 公式。本组件把 $...$ / $$...$$
 *        渲染成带样式的占位文本（显示 [公式] 与原始表达式），保证内容不丢失。
 *        若后续接入 mp-html（含 latex 插件）或 towxml，可替换本组件的 render() 实现，
 *        无需改动调用方（对外 props 保持 content 不变）。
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

// ---------- 行内解析：返回 rich-text 节点数组 ----------
const findClose = (text, start, delim) => text.indexOf(delim, start)

const parseInline = (text) => {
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

    // LaTeX 占位：$...$ 或 $$...$$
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
          children: parseInline(text.slice(start, closeIdx))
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
          children: parseInline(text.slice(start, closeIdx))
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
            children: parseInline(text.slice(i + 1, closeBracket))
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

const renderMarkdown = (content) => {
  // 兼容历史数据里以字面量 \n 存储的内容
  const normalized = String(content == null ? '' : content).replace(/\\n/g, '\n')
  const lines = normalized.split('\n')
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
        children: parseInline(heading[2])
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
          children: parseInline(itemText)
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
        children: parseInline(quoteLines.join('\n'))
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
      children: parseInline(paraLines.join('\n'))
    })
  }

  return nodes
}

Component({
  properties: {
    content: {
      type: String,
      value: ''
    }
  },

  data: {
    nodes: []
  },

  observers: {
    'content': function (content) {
      this.setData({ nodes: renderMarkdown(content) })
    }
  },

  lifetimes: {
    attached() {
      this.setData({ nodes: renderMarkdown(this.properties.content) })
    }
  }
})
