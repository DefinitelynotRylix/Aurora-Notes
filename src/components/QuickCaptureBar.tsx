import React, { useState, useRef } from 'react';
import {
  CheckSquare,
  FileText,
  Maximize2,
  Plus,
  Send,
  Tag,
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

  if (!isExpanded) {
    return (
      <div
        data-testid="quick-capture-collapsed"
        className={`aurora-glass-neutral w-full rounded-2xl flex items-center justify-between gap-2 transition-all ${
          compact ? 'px-2.5 py-1.5 mb-2' : 'px-3 py-2 mb-3'
        }`}
      >
        <button
          type="button"
          data-testid="quick-capture-trigger"
          onClick={() => openMode(false)}
          className="flex-1 min-w-0 flex items-center gap-2 text-left text-[12.5px] font-medium text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer py-0.5"
        >
          <Plus className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
          <span className="truncate">
            {activeTag ? `Quick note in #${activeTag}...` : 'Take a quick note...'}
          </span>
        </button>

        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            data-testid="quick-capture-checklist-trigger"
            onClick={() => openMode(true)}
            aria-label="New quick checklist"
            title="New quick checklist"
            className="aurora-glass-tinted w-7 h-7 rounded-xl text-[#5925DC] dark:text-[#C296FD] flex items-center justify-center hover:brightness-[1.04] active:scale-95 transition-all cursor-pointer"
          >
            <CheckSquare className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    );
  }

  return (
    <form
      onSubmit={handleSubmit}
      data-testid="quick-capture-expanded"
      className="aurora-glass-neutral w-full rounded-2xl p-3 mb-3 space-y-2 transition-all"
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
          placeholder={isChecklist ? 'Checklist title (optional)' : 'Title (optional)'}
          data-testid="quick-capture-title-input"
          className="flex-1 min-w-0 bg-transparent text-[13.5px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC] placeholder:text-[#968FA3] dark:placeholder:text-[#7D758D] focus:outline-none"
        />

        <button
          type="button"
          onClick={handleExpandEditor}
          aria-label="Open in full editor"
          title="Open in full editor"
          className="p-1.5 rounded-lg text-[#797487] dark:text-[#A39BAC] hover:text-[#5925DC] dark:hover:text-[#C296FD] hover:bg-[#F4EBFF]/60 dark:hover:bg-[#2B1E3E]/60 cursor-pointer"
        >
          <Maximize2 className="w-3.5 h-3.5" />
        </button>
      </div>

      <textarea
        ref={bodyInputRef}
        rows={isChecklist ? 3 : 2}
        value={body}
        onChange={(e) => setBody(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Escape' && !hasDraft) {
            resetForm();
          } else if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
            e.preventDefault();
            handleSubmit();
          }
        }}
        placeholder={
          isChecklist
            ? 'One checklist item per line...'
            : 'Write something quickly... (Ctrl+Enter to save)'
        }
        data-testid="quick-capture-body-input"
        className="w-full resize-none bg-transparent text-[12.5px] leading-relaxed text-[#2D2738] dark:text-[#E8DEF8] placeholder:text-[#968FA3] dark:placeholder:text-[#7D758D] focus:outline-none"
      />

      <div className="flex items-center justify-between gap-2 pt-1 border-t border-[#EADBFC]/60 dark:border-[#322742]/80">
        <div className="flex items-center gap-1.5 min-w-0">
          <button
            type="button"
            onClick={() => setIsChecklist((prev) => !prev)}
            data-testid="quick-capture-mode-toggle"
            className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold flex items-center gap-1 transition-all cursor-pointer ${
              isChecklist
                ? 'aurora-glass-tinted text-[#5925DC] dark:text-[#C296FD]'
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
            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] text-[10.5px] font-semibold truncate max-w-[120px]">
              <Tag className="w-2.5 h-2.5 shrink-0" />
              <span className="truncate">#{activeTag}</span>
            </span>
          )}
        </div>

        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            onClick={resetForm}
            className="px-2.5 py-1.5 rounded-xl text-[11.5px] font-semibold text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={!hasDraft}
            data-testid="quick-capture-save-btn"
            className={`px-3 py-1.5 rounded-xl text-[11.5px] font-semibold flex items-center gap-1 transition-all ${
              hasDraft
                ? 'aurora-glass-accent text-white active:scale-95 cursor-pointer'
                : 'bg-[#F4EBFF]/60 dark:bg-[#2B1E3E]/60 text-[#968FA3] dark:text-[#6E6580] cursor-not-allowed'
            }`}
          >
            <Send className="w-3 h-3" />
            <span>Save</span>
          </button>
        </div>
      </div>
    </form>
  );
};
