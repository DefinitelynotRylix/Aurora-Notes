import type { InkPoint, NoteType, PageBackground, StrokeTool } from './utils/handwriting';
import type { NoteCardColor, NoteHighlightColor } from './utils/editorRules';
import type { NoteTheme } from './utils/noteThemes';
import type { ReminderRepeat } from './utils/reminders';

export type {
  InkPoint,
  NoteType,
  PageBackground,
  StrokeTool,
  NoteCardColor,
  NoteHighlightColor,
  NoteTheme,
  ReminderRepeat,
};

export interface ChecklistItem {
  id: string;
  text: string;
  completed: boolean;
}

export interface NoteImage {
  id: string;
  dataUrl: string;
  isExpanded?: boolean;
}

export interface SerializedInkPage {
  id: string;
  noteId: string;
  pageIndex: number;
  background: PageBackground;
  createdAt: number;
  previewPng?: string | null;
}

export interface SerializedInkStroke {
  id: string;
  pageId: string;
  zOrder: number;
  tool: StrokeTool;
  colorArgb: number;
  baseWidthPx: number;
  isErased: boolean;
  pointsBase64: string;
}

export interface Note {
  id: string;
  title: string;
  content: string;
  checklist: ChecklistItem[];
  images?: NoteImage[];
  noteType?: NoteType;
  inkPages?: SerializedInkPage[];
  inkStrokes?: SerializedInkStroke[];
  tags: string[];
  category: string;
  cardColor?: NoteCardColor;
  noteTheme?: NoteTheme;
  reminderAt?: number | null;
  reminderRepeat?: ReminderRepeat;
  isPinned: boolean;
  isArchived?: boolean;
  isHidden?: boolean;
  isDeleted?: boolean;
  deletedAt?: number;
  sortOrder?: number;
  createdAt: number;
  updatedAt: number;
}

export type ThemeOption = 'light' | 'dark' | 'system';
export type ActiveTab = 'notes' | 'archive' | 'trash' | 'settings';

