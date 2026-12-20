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

    cardH += cardPad + 32; // footer watermark
    measuredCards.push({
      palette: getNotePngExportPalette(note.cardColor, isDark),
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
  for (const card of measuredCards) {
    const p = card.palette;
    // Card background
    ctx.fillStyle = p.cardBg;
    ctx.strokeStyle = p.cardBorder;
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.roundRect(outerPad, curTop, width - outerPad * 2, card.cardHeight, 28);
    ctx.fill();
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

    // Footer watermark
    ctx.fillStyle = p.footerText;
    ctx.font = 'bold 17px Inter, system-ui, sans-serif';
    ctx.fillText('Aurora Notes', leftX, curTop + card.cardHeight - 18);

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
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md max-h-[calc(100vh-24px)] overflow-y-auto rounded-3xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-[0_24px_60px_rgba(0,0,0,0.4)] p-4 sm:p-5 space-y-3.5 sm:space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0 flex-1">
            <div className="w-9 h-9 shrink-0 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] flex items-center justify-center">
              <Share2 className="w-4 h-4" />
            </div>
            <h3 className="text-sm sm:text-base font-bold text-[#1E1A24] dark:text-[#F7EEFC] truncate">
              Share & Export Note
            </h3>
          </div>

          <button
            type="button"
            data-testid="share-modal-close-btn"
            aria-label="Close share modal"
            onClick={onClose}
            className="w-8 h-8 shrink-0 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-white flex items-center justify-center cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Format Selection: Markdown (.md) vs Note Image (.png) */}
        <div className="space-y-1.5">
          <span className="text-[10px] font-bold uppercase tracking-wider text-[#5925DC] dark:text-[#C296FD]">
            {isPngOnlyNote ? 'Export Format (.PNG)' : 'Export Format'}
          </span>
          <div className={`grid gap-2.5 ${isPngOnlyNote ? 'grid-cols-1' : 'grid-cols-2'}`}>
            {allowedFormats.includes('md') && (
              <button
                type="button"
                data-testid="share-format-md"
                onClick={() => setFormat('md')}
                className={`p-3 rounded-2xl border text-left transition-all cursor-pointer flex items-center justify-between gap-2 ${
                  format === 'md'
                    ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                    : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
                }`}
              >
                <span className="text-xs font-bold truncate">Markdown (.md)</span>
                {format === 'md' && <Check className="w-4 h-4 shrink-0" />}
              </button>
            )}

            <button
              type="button"
              data-testid="share-format-png"
              onClick={() => setFormat('png')}
              className={`p-3 rounded-2xl border text-left transition-all cursor-pointer flex items-center justify-between gap-2 ${
                format === 'png'
                  ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#C296FD]'
                  : 'bg-[#FAF8FB] dark:bg-[#120E17] border-[#EADBFC] dark:border-[#322742] text-[#484455] dark:text-[#A39BAC]'
              }`}
            >
              <span className="text-xs font-bold truncate">Note Image (.png)</span>
              {format === 'png' && <Check className="w-4 h-4 shrink-0" />}
            </button>
          </div>
        </div>

        {/* File Preview */}
        <div className="space-y-1.5">
          <div className="flex items-center justify-between gap-2 text-xs">
            <span className="font-semibold text-[#1E1A24] dark:text-[#F7EEFC] flex items-center gap-1.5 truncate min-w-0">
              {format === 'png' ? (
                <ImageIcon className="w-3.5 h-3.5 shrink-0 text-[#5925DC] dark:text-[#C296FD]" />
              ) : (
                <FileText className="w-3.5 h-3.5 shrink-0 text-[#5925DC] dark:text-[#C296FD]" />
              )}
              <span className="truncate">{suggestedFileName}</span>
            </span>
            {format !== 'png' && (
              <span className="text-[10px] text-[#797487] dark:text-[#A39BAC] shrink-0">
                {`${formattedPreview.length} chars`}
              </span>
            )}
          </div>

          <div className="p-3 rounded-2xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] max-h-52 overflow-y-auto space-y-2.5">
            {format === 'png' ? (
              fullLengthImageDataUrl ? (
                <img
                  src={fullLengthImageDataUrl}
                  alt="Note image preview"
                  className="w-full rounded-xl border border-[#EADBFC] dark:border-[#322742] object-contain"
                />
              ) : (
                <div className="text-xs text-center py-6 text-[#797487] dark:text-[#A39BAC]">
                  Rendering note image...
                </div>
              )
            ) : (
              <pre className="text-[11px] font-mono text-[#484455] dark:text-[#A39BAC] whitespace-pre-wrap">
                {formattedPreview}
              </pre>
            )}
          </div>
        </div>

        {statusMessage && (
          <div className="p-2.5 rounded-xl bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 text-emerald-700 dark:text-emerald-300 text-xs font-medium text-center">
            {statusMessage}
          </div>
        )}

        {/* Action Buttons */}
        {format === 'png' ? (
          <div className="space-y-2 pt-1">
            <button
              type="button"
              onClick={handleSaveNoteImageToGallery}
              className="w-full py-2.5 px-4 rounded-2xl bg-gradient-to-r from-[#5925DC] to-[#9B51E0] dark:from-[#9D5AF5] dark:to-[#C296FD] text-white text-xs font-bold shadow-sm flex items-center justify-center gap-2 active:scale-95 transition-all cursor-pointer"
            >
              <Download className="w-4 h-4" />
              <span>Save Note as Image to Android Gallery (.PNG)</span>
            </button>

            <button
              type="button"
              onClick={handleShareToAppsAndContacts}
              className="w-full py-2.5 px-3 rounded-2xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742] text-xs font-semibold flex items-center justify-center gap-1.5 active:scale-95 transition-all cursor-pointer"
            >
              <Share2 className="w-3.5 h-3.5" />
              <span>Share Note Image to Apps & Contacts (PNG)</span>
            </button>
          </div>
        ) : (
          <div className="space-y-2 pt-1">
            <button
              type="button"
              onClick={handleShareToAppsAndContacts}
              className="w-full py-2.5 px-4 rounded-2xl bg-gradient-to-r from-[#5925DC] to-[#9B51E0] dark:from-[#9D5AF5] dark:to-[#C296FD] text-white text-xs font-bold shadow-sm flex items-center justify-center gap-2 active:scale-95 transition-all cursor-pointer"
            >
              <Share2 className="w-4 h-4" />
              <span>Share Note Markdown (.MD)</span>
            </button>

            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={handleSaveToFolderPicker}
                className="py-2.5 px-3 rounded-2xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742] text-xs font-semibold flex items-center justify-center gap-1.5 active:scale-95 transition-all cursor-pointer"
              >
                <FolderOpen className="w-3.5 h-3.5" />
                <span>Save to Folder</span>
              </button>

              <button
                type="button"
                onClick={async () => {
                  await navigator.clipboard?.writeText(formattedExportMarkdown);
                  setStatusMessage('Copied Markdown (.md) content to clipboard!');
                }}
                className="py-2.5 px-3 rounded-2xl bg-[#FAF8FB] dark:bg-[#120E17] text-[#1E1A24] dark:text-[#F7EEFC] border border-[#EADBFC] dark:border-[#322742] text-xs font-semibold flex items-center justify-center gap-1.5 active:scale-95 transition-all cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>Copy Markdown</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
