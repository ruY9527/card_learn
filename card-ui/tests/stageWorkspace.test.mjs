import test from 'node:test'
import assert from 'node:assert/strict'
import { transformSync } from 'esbuild'
import { readFileSync } from 'node:fs'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const filePath = resolve(__dirname, '../src/utils/stageWorkspace.ts')
const source = readFileSync(filePath, 'utf-8')
const { code } = transformSync(source, { loader: 'ts', format: 'esm' })
const {
  getStageGoalTemplate,
  parseLastStudySession,
  formatResumeLabel
} = await import(`data:text/javascript;base64,${Buffer.from(code).toString('base64')}`)

test('getStageGoalTemplate returns tailored goals for MIDDLE', () => {
  const t = getStageGoalTemplate('middle')
  assert.equal(t.stageCode, 'MIDDLE')
  assert.equal(t.dailyNewCards, 15)
  assert.ok(t.focusMinutes > 0)
})

test('getStageGoalTemplate returns tailored goals for HIGH', () => {
  const t = getStageGoalTemplate('HIGH')
  assert.equal(t.dailyNewCards, 25)
  assert.equal(t.dailyReviewLimit, 100)
})

test('getStageGoalTemplate falls back to POSTGRAD on unknown stage', () => {
  assert.equal(getStageGoalTemplate(null).stageCode, 'POSTGRAD')
  assert.equal(getStageGoalTemplate('INVALID').stageCode, 'POSTGRAD')
})

test('parseLastStudySession parses valid session JSON', () => {
  const s = parseLastStudySession(JSON.stringify({
    subjectId: 3,
    subjectName: '操作系统',
    route: '/learn/study/3',
    updatedAt: 1700000000000
  }))
  assert.ok(s)
  assert.equal(s.subjectId, 3)
  assert.equal(s.subjectName, '操作系统')
  assert.equal(s.route, '/learn/study/3')
})

test('parseLastStudySession rejects malformed or unsafe routes', () => {
  assert.equal(parseLastStudySession(null), null)
  assert.equal(parseLastStudySession('{broken json'), null)
  assert.equal(parseLastStudySession(JSON.stringify({ route: 'javascript:alert(1)' })), null)
  assert.equal(parseLastStudySession(JSON.stringify({ subjectId: 1 })), null)
})

test('formatResumeLabel prioritizes deckName then subjectName', () => {
  assert.equal(formatResumeLabel({ deckName: '408错题包', subjectName: '计网', route: '/learn/study/deck/1', updatedAt: 1 }), '卡组「408错题包」')
  assert.equal(formatResumeLabel({ subjectName: '数据结构', route: '/learn/study/1', updatedAt: 1 }), '科目「数据结构」')
})

test('formatResumeLabel falls back gracefully for id-only sessions', () => {
  assert.equal(formatResumeLabel({ subjectId: 5, route: '/learn/study/5', updatedAt: 1 }), '科目 #5')
  assert.equal(formatResumeLabel({ deckId: 9, route: '/learn/study/deck/9', updatedAt: 1 }), '卡组 #9')
  assert.equal(formatResumeLabel({ route: '/learn/study', updatedAt: 1 }), '上次学习进度')
  assert.equal(formatResumeLabel(null), '')
})
