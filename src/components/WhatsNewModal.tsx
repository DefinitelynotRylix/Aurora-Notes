import React from 'react';
import {
  Sparkles,
  Trash2,
  Zap,
  Tablet,
  FileText,
  Check,
  X,
  Paintbrush,
  ShieldCheck
} from 'lucide-react';

export const CURRENT_WHATS_NEW_VERSION = '1.7.0';

interface WhatsNewModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const WhatsNewModal: React.FC<WhatsNewModalProps> = ({
  isOpen,
  onClose,
}) => {
  if (!isOpen) return null;

  const highlights = [
    {
      icon: <ShieldCheck className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Hidden Space & Screen Capture Protection',
      badge: 'PRIVACY VAULT',
      description:
        'Hide sensitive notes into an AES-256 encrypted second space. Pull down from the top of the Notes menu until the lock emblem appears and unlock directly with your native device lockscreen (biometric or system PIN/pattern)—with automatic screenshot & screen-recording prevention, regular or handwritten notes, isolated tags, search, and one-tap restore.',
    },
    {
      icon: <Sparkles className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Cleaner Interface & Confirmations',
      badge: 'UI UPDATE',
      description:
        'Streamlined header, Share window, Read-Only archive badges, and selection bar ("Trash"), fixed the horizontal Share close button, and added a confirmation dialog before permanently deleting individual notes in Trash.',
    },
    {
      icon: <Tablet className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Collapsible TAGS Sidebar & Synced Pill',
      badge: 'NAVIGATION',
      description:
        'Collapse or expand the left TAGS rail anytime in tablet and landscape mode, and enjoy the bouncy floating navigation pill smoothly synced with hand-swipe gestures.',
    },
    {
      icon: <Paintbrush className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD]" />,
      title: 'Handwriting Mode (Phone & Tablet)',
      badge: 'INK & ERASER',
      description:
        'Tap the paintbrush button on any phone or tablet to write naturally with your finger or stylus on blank, ruled, or grid paper—with instant canvas saving, a 3-size circular area eraser, and PNG-only sharing.',
    },
    {
      icon: <Trash2 className="w-5 h-5 text-rose-600 dark:text-rose-400" />,
      title: 'Read-Only Trashed Note Viewer',
      badge: 'TRASH',
      description:
        'Tap any note in Trash to open and read its full content safely in read-only mode—complete with one-tap Restore and confirmed permanent Delete actions, just like Archived notes.',
    },
    {
      icon: <Zap className="w-5 h-5 text-[#8B3DFF] dark:text-[#C296FD]" />,
      title: 'Instant, Lag-Free Startup',
      badge: 'PERFORMANCE',
      description:
        'Eliminated multi-second cold-start lag by caching the encryption key in memory, skipping redundant startup storage rewrites, and warming up secondary menus right after the first frame draws.',
    },
    {
      icon: <FileText className="w-5 h-5 text-emerald-600 dark:text-emerald-400" />,
      title: 'Open .md Files & Quick Create Shortcut',
      badge: 'SHORTCUTS',
      description:
        'Open saved Markdown (.md) files directly from your file manager with Aurora Notes, or long-press the app icon on your home screen to launch straight into a new note.',
    },
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-2.5 sm:p-5 bg-[#1E1A24]/65 dark:bg-black/80 backdrop-blur-md animate-fadeIn overflow-y-auto">
      <div className="glass-floating w-full max-w-lg rounded-2xl sm:rounded-3xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] shadow-[0_24px_60px_rgba(89,37,220,0.25)] dark:shadow-[0_24px_60px_rgba(0,0,0,0.85)] flex flex-col overflow-hidden max-h-[calc(100dvh-1.25rem)] sm:max-h-[88dvh] my-auto">
        {/* Header (Anchored, never compressed) */}
        <div className="glass-panel px-4 sm:px-6 py-3 sm:py-3.5 border-b border-[#EADBFC] dark:border-[#322742] flex items-center justify-between gap-2.5 shrink-0">
          <div className="flex items-center gap-2.5 sm:gap-3 min-w-0">
            <div className="w-9 h-9 sm:w-10 sm:h-10 rounded-xl sm:rounded-2xl bg-gradient-to-tr from-[#5925DC] to-[#9B51E0] text-white flex items-center justify-center shadow-sm shrink-0">
              <Sparkles className="w-4 h-4 sm:w-5 sm:h-5" />
            </div>
            <div className="min-w-0">
              <span className="inline-block text-[9px] sm:text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-full bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742]">
                Major Update • v{CURRENT_WHATS_NEW_VERSION}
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
        <div className="p-3.5 sm:p-5 overflow-y-auto space-y-2.5 sm:space-y-3 flex-1 min-h-0 custom-scrollbar">
          <p className="text-[11.5px] sm:text-xs text-[#797487] dark:text-[#A39BAC] leading-relaxed">
            Aurora Notes has been updated! Here is a quick overview of the new capabilities in this release (shown once after updating):
          </p>

          <div className="space-y-2.5">
            {highlights.map((item) => (
              <div
                key={item.title}
                className="p-3 sm:p-3.5 rounded-xl sm:rounded-2xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] flex items-start gap-2.5 sm:gap-3 shadow-2xs"
              >
                <div className="w-8 h-8 sm:w-9 sm:h-9 rounded-lg sm:rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] border border-[#EADBFC] dark:border-[#322742] flex items-center justify-center shrink-0 mt-0.5">
                  {item.icon}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-1.5 sm:gap-2 flex-wrap">
                    <h3 className="text-xs sm:text-sm font-bold text-[#1E1A24] dark:text-[#F7EEFC] leading-snug">
                      {item.title}
                    </h3>
                    <span className="text-[8.5px] sm:text-[9px] font-bold uppercase tracking-wider px-1.5 py-0.2 rounded bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD]">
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
        <div className="glass-panel px-4 sm:px-6 py-2.5 sm:py-3.5 border-t border-[#EADBFC] dark:border-[#322742] flex flex-col-reverse sm:flex-row items-center justify-between gap-2 sm:gap-3 shrink-0 bg-white/98 dark:bg-[#1B1524]/98">
          <span className="text-[10px] sm:text-[11px] text-[#797487] dark:text-[#A39BAC] font-medium text-center sm:text-left">
            Shown once after update restart
          </span>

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
