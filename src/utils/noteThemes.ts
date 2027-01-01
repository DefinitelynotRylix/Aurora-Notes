export type NoteTheme =
  | 'plain'
  | 'sunburst'
  | 'ocean'
  | 'blossom'
  | 'meadow'
  | 'aurora';

export interface NoteThemeOption {
  id: NoteTheme;
  label: string;
  tagline: string;
}

export interface NoteThemePalette {
  gradientLight: string;
  gradientDark: string;
  chromeLight: string;
  chromeDark: string;
  borderLight: string;
  borderDark: string;
  accentLight: string;
  accentDark: string;
  accentSecondaryLight: string;
  accentSecondaryDark: string;
  badgeLight: string;
  badgeDark: string;
  decorPrimaryLight: string;
  decorPrimaryDark: string;
  decorSecondaryLight: string;
  decorSecondaryDark: string;
  swatchLight: string;
  swatchDark: string;
}

export const NOTE_THEMES: readonly NoteThemeOption[] = [
  { id: 'plain', label: 'Plain', tagline: 'Default clean page' },
  { id: 'sunburst', label: 'Sunburst', tagline: 'Sunny beach & tower' },
  { id: 'ocean', label: 'Ocean', tagline: 'Waves & sea clouds' },
  { id: 'blossom', label: 'Blossom', tagline: 'Sakura & drifting petals' },
  { id: 'meadow', label: 'Meadow', tagline: 'Hills & pine trees' },
  { id: 'aurora', label: 'Aurora', tagline: 'Stars & northern lights' },
] as const;

export const NOTE_THEME_PALETTES: Record<Exclude<NoteTheme, 'plain'>, NoteThemePalette> = {
  sunburst: {
    gradientLight: 'linear-gradient(180deg, #7AD7F7 0%, #C8F1FF 36%, #FFF4CF 70%, #FFDFB0 100%)',
    gradientDark: 'linear-gradient(180deg, #1A173B 0%, #5D2C55 40%, #B85A42 74%, #4A2B22 100%)',
    chromeLight: 'rgba(255, 236, 198, 0.80)',
    chromeDark: 'rgba(42, 24, 24, 0.82)',
    borderLight: 'rgba(217, 119, 6, 0.28)',
    borderDark: 'rgba(251, 191, 36, 0.28)',
    accentLight: '#B45309',
    accentDark: '#FBBF24',
    accentSecondaryLight: '#0E7490',
    accentSecondaryDark: '#FB923C',
    badgeLight: 'rgba(245, 158, 11, 0.20)',
    badgeDark: 'rgba(251, 191, 36, 0.22)',
    decorPrimaryLight: 'rgba(255, 255, 255, 0.78)',
    decorPrimaryDark: 'rgba(251, 191, 36, 0.24)',
    decorSecondaryLight: 'rgba(234, 88, 12, 0.22)',
    decorSecondaryDark: 'rgba(249, 115, 22, 0.22)',
    swatchLight: 'linear-gradient(180deg, #6CCFF6 0%, #FFF2C2 58%, #EFC587 100%)',
    swatchDark: 'linear-gradient(180deg, #1E1842 0%, #9E4B45 58%, #4F3120 100%)',
  },
  ocean: {
    gradientLight: 'linear-gradient(180deg, #70C7F2 0%, #BEEBFF 42%, #EFFBFF 76%, #CBEFFF 100%)',
    gradientDark: 'linear-gradient(180deg, #061526 0%, #0D2C44 46%, #15405B 76%, #072133 100%)',
    chromeLight: 'rgba(206, 242, 255, 0.82)',
    chromeDark: 'rgba(7, 26, 42, 0.84)',
    borderLight: 'rgba(2, 132, 199, 0.26)',
    borderDark: 'rgba(56, 189, 248, 0.28)',
    accentLight: '#0369A1',
    accentDark: '#38BDF8',
    accentSecondaryLight: '#0891B2',
    accentSecondaryDark: '#22D3EE',
    badgeLight: 'rgba(14, 165, 233, 0.20)',
    badgeDark: 'rgba(56, 189, 248, 0.22)',
    decorPrimaryLight: 'rgba(255, 255, 255, 0.88)',
    decorPrimaryDark: 'rgba(148, 210, 240, 0.22)',
    decorSecondaryLight: 'rgba(14, 116, 144, 0.30)',
    decorSecondaryDark: 'rgba(14, 116, 160, 0.42)',
    swatchLight: 'linear-gradient(180deg, #6DC5F0 0%, #E7F9FF 56%, #0C5E8C 100%)',
    swatchDark: 'linear-gradient(180deg, #07192C 0%, #164866 56%, #061F30 100%)',
  },
  blossom: {
    gradientLight: 'linear-gradient(165deg, #FFD6E8 0%, #FFF2F7 48%, #FFE0ED 82%, #FFD0E3 100%)',
    gradientDark: 'linear-gradient(165deg, #2C1222 0%, #3E1A30 52%, #2D1526 100%)',
    chromeLight: 'rgba(255, 224, 238, 0.84)',
    chromeDark: 'rgba(46, 18, 34, 0.84)',
    borderLight: 'rgba(219, 39, 119, 0.26)',
    borderDark: 'rgba(244, 114, 182, 0.28)',
    accentLight: '#BE185D',
    accentDark: '#F472B6',
    accentSecondaryLight: '#FB7185',
    accentSecondaryDark: '#FB7185',
    badgeLight: 'rgba(236, 72, 153, 0.20)',
    badgeDark: 'rgba(244, 114, 182, 0.22)',
    decorPrimaryLight: 'rgba(255, 255, 255, 0.88)',
    decorPrimaryDark: 'rgba(255, 179, 214, 0.34)',
    decorSecondaryLight: 'rgba(244, 114, 182, 0.35)',
    decorSecondaryDark: 'rgba(244, 114, 182, 0.26)',
    swatchLight: 'linear-gradient(135deg, #FFC7DF 0%, #FFF0F6 52%, #FFA8CE 100%)',
    swatchDark: 'linear-gradient(135deg, #4D1935 0%, #831843 56%, #3A1529 100%)',
  },
  meadow: {
    gradientLight: 'linear-gradient(180deg, #B8E7FA 0%, #E6FAEE 46%, #F1FBE4 76%, #CFECC4 100%)',
    gradientDark: 'linear-gradient(180deg, #0C1E26 0%, #122E29 50%, #102921 80%, #0B1D17 100%)',
    chromeLight: 'rgba(214, 247, 212, 0.84)',
    chromeDark: 'rgba(14, 38, 28, 0.84)',
    borderLight: 'rgba(22, 163, 74, 0.28)',
    borderDark: 'rgba(74, 222, 128, 0.26)',
    accentLight: '#15803D',
    accentDark: '#4ADE80',
    accentSecondaryLight: '#10B981',
    accentSecondaryDark: '#2DD4BF',
    badgeLight: 'rgba(34, 197, 94, 0.20)',
    badgeDark: 'rgba(74, 222, 128, 0.22)',
    decorPrimaryLight: 'rgba(255, 255, 255, 0.82)',
    decorPrimaryDark: 'rgba(74, 222, 128, 0.16)',
    decorSecondaryLight: 'rgba(34, 139, 87, 0.34)',
    decorSecondaryDark: 'rgba(20, 83, 56, 0.55)',
    swatchLight: 'linear-gradient(180deg, #A9E2F8 0%, #E9FBEB 56%, #4B8E56 100%)',
    swatchDark: 'linear-gradient(180deg, #0D222C 0%, #184334 62%, #0B2118 100%)',
  },
  aurora: {
    gradientLight: 'linear-gradient(180deg, #C7DCFF 0%, #DFFAF1 42%, #E8F0FF 72%, #C9ECE8 100%)',
    gradientDark: 'linear-gradient(180deg, #060D21 0%, #0A1B33 44%, #082330 78%, #071422 100%)',
    chromeLight: 'rgba(205, 236, 238, 0.82)',
    chromeDark: 'rgba(7, 19, 36, 0.86)',
    borderLight: 'rgba(13, 148, 136, 0.30)',
    borderDark: 'rgba(52, 211, 153, 0.30)',
    accentLight: '#0F766E',
    accentDark: '#34D399',
    accentSecondaryLight: '#7C3AED',
    accentSecondaryDark: '#A855F7',
    badgeLight: 'rgba(16, 185, 129, 0.20)',
    badgeDark: 'rgba(52, 211, 153, 0.22)',
    decorPrimaryLight: 'rgba(16, 185, 129, 0.32)',
    decorPrimaryDark: 'rgba(16, 235, 146, 0.34)',
    decorSecondaryLight: 'rgba(139, 92, 246, 0.28)',
    decorSecondaryDark: 'rgba(168, 85, 247, 0.30)',
    swatchLight: 'linear-gradient(145deg, #2B2D74 0%, #10B981 48%, #38BDF8 100%)',
    swatchDark: 'linear-gradient(145deg, #081229 0%, #00D084 48%, #9333EA 100%)',
  },
};

