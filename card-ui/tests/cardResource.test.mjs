import test from 'node:test'
import assert from 'node:assert/strict'
import { transformSync } from 'esbuild'
import { readFileSync } from 'node:fs'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const fmtPath = resolve(__dirname, '../src/utils/cardResourceFormat.ts')
const source = readFileSync(fmtPath, 'utf-8')
const { code } = transformSync(source, { loader: 'ts', format: 'esm' })
const {
  formatResourceTimestamp,
  resourceTypeLabel,
  platformLabel,
  resolveDefaultPaneMode,
  SPLIT_RATIO_GRID_MAP
} = await import(
  `data:text/javascript;base64,${Buffer.from(code).toString('base64')}`
)

test('formatResourceTimestamp formats seconds into mm:ss and hh:mm:ss', () => {
  assert.equal(formatResourceTimestamp(null), '')
  assert.equal(formatResourceTimestamp(0), '')
  assert.equal(formatResourceTimestamp(75), '01:15')
  assert.equal(formatResourceTimestamp(3665), '1:01:05')
})

test('resourceTypeLabel maps ARTICLE/VIDEO/DOC accurately', () => {
  assert.equal(resourceTypeLabel('VIDEO'), '视频')
  assert.equal(resourceTypeLabel('doc'), '文档')
  assert.equal(resourceTypeLabel('ARTICLE'), '文章')
  assert.equal(resourceTypeLabel(undefined), '文章')
})

test('platformLabel maps known platforms and preserves unknown names', () => {
  assert.equal(platformLabel('BILIBILI'), 'B站')
  assert.equal(platformLabel('youtube'), 'YouTube')
  assert.equal(platformLabel('ZHIHU'), '知乎')
  assert.equal(platformLabel('WEB'), '网页')
  assert.equal(platformLabel('CUSTOM'), 'CUSTOM')
})

test('resolveDefaultPaneMode picks embed for videos/docs and reader for iframe-restricted sites', () => {
  assert.equal(
    resolveDefaultPaneMode({ embedUrl: 'https://player.bilibili.com/player.html?bvid=BV1xx', platform: 'BILIBILI' }),
    'embed'
  )
  assert.equal(
    resolveDefaultPaneMode({ platform: 'ZHIHU', extractedSummary: '知乎摘要正文' }),
    'reader'
  )
  assert.equal(
    resolveDefaultPaneMode({ platform: 'GITHUB', extractedSummary: 'README 摘要' }),
    'reader'
  )
  assert.equal(
    resolveDefaultPaneMode({ platform: 'MDN', url: 'https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Overview', extractedSummary: 'MDN 摘要' }),
    'reader'
  )
  assert.equal(
    resolveDefaultPaneMode({ platform: 'DOCS', url: 'https://oi-wiki.org/basic/complexity/', extractedSummary: 'OI Wiki 摘要' }),
    'embed'
  )
  assert.equal(resolveDefaultPaneMode(null), 'reader')
})

test('SPLIT_RATIO_GRID_MAP defines 6:4, 5:5, and 4:6 layouts', () => {
  assert.ok(SPLIT_RATIO_GRID_MAP['60-40'].includes('6fr'))
  assert.ok(SPLIT_RATIO_GRID_MAP['50-50'].includes('1fr'))
  assert.ok(SPLIT_RATIO_GRID_MAP['40-60'].includes('6fr'))
})
