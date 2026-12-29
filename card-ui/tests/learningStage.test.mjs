import test from 'node:test'
import assert from 'node:assert/strict'
import { transformSync } from 'esbuild'
import { readFileSync } from 'node:fs'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const stagePath = resolve(__dirname, '../src/utils/learningStage.ts')
const source = readFileSync(stagePath, 'utf-8')
const { code } = transformSync(source, { loader: 'ts', format: 'esm' })
const { LEARNING_STAGES, getStageMeta, getStageTagType, getStageHeroSubtitle } = await import(
  `data:text/javascript;base64,${Buffer.from(code).toString('base64')}`
)

test('LEARNING_STAGES defines all 6 ordered stages', () => {
  assert.equal(LEARNING_STAGES.length, 6)
  assert.deepEqual(
    LEARNING_STAGES.map((s) => s.stageCode),
    ['MIDDLE', 'HIGH', 'COLLEGE', 'POSTGRAD', 'CERT', 'GENERAL']
  )
})

test('getStageMeta resolves case-insensitively and defaults to POSTGRAD', () => {
  assert.equal(getStageMeta('middle').stageName, '初中学习')
  assert.equal(getStageMeta(' High ').stageCode, 'HIGH')
  assert.equal(getStageMeta(null).stageCode, 'POSTGRAD')
  assert.equal(getStageMeta('UNKNOWN').stageCode, 'POSTGRAD')
})

test('getStageTagType maps stage codes to semantic colors', () => {
  assert.equal(getStageTagType('MIDDLE'), 'success')
  assert.equal(getStageTagType('HIGH'), 'warning')
  assert.equal(getStageTagType('POSTGRAD'), 'danger')
  assert.equal(getStageTagType('GENERAL'), 'info')
})

test('getStageHeroSubtitle adapts copy to selected stage or all stages', () => {
  assert.match(getStageHeroSubtitle(null), /初中.*高中.*大学.*考研/)
  assert.match(getStageHeroSubtitle('COLLEGE'), /大学学习/)
})