export function normalizeNoteTheme(raw?: string | null): NoteTheme {
  const clean = (raw || '').trim().toLowerCase();
  switch (clean) {
    case 'sunburst':
    case 'ocean':
    case 'blossom':
    case 'meadow':
    case 'aurora':
      return clean;
    default:
      return 'plain';
  }
}

export function getNoteThemePalette(theme: NoteTheme): NoteThemePalette | null {
  if (theme === 'plain') return null;
  return NOTE_THEME_PALETTES[theme];
}

export interface NoteThemePngPalette {
  outerBg: string;
  cardBg: string;
  cardBorder: string;
  divider: string;
  tagBg: string;
  tagBorder: string;
  tagText: string;
  titleText: string;
  dateText: string;
  bodyText: string;
  checkedText: string;
  checkboxFill: string;
  checkboxStroke: string;
  bullet: string;
  footerText: string;
  footerBg: string;
}

export function getNoteThemePngPalette(
  theme: NoteTheme,
  isDark: boolean
): NoteThemePngPalette | null {
  switch (theme) {
    case 'plain':
      return null;
    case 'sunburst':
      return isDark
        ? {
            outerBg: '#19142B',
            cardBg: '#2B1D26',
            cardBorder: '#D97706',
            divider: 'rgba(251,191,36,0.28)',
            tagBg: 'rgba(251,191,36,0.22)',
            tagBorder: 'rgba(251,191,36,0.42)',
            tagText: '#FDE68A',
            titleText: '#FFFBEB',
            dateText: '#FCD34D',
            bodyText: '#FEF3C7',
            checkedText: '#C4A484',
            checkboxFill: '#F59E0B',
            checkboxStroke: '#FBBF24',
            bullet: '#FBBF24',
            footerText: '#FFF8EB',
            footerBg: 'rgba(42,26,20,0.62)',
          }
        : {
            outerBg: '#CBEFFF',
            cardBg: '#FFF4CC',
            cardBorder: '#E59F3A',
            divider: 'rgba(194,89,0,0.22)',
            tagBg: 'rgba(255,255,255,0.72)',
            tagBorder: 'rgba(217,119,6,0.34)',
            tagText: '#9A4400',
            titleText: '#2A1D12',
            dateText: '#6E4E2E',
            bodyText: '#3A281A',
            checkedText: '#8A6F56',
            checkboxFill: '#C25900',
            checkboxStroke: '#C25900',
            bullet: '#C25900',
            footerText: '#3A2512',
            footerBg: 'rgba(255,248,230,0.72)',
          };
    case 'ocean':
      return isDark
        ? {
            outerBg: '#061826',
            cardBg: '#0C2D42',
            cardBorder: '#2C8EB8',
            divider: 'rgba(56,189,248,0.28)',
            tagBg: 'rgba(56,189,248,0.20)',
            tagBorder: 'rgba(56,189,248,0.42)',
            tagText: '#BAE6FD',
            titleText: '#F0F9FF',
            dateText: '#7DD3FC',
            bodyText: '#E0F2FE',
            checkedText: '#7DA2B8',
            checkboxFill: '#0EA5E9',
            checkboxStroke: '#38BDF8',
            bullet: '#38BDF8',
            footerText: '#E0F2FE',
            footerBg: 'rgba(8,30,44,0.66)',
          }
        : {
            outerBg: '#C8F0FF',
            cardBg: '#E6F9FF',
            cardBorder: '#52B4DC',
            divider: 'rgba(3,105,161,0.22)',
            tagBg: 'rgba(255,255,255,0.76)',
            tagBorder: 'rgba(2,132,199,0.32)',
            tagText: '#0369A1',
            titleText: '#0C2838',
            dateText: '#366580',
            bodyText: '#14384E',
            checkedText: '#5C7E94',
            checkboxFill: '#0369A1',
            checkboxStroke: '#0284C7',
            bullet: '#0284C7',
            footerText: '#FFFFFF',
            footerBg: 'rgba(14,98,156,0.72)',
          };
    case 'blossom':
      return isDark
        ? {
            outerBg: '#220E1B',
            cardBg: '#341628',
            cardBorder: '#C04E85',
            divider: 'rgba(244,114,182,0.28)',
            tagBg: 'rgba(244,114,182,0.20)',
            tagBorder: 'rgba(244,114,182,0.42)',
            tagText: '#FBCFE8',
            titleText: '#FFF1F7',
            dateText: '#F9A8D4',
            bodyText: '#FCE7F3',
            checkedText: '#B3849D',
            checkboxFill: '#EC4899',
            checkboxStroke: '#F472B6',
            bullet: '#F472B6',
            footerText: '#FFF1F7',
            footerBg: 'rgba(46,18,34,0.68)',
          }
        : {
            outerBg: '#FFD9EB',
            cardBg: '#FFF0F6',
            cardBorder: '#EC90BA',
            divider: 'rgba(190,24,93,0.20)',
            tagBg: 'rgba(255,255,255,0.78)',
            tagBorder: 'rgba(219,39,119,0.30)',
            tagText: '#9D174D',
            titleText: '#341323',
            dateText: '#7D425D',
            bodyText: '#441D30',
            checkedText: '#916378',
            checkboxFill: '#BE185D',
            checkboxStroke: '#DB2777',
            bullet: '#DB2777',
            footerText: '#831843',
            footerBg: 'rgba(255,245,250,0.78)',
          };
    case 'meadow':
      return isDark
        ? {
            outerBg: '#091A1D',
            cardBg: '#122E27',
            cardBorder: '#2D8A57',
            divider: 'rgba(74,222,128,0.26)',
            tagBg: 'rgba(74,222,128,0.18)',
            tagBorder: 'rgba(74,222,128,0.38)',
            tagText: '#BBF7D0',
            titleText: '#F0FDF4',
            dateText: '#86EFAC',
            bodyText: '#DCFCE7',
            checkedText: '#7EA58D',
            checkboxFill: '#16A34A',
            checkboxStroke: '#4ADE80',
            bullet: '#4ADE80',
            footerText: '#ECFDF5',
            footerBg: 'rgba(11,32,25,0.68)',
          }
        : {
            outerBg: '#D2F5D8',
            cardBg: '#ECFCF0',
            cardBorder: '#65BA7B',
            divider: 'rgba(21,128,61,0.22)',
            tagBg: 'rgba(255,255,255,0.78)',
            tagBorder: 'rgba(22,163,74,0.30)',
            tagText: '#166534',
            titleText: '#132B1D',
            dateText: '#3D6B4F',
            bodyText: '#1A3B27',
            checkedText: '#62856F',
            checkboxFill: '#15803D',
            checkboxStroke: '#16A34A',
            bullet: '#16A34A',
            footerText: '#FFFFFF',
            footerBg: 'rgba(30,107,62,0.72)',
          };
    case 'aurora':
      return isDark
        ? {
            outerBg: '#040917',
            cardBg: '#09182E',
            cardBorder: '#1FB88A',
            divider: 'rgba(52,211,153,0.28)',
            tagBg: 'rgba(52,211,153,0.18)',
            tagBorder: 'rgba(52,211,153,0.40)',
            tagText: '#A7F3D0',
            titleText: '#ECFDF5',
            dateText: '#6EE7B7',
            bodyText: '#E2E8F0',
            checkedText: '#7D9AB0',
            checkboxFill: '#10B981',
            checkboxStroke: '#34D399',
            bullet: '#34D399',
            footerText: '#ECFDF5',
            footerBg: 'rgba(6,13,33,0.72)',
          }
        : {
            outerBg: '#C8E6EC',
            cardBg: '#E3F8F3',
            cardBorder: '#4EB1AC',
            divider: 'rgba(15,118,110,0.22)',
            tagBg: 'rgba(255,255,255,0.78)',
            tagBorder: 'rgba(13,148,136,0.32)',
            tagText: '#0F766E',
            titleText: '#102A34',
            dateText: '#3B6470',
            bodyText: '#163844',
            checkedText: '#5F7F8A',
            checkboxFill: '#0F766E',
            checkboxStroke: '#0D9488',
            bullet: '#0D9488',
            footerText: '#ECFDF5',
            footerBg: 'rgba(15,42,58,0.74)',
          };
  }
}

