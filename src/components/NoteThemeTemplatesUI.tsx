import React, { useId, useState } from 'react';
import { motion } from 'motion/react';
import {
  BookOpen,
  CalendarDays,
  Check,
  CheckSquare,
  LayoutTemplate,
  Rocket,
  Users,
  X,
  GraduationCap,
} from 'lucide-react';
import {
  NOTE_TEMPLATES,
  getNoteThemePalette,
  type NoteTemplate,
  type NoteTheme,
} from '../utils/noteThemes';

/** Reusable 5-petal cherry blossom flower */
const SakuraFlower: React.FC<{
  cx: number;
  cy: number;
  r: number;
  fill: string;
  centerFill: string;
  rotation?: number;
  opacity?: number;
}> = ({ cx, cy, r, fill, centerFill, rotation = 0, opacity = 1 }) => {
  const petals = [0, 72, 144, 216, 288];
  return (
    <g transform={`translate(${cx} ${cy}) rotate(${rotation})`} opacity={opacity}>
      {petals.map((deg) => (
        <ellipse
          key={deg}
          cx={0}
          cy={-r * 0.56}
          rx={r * 0.34}
          ry={r * 0.52}
          transform={`rotate(${deg})`}
          fill={fill}
        />
      ))}
      <circle cx={0} cy={0} r={r * 0.22} fill={centerFill} />
    </g>
  );
};

/** Reusable curved drifting sakura petal */
const SakuraPetal: React.FC<{
  x: number;
  y: number;
  scale?: number;
  rotate?: number;
  fill: string;
  opacity?: number;
}> = ({ x, y, scale = 1, rotate = 0, fill, opacity = 0.85 }) => (
  <path
    d="M0 0 C5 -8 14 -6 14 2 C14 9 6 12 0 16 C-6 12 -14 9 -14 2 C-14 -6 -5 -8 0 0 Z"
    transform={`translate(${x} ${y}) rotate(${rotate}) scale(${scale})`}
    fill={fill}
    opacity={opacity}
  />
);

/** Reusable 3-tier stylized pine tree */
const PineTree: React.FC<{
  x: number;
  baseY: number;
  scale?: number;
  fill: string;
  highlightFill?: string;
  trunkFill: string;
  groundShadowFill?: string;
}> = ({ x, baseY, scale = 1, fill, highlightFill, trunkFill, groundShadowFill }) => (
  <g transform={`translate(${x} ${baseY}) scale(${scale})`}>
    {groundShadowFill && (
      <ellipse cx={0} cy={3} rx={19} ry={5} fill={groundShadowFill} />
    )}
    <rect x={-3.5} y={-16} width={7} height={19} rx={1.5} fill={trunkFill} />
    {groundShadowFill && (
      <path d="M-9 3 Q-4 -2.5 0 1 Q4 -2.5 9 3 Q0 4.8 -9 3 Z" fill={fill} opacity={0.92} />
    )}
    <path d="M0 -84 L-20 -46 L20 -46 Z" fill={fill} />
    <path d="M0 -64 L-26 -24 L26 -24 Z" fill={fill} />
    <path d="M0 -42 L-31 -8 L31 -8 Z" fill={fill} />
    {highlightFill && (
      <>
        <path d="M0 -84 L0 -46 L20 -46 Z" fill={highlightFill} opacity={0.35} />
        <path d="M0 -64 L0 -24 L26 -24 Z" fill={highlightFill} opacity={0.28} />
        <path d="M0 -42 L0 -8 L31 -8 Z" fill={highlightFill} opacity={0.24} />
      </>
    )}
  </g>
);

/** Reusable painterly flat-bottomed coastal cumulus cloud */
const FluffyCloud: React.FC<{
  x: number;
  y: number;
  scale?: number;
  fill: string;
  shadowFill?: string;
  opacity?: number;
}> = ({ x, y, scale = 1, fill, shadowFill, opacity = 0.92 }) => (
  <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
    {shadowFill && (
      <path
        d="M-56 14 C-56 2 -44 -5 -32 -2 C-27 -18 -8 -26 9 -18 C18 -29 38 -25 44 -10 C55 -10 64 -2 62 10 C61 13 58 14 54 14 Z"
        fill={shadowFill}
        opacity={0.45}
        transform="translate(0 4)"
      />
    )}
    <path
      d="M-58 14 C-58 1 -45 -7 -32 -3 C-26 -20 -6 -28 11 -19 C20 -31 41 -26 46 -11 C58 -11 67 -1 64 11 C63 13 60 14 56 14 Z"
      fill={fill}
    />
  </g>
);

/** Reusable 4-point sparkle star */
const SparkleStar: React.FC<{
  cx: number;
  cy: number;
  r: number;
  fill: string;
  opacity?: number;
}> = ({ cx, cy, r, fill, opacity = 0.9 }) => (
  <path
    d={`M${cx} ${cy - r} Q${cx + r * 0.14} ${cy - r * 0.14} ${cx + r} ${cy} Q${cx + r * 0.14} ${cy + r * 0.14} ${cx} ${cy + r} Q${cx - r * 0.14} ${cy + r * 0.14} ${cx - r} ${cy} Q${cx - r * 0.14} ${cy - r * 0.14} ${cx} ${cy - r} Z`}
    fill={fill}
    opacity={opacity}
  />
);

export const NoteThemeMiniPreview: React.FC<{
  theme: NoteTheme;
  active: boolean;
  isDark?: boolean;
  disabled?: boolean;
}> = ({ theme, active, isDark = false, disabled = false }) => {
  const uid = useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const palette = getNoteThemePalette(theme);
  const background = palette
    ? isDark
      ? palette.swatchDark
      : palette.swatchLight
    : undefined;

  return (
    <span
      aria-hidden="true"
      style={background ? { background } : undefined}
      className={`relative block w-full h-10 rounded-[9px] overflow-hidden border transition-all ${
        !palette ? 'bg-white dark:bg-[#231D2D]' : ''
      } ${
        active && !disabled
          ? 'border-[var(--primary-purple)] ring-2 ring-[var(--primary-purple)]/28 shadow-xs'
          : 'border-[#1E1A24]/14 dark:border-white/16'
      }`}
    >
      {/* Sunburst: golden-hour sky + soft glow + lagoon reflection + beach + umbrella + tower */}
      {theme === 'sunburst' && (
        <svg viewBox="0 0 96 42" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMid slice">
          <circle cx="76" cy="9.5" r="16" fill={isDark ? '#FBBF24' : '#FFE88A'} opacity={isDark ? 0.25 : 0.42} />
          <circle cx="76" cy="9.5" r="6.2" fill={isDark ? '#FDE68A' : '#FFF7CE'} />
          <path d="M8 13 C8 10 11 8 14 9 C16 5 22 4 26 7 C29 5 34 7 34 11 C36 11 37 13 35 13 Z" fill={isDark ? '#E8A598' : '#FFFFFF'} opacity={isDark ? 0.45 : 0.85} />
          <rect x="0" y="27" width="96" height="6" fill={isDark ? '#1D5068' : '#2EB4CE'} />
          <rect x="68" y="28.5" width="16" height="1.2" rx="0.6" fill={isDark ? '#FCD34D' : '#FFF9DB'} opacity="0.72" />
          <path d="M0 31.5 Q24 28.5 48 31.5 T96 30.5 L96 42 L0 42 Z" fill={isDark ? '#5C4030' : '#F4D496'} />
          <path d="M0 31.5 Q24 28.5 48 31.5 T96 30.5" fill="none" stroke="#FFFFFF" strokeWidth="1" opacity={isDark ? 0.35 : 0.72} />
          <line x1="20" y1="34" x2="23" y2="23" stroke={isDark ? '#D7B99B' : '#85583B'} strokeWidth="1.1" />
          <path d="M13 24.5 Q23 16 33 24.5 Q28 25.5 23 24.5 Q18 25.5 13 24.5 Z" fill="#E8534E" />
          <path d="M19 24.5 Q23 18 27 24.5 Z" fill="#FFF8EC" />
          <g transform="translate(65 20)">
            <line x1="3" y1="8" x2="0.5" y2="15.5" stroke={isDark ? '#C7A27E' : '#8E6239'} strokeWidth="1.1" />
            <line x1="11" y1="8" x2="13.5" y2="15.5" stroke={isDark ? '#C7A27E' : '#8E6239'} strokeWidth="1.1" />
            <rect x="2" y="2" width="10" height="6" rx="0.8" fill={isDark ? '#EFE2CE' : '#FFFDF8'} />
            <rect x="4" y="3.5" width="6" height="2.8" rx="0.4" fill={isDark ? '#2A2542' : '#58BFE6'} />
            <polygon points="0,2.5 7,-1.5 14,2.5" fill="#E0433E" />
          </g>
        </svg>
      )}

      {/* Ocean: wispy sky (or left crescent moon in dark), headland + lighthouse, sailboat, swells */}
      {theme === 'ocean' && (
        <svg viewBox="0 0 96 42" className="absolute inset-0 w-full h-full" preserveAspectRatio="none">
          {isDark ? (
            <>
              <circle cx="15" cy="9" r="4.4" fill="#E0F2FE" opacity="0.92" />
              <circle cx="17.2" cy="7.6" r="3.8" fill="#061626" />
              <circle cx="62" cy="8" r="0.8" fill="#E0F2FE" opacity="0.72" />
              <circle cx="78" cy="11" r="0.7" fill="#E0F2FE" opacity="0.62" />
            </>
          ) : (
            <>
              <path d="M-2 10 Q24 6 52 10 Q32 8 10 12 Z" fill="#FFFFFF" opacity="0.62" />
              <path d="M44 13 Q44 11 47 11.5 C48 8.5 53 8 56 10 C58 8.5 62 10 62 13 Z" fill="#FFFFFF" opacity="0.86" />
            </>
          )}
          <path d="M0 24 Q10 19 20 22 Q26 23 30 25 L0 25 Z" fill={isDark ? '#0B2032' : '#5E9BB3'} opacity="0.85" />
          <rect x="13" y="13.5" width="3" height="8" fill={isDark ? '#CBD5E1' : '#FFFDF8'} />
          <rect x="13" y="16" width="3" height="2" fill="#DC4C46" />
          <polygon points="12.5,13.5 14.5,11 16.5,13.5" fill="#DC4C46" />
          {isDark && <polygon points="16,12.8 42,9 42,16.5" fill="#FDE68A" opacity="0.28" />}
          <g transform="translate(66 20)">
            <path d="M0 -6 L4 0 L0 0 Z" fill={isDark ? '#CBD5E1' : '#FFF9F0'} />
            <path d="M-0.6 -5 L-3.6 0 L-0.6 0 Z" fill={isDark ? '#94A3B8' : '#DF7A5F'} />
            <path d="M-4.2 0.6 L4.8 0.6 L3.2 2.4 L-2.6 2.4 Z" fill={isDark ? '#1E3A52' : '#335C75'} />
          </g>
          <path d="M0 24 C18 20 34 26 52 22 C68 19 82 25 96 22 L96 42 L0 42 Z" fill={isDark ? '#1A5373' : '#64C7EA'} />
          <path d="M0 29 C22 25 36 33 58 28 C72 25 84 31 96 28 L96 42 L0 42 Z" fill={isDark ? '#123F5C' : '#329CD1'} />
          <path d="M8 28.5 Q18 26.2 28 29" fill="none" stroke="#FFFFFF" strokeWidth="0.9" opacity="0.62" />
          <path d="M56 28 Q66 26 76 28.2" fill="none" stroke="#FFFFFF" strokeWidth="0.9" opacity="0.58" />
          <path d="M0 35 C20 31 40 38 64 33 C76 31 86 35 96 34 L96 42 L0 42 Z" fill={isDark ? '#08253A' : '#0E5E96'} />
        </svg>
      )}

      {/* Blossom: branch + real 5-petal sakura flowers + drifting petals */}
      {theme === 'blossom' && (
        <svg viewBox="0 0 96 42" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMid slice">
          <path d="M-2 16 Q22 10 46 4" stroke={isDark ? '#703E4E' : '#7A4C55'} strokeWidth="2.2" fill="none" strokeLinecap="round" />
          <path d="M18 11 Q26 17 34 19" stroke={isDark ? '#703E4E' : '#7A4C55'} strokeWidth="1.3" fill="none" strokeLinecap="round" />
          <SakuraFlower cx={16} cy={12} r={7} fill={isDark ? '#FFA3CB' : '#FFFFFF'} centerFill="#F59E0B" rotation={12} />
          <SakuraFlower cx={34} cy={7} r={5.8} fill={isDark ? '#FF7FB7' : '#FFD1E4'} centerFill="#E11D48" rotation={-18} />
          <SakuraFlower cx={34} cy={20} r={5} fill={isDark ? '#FFB8D6' : '#FFFFFF'} centerFill="#F59E0B" rotation={28} />
          <SakuraFlower cx={77} cy={28} r={6.5} fill={isDark ? '#FF8EC0' : '#FFBCD8'} centerFill="#E11D48" rotation={6} />
          <SakuraPetal x={58} y={13} scale={0.22} rotate={32} fill={isDark ? '#FFB3D6' : '#FF9AC6'} />
          <SakuraPetal x={14} y={32} scale={0.20} rotate={-25} fill={isDark ? '#FFA3CB' : '#FFFFFF'} />
          <SakuraPetal x={50} y={31} scale={0.18} rotate={48} fill={isDark ? '#FF8EC0' : '#FF9AC6'} />
        </svg>
      )}

      {/* Meadow: snow-dusted alpine peaks (no top-right sun), grounded pines, trail, fence & dirt bank */}
      {theme === 'meadow' && (
        <svg viewBox="0 0 96 42" className="absolute inset-0 w-full h-full" preserveAspectRatio="none">
          {isDark ? (
            <>
              <circle cx="18" cy="7" r="0.8" fill="#E2E8F0" opacity="0.72" />
              <circle cx="52" cy="5.5" r="0.9" fill="#E2E8F0" opacity="0.76" />
              <circle cx="80" cy="9" r="0.7" fill="#E2E8F0" opacity="0.64" />
            </>
          ) : (
            <path d="M-2 9 Q24 6 52 9 Q30 8 8 11 Z" fill="#FFFFFF" opacity="0.58" />
          )}
          <path d="M0 22 L14 13 L26 19 L40 11 L56 19 L71 12 L85 18 L96 14 L96 42 L0 42 Z" fill={isDark ? '#25394F' : '#9EC2CE'} />
          <polygon points="40,11 45,14.5 40,14 36,14.5" fill={isDark ? '#47657A' : '#EEF8F9'} opacity="0.78" />
          <polygon points="71,12 75,15 71,14.5 67,15" fill={isDark ? '#47657A' : '#EEF8F9'} opacity="0.78" />
          <path d="M0 26 L16 17 L28 22 L42 15 L58 22 L72 16 L86 22 L96 18 L96 42 L0 42 Z" fill={isDark ? '#1A3A3A' : '#7BA8A5'} />
          <path d="M0 28 Q22 20 44 27 T96 23 L96 42 L0 42 Z" fill={isDark ? '#163D30' : '#73C282'} />
          <PineTree x={18} baseY={25} scale={0.18} fill={isDark ? '#0D291F' : '#226E42'} trunkFill="#4E342E" />
          <PineTree x={78} baseY={24} scale={0.18} fill={isDark ? '#0D291F' : '#226E42'} trunkFill="#4E342E" />
          <path d="M0 32 Q30 24 62 33 T96 29 L96 42 L0 42 Z" fill={isDark ? '#0D251C' : '#389050'} />
          <path d="M47.2 29.6 C46.8 32.8 40 36 33 42 L57 42 C54 36 52.6 33.0 50.8 30.4 Z" fill={isDark ? '#5C4432' : '#D5AC78'} />
          <line x1="56" y1="32" x2="64" y2="37" stroke={isDark ? '#5A4637' : '#8C6239'} strokeWidth="0.9" />
          <PineTree x={13} baseY={37} scale={0.25} fill={isDark ? '#071912' : '#185C35'} trunkFill="#4E342E" groundShadowFill={isDark ? 'rgba(4,12,9,0.5)' : 'rgba(22,74,40,0.34)'} />
          <PineTree x={25} baseY={38} scale={0.19} fill={isDark ? '#0E2C20' : '#268049'} trunkFill="#4E342E" />
          <PineTree x={80} baseY={36} scale={0.25} fill={isDark ? '#071912' : '#185C35'} trunkFill="#4E342E" groundShadowFill={isDark ? 'rgba(4,12,9,0.5)' : 'rgba(22,74,40,0.34)'} />
          <PineTree x={68} baseY={38} scale={0.19} fill={isDark ? '#0E2C20' : '#268049'} trunkFill="#4E342E" />
          <path d="M0 38.5 Q24 37 48 39 T96 38 L96 42 L0 42 Z" fill={isDark ? '#463223' : '#A97845'} />
        </svg>
      )}

      {/* Aurora: stars + real emerald/cyan/violet northern lights + mountain pines */}
      {theme === 'aurora' && (
        <svg viewBox="0 0 96 42" className="absolute inset-0 w-full h-full" preserveAspectRatio="none">
          <defs>
            <linearGradient id={`${uid}-miniAuroraGreen`} x1="0" y1="1" x2="0.6" y2="0">
              <stop offset="0%" stopColor="#00E676" stopOpacity="0.85" />
              <stop offset="55%" stopColor="#06B6D4" stopOpacity="0.6" />
              <stop offset="100%" stopColor="#A855F7" stopOpacity="0.0" />
            </linearGradient>
            <linearGradient id={`${uid}-miniAuroraViolet`} x1="0" y1="1" x2="0.4" y2="0">
              <stop offset="0%" stopColor="#2DD4BF" stopOpacity="0.72" />
              <stop offset="50%" stopColor="#8B5CF6" stopOpacity="0.62" />
              <stop offset="100%" stopColor="#EC4899" stopOpacity="0.0" />
            </linearGradient>
          </defs>
          <path d="M-4 28 Q20 10 46 22 T100 10 L100 28 Q68 32 42 25 T-4 34 Z" fill={`url(#${uid}-miniAuroraGreen)`} />
          <path d="M-4 18 Q28 4 58 18 T100 4 L100 18 Q64 26 32 16 T-4 26 Z" fill={`url(#${uid}-miniAuroraViolet)`} />
          <SparkleStar cx={18} cy={8} r={2.6} fill="#FFFFFF" />
          <SparkleStar cx={74} cy={9} r={2.2} fill="#E0F2FE" />
          <circle cx="38" cy="6" r="1" fill="#FFFFFF" />
          <circle cx="54" cy="11" r="0.9" fill="#FFFFFF" />
          <circle cx="84" cy="16" r="0.9" fill="#FFFFFF" />
          <circle cx="10" cy="15" r="0.8" fill="#FFFFFF" />
          <path d="M0 36 L14 30 L28 36 L46 29 L64 36 L82 28 L96 35 L96 42 L0 42 Z" fill={isDark ? '#040B18' : '#0F2A3A'} />
        </svg>
      )}

      {theme === 'plain' && (
        <span className="absolute inset-0 flex items-center justify-center">
          <span className="w-5 h-[2px] rounded-full bg-[#1E1A24]/18 dark:bg-white/24" />
        </span>
      )}
      {active && !disabled && (
        <span className="absolute top-1 right-1 w-3.5 h-3.5 rounded-full bg-[var(--primary-purple)] text-white flex items-center justify-center shadow-xs">
          <Check className="w-2.5 h-2.5 stroke-[3]" />
        </span>
      )}
    </span>
  );
};

