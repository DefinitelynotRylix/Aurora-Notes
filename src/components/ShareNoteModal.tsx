import React, { useState, useMemo, useEffect } from 'react';
import { Note, PageBackground, SerializedInkStroke } from '../types';
import {
  Share2,
  FolderOpen,
  FileText,
  Image as ImageIcon,
  Check,
  X,
  Copy,
  Download
} from 'lucide-react';
import {
  decryptStoragePayload,
  ENC_STORAGE_PREFIX,
  getNotePngExportPalette,
  NotePngExportPalette,
} from '../utils/editorRules';
import { getAllowedShareFormats } from '../utils/handwriting';
import {
  buildNoteThemeSvgDataUrl,
  getNoteThemePngPalette,
  normalizeNoteTheme,
  type NoteTheme,
} from '../utils/noteThemes';
import { renderInkPageToCanvasContext } from './HandwritingCanvas';

export type ShareFormat = 'md' | 'png';

interface ShareNoteModalProps {
  notes: Note[];
  onClose: () => void;
}

function maybeDecryptField(val: string | undefined): string {
  if (!val) return '';
  return val.startsWith(ENC_STORAGE_PREFIX) ? decryptStoragePayload(val) : val;
}

function decryptNoteFields(note: Note): Note {
  return {
    ...note,
    title: maybeDecryptField(note.title),
    content: maybeDecryptField(note.content),
    category: maybeDecryptField(note.category),
    tags: (note.tags || []).map((t) => maybeDecryptField(t)),
    checklist: (note.checklist || []).map((item) => ({
      ...item,
      text: maybeDecryptField(item.text),
    })),
    images: (note.images || []).map((img) => ({
      ...img,
      dataUrl: maybeDecryptField(img.dataUrl),
    })),
  };
}

export interface ParsedNoteBlock {
  type: 'line' | 'image';
  text?: string;
  hasCheckbox?: boolean;
  checked?: boolean;
  hasBullet?: boolean;
  imageSrc?: string;
  isExpanded?: boolean;
}

export function parseNoteHtmlToBlocks(rawHtml: string, noteImages?: Note['images']): {
  blocks: ParsedNoteBlock[];
  imageUrls: string[];
} {
  const blocks: ParsedNoteBlock[] = [];
  const imageUrls: string[] = [];

  if (!rawHtml && (!noteImages || noteImages.length === 0)) {
    return { blocks, imageUrls };
  }

  try {
    const doc = new DOMParser().parseFromString(rawHtml || '', 'text/html');
    const children = Array.from(doc.body.childNodes);

    const processElement = (node: ChildNode) => {
      if (node.nodeType === Node.TEXT_NODE) {
        const txt = (node.textContent || '').replace(/\u200B/g, '').trim();
        if (txt) {
          blocks.push({ type: 'line', text: txt });
        }
        return;
      }
      if (!(node instanceof HTMLElement)) return;

      if (node.classList.contains('aurora-image-block') || node.tagName === 'IMG') {
        const imgEl = node.tagName === 'IMG' ? (node as HTMLImageElement) : node.querySelector('img');
        const src = maybeDecryptField(imgEl?.getAttribute('src') || '');
        if (src) {
          imageUrls.push(src);
          blocks.push({
            type: 'image',
            imageSrc: src,
            isExpanded: node.getAttribute('data-expanded') === 'true',
          });
        }
        return;
      }

      const inlineImgs = Array.from(node.querySelectorAll('img'));
      const cb = node.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
      const hasCheckbox =
        node.getAttribute('data-checklist') === 'true' || Boolean(cb);
      const checked = Boolean(
        cb &&
          (cb.getAttribute('data-checked') === 'true' ||
            cb.checked ||
            cb.hasAttribute('checked'))
      );
      const hasBullet =
        node.getAttribute('data-bullet') === 'true' ||
        Boolean(node.querySelector('.aurora-line-bullet')) ||
        node.tagName === 'LI';

      const clone = node.cloneNode(true) as HTMLElement;
      clone.querySelectorAll('input[type="checkbox"], .aurora-line-bullet, img').forEach((el) => el.remove());
      const cleanLineText = (clone.textContent || '').replace(/\u200B/g, '').trim();

      if (cleanLineText || hasCheckbox || hasBullet) {
        blocks.push({
          type: 'line',
          text: cleanLineText,
          hasCheckbox,
          checked,
          hasBullet,
        });
      }

      inlineImgs.forEach((img) => {
        const src = maybeDecryptField(img.getAttribute('src') || '');
        if (src) {
          imageUrls.push(src);
          blocks.push({
            type: 'image',
            imageSrc: src,
            isExpanded: false,
          });
        }
      });
    };

    children.forEach(processElement);
  } catch {
    const fallback = (rawHtml || '').replace(/<[^>]*>/g, '').trim();
    if (fallback) {
      fallback.split('\n').forEach((l) => blocks.push({ type: 'line', text: l }));
    }
  }

  // Also include any images from note.images not already in imageUrls
  (noteImages || []).forEach((img) => {
    const decryptedUrl = maybeDecryptField(img.dataUrl);
    if (decryptedUrl && !imageUrls.includes(decryptedUrl)) {
      imageUrls.push(decryptedUrl);
      blocks.push({
        type: 'image',
        imageSrc: decryptedUrl,
        isExpanded: Boolean(img.isExpanded),
      });
    }
  });

  return { blocks, imageUrls };
}