function svgSakuraFlower(cx: number, cy: number, r: number, fill: string, centerFill: string, rotation = 0): string {
  const petals = [0, 72, 144, 216, 288]
    .map(
      (deg) =>
        `<ellipse cx="0" cy="${(-r * 0.56).toFixed(2)}" rx="${(r * 0.34).toFixed(2)}" ry="${(r * 0.52).toFixed(2)}" transform="rotate(${deg})" fill="${fill}"/>`
    )
    .join('');
  return `<g transform="translate(${cx} ${cy}) rotate(${rotation})">${petals}<circle cx="0" cy="0" r="${(r * 0.22).toFixed(2)}" fill="${centerFill}"/></g>`;
}

function svgSakuraPetal(x: number, y: number, scale: number, rotate: number, fill: string, opacity = 0.85): string {
  return `<path d="M0 0 C5 -8 14 -6 14 2 C14 9 6 12 0 16 C-6 12 -14 9 -14 2 C-14 -6 -5 -8 0 0 Z" transform="translate(${x} ${y}) rotate(${rotate}) scale(${scale})" fill="${fill}" opacity="${opacity}"/>`;
}

function svgPineTree(
  x: number,
  baseY: number,
  scale: number,
  fill: string,
  trunkFill: string,
  highlightFill?: string,
  groundShadowFill?: string
): string {
  const shadow = groundShadowFill
    ? `<ellipse cx="0" cy="3" rx="19" ry="5" fill="${groundShadowFill}"/>`
    : '';
  const turfCollar = groundShadowFill
    ? `<path d="M-9 3 Q-4 -2.5 0 1 Q4 -2.5 9 3 Q0 4.8 -9 3 Z" fill="${fill}" opacity="0.92"/>`
    : '';
  const hl = highlightFill
    ? `<path d="M0 -84 L0 -46 L20 -46 Z" fill="${highlightFill}" opacity="0.35"/><path d="M0 -64 L0 -24 L26 -24 Z" fill="${highlightFill}" opacity="0.28"/><path d="M0 -42 L0 -8 L31 -8 Z" fill="${highlightFill}" opacity="0.24"/>`
    : '';
  return `<g transform="translate(${x} ${baseY}) scale(${scale})">${shadow}<rect x="-3.5" y="-16" width="7" height="19" rx="1.5" fill="${trunkFill}"/>${turfCollar}<path d="M0 -84 L-20 -46 L20 -46 Z" fill="${fill}"/><path d="M0 -64 L-26 -24 L26 -24 Z" fill="${fill}"/><path d="M0 -42 L-31 -8 L31 -8 Z" fill="${fill}"/>${hl}</g>`;
}

function svgFluffyCloud(x: number, y: number, scale: number, fill: string, shadowFill: string, opacity = 0.9): string {
  return `<g transform="translate(${x} ${y}) scale(${scale})" opacity="${opacity}"><path d="M-56 14 C-56 2 -44 -5 -32 -2 C-27 -18 -8 -26 9 -18 C18 -29 38 -25 44 -10 C55 -10 64 -2 62 10 C61 13 58 14 54 14 Z" fill="${shadowFill}" opacity="0.45" transform="translate(0 4)"/><path d="M-58 14 C-58 1 -45 -7 -32 -3 C-26 -20 -6 -28 11 -19 C20 -31 41 -26 46 -11 C58 -11 67 -1 64 11 C63 13 60 14 56 14 Z" fill="${fill}"/></g>`;
}

function svgSparkleStar(cx: number, cy: number, r: number, fill: string, opacity = 0.9): string {
  const p = r * 0.14;
  return `<path d="M${cx} ${cy - r} Q${cx + p} ${cy - p} ${cx + r} ${cy} Q${cx + p} ${cy + p} ${cx} ${cy + r} Q${cx - p} ${cy + p} ${cx - r} ${cy} Q${cx - p} ${cy - p} ${cx} ${cy - r} Z" fill="${fill}" opacity="${opacity}"/>`;
}

/**
 * Generates a self-contained SVG data URL for any active note theme at arbitrary card dimensions.
 * Sky scenery is anchored cleanly to the top edge and horizon/foreground scenery to the bottom edge
 * so both short and tall exported PNG cards show the full scene without cropping.
 */
