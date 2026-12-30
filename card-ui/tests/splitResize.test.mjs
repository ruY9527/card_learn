import test from 'node:test'
import assert from 'node:assert/strict'
import {
  SPLIT_PERCENT_DEFAULT,
  SPLIT_PERCENT_MAX,
  SPLIT_PERCENT_MIN,
  buildSplitGridTemplate,
  clampSplitPercent,
  isIframeFriendlyUrl,
  matchSplitRatioKey,
  resolveDefaultPaneMode
} from '../src/utils/cardResourceFormat.ts'

test('clampSplitPercent clamps out-of-range and non-finite inputs safely', () => {
  assert.equal(clampSplitPercent(10), SPLIT_PERCENT_MIN)
  assert.equal(clampSplitPercent(95), SPLIT_PERCENT_MAX)
  assert.equal(clampSplitPercent(Number.NaN), SPLIT_PERCENT_DEFAULT)
  assert.equal(clampSplitPercent(56.74), 56.7)
})

test('buildSplitGridTemplate formats 3-track grid with 12px center resize handle', () => {
  assert.equal(buildSplitGridTemplate(60), 'minmax(0, 60fr) 12px minmax(0, 40fr)')
  assert.equal(buildSplitGridTemplate(35.5), 'minmax(0, 35.5fr) 12px minmax(0, 64.5fr)')
})

test('matchSplitRatioKey detects presets within 1% tolerance and clears on custom ratios', () => {
  assert.equal(matchSplitRatioKey(60), '60-40')
  assert.equal(matchSplitRatioKey(50.6), '50-50')
  assert.equal(matchSplitRatioKey(39.4), '40-60')
  assert.equal(matchSplitRatioKey(66), '')
})

test('isIframeFriendlyUrl allows verified CN embeddable docs and rejects restricted hosts', () => {
  assert.equal(isIframeFriendlyUrl('https://oi-wiki.org/basic/complexity/'), true)
  assert.equal(isIframeFriendlyUrl('https://www.xiaolincoding.com/os/'), true)
  assert.equal(isIframeFriendlyUrl('https://www.runoob.com/data-structures/data-structures-tutorial.html'), true)
  assert.equal(isIframeFriendlyUrl('https://www.yixue.com/%E5%BF%83%E5%8A%9B%E8%A1%B0%E7%AB%AD'), true)
  assert.equal(isIframeFriendlyUrl('https://www.hello-algo.com/chapter_sorting/quick_sort/'), false)
  assert.equal(isIframeFriendlyUrl('https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Overview'), false)
  assert.equal(isIframeFriendlyUrl('https://search.bilibili.com/all?keyword=408'), false)
})

test('resolveDefaultPaneMode prioritizes embedUrl and friendly hosts, falls back to reader for restricted sites', () => {
  assert.equal(
    resolveDefaultPaneMode({
      url: 'https://www.bilibili.com/video/BV1b7411N798?p=6',
      embedUrl: 'https://player.bilibili.com/player.html?bvid=BV1b7411N798&p=6',
      platform: 'BILIBILI',
      extractedSummary: '视频要点'
    }),
    'embed'
  )
  assert.equal(
    resolveDefaultPaneMode({
      url: 'https://oi-wiki.org/basic/quick-sort/',
      platform: 'DOCS',
      extractedSummary: '快排要点'
    }),
    'embed'
  )
  assert.equal(
    resolveDefaultPaneMode({
      url: 'https://www.hello-algo.com/chapter_sorting/quick_sort/',
      platform: 'DOCS',
      extractedSummary: '快排要点'
    }),
    'reader'
  )
  assert.equal(
    resolveDefaultPaneMode({
      url: 'https://search.bilibili.com/all?keyword=308',
      platform: 'BILIBILI',
      extractedSummary: '视频要点'
    }),
    'reader'
  )
})