export function formatSingleNote(
  rawNote: Note,
  _embedFullDataUriInMarkdown: boolean = false
): string {
  const note = decryptNoteFields(rawNote);
  const title = (note.title || '').trim() || 'Untitled Note';
  const updatedStr = new Date(note.updatedAt || Date.now()).toLocaleString();
  const tagsList = (note.tags || []).map((t) => t.trim().replace(/^#/, '')).filter(Boolean);
  const { blocks } = parseNoteHtmlToBlocks(note.content, note.images);

  const metaParts: string[] = [];
  if (note.category) metaParts.push(`**Category:** ${note.category}`);
  if (tagsList.length > 0) metaParts.push(`**Tags:** ${tagsList.map((t) => `#${t}`).join(' ')}`);
  metaParts.push(`**Updated:** ${updatedStr}`);

  // Markdown (.md) files do not export images — only note text, bullets, and checkboxes
  const bodyLines = blocks
    .filter((blk) => blk.type === 'line')
    .map((blk) => {
      const text = blk.text || '';
      if (blk.hasCheckbox) {
        return `- [${blk.checked ? 'x' : ' '}] ${text}`;
      }
      if (blk.hasBullet) {
        return `- ${text}`;
      }
      return text;
    });

  const cleanBody = bodyLines.join('\n').trim();

  const checklistSection =
    note.checklist && note.checklist.length > 0
      ? `\n### Checklist\n` +
        note.checklist.map((item) => `- [${item.completed ? 'x' : ' '}] ${item.text}`).join('\n') +
        '\n'
      : '';

  return (
    [
      `# ${title}`,
      '',
      `> ${metaParts.join(' | ')}`,
      '',
      cleanBody ? `${cleanBody}\n` : '',
      checklistSection,
    ]
      .filter((line) => line !== undefined)
      .join('\n')
      .trim() + '\n'
  );
}

export function formatNotesForShare(
  notes: Note[],
  embedFullDataUriInMarkdown: boolean = false
): string {
  if (!notes.length) return '';
  if (notes.length === 1) return formatSingleNote(notes[0], embedFullDataUriInMarkdown);
  const divider = '\n\n---\n\n';
  return (
    notes
      .map((n) => formatSingleNote(n, embedFullDataUriInMarkdown).trimEnd())
      .join(divider) + '\n'
  );
}

export function sanitizeTitleForFileName(rawTitle: string): string {
  const raw = (rawTitle || 'Untitled_Note').trim();
  return (
    raw
      .replace(/[^a-zA-Z0-9._\- ]/g, '')
      .trim()
      .replace(/\s+/g, '_')
      .slice(0, 48) || 'Aurora_Note'
  );
}

export function getUniqueNoteFileNames(notes: Note[], format: ShareFormat): string[] {
  const usedLower = new Set<string>();
  return notes.map((rawNote) => {
    const plain = decryptNoteFields(rawNote);
    const base = sanitizeTitleForFileName(plain.title);
    let candidate = `${base}.${format}`;
    let counter = 2;
    while (usedLower.has(candidate.toLowerCase())) {
      candidate = `${base}_${counter}.${format}`;
      counter++;
    }
    usedLower.add(candidate.toLowerCase());
    return candidate;
  });
}

export function getSuggestedFileName(notes: Note[], format: ShareFormat): string {
  if (notes.length === 1) {
    const plain = decryptNoteFields(notes[0]);
    const clean = sanitizeTitleForFileName(plain.title);
    return `${clean}.${format}`;
  }
  if (format === 'md') {
    const names = getUniqueNoteFileNames(notes, 'md');
    return `${notes.length} separate .md files (${names.join(', ')})`;
  }
  const datePart = new Date().toISOString().slice(0, 10);
  return `Aurora_Notes_${notes.length}_${datePart}.${format}`;
}

async function loadHtmlImage(src: string): Promise<HTMLImageElement | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = src;
  });
}