export function buildNoteThemeSvgDataUrl(
  theme: NoteTheme,
  isDark: boolean,
  width: number,
  height: number
): string | null {
  if (theme === 'plain') return null;
  const w = Math.max(200, Math.round(width));
  const h = Math.max(160, Math.round(height));
  const s = w / 800;
  const bottomY = (localY: number) => h - (1100 - localY) * s;
  const scrimFill = isDark ? 'rgba(8,10,18,0.22)' : 'rgba(255,255,255,0.24)';

  let defs = '';
  let content = '';

  if (theme === 'sunburst') {
    defs = `
      <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#1A173B' : '#7AD7F7'}"/>
        <stop offset="36%" stop-color="${isDark ? '#5D2C55' : '#C8F1FF'}"/>
        <stop offset="70%" stop-color="${isDark ? '#B85A42' : '#FFF4CF'}"/>
        <stop offset="100%" stop-color="${isDark ? '#4A2B22' : '#FFDFB0'}"/>
      </linearGradient>
      <radialGradient id="sunGlow" cx="50%" cy="50%" r="50%">
        <stop offset="0%" stop-color="${isDark ? '#FFF3B0' : '#FFFFFF'}" stop-opacity="0.96"/>
        <stop offset="28%" stop-color="${isDark ? '#FBBF24' : '#FFE88A'}" stop-opacity="0.62"/>
        <stop offset="62%" stop-color="${isDark ? '#F97316' : '#FFC478'}" stop-opacity="0.22"/>
        <stop offset="100%" stop-color="${isDark ? '#C2410C' : '#FFD8A8'}" stop-opacity="0"/>
      </radialGradient>
      <linearGradient id="lagoon" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#1C4D6E' : '#1BAAC7'}"/>
        <stop offset="55%" stop-color="${isDark ? '#2D6B84' : '#4CC8DC'}"/>
        <stop offset="100%" stop-color="${isDark ? '#1D5068' : '#7CE1E8'}"/>
      </linearGradient>
      <linearGradient id="wetSand" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#5C4030' : '#DFB887'}"/>
        <stop offset="100%" stop-color="${isDark ? '#473022' : '#E9C590'}"/>
      </linearGradient>
      <linearGradient id="drySand" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#694730' : '#F8DCA5'}"/>
        <stop offset="100%" stop-color="${isDark ? '#3D2719' : '#EAC07B'}"/>
      </linearGradient>`;
    const topGroup = `
      <g transform="scale(${s})">
        <circle cx="672" cy="112" r="240" fill="url(#sunGlow)"/>
        <circle cx="672" cy="112" r="88" fill="${isDark ? '#FBBF24' : '#FFE68C'}" opacity="0.26"/>
        <circle cx="672" cy="112" r="46" fill="${isDark ? '#FDE68A' : '#FFF7CE'}"/>
        ${svgFluffyCloud(165, 118, 1.35, isDark ? '#E8A598' : '#FFFDF8', isDark ? '#5C3048' : '#B5E4F7', isDark ? 0.42 : 0.88)}
        ${svgFluffyCloud(430, 162, 0.86, isDark ? '#D48A82' : '#FFFFFF', isDark ? '#512B42' : '#C8EDFA', isDark ? 0.30 : 0.72)}
        ${svgFluffyCloud(620, 198, 0.58, isDark ? '#F5B895' : '#FFF6E0', isDark ? '#783B48' : '#FDE2B8', isDark ? 0.28 : 0.62)}
        <g fill="none" stroke="${isDark ? '#FDE68A' : '#4C7A96'}" stroke-width="2.2" stroke-linecap="round" opacity="${isDark ? 0.46 : 0.44}">
          <path d="M510 108 Q521 98 532 108 Q543 98 554 108"/>
          <path d="M562 136 Q569 129 576 136 Q583 129 590 136"/>
          <path d="M472 138 Q478 133 484 138 Q490 133 496 138"/>
        </g>
      </g>`;
    const botGroup = `
      <g transform="translate(0 ${bottomY(0).toFixed(2)}) scale(${s})">
        <path d="M0 912 Q95 876 215 896 Q310 912 365 918 L0 918 Z" fill="${isDark ? '#322949' : '#8FC9DC'}" opacity="0.58"/>
        <rect x="0" y="902" width="800" height="72" fill="url(#lagoon)"/>
        <g fill="${isDark ? '#FCD34D' : '#FFF9DB'}" opacity="${isDark ? 0.55 : 0.72}">
          <rect x="618" y="910" width="96" height="3.5" rx="2"/>
          <rect x="634" y="919" width="68" height="3" rx="1.5" opacity="0.8"/>
          <rect x="606" y="928" width="114" height="3.5" rx="2" opacity="0.65"/>
          <rect x="642" y="938" width="52" height="2.8" rx="1.4" opacity="0.55"/>
        </g>
        <path d="M0 936 Q165 920 355 942 T720 930 L800 934 L800 968 L0 968 Z" fill="url(#wetSand)"/>
        <path d="M0 938 Q165 922 355 944 T720 932 L800 936" stroke="#FFFFFF" stroke-width="5.5" fill="none" stroke-linecap="round" opacity="${isDark ? 0.34 : 0.78}"/>
        <path d="M0 945 Q170 930 365 950 T735 939" stroke="#FFFFFF" stroke-width="2.5" fill="none" stroke-linecap="round" opacity="${isDark ? 0.20 : 0.48}"/>
        <path d="M0 972 C190 936 390 964 590 946 C690 937 752 930 800 938 L800 1100 L0 1100 Z" fill="url(#drySand)"/>
        <path d="M0 1018 C220 982 470 1014 800 990 L800 1100 L0 1100 Z" fill="${isDark ? '#4D3220' : '#F2CA83'}" opacity="0.52"/>
        <g stroke="${isDark ? '#3F624D' : '#5F9362'}" stroke-width="3" fill="none" stroke-linecap="round" opacity="0.72">
          <path d="M26 1052 Q18 1020 8 996"/><path d="M30 1052 Q28 1012 34 988"/><path d="M36 1052 Q48 1022 58 1004"/>
          <path d="M758 1034 Q750 1002 742 982"/><path d="M764 1034 Q768 996 778 976"/><path d="M770 1034 Q784 1008 794 992"/>
        </g>
        <g transform="translate(132 958)">
          <ellipse cx="-16" cy="40" rx="44" ry="7.5" fill="${isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.22)'}"/>
          <line x1="-2" y1="40" x2="10" y2="-32" stroke="${isDark ? '#D7B99B' : '#85583B'}" stroke-width="4.2" stroke-linecap="round"/>
          <g transform="rotate(11 10 -26)">
            <path d="M-48 -10 Q0 -62 48 -10 Q32 -4 16 -10 Q0 -4 -16 -10 Q-32 -4 -48 -10 Z" fill="#D43F3F" opacity="0.22" transform="translate(0 3)"/>
            <path d="M-48 -10 Q0 -60 48 -10 Q32 -5 16 -10 Q0 -5 -16 -10 Q-32 -5 -48 -10 Z" fill="#E8534E"/>
            <path d="M-28 -10 Q0 -58 28 -10 Q14 -6 0 -10 Q-14 -6 -28 -10 Z" fill="#FFF8EC"/>
            <path d="M-12 -10 Q0 -55 12 -10 Q0 -7 -12 -10 Z" fill="#E8534E"/>
            <circle cx="0" cy="-38" r="2.8" fill="#FFD166"/>
          </g>
        </g>
        <g transform="translate(262 968) scale(0.76)">
          <ellipse cx="-14" cy="36" rx="38" ry="6.5" fill="${isDark ? 'rgba(0,0,0,0.28)' : 'rgba(138,88,36,0.20)'}"/>
          <line x1="2" y1="36" x2="-8" y2="-28" stroke="${isDark ? '#D7B99B' : '#85583B'}" stroke-width="4.2" stroke-linecap="round"/>
          <g transform="rotate(-11 -8 -22)">
            <path d="M-44 -9 Q0 -56 44 -9 Q28 -4 14 -9 Q0 -4 -14 -9 Q-28 -4 -44 -9 Z" fill="#0FA3B1"/>
            <path d="M-25 -9 Q0 -54 25 -9 Q12 -5 0 -9 Q-12 -5 -25 -9 Z" fill="#FFFDF8"/>
            <path d="M-10 -9 Q0 -50 10 -9 Z" fill="#0FA3B1"/>
          </g>
        </g>
        <g transform="translate(598 866)">
          <ellipse cx="32" cy="134" rx="60" ry="8.5" fill="${isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.24)'}"/>
          <g stroke="${isDark ? '#C7A27E' : '#8E6239'}" stroke-width="5" stroke-linecap="round">
            <line x1="20" y1="68" x2="8" y2="132"/><line x1="60" y1="68" x2="72" y2="132"/>
            <line x1="30" y1="68" x2="26" y2="128" stroke-width="3.6" opacity="0.72"/>
            <line x1="50" y1="68" x2="54" y2="128" stroke-width="3.6" opacity="0.72"/>
            <line x1="14" y1="98" x2="66" y2="98" stroke-width="3.4"/>
            <line x1="16" y1="74" x2="66" y2="124" stroke-width="2.6" opacity="0.65"/>
            <line x1="64" y1="74" x2="14" y2="124" stroke-width="2.6" opacity="0.65"/>
          </g>
          <g stroke="${isDark ? '#E0C09F' : '#A87449'}" stroke-width="3.2" stroke-linecap="round">
            <line x1="8" y1="74" x2="-16" y2="132"/><line x1="20" y1="74" x2="-4" y2="132"/>
            <line x1="2" y1="90" x2="14" y2="90" stroke-width="2.4"/><line x1="-3" y1="104" x2="9" y2="104" stroke-width="2.4"/><line x1="-8" y1="118" x2="4" y2="118" stroke-width="2.4"/>
          </g>
          <rect x="2" y="64" width="76" height="7" rx="2" fill="${isDark ? '#E6CCB2' : '#D4A373'}"/>
          <g stroke="${isDark ? '#EFE0CF' : '#FFF8EE'}" stroke-width="2.6" stroke-linecap="round">
            <line x1="4" y1="49" x2="76" y2="49"/>
            <line x1="8" y1="49" x2="8" y2="64"/><line x1="72" y1="49" x2="72" y2="64"/>
          </g>
          <rect x="16" y="24" width="48" height="40" rx="2" fill="${isDark ? '#F3E8DB' : '#FFFDF8'}"/>
          <rect x="16" y="24" width="48" height="7" fill="${isDark ? '#D9C3AE' : '#EEDCC6'}" opacity="0.55"/>
          <rect x="23" y="32" width="34" height="17" rx="2" fill="${isDark ? '#2A2542' : '#58BFE6'}"/>
          <path d="M25 47 L37 33 L44 33 L32 47 Z" fill="#FFFFFF" opacity="0.26"/>
          <line x1="40" y1="32" x2="40" y2="49" stroke="#FFFFFF" stroke-width="1.8" opacity="0.85"/>
          <circle cx="62" cy="54" r="7" fill="none" stroke="#E0433E" stroke-width="3"/>
          <circle cx="62" cy="54" r="7" fill="none" stroke="#FFFFFF" stroke-width="3" stroke-dasharray="4 6.5"/>
          <polygon points="3,26 40,2 77,26" fill="#E0433E"/>
          <polygon points="40,2 77,26 56,26" fill="#C4312C" opacity="0.45"/>
          <rect x="2" y="24" width="76" height="4" rx="1.5" fill="#B22222"/>
          <line x1="40" y1="2" x2="40" y2="-18" stroke="${isDark ? '#EFE0CF' : '#7F5539'}" stroke-width="2.2"/>
          <path d="M40 -17 Q52 -15 62 -11 Q50 -8 40 -5 Z" fill="#F59E0B"/>
        </g>
      </g>`;
    content = `${topGroup}${botGroup}`;
  } else if (theme === 'ocean') {
    defs = `
      <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#061526' : '#70C7F2'}"/>
        <stop offset="42%" stop-color="${isDark ? '#0D2C44' : '#BEEBFF'}"/>
        <stop offset="76%" stop-color="${isDark ? '#15405B' : '#EFFBFF'}"/>
        <stop offset="100%" stop-color="${isDark ? '#072133' : '#CBEFFF'}"/>
      </linearGradient>
      <radialGradient id="orbGlow" cx="50%" cy="50%" r="50%">
        <stop offset="0%" stop-color="${isDark ? '#E0F2FE' : '#FFFFFF'}" stop-opacity="${isDark ? 0.85 : 0.92}"/>
        <stop offset="45%" stop-color="${isDark ? '#7DD3FC' : '#E0F7FF'}" stop-opacity="0.32"/>
        <stop offset="100%" stop-color="${isDark ? '#0D2C44' : '#BEEBFF'}" stop-opacity="0"/>
      </radialGradient>
      <linearGradient id="sw1" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#1F5F82' : '#7FD3EE'}"/>
        <stop offset="100%" stop-color="${isDark ? '#12415E' : '#4AB1DC'}"/>
      </linearGradient>
      <linearGradient id="sw2" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#164C6D' : '#4BB3DC'}"/>
        <stop offset="100%" stop-color="${isDark ? '#0E354F' : '#258AC4'}"/>
      </linearGradient>
      <linearGradient id="sw3" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#0F3A56' : '#2A90C9'}"/>
        <stop offset="100%" stop-color="${isDark ? '#09273B' : '#1469A6'}"/>
      </linearGradient>
      <linearGradient id="sw4" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#0A2C43' : '#1870AE'}"/>
        <stop offset="100%" stop-color="${isDark ? '#051A29' : '#0B4B80'}"/>
      </linearGradient>`;
    const topGroup = `
      <g transform="scale(${s})">
        <circle cx="645" cy="108" r="145" fill="url(#orbGlow)"/>
        <circle cx="645" cy="108" r="${isDark ? 36 : 40}" fill="${isDark ? '#EBF8FF' : '#FFFDF2'}" opacity="${isDark ? 0.90 : 0.92}"/>
        ${svgFluffyCloud(172, 108, 1.48, isDark ? '#7FAEC7' : '#FFFFFF', isDark ? '#193D57' : '#B7E5F8', isDark ? 0.42 : 0.90)}
        ${svgFluffyCloud(472, 152, 1.05, isDark ? '#72A0BA' : '#FFFFFF', isDark ? '#163850' : '#C6ECFA', isDark ? 0.34 : 0.80)}
        ${svgFluffyCloud(292, 206, 0.72, isDark ? '#6994AD' : '#FFFFFF', isDark ? '#143349' : '#D5F2FC', isDark ? 0.25 : 0.66)}
        <g fill="none" stroke="${isDark ? '#BAE6FD' : '#0E6BA8'}" stroke-width="2.2" stroke-linecap="round" opacity="${isDark ? 0.45 : 0.44}">
          <path d="M352 96 Q364 85 376 96 Q388 85 400 96"/>
          <path d="M402 128 Q411 120 420 128 Q429 120 438 128"/>
          <path d="M582 198 Q589 192 596 198 Q603 192 610 198"/>
        </g>
      </g>`;
    const botGroup = `
      <g transform="translate(0 ${bottomY(0).toFixed(2)}) scale(${s})">
        <path d="M0 860 Q140 826 270 848 Q350 862 420 864 L0 864 Z" fill="${isDark ? '#143850' : '#96D5EA'}" opacity="0.52"/>
        <path d="M0 862 C110 842 230 872 370 854 C510 836 655 866 800 848 L800 1100 L0 1100 Z" fill="url(#sw1)"/>
        <g fill="${isDark ? '#BAE6FD' : '#FFFFFF'}" opacity="${isDark ? 0.42 : 0.66}">
          <rect x="604" y="870" width="84" height="3" rx="1.5"/>
          <rect x="626" y="881" width="54" height="2.6" rx="1.3" opacity="0.78"/>
          <rect x="592" y="892" width="102" height="3" rx="1.5" opacity="0.6"/>
        </g>
        <path d="M0 906 C140 874 250 924 415 896 C570 870 675 918 800 894 L800 1100 L0 1100 Z" fill="url(#sw2)"/>
        <path d="M68 896 Q128 880 198 898" stroke="#FFFFFF" stroke-width="4" fill="none" stroke-linecap="round" opacity="${isDark ? 0.34 : 0.68}"/>
        <path d="M476 894 Q545 878 624 892" stroke="#FFFFFF" stroke-width="3.8" fill="none" stroke-linecap="round" opacity="${isDark ? 0.30 : 0.62}"/>
        <path d="M0 956 C165 924 310 976 490 946 C640 920 725 964 800 948 L800 1100 L0 1100 Z" fill="url(#sw3)"/>
        <path d="M180 948 Q248 932 326 952" stroke="#FFFFFF" stroke-width="4.2" fill="none" stroke-linecap="round" opacity="${isDark ? 0.28 : 0.58}"/>
        <path d="M560 942 Q635 926 708 946" stroke="#FFFFFF" stroke-width="3.6" fill="none" stroke-linecap="round" opacity="${isDark ? 0.24 : 0.52}"/>
        <path d="M0 1012 C195 978 360 1030 565 998 C680 980 745 1010 800 1002 L800 1100 L0 1100 Z" fill="url(#sw4)"/>
        <g stroke="#FFFFFF" stroke-width="3" fill="none" stroke-linecap="round" opacity="${isDark ? 0.22 : 0.44}">
          <path d="M72 1016 Q130 1002 192 1018"/><path d="M412 1022 Q480 1006 552 1020"/><path d="M645 1044 Q702 1032 760 1046"/>
        </g>
      </g>`;
    content = `${topGroup}${botGroup}`;
  } else if (theme === 'blossom') {
    defs = `
      <linearGradient id="bg" x1="0" y1="0" x2="0.2" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#2C1222' : '#FFD6E8'}"/>
        <stop offset="48%" stop-color="${isDark ? '#3E1A30' : '#FFF2F7'}"/>
        <stop offset="82%" stop-color="${isDark ? '#2D1526' : '#FFE0ED'}"/>
        <stop offset="100%" stop-color="${isDark ? '#2D1526' : '#FFD0E3'}"/>
      </linearGradient>`;
    const bark = isDark ? '#6B3B4B' : '#73444E';
    const topGroup = `
      <g transform="scale(${s})">
        <g stroke="${bark}" fill="none" stroke-linecap="round">
          <path d="M-20 170 Q130 125 275 82 Q350 60 425 68" stroke-width="14"/>
          <path d="M120 130 Q175 172 238 188" stroke-width="7.5"/>
          <path d="M250 88 Q290 36 332 20" stroke-width="6"/>
        </g>
        ${svgSakuraFlower(82, 142, 34, isDark ? '#FFA8CF' : '#FFFFFF', '#F59E0B', 10)}
        ${svgSakuraFlower(166, 114, 28, isDark ? '#FF87BC' : '#FFC8DF', '#E11D48', -18)}
        ${svgSakuraFlower(242, 90, 32, isDark ? '#FFB8D8' : '#FFFFFF', '#F59E0B', 24)}
        ${svgSakuraFlower(312, 62, 24, isDark ? '#FF8EC0' : '#FFD6E8', '#E11D48', -8)}
        ${svgSakuraFlower(386, 68, 20, isDark ? '#FFA8CF' : '#FFFFFF', '#F59E0B', 32)}
        ${svgSakuraFlower(225, 182, 22, isDark ? '#FF87BC' : '#FFBCD8', '#E11D48', 15)}
        ${svgSakuraFlower(332, 28, 18, isDark ? '#FFB8D8' : '#FFFFFF', '#F59E0B', -26)}
        ${svgSakuraPetal(675, 130, 0.95, 28, isDark ? '#FFA3CB' : '#FF9AC6', 0.82)}
        ${svgSakuraPetal(580, 215, 0.68, -36, isDark ? '#FFC4DE' : '#FFFFFF', 0.9)}
        ${svgSakuraPetal(495, 120, 0.62, 44, isDark ? '#FFB8D8' : '#FFB3D4', 0.72)}
      </g>`;
    const botGroup = `
      <g transform="translate(0 ${bottomY(0).toFixed(2)}) scale(${s})">
        <g stroke="${bark}" fill="none" stroke-linecap="round">
          <path d="M825 915 Q685 955 570 998" stroke-width="12"/>
          <path d="M695 950 Q655 898 612 882" stroke-width="6"/>
        </g>
        ${svgSakuraFlower(725, 944, 32, isDark ? '#FFA8CF' : '#FFFFFF', '#F59E0B', -12)}
        ${svgSakuraFlower(645, 972, 26, isDark ? '#FF87BC' : '#FFC8DF', '#E11D48', 20)}
        ${svgSakuraFlower(616, 888, 22, isDark ? '#FFB8D8' : '#FFFFFF', '#F59E0B', 8)}
        ${svgSakuraFlower(582, 992, 18, isDark ? '#FF8EC0' : '#FFD6E8', '#E11D48', -30)}
        ${svgSakuraPetal(96, 880, 0.88, 34, isDark ? '#FF8EC0' : '#FF9AC6', 0.8)}
        ${svgSakuraPetal(198, 955, 0.72, -28, isDark ? '#FFC4DE' : '#FFFFFF', 0.86)}
        ${svgSakuraPetal(320, 982, 0.85, 62, isDark ? '#FFA3CB' : '#FFB3D4', 0.78)}
        ${svgSakuraPetal(440, 948, 0.58, -18, isDark ? '#FF8EC0' : '#FFFFFF', 0.82)}
      </g>`;
    content = `${topGroup}${botGroup}`;
  } else if (theme === 'meadow') {
    defs = `
      <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#0C1E26' : '#B8E7FA'}"/>
        <stop offset="46%" stop-color="${isDark ? '#122E29' : '#E6FAEE'}"/>
        <stop offset="76%" stop-color="${isDark ? '#102921' : '#F1FBE4'}"/>
        <stop offset="100%" stop-color="${isDark ? '#0B1D17' : '#CFECC4'}"/>
      </linearGradient>
      <radialGradient id="meadowSun" cx="50%" cy="50%" r="50%">
        <stop offset="0%" stop-color="${isDark ? '#FDE68A' : '#FFFFFF'}" stop-opacity="${isDark ? 0.85 : 0.94}"/>
        <stop offset="38%" stop-color="${isDark ? '#FBBF24' : '#FFF0A8'}" stop-opacity="${isDark ? 0.36 : 0.60}"/>
        <stop offset="100%" stop-color="${isDark ? '#122E29' : '#E6FAEE'}" stop-opacity="0"/>
      </radialGradient>
      <linearGradient id="mtn" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#1F4244' : '#96C3BF'}"/>
        <stop offset="100%" stop-color="${isDark ? '#152F2E' : '#6DA496'}"/>
      </linearGradient>
      <linearGradient id="dirtRoad" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#664B37' : '#DDB989'}"/>
        <stop offset="100%" stop-color="${isDark ? '#463223' : '#BD8A54'}"/>
      </linearGradient>
      <linearGradient id="dirtBank" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#543C2B' : '#B9844E'}"/>
        <stop offset="100%" stop-color="${isDark ? '#38261B' : '#8F6034'}"/>
      </linearGradient>`;
    const trunk = isDark ? '#3B2820' : '#6D4C41';
    const treeShadow = isDark ? 'rgba(4,12,9,0.52)' : 'rgba(22,74,40,0.34)';
    const topGroup = `
      <g transform="scale(${s})">
        <circle cx="655" cy="114" r="142" fill="url(#meadowSun)"/>
        <circle cx="655" cy="114" r="42" fill="${isDark ? '#FDE68A' : '#FFF7CE'}" opacity="${isDark ? 0.65 : 0.94}"/>
        ${svgFluffyCloud(176, 112, 1.28, isDark ? '#4F7A70' : '#FFFFFF', isDark ? '#1B3832' : '#C5ECF8', isDark ? 0.36 : 0.90)}
        ${svgFluffyCloud(462, 160, 0.86, isDark ? '#486E65' : '#FFFFFF', isDark ? '#1B3832' : '#D4F2FB', isDark ? 0.26 : 0.74)}
        <g fill="none" stroke="${isDark ? '#99F6E4' : '#3C7A6E'}" stroke-width="2" stroke-linecap="round" opacity="${isDark ? 0.38 : 0.42}">
          <path d="M538 118 Q547 109 556 118 Q565 109 574 118"/>
          <path d="M582 142 Q588 136 594 142 Q600 136 606 142"/>
        </g>
      </g>`;
    const botGroup = `
      <g transform="translate(0 ${bottomY(0).toFixed(2)}) scale(${s})">
        <path d="M0 842 L92 776 L176 818 L274 754 L382 820 L496 770 L608 822 L704 760 L800 812 L800 1100 L0 1100 Z" fill="url(#mtn)"/>
        <g fill="${isDark ? '#2B5654' : '#C3E3DC'}" opacity="${isDark ? 0.50 : 0.62}">
          <polygon points="92,776 176,818 128,818"/>
          <polygon points="274,754 382,820 318,820"/>
          <polygon points="496,770 608,822 538,822"/>
          <polygon points="704,760 800,812 738,812"/>
        </g>
        <path d="M0 870 Q140 812 290 858 Q455 898 615 838 Q715 804 800 842 L800 1100 L0 1100 Z" fill="${isDark ? '#194535' : '#7EC88A'}"/>
        ${svgPineTree(108, 848, 0.78, isDark ? '#103125' : '#2C7F4D', trunk, isDark ? '#265944' : '#4BA36E')}
        ${svgPineTree(156, 840, 0.94, isDark ? '#0D291F' : '#226E42', trunk, isDark ? '#265944' : '#4BA36E')}
        ${svgPineTree(208, 858, 0.68, isDark ? '#12382A' : '#328B56', trunk)}
        ${svgPineTree(620, 854, 0.72, isDark ? '#12382A' : '#328B56', trunk)}
        ${svgPineTree(672, 838, 0.92, isDark ? '#0D291F' : '#226E42', trunk, isDark ? '#265944' : '#4BA36E')}
        ${svgPineTree(726, 830, 0.80, isDark ? '#103125' : '#2C7F4D', trunk)}
        <path d="M0 886 Q205 842 420 894 Q620 936 800 870 L800 1100 L0 1100 Z" fill="${isDark ? '#133528' : '#56B46B'}"/>
        <path d="M0 932 Q230 896 465 934 Q645 960 800 914 L800 1100 L0 1100 Z" fill="${isDark ? '#0E291F' : '#3B9654'}"/>
        <path d="M396 916 C428 944 332 978 264 1020 L210 1100 L535 1100 C512 1012 452 972 434 918 Z" fill="${isDark ? '#2B1F16' : '#9B754B'}" opacity="0.42"/>
        <path d="M404 916 C432 944 346 980 284 1022 L236 1100 L512 1100 C490 1014 442 972 426 918 Z" fill="url(#dirtRoad)"/>
        <path d="M414 920 C436 946 364 982 314 1022 L288 1068" fill="none" stroke="${isDark ? '#7B5E47' : '#EACCA0'}" stroke-width="6" stroke-linecap="round" opacity="0.42"/>
        ${svgPineTree(64, 954, 1.32, isDark ? '#081B14' : '#1A6138', trunk, isDark ? '#2A634A' : '#4BA872', treeShadow)}
        ${svgPineTree(128, 970, 1.04, isDark ? '#0B241B' : '#227444', trunk, isDark ? '#387B5C' : '#68BF8B', treeShadow)}
        ${svgPineTree(186, 960, 0.78, isDark ? '#0F2E22' : '#2B834F', trunk, undefined, treeShadow)}
        ${svgPineTree(738, 936, 1.36, isDark ? '#081B14' : '#1A6138', trunk, isDark ? '#2A634A' : '#4BA872', treeShadow)}
        ${svgPineTree(668, 954, 1.06, isDark ? '#0B241B' : '#227444', trunk, isDark ? '#387B5C' : '#68BF8B', treeShadow)}
        ${svgPineTree(606, 958, 0.76, isDark ? '#0F2E22' : '#2B834F', trunk, undefined, treeShadow)}
        <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000 L800 1100 L0 1100 Z" fill="url(#dirtBank)"/>
        <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000" fill="none" stroke="${isDark ? '#1B3E2A' : '#4BA05C'}" stroke-width="4" stroke-linecap="round" opacity="0.72"/>
        <g fill="${isDark ? '#785A43' : '#7B512B'}" opacity="${isDark ? 0.55 : 0.45}">
          <circle cx="95" cy="1028" r="3"/><circle cx="176" cy="1040" r="2.4"/><circle cx="298" cy="1032" r="2.8"/>
          <circle cx="445" cy="1038" r="3.2"/><circle cx="562" cy="1028" r="2.5"/><circle cx="695" cy="1034" r="3"/>
          <circle cx="386" cy="988" r="2.2"/><circle cx="348" cy="1008" r="2.4"/>
        </g>
        <g stroke="${isDark ? '#2F6A4A' : '#3C8E4F'}" stroke-width="2.6" fill="none" stroke-linecap="round" opacity="0.82">
          <path d="M44 1004 Q38 986 32 974"/><path d="M48 1004 Q50 982 56 970"/>
          <path d="M242 1004 Q236 988 228 978"/><path d="M248 1004 Q254 986 262 976"/>
          <path d="M542 1012 Q536 996 530 986"/><path d="M548 1012 Q554 994 562 984"/>
          <path d="M752 1002 Q746 984 740 972"/><path d="M758 1002 Q762 982 770 972"/>
        </g>
        <g>
          <circle cx="218" cy="988" r="4.5" fill="#FFF8DC"/><circle cx="218" cy="988" r="1.8" fill="#F59E0B"/>
          <circle cx="256" cy="998" r="4" fill="#FFE066"/>
          <circle cx="520" cy="994" r="4.2" fill="#FFF8DC"/><circle cx="520" cy="994" r="1.8" fill="#F59E0B"/>
          <circle cx="576" cy="1002" r="3.8" fill="#FFE066"/>
          <circle cx="628" cy="990" r="3.5" fill="#FFCCD5"/>
        </g>
      </g>`;
    content = `${topGroup}${botGroup}`;
  } else if (theme === 'aurora') {
    defs = `
      <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0%" stop-color="${isDark ? '#060D21' : '#C7DCFF'}"/>
        <stop offset="44%" stop-color="${isDark ? '#0A1B33' : '#DFFAF1'}"/>
        <stop offset="76%" stop-color="${isDark ? '#082330' : '#E8F0FF'}"/>
        <stop offset="100%" stop-color="${isDark ? '#071422' : '#C9ECE8'}"/>
      </linearGradient>
      <linearGradient id="auGreen" x1="0" y1="1" x2="0.15" y2="0">
        <stop offset="0%" stop-color="${isDark ? '#00F59B' : '#059669'}" stop-opacity="${isDark ? 0.62 : 0.46}"/>
        <stop offset="45%" stop-color="${isDark ? '#10B981' : '#06B6D4'}" stop-opacity="${isDark ? 0.42 : 0.32}"/>
        <stop offset="80%" stop-color="${isDark ? '#06B6D4' : '#8B5CF6'}" stop-opacity="${isDark ? 0.22 : 0.20}"/>
        <stop offset="100%" stop-color="#A855F7" stop-opacity="0"/>
      </linearGradient>
      <linearGradient id="auViolet" x1="0" y1="1" x2="0.2" y2="0">
        <stop offset="0%" stop-color="${isDark ? '#2DD4BF' : '#0EA5E9'}" stop-opacity="${isDark ? 0.52 : 0.36}"/>
        <stop offset="48%" stop-color="${isDark ? '#8B5CF6' : '#7C3AED'}" stop-opacity="${isDark ? 0.44 : 0.30}"/>
        <stop offset="85%" stop-color="${isDark ? '#EC4899' : '#D946EF'}" stop-opacity="${isDark ? 0.28 : 0.18}"/>
        <stop offset="100%" stop-color="#EC4899" stop-opacity="0"/>
      </linearGradient>
      <linearGradient id="auLower" x1="0" y1="1" x2="0" y2="0">
        <stop offset="0%" stop-color="${isDark ? '#00E676' : '#10B981'}" stop-opacity="${isDark ? 0.44 : 0.30}"/>
        <stop offset="60%" stop-color="${isDark ? '#22D3EE' : '#06B6D4'}" stop-opacity="${isDark ? 0.24 : 0.18}"/>
        <stop offset="100%" stop-color="#8B5CF6" stop-opacity="0"/>
      </linearGradient>`;
    const topGroup = `
      <g transform="scale(${s})">
        <path d="M-40 230 Q140 80 320 210 T640 105 T850 170 L850 28 Q620 -25 360 66 T-40 50 Z" fill="url(#auViolet)"/>
        <path d="M-40 295 Q180 110 400 265 T850 125 L850 305 Q620 385 390 290 T-40 400 Z" fill="url(#auGreen)"/>
        ${svgSparkleStar(110, 82, 10, isDark ? '#FFFFFF' : '#4338CA', isDark ? 0.92 : 0.45)}
        ${svgSparkleStar(680, 68, 9, isDark ? '#E0F2FE' : '#0F766E', isDark ? 0.88 : 0.42)}
        ${svgSparkleStar(420, 56, 7, isDark ? '#D1FAE5' : '#6D28D9', isDark ? 0.82 : 0.36)}
        ${svgSparkleStar(255, 160, 6, isDark ? '#FFFFFF' : '#4338CA', isDark ? 0.72 : 0.32)}
        ${svgSparkleStar(590, 200, 6.5, isDark ? '#F5D0FE' : '#7C3AED', isDark ? 0.78 : 0.34)}
        <circle cx="62" cy="175" r="2.2" fill="${isDark ? '#FFFFFF' : '#334155'}" opacity="${isDark ? 0.75 : 0.35}"/>
        <circle cx="178" cy="48" r="2.4" fill="${isDark ? '#E0F2FE' : '#334155'}" opacity="${isDark ? 0.8 : 0.32}"/>
        <circle cx="315" cy="88" r="1.9" fill="${isDark ? '#FFFFFF' : '#334155'}" opacity="${isDark ? 0.7 : 0.28}"/>
        <circle cx="488" cy="110" r="2.3" fill="${isDark ? '#D1FAE5' : '#0F766E'}" opacity="${isDark ? 0.8 : 0.35}"/>
        <circle cx="555" cy="44" r="2.0" fill="${isDark ? '#FFFFFF' : '#4338CA'}" opacity="${isDark ? 0.75 : 0.3}"/>
        <circle cx="742" cy="154" r="2.2" fill="${isDark ? '#E0F2FE' : '#334155'}" opacity="${isDark ? 0.78 : 0.34}"/>
      </g>`;
    const botGroup = `
      <g transform="translate(0 ${bottomY(0).toFixed(2)}) scale(${s})">
        <path d="M-40 835 Q200 715 440 825 T850 755 L850 1000 L-40 1000 Z" fill="url(#auLower)"/>
        <path d="M0 985 L95 905 L185 960 L300 882 L430 968 L545 896 L675 965 L758 912 L800 946 L800 1100 L0 1100 Z" fill="${isDark ? '#0D1E33' : '#335C67'}" opacity="${isDark ? 0.92 : 0.68}"/>
        <path d="M0 1018 Q220 978 440 1012 T800 988 L800 1100 L0 1100 Z" fill="${isDark ? '#040B16' : '#0F2A3A'}"/>
        ${svgPineTree(68, 1028, 1.15, isDark ? '#040B16' : '#0F2A3A', isDark ? '#040B16' : '#0F2A3A')}
        ${svgPineTree(122, 1032, 0.85, isDark ? '#040B16' : '#0F2A3A', isDark ? '#040B16' : '#0F2A3A')}
        ${svgPineTree(718, 1016, 1.25, isDark ? '#040B16' : '#0F2A3A', isDark ? '#040B16' : '#0F2A3A')}
        ${svgPineTree(662, 1022, 0.9, isDark ? '#040B16' : '#0F2A3A', isDark ? '#040B16' : '#0F2A3A')}
      </g>`;
    content = `${topGroup}${botGroup}`;
  }

  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><defs>${defs}</defs><rect width="${w}" height="${h}" fill="url(#bg)"/>${content}<rect width="${w}" height="${h}" fill="${scrimFill}"/></svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

export type NoteTemplateLineKind =
  | 'heading'
  | 'text'
  | 'checkbox'
  | 'bullet'
  | 'numbered'
  | 'blank';

export interface NoteTemplateLine {
  kind: NoteTemplateLineKind;
  text: string;
  num?: number;
}

export interface NoteTemplate {
  id: string;
  label: string;
  subtitle: string;
  category: string;
  defaultTitle: string;
  useDateInTitle?: boolean;
  lines: readonly NoteTemplateLine[];
}

export const NOTE_TEMPLATES: readonly NoteTemplate[] = [
  {
    id: 'journal',
    label: 'Daily Journal',
    subtitle: 'Date, gratitude & focus',
    category: 'Personal',
    defaultTitle: 'Daily Journal',
    useDateInTitle: true,
    lines: [
      { kind: 'heading', text: 'Grateful For' },
      { kind: 'bullet', text: '' },
      { kind: 'bullet', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: "Today's Focus" },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Highlights & Reflection' },
      { kind: 'text', text: '' },
    ],
  },
  {
    id: 'meeting',
    label: 'Meeting Notes',
    subtitle: 'Agenda & action items',
    category: 'Work',
    defaultTitle: 'Meeting Notes',
    useDateInTitle: true,
    lines: [
      { kind: 'text', text: 'Attendees: ' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Agenda' },
      { kind: 'numbered', text: '', num: 1 },
      { kind: 'numbered', text: '', num: 2 },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Key Decisions' },
      { kind: 'bullet', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Action Items' },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
    ],
  },
  {
    id: 'todo',
    label: 'To-Do List',
    subtitle: 'Grouped checklist',
    category: 'Planning',
    defaultTitle: 'To-Do List',
    lines: [
      { kind: 'heading', text: 'Top Priority' },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Today' },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Later' },
      { kind: 'checkbox', text: '' },
    ],
  },
  {
    id: 'study',
    label: 'Study Notes',
    subtitle: 'Key ideas & summary',
    category: 'Learning',
    defaultTitle: 'Study Notes',
    lines: [
      { kind: 'text', text: 'Topic: ' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Key Concepts' },
      { kind: 'bullet', text: '' },
      { kind: 'bullet', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Examples' },
      { kind: 'text', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Summary & Review Questions' },
      { kind: 'checkbox', text: '' },
    ],
  },
  {
    id: 'weekly',
    label: 'Weekly Plan',
    subtitle: 'Goals & Mon–Fri',
    category: 'Planning',
    defaultTitle: 'Weekly Plan',
    lines: [
      { kind: 'heading', text: 'Top 3 Goals' },
      { kind: 'numbered', text: '', num: 1 },
      { kind: 'numbered', text: '', num: 2 },
      { kind: 'numbered', text: '', num: 3 },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Schedule' },
      { kind: 'text', text: 'Mon: ' },
      { kind: 'text', text: 'Tue: ' },
      { kind: 'text', text: 'Wed: ' },
      { kind: 'text', text: 'Thu: ' },
      { kind: 'text', text: 'Fri: ' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'End-of-Week Check-In' },
      { kind: 'text', text: '' },
    ],
  },
  {
    id: 'project',
    label: 'Project Brief',
    subtitle: 'Scope & milestones',
    category: 'Work',
    defaultTitle: 'Project Brief',
    lines: [
      { kind: 'heading', text: 'Goal' },
      { kind: 'text', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Milestones' },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
      { kind: 'checkbox', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Open Questions' },
      { kind: 'bullet', text: '' },
      { kind: 'blank', text: '' },
      { kind: 'heading', text: 'Links & Notes' },
      { kind: 'text', text: '' },
    ],
  },
] as const;

export function buildTemplateTitle(template: NoteTemplate, now: Date = new Date()): string {
  if (!template.useDateInTitle) {
    return template.defaultTitle;
  }
  const formatted = now.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
  });
  return `${template.defaultTitle} · ${formatted}`;
}
