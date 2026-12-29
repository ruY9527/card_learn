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

// hasCloze pure check extracted from safeMarkdown.ts (avoiding DOMPurify browser global in Node)
const safeMdPath = resolve(__dirname, '../src/utils/safeMarkdown.ts')
const safeMdSource = readFileSync(safeMdPath, 'utf-8')
const hasClozeMatch = safeMdSource.match(/export function hasCloze[\s\S]*?\n\}/)
assert.ok(hasClozeMatch, 'hasCloze export should exist in safeMarkdown.ts')
const { code: clozeCode } = transformSync(hasClozeMatch[0], { loader: 'ts', format: 'esm' })
const { hasCloze } = await import(`data:text/javascript;base64,${Buffer.from(clozeCode).toString('base64')}`)

test('flattenTree flattens nested chapter trees in preorder', () => {
  const tree = [
    { id: 1, children: [{ id: 2, children: [{ id: 3 }] }, { id: 4 }] },
    { id: 5 }
  ]
  assert.deepEqual(flattenTree(tree).map((n) => n.id), [1, 2, 3, 4, 5])
  assert.deepEqual(flattenTree([]), [])
})

test('getDifficultyTagType maps levels 1..5 to semantic tag types', () => {
  assert.equal(getDifficultyTagType(1), 'success')
  assert.equal(getDifficultyTagType(2), 'success')
  assert.equal(getDifficultyTagType(3), 'warning')
  assert.equal(getDifficultyTagType(4), 'danger')
  assert.equal(getDifficultyTagType(5), 'danger')
})

test('hasCloze detects cloze blanks outside LaTeX math', () => {
  assert.equal(hasCloze('TCP 三次握手建立在 {{c1::面向连接}} 基础上'), true)
  assert.equal(hasCloze('简单填空 {{答案}}'), true)
  assert.equal(hasCloze('普通公式 $\\frac{{1}}{{2}}$ 不应误判'), false)
  assert.equal(hasCloze('块级公式 $$x = {{a}}$$ 不应误判'), false)
  assert.equal(hasCloze(''), false)
  assert.equal(hasCloze(null), false)
})