function wrapCanvasText(
  ctx: CanvasRenderingContext2D,
  text: string,
  maxWidth: number
): string[] {
  if (!text) return [''];
  const words = text.split(/\s+/);
  const lines: string[] = [];
  let current = '';

  for (const word of words) {
    const candidate = current ? `${current} ${word}` : word;
    if (ctx.measureText(candidate).width <= maxWidth) {
      current = candidate;
    } else {
      if (current) lines.push(current);
      current = word;
    }
  }
  if (current) lines.push(current);
  return lines.length > 0 ? lines : [''];
}

export async function renderNotesToFullLengthPngDataUrl(
  rawNotes: Note[],
  options?: { isDark?: boolean }
): Promise<string> {
  const plainNotes = rawNotes.map(decryptNoteFields);
  const isDark =
    options?.isDark ??
    (typeof document !== 'undefined' &&
      document.documentElement.classList.contains('dark'));
  const width = 900;
  const outerPad = 36;
  const cardPad = 36;
  const contentWidth = width - outerPad * 2 - cardPad * 2;

  const measureCanvas = document.createElement('canvas');
  const mCtx = measureCanvas.getContext('2d');
  if (!mCtx) return '';

  interface MeasuredCard {
    palette: NotePngExportPalette;
    noteTheme: NoteTheme;
    themeFooterBg?: string;
    titleLines: string[];
    dateStr: string;
    tagsStr: string;
    items: Array<
      | {
          kind: 'line';
          lines: string[];
          hasCheckbox: boolean;
          checked: boolean;
          hasBullet: boolean;
        }
      | {
          kind: 'image';
          img: HTMLImageElement;
          drawW: number;
          drawH: number;
        }
      | {
          kind: 'ink';
          background: PageBackground;
          strokes: SerializedInkStroke[];
          drawW: number;
          drawH: number;
        }
    >;
    cardHeight: number;
  }

  const measuredCards: MeasuredCard[] = [];
  let totalCanvasHeight = outerPad;

  for (const note of plainNotes) {
    let cardH = cardPad;
    const title = (note.title || '').trim() || 'Untitled Note';
    mCtx.font = 'bold 34px Inter, system-ui, sans-serif';
    const titleLines = wrapCanvasText(mCtx, title, contentWidth);
    cardH += titleLines.length * 42 + 12;

    const dateStr = `Updated ${new Date(note.updatedAt || Date.now()).toLocaleString()}`;
    cardH += 30;

    const tagsList = (note.tags || []).map((t) => t.trim().replace(/^#/, '')).filter(Boolean);
    const tagsStr = tagsList.map((t) => `#${t}`).join('   ');
    if (tagsStr) {
      cardH += 40;
    }
    cardH += 26; // divider

    const { blocks } = parseNoteHtmlToBlocks(note.content, note.images);
    const items: MeasuredCard['items'] = [];

    for (const blk of blocks) {
      if (blk.type === 'image' && blk.imageSrc) {
        const loaded = await loadHtmlImage(blk.imageSrc);
        if (loaded && loaded.width > 0 && loaded.height > 0) {
          const targetMaxW = blk.isExpanded ? contentWidth : Math.round(contentWidth * 0.62);
          const scale = targetMaxW / loaded.width;
          const drawW = Math.max(160, Math.round(loaded.width * scale));
          const drawH = Math.min(1100, Math.max(110, Math.round(loaded.height * scale)));
          items.push({ kind: 'image', img: loaded, drawW, drawH });
          cardH += drawH + 20;
        }
      } else if (blk.type === 'line') {
        const indent = (blk.hasCheckbox ? 38 : 0) + (blk.hasBullet ? 26 : 0);
        mCtx.font = '500 23px Inter, system-ui, sans-serif';
        const wrapped = wrapCanvasText(mCtx, blk.text || '', contentWidth - indent);
        items.push({
          kind: 'line',
          lines: wrapped,
          hasCheckbox: Boolean(blk.hasCheckbox),
          checked: Boolean(blk.checked),
          hasBullet: Boolean(blk.hasBullet),
        });
        cardH += wrapped.length * 32 + 10;
      }
    }

    if (note.checklist && note.checklist.length > 0) {
      for (const item of note.checklist) {
        mCtx.font = '500 23px Inter, system-ui, sans-serif';
        const wrapped = wrapCanvasText(mCtx, item.text || '', contentWidth - 38);
        items.push({
          kind: 'line',
          lines: wrapped,
          hasCheckbox: true,
          checked: Boolean(item.completed),
          hasBullet: false,
        });
        cardH += wrapped.length * 32 + 10;
      }
    }

    const inkStrokes = note.inkStrokes || [];
    const activeInkStrokes = inkStrokes.filter((s) => !s.isErased);
    if ((note.inkPages && note.inkPages.length > 0) || activeInkStrokes.length > 0) {
      const pages =
        note.inkPages && note.inkPages.length > 0
          ? [...note.inkPages].sort((a, b) => a.pageIndex - b.pageIndex)
          : [
              {
                id: `${note.id}-page-0`,
                noteId: note.id,
                pageIndex: 0,
                background: 'BLANK' as PageBackground,
                createdAt: note.createdAt,
              },
            ];
      for (const page of pages) {
        const pageStrokes = activeInkStrokes.filter((s) => s.pageId === page.id);
        if (pageStrokes.length > 0 || note.noteType === 'HANDWRITING') {
          const drawW = contentWidth;
          const drawH = Math.round(contentWidth * 0.85);
          items.push({
            kind: 'ink',
            background: page.background,
            strokes: pageStrokes,
            drawW,
            drawH,
          });
          cardH += drawH + 20;
        }
      }
    }

    const noteTheme = normalizeNoteTheme(note.noteTheme);
    const themeExportPalette = getNoteThemePngPalette(noteTheme, isDark);
    const extraScenicPad = themeExportPalette ? 64 : 0;
    cardH += cardPad + 32 + extraScenicPad; // footer watermark + scenic bottom margin
    if (themeExportPalette) {
      cardH = Math.max(cardH, 420);
    }
    const cardPalette: NotePngExportPalette = themeExportPalette
      ? {
          outerBg: themeExportPalette.outerBg,
          cardBg: themeExportPalette.cardBg,
          cardBorder: themeExportPalette.cardBorder,
          divider: themeExportPalette.divider,
          tagBg: themeExportPalette.tagBg,
          tagBorder: themeExportPalette.tagBorder,
          tagText: themeExportPalette.tagText,
          titleText: themeExportPalette.titleText,
          dateText: themeExportPalette.dateText,
          bodyText: themeExportPalette.bodyText,
          checkedText: themeExportPalette.checkedText,
          checkboxFill: themeExportPalette.checkboxFill,
          checkboxStroke: themeExportPalette.checkboxStroke,
          bullet: themeExportPalette.bullet,
          footerText: themeExportPalette.footerText,
        }
      : getNotePngExportPalette(note.cardColor, isDark);
    measuredCards.push({
      palette: cardPalette,
      noteTheme,
      themeFooterBg: themeExportPalette?.footerBg,
      titleLines,
      dateStr,
      tagsStr,
      items,
      cardHeight: cardH,
    });
    totalCanvasHeight += cardH + 28;
  }

  totalCanvasHeight = Math.max(380, totalCanvasHeight + outerPad - 28);
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = totalCanvasHeight;
  const ctx = canvas.getContext('2d');
  if (!ctx) return '';

  // Background
  const canvasPalette =
    measuredCards[0]?.palette ?? getNotePngExportPalette(undefined, isDark);
  ctx.fillStyle = canvasPalette.outerBg;
  ctx.fillRect(0, 0, width, totalCanvasHeight);

  let curTop = outerPad;
  const cardDrawWidth = width - outerPad * 2;
  for (const card of measuredCards) {
    const p = card.palette;
    // Card background (with full illustrated theme SVG when active)
    ctx.save();
    ctx.beginPath();
    ctx.roundRect(outerPad, curTop, cardDrawWidth, card.cardHeight, 28);
    ctx.fillStyle = p.cardBg;
    ctx.fill();
    if (card.noteTheme !== 'plain') {
      const svgUrl = buildNoteThemeSvgDataUrl(
        card.noteTheme,
        isDark,
        cardDrawWidth,
        card.cardHeight
      );
      const themeImg = svgUrl ? await loadHtmlImage(svgUrl) : null;
      if (themeImg) {
        ctx.clip();
        ctx.drawImage(themeImg, outerPad, curTop, cardDrawWidth, card.cardHeight);
      }
    }
    ctx.restore();

    ctx.strokeStyle = p.cardBorder;
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.roundRect(outerPad, curTop, cardDrawWidth, card.cardHeight, 28);
    ctx.stroke();

    let y = curTop + cardPad;
    const leftX = outerPad + cardPad;
    const rightX = width - outerPad - cardPad;

    // Title
    ctx.fillStyle = p.titleText;
    ctx.font = 'bold 34px Inter, system-ui, sans-serif';
    for (const tLine of card.titleLines) {
      y += 34;
      ctx.fillText(tLine, leftX, y);
      y += 8;
    }
    y += 10;

    // Date
    ctx.fillStyle = p.dateText;
    ctx.font = '500 18px Inter, system-ui, sans-serif';
    ctx.fillText(card.dateStr, leftX, y + 16);
    y += 30;

    // Tags
    if (card.tagsStr) {
      ctx.font = 'bold 18px Inter, system-ui, sans-serif';
      const pillW = Math.min(contentWidth, ctx.measureText(card.tagsStr).width + 26);
      ctx.fillStyle = p.tagBg;
      ctx.strokeStyle = p.tagBorder;
      ctx.lineWidth = 1.5;
      ctx.beginPath();
      ctx.roundRect(leftX, y, pillW, 32, 10);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = p.tagText;
      ctx.fillText(card.tagsStr, leftX + 13, y + 22);
      y += 40;
    }

    // Divider
    y += 8;
    ctx.strokeStyle = p.divider;
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.moveTo(leftX, y);
    ctx.lineTo(rightX, y);
    ctx.stroke();
    y += 18;

    // Body items
    for (const item of card.items) {
      if (item.kind === 'line') {
        let lineX = leftX;
        if (item.hasCheckbox) {
          const boxSize = 22;
          const boxY = y + 4;
          ctx.beginPath();
          ctx.roundRect(lineX, boxY, boxSize, boxSize, 6);
          if (item.checked) {
            ctx.fillStyle = p.checkboxFill;
            ctx.fill();
            ctx.strokeStyle = '#FFFFFF';
            ctx.lineWidth = 2.5;
            ctx.beginPath();
            ctx.moveTo(lineX + 5, boxY + 11);
            ctx.lineTo(lineX + 10, boxY + 16);
            ctx.lineTo(lineX + 17, boxY + 6);
            ctx.stroke();
          } else {
            ctx.strokeStyle = p.checkboxStroke;
            ctx.lineWidth = 2.2;
            ctx.stroke();
          }
          lineX += 38;
        }

        if (item.hasBullet) {
          ctx.fillStyle = p.bullet;
          ctx.beginPath();
          ctx.arc(lineX + 8, y + 15, 4.5, 0, Math.PI * 2);
          ctx.fill();
          lineX += 26;
        }

        ctx.font = '500 23px Inter, system-ui, sans-serif';
        ctx.fillStyle = item.checked ? p.checkedText : p.bodyText;
        for (const lText of item.lines) {
          ctx.fillText(lText, lineX, y + 23);
          if (item.checked && lText) {
            const tw = ctx.measureText(lText).width;
            ctx.strokeStyle = p.checkedText;
            ctx.lineWidth = 2;
            ctx.beginPath();
            ctx.moveTo(lineX, y + 15);
            ctx.lineTo(lineX + tw, y + 15);
            ctx.stroke();
          }
          y += 32;
        }
        y += 10;
      } else if (item.kind === 'image') {
        ctx.save();
        ctx.beginPath();
        ctx.roundRect(leftX, y + 4, item.drawW, item.drawH, 16);
        ctx.clip();
        ctx.drawImage(item.img, leftX, y + 4, item.drawW, item.drawH);
        ctx.restore();
        ctx.strokeStyle = p.cardBorder;
        ctx.lineWidth = 1.5;
        ctx.beginPath();
        ctx.roundRect(leftX, y + 4, item.drawW, item.drawH, 16);
        ctx.stroke();
        y += item.drawH + 20;
      } else if (item.kind === 'ink') {
        const inkCanvas = document.createElement('canvas');
        inkCanvas.width = item.drawW;
        inkCanvas.height = item.drawH;
        const inkCtx = inkCanvas.getContext('2d');
        if (inkCtx) {
          renderInkPageToCanvasContext({
            ctx: inkCtx,
            widthPx: item.drawW,
            heightPx: item.drawH,
            background: item.background,
            strokes: item.strokes,
          });
          ctx.save();
          ctx.beginPath();
          ctx.roundRect(leftX, y + 4, item.drawW, item.drawH, 16);
          ctx.clip();
          ctx.drawImage(inkCanvas, leftX, y + 4, item.drawW, item.drawH);
          ctx.restore();
          ctx.strokeStyle = p.cardBorder;
          ctx.lineWidth = 1.5;
          ctx.beginPath();
          ctx.roundRect(leftX, y + 4, item.drawW, item.drawH, 16);
          ctx.stroke();
        }
        y += item.drawH + 20;
      }
    }

    // Footer watermark (with subtle frosted backing pill on themed cards for legibility)
    ctx.font = 'bold 17px Inter, system-ui, sans-serif';
    if (card.themeFooterBg) {
      const label = 'Aurora Notes';
      const tw = ctx.measureText(label).width;
      const pillX = leftX - 10;
      const pillY = curTop + card.cardHeight - 40;
      ctx.fillStyle = card.themeFooterBg;
      ctx.beginPath();
      ctx.roundRect(pillX, pillY, tw + 20, 28, 14);
      ctx.fill();
      ctx.fillStyle = p.footerText;
      ctx.fillText(label, leftX, pillY + 20);
    } else {
      ctx.fillStyle = p.footerText;
      ctx.fillText('Aurora Notes', leftX, curTop + card.cardHeight - 18);
    }

    curTop += card.cardHeight + 28;
  }

  return canvas.toDataURL('image/png');
}

export const ShareNoteModal: React.FC<ShareNoteModalProps> = ({ notes, onClose }) => {
  // Hard single-note guard: even if multiple notes are ever passed under a rapid tap race,
  // strictly export ONLY the firstly selected note.
  const singleNoteList = useMemo(() => notes.slice(0, 1), [notes]);
  const allowedFormats = useMemo(
    () => getAllowedShareFormats(singleNoteList[0]?.noteType),
    [singleNoteList]
  );
  const isPngOnlyNote = allowedFormats.length === 1 && allowedFormats[0] === 'png';

  const [format, setFormat] = useState<ShareFormat>(() =>
    getAllowedShareFormats(notes[0]?.noteType).includes('md') ? 'md' : 'png'
  );
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [fullLengthImageDataUrl, setFullLengthImageDataUrl] = useState<string>('');

  useEffect(() => {
    if (!allowedFormats.includes(format)) {
      setFormat(allowedFormats[0] || 'png');
    }
  }, [allowedFormats, format]);

  const individualMdFileNames = useMemo(
    () => getUniqueNoteFileNames(singleNoteList, 'md'),
    [singleNoteList]
  );

  const formattedPreview = useMemo(
    () => formatNotesForShare(singleNoteList, false),
    [singleNoteList]
  );

  const formattedExportMarkdown = useMemo(
    () => formatNotesForShare(singleNoteList, true),
    [singleNoteList]
  );
  const suggestedFileName = useMemo(
    () => getSuggestedFileName(singleNoteList, format),
    [singleNoteList, format]
  );

  const isDarkTheme =
    typeof document !== 'undefined' &&
    document.documentElement.classList.contains('dark');

  useEffect(() => {
    let active = true;
    renderNotesToFullLengthPngDataUrl(singleNoteList, { isDark: isDarkTheme }).then((dataUrl) => {
      if (active) setFullLengthImageDataUrl(dataUrl);
    });
    return () => {
      active = false;
    };
  }, [singleNoteList, isDarkTheme]);

  if (!singleNoteList.length) return null;

  const handleSaveNoteImageToGallery = () => {
    if (!fullLengthImageDataUrl) return;
    const a = document.createElement('a');
    a.href = fullLengthImageDataUrl;
    a.download = getSuggestedFileName(singleNoteList, 'png');
    document.body.appendChild(a);
    a.click();
    a.remove();
    setStatusMessage('Saved full-length note image to Android Gallery (Pictures/AuroraNotes)!');
  };

  const handleShareToAppsAndContacts = async () => {
    const targetNote = singleNoteList[0];
    const title = targetNote?.title || 'Aurora Note';

    if (typeof navigator !== 'undefined' && navigator.share) {
      try {
        if (format === 'md') {
          const singleMd = formatSingleNote(targetNote, false);
          const mdFiles = [
            new File([singleMd], individualMdFileNames[0], {
              type: 'text/markdown;charset=utf-8',
            }),
          ];
          if (typeof navigator.canShare === 'function' && navigator.canShare({ files: mdFiles })) {
            await navigator.share({
              title,
              files: mdFiles,
            });
          } else {
            await navigator.share({
              title,
              text: formattedExportMarkdown,
            });
          }
        } else {
          await navigator.share({
            title,
            text: title,
          });
        }
        onClose();
        return;
      } catch (err) {
        if ((err as Error)?.name === 'AbortError') return;
      }
    }

    if (format === 'png') {
      handleSaveNoteImageToGallery();
      return;
    }

    handleSaveToFolderPicker();
  };

  const handleSaveToFolderPicker = async () => {
    if (format === 'png') {
      handleSaveNoteImageToGallery();
      return;
    }

    const mimeType = 'text/markdown';
    const plain = decryptNoteFields(singleNoteList[0]);
    const singleMdContent = formatSingleNote(plain, false);
    const mdFileName = individualMdFileNames[0];

    const blob = new Blob([singleMdContent], { type: `${mimeType};charset=utf-8` });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = mdFileName;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);

    setStatusMessage(`Saved ${mdFileName}!`);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/55 backdrop-blur-xs animate-fade-in"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Share note"
        className="w-full max-w-md max-h-[calc(100vh-24px)] overflow-y-auto rounded-[20px] bg-white dark:bg-[#1C1921] border border-[#1E1A24]/10 dark:border-white/10 shadow-[0_20px_50px_-12px_rgba(30,26,36,0.28)] dark:shadow-[0_24px_60px_-12px_rgba(0,0,0,0.72)] p-5 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between gap-2">
          <h3 className="text-[16px] font-semibold text-[#1E1A24] dark:text-[#F5EFFB] tracking-tight truncate">
            Share note
          </h3>
          <button
            type="button"
            data-testid="share-modal-close-btn"
            aria-label="Close share modal"
            onClick={onClose}
            className="w-8 h-8 shrink-0 rounded-lg text-[#6E677D] dark:text-[#A196B4] hover:bg-[#1E1A24]/[0.06] dark:hover:bg-white/[0.08] hover:text-[#1E1A24] dark:hover:text-[#F5EFFB] flex items-center justify-center transition-colors cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Segmented Format Switcher */}
        {!isPngOnlyNote ? (
          <div
            role="radiogroup"
            aria-label="Export format"
            className="grid grid-cols-2 gap-1 p-1 rounded-[14px] bg-[#1E1A24]/[0.045] dark:bg-white/[0.055]"
          >
            {allowedFormats.includes('md') && (
              <button
                type="button"
                role="radio"
                aria-checked={format === 'md'}
                data-testid="share-format-md"
                onClick={() => setFormat('md')}
                className={`min-h-[38px] px-3 rounded-[10px] text-[12.5px] font-semibold flex items-center justify-center gap-1.5 transition-all cursor-pointer ${
                  format === 'md'
                    ? 'bg-white dark:bg-[#2C2636] text-[#1E1A24] dark:text-[#F5EFFB] shadow-xs'
                    : 'text-[#6E677D] dark:text-[#A196B4] hover:text-[#1E1A24] dark:hover:text-[#F5EFFB]'
                }`}
              >
                <FileText className="w-3.5 h-3.5 shrink-0" />
                <span>Markdown</span>
              </button>
            )}
            <button
              type="button"
              role="radio"
              aria-checked={format === 'png'}
              data-testid="share-format-png"
              onClick={() => setFormat('png')}
              className={`min-h-[38px] px-3 rounded-[10px] text-[12.5px] font-semibold flex items-center justify-center gap-1.5 transition-all cursor-pointer ${
                format === 'png'
                  ? 'bg-white dark:bg-[#2C2636] text-[#1E1A24] dark:text-[#F5EFFB] shadow-xs'
                  : 'text-[#6E677D] dark:text-[#A196B4] hover:text-[#1E1A24] dark:hover:text-[#F5EFFB]'
              }`}
            >
              <ImageIcon className="w-3.5 h-3.5 shrink-0" />
              <span>Image</span>
            </button>
          </div>
        ) : (
          <div className="flex items-center justify-between gap-2 text-[12px] text-[#6E677D] dark:text-[#A196B4]">
            <span>Handwritten notes export as PNG image</span>
            <button
              type="button"
              data-testid="share-format-png"
              onClick={() => setFormat('png')}
              className="hidden"
              aria-hidden="true"
            />
          </div>
        )}

        {/* File Meta & Borderless Tonal Preview */}
        <div className="space-y-2">
          <div className="flex items-center justify-between gap-2 text-[11.5px] px-0.5">
            <span className="font-medium text-[#6E677D] dark:text-[#A196B4] truncate min-w-0">
              {suggestedFileName}
            </span>
            {format !== 'png' && (
              <span className="text-[11px] text-[#6E677D]/80 dark:text-[#A196B4]/80 tabular-nums shrink-0">
                {formattedPreview.length} chars
              </span>
            )}
          </div>

          <div className="p-3 rounded-[14px] bg-[#1E1A24]/[0.042] dark:bg-white/[0.05] max-h-52 overflow-y-auto">
            {format === 'png' ? (
              fullLengthImageDataUrl ? (
                <img
                  src={fullLengthImageDataUrl}
                  alt="Note image preview"
                  className="w-full rounded-[10px] object-contain"
                />
              ) : (
                <div className="text-xs text-center py-8 text-[#6E677D] dark:text-[#A196B4]">
                  Rendering preview...
                </div>
              )
            ) : (
              <pre className="text-[11.5px] leading-relaxed font-mono text-[#1E1A24]/85 dark:text-[#F5EFFB]/85 whitespace-pre-wrap">
                {formattedPreview}
              </pre>
            )}
          </div>
        </div>

        {statusMessage && (
          <div
            role="status"
            className="flex items-center justify-center gap-1.5 px-3 py-2 rounded-[12px] bg-emerald-500/10 dark:bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 text-[11.5px] font-medium text-center"
          >
            <Check className="w-3.5 h-3.5 shrink-0" />
            <span>{statusMessage}</span>
          </div>
        )}

        {/* Action Buttons */}
        {format === 'png' ? (
          <div className="grid grid-cols-2 gap-2 pt-0.5">
            <button
              type="button"
              onClick={handleShareToAppsAndContacts}
              className="min-h-[42px] px-4 rounded-[12px] bg-[#1E1A24]/[0.055] hover:bg-[#1E1A24]/[0.09] dark:bg-white/[0.07] dark:hover:bg-white/[0.11] text-[#1E1A24] dark:text-[#F5EFFB] text-[12.5px] font-semibold flex items-center justify-center gap-1.5 active:scale-[0.98] transition-all cursor-pointer whitespace-nowrap"
            >
              <Share2 className="w-3.5 h-3.5 shrink-0" />
              <span>Share</span>
            </button>

            <button
              type="button"
              onClick={handleSaveNoteImageToGallery}
              className="min-h-[42px] px-4 rounded-[12px] bg-[#5925DC] dark:bg-[#7C4DFF] hover:brightness-105 text-white text-[12.5px] font-semibold flex items-center justify-center gap-1.5 active:scale-[0.98] transition-all cursor-pointer whitespace-nowrap"
            >
              <Download className="w-3.5 h-3.5 shrink-0" />
              <span>Save image</span>
            </button>
          </div>
        ) : (
          <div className="space-y-2 pt-0.5">
            <button
              type="button"
              onClick={handleShareToAppsAndContacts}
              className="w-full min-h-[42px] px-4 rounded-[12px] bg-[#5925DC] dark:bg-[#7C4DFF] hover:brightness-105 text-white text-[12.5px] font-semibold flex items-center justify-center gap-1.5 active:scale-[0.98] transition-all cursor-pointer whitespace-nowrap"
            >
              <Share2 className="w-3.5 h-3.5 shrink-0" />
              <span>Share note</span>
            </button>

            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={handleSaveToFolderPicker}
                className="min-h-[40px] px-3 rounded-[12px] bg-[#1E1A24]/[0.055] hover:bg-[#1E1A24]/[0.09] dark:bg-white/[0.07] dark:hover:bg-white/[0.11] text-[#1E1A24] dark:text-[#F5EFFB] text-[12px] font-semibold flex items-center justify-center gap-1.5 active:scale-[0.98] transition-all cursor-pointer whitespace-nowrap"
              >
                <FolderOpen className="w-3.5 h-3.5 shrink-0" />
                <span>Save file</span>
              </button>

              <button
                type="button"
                onClick={async () => {
                  await navigator.clipboard?.writeText(formattedExportMarkdown);
                  setStatusMessage('Copied Markdown to clipboard');
                }}
                className="min-h-[40px] px-3 rounded-[12px] bg-[#1E1A24]/[0.055] hover:bg-[#1E1A24]/[0.09] dark:bg-white/[0.07] dark:hover:bg-white/[0.11] text-[#1E1A24] dark:text-[#F5EFFB] text-[12px] font-semibold flex items-center justify-center gap-1.5 active:scale-[0.98] transition-all cursor-pointer whitespace-nowrap"
              >
                <Copy className="w-3.5 h-3.5 shrink-0" />
                <span>Copy</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
