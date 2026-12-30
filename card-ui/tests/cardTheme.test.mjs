import test from 'node:test'
import assert from 'node:assert/strict'
import {
  CARD_THEME_OPTIONS,
  CARD_TEXTURE_OPTIONS,
  STATIC_CARD_THEMES,
  buildCardThemeCssVars,
  buildZenBackdropCssVars,
  isValidCardTextureId,
  isValidCardThemeId,
  resolveCardTheme
} from '../src/utils/cardTheme.ts'

test('CARD_THEME_OPTIONS exposes 6 static palettes plus auto mode', () => {
  assert.equal(CARD_THEME_OPTIONS.length, 7)
  const ids = CARD_THEME_OPTIONS.map((o) => o.id)
  assert.deepEqual(ids, ['paper', 'mint', 'sky', 'amber', 'midnight', 'indigo', 'auto'])
  assert.equal(CARD_TEXTURE_OPTIONS.length, 3)
})

test('resolveCardTheme returns exact preset for static ids and rotates deterministically for auto', () => {
  assert.equal(resolveCardTheme('mint', { cardId: 1 }).id, 'mint')
  assert.equal(resolveCardTheme('midnight', { cardId: 1 }).tone, 'dark')
  assert.equal(resolveCardTheme('paper', { cardId: 1 }).tone, 'light')

  const auto1 = resolveCardTheme('auto', { cardId: 1 })
  const auto2 = resolveCardTheme('auto', { cardId: 2 })
  const auto3 = resolveCardTheme('auto', { cardId: 3 })
  assert.ok(auto1.id in STATIC_CARD_THEMES)
  assert.notEqual(auto1.id, auto2.id)
  assert.notEqual(auto2.id, auto3.id)
  // 同一张卡多次调用稳定返回同色
  assert.equal(resolveCardTheme('auto', { cardId: 2 }).id, auto2.id)
})

test('buildCardThemeCssVars and buildZenBackdropCssVars keep light themes harmonious and only midnight dark', () => {
  const vars = buildCardThemeCssVars(STATIC_CARD_THEMES.sky)
  assert.ok(vars['--fc-front-bg'])
  assert.ok(vars['--fc-back-bg'])
  assert.ok(vars['--fc-back-text'])
  assert.ok(vars['--fc-back-code-bg'])

  assert.equal(STATIC_CARD_THEMES.paper.zenTone, 'light')
  assert.equal(STATIC_CARD_THEMES.indigo.zenTone, 'light')
  assert.equal(STATIC_CARD_THEMES.midnight.zenTone, 'dark')

  const zenVars = buildZenBackdropCssVars(STATIC_CARD_THEMES.paper)
  assert.ok(zenVars['--zen-page-bg'])
  assert.ok(zenVars['--zen-surface-bg'])
  assert.ok(zenVars['--zen-text'])
  assert.ok(zenVars['--zen-track-bg'])
})

test('validators guard against invalid stored theme or texture ids', () => {
  assert.equal(isValidCardThemeId('paper'), true)
  assert.equal(isValidCardThemeId('auto'), true)
  assert.equal(isValidCardThemeId('unknown'), false)
  assert.equal(isValidCardTextureId('dots'), true)
  assert.equal(isValidCardTextureId('grid'), true)
  assert.equal(isValidCardTextureId('stripes'), false)
})
