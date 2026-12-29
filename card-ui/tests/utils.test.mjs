import test from 'node:test'
import assert from 'node:assert/strict'
import { transformSync } from 'esbuild'
import { readFileSync } from 'node:fs'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const helpersPath = resolve(__dirname, '../src/utils/commonHelpers.ts')
const source = readFileSync(helpersPath, 'utf-8')
const { code } = transformSync(source, { loader: 'ts', format: 'esm' })
const dataUrl = `data:text/javascript;base64,${Buffer.from(code).toString('base64')}`
const { flattenTree, getDifficultyTagType } = await import(dataUrl)

// Pure helpers extracted from safeMarkdown.ts (avoiding DOMPurify browser global in Node)
const safeMdPath = resolve(__dirname, '../src/utils/safeMarkdown.ts')
const safeMdSource = readFileSync(safeMdPath, 'utf-8')
const hasClozeMatch = safeMdSource.match(/export function hasCloze[\s\S]*?\n\}/)
const escapeInlineMatch = safeMdSource.match(/function escapeInline[\s\S]*?\n\}/)
assert.ok(hasClozeMatch, 'hasCloze export should exist in safeMarkdown.ts')
assert.ok(escapeInlineMatch, 'escapeInline helper should exist in safeMarkdown.ts')
const { code: clozeCode } = transformSync(
  `${hasClozeMatch[0]}\nexport ${escapeInlineMatch[0]}`,
  { loader: 'ts', format: 'esm' }
)
const { hasCloze, escapeInline } = await import(
  `data:text/javascript;base64,${Buffer.from(clozeCode).toString('base64')}`
)

test('flattenTree flattens nested chapter trees in preorder', () => {
  const tree = [
    { id: 1, children: [{ id: 2, children: [{ id: 3 }] }, { id: 4 }] },
    { id: 5 }
  ]
  assert.deepEqual(flattenTree(tree).map((n) => n.id), [1, 2, 3, 4, 5])
})

test('flattenTree handles empty and null-like inputs safely', () => {
  assert.deepEqual(flattenTree([]), [])
  assert.deepEqual(flattenTree(null), [])
  assert.deepEqual(flattenTree(undefined), [])
})

test('flattenTree preserves nodes with empty children array', () => {
  const tree = [{ id: 10, children: [] }, { id: 20 }]
  assert.deepEqual(flattenTree(tree).map((n) => n.id), [10, 20])
})

test('getDifficultyTagType maps easy levels (<=2) to success', () => {
  assert.equal(getDifficultyTagType(0), 'success')
  assert.equal(getDifficultyTagType(1), 'success')
  assert.equal(getDifficultyTagType(2), 'success')
})

test('getDifficultyTagType maps medium level (3) to warning', () => {
  assert.equal(getDifficultyTagType(3), 'warning')
})

test('getDifficultyTagType maps hard levels (>=4) to danger', () => {
  assert.equal(getDifficultyTagType(4), 'danger')
  assert.equal(getDifficultyTagType(5), 'danger')
  assert.equal(getDifficultyTagType(99), 'danger')
})

test('hasCloze detects Anki cN cloze syntax', () => {
  assert.equal(hasCloze('TCP 三次握手建立在 {{c1::面向连接}} 基础上'), true)
  assert.equal(hasCloze('{{c2::拥塞控制::提示}} 是传输层核心'), true)
})

test('hasCloze detects simple double-brace cloze syntax', () => {
  assert.equal(hasCloze('简单填空 {{答案}}'), true)
})

test('hasCloze ignores braces inside inline LaTeX formulas', () => {
  assert.equal(hasCloze('普通公式 $\\frac{{1}}{{2}}$ 不应误判'), false)
  assert.equal(hasCloze('集合 $A = {{1, 2}}$ 不是挖空'), false)
})

test('hasCloze ignores braces inside block LaTeX formulas', () => {
  assert.equal(hasCloze('块级公式 $$x = {{a}}$$ 不应误判'), false)
  assert.equal(hasCloze('$$\\begin{matrix}{{a}}&{{b}}\\end{matrix}$$'), false)
})

test('hasCloze handles mixed LaTeX and real cloze correctly', () => {
  assert.equal(hasCloze('复杂度为 $O({{n}})$ 且采用 {{c1::分治}} 策略'), true)
  assert.equal(hasCloze(''), false)
  assert.equal(hasCloze(null), false)
  assert.equal(hasCloze(undefined), false)
})

test('escapeInline neutralizes HTML special characters', () => {
  assert.equal(
    escapeInline('<script>alert("x")</script> & y'),
    '&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt; &amp; y'
  )
  assert.equal(escapeInline('plain text 123'), 'plain text 123')
})
