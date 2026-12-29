import test from 'node:test'
import assert from 'node:assert/strict'
import { transformSync } from 'esbuild'
import { readFileSync } from 'node:fs'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const filePath = resolve(__dirname, '../src/utils/focusTimer.ts')
const source = readFileSync(filePath, 'utf-8')
const { code } = transformSync(source, { loader: 'ts', format: 'esm' })
const {
  FOCUS_DURATION_PRESETS,
  formatCountdownSeconds,
  formatFocusDocumentTitle,
  normalizeAudioRate
} = await import(`data:text/javascript;base64,${Buffer.from(code).toString('base64')}`)

test('FOCUS_DURATION_PRESETS covers all stage study cadences', () => {
  assert.deepEqual(
    FOCUS_DURATION_PRESETS.map((p) => p.minutes),
    [20, 25, 30, 40, 50]
  )
})

test('formatCountdownSeconds formats minutes and seconds with zero padding', () => {
  assert.equal(formatCountdownSeconds(1500), '25:00')
  assert.equal(formatCountdownSeconds(65), '01:05')
  assert.equal(formatCountdownSeconds(0), '00:00')
  assert.equal(formatCountdownSeconds(-10), '00:00')
  assert.equal(formatCountdownSeconds(NaN), '00:00')
})

test('formatFocusDocumentTitle shows live countdown only while running', () => {
  assert.equal(formatFocusDocumentTitle(1475, true, 'Default'), '[24:35] 专注中 - Card Learn')
  assert.equal(formatFocusDocumentTitle(1475, false, 'Default'), 'Default')
})

test('normalizeAudioRate keeps allowed rates and falls back to 1.0', () => {
  assert.equal(normalizeAudioRate('0.75'), 0.75)
  assert.equal(normalizeAudioRate(1.25), 1.25)
  assert.equal(normalizeAudioRate(1.5), 1.5)
  assert.equal(normalizeAudioRate('9.9'), 1.0)
  assert.equal(normalizeAudioRate(null), 1.0)
})

test('normalizeAudioRate preserves legacy 0.8 option', () => {
  assert.equal(normalizeAudioRate('0.8'), 0.8)
})
