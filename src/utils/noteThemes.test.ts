import test from 'node:test';
import assert from 'node:assert/strict';
import {
  NOTE_TEMPLATES,
  NOTE_THEMES,
  NOTE_THEME_PALETTES,
  buildNoteThemeSvgDataUrl,
  buildTemplateTitle,
  getNoteThemePalette,
  getNoteThemePngPalette,
  normalizeNoteTheme,
} from './noteThemes';

test('normalizeNoteTheme validates supported ids and falls back to plain', () => {
  assert.equal(normalizeNoteTheme(undefined), 'plain');
  assert.equal(normalizeNoteTheme(''), 'plain');
  assert.equal(normalizeNoteTheme('SUNBURST'), 'sunburst');
  assert.equal(normalizeNoteTheme('ocean'), 'ocean');
  assert.equal(normalizeNoteTheme('Blossom'), 'blossom');
  assert.equal(normalizeNoteTheme('meadow'), 'meadow');
  assert.equal(normalizeNoteTheme('aurora'), 'aurora');
  assert.equal(normalizeNoteTheme('lined'), 'plain');
  assert.equal(normalizeNoteTheme('grid'), 'plain');
  assert.equal(normalizeNoteTheme('dots'), 'plain');
  assert.equal(normalizeNoteTheme('neon-invalid'), 'plain');
});

test('provides 6 distinct note themes starting with plain and rich palettes for each active theme', () => {
  assert.equal(NOTE_THEMES.length, 6);
  assert.equal(NOTE_THEMES[0].id, 'plain');
  assert.equal(new Set(NOTE_THEMES.map((t) => t.id)).size, 6);
  assert.equal(getNoteThemePalette('plain'), null);
  for (const theme of NOTE_THEMES) {
    if (theme.id === 'plain') continue;
    const palette = getNoteThemePalette(theme.id);
    assert.ok(palette, `missing palette for ${theme.id}`);
    assert.equal(palette, NOTE_THEME_PALETTES[theme.id]);
    assert.ok(palette.gradientLight.includes('gradient'));
    assert.ok(palette.gradientDark.includes('gradient'));
  }
});

test('provides PNG export palettes and SVG data URLs for all active themes', () => {
  assert.equal(getNoteThemePngPalette('plain', false), null);
  assert.equal(buildNoteThemeSvgDataUrl('plain', false, 800, 600), null);
  for (const theme of NOTE_THEMES) {
    if (theme.id === 'plain') continue;
    for (const isDark of [false, true]) {
      const p = getNoteThemePngPalette(theme.id, isDark);
      assert.ok(p && p.cardBg && p.footerBg && p.titleText, `missing export palette for ${theme.id} dark=${isDark}`);
      const url = buildNoteThemeSvgDataUrl(theme.id, isDark, 828, 520);
      assert.ok(url && url.startsWith('data:image/svg+xml;charset=utf-8,'), `invalid svg url for ${theme.id}`);
      const decoded = decodeURIComponent(url.slice('data:image/svg+xml;charset=utf-8,'.length));
      assert.ok(decoded.startsWith('<svg ') && decoded.endsWith('</svg>'), `malformed svg for ${theme.id}`);
    }
  }
});

test('provides 6 unique structured note templates', () => {
  assert.equal(NOTE_TEMPLATES.length, 6);
  assert.equal(new Set(NOTE_TEMPLATES.map((t) => t.id)).size, 6);
  for (const tpl of NOTE_TEMPLATES) {
    assert.ok(tpl.lines.length > 3);
    assert.ok(tpl.defaultTitle.trim().length > 0);
  }
});

test('buildTemplateTitle appends formatted short date only when enabled', () => {
  const fixedDate = new Date(2027, 0, 15);
  const journal = NOTE_TEMPLATES.find((t) => t.id === 'journal')!;
  const todo = NOTE_TEMPLATES.find((t) => t.id === 'todo')!;
  assert.equal(buildTemplateTitle(journal, fixedDate), 'Daily Journal · Jan 15');
  assert.equal(buildTemplateTitle(todo, fixedDate), 'To-Do List');
});
