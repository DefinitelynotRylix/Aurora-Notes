import React, { useState, useRef } from 'react';
import {
  CheckSquare,
  FileText,
  Maximize2,
  Plus,
} from 'lucide-react';

interface QuickCaptureBarProps {
  activeCategory: string;
  compact?: boolean;
  onQuickSave: (payload: {
    title: string;
    content: string;
    isChecklist: boolean;
    tag: string;
  }) => void;
  onExpandToEditor: (payload: {
    title: string;
    content: string;
    isChecklist: boolean;
    tag: string;
  }) => void;
}

export const QuickCaptureBar: React.FC<QuickCaptureBarProps> = ({
  activeCategory,
  compact = false,
  onQuickSave,
  onExpandToEditor,
}) => {
  const [isExpanded, setIsExpanded] = useState(false);
  const [isChecklist, setIsChecklist] = useState(false);
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const titleInputRef = useRef<HTMLInputElement>(null);
  const bodyInputRef = useRef<HTMLTextAreaElement>(null);

  const activeTag = activeCategory !== 'All' ? activeCategory : '';
  const hasDraft = title.trim().length > 0 || body.trim().length > 0;

  const resetForm = () => {
    setTitle('');
    setBody('');
    setIsChecklist(false);
    setIsExpanded(false);
  };

  const handleSubmit = (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!hasDraft) return;
    onQuickSave({
      title: title.trim(),
      content: body,
      isChecklist,
      tag: activeTag,
    });
    resetForm();
  };

  const handleExpandEditor = () => {
    onExpandToEditor({
      title: title.trim(),
      content: body,
      isChecklist,
      tag: activeTag,
    });
    resetForm();
  };

  const openMode = (checklistMode: boolean) => {
    setIsChecklist(checklistMode);
    setIsExpanded(true);
    window.requestAnimationFrame(() => {
      if (checklistMode) {
        bodyInputRef.current?.focus();
      } else {
        titleInputRef.current?.focus();
      }
    });
  };

  const resizeTextarea = (el: HTMLTextAreaElement | null) => {
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight, 120)}px`;
  };

  if (!isExpanded) {
    return (
      <div
        data-testid="quick-capture-collapsed"
        className={`w-full border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80 flex items-center justify-between gap-2 transition-colors ${
          compact ? 'px-1 py-1 mb-2' : 'px-1 py-1.5 mb-2.5'
        }`}
      >
        <button
          type="button"
          data-testid="quick-capture-trigger"
          onClick={() => openMode(false)}
          className="flex-1 min-w-0 min-h-[30px] flex items-center gap-2 text-left text-[13px] font-medium text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer transition-colors"
        >
          <Plus className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
          <span className="truncate">
            {activeTag ? `Quick note in #${activeTag}` : 'Quick note'}
          </span>
        </button>

        <button
          type="button"
          data-testid="quick-capture-checklist-trigger"
          onClick={() => openMode(true)}
          aria-label="New quick checklist"
          title="New quick checklist"
          className="w-7 h-7 flex items-center justify-center text-[#797487] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] active:scale-95 transition-colors cursor-pointer shrink-0"
        >
          <CheckSquare className="w-4 h-4" />
        </button>
      </div>
    );
  }

  return (
    <form
      onSubmit={handleSubmit}
      data-testid="quick-capture-expanded"
      className="w-full border-y border-[#E4D9F4] dark:border-[#2D233D] px-1 py-2.5 mb-2.5 space-y-2 transition-colors"
    >
      <div className="flex items-center gap-2">
        <input
          ref={titleInputRef}
          type="text"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Escape') {
              if (!hasDraft) resetForm();
            } else if (e.key === 'Enter' && !e.shiftKey && !isChecklist) {
              e.preventDefault();
              if (body.trim()) {
                handleSubmit();
              } else {
                bodyInputRef.current?.focus();
              }
            }
          }}
          placeholder={isChecklist ? 'Checklist title' : 'Title (optional)'}
          data-testid="quick-capture-title-input"
          className="flex-1 min-w-0 bg-transparent text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#968FA3] dark:placeholder:text-[#7D758D] focus:outline-none"
        />

        <button
          type="button"
          onClick={handleExpandEditor}
          aria-label="Open in full editor"
          title="Open in full editor"
          className="w-7 h-7 flex items-center justify-center text-[#797487] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] transition-colors cursor-pointer shrink-0"
        >
          <Maximize2 className="w-3.5 h-3.5" />
        </button>
      </div>

      <textarea
        ref={bodyInputRef}
        rows={isChecklist ? 2 : 1}
        value={body}
        onChange={(e) => {
          setBody(e.target.value);
          resizeTextarea(e.target);
        }}
        onKeyDown={(e) => {
          if (e.key === 'Escape' && !hasDraft) {
            resetForm();
          } else if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
            e.preventDefault();
            handleSubmit();
          }
        }}
        placeholder={isChecklist ? 'One item per line...' : 'Write a note...'}
        data-testid="quick-capture-body-input"
        className="w-full resize-none overflow-y-auto max-h-[120px] bg-transparent text-[12.5px] leading-snug text-[#2D2738] dark:text-[#E8DEF8] placeholder:text-[#968FA3] dark:placeholder:text-[#7D758D] focus:outline-none"
      />

      <div className="flex items-center justify-between gap-2 pt-1">
        <div className="flex items-center gap-2 min-w-0 text-[11px]">
          <button
            type="button"
            onClick={() => setIsChecklist((prev) => !prev)}
            data-testid="quick-capture-mode-toggle"
            className={`inline-flex items-center gap-1.5 font-semibold transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
              isChecklist
                ? 'text-[#5925DC] dark:text-[#C296FD]'
                : 'text-[#797487] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD]'
            }`}
          >
            {isChecklist ? (
              <CheckSquare className="w-3.5 h-3.5" />
            ) : (
              <FileText className="w-3.5 h-3.5" />
            )}
            <span>{isChecklist ? 'Checklist' : 'Note'}</span>
          </button>

          {activeTag && (
            <span className="text-[#797487] dark:text-[#A39BAC] font-medium truncate">
              · #{activeTag}
            </span>
          )}
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={resetForm}
            className="px-2 py-1 text-[11.5px] font-semibold text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] transition-colors cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={!hasDraft}
            data-testid="quick-capture-save-btn"
            className={`px-3.5 py-1 rounded-xl text-[11.5px] font-bold transition-all ${
              hasDraft
                ? 'aurora-glass-neutral text-[#5925DC] dark:text-[#C296FD] hover:brightness-[1.04] active:scale-95 cursor-pointer'
                : 'text-[#968FA3] dark:text-[#6E6580] opacity-60 cursor-not-allowed'
            }`}
          >
            Save
          </button>
        </div>
      </div>
    </form>
  );
};
