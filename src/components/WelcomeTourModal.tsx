import React, { useEffect, useState } from 'react';
import {
  Sparkles,
  ShieldCheck,
  CheckCircle2,
  FolderKanban,
  Smartphone,
  LayoutTemplate,
  Paintbrush,
  ArrowRight,
  ArrowLeft,
  X,
} from 'lucide-react';

interface WelcomeTourModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const WelcomeTourModal: React.FC<WelcomeTourModalProps> = ({
  isOpen,
  onClose,
}) => {
  const [currentPage, setCurrentPage] = useState(0);

  useEffect(() => {
    if (isOpen) {
      setCurrentPage(0);
    }
  }, [isOpen]);

  if (!isOpen) return null;

  const pages = [
    {
      id: 'welcome',
      title: 'Welcome to Aurora Notes',
      subtitle: 'Refined Frosted Interface & Fluid Navigation',
      icon: <Sparkles className="w-6 h-6 text-[#5925DC] dark:text-[#C296FD]" />,
      badge: 'Workspace',
      content: (
        <div className="space-y-4">
          <p className="text-sm text-[#484455] dark:text-[#C5BECD] leading-relaxed">
            Aurora Notes is a private, offline-first workspace crafted for effortless capture, thoughtful organization, and distraction-free focus across phones and tablets.
          </p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Frosted Navigation &amp; Refraction</span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Swipe naturally between Notes, Archive, Trash, and Settings with a floating frosted navigation pill that refracts scrolling content beneath it.
              </p>
            </div>
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Adaptive Grid &amp; Column Views</span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Switch seamlessly between Masonry Grid and Column layouts from the header controls, with a frosted droplet Undo pill whenever notes are moved.
              </p>
            </div>
          </div>
          <div className="p-3.5 rounded-2xl bg-[#F4EBFF]/80 dark:bg-[#2B1E3E]/60 border border-[#EADBFC] dark:border-[#322742] flex items-center gap-3">
            <div className="w-8 h-8 rounded-xl bg-[#5925DC] text-white flex items-center justify-center font-bold text-sm shrink-0">
              ✦
            </div>
            <p className="text-xs text-[#5925DC] dark:text-[#C296FD] font-medium leading-relaxed">
              No account or cloud sign-in required. Your workspace stays strictly on your device from first launch.
            </p>
          </div>
        </div>
      ),
    },
    {
      id: 'compose',
      title: 'Compose, Illustrate & Sketch',
      subtitle: 'Rich Formatting, Scenic Themes, Templates & Precision Ink',
      icon: <Paintbrush className="w-6 h-6 text-[#5925DC] dark:text-[#C296FD]" />,
      badge: 'Editor & Ink',
      content: (
        <div className="space-y-4">
          <p className="text-sm text-[#484455] dark:text-[#C5BECD] leading-relaxed">
            Capture structured thoughts, themed pages, or freehand diagrams inside one unified editor built for clarity and speed:
          </p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1 flex items-center gap-1.5">
                <LayoutTemplate className="w-3.5 h-3.5 text-[#5925DC] dark:text-[#C296FD]" />
                Formatting, Colors &amp; Themes
              </span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Format notes with headings, inline styles, checklists, clickable links, 6 ready-to-use templates, live-preview card colors, and 5 scenic themes.
              </p>
            </div>
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1 flex items-center gap-1.5">
                <Paintbrush className="w-3.5 h-3.5 text-[#5925DC] dark:text-[#C296FD]" />
                Handwriting &amp; Ink Canvas
              </span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Switch to Handwriting Mode anytime to draw with finger or stylus on Blank, Ruled, or Grid paper with instant stroke saving and a 3-size eraser.
              </p>
            </div>
          </div>
        </div>
      ),
    },
    {
      id: 'organization',
      title: 'Organize With Clarity',
      subtitle: 'Smart Sorting, Instant Search, Tags & On-Time Reminders',
      icon: <FolderKanban className="w-6 h-6 text-[#9B51E0] dark:text-[#C296FD]" />,
      badge: 'Organization',
      content: (
        <div className="space-y-4">
          <p className="text-sm text-[#484455] dark:text-[#C5BECD] leading-relaxed">
            Keep growing collections structured and effortless to browse with dedicated local organization tools:
          </p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Tags, Sorting &amp; Custom Order</span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Filter by custom tags, sort by edited date, creation date, title, or color, and press and hold cards to arrange notes in your preferred order.
              </p>
            </div>
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742] shadow-xs">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Reminders &amp; Highlighted Search</span>
              <p className="text-[#797487] dark:text-[#A39BAC] leading-normal">
                Attach one-time or repeating reminders to any note and locate details immediately with real-time highlighted search across titles, text, and tags.
              </p>
            </div>
          </div>
        </div>
      ),
    },
    {
      id: 'local-privacy',
      title: 'Offline Storage & Network Privacy',
      subtitle: 'Encrypted Backups, Clean Exports & GitHub-Only Updates',
      icon: <ShieldCheck className="w-6 h-6 text-emerald-600 dark:text-emerald-400" />,
      badge: 'Privacy & Backups',
      content: (
        <div className="space-y-4">
          <p className="text-sm text-[#484455] dark:text-[#C5BECD] leading-relaxed">
            Every note, checklist, and handwritten stroke remains stored locally on your device, giving you full ownership over your library:
          </p>
          <div className="space-y-2.5">
            <div className="p-3 rounded-xl bg-emerald-50/80 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800 flex items-center gap-2.5 text-xs text-emerald-900 dark:text-emerald-200 font-medium">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
              <span>On-Device Protection: Notes, tags, images, and ink strokes remain stored locally on your device at rest.</span>
            </div>
            <div className="p-3 rounded-xl bg-emerald-50/80 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800 flex items-center gap-2.5 text-xs text-emerald-900 dark:text-emerald-200 font-medium">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
              <span>Portable Backups &amp; Exports: Export plain or encrypted backups with generated recovery passphrases, plus Markdown, text, and PNG shares.</span>
            </div>
            <div className="p-3 rounded-xl bg-emerald-50/80 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800 flex items-center gap-2.5 text-xs text-emerald-900 dark:text-emerald-200 font-medium">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
              <span>GitHub-Only Update Access: Outbound internet connections are strictly restricted to GitHub release servers for app updates.</span>
            </div>
          </div>
        </div>
      ),
    },
    {
      id: 'native-security',
      title: 'Hardware Lock & Hidden Space',
      subtitle: 'Biometric Protection, Second Space & Safe Recovery',
      icon: <Smartphone className="w-6 h-6 text-[#5925DC] dark:text-[#C296FD]" />,
      badge: 'Security',
      content: (
        <div className="space-y-4">
          <p className="text-sm text-[#484455] dark:text-[#C5BECD] leading-relaxed">
            Protect sensitive entries with system-level authentication and thoughtful safeguards against accidental edits or deletion:
          </p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742]">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Biometric Lock &amp; Hidden Space</span>
              <p className="text-[#797487] dark:text-[#A39BAC]">
                Secure app launch with Fingerprint, Face unlock, or system PIN, and pull down on Notes to reveal your private Hidden Space.
              </p>
            </div>
            <div className="p-3.5 rounded-2xl bg-white dark:bg-[#1B1524] border border-[#EADBFC] dark:border-[#322742]">
              <span className="font-bold text-[#1E1A24] dark:text-[#F7EEFC] block mb-1">Read-Only Archive &amp; Data Guard</span>
              <p className="text-[#797487] dark:text-[#A39BAC]">
                Archived and trashed notes stay read-only with one-tap restoration, while full library erasure remains protected inside Settings under Manage Data.
              </p>
            </div>
          </div>
        </div>
      ),
    },
  ];

  const current = pages[currentPage];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-5 bg-[#1E1A24]/50 dark:bg-black/70 backdrop-blur-md animate-fadeIn">
      <div className="glass-floating w-full max-w-2xl rounded-3xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] shadow-[0_24px_60px_rgba(89,37,220,0.2)] dark:shadow-[0_24px_60px_rgba(0,0,0,0.8)] flex flex-col overflow-hidden max-h-[92vh]">
        {/* Header */}
        <div className="glass-panel px-6 py-4 border-b border-[#EADBFC] dark:border-[#322742] flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] flex items-center justify-center border border-[#EADBFC] dark:border-[#322742]">
              {current.icon}
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-wider text-[#5925DC] dark:text-[#C296FD]">
                {current.badge} • Step {currentPage + 1} of {pages.length}
              </span>
              <h2 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC] leading-tight">
                {current.title}
              </h2>
            </div>
          </div>

          <button
            onClick={onClose}
            aria-label="Close welcome tour"
            className="p-1.5 rounded-xl text-[#797487] dark:text-[#A39BAC] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] transition-all cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 overflow-y-auto flex-1">
          <div className="mb-2">
            <h3 className="text-xs font-semibold text-[#797487] dark:text-[#A39BAC] mb-3">
              {current.subtitle}
            </h3>
          </div>
          {current.content}
        </div>

        {/* Footer Navigation */}
        <div className="glass-panel px-6 py-4 border-t border-[#EADBFC] dark:border-[#322742] flex items-center justify-between gap-3">
          <div className="flex items-center gap-1.5">
            {pages.map((_, i) => (
              <button
                key={i}
                onClick={() => setCurrentPage(i)}
                aria-label={`Go to slide ${i + 1}`}
                className={`h-2 rounded-full transition-all cursor-pointer ${
                  currentPage === i
                    ? 'w-6 bg-[#5925DC] dark:bg-[#9D5AF5]'
                    : 'w-2 bg-[#EADBFC] dark:bg-[#322742] hover:bg-[#D6BBFB]'
                }`}
              />
            ))}
          </div>

          <div className="flex items-center gap-2">
            {currentPage > 0 && (
              <button
                type="button"
                onClick={() => setCurrentPage((prev) => prev - 1)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold text-[#484455] dark:text-[#C5BECD] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] hover:bg-[#FAF8FB] dark:hover:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] transition-all flex items-center gap-1 cursor-pointer"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Previous</span>
              </button>
            )}

            {currentPage < pages.length - 1 ? (
              <button
                type="button"
                onClick={() => setCurrentPage((prev) => prev + 1)}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-[#5925DC] hover:bg-[#4c1fc4] text-white shadow-xs flex items-center gap-1.5 transition-all active:scale-95 cursor-pointer"
              >
                <span>Next Feature</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            ) : (
              <button
                type="button"
                onClick={onClose}
                className="px-5 py-2 rounded-xl text-xs font-semibold bg-gradient-to-r from-[#5925DC] to-[#9B51E0] hover:from-[#4c1fc4] hover:to-[#8c42d3] text-white shadow-[0_4px_16px_rgba(89,37,220,0.3)] flex items-center gap-2 transition-all active:scale-95 cursor-pointer"
              >
                <span>Enter Aurora Notes</span>
                <ArrowRight className="w-4 h-4 stroke-[2.5]" />
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