export const NoteThemeBackdrop: React.FC<{
  theme: NoteTheme;
  isDark?: boolean;
  variant?: 'editor' | 'card';
  className?: string;
}> = ({ theme, isDark = false, variant = 'editor', className = '' }) => {
  const uid = useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const palette = getNoteThemePalette(theme);
  if (!palette) return null;

  const bgGradient = isDark ? palette.gradientDark : palette.gradientLight;
  const isCard = variant === 'card';

  if (isCard) {
    return (
      <div
        aria-hidden="true"
        data-testid={`card-theme-backdrop-${theme}`}
        style={{ background: bgGradient }}
        className={`pointer-events-none absolute inset-0 z-0 overflow-hidden ${className}`}
      >
        {theme === 'sunburst' && (
          <>
            <svg viewBox="0 0 800 265" className="absolute top-0 inset-x-0 w-full h-[54%]" preserveAspectRatio="xMidYMin slice">
              <defs>
                <radialGradient id={`${uid}-csun`} cx="50%" cy="50%" r="50%">
                  <stop offset="0%" stopColor={isDark ? '#FFF3B0' : '#FFFFFF'} stopOpacity="0.96" />
                  <stop offset="28%" stopColor={isDark ? '#FBBF24' : '#FFE88A'} stopOpacity="0.62" />
                  <stop offset="62%" stopColor={isDark ? '#F97316' : '#FFC478'} stopOpacity="0.22" />
                  <stop offset="100%" stopColor={isDark ? '#C2410C' : '#FFD8A8'} stopOpacity="0" />
                </radialGradient>
              </defs>
              <circle cx="672" cy="96" r="220" fill={`url(#${uid}-csun)`} />
              <circle cx="672" cy="96" r="44" fill={isDark ? '#FDE68A' : '#FFF7CE'} />
              <FluffyCloud x={165} y={108} scale={1.28} fill={isDark ? '#E8A598' : '#FFFDF8'} shadowFill={isDark ? '#5C3048' : '#B5E4F7'} opacity={isDark ? 0.42 : 0.88} />
              <FluffyCloud x={430} y={148} scale={0.78} fill={isDark ? '#D48A82' : '#FFFFFF'} shadowFill={isDark ? '#512B42' : '#C8EDFA'} opacity={isDark ? 0.28 : 0.68} />
              <g fill="none" stroke={isDark ? '#FDE68A' : '#4C7A96'} strokeWidth="2.4" strokeLinecap="round" opacity={0.44}>
                <path d="M510 98 Q521 88 532 98 Q543 88 554 98" />
                <path d="M562 126 Q569 119 576 126 Q583 119 590 126" />
              </g>
            </svg>
            <svg viewBox="0 848 800 252" className="absolute bottom-0 inset-x-0 w-full h-[54%]" preserveAspectRatio="xMidYMax slice">
              <defs>
                <linearGradient id={`${uid}-clagoon`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#1C4D6E' : '#1BAAC7'} />
                  <stop offset="55%" stopColor={isDark ? '#2D6B84' : '#4CC8DC'} />
                  <stop offset="100%" stopColor={isDark ? '#1D5068' : '#7CE1E8'} />
                </linearGradient>
                <linearGradient id={`${uid}-cwetsand`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#5C4030' : '#DFB887'} />
                  <stop offset="100%" stopColor={isDark ? '#473022' : '#E9C590'} />
                </linearGradient>
                <linearGradient id={`${uid}-cdrysand`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#694730' : '#F8DCA5'} />
                  <stop offset="100%" stopColor={isDark ? '#3D2719' : '#EAC07B'} />
                </linearGradient>
              </defs>
              <path d="M0 912 Q95 878 215 896 Q310 912 365 918 L0 918 Z" fill={isDark ? '#322949' : '#8FC9DC'} opacity="0.58" />
              <rect x="0" y="902" width="800" height="72" fill={`url(#${uid}-clagoon)`} />
              <g fill={isDark ? '#FCD34D' : '#FFF9DB'} opacity={isDark ? 0.55 : 0.72}>
                <rect x="618" y="910" width="96" height="3.5" rx="2" />
                <rect x="634" y="919" width="68" height="3" rx="1.5" opacity="0.8" />
                <rect x="606" y="928" width="114" height="3.5" rx="2" opacity="0.65" />
              </g>
              <path d="M0 938 Q165 922 355 944 T720 932 L800 936 L800 968 L0 968 Z" fill={`url(#${uid}-cwetsand)`} />
              <path d="M0 940 Q165 924 355 946 T720 934 L800 938" stroke="#FFFFFF" strokeWidth="5.5" fill="none" strokeLinecap="round" opacity={isDark ? 0.34 : 0.78} />
              <path d="M0 972 C190 936 390 964 590 946 C690 937 752 930 800 938 L800 1100 L0 1100 Z" fill={`url(#${uid}-cdrysand)`} />
              <path d="M0 1018 C220 982 470 1014 800 990 L800 1100 L0 1100 Z" fill={isDark ? '#4D3220' : '#F2CA83'} opacity="0.52" />
              <g stroke={isDark ? '#3F624D' : '#5F9362'} strokeWidth="3" fill="none" strokeLinecap="round" opacity="0.72">
                <path d="M26 1052 Q18 1020 8 996" /><path d="M32 1052 Q30 1012 36 988" />
                <path d="M760 1034 Q752 1002 744 982" /><path d="M768 1034 Q774 996 784 976" />
              </g>
              <g transform="translate(132 958)">
                <ellipse cx="-16" cy="40" rx="44" ry="7.5" fill={isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.22)'} />
                <line x1="-2" y1="40" x2="10" y2="-32" stroke={isDark ? '#D7B99B' : '#85583B'} strokeWidth="4.2" strokeLinecap="round" />
                <g transform="rotate(11 10 -26)">
                  <path d="M-48 -10 Q0 -60 48 -10 Q32 -5 16 -10 Q0 -5 -16 -10 Q-32 -5 -48 -10 Z" fill="#E8534E" />
                  <path d="M-28 -10 Q0 -58 28 -10 Q14 -6 0 -10 Q-14 -6 -28 -10 Z" fill="#FFF8EC" />
                  <path d="M-12 -10 Q0 -55 12 -10 Q0 -7 -12 -10 Z" fill="#E8534E" />
                </g>
              </g>
              <g transform="translate(262 968) scale(0.76)">
                <ellipse cx="-14" cy="36" rx="38" ry="6.5" fill={isDark ? 'rgba(0,0,0,0.28)' : 'rgba(138,88,36,0.20)'} />
                <line x1="2" y1="36" x2="-8" y2="-28" stroke={isDark ? '#D7B99B' : '#85583B'} strokeWidth="4.2" strokeLinecap="round" />
                <g transform="rotate(-11 -8 -22)">
                  <path d="M-44 -9 Q0 -56 44 -9 Q28 -4 14 -9 Q0 -4 -14 -9 Q-28 -4 -44 -9 Z" fill="#0FA3B1" />
                  <path d="M-25 -9 Q0 -54 25 -9 Q12 -5 0 -9 Q-12 -5 -25 -9 Z" fill="#FFFDF8" />
                </g>
              </g>
              <g transform="translate(598 866)">
                <ellipse cx="32" cy="134" rx="60" ry="8.5" fill={isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.24)'} />
                <g stroke={isDark ? '#C7A27E' : '#8E6239'} strokeWidth="5" strokeLinecap="round">
                  <line x1="20" y1="68" x2="8" y2="132" /><line x1="60" y1="68" x2="72" y2="132" />
                  <line x1="14" y1="98" x2="66" y2="98" strokeWidth="3.4" />
                  <line x1="16" y1="74" x2="66" y2="124" strokeWidth="2.6" opacity="0.65" />
                  <line x1="64" y1="74" x2="14" y2="124" strokeWidth="2.6" opacity="0.65" />
                </g>
                <rect x="2" y="64" width="76" height="7" rx="2" fill={isDark ? '#E6CCB2' : '#D4A373'} />
                <rect x="16" y="24" width="48" height="40" rx="2" fill={isDark ? '#F3E8DB' : '#FFFDF8'} />
                <rect x="23" y="32" width="34" height="17" rx="2" fill={isDark ? '#2A2542' : '#58BFE6'} />
                <circle cx="62" cy="54" r="7" fill="none" stroke="#E0433E" strokeWidth="3" />
                <polygon points="3,26 40,2 77,26" fill="#E0433E" />
                <rect x="2" y="24" width="76" height="4" rx="1.5" fill="#B22222" />
                <line x1="40" y1="2" x2="40" y2="-18" stroke={isDark ? '#EFE0CF' : '#7F5539'} strokeWidth="2.2" />
                <path d="M40 -17 Q52 -15 62 -11 Q50 -8 40 -5 Z" fill="#F59E0B" />
              </g>
            </svg>
          </>
        )}
        {theme === 'ocean' && (
          <>
            <svg viewBox="0 0 800 250" className="absolute top-0 inset-x-0 w-full h-[48%]" preserveAspectRatio="xMidYMin slice">
              <defs>
                <radialGradient id={`${uid}-cshaze`} cx="0%" cy="0%" r="100%">
                  <stop offset="0%" stopColor={isDark ? '#93C5FD' : '#FFFFFF'} stopOpacity={isDark ? 0.22 : 0.44} />
                  <stop offset="55%" stopColor={isDark ? '#38BDF8' : '#E0F7FF'} stopOpacity={isDark ? 0.08 : 0.16} />
                  <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0" />
                </radialGradient>
                <mask id={`${uid}-cardMoonMask`}>
                  <rect x="0" y="0" width="800" height="250" fill="white" />
                  <circle cx="144" cy="87" r="24" fill="black" />
                </mask>
              </defs>
              <rect x="0" y="0" width="460" height="250" fill={`url(#${uid}-cshaze)`} />
              {isDark ? (
                <>
                  <circle cx="132" cy="96" r="28" fill="#E0F2FE" opacity="0.92" mask={`url(#${uid}-cardMoonMask)`} />
                  <g fill="#E0F2FE">
                    <circle cx="320" cy="64" r="2" opacity="0.72" />
                    <circle cx="445" cy="92" r="1.6" opacity="0.62" />
                    <circle cx="562" cy="52" r="2.2" opacity="0.82" />
                    <circle cx="678" cy="112" r="1.7" opacity="0.68" />
                  </g>
                </>
              ) : (
                <>
                  <path d="M-20 104 Q160 80 330 108 Q430 124 520 100 Q410 112 315 96 Q145 68 -20 88 Z" fill="#FFFFFF" opacity="0.56" />
                  <path d="M360 66 Q520 44 695 76 Q755 86 820 70 Q742 72 680 62 Q510 32 360 66 Z" fill="#FFFFFF" opacity="0.48" />
                </>
              )}
              <FluffyCloud x={590} y={136} scale={1.12} fill={isDark ? '#58819C' : '#FFFFFF'} shadowFill={isDark ? '#142F45' : '#BCE3F5'} opacity={isDark ? 0.30 : 0.84} />
              <g fill="none" stroke={isDark ? '#BAE6FD' : '#2C6F99'} strokeWidth="2.2" strokeLinecap="round" opacity={isDark ? 0.38 : 0.42}>
                <path d="M348 112 Q358 103 368 112 Q378 103 388 112" />
                <path d="M394 140 Q401 133 408 140 Q415 133 422 140" />
              </g>
            </svg>
            <svg viewBox="0 748 800 352" className="absolute bottom-0 inset-x-0 w-full h-[62%]" preserveAspectRatio="xMidYMax slice">
              <defs>
                <linearGradient id={`${uid}-clhbeam`} x1="0" y1="0.5" x2="1" y2="0.5">
                  <stop offset="0%" stopColor="#FEF3C7" stopOpacity={isDark ? 0.42 : 0.14} />
                  <stop offset="100%" stopColor="#FEF3C7" stopOpacity="0" />
                </linearGradient>
                <linearGradient id={`${uid}-csw1`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#1A5373' : '#73C9E8'} />
                  <stop offset="100%" stopColor={isDark ? '#0F3853' : '#40A6D4'} />
                </linearGradient>
                <linearGradient id={`${uid}-csw2`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#134260' : '#3DA4D2'} />
                  <stop offset="100%" stopColor={isDark ? '#0B2D45' : '#1E7CB8'} />
                </linearGradient>
                <linearGradient id={`${uid}-csw3`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#0D3149' : '#2483BC'} />
                  <stop offset="100%" stopColor={isDark ? '#072033' : '#115D96'} />
                </linearGradient>
                <linearGradient id={`${uid}-csw4`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#08253A' : '#14629B'} />
                  <stop offset="100%" stopColor={isDark ? '#041422' : '#093D6B'} />
                </linearGradient>
              </defs>
              <path d="M0 862 L0 806 Q62 790 128 804 Q194 818 242 848 Q268 860 302 864 L0 864 Z" fill={isDark ? '#112B40' : '#78B2C9'} opacity="0.72" />
              <path d="M0 866 L0 822 Q74 810 148 828 Q196 842 232 866 Z" fill={isDark ? '#0B2032' : '#538FA8'} opacity="0.82" />
              <g transform="translate(132 762)">
                {isDark && <polygon points="10,6 280,-34 280,46" fill={`url(#${uid}-clhbeam)`} />}
                <polygon points="3,56 7,12 13,12 17,56" fill={isDark ? '#CBD5E1' : '#FFFDF8'} />
                <polygon points="4.6,40 15.4,40 14.4,28 5.6,28" fill="#DC4C46" />
                <polygon points="5.9,22 14.1,22 13.4,14 6.6,14" fill="#DC4C46" />
                <rect x="4" y="10" width="12" height="3.5" rx="1" fill={isDark ? '#475569' : '#334155'} />
                <rect x="6.5" y="4" width="7" height="6.5" fill={isDark ? '#FDE68A' : '#FFE89E'} />
                <polygon points="5,4 10,-2 15,4" fill="#DC4C46" />
              </g>
              <g transform="translate(534 832)">
                <line x1="0" y1="0" x2="0" y2="-40" stroke={isDark ? '#94A3B8' : '#475569'} strokeWidth="1.8" />
                <path d="M1.5 -38 L22 -6 L1.5 -6 Z" fill={isDark ? '#CBD5E1' : '#FFF9F0'} opacity="0.95" />
                <path d="M-1.5 -32 L-16 -6 L-1.5 -6 Z" fill={isDark ? '#94A3B8' : '#DF7A5F'} opacity="0.92" />
                <path d="M-20 -3 L25 -3 L18 5 L-13 5 Z" fill={isDark ? '#1E3A52' : '#335C75'} />
              </g>
              <path d="M0 864 C118 844 235 874 378 856 C518 838 662 868 800 850 L800 1100 L0 1100 Z" fill={`url(#${uid}-csw1)`} />
              <path d="M0 908 C142 878 265 926 426 898 C578 872 680 920 800 896 L800 1100 L0 1100 Z" fill={`url(#${uid}-csw2)`} />
              <path d="M64 898 Q126 882 196 900" stroke="#FFFFFF" strokeWidth="3.6" fill="none" strokeLinecap="round" opacity={isDark ? 0.30 : 0.68} />
              <path d="M472 894 Q544 878 628 894" stroke="#FFFFFF" strokeWidth="3.4" fill="none" strokeLinecap="round" opacity={isDark ? 0.26 : 0.62} />
              <path d="M0 956 C168 924 316 978 498 948 C646 922 728 966 800 948 L800 1100 L0 1100 Z" fill={`url(#${uid}-csw3)`} />
              <path d="M174 948 Q246 932 326 952" stroke="#FFFFFF" strokeWidth="3.8" fill="none" strokeLinecap="round" opacity={isDark ? 0.26 : 0.58} />
              <path d="M0 1012 C198 978 364 1030 568 998 C684 980 746 1010 800 1002 L800 1100 L0 1100 Z" fill={`url(#${uid}-csw4)`} />
            </svg>
          </>
        )}
        {theme === 'blossom' && (
          <>
            <svg viewBox="0 0 800 240" className="absolute top-0 inset-x-0 w-full h-[50%]" preserveAspectRatio="xMidYMin slice">
              <g stroke={isDark ? '#6B3B4B' : '#73444E'} fill="none" strokeLinecap="round">
                <path d="M-20 165 Q130 120 275 78 Q350 56 425 64" strokeWidth="14" />
                <path d="M120 125 Q175 166 238 182" strokeWidth="7.5" />
              </g>
              <SakuraFlower cx={82} cy={138} r={34} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={10} />
              <SakuraFlower cx={166} cy={110} r={28} fill={isDark ? '#FF87BC' : '#FFC8DF'} centerFill="#E11D48" rotation={-18} />
              <SakuraFlower cx={242} cy={86} r={32} fill={isDark ? '#FFB8D8' : '#FFFFFF'} centerFill="#F59E0B" rotation={24} />
              <SakuraFlower cx={312} cy={58} r={24} fill={isDark ? '#FF8EC0' : '#FFD6E8'} centerFill="#E11D48" rotation={-8} />
              <SakuraFlower cx={386} cy={64} r={20} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={32} />
              <SakuraPetal x={675} y={118} scale={0.95} rotate={28} fill={isDark ? '#FFA3CB' : '#FF9AC6'} opacity={0.82} />
              <SakuraPetal x={560} y={168} scale={0.72} rotate={-36} fill={isDark ? '#FFC4DE' : '#FFFFFF'} opacity={0.9} />
            </svg>
            <svg viewBox="0 855 800 245" className="absolute bottom-0 inset-x-0 w-full h-[50%]" preserveAspectRatio="xMidYMax slice">
              <g stroke={isDark ? '#6B3B4B' : '#73444E'} fill="none" strokeLinecap="round">
                <path d="M825 925 Q685 962 570 1004" strokeWidth="12" />
                <path d="M695 958 Q655 908 612 892" strokeWidth="6" />
              </g>
              <SakuraFlower cx={725} cy={952} r={32} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={-12} />
              <SakuraFlower cx={645} cy={980} r={26} fill={isDark ? '#FF87BC' : '#FFC8DF'} centerFill="#E11D48" rotation={20} />
              <SakuraFlower cx={616} cy={898} r={22} fill={isDark ? '#FFB8D8' : '#FFFFFF'} centerFill="#F59E0B" rotation={8} />
              <SakuraPetal x={115} y={965} scale={0.88} rotate={34} fill={isDark ? '#FF8EC0' : '#FF9AC6'} opacity={0.82} />
              <SakuraPetal x={245} y={1002} scale={0.72} rotate={-28} fill={isDark ? '#FFC4DE' : '#FFFFFF'} opacity={0.86} />
              <SakuraPetal x={385} y={978} scale={0.78} rotate={56} fill={isDark ? '#FFA3CB' : '#FFB3D4'} opacity={0.78} />
            </svg>
          </>
        )}
        {theme === 'meadow' && (
          <>
            <svg viewBox="0 0 800 240" className="absolute top-0 inset-x-0 w-full h-[46%]" preserveAspectRatio="xMidYMin slice">
              {isDark ? (
                <g fill="#E2E8F0">
                  <circle cx="96" cy="68" r="2" opacity="0.72" />
                  <circle cx="212" cy="108" r="1.6" opacity="0.58" />
                  <circle cx="388" cy="54" r="2.2" opacity="0.78" />
                  <circle cx="546" cy="92" r="1.6" opacity="0.62" />
                  <circle cx="668" cy="60" r="1.8" opacity="0.66" />
                </g>
              ) : (
                <>
                  <path d="M-24 118 Q165 88 360 114 Q455 128 545 102 Q440 116 348 100 Q158 74 -24 104 Z" fill="#FFFFFF" opacity="0.58" />
                  <FluffyCloud x={608} y={114} scale={0.92} fill="#FFFFFF" shadowFill="#CCE9F4" opacity={0.80} />
                </>
              )}
              <g fill="none" stroke={isDark ? '#94A3B8' : '#40756D'} strokeWidth="2" strokeLinecap="round" opacity={isDark ? 0.30 : 0.44}>
                <path d="M312 132 Q321 124 330 132 Q339 124 348 132" />
              </g>
            </svg>
            <svg viewBox="0 704 800 396" className="absolute bottom-0 inset-x-0 w-full h-[64%]" preserveAspectRatio="xMidYMax slice">
              <defs>
                <linearGradient id={`${uid}-cfarmtn`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#25394F' : '#9EC2CE'} />
                  <stop offset="100%" stopColor={isDark ? '#182A3B' : '#79AAB1'} />
                </linearGradient>
                <linearGradient id={`${uid}-cmtn`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#1F3B42' : '#7BA8A5'} />
                  <stop offset="100%" stopColor={isDark ? '#132828' : '#588D82'} />
                </linearGradient>
                <linearGradient id={`${uid}-croad`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#5C4432' : '#DFBE8E'} />
                  <stop offset="100%" stopColor={isDark ? '#3E2B1E' : '#BA8852'} />
                </linearGradient>
                <linearGradient id={`${uid}-cbank`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={isDark ? '#4E3727' : '#B57F49'} />
                  <stop offset="100%" stopColor={isDark ? '#332218' : '#8A5B31'} />
                </linearGradient>
              </defs>
              <path d="M0 806 L112 732 L212 780 L338 712 L462 778 L586 724 L696 774 L800 728 L800 1100 L0 1100 Z" fill={`url(#${uid}-cfarmtn)`} />
              <g fill={isDark ? '#47657A' : '#EEF8F9'} opacity={isDark ? 0.42 : 0.78}>
                <polygon points="112,732 142,750 124,748 112,758 96,749" />
                <polygon points="338,712 376,736 352,734 336,746 318,733" />
                <polygon points="586,724 620,746 598,744 584,756 566,742" />
              </g>
              <path d="M0 842 L84 786 L184 824 L274 762 L392 824 L498 776 L622 828 L718 772 L800 818 L800 1100 L0 1100 Z" fill={`url(#${uid}-cmtn)`} />
              <path d="M0 870 Q140 812 290 858 Q455 898 615 838 Q715 804 800 842 L800 1100 L0 1100 Z" fill={isDark ? '#163D30' : '#7BC486'} />
              <PineTree x={108} baseY={848} scale={0.78} fill={isDark ? '#0D2A20' : '#287A48'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
              <PineTree x={156} baseY={840} scale={0.94} fill={isDark ? '#0B241B' : '#1F693E'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
              <PineTree x={672} baseY={838} scale={0.92} fill={isDark ? '#0B241B' : '#1F693E'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
              <PineTree x={726} baseY={830} scale={0.80} fill={isDark ? '#0D2A20' : '#287A48'} trunkFill={isDark ? '#36241C' : '#68473C'} />
              <path d="M0 886 Q205 842 420 894 Q620 936 800 870 L800 1100 L0 1100 Z" fill={isDark ? '#113025' : '#53AF67'} />
              <path d="M0 932 Q230 896 465 934 Q645 960 800 914 L800 1100 L0 1100 Z" fill={isDark ? '#0D251C' : '#389050'} />
              <path d="M398 889.0 Q412 892.0 426 895.3 C448 932 496 994 535 1100 L210 1100 L264 1020 C332 964 388 928 398 889.0 Z" fill={isDark ? '#261B13' : '#966F46'} opacity="0.42" />
              <path d="M401 889.6 Q412 892.0 421 894.2 C442 932 486 996 512 1100 L236 1100 L282 1022 C348 966 394 928 401 889.6 Z" fill={`url(#${uid}-croad)`} />
              <g stroke={isDark ? '#5A4637' : '#8C6239'} strokeLinecap="round">
                <line x1="466" y1="938" x2="465" y2="964" strokeWidth="3.6" />
                <line x1="496" y1="958" x2="494" y2="988" strokeWidth="4.2" />
                <line x1="532" y1="980" x2="529" y2="1014" strokeWidth="4.8" />
                <line x1="465" y1="944" x2="531" y2="988" strokeWidth="2.6" />
                <line x1="465" y1="955" x2="530" y2="1001" strokeWidth="2.6" />
              </g>
              <PineTree x={58} baseY={956} scale={1.36} fill={isDark ? '#071912' : '#185C35'} highlightFill={isDark ? '#245842' : '#49A26D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
              <PineTree x={126} baseY={972} scale={1.02} fill={isDark ? '#0A2219' : '#207041'} highlightFill={isDark ? '#327054' : '#65BC87'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
              <PineTree x={742} baseY={938} scale={1.38} fill={isDark ? '#071912' : '#185C35'} highlightFill={isDark ? '#245842' : '#49A26D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
              <PineTree x={672} baseY={954} scale={1.08} fill={isDark ? '#0A2219' : '#207041'} highlightFill={isDark ? '#327054' : '#65BC87'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
              <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000 L800 1100 L0 1100 Z" fill={`url(#${uid}-cbank)`} />
              <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000" fill="none" stroke={isDark ? '#1A3B28' : '#489C59'} strokeWidth="4" strokeLinecap="round" opacity="0.72" />
              <g fill={isDark ? '#6D523D' : '#784E29'} opacity={isDark ? 0.56 : 0.44}>
                <circle cx="95" cy="1028" r="3" /><circle cx="298" cy="1032" r="2.8" /><circle cx="445" cy="1038" r="3.2" /><circle cx="695" cy="1034" r="3" />
              </g>
              <circle cx="218" cy="988" r="4.8" fill={isDark ? '#E2E8F0' : '#FFF8DC'} />
              <circle cx="218" cy="988" r="2" fill="#F59E0B" />
              <circle cx="520" cy="994" r="4.5" fill="#FFE066" />
              <circle cx="576" cy="1002" r="4" fill="#FFCCD5" />
            </svg>
          </>
        )}
        {theme === 'aurora' && (
          <>
            <svg viewBox="0 0 800 340" className="absolute top-0 inset-x-0 w-full h-[58%]" preserveAspectRatio="xMidYMin slice">
              <defs>
                <linearGradient id={`${uid}-cauGreen`} x1="0" y1="1" x2="0.15" y2="0">
                  <stop offset="0%" stopColor={isDark ? '#00F59B' : '#059669'} stopOpacity={isDark ? '0.62' : '0.46'} />
                  <stop offset="45%" stopColor={isDark ? '#10B981' : '#06B6D4'} stopOpacity={isDark ? '0.42' : '0.32'} />
                  <stop offset="80%" stopColor={isDark ? '#06B6D4' : '#8B5CF6'} stopOpacity={isDark ? '0.22' : '0.20'} />
                  <stop offset="100%" stopColor="#A855F7" stopOpacity="0" />
                </linearGradient>
                <linearGradient id={`${uid}-cauViolet`} x1="0" y1="1" x2="0.2" y2="0">
                  <stop offset="0%" stopColor={isDark ? '#2DD4BF' : '#0EA5E9'} stopOpacity={isDark ? '0.52' : '0.36'} />
                  <stop offset="48%" stopColor={isDark ? '#8B5CF6' : '#7C3AED'} stopOpacity={isDark ? '0.44' : '0.30'} />
                  <stop offset="85%" stopColor={isDark ? '#EC4899' : '#D946EF'} stopOpacity={isDark ? '0.28' : '0.18'} />
                  <stop offset="100%" stopColor="#EC4899" stopOpacity="0" />
                </linearGradient>
              </defs>
              <path d="M-40 220 Q140 70 320 205 T640 100 T850 165 L850 28 Q620 -25 360 66 T-40 50 Z" fill={`url(#${uid}-cauViolet)`} />
              <path d="M-40 278 Q180 102 400 250 T850 120 L850 290 Q620 355 390 275 T-40 365 Z" fill={`url(#${uid}-cauGreen)`} />
              <SparkleStar cx={110} cy={78} r={11} fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.92 : 0.45} />
              <SparkleStar cx={680} cy={68} r={10} fill={isDark ? '#E0F2FE' : '#0F766E'} opacity={isDark ? 0.88 : 0.42} />
              <SparkleStar cx={420} cy={54} r={8} fill={isDark ? '#D1FAE5' : '#6D28D9'} opacity={isDark ? 0.82 : 0.36} />
              <circle cx="182" cy="48" r="2.6" fill={isDark ? '#E0F2FE' : '#334155'} opacity={isDark ? 0.8 : 0.32} />
              <circle cx="555" cy="44" r="2.2" fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.75 : 0.3} />
              <circle cx="742" cy="148" r="2.4" fill={isDark ? '#E0F2FE' : '#334155'} opacity={isDark ? 0.78 : 0.34} />
            </svg>
            <svg viewBox="0 800 800 300" className="absolute bottom-0 inset-x-0 w-full h-[50%]" preserveAspectRatio="xMidYMax slice">
              <defs>
                <linearGradient id={`${uid}-cauLower`} x1="0" y1="1" x2="0" y2="0">
                  <stop offset="0%" stopColor={isDark ? '#00E676' : '#10B981'} stopOpacity={isDark ? '0.42' : '0.28'} />
                  <stop offset="52%" stopColor={isDark ? '#22D3EE' : '#06B6D4'} stopOpacity={isDark ? '0.18' : '0.14'} />
                  <stop offset="100%" stopColor="#8B5CF6" stopOpacity="0" />
                </linearGradient>
              </defs>
              <path d="M-40 925 Q200 870 440 918 T850 882 L850 1040 L-40 1040 Z" fill={`url(#${uid}-cauLower)`} />
              <path d="M0 990 L95 910 L185 964 L300 890 L430 972 L545 904 L675 968 L758 918 L800 950 L800 1100 L0 1100 Z" fill={isDark ? '#0D1E33' : '#335C67'} opacity={isDark ? 0.92 : 0.68} />
              <path d="M0 1022 Q220 982 440 1016 T800 992 L800 1100 L0 1100 Z" fill={isDark ? '#040B16' : '#0F2A3A'} />
              <PineTree x={68} baseY={1030} scale={1.15} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
              <PineTree x={718} baseY={1018} scale={1.25} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
            </svg>
          </>
        )}
        {/* Subtle readability veil keeping sky & bottom scenery vibrant */}
        <div
          className="absolute inset-0"
          style={{
            background: isDark
              ? 'linear-gradient(180deg, rgba(6,8,16,0.18) 0%, rgba(6,8,16,0.34) 48%, rgba(6,8,16,0.16) 100%)'
              : 'linear-gradient(180deg, rgba(255,255,255,0.22) 0%, rgba(255,255,255,0.36) 48%, rgba(255,255,255,0.14) 100%)',
          }}
        />
      </div>
    );
  }

  return (
    <div
      aria-hidden="true"
      data-testid={`editor-theme-backdrop-${theme}`}
      style={{ background: bgGradient }}
      className={`pointer-events-none absolute inset-0 z-0 overflow-hidden ${className}`}
    >
      {/* 1. SUNBURST: Painterly golden-hour beach, lagoon sun-path reflection, scalloped umbrellas & slatted lifeguard tower */}
      {theme === 'sunburst' && (
        <svg viewBox="0 0 800 1100" className="w-full h-full" preserveAspectRatio="xMidYMid slice">
          <defs>
            <radialGradient id={`${uid}-sunGlow`} cx="50%" cy="50%" r="50%">
              <stop offset="0%" stopColor={isDark ? '#FFF3B0' : '#FFFFFF'} stopOpacity="0.96" />
              <stop offset="28%" stopColor={isDark ? '#FBBF24' : '#FFE88A'} stopOpacity="0.62" />
              <stop offset="62%" stopColor={isDark ? '#F97316' : '#FFC478'} stopOpacity="0.22" />
              <stop offset="100%" stopColor={isDark ? '#C2410C' : '#FFD8A8'} stopOpacity="0" />
            </radialGradient>
            <linearGradient id={`${uid}-lagoon`} x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor={isDark ? '#1C4D6E' : '#1BAAC7'} />
              <stop offset="55%" stopColor={isDark ? '#2D6B84' : '#4CC8DC'} />
              <stop offset="100%" stopColor={isDark ? '#1D5068' : '#7CE1E8'} />
            </linearGradient>
            <linearGradient id={`${uid}-wetSand`} x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor={isDark ? '#5C4030' : '#DFB887'} />
              <stop offset="100%" stopColor={isDark ? '#473022' : '#E9C590'} />
            </linearGradient>
            <linearGradient id={`${uid}-drySand`} x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor={isDark ? '#694730' : '#F8DCA5'} />
              <stop offset="100%" stopColor={isDark ? '#3D2719' : '#EAC07B'} />
            </linearGradient>
          </defs>

          <circle cx="672" cy="112" r="240" fill={`url(#${uid}-sunGlow)`} />
          <circle cx="672" cy="112" r="88" fill={isDark ? '#FBBF24' : '#FFE68C'} opacity="0.26" />
          <circle cx="672" cy="112" r="46" fill={isDark ? '#FDE68A' : '#FFF7CE'} />

          <FluffyCloud x={165} y={118} scale={1.35} fill={isDark ? '#E8A598' : '#FFFDF8'} shadowFill={isDark ? '#5C3048' : '#B5E4F7'} opacity={isDark ? 0.42 : 0.88} />
          <FluffyCloud x={430} y={162} scale={0.86} fill={isDark ? '#D48A82' : '#FFFFFF'} shadowFill={isDark ? '#512B42' : '#C8EDFA'} opacity={isDark ? 0.30 : 0.72} />
          <FluffyCloud x={620} y={198} scale={0.58} fill={isDark ? '#F5B895' : '#FFF6E0'} shadowFill={isDark ? '#783B48' : '#FDE2B8'} opacity={isDark ? 0.28 : 0.62} />

          <g fill="none" stroke={isDark ? '#FDE68A' : '#4C7A96'} strokeWidth="2.2" strokeLinecap="round" opacity={isDark ? 0.46 : 0.44}>
            <path d="M510 108 Q521 98 532 108 Q543 98 554 108" />
            <path d="M562 136 Q569 129 576 136 Q583 129 590 136" />
            <path d="M472 138 Q478 133 484 138 Q490 133 496 138" />
          </g>

          <path d="M0 912 Q95 876 215 896 Q310 912 365 918 L0 918 Z" fill={isDark ? '#322949' : '#8FC9DC'} opacity="0.58" />
          <rect x="0" y="902" width="800" height="72" fill={`url(#${uid}-lagoon)`} />
          <g fill={isDark ? '#FCD34D' : '#FFF9DB'} opacity={isDark ? 0.55 : 0.72}>
            <rect x="618" y="910" width="96" height="3.5" rx="2" />
            <rect x="634" y="919" width="68" height="3" rx="1.5" opacity="0.8" />
            <rect x="606" y="928" width="114" height="3.5" rx="2" opacity="0.65" />
            <rect x="642" y="938" width="52" height="2.8" rx="1.4" opacity="0.55" />
          </g>

          <path d="M0 936 Q165 920 355 942 T720 930 L800 934 L800 968 L0 968 Z" fill={`url(#${uid}-wetSand)`} />
          <path d="M0 938 Q165 922 355 944 T720 932 L800 936" stroke="#FFFFFF" strokeWidth="5.5" fill="none" strokeLinecap="round" opacity={isDark ? 0.34 : 0.78} />
          <path d="M0 945 Q170 930 365 950 T735 939" stroke="#FFFFFF" strokeWidth="2.5" fill="none" strokeLinecap="round" opacity={isDark ? 0.20 : 0.48} />

          <path d="M0 972 C190 936 390 964 590 946 C690 937 752 930 800 938 L800 1100 L0 1100 Z" fill={`url(#${uid}-drySand)`} />
          <path d="M0 1018 C220 982 470 1014 800 990 L800 1100 L0 1100 Z" fill={isDark ? '#4D3220' : '#F2CA83'} opacity="0.52" />

          <g stroke={isDark ? '#3F624D' : '#5F9362'} strokeWidth="3" fill="none" strokeLinecap="round" opacity="0.72">
            <path d="M26 1052 Q18 1020 8 996" /><path d="M30 1052 Q28 1012 34 988" /><path d="M36 1052 Q48 1022 58 1004" />
            <path d="M758 1034 Q750 1002 742 982" /><path d="M764 1034 Q768 996 778 976" /><path d="M770 1034 Q784 1008 794 992" />
          </g>

          <g transform="translate(132 958)">
            <ellipse cx="-16" cy="40" rx="44" ry="7.5" fill={isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.22)'} />
            <line x1="-2" y1="40" x2="10" y2="-32" stroke={isDark ? '#D7B99B' : '#85583B'} strokeWidth="4.2" strokeLinecap="round" />
            <g transform="rotate(11 10 -26)">
              <path d="M-48 -10 Q0 -62 48 -10 Q32 -4 16 -10 Q0 -4 -16 -10 Q-32 -4 -48 -10 Z" fill="#D43F3F" opacity="0.22" transform="translate(0 3)" />
              <path d="M-48 -10 Q0 -60 48 -10 Q32 -5 16 -10 Q0 -5 -16 -10 Q-32 -5 -48 -10 Z" fill="#E8534E" />
              <path d="M-28 -10 Q0 -58 28 -10 Q14 -6 0 -10 Q-14 -6 -28 -10 Z" fill="#FFF8EC" />
              <path d="M-12 -10 Q0 -55 12 -10 Q0 -7 -12 -10 Z" fill="#E8534E" />
              <circle cx="0" cy="-38" r="2.8" fill="#FFD166" />
            </g>
          </g>

          <g transform="translate(262 968) scale(0.76)">
            <ellipse cx="-14" cy="36" rx="38" ry="6.5" fill={isDark ? 'rgba(0,0,0,0.28)' : 'rgba(138,88,36,0.20)'} />
            <line x1="2" y1="36" x2="-8" y2="-28" stroke={isDark ? '#D7B99B' : '#85583B'} strokeWidth="4.2" strokeLinecap="round" />
            <g transform="rotate(-11 -8 -22)">
              <path d="M-44 -9 Q0 -56 44 -9 Q28 -4 14 -9 Q0 -4 -14 -9 Q-28 -4 -44 -9 Z" fill="#0FA3B1" />
              <path d="M-25 -9 Q0 -54 25 -9 Q12 -5 0 -9 Q-12 -5 -25 -9 Z" fill="#FFFDF8" />
              <path d="M-10 -9 Q0 -50 10 -9 Z" fill="#0FA3B1" />
            </g>
          </g>

          <g transform="translate(598 866)">
            <ellipse cx="32" cy="134" rx="60" ry="8.5" fill={isDark ? 'rgba(0,0,0,0.34)' : 'rgba(138,88,36,0.24)'} />
            <g stroke={isDark ? '#C7A27E' : '#8E6239'} strokeWidth="5" strokeLinecap="round">
              <line x1="20" y1="68" x2="8" y2="132" /><line x1="60" y1="68" x2="72" y2="132" />
              <line x1="30" y1="68" x2="26" y2="128" strokeWidth="3.6" opacity="0.72" />
              <line x1="50" y1="68" x2="54" y2="128" strokeWidth="3.6" opacity="0.72" />
              <line x1="14" y1="98" x2="66" y2="98" strokeWidth="3.4" />
              <line x1="16" y1="74" x2="66" y2="124" strokeWidth="2.6" opacity="0.65" />
              <line x1="64" y1="74" x2="14" y2="124" strokeWidth="2.6" opacity="0.65" />
            </g>
            <g stroke={isDark ? '#E0C09F' : '#A87449'} strokeWidth="3.2" strokeLinecap="round">
              <line x1="8" y1="74" x2="-16" y2="132" /><line x1="20" y1="74" x2="-4" y2="132" />
              <line x1="2" y1="90" x2="14" y2="90" strokeWidth="2.4" /><line x1="-3" y1="104" x2="9" y2="104" strokeWidth="2.4" /><line x1="-8" y1="118" x2="4" y2="118" strokeWidth="2.4" />
            </g>
            <rect x="2" y="64" width="76" height="7" rx="2" fill={isDark ? '#E6CCB2' : '#D4A373'} />
            <g stroke={isDark ? '#EFE0CF' : '#FFF8EE'} strokeWidth="2.6" strokeLinecap="round">
              <line x1="4" y1="49" x2="76" y2="49" />
              <line x1="8" y1="49" x2="8" y2="64" /><line x1="72" y1="49" x2="72" y2="64" />
            </g>
            <rect x="16" y="24" width="48" height="40" rx="2" fill={isDark ? '#F3E8DB' : '#FFFDF8'} />
            <rect x="16" y="24" width="48" height="7" fill={isDark ? '#D9C3AE' : '#EEDCC6'} opacity="0.55" />
            <rect x="23" y="32" width="34" height="17" rx="2" fill={isDark ? '#2A2542' : '#58BFE6'} />
            <path d="M25 47 L37 33 L44 33 L32 47 Z" fill="#FFFFFF" opacity="0.26" />
            <line x1="40" y1="32" x2="40" y2="49" stroke="#FFFFFF" strokeWidth="1.8" opacity="0.85" />
            <circle cx="62" cy="54" r="7" fill="none" stroke="#E0433E" strokeWidth="3" />
            <circle cx="62" cy="54" r="7" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeDasharray="4 6.5" />
            <polygon points="3,26 40,2 77,26" fill="#E0433E" />
            <polygon points="40,2 77,26 56,26" fill="#C4312C" opacity="0.45" />
            <rect x="2" y="24" width="76" height="4" rx="1.5" fill="#B22222" />
            <line x1="40" y1="2" x2="40" y2="-18" stroke={isDark ? '#EFE0CF' : '#7F5539'} strokeWidth="2.2" />
            <path d="M40 -17 Q52 -15 62 -11 Q50 -8 40 -5 Z" fill="#F59E0B" />
          </g>
        </svg>
      )}

      {/* 2. OCEAN: Breezy misty sky (or left crescent moon in dark), left headland lighthouse, distant sail & layered swells */}
      {theme === 'ocean' && (
        <>
          <svg viewBox="0 0 800 1100" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMin slice">
            <defs>
              <radialGradient id={`${uid}-seaHaze`} cx="0%" cy="0%" r="100%">
                <stop offset="0%" stopColor={isDark ? '#93C5FD' : '#FFFFFF'} stopOpacity={isDark ? 0.22 : 0.44} />
                <stop offset="55%" stopColor={isDark ? '#38BDF8' : '#E0F7FF'} stopOpacity={isDark ? 0.08 : 0.16} />
                <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0" />
              </radialGradient>
              <radialGradient id={`${uid}-moonGlow`} cx="50%" cy="50%" r="50%">
                <stop offset="0%" stopColor="#BAE6FD" stopOpacity="0.28" />
                <stop offset="55%" stopColor="#38BDF8" stopOpacity="0.09" />
                <stop offset="100%" stopColor="#38BDF8" stopOpacity="0" />
              </radialGradient>
              <mask id={`${uid}-moonMask`}>
                <rect x="0" y="0" width="800" height="400" fill="white" />
                <circle cx="144" cy="99" r="24" fill="black" />
              </mask>
            </defs>

            <rect x="0" y="0" width="460" height="320" fill={`url(#${uid}-seaHaze)`} />
            {isDark ? (
              <>
                <circle cx="132" cy="108" r="96" fill={`url(#${uid}-moonGlow)`} />
                <circle cx="132" cy="108" r="28" fill="#E0F2FE" opacity="0.94" mask={`url(#${uid}-moonMask)`} />
                <g fill="#E0F2FE">
                  <circle cx="320" cy="64" r="1.8" opacity="0.72" />
                  <circle cx="445" cy="96" r="1.5" opacity="0.62" />
                  <circle cx="562" cy="52" r="2.1" opacity="0.82" />
                  <circle cx="678" cy="118" r="1.6" opacity="0.68" />
                  <circle cx="728" cy="68" r="1.4" opacity="0.58" />
                  <circle cx="242" cy="148" r="1.3" opacity="0.52" />
                </g>
              </>
            ) : (
              <>
                <path d="M-20 112 Q160 88 330 116 Q430 132 520 108 Q410 120 315 104 Q145 76 -20 96 Z" fill="#FFFFFF" opacity="0.56" />
                <path d="M360 72 Q520 50 695 82 Q755 92 820 76 Q742 78 680 68 Q510 38 360 72 Z" fill="#FFFFFF" opacity="0.48" />
              </>
            )}

            <FluffyCloud x={590} y={146} scale={1.18} fill={isDark ? '#58819C' : '#FFFFFF'} shadowFill={isDark ? '#142F45' : '#BCE3F5'} opacity={isDark ? 0.30 : 0.84} />
            <FluffyCloud x={242} y={182} scale={0.78} fill={isDark ? '#4F7792' : '#FFFFFF'} shadowFill={isDark ? '#112A3E' : '#CAEBF9'} opacity={isDark ? 0.24 : 0.70} />

            <g fill="none" stroke={isDark ? '#BAE6FD' : '#2C6F99'} strokeWidth="2.1" strokeLinecap="round" opacity={isDark ? 0.38 : 0.42}>
              <path d="M348 118 Q358 109 368 118 Q378 109 388 118" />
              <path d="M394 146 Q401 139 408 146 Q415 139 422 146" />
              <path d="M442 128 Q447 123 452 128 Q457 123 462 128" />
            </g>
          </svg>

          <svg viewBox="0 0 800 1100" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMax slice">
            <defs>
              <linearGradient id={`${uid}-lhBeam`} x1="0" y1="0.5" x2="1" y2="0.5">
                <stop offset="0%" stopColor="#FEF3C7" stopOpacity={isDark ? 0.42 : 0.14} />
                <stop offset="100%" stopColor="#FEF3C7" stopOpacity="0" />
              </linearGradient>
              <linearGradient id={`${uid}-sw1`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#1A5373' : '#73C9E8'} />
                <stop offset="100%" stopColor={isDark ? '#0F3853' : '#40A6D4'} />
              </linearGradient>
              <linearGradient id={`${uid}-sw2`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#134260' : '#3DA4D2'} />
                <stop offset="100%" stopColor={isDark ? '#0B2D45' : '#1E7CB8'} />
              </linearGradient>
              <linearGradient id={`${uid}-sw3`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#0D3149' : '#2483BC'} />
                <stop offset="100%" stopColor={isDark ? '#072033' : '#115D96'} />
              </linearGradient>
              <linearGradient id={`${uid}-sw4`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#08253A' : '#14629B'} />
                <stop offset="100%" stopColor={isDark ? '#041422' : '#093D6B'} />
              </linearGradient>
            </defs>

            {/* Left coastal headland & striped lighthouse */}
            <path d="M-120 862 L-120 806 Q62 790 128 804 Q194 818 242 848 Q268 860 302 864 L-120 864 Z" fill={isDark ? '#112B40' : '#78B2C9'} opacity="0.72" />
            <path d="M-120 866 L-120 822 Q74 810 148 828 Q196 842 232 866 Z" fill={isDark ? '#0B2032' : '#538FA8'} opacity="0.82" />
            <g transform="translate(132 762)">
              {isDark && <polygon points="10,6 280,-34 280,46" fill={`url(#${uid}-lhBeam)`} />}
              <polygon points="3,56 7,12 13,12 17,56" fill={isDark ? '#CBD5E1' : '#FFFDF8'} />
              <polygon points="4.6,40 15.4,40 14.4,28 5.6,28" fill="#DC4C46" />
              <polygon points="5.9,22 14.1,22 13.4,14 6.6,14" fill="#DC4C46" />
              <rect x="4" y="10" width="12" height="3.5" rx="1" fill={isDark ? '#475569' : '#334155'} />
              <rect x="6.5" y="4" width="7" height="6.5" fill={isDark ? '#FDE68A' : '#FFE89E'} />
              <polygon points="5,4 10,-2 15,4" fill="#DC4C46" />
              {isDark && <circle cx="10" cy="7" r="10" fill="#FDE68A" opacity="0.34" />}
            </g>

            {/* Tiny distant sailboat */}
            <g transform="translate(534 832)">
              <line x1="0" y1="0" x2="0" y2="-40" stroke={isDark ? '#94A3B8' : '#475569'} strokeWidth="1.8" />
              <path d="M1.5 -38 L22 -6 L1.5 -6 Z" fill={isDark ? '#CBD5E1' : '#FFF9F0'} opacity="0.95" />
              <path d="M-1.5 -32 L-16 -6 L-1.5 -6 Z" fill={isDark ? '#94A3B8' : '#DF7A5F'} opacity="0.92" />
              <path d="M-20 -3 L25 -3 L18 5 L-13 5 Z" fill={isDark ? '#1E3A52' : '#335C75'} />
            </g>

            <path d="M0 864 C118 844 235 874 378 856 C518 838 662 868 800 850 L800 1100 L0 1100 Z" fill={`url(#${uid}-sw1)`} />
            {isDark ? (
              <g fill="#BAE6FD" opacity="0.34">
                <rect x="92" y="870" width="76" height="2.8" rx="1.4" />
                <rect x="108" y="881" width="52" height="2.4" rx="1.2" opacity="0.72" />
                <rect x="84" y="892" width="90" height="2.8" rx="1.4" opacity="0.54" />
              </g>
            ) : (
              <g stroke="#FFFFFF" strokeWidth="2.4" fill="none" strokeLinecap="round" opacity="0.55">
                <path d="M510 856 Q536 850 562 856" />
                <path d="M252 866 Q298 856 346 868" />
              </g>
            )}

            <path d="M0 908 C142 878 265 926 426 898 C578 872 680 920 800 896 L800 1100 L0 1100 Z" fill={`url(#${uid}-sw2)`} />
            <path d="M64 898 Q126 882 196 900" stroke="#FFFFFF" strokeWidth="3.6" fill="none" strokeLinecap="round" opacity={isDark ? 0.30 : 0.68} />
            <path d="M472 894 Q544 878 628 894" stroke="#FFFFFF" strokeWidth="3.4" fill="none" strokeLinecap="round" opacity={isDark ? 0.26 : 0.62} />

            <path d="M0 956 C168 924 316 978 498 948 C646 922 728 966 800 948 L800 1100 L0 1100 Z" fill={`url(#${uid}-sw3)`} />
            <path d="M174 948 Q246 932 326 952" stroke="#FFFFFF" strokeWidth="3.8" fill="none" strokeLinecap="round" opacity={isDark ? 0.26 : 0.58} />
            <path d="M562 942 Q636 926 710 946" stroke="#FFFFFF" strokeWidth="3.2" fill="none" strokeLinecap="round" opacity={isDark ? 0.22 : 0.52} />

            <path d="M0 1012 C198 978 364 1030 568 998 C684 980 746 1010 800 1002 L800 1100 L0 1100 Z" fill={`url(#${uid}-sw4)`} />
            <g stroke="#FFFFFF" strokeWidth="2.8" fill="none" strokeLinecap="round" opacity={isDark ? 0.20 : 0.44}>
              <path d="M72 1016 Q130 1002 192 1018" />
              <path d="M412 1022 Q480 1006 552 1020" />
              <path d="M645 1044 Q702 1032 760 1046" />
            </g>
          </svg>
        </>
      )}

      {/* 3. BLOSSOM: Sweeping cherry tree branches + real 5-petal sakura flowers + drifting petals */}
      {theme === 'blossom' && (
        <svg viewBox="0 0 800 1100" className="w-full h-full" preserveAspectRatio="xMidYMid slice">
          {/* Sweeping top-left sakura branch */}
          <g stroke={isDark ? '#6B3B4B' : '#73444E'} fill="none" strokeLinecap="round">
            <path d="M-20 185 Q130 140 275 96 Q350 74 425 82" strokeWidth="14" />
            <path d="M120 145 Q175 188 238 205" strokeWidth="7.5" />
            <path d="M250 102 Q290 48 332 30" strokeWidth="6" />
          </g>
          {/* Delicate bottom-right sakura twig */}
          <g stroke={isDark ? '#6B3B4B' : '#73444E'} fill="none" strokeLinecap="round">
            <path d="M825 915 Q685 955 570 998" strokeWidth="12" />
            <path d="M695 950 Q655 898 612 882" strokeWidth="6" />
          </g>

          {/* 5-petal cherry blossoms clustered on top-left branch */}
          <SakuraFlower cx={82} cy={156} r={34} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={10} />
          <SakuraFlower cx={166} cy={128} r={28} fill={isDark ? '#FF87BC' : '#FFC8DF'} centerFill="#E11D48" rotation={-18} />
          <SakuraFlower cx={242} cy={104} r={32} fill={isDark ? '#FFB8D8' : '#FFFFFF'} centerFill="#F59E0B" rotation={24} />
          <SakuraFlower cx={312} cy={76} r={24} fill={isDark ? '#FF8EC0' : '#FFD6E8'} centerFill="#E11D48" rotation={-8} />
          <SakuraFlower cx={386} cy={82} r={20} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={32} />
          <SakuraFlower cx={225} cy={198} r={22} fill={isDark ? '#FF87BC' : '#FFBCD8'} centerFill="#E11D48" rotation={15} />
          <SakuraFlower cx={332} cy={36} r={18} fill={isDark ? '#FFB8D8' : '#FFFFFF'} centerFill="#F59E0B" rotation={-26} />
          <SakuraFlower cx={128} cy={194} r={16} fill={isDark ? '#FF9AC6' : '#FFD6E8'} centerFill="#E11D48" rotation={42} />

          {/* Bottom-right branch blossoms */}
          <SakuraFlower cx={725} cy={944} r={32} fill={isDark ? '#FFA8CF' : '#FFFFFF'} centerFill="#F59E0B" rotation={-12} />
          <SakuraFlower cx={645} cy={972} r={26} fill={isDark ? '#FF87BC' : '#FFC8DF'} centerFill="#E11D48" rotation={20} />
          <SakuraFlower cx={616} cy={888} r={22} fill={isDark ? '#FFB8D8' : '#FFFFFF'} centerFill="#F59E0B" rotation={8} />
          <SakuraFlower cx={582} cy={992} r={18} fill={isDark ? '#FF8EC0' : '#FFD6E8'} centerFill="#E11D48" rotation={-30} />

          {/* Graceful drifting cherry blossom petals around the margins */}
          <SakuraPetal x={675} y={145} scale={0.95} rotate={28} fill={isDark ? '#FFA3CB' : '#FF9AC6'} opacity={0.82} />
          <SakuraPetal x={580} y={248} scale={0.68} rotate={-36} fill={isDark ? '#FFC4DE' : '#FFFFFF'} opacity={0.9} />
          <SakuraPetal x={720} y={340} scale={0.82} rotate={52} fill={isDark ? '#FF8EC0' : '#FFB3D4'} opacity={0.78} />
          <SakuraPetal x={88} y={356} scale={0.75} rotate={-22} fill={isDark ? '#FFB8D8' : '#FF9AC6'} opacity={0.74} />
          <SakuraPetal x={135} y={530} scale={0.62} rotate={40} fill={isDark ? '#FFD1E6' : '#FFFFFF'} opacity={0.75} />
          <SakuraPetal x={718} y={560} scale={0.74} rotate={-45} fill={isDark ? '#FF9AC6' : '#FFBCD8'} opacity={0.75} />
          <SakuraPetal x={96} y={760} scale={0.88} rotate={34} fill={isDark ? '#FF8EC0' : '#FF9AC6'} opacity={0.8} />
          <SakuraPetal x={198} y={885} scale={0.72} rotate={-28} fill={isDark ? '#FFC4DE' : '#FFFFFF'} opacity={0.86} />
          <SakuraPetal x={320} y={962} scale={0.85} rotate={62} fill={isDark ? '#FFA3CB' : '#FFB3D4'} opacity={0.78} />
          <SakuraPetal x={440} y={928} scale={0.58} rotate={-18} fill={isDark ? '#FF8EC0' : '#FFFFFF'} opacity={0.82} />
          <SakuraPetal x={495} y={138} scale={0.62} rotate={44} fill={isDark ? '#FFB8D8' : '#FFB3D4'} opacity={0.72} />
          <SakuraPetal x={655} y={695} scale={0.65} rotate={24} fill={isDark ? '#FFD1E6' : '#FFFFFF'} opacity={0.78} />
        </svg>
      )}

      {/* 4. MEADOW: Snow-dusted alpine valley (no top-right sun), grounded spruce groves, split-rail fence, winding trail & lifted dirt bank */}
      {theme === 'meadow' && (
        <>
          <svg viewBox="0 0 800 1100" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMin slice">
            {isDark ? (
              <g fill="#E2E8F0">
                <circle cx="96" cy="72" r="1.7" opacity="0.72" />
                <circle cx="212" cy="118" r="1.4" opacity="0.58" />
                <circle cx="388" cy="58" r="1.9" opacity="0.78" />
                <circle cx="546" cy="98" r="1.4" opacity="0.62" />
                <circle cx="668" cy="64" r="1.6" opacity="0.66" />
                <circle cx="742" cy="134" r="1.3" opacity="0.52" />
              </g>
            ) : (
              <>
                <path d="M-24 128 Q165 98 360 124 Q455 138 545 112 Q440 126 348 110 Q158 84 -24 114 Z" fill="#FFFFFF" opacity="0.58" />
                <FluffyCloud x={608} y={126} scale={0.94} fill="#FFFFFF" shadowFill="#CCE9F4" opacity={0.80} />
                <FluffyCloud x={186} y={174} scale={0.72} fill="#FFFFFF" shadowFill="#D8F1F8" opacity={0.66} />
              </>
            )}
            <g fill="none" stroke={isDark ? '#94A3B8' : '#40756D'} strokeWidth="2" strokeLinecap="round" opacity={isDark ? 0.30 : 0.44}>
              <path d="M312 142 Q321 134 330 142 Q339 134 348 142" />
              <path d="M358 164 Q364 158 370 164 Q376 158 382 164" />
            </g>
          </svg>

          <svg viewBox="0 0 800 1100" className="absolute inset-0 w-full h-full" preserveAspectRatio="xMidYMax slice">
            <defs>
              <radialGradient id={`${uid}-valleyGlow`} cx="22%" cy="88%" r="65%">
                <stop offset="0%" stopColor={isDark ? '#38BDF8' : '#FFF4C8'} stopOpacity={isDark ? 0.14 : 0.58} />
                <stop offset="55%" stopColor={isDark ? '#1E3A5F' : '#EBFCE5'} stopOpacity={isDark ? 0.06 : 0.22} />
                <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0" />
              </radialGradient>
              <linearGradient id={`${uid}-meadowFarMtn`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#25394F' : '#9EC2CE'} />
                <stop offset="100%" stopColor={isDark ? '#182A3B' : '#79AAB1'} />
              </linearGradient>
              <linearGradient id={`${uid}-meadowMtn`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#1F3B42' : '#7BA8A5'} />
                <stop offset="100%" stopColor={isDark ? '#132828' : '#588D82'} />
              </linearGradient>
              <linearGradient id={`${uid}-meadowRoad`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#5C4432' : '#DFBE8E'} />
                <stop offset="100%" stopColor={isDark ? '#3E2B1E' : '#BA8852'} />
              </linearGradient>
              <linearGradient id={`${uid}-meadowBank`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor={isDark ? '#4E3727' : '#B57F49'} />
                <stop offset="100%" stopColor={isDark ? '#332218' : '#8A5B31'} />
              </linearGradient>
            </defs>

            {/* Soft horizon morning glow emerging behind left peaks */}
            <ellipse cx="168" cy="780" rx="380" ry="185" fill={`url(#${uid}-valleyGlow)`} />

            {/* Far misty snow-dusted alpine peaks */}
            <path d="M0 806 L112 732 L212 780 L338 712 L462 778 L586 724 L696 774 L800 728 L800 1100 L0 1100 Z" fill={`url(#${uid}-meadowFarMtn)`} />
            <g fill={isDark ? '#47657A' : '#EEF8F9'} opacity={isDark ? 0.42 : 0.78}>
              <polygon points="112,732 142,750 124,748 112,758 96,749" />
              <polygon points="338,712 376,736 352,734 336,746 318,733" />
              <polygon points="586,724 620,746 598,744 584,756 566,742" />
              <polygon points="800,728 800,750 778,744" />
            </g>

            {/* Nearer alpine mountain range with faceted light */}
            <path
              d="M0 842 L84 786 L184 824 L274 762 L392 824 L498 776 L622 828 L718 772 L800 818 L800 1100 L0 1100 Z"
              fill={`url(#${uid}-meadowMtn)`}
            />
            <g fill={isDark ? '#2B4E52' : '#BDDAD4'} opacity={isDark ? 0.44 : 0.62}>
              <polygon points="84,786 184,824 148,864 118,864" />
              <polygon points="274,762 392,824 348,874 304,874" />
              <polygon points="498,776 622,828 576,874 528,874" />
              <polygon points="718,772 800,818 800,864 736,864" />
            </g>

            {/* Forested foothills + pines seated right into the slopes */}
            <path
              d="M0 870 Q140 812 290 858 Q455 898 615 838 Q715 804 800 842 L800 1100 L0 1100 Z"
              fill={isDark ? '#163D30' : '#7BC486'}
            />
            <PineTree x={94} baseY={850} scale={0.72} fill={isDark ? '#0D2A20' : '#287A48'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={142} baseY={842} scale={0.92} fill={isDark ? '#0B241B' : '#1F693E'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={188} baseY={854} scale={0.64} fill={isDark ? '#0F3226' : '#2F8752'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={232} baseY={862} scale={0.56} fill={isDark ? '#123A2C' : '#35915A'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={612} baseY={856} scale={0.66} fill={isDark ? '#0F3226' : '#2F8752'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={658} baseY={840} scale={0.88} fill={isDark ? '#0B241B' : '#1F693E'} highlightFill={isDark ? '#245240' : '#4BA36E'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={706} baseY={832} scale={0.78} fill={isDark ? '#0D2A20' : '#287A48'} trunkFill={isDark ? '#36241C' : '#68473C'} />
            <PineTree x={754} baseY={842} scale={0.68} fill={isDark ? '#0F3226' : '#2F8752'} trunkFill={isDark ? '#36241C' : '#68473C'} />

            {/* Rolling meadow hills tucking mountain pine trunks into terrain */}
            <path d="M0 886 Q205 842 420 894 Q620 936 800 870 L800 1100 L0 1100 Z" fill={isDark ? '#113025' : '#53AF67'} />
            <path d="M0 886 Q205 842 420 894" fill="none" stroke={isDark ? '#265E47' : '#8AD986'} strokeWidth="2.5" opacity="0.58" />
            <path d="M0 932 Q230 896 465 934 Q645 960 800 914 L800 1100 L0 1100 Z" fill={isDark ? '#0D251C' : '#389050'} />

            {/* Winding dirt trail disappearing over the rolling meadow hill before the mountains */}
            <path d="M398 889.0 Q412 892.0 426 895.3 C448 932 496 994 535 1100 L210 1100 L264 1020 C332 964 388 928 398 889.0 Z" fill={isDark ? '#261B13' : '#966F46'} opacity="0.42" />
            <path d="M401 889.6 Q412 892.0 421 894.2 C442 932 486 996 512 1100 L236 1100 L282 1022 C348 966 394 928 401 889.6 Z" fill={`url(#${uid}-meadowRoad)`} />
            <path d="M409 892.0 C406 928 364 966 314 1022 L288 1068" fill="none" stroke={isDark ? '#70553E' : '#ECCFA5'} strokeWidth="4.2" strokeLinecap="round" opacity="0.40" />

            {/* Rustic split-rail wooden fence curving along trail */}
            <g stroke={isDark ? '#5A4637' : '#8C6239'} strokeLinecap="round">
              <line x1="466" y1="938" x2="465" y2="964" strokeWidth="3.6" />
              <line x1="496" y1="958" x2="494" y2="988" strokeWidth="4.2" />
              <line x1="532" y1="980" x2="529" y2="1014" strokeWidth="4.8" />
              <line x1="465" y1="944" x2="531" y2="988" strokeWidth="2.6" />
              <line x1="465" y1="955" x2="530" y2="1001" strokeWidth="2.6" />
            </g>

            {/* Foreground pine trees planted in the ground with soft contact shadows */}
            <PineTree x={58} baseY={956} scale={1.36} fill={isDark ? '#071912' : '#185C35'} highlightFill={isDark ? '#245842' : '#49A26D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
            <PineTree x={126} baseY={972} scale={1.02} fill={isDark ? '#0A2219' : '#207041'} highlightFill={isDark ? '#327054' : '#65BC87'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
            <PineTree x={184} baseY={962} scale={0.74} fill={isDark ? '#0E2C20' : '#2A804D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
            <PineTree x={742} baseY={938} scale={1.38} fill={isDark ? '#071912' : '#185C35'} highlightFill={isDark ? '#245842' : '#49A26D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
            <PineTree x={672} baseY={954} scale={1.08} fill={isDark ? '#0A2219' : '#207041'} highlightFill={isDark ? '#327054' : '#65BC87'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />
            <PineTree x={610} baseY={960} scale={0.74} fill={isDark ? '#0E2C20' : '#2A804D'} trunkFill={isDark ? '#36241C' : '#68473C'} groundShadowFill={isDark ? 'rgba(4,12,9,0.56)' : 'rgba(20,66,34,0.34)'} />

            {/* Warm earthen dirt layer at bottom + grass verge & pebbles */}
            <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000 L800 1100 L0 1100 Z" fill={`url(#${uid}-meadowBank)`} />
            <path d="M0 1006 Q145 992 285 1010 Q480 1024 800 1000" fill="none" stroke={isDark ? '#1A3B28' : '#489C59'} strokeWidth="4" strokeLinecap="round" opacity="0.72" />
            <g fill={isDark ? '#6D523D' : '#784E29'} opacity={isDark ? 0.56 : 0.44}>
              <circle cx="95" cy="1028" r="3" /><circle cx="176" cy="1040" r="2.4" /><circle cx="298" cy="1032" r="2.8" />
              <circle cx="445" cy="1038" r="3.2" /><circle cx="562" cy="1028" r="2.5" /><circle cx="695" cy="1034" r="3" />
              <circle cx="386" cy="988" r="2.2" /><circle cx="348" cy="1008" r="2.4" />
            </g>
            <g stroke={isDark ? '#2A6043' : '#3A8B4C'} strokeWidth="2.6" fill="none" strokeLinecap="round" opacity="0.82">
              <path d="M44 1004 Q38 986 32 974" /><path d="M48 1004 Q50 982 56 970" />
              <path d="M242 1004 Q236 988 228 978" /><path d="M248 1004 Q254 986 262 976" />
              <path d="M542 1012 Q536 996 530 986" /><path d="M548 1012 Q554 994 562 984" />
              <path d="M752 1002 Q746 984 740 972" /><path d="M758 1002 Q762 982 770 972" />
            </g>

            {/* Wildflowers bordering the trail & grass */}
            <g>
              <circle cx="218" cy="988" r="4.5" fill={isDark ? '#E2E8F0' : '#FFF8DC'} />
              <circle cx="218" cy="988" r="1.8" fill="#F59E0B" />
              <circle cx="256" cy="998" r="4" fill="#FFE066" />
              <circle cx="520" cy="994" r="4.2" fill={isDark ? '#E2E8F0' : '#FFF8DC'} />
              <circle cx="520" cy="994" r="1.8" fill="#F59E0B" />
              <circle cx="576" cy="1002" r="3.8" fill="#FFE066" />
              <circle cx="628" cy="990" r="3.5" fill="#FFCCD5" />
            </g>

            {isDark && (
              <g fill="#FDE68A" opacity="0.82">
                <circle cx="154" cy="924" r="2.2" />
                <circle cx="210" cy="942" r="1.8" />
                <circle cx="590" cy="926" r="2.1" />
                <circle cx="642" cy="912" r="1.6" />
                <circle cx="484" cy="974" r="1.9" />
              </g>
            )}
          </svg>
        </>
      )}

      {/* 5. AURORA: Twinkling starry sky + authentic green/cyan/violet Aurora Borealis curtains + pine ridge */}
      {theme === 'aurora' && (
        <svg viewBox="0 0 800 1100" className="w-full h-full" preserveAspectRatio="none">
          <defs>
            <linearGradient id={`${uid}-auroraCurtainGreen`} x1="0" y1="1" x2="0.15" y2="0">
              <stop offset="0%" stopColor={isDark ? '#00F59B' : '#059669'} stopOpacity={isDark ? '0.62' : '0.46'} />
              <stop offset="45%" stopColor={isDark ? '#10B981' : '#06B6D4'} stopOpacity={isDark ? '0.42' : '0.32'} />
              <stop offset="80%" stopColor={isDark ? '#06B6D4' : '#8B5CF6'} stopOpacity={isDark ? '0.22' : '0.20'} />
              <stop offset="100%" stopColor="#A855F7" stopOpacity="0" />
            </linearGradient>
            <linearGradient id={`${uid}-auroraCurtainViolet`} x1="0" y1="1" x2="0.2" y2="0">
              <stop offset="0%" stopColor={isDark ? '#2DD4BF' : '#0EA5E9'} stopOpacity={isDark ? '0.52' : '0.36'} />
              <stop offset="48%" stopColor={isDark ? '#8B5CF6' : '#7C3AED'} stopOpacity={isDark ? '0.44' : '0.30'} />
              <stop offset="85%" stopColor={isDark ? '#EC4899' : '#D946EF'} stopOpacity={isDark ? '0.28' : '0.18'} />
              <stop offset="100%" stopColor="#EC4899" stopOpacity="0" />
            </linearGradient>
            <linearGradient id={`${uid}-auroraCurtainLower`} x1="0" y1="1" x2="0" y2="0">
              <stop offset="0%" stopColor={isDark ? '#00E676' : '#10B981'} stopOpacity={isDark ? '0.44' : '0.30'} />
              <stop offset="60%" stopColor={isDark ? '#22D3EE' : '#06B6D4'} stopOpacity={isDark ? '0.24' : '0.18'} />
              <stop offset="100%" stopColor="#8B5CF6" stopOpacity="0" />
            </linearGradient>
          </defs>

          {/* Upper shimmering violet-magenta-teal Aurora curtain */}
          <path
            d="M-40 245 Q140 90 320 225 T640 120 T850 185 L850 38 Q620 -25 360 72 T-40 60 Z"
            fill={`url(#${uid}-auroraCurtainViolet)`}
          />
          {/* Main electric emerald-cyan-violet Aurora ribbon */}
          <path
            d="M-40 310 Q180 120 400 280 T850 140 L850 325 Q620 405 390 305 T-40 420 Z"
            fill={`url(#${uid}-auroraCurtainGreen)`}
          />
          {/* Subtle lower horizon green/cyan shimmer */}
          <path
            d="M-40 835 Q200 715 440 825 T850 755 L850 1000 L-40 1000 Z"
            fill={`url(#${uid}-auroraCurtainLower)`}
          />

          {/* Twinkling starfield across upper sky */}
          <g>
            <SparkleStar cx={110} cy={92} r={10} fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.92 : 0.45} />
            <SparkleStar cx={680} cy={78} r={9} fill={isDark ? '#E0F2FE' : '#0F766E'} opacity={isDark ? 0.88 : 0.42} />
            <SparkleStar cx={420} cy={62} r={7} fill={isDark ? '#D1FAE5' : '#6D28D9'} opacity={isDark ? 0.82 : 0.36} />
            <SparkleStar cx={255} cy={175} r={6} fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.72 : 0.32} />
            <SparkleStar cx={590} cy={220} r={6.5} fill={isDark ? '#F5D0FE' : '#7C3AED'} opacity={isDark ? 0.78 : 0.34} />
            <circle cx="62" cy="188" r="2.2" fill={isDark ? '#FFFFFF' : '#334155'} opacity={isDark ? 0.75 : 0.35} />
            <circle cx="178" cy="54" r="2.4" fill={isDark ? '#E0F2FE' : '#334155'} opacity={isDark ? 0.8 : 0.32} />
            <circle cx="315" cy="96" r="1.9" fill={isDark ? '#FFFFFF' : '#334155'} opacity={isDark ? 0.7 : 0.28} />
            <circle cx="488" cy="118" r="2.3" fill={isDark ? '#D1FAE5' : '#0F766E'} opacity={isDark ? 0.8 : 0.35} />
            <circle cx="555" cy="48" r="2.0" fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.75 : 0.3} />
            <circle cx="742" cy="168" r="2.2" fill={isDark ? '#E0F2FE' : '#334155'} opacity={isDark ? 0.78 : 0.34} />
            <circle cx="760" cy="276" r="1.8" fill={isDark ? '#FFFFFF' : '#334155'} opacity={isDark ? 0.65 : 0.26} />
            <circle cx="46" cy="292" r="1.9" fill={isDark ? '#D1FAE5' : '#0F766E'} opacity={isDark ? 0.68 : 0.28} />
            <circle cx="356" cy="215" r="1.7" fill={isDark ? '#FFFFFF' : '#4338CA'} opacity={isDark ? 0.6 : 0.24} />
            <circle cx="628" cy="145" r="1.8" fill={isDark ? '#F5D0FE' : '#7C3AED'} opacity={isDark ? 0.65 : 0.28} />
            <circle cx="144" cy="255" r="1.6" fill={isDark ? '#FFFFFF' : '#334155'} opacity={isDark ? 0.62 : 0.24} />
            <circle cx="430" cy="180" r="1.6" fill={isDark ? '#E0F2FE' : '#0F766E'} opacity={isDark ? 0.58 : 0.24} />
          </g>

          {/* Distant snowy arctic mountain range */}
          <path
            d="M0 985 L95 905 L185 960 L300 882 L430 968 L545 896 L675 965 L758 912 L800 946 L800 1100 L0 1100 Z"
            fill={isDark ? '#0D1E33' : '#335C67'}
            opacity={isDark ? 0.92 : 0.68}
          />
          {/* Foreground dark pine silhouette horizon */}
          <path
            d="M0 1018 Q220 978 440 1012 T800 988 L800 1100 L0 1100 Z"
            fill={isDark ? '#040B16' : '#0F2A3A'}
          />
          <PineTree x={68} baseY={1028} scale={1.15} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
          <PineTree x={122} baseY={1032} scale={0.85} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
          <PineTree x={718} baseY={1016} scale={1.25} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
          <PineTree x={662} baseY={1022} scale={0.9} fill={isDark ? '#040B16' : '#0F2A3A'} trunkFill={isDark ? '#040B16' : '#0F2A3A'} />
        </svg>
      )}
    </div>
  );
};

const getTemplateIcon = (id: string) => {
  switch (id) {
    case 'journal':
      return BookOpen;
    case 'meeting':
      return Users;
    case 'todo':
      return CheckSquare;
    case 'study':
      return GraduationCap;
    case 'weekly':
      return CalendarDays;
    case 'project':
      return Rocket;
    default:
      return LayoutTemplate;
  }
};

interface NoteTemplatesModalProps {
  hasExistingContent: boolean;
  onApply: (template: NoteTemplate, mode: 'replace' | 'append') => void;
  onClose: () => void;
}

export const NoteTemplatesModal: React.FC<NoteTemplatesModalProps> = ({
  hasExistingContent,
  onApply,
  onClose,
}) => {
  const [pendingTemplate, setPendingTemplate] = useState<NoteTemplate | null>(null);

  return (
    <div
      className="fixed inset-0 z-[80] flex items-center justify-center p-4 bg-black/55 backdrop-blur-xs"
      onClick={onClose}
    >
      <motion.div
        role="dialog"
        aria-modal="true"
        aria-label="Note templates"
        data-testid="note-templates-modal"
        initial={{ opacity: 0, scale: 0.95, y: 10 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        exit={{ opacity: 0, scale: 0.95, y: 10 }}
        transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-[440px] max-h-[calc(100vh-36px)] overflow-y-auto no-scrollbar rounded-[22px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/12 dark:border-white/12 shadow-[0_20px_54px_-12px_rgba(20,12,32,0.38)] p-4 sm:p-5"
      >
        <div className="flex items-start justify-between gap-3 mb-3.5">
          <div>
            <h2 className="text-[16px] font-bold text-[#1E1A24] dark:text-[#F5EFFB] leading-tight">
              Note Templates
            </h2>
            <p className="text-[12px] text-[#6E677D] dark:text-[#A196B4] mt-0.5">
              Start fast with a ready-made structure
            </p>
          </div>
          <button
            type="button"
            aria-label="Close templates"
            onClick={onClose}
            className="w-8 h-8 rounded-full flex items-center justify-center text-[#6E677D] dark:text-[#A196B4] hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] cursor-pointer transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="grid grid-cols-2 gap-2.5">
          {NOTE_TEMPLATES.map((tpl) => {
            const Icon = getTemplateIcon(tpl.id);
            const isPending = pendingTemplate?.id === tpl.id;
            return (
              <button
                key={tpl.id}
                type="button"
                data-testid={`note-template-card-${tpl.id}`}
                onClick={() => {
                  if (hasExistingContent) {
                    setPendingTemplate(tpl);
                  } else {
                    onApply(tpl, 'replace');
                  }
                }}
                className={`text-left p-3 rounded-[15px] border transition-all duration-150 cursor-pointer active:scale-[0.98] flex flex-col gap-2 ${
                  isPending
                    ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[var(--primary-purple)]/80 ring-2 ring-[var(--primary-purple)]/18'
                    : 'bg-[#F8F7FA] dark:bg-[#24202B] border-[#1E1A24]/[0.07] dark:border-white/[0.08] hover:bg-[#F2EEF7] dark:hover:bg-[#2C2735]'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="w-7 h-7 rounded-[9px] bg-white dark:bg-[#1B1524] border border-[#1E1A24]/[0.08] dark:border-white/[0.08] flex items-center justify-center text-[var(--accent-text)]">
                    <Icon className="w-3.5 h-3.5" />
                  </span>
                  <span className="text-[10px] font-semibold uppercase tracking-wide text-[#7E7690] dark:text-[#9D93AE]">
                    {tpl.category}
                  </span>
                </div>
                <div>
                  <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] leading-snug">
                    {tpl.label}
                  </div>
                  <div className="text-[11px] text-[#6E677D] dark:text-[#A196B4] leading-snug mt-0.5">
                    {tpl.subtitle}
                  </div>
                </div>
                <div className="pt-0.5 space-y-1 opacity-70" aria-hidden="true">
                  {tpl.lines
                    .filter((l) => l.kind !== 'blank')
                    .slice(0, 3)
                    .map((line, i) => (
                      <div key={i} className="flex items-center gap-1.5">
                        {line.kind === 'checkbox' && (
                          <span className="w-2 h-2 rounded-[2px] border border-[var(--accent-text)]/70 shrink-0" />
                        )}
                        {line.kind === 'bullet' && (
                          <span className="w-1.5 h-1.5 rounded-full bg-[var(--accent-text)]/65 shrink-0" />
                        )}
                        {line.kind === 'numbered' && (
                          <span className="text-[8px] font-bold text-[var(--accent-text)]/80 leading-none shrink-0">
                            {line.num}.
                          </span>
                        )}
                        <span
                          className={`h-[3px] rounded-full ${
                            line.kind === 'heading'
                              ? 'w-2/3 bg-[#1E1A24]/38 dark:bg-white/42'
                              : 'w-4/5 bg-[#1E1A24]/18 dark:bg-white/22'
                          }`}
                        />
                      </div>
                    ))}
                </div>
              </button>
            );
          })}
        </div>

        {pendingTemplate && (
          <div className="mt-3.5 p-3 rounded-[14px] bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[var(--primary-purple)]/35 flex flex-col sm:flex-row sm:items-center justify-between gap-2.5">
            <span className="text-[12px] font-medium text-[#2A1B42] dark:text-[#EFE4FF]">
              Add <strong>{pendingTemplate.label}</strong> to this note?
            </span>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                data-testid="note-template-append-btn"
                onClick={() => onApply(pendingTemplate, 'append')}
                className="px-3 py-1.5 rounded-lg bg-white dark:bg-[#1C1921] border border-[var(--primary-purple)]/40 text-[11.5px] font-semibold text-[var(--accent-text)] hover:brightness-95 cursor-pointer transition-all"
              >
                Append below
              </button>
              <button
                type="button"
                data-testid="note-template-replace-btn"
                onClick={() => onApply(pendingTemplate, 'replace')}
                className="px-3 py-1.5 rounded-lg bg-[var(--primary-purple)] text-[11.5px] font-semibold text-white hover:brightness-110 cursor-pointer transition-all"
              >
                Replace note
              </button>
            </div>
          </div>
        )}
      </motion.div>
    </div>
  );
};
