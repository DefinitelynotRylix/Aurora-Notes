import React, { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { motion, AnimatePresence } from 'motion/react';
import {
  Download,
  Upload,
  Lock,
  Eye,
  EyeOff,
  Check,
  CheckCircle2,
  AlertTriangle,
  X,
  FileJson,
  RefreshCw,
  FileKey2,
  KeyRound,
} from 'lucide-react';
import { Note } from '../types';
import {
  BackupEnvelope,
  BackupImportMode,
  BackupPayload,
  buildBackupFilename,
  parseBackupEnvelope,
} from '../utils/editorRules';
import {
  buildPassphraseFilename,
  canExportEncryptedBackup,
  createBackupFileContent,
  decryptBackupEnvelope,
  formatPassphraseExportContent,
  generateRecommendedPassphrase,
  triggerBackupDownload,
  triggerTextDownload,
} from '../utils/backup';

interface ExportBackupModalProps {
  isOpen: boolean;
  onClose: () => void;
  allNotes: Note[];
  customCategories: string[];
  hiddenCategories?: string[];
  onExportComplete?: (message: string) => void;
  onHaptic?: (durationMs?: number) => void;
}

export const ExportBackupModal: React.FC<ExportBackupModalProps> = ({
  isOpen,
  onClose,
  allNotes,
  customCategories,
  hiddenCategories = [],
  onExportComplete,
  onHaptic,
}) => {
  const [encryptBackup, setEncryptBackup] = useState(true);
  const [generatedPassphrase, setGeneratedPassphrase] = useState('');
  const [exportedPassphrase, setExportedPassphrase] = useState<string | null>(null);
  const [isExporting, setIsExporting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const visibleNoteCount = allNotes.filter((n) => !n.isHidden).length;
  const hasNotes = allNotes.length > 0;
  const isPassphraseSaved =
    generatedPassphrase.length > 0 && exportedPassphrase === generatedPassphrase;
  const canExport =
    hasNotes &&
    canExportEncryptedBackup(encryptBackup, generatedPassphrase, exportedPassphrase);

  useEffect(() => {
    if (isOpen) {
      setEncryptBackup(true);
      setGeneratedPassphrase(generateRecommendedPassphrase());
      setExportedPassphrase(null);
      setError(null);
    }
  }, [isOpen]);

  const handleRegenerate = () => {
    onHaptic?.();
    const next = generateRecommendedPassphrase();
    setGeneratedPassphrase(next);
    setExportedPassphrase(null);
    setError(null);
  };

  const handleSavePassphrase = () => {
    if (!hasNotes || !generatedPassphrase) return;
    onHaptic?.();
    setError(null);
    try {
      const now = new Date();
      const backupName = buildBackupFilename(now, true);
      const passphraseFile = buildPassphraseFilename(now);
      const content = formatPassphraseExportContent(generatedPassphrase, backupName, now);
      triggerTextDownload(content, passphraseFile);
      setExportedPassphrase(generatedPassphrase);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not export passphrase file.');
    }
  };

  const handleClose = () => {
    if (isExporting) return;
    onHaptic?.();
    setError(null);
    setExportedPassphrase(null);
    onClose();
  };

  const handleExport = async () => {
    onHaptic?.();
    setError(null);
    if (!hasNotes) {
      setError('No notes available to export.');
      return;
    }
    if (encryptBackup && !canExport) {
      setError('Save the generated passphrase file before exporting an encrypted backup.');
      return;
    }

    setIsExporting(true);
    try {
      const payload: BackupPayload<Note> = {
        notes: allNotes,
        customCategories,
        hiddenCategories,
      };
      const result = await createBackupFileContent(
        payload,
        encryptBackup ? generatedPassphrase : '',
        Date.now(),
        {
          requireNonEmptyNotes: true,
          ...(encryptBackup
            ? {
                requireGeneratedPassphrase: true,
                exportedPassphrase,
              }
            : {}),
        }
      );
      const filename = buildBackupFilename(new Date(), result.encrypted);
      triggerBackupDownload(result.content, filename);
      onExportComplete?.(
        result.encrypted
          ? `Exported encrypted backup (${filename}).`
          : `Exported backup (${filename}).`
      );
      setExportedPassphrase(null);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not create backup file.');
    } finally {
      setIsExporting(false);
    }
  };

  if (typeof document === 'undefined') return null;

  return createPortal(
    <AnimatePresence>
      {isOpen && (
        <motion.div
          key="export-backup-backdrop"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs"
          onClick={handleClose}
          data-no-tab-swipe="true"
        >
          <motion.div
            key="export-backup-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Export backup"
            data-testid="export-backup-modal"
            initial={{ opacity: 0, scale: 0.96, y: 8 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.97, y: 6 }}
            transition={{ duration: 0.16, ease: [0.22, 1, 0.36, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-2xl bg-white dark:bg-[#1A1423] border border-[#E4D9F4] dark:border-[#2D233D] shadow-2xl p-5 space-y-4"
          >
            {/* Header */}
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="text-[16px] font-bold text-[#1E1A24] dark:text-[#F7EEFC] tracking-tight">
                  Export Backup
                </h2>
                <p className="text-[11px] text-[#797487] dark:text-[#A39BAC] mt-0.5">
                  {visibleNoteCount} {visibleNoteCount === 1 ? 'note' : 'notes'} &middot;{' '}
                  {customCategories.length} {customCategories.length === 1 ? 'tag' : 'tags'}
                </p>
              </div>
              <button
                type="button"
                aria-label="Close export backup dialog"
                onClick={handleClose}
                className="p-1.5 rounded-lg text-[#797487] dark:text-[#A39BAC] hover:bg-[#F4EBFF] dark:hover:bg-[#271F35] transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Format Segmented Control (mirrors Settings Appearance) */}
            <section className="space-y-1.5">
              <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-0.5">
                Format
              </h3>
              <div className="grid grid-cols-2 gap-2" role="radiogroup" aria-label="Backup format">
                <button
                  type="button"
                  role="radio"
                  aria-checked={encryptBackup}
                  data-testid="export-mode-encrypted"
                  onClick={() => {
                    onHaptic?.();
                    setEncryptBackup(true);
                    setError(null);
                  }}
                  className={`py-2.5 px-3 rounded-xl border flex items-center justify-center gap-1.5 text-xs transition-all cursor-pointer ${
                    encryptBackup
                      ? 'bg-[#EFE4FF] dark:bg-[#3A2759] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#DFC5FF] font-bold shadow-xs'
                      : 'bg-white dark:bg-[#271F35] border-[#D6C6EC] dark:border-[#4A3B63] text-[#3B3447] dark:text-[#DCD4EB] font-semibold hover:bg-[#F7F3FC] dark:hover:bg-[#312743]'
                  }`}
                >
                  <Lock className="w-3.5 h-3.5 shrink-0" />
                  <span>Encrypted</span>
                </button>

                <button
                  type="button"
                  role="radio"
                  aria-checked={!encryptBackup}
                  data-testid="export-mode-plain"
                  onClick={() => {
                    onHaptic?.();
                    setEncryptBackup(false);
                    setError(null);
                  }}
                  className={`py-2.5 px-3 rounded-xl border flex items-center justify-center gap-1.5 text-xs transition-all cursor-pointer ${
                    !encryptBackup
                      ? 'bg-[#EFE4FF] dark:bg-[#3A2759] border-[#5925DC] dark:border-[#9D5AF5] text-[#5925DC] dark:text-[#DFC5FF] font-bold shadow-xs'
                      : 'bg-white dark:bg-[#271F35] border-[#D6C6EC] dark:border-[#4A3B63] text-[#3B3447] dark:text-[#DCD4EB] font-semibold hover:bg-[#F7F3FC] dark:hover:bg-[#312743]'
                  }`}
                >
                  <FileJson className="w-3.5 h-3.5 shrink-0" />
                  <span>Plain JSON</span>
                </button>
              </div>
            </section>

            {/* Flat hairline-divided rows (mirrors Settings General / Updates / Backup) */}
            {encryptBackup ? (
              <section className="space-y-1.5" data-testid="recommended-passphrase-box">
                <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-0.5">
                  Passphrase
                </h3>

                <div className="divide-y divide-[#E4D9F4] dark:divide-[#2D233D] border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80">
                  {/* Row 1: Generated passphrase value + New */}
                  <div className="py-2.5 px-0.5 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0">
                      <KeyRound className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
                      <div className="min-w-0">
                        <code
                          data-testid="recommended-passphrase-value"
                          className="block font-mono text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC] select-all break-all leading-snug"
                        >
                          {generatedPassphrase}
                        </code>
                        <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] mt-0.5">
                          Generated passphrase
                        </div>
                      </div>
                    </div>

                    <button
                      type="button"
                      data-testid="regenerate-passphrase-btn"
                      aria-label="Generate new passphrase"
                      onClick={handleRegenerate}
                      className="px-3 py-1.5 rounded-xl bg-white dark:bg-[#271F35] hover:bg-[#F4EBFF] dark:hover:bg-[#312743] text-[#5925DC] dark:text-[#C296FD] border border-[#D6C6EC] dark:border-[#4A3B63] text-[11px] font-bold flex items-center gap-1.5 transition-all cursor-pointer shrink-0"
                    >
                      <RefreshCw className="w-3 h-3" />
                      <span>New</span>
                    </button>
                  </div>

                  {/* Row 2: Save passphrase file */}
                  <div className="py-2.5 px-0.5 flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0">
                      <FileKey2 className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
                      <div className="min-w-0">
                        <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                          Passphrase File
                        </div>
                        <div
                          data-testid="passphrase-export-status"
                          className={`text-[11px] truncate ${
                            !hasNotes
                              ? 'text-[#797487] dark:text-[#A39BAC]'
                              : isPassphraseSaved
                                ? 'text-emerald-600 dark:text-emerald-400 font-medium'
                                : 'text-[#797487] dark:text-[#A39BAC]'
                          }`}
                        >
                          {!hasNotes
                            ? 'Create a note first to export'
                            : isPassphraseSaved
                              ? 'Saved · ready to export'
                              : 'Save .txt file before exporting'}
                        </div>
                      </div>
                    </div>

                    <button
                      type="button"
                      data-testid="save-passphrase-btn"
                      disabled={!hasNotes}
                      onClick={handleSavePassphrase}
                      className={`px-3 py-1.5 rounded-xl border text-[11px] font-bold flex items-center gap-1.5 transition-all cursor-pointer disabled:opacity-45 disabled:cursor-not-allowed shrink-0 ${
                        isPassphraseSaved
                          ? 'bg-emerald-50 dark:bg-emerald-950/40 border-emerald-300 dark:border-emerald-700 text-emerald-700 dark:text-emerald-300'
                          : 'bg-white dark:bg-[#271F35] hover:bg-[#F4EBFF] dark:hover:bg-[#312743] text-[#5925DC] dark:text-[#C296FD] border-[#D6C6EC] dark:border-[#4A3B63]'
                      }`}
                    >
                      {isPassphraseSaved ? (
                        <>
                          <Check className="w-3.5 h-3.5" />
                          <span>Saved</span>
                        </>
                      ) : (
                        <>
                          <Download className="w-3 h-3" />
                          <span>Save</span>
                        </>
                      )}
                    </button>
                  </div>
                </div>
              </section>
            ) : (
              <section className="space-y-1.5">
                <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-0.5">
                  Details
                </h3>

                <div className="border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80 py-2.5 px-0.5 flex items-center gap-3">
                  <FileJson className="w-4 h-4 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
                  <div className="min-w-0">
                    <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                      Unencrypted Backup
                    </div>
                    <div className="text-[11px] text-[#797487] dark:text-[#A39BAC]">
                      {hasNotes
                        ? 'Readable JSON including tags and handwriting · store privately'
                        : 'Create a note first to export a backup'}
                    </div>
                  </div>
                </div>
              </section>
            )}

            {error && (
              <div
                role="alert"
                data-testid="export-backup-error"
                className="px-2.5 py-2 rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 text-[11px] font-medium text-rose-700 dark:text-rose-300 flex items-center gap-2"
              >
                <AlertTriangle className="w-3.5 h-3.5 shrink-0" />
                <span>{error}</span>
              </div>
            )}

            {/* Footer */}
            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={handleClose}
                disabled={isExporting}
                className="px-3.5 py-2 rounded-xl text-[12px] font-semibold bg-white dark:bg-[#271F35] hover:bg-[#F7F3FC] dark:hover:bg-[#312743] text-[#3B3447] dark:text-[#DCD4EB] border border-[#D6C6EC] dark:border-[#4A3B63] transition-colors cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="export-backup-confirm-btn"
                disabled={isExporting || !hasNotes || (encryptBackup && !canExport)}
                onClick={handleExport}
                className="px-4 py-2 rounded-xl text-[12px] font-bold text-white bg-[#5925DC] hover:bg-[#4B1FC2] dark:bg-[#7839EE] dark:hover:bg-[#8B4DF7] shadow-xs transition-colors cursor-pointer active:scale-95 disabled:opacity-45 disabled:cursor-not-allowed flex items-center gap-1.5"
              >
                {encryptBackup ? <Lock className="w-3.5 h-3.5" /> : <Download className="w-3.5 h-3.5" />}
                <span>
                  {isExporting
                    ? 'Exporting...'
                    : encryptBackup
                      ? 'Export Encrypted'
                      : 'Export Backup'}
                </span>
              </button>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>,
    document.body
  );
};

interface ImportBackupModalProps {
  isOpen: boolean;
  onClose: () => void;
  onImportPayload: (payload: BackupPayload<Note>, mode: BackupImportMode) => void;
  onHaptic?: (durationMs?: number) => void;
}

export const ImportBackupModal: React.FC<ImportBackupModalProps> = ({
  isOpen,
  onClose,
  onImportPayload,
  onHaptic,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFileName, setSelectedFileName] = useState<string | null>(null);
  const [envelope, setEnvelope] = useState<BackupEnvelope<Note> | null>(null);
  const [unlockedPayload, setUnlockedPayload] = useState<BackupPayload<Note> | null>(null);
  const [passphrase, setPassphrase] = useState('');
  const [showPassphrase, setShowPassphrase] = useState(false);
  const [importMode, setImportMode] = useState<BackupImportMode>('merge');
  const [isDecrypting, setIsDecrypting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const resetState = () => {
    setSelectedFileName(null);
    setEnvelope(null);
    setUnlockedPayload(null);
    setPassphrase('');
    setShowPassphrase(false);
    setImportMode('merge');
    setError(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  };

  const handleClose = () => {
    if (isDecrypting) return;
    onHaptic?.();
    resetState();
    onClose();
  };

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setUnlockedPayload(null);
    setPassphrase('');
    setSelectedFileName(file.name);

    try {
      const rawText = await file.text();
      const parsed = parseBackupEnvelope<Note>(rawText);
      if (!parsed.ok || !parsed.envelope) {
        setEnvelope(null);
        setError(parsed.error || 'Could not read this backup file.');
        return;
      }
      setEnvelope(parsed.envelope);
      if (!parsed.envelope.encrypted) {
        setUnlockedPayload(parsed.envelope.data);
      }
    } catch {
      setEnvelope(null);
      setError('Could not read the selected file.');
    }
  };

  const handleUnlock = async () => {
    if (!envelope || !envelope.encrypted) return;
    onHaptic?.();
    setError(null);
    setIsDecrypting(true);
    try {
      const result = await decryptBackupEnvelope<Note>(envelope, passphrase);
      if (!result.ok || !result.payload) {
        setError(result.error || 'Incorrect passphrase or damaged backup file.');
        return;
      }
      setUnlockedPayload(result.payload);
    } finally {
      setIsDecrypting(false);
    }
  };

  const handleConfirmImport = () => {
    if (!unlockedPayload) return;
    onHaptic?.();
    onImportPayload(unlockedPayload, importMode);
    resetState();
    onClose();
  };

  const formattedDate = envelope
    ? new Date(envelope.exportedAt).toLocaleDateString(undefined, {
        year: 'numeric',
        month: 'short',
        day: 'numeric',
      })
    : '';

  if (typeof document === 'undefined') return null;

  return createPortal(
    <AnimatePresence>
      {isOpen && (
        <motion.div
          key="import-backup-backdrop"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-[70] flex items-center justify-center p-4 bg-black/55 backdrop-blur-xs"
          onClick={handleClose}
          data-no-tab-swipe="true"
        >
          <motion.div
            key="import-backup-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Import backup"
            data-testid="import-backup-modal"
            initial={{ opacity: 0, scale: 0.94, y: 10 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.95, y: 8 }}
            transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-2xl bg-white dark:bg-[#1E1828] border border-[#EADBFC] dark:border-[#392E4D] shadow-2xl p-5 space-y-4"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] flex items-center justify-center text-[#5925DC] dark:text-[#C296FD]">
                  <Upload className="w-4 h-4" />
                </div>
                <div>
                  <h2 className="text-[15px] font-bold text-[#1E1A24] dark:text-[#F7EEFC]">
                    Import Backup
                  </h2>
                  <p className="text-[11px] text-[#797487] dark:text-[#A39BAC]">
                    Restore notes from an Aurora Notes backup file
                  </p>
                </div>
              </div>
              <button
                type="button"
                aria-label="Close import backup dialog"
                onClick={handleClose}
                className="p-1.5 rounded-lg text-[#797487] hover:bg-[#F4EBFF] dark:hover:bg-[#2B1E3E] cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="space-y-3">
              <input
                ref={fileInputRef}
                type="file"
                accept=".json,.aurorabak,application/json"
                data-testid="import-backup-file-input"
                onChange={handleFileChange}
                className="hidden"
              />

              <button
                type="button"
                onClick={() => {
                  onHaptic?.();
                  fileInputRef.current?.click();
                }}
                className="w-full px-3.5 py-3 rounded-xl border border-dashed border-[#C7B3E8] dark:border-[#4A3B63] bg-[#FAF8FB] dark:bg-[#140F1C] hover:bg-[#F4EBFF]/60 dark:hover:bg-[#241B33] flex items-center gap-3 text-left transition-colors cursor-pointer"
              >
                <FileJson className="w-5 h-5 text-[#5925DC] dark:text-[#C296FD] shrink-0" />
                <div className="min-w-0 flex-1">
                  <div className="text-[12.5px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC] truncate">
                    {selectedFileName || 'Choose backup file (.json)'}
                  </div>
                  <div className="text-[11px] text-[#797487] dark:text-[#A39BAC]">
                    Supports plain and passphrase-encrypted backups
                  </div>
                </div>
              </button>

              {envelope && envelope.encrypted && !unlockedPayload && (
                <div className="space-y-2 pt-1">
                  <div className="flex items-center gap-1.5 text-[12px] font-semibold text-[#5925DC] dark:text-[#C296FD]">
                    <Lock className="w-3.5 h-3.5" />
                    <span>Encrypted backup &middot; {formattedDate}</span>
                  </div>
                  <div className="relative">
                    <input
                      type={showPassphrase ? 'text' : 'password'}
                      value={passphrase}
                      onChange={(e) => {
                        setPassphrase(e.target.value);
                        setError(null);
                      }}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') {
                          handleUnlock();
                        }
                      }}
                      placeholder="Enter backup passphrase"
                      data-testid="import-passphrase-input"
                      className="w-full pl-3 pr-9 py-2 rounded-xl text-[13px] bg-[#FAF8FB] dark:bg-[#140F1C] border border-[#EADBFC] dark:border-[#392E4D] text-[#1E1A24] dark:text-[#F7EEFC] placeholder-[#8A8399] focus:outline-none focus:ring-2 focus:ring-[#5925DC]/25"
                    />
                    <button
                      type="button"
                      aria-label={showPassphrase ? 'Hide passphrase' : 'Show passphrase'}
                      onClick={() => {
                        onHaptic?.();
                        setShowPassphrase((v) => !v);
                      }}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 text-[#797487] hover:text-[#1E1A24] dark:hover:text-[#F7EEFC] cursor-pointer"
                    >
                      {showPassphrase ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                    </button>
                  </div>
                  <button
                    type="button"
                    data-testid="import-unlock-btn"
                    disabled={isDecrypting}
                    onClick={handleUnlock}
                    className="w-full py-2 rounded-xl text-[12px] font-bold text-white bg-[#5925DC] hover:bg-[#4B1FC2] dark:bg-[#7839EE] cursor-pointer active:scale-[0.99] disabled:opacity-60"
                  >
                    {isDecrypting ? 'Decrypting...' : 'Unlock Backup'}
                  </button>
                </div>
              )}

              {unlockedPayload && (
                <div className="space-y-3 pt-1" data-testid="import-backup-ready">
                  <div className="p-2.5 rounded-xl bg-[#F4EBFF]/80 dark:bg-[#2B1E3E]/70 border border-[#D8C5F8] dark:border-[#4B3966] flex items-center gap-2 text-[12px] font-medium text-[#3D1D8F] dark:text-[#DFC8FF]">
                    <CheckCircle2 className="w-4 h-4 shrink-0" />
                    <span>
                      Ready: {unlockedPayload.notes.length}{' '}
                      {unlockedPayload.notes.length === 1 ? 'note' : 'notes'} &middot;{' '}
                      {unlockedPayload.customCategories.length}{' '}
                      {unlockedPayload.customCategories.length === 1 ? 'tag' : 'tags'} ({formattedDate})
                    </span>
                  </div>

                  <div className="space-y-1.5">
                    <div className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC]">
                      Restore mode
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        role="radio"
                        aria-checked={importMode === 'merge'}
                        data-testid="import-mode-merge"
                        onClick={() => {
                          onHaptic?.();
                          setImportMode('merge');
                        }}
                        className={`p-2.5 rounded-xl border text-left transition-all cursor-pointer ${
                          importMode === 'merge'
                            ? 'bg-[#F4EBFF] dark:bg-[#2B1E3E] border-[#5925DC] dark:border-[#9D5AF5]'
                            : 'bg-transparent border-[#E4D9F4] dark:border-[#322742]'
                        }`}
                      >
                        <div className="text-[12.5px] font-bold text-[#1E1A24] dark:text-[#F7EEFC]">
                          Merge
                        </div>
                        <div className="text-[10.5px] text-[#797487] dark:text-[#A39BAC] leading-tight mt-0.5">
                          Keep existing &amp; newest copy by ID
                        </div>
                      </button>

                      <button
                        type="button"
                        role="radio"
                        aria-checked={importMode === 'replace'}
                        data-testid="import-mode-replace"
                        onClick={() => {
                          onHaptic?.();
                          setImportMode('replace');
                        }}
                        className={`p-2.5 rounded-xl border text-left transition-all cursor-pointer ${
                          importMode === 'replace'
                            ? 'bg-rose-50 dark:bg-rose-950/40 border-rose-500 dark:border-rose-400'
                            : 'bg-transparent border-[#E4D9F4] dark:border-[#322742]'
                        }`}
                      >
                        <div className="text-[12.5px] font-bold text-[#1E1A24] dark:text-[#F7EEFC]">
                          Replace all
                        </div>
                        <div className="text-[10.5px] text-[#797487] dark:text-[#A39BAC] leading-tight mt-0.5">
                          Overwrite current local notes
                        </div>
                      </button>
                    </div>
                  </div>
                </div>
              )}

              {error && (
                <div
                  role="alert"
                  data-testid="import-backup-error"
                  className="p-2.5 rounded-xl bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 text-[11.5px] font-medium text-rose-700 dark:text-rose-300 flex items-center gap-2"
                >
                  <AlertTriangle className="w-3.5 h-3.5 shrink-0" />
                  <span>{error}</span>
                </div>
              )}
            </div>

            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={handleClose}
                disabled={isDecrypting}
                className="px-3.5 py-2 rounded-xl text-[12px] font-semibold text-[#484455] dark:text-[#DCD4EB] bg-[#F4EBFF]/60 dark:bg-[#2A2138] hover:bg-[#EDE0FF] dark:hover:bg-[#362B47] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                data-testid="import-backup-confirm-btn"
                disabled={!unlockedPayload}
                onClick={handleConfirmImport}
                className={`px-4 py-2 rounded-xl text-[12px] font-bold text-white shadow-xs cursor-pointer active:scale-95 disabled:opacity-40 disabled:cursor-not-allowed ${
                  importMode === 'replace' && unlockedPayload
                    ? 'bg-rose-600 hover:bg-rose-700'
                    : 'bg-[#5925DC] hover:bg-[#4B1FC2] dark:bg-[#7839EE]'
                }`}
              >
                {importMode === 'replace' ? 'Replace All' : 'Import & Merge'}
              </button>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>,
    document.body
  );
};
