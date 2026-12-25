import React, { useState, useEffect } from 'react';
import {
  Type,
  Brush,
  Share2,
  Sparkles,
  Check,
  X,
} from 'lucide-react';
import { getAppVersion, VERSION_CHANGE_EVENT } from '../utils/appVersion';

export const CURRENT_WHATS_NEW_VERSION = getAppVersion();

interface WhatsNewModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const WhatsNewModal: React.FC<WhatsNewModalProps> = ({
  isOpen,
  onClose,
}) => {
  const [currentVersion, setCurrentVersion] = useState<string>(() => getAppVersion());

  useEffect(() => {
    const syncVersion = () => setCurrentVersion(getAppVersion());
    syncVersion();
    window.addEventListener(VERSION_CHANGE_EVENT, syncVersion);
    return () => window.removeEventListener(VERSION_CHANGE_EVENT, syncVersion);
  }, [isOpen]);

  if (!isOpen) return null;

  const highlights = [
    {
      icon: <Type className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Calm Formatting Toolbar & Editor Menu',
      badge: 'EDITOR',
      description:
        'The bottom formatting bar is now a borderless single-row toolbar with matching Highlight and Alignment popovers, soft active states, and even touch spacing that fits 360px phone screens without horizontal scrolling. The editor options menu and Title & Tags dialog were also refreshed.',
    },
    {
      icon: <Brush className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Dynamic Handwriting Stroke Thickness',
      badge: 'INK',
      description:
        'Handwriting strokes now respond dynamically to touch pressure and drawing velocity on both Web and Android, tapering naturally on fast sweeps and laying down fuller ink with firmer pressure.',
    },
    {
      icon: <Share2 className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Redesigned Share, Export & Reminder Dialogs',
      badge: 'DIALOGS',
      description:
        'Share or export notes with a cleaner Markdown and PNG preview flow, and schedule reminders in a calm, single-elevation picker tuned for both light and dark themes.',
    },
    {
      icon: <Sparkles className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Bug Fixes, Security Hardening & Verification',
      badge: 'FIXES',
      description:
        'Modernized Trash, eliminated pill-swipe lag, fixed archived Delete clipping, and added haptics across Settings. Security fixes upgrade Vite to 8.3.8, automatically sanitize loaded note HTML against unsafe scripts or links, and add SHA-256 checksums with optional GPG signing for releases.',
    },
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-2.5 sm:p-5 bg-[#1E1A24]/65 dark:bg-black/80 backdrop-blur-md animate-fadeIn overflow-y-auto">
      <div className="glass-floating w-full max-w-lg rounded-2xl sm:rounded-3xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] shadow-[0_24px_60px_rgba(89,37,220,0.25)] dark:shadow-[0_24px_60px_rgba(0,0,0,0.85)] flex flex-col overflow-hidden max-h-[calc(100dvh-1.25rem)] sm:max-h-[92dvh] my-auto">
        {/* Header (Anchored, never compressed) */}
        <div className="px-4 sm:px-6 py-3 sm:py-3.5 border-b border-[#EADBFC] dark:border-[#322742] bg-white/80 dark:bg-[#1B1524]/80 flex items-center justify-between gap-2.5 shrink-0">
          <div className="flex items-center gap-2.5 sm:gap-3 min-w-0">
            <div className="w-9 h-9 sm:w-10 sm:h-10 rounded-xl sm:rounded-2xl bg-gradient-to-tr from-[#5925DC] to-[#9B51E0] text-white flex items-center justify-center shadow-sm shrink-0">
              <Sparkles className="w-4 h-4 sm:w-5 sm:h-5" />
            </div>
            <div className="min-w-0">
              <span className="block text-[10px] sm:text-[11px] font-bold uppercase tracking-wider text-[#5925DC] dark:text-[#C296FD]">
                Latest Update • v{currentVersion}
              </span>
              <h2 className="font-bold text-sm sm:text-base md:text-lg text-[#1E1A24] dark:text-[#F7EEFC] mt-0.5 leading-tight truncate">
                What&apos;s New in Aurora Notes
              </h2>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close What's New screen"
            className="p-1.5 rounded-xl text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] transition-all cursor-pointer shrink-0"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Highlights List (Scrollable on small phones, min-h-0 allows shrinking) */}
        <div className="p-3.5 sm:p-4.5 overflow-y-auto space-y-2.5 flex-1 min-h-0 custom-scrollbar">
          <p className="text-[11.5px] sm:text-xs text-[#797487] dark:text-[#A39BAC] leading-relaxed">
            Here is a quick overview of what changed in this release:
          </p>

          <div className="space-y-2">
            {highlights.map((item) => (
              <div
                key={item.title}
                className="p-3 rounded-xl sm:rounded-2xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] flex items-start gap-2.5 sm:gap-3 shadow-2xs"
              >
                <div className="w-8 h-8 sm:w-9 sm:h-9 rounded-lg sm:rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[#EADBFC] dark:border-[#322742] flex items-center justify-center shrink-0 mt-0.5">
                  {item.icon}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-1.5 sm:gap-2 flex-wrap">
                    <h3 className="text-xs sm:text-sm font-bold text-[#1E1A24] dark:text-[#F7EEFC] leading-snug">
                      {item.title}
                    </h3>
                    <span className="text-[8.5px] sm:text-[9px] font-bold uppercase tracking-wider px-1.5 py-0.5 rounded bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]">
                      {item.badge}
                    </span>
                  </div>
                  <p className="text-[11px] sm:text-xs text-[#484455] dark:text-[#A39BAC] mt-1 leading-relaxed">
                    {item.description}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Footer (Always anchored and 100% visible, Got It button never cut off) */}
        <div className="px-4 sm:px-6 py-2.5 sm:py-3 border-t border-[#EADBFC] dark:border-[#322742] flex items-center justify-end shrink-0 bg-white/95 dark:bg-[#1B1524]/95">
          <button
            type="button"
            onClick={onClose}
            aria-label="Got It, Let's Go"
            className="w-full sm:w-auto px-5 py-2.5 rounded-xl text-xs sm:text-sm font-bold bg-gradient-to-r from-[#5925DC] to-[#9B51E0] hover:from-[#4c1fc4] hover:to-[#8c42d3] text-white shadow-[0_4px_16px_rgba(89,37,220,0.3)] flex items-center justify-center gap-1.5 transition-all active:scale-95 cursor-pointer min-h-[42px]"
          >
            <Check className="w-4 h-4 stroke-[2.5]" />
            <span>Got It, Let&apos;s Go</span>
          </button>
        </div>
      </div>
    </div>
  );
};
