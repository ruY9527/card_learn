import DOMPurify from 'dompurify'
import { marked } from 'marked'
import katex from 'katex'

/**
 * 统一的 Markdown + LaTeX 安全渲染器。
 * 所有 v-html 内容必须先经此函数：marked 解析 → KaTeX 公式还原 → DOMPurify 清洗，
 * 杜绝存储型 XSS（用户卡片正文 / 审核内容不可信）。
 */
export function renderSafeMarkdown(source: string | null | undefined): string {
  if (!source) return ''

  const formulas: string[] = []
  // 先抽出 LaTeX 公式（块级 $$..$$ 与行内 $..$），避免被 Markdown 解析破坏
  let text = String(source).replace(/\$\$([\s\S]+?)\$\$/g, (_m, expr: string) => {
    formulas.push(katex.renderToString(expr.trim(), { displayMode: true, throwOnError: false }))
    return `\u0000MF${formulas.length - 1}\u0000`
  })
  text = text.replace(/\$([^$\n]+?)\$/g, (_m, expr: string) => {
    formulas.push(katex.renderToString(expr.trim(), { displayMode: false, throwOnError: false }))
    return `\u0000MF${formulas.length - 1}\u0000`
  })

  let html = String(marked.parse(text, { breaks: true, gfm: true }))

  // 还原公式（KaTeX 输出为 span 结构，DOMPurify 清洗后仍保留）
  html = html.replace(/\u0000MF(\d+)\u0000/g, (_m, idx: string) => formulas[Number(idx)] || '')

  return DOMPurify.sanitize(html)
}

/** 仅做纯文本安全转义（不解析 Markdown），用于不需要富文本的场景 */
export function sanitizeHtml(html: string): string {
  return DOMPurify.sanitize(html)
}

/**
 * v1.6 挖空卡渲染：
 * 1) 先用占位符保护 $$...$$ / $...$ 公式，避免 LaTeX 中的双大括号被误伤；
 * 2) 将 {{cN::答案::提示}} / {{答案}} 转为可点击的 span.cloze-blank；
 * 3) 统一走 renderSafeMarkdown 的 marked → KaTeX → DOMPurify 链路，保持 XSS 防护。
 */
export function renderClozeMarkdown(
  markdown: string | null | undefined,
  revealedIndexes: Set<number> = new Set<number>(),
  revealAll = false
): string {
  if (!markdown) return ''

  const formulas: string[] = []
  let text = String(markdown)
  text = text.replace(/\$\$([\s\S]+?)\$\$/g, (_m, expr: string) => {
    formulas.push(`$$${expr}$$`)
    return `\u0000CZMF${formulas.length - 1}\u0000`
  })
  text = text.replace(/\$([^$\n]+?)\$/g, (_m, expr: string) => {
    formulas.push(`$${expr}$`)
    return `\u0000CZMF${formulas.length - 1}\u0000`
  })

  let blankIndex = 0
  text = text.replace(
    /\{\{\s*(?:(c\d+)\s*::\s*)?([^{}]+?)(?:\s*::\s*([^{}]*?))?\s*\}\}/g,
    (_m, _key: string | undefined, answer: string, hint: string | undefined) => {
      const idx = blankIndex++
      const shown = revealAll || revealedIndexes.has(idx)
      const label = shown ? escapeInline(answer.trim()) : hint?.trim()
        ? `[${escapeInline(hint.trim())}]`
        : '[___]'
      const state = shown ? ' revealed' : ''
      return `<span class="cloze-blank${state}" data-cloze-idx="${idx}">${label}</span>`
    }
  )

  text = text.replace(/\u0000CZMF(\d+)\u0000/g, (_m, idx: string) => formulas[Number(idx)] || '')
  return renderSafeMarkdown(text)
}

/** 判断内容是否包含挖空语法（LaTeX 区间之外的） */
export function hasCloze(markdown: string | null | undefined): boolean {
  if (!markdown) return false
  const masked = String(markdown).replace(/\$\$[\s\S]+?\$\$/g, '').replace(/\$[^$\n]+?\$/g, '')
  return /\{\{[^{}]+\}\}/.test(masked)
}

/** 挖空答案/提示的轻量转义，防止尖括号破坏 span 结构 */
function escapeInline(value: string): string {
  return value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;')
}
