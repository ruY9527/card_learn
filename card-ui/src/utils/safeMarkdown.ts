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
