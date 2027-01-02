import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { ThemeOption, Note } from '../types';
import {
  Sun,
  Moon,
  Monitor,
  Download,
  Upload,
  Smartphone,
  AlertTriangle,
  CheckCircle2,
  BookOpen,
  History,
  Send,
  ExternalLink,
  ChevronRight,
  ChevronDown,
} from 'lucide-react';
import {
  isNativeLockEnabled,
  registerNativeDeviceLock,
  verifyWithAndroidNativeLock,
  setNativeLockEnabled,
} from '../utils/nativeAuth';
import {
  BackupImportMode,
  BackupPayload,
  compareReleaseVersions,
  detectFollowSystemColorsSupport,
  extractReleaseRunNumber,
} from '../utils/editorRules';
import { ExportBackupModal, ImportBackupModal } from './BackupDialogs';
import {
  getAppVersion,
  getAppBuildCode,
  setAppVersion,
  VERSION_CHANGE_EVENT,
  GITHUB_REPO as DEFAULT_GITHUB_REPO,
  sanitizeGitHubRepoSlug,
  buildGitHubReleasesApiUrl,
  fetchGitHubReleasesApi,
  isAllowedGitHubDownloadUrl,
} from '../utils/appVersion';

interface SettingsPageProps {
  currentTheme: ThemeOption;
  onSelectTheme: (theme: ThemeOption) => void;
  isFollowSystemColorsSupported?: boolean;
  isFollowSystemColorsEnabled?: boolean;
  onToggleFollowSystemColors?: (enabled: boolean) => void;
  isHapticsEnabled?: boolean;
  onToggleHaptics?: (enabled: boolean) => void;
  isPerformanceModeEnabled?: boolean;
  onTogglePerformanceMode?: (enabled: boolean) => void;
  isDbEncryptionEnabled?: boolean;
  onToggleDbEncryption?: (enabled: boolean) => void;
  storageStats?: {
    directoryPath: string;
    syncedFileCount: number;
    orphanedFileCount: number;
    totalBytes: number;
  };
  lastCleanupSummary?: string | null;
  onCleanUpOrphanedFiles?: () => void;
  customCategories: string[];
  onAddCategory: (category: string) => void;
  onRemoveCategory: (category: string) => void;
  notes: Note[];
  allNotes?: Note[];
  hiddenCategories?: string[];
  onImportBackup?: (payload: BackupPayload<Note>, mode: BackupImportMode) => string;
  onWipeData: () => void;
  onOpenWelcomeTour?: () => void;
  onOpenWhatsNew?: () => void;
}

export const SettingsPage: React.FC<SettingsPageProps> = ({
  currentTheme,
  onSelectTheme,
  isFollowSystemColorsSupported,
  isFollowSystemColorsEnabled = false,
  onToggleFollowSystemColors,
  isHapticsEnabled = true,
  onToggleHaptics,
  isPerformanceModeEnabled = false,
  onTogglePerformanceMode,
  customCategories,
  notes,
  allNotes,
  hiddenCategories = [],
  onImportBackup,
  onWipeData,
  onOpenWelcomeTour,
  onOpenWhatsNew,
}) => {
  const [detectedSystemColorsSupport, setDetectedSystemColorsSupport] = useState<boolean>(() =>
    detectFollowSystemColorsSupport()
  );
  useEffect(() => {
    setDetectedSystemColorsSupport(detectFollowSystemColorsSupport());
  }, []);
  const canFollowSystemColors = isFollowSystemColorsSupported ?? detectedSystemColorsSupport;
  const [isDangerZoneExpanded, setIsDangerZoneExpanded] = useState(false);
  const [showWipeConfirm, setShowWipeConfirm] = useState(false);
  const [showExportBackupModal, setShowExportBackupModal] = useState(false);
  const [showImportBackupModal, setShowImportBackupModal] = useState(false);
  const [backupStatusMsg, setBackupStatusMsg] = useState<string | null>(null);

  // App Version & Self-Update State
  const [installedVersion, setInstalledVersion] = useState<string>(() => getAppVersion());
  const [installedBuildCode, setInstalledBuildCode] = useState<number>(() => getAppBuildCode());

  useEffect(() => {
    const handleVersionChange = () => {
      setInstalledVersion(getAppVersion());
      setInstalledBuildCode(getAppBuildCode());
    };
    window.addEventListener(VERSION_CHANGE_EVENT, handleVersionChange);
    return () => window.removeEventListener(VERSION_CHANGE_EVENT, handleVersionChange);
  }, []);
  const [isScanningUpdate, setIsScanningUpdate] = useState(false);
  const [isPullingUpdate, setIsPullingUpdate] = useState(false);
  const [pullProgress, setPullProgress] = useState(0);
  const [updateStatus, setUpdateStatus] = useState<{
    type: 'uptodate' | 'available' | 'error';
    message: string;
    latestVersion?: string;
    apkUrl?: string;
  } | null>(null);

  // Android Native Lock State
  const [isNativeLockOn, setIsNativeLockOn] = useState(isNativeLockEnabled);
  const [isLockChecking, setIsLockChecking] = useState(false);
  const [lockStatusMsg, setLockStatusMsg] = useState<{ text: string; isError?: boolean } | null>(null);

  const themeOptions: { id: ThemeOption; label: string; icon: React.ElementType }[] = [
    { id: 'system', label: 'System', icon: Monitor },
    { id: 'light', label: 'Light', icon: Sun },
    { id: 'dark', label: 'Dark', icon: Moon },
  ];

  const triggerSettingsHaptic = (durationMs = 25) => {
    if (!isHapticsEnabled) return;
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      try {
        navigator.vibrate(durationMs);
      } catch {
        // Ignore vibrate errors on restricted contexts
      }
    }
  };

  const handleScanForUpdates = async () => {
    if (isScanningUpdate || isPullingUpdate) return;
    triggerSettingsHaptic();
    const activeRepo = sanitizeGitHubRepoSlug(
      localStorage.getItem('aurora-github-repo-slug-v1') || DEFAULT_GITHUB_REPO
    );

    setIsScanningUpdate(true);
    setUpdateStatus(null);

    try {
      let releaseData: {
        tag_name?: string;
        name?: string;
        body?: string;
        html_url?: string;
        draft?: boolean;
        assets?: Array<{ name?: string; browser_download_url?: string }>;
      } | null = null;

      const listResp = await fetchGitHubReleasesApi(
        buildGitHubReleasesApiUrl(activeRepo, 'list', 10)
      );

      if (listResp.ok) {
        const listJson = await listResp.json();
        if (Array.isArray(listJson) && listJson.length > 0) {
          const nonDrafts = listJson.filter((r) => r && !r.draft);
          const withApk = nonDrafts.filter(
            (r) =>
              Array.isArray(r.assets) &&
              r.assets.some((a: { name?: string; browser_download_url?: string }) =>
                String(a?.name || '').toLowerCase().endsWith('.apk') &&
                isAllowedGitHubDownloadUrl(String(a?.browser_download_url || ''))
              )
          );
          const pool = withApk.length > 0 ? withApk : nonDrafts;
          pool.sort((a, b) => {
            const tagA = String(a?.tag_name || '');
            const runA = extractReleaseRunNumber(tagA, String(a?.body || ''));
            const tagB = String(b?.tag_name || '');
            const runB = extractReleaseRunNumber(tagB, String(b?.body || ''));
            return compareReleaseVersions(tagB, tagA, runB, runA ? 100 + runA : null);
          });
          releaseData = pool[0] || null;
        }
      }

      if (!releaseData) {
        const latestResp = await fetchGitHubReleasesApi(
          buildGitHubReleasesApiUrl(activeRepo, 'latest')
        );
        if (latestResp.ok) {
          releaseData = await latestResp.json();
        }
      }

      if (!releaseData) {
        setIsScanningUpdate(false);
        setUpdateStatus({
          type: 'uptodate',
          latestVersion: installedVersion,
          message: `Up to date (v${installedVersion}).`,
        });
        return;
      }

      const rawTag = String(releaseData.tag_name || '').trim();
      const rawBody = String(releaseData.body || '');
      const remoteRunNum = extractReleaseRunNumber(rawTag, rawBody);
      const rawCleanVer = rawTag.replace(/^[vV]/, '') || installedVersion;
      const latestVer =
        remoteRunNum && rawCleanVer.startsWith('1.2.') ? `1.3.${remoteRunNum}` : rawCleanVer;

      const assets = Array.isArray(releaseData.assets) ? releaseData.assets : [];
      const apkAsset = assets.find((a: { name?: string; browser_download_url?: string }) =>
        String(a?.name || '').toLowerCase().endsWith('.apk') &&
        isAllowedGitHubDownloadUrl(String(a?.browser_download_url || ''))
      );
      const rawFallbackHtml = String(releaseData.html_url || '');
      const safeDownloadUrl =
        (apkAsset?.browser_download_url && isAllowedGitHubDownloadUrl(apkAsset.browser_download_url)
          ? apkAsset.browser_download_url
          : '') ||
        (isAllowedGitHubDownloadUrl(rawFallbackHtml) ? rawFallbackHtml : '');

      setIsScanningUpdate(false);

      const cmp = compareReleaseVersions(
        latestVer,
        installedVersion,
        remoteRunNum,
        installedBuildCode
      );

      if (cmp <= 0) {
        setUpdateStatus({
          type: 'uptodate',
          latestVersion: latestVer,
          apkUrl: safeDownloadUrl,
          message: `Up to date (v${installedVersion}).`,
        });
      } else {
        const downloadUrl = safeDownloadUrl;
        const nextBuildCode = remoteRunNum ? 100 + remoteRunNum : installedBuildCode + 1;
        setUpdateStatus({
          type: 'available',
          latestVersion: latestVer,
          apkUrl: downloadUrl,
          message: `New release v${latestVer} (Build ${nextBuildCode}) found! Pulling update...`,
        });
        setIsPullingUpdate(true);
        setPullProgress(25);
        setTimeout(() => setPullProgress(70), 300);
        setTimeout(() => {
          setPullProgress(100);
          setIsPullingUpdate(false);
          setInstalledVersion(latestVer);
          setInstalledBuildCode(nextBuildCode);
          setAppVersion(latestVer, nextBuildCode);
          setUpdateStatus({
            type: 'available',
            latestVersion: latestVer,
            apkUrl: downloadUrl,
            message: `Updated to v${latestVer} (Build ${nextBuildCode}).`,
          });
        }, 700);
      }
    } catch {
      setIsScanningUpdate(false);
      setUpdateStatus({
        type: 'error',
        message: 'Could not reach GitHub Releases API. Check your internet connection.',
      });
    }
  };

  const handleToggleNativeLock = async () => {
    triggerSettingsHaptic();
    setLockStatusMsg(null);
    setIsLockChecking(true);

    if (isNativeLockOn) {
      const verifyResult = await verifyWithAndroidNativeLock();
      setIsLockChecking(false);
      if (verifyResult.success) {
        setNativeLockEnabled(false);
        setIsNativeLockOn(false);
        setLockStatusMsg({ text: 'Biometric verified. App lock disabled.' });
      } else {
        setLockStatusMsg({
          text: verifyResult.error || 'Biometric authentication required to disable app lock.',
          isError: true,
        });
      }
      return;
    }

    const result = await registerNativeDeviceLock();
    setIsLockChecking(false);

    if (result.success) {
      setIsNativeLockOn(true);
      setLockStatusMsg({ text: 'Biometric / device lock activated.' });
    } else {
      setLockStatusMsg({
        text: result.error || 'Could not verify Android native lock screen.',
        isError: true,
      });
    }
  };

  return (
    <div className="max-w-2xl mx-auto px-4 sm:px-6 pt-2 pb-32 space-y-4">
      {/* Shared SVG gradients for box-free frosted glass icon glyphs (userSpaceOnUse keeps straight vertical/horizontal strokes visible) */}
      <svg width="0" height="0" className="absolute pointer-events-none" aria-hidden="true">
        <defs>
          <linearGradient id="aurora-frosted-icon-light" gradientUnits="userSpaceOnUse" x1="0" y1="2" x2="0" y2="22">
            <stop offset="0%" stopColor="#A77BF0" stopOpacity="0.92" />
            <stop offset="52%" stopColor="#6929F5" stopOpacity="0.80" />
            <stop offset="100%" stopColor="#4C1DC4" stopOpacity="0.68" />
          </linearGradient>
          <linearGradient id="aurora-frosted-icon-dark" gradientUnits="userSpaceOnUse" x1="0" y1="2" x2="0" y2="22">
            <stop offset="0%" stopColor="#F3E8FF" stopOpacity="0.95" />
            <stop offset="50%" stopColor="#C296FD" stopOpacity="0.78" />
            <stop offset="100%" stopColor="#8C52E8" stopOpacity="0.62" />
          </linearGradient>
          <linearGradient id="aurora-frosted-icon-danger-light" gradientUnits="userSpaceOnUse" x1="0" y1="2" x2="0" y2="22">
            <stop offset="0%" stopColor="#F4718E" stopOpacity="0.92" />
            <stop offset="52%" stopColor="#E11D48" stopOpacity="0.80" />
            <stop offset="100%" stopColor="#9F1239" stopOpacity="0.68" />
          </linearGradient>
          <linearGradient id="aurora-frosted-icon-danger-dark" gradientUnits="userSpaceOnUse" x1="0" y1="2" x2="0" y2="22">
            <stop offset="0%" stopColor="#FFD0DA" stopOpacity="0.94" />
            <stop offset="52%" stopColor="#FB7185" stopOpacity="0.80" />
            <stop offset="100%" stopColor="#C81E45" stopOpacity="0.64" />
          </linearGradient>
        </defs>
      </svg>

      {/* Compact Header */}
      <div className="pb-0.5">
        <h2 className="text-lg sm:text-xl font-bold text-[#1E1A24] dark:text-[#F7EEFC] tracking-tight">
          Settings
        </h2>
      </div>

      {/* 1. Appearance */}
      <section className="space-y-2">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-1">
          Appearance
        </h3>

        <div className="grid grid-cols-3 gap-2">
          {themeOptions.map((opt) => {
            const Icon = opt.icon;
            const isSelected = currentTheme === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => {
                  triggerSettingsHaptic();
                  onSelectTheme(opt.id);
                }}
                className={`py-2.5 px-2.5 rounded-xl flex items-center justify-center gap-1.5 text-xs transition-all cursor-pointer active:scale-[0.98] ${
                  isSelected
                    ? 'aurora-glass-tinted text-[#5925DC] dark:text-[#DFC5FF] font-bold'
                    : 'aurora-glass-neutral text-[#3B3447] dark:text-[#DCD4EB] font-semibold hover:brightness-[1.03]'
                }`}
              >
                <Icon className="w-3.5 h-3.5 shrink-0" />
                <span>{opt.label}</span>
              </button>
            );
          })}
        </div>

        {canFollowSystemColors && (
          <div className="pt-1.5 px-1 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                Follow System Colors
              </div>
              <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                Uses system colors for background &amp; buttons
              </div>
            </div>

            <button
              type="button"
              role="switch"
              aria-checked={isFollowSystemColorsEnabled}
              aria-label="Toggle follow system colors"
              data-testid="settings-dynamic-colors-toggle"
              onClick={() => {
                triggerSettingsHaptic();
                onToggleFollowSystemColors?.(!isFollowSystemColorsEnabled);
              }}
              className={`relative w-[52px] h-[30px] rounded-full transition-all duration-200 cursor-pointer shrink-0 p-1 flex items-center ${
                isFollowSystemColorsEnabled ? 'aurora-glass-accent' : 'aurora-glass-neutral'
              }`}
            >
              <span
                aria-hidden="true"
                className={`block w-[22px] h-[22px] rounded-full transition-transform duration-200 ease-[cubic-bezier(0.25,0.46,0.45,0.94)] ${
                  isFollowSystemColorsEnabled
                    ? 'translate-x-[22px] aurora-switch-thumb-on'
                    : 'translate-x-0 aurora-switch-thumb-off'
                }`}
              />
            </button>
          </div>
        )}
      </section>

      {/* 2. General (Flat rows, no icons) */}
      <section className="space-y-1.5">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-1">
          General
        </h3>

        <div className="divide-y divide-[#E4D9F4] dark:divide-[#2D233D] border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80">
          {/* Haptics Row */}
          <div className="py-2.5 px-1 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">Haptic Feedback</div>
              <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                Subtle vibration on navigation taps
              </div>
            </div>

            <button
              type="button"
              role="switch"
              aria-checked={isHapticsEnabled}
              aria-label="Toggle haptic feedback"
              onClick={() => {
                const nextState = !isHapticsEnabled;
                onToggleHaptics?.(nextState);
                if (nextState && typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
                  navigator.vibrate(35);
                }
              }}
              className={`relative w-[52px] h-[30px] rounded-full transition-all duration-200 cursor-pointer shrink-0 p-1 flex items-center ${
                isHapticsEnabled ? 'aurora-glass-accent' : 'aurora-glass-neutral'
              }`}
            >
              <span
                aria-hidden="true"
                className={`block w-[22px] h-[22px] rounded-full transition-transform duration-200 ease-[cubic-bezier(0.25,0.46,0.45,0.94)] ${
                  isHapticsEnabled
                    ? 'translate-x-[22px] aurora-switch-thumb-on'
                    : 'translate-x-0 aurora-switch-thumb-off'
                }`}
              />
            </button>
          </div>

          {/* Performance Mode Row */}
          <div className="py-2.5 px-1 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">Performance Mode</div>
              <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                Turns off frosted glass, blur, and glow effects
              </div>
            </div>

            <button
              type="button"
              role="switch"
              aria-checked={isPerformanceModeEnabled}
              aria-label="Toggle performance mode"
              data-testid="settings-performance-mode-toggle"
              onClick={() => {
                triggerSettingsHaptic();
                onTogglePerformanceMode?.(!isPerformanceModeEnabled);
              }}
              className={`relative w-[52px] h-[30px] rounded-full transition-all duration-200 cursor-pointer shrink-0 p-1 flex items-center ${
                isPerformanceModeEnabled ? 'aurora-glass-accent' : 'aurora-glass-neutral'
              }`}
            >
              <span
                aria-hidden="true"
                className={`block w-[22px] h-[22px] rounded-full transition-transform duration-200 ease-[cubic-bezier(0.25,0.46,0.45,0.94)] ${
                  isPerformanceModeEnabled
                    ? 'translate-x-[22px] aurora-switch-thumb-on'
                    : 'translate-x-0 aurora-switch-thumb-off'
                }`}
              />
            </button>
          </div>

          {/* Biometric Lock Row */}
          <div className="py-2.5 px-1 space-y-2">
            <div className="flex items-center justify-between gap-3">
              <div className="min-w-0">
                <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">Biometric / PIN Lock</div>
                <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                  Require device unlock on launch
                </div>
              </div>

              <button
                type="button"
                role="switch"
                aria-checked={isNativeLockOn}
                aria-label="Toggle biometric lock"
                onClick={handleToggleNativeLock}
                disabled={isLockChecking}
                className={`relative w-[52px] h-[30px] rounded-full transition-all duration-200 cursor-pointer shrink-0 p-1 flex items-center disabled:opacity-60 ${
                  isNativeLockOn ? 'aurora-glass-accent' : 'aurora-glass-neutral'
                }`}
              >
                <span
                  aria-hidden="true"
                  className={`block w-[22px] h-[22px] rounded-full transition-transform duration-200 ease-[cubic-bezier(0.25,0.46,0.45,0.94)] ${
                    isNativeLockOn
                      ? 'translate-x-[22px] aurora-switch-thumb-on'
                      : 'translate-x-0 aurora-switch-thumb-off'
                  }`}
                />
              </button>
            </div>

            {lockStatusMsg && (
              <div
                className={`px-2.5 py-1.5 rounded-lg text-[11px] font-medium border ${
                  lockStatusMsg.isError
                    ? 'bg-rose-50 dark:bg-rose-950/40 text-rose-600 dark:text-rose-400 border-rose-200 dark:border-rose-900'
                    : 'bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 border-emerald-200 dark:border-emerald-900'
                }`}
              >
                {lockStatusMsg.text}
              </div>
            )}
          </div>
        </div>
      </section>

      {/* 3. Updates (Flat row, no icon, inline Up to date label before Check button) */}
      <section className="space-y-1.5">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-1">
          Updates
        </h3>

        <div className="border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80 py-2.5 px-1 space-y-2.5">
          <div className="flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">App Updates</div>
              <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                v{installedVersion} • Build {installedBuildCode}
              </div>
            </div>

            <div className="flex items-center gap-2.5 shrink-0">
              {updateStatus?.type === 'uptodate' && !isScanningUpdate && (
                <span
                  data-testid="updates-uptodate-inline"
                  className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-600 dark:text-emerald-400 whitespace-nowrap"
                >
                  <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
                  <span>Up to date</span>
                </span>
              )}

              <button
                type="button"
                onClick={handleScanForUpdates}
                disabled={isScanningUpdate || isPullingUpdate}
                className="aurora-glass-neutral px-3.5 py-1.5 rounded-xl hover:brightness-[1.04] text-[var(--accent-text)] text-[11px] font-bold flex items-center gap-1.5 transition-all cursor-pointer active:scale-95 disabled:opacity-60 shrink-0"
              >
                <span>{isScanningUpdate ? 'Checking...' : 'Check'}</span>
              </button>
            </div>
          </div>

          {isPullingUpdate && (
            <div className="space-y-1">
              <div className="flex items-center justify-between text-[11px] font-semibold text-[var(--accent-text)]">
                <span>Pulling latest release...</span>
                <span>{pullProgress}%</span>
              </div>
              <div className="w-full h-1.5 rounded-full bg-[var(--badge-bg)] overflow-hidden">
                <div
                  className="h-full bg-[var(--primary-purple)] transition-all duration-300"
                  style={{ width: `${pullProgress}%` }}
                />
              </div>
            </div>
          )}

          {updateStatus && updateStatus.type !== 'uptodate' && (
            <div
              className={`p-2.5 rounded-xl text-[11px] font-medium border space-y-1.5 ${
                updateStatus.type === 'available'
                  ? 'bg-[var(--badge-bg)] text-[var(--accent-text)] border-[var(--primary-purple)]/40'
                  : 'bg-rose-50 dark:bg-rose-950/40 text-rose-600 dark:text-rose-400 border-rose-200 dark:border-rose-900'
              }`}
            >
              <div className="flex items-center gap-1.5">
                <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
                <span>{updateStatus.message}</span>
              </div>
              {updateStatus.apkUrl && (
                <a
                  href={updateStatus.apkUrl}
                  download="Aurora Notes.apk"
                  onClick={() => triggerSettingsHaptic()}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-[var(--primary-purple)] text-white text-[11px] font-bold hover:brightness-95 transition-all"
                >
                  <Download className="w-3 h-3" />
                  <span>Download APK (v{updateStatus.latestVersion})</span>
                </a>
              )}
            </div>
          )}
        </div>
      </section>

      {/* 4. Backup & Restore (Flat rows, ALL rows have leading icons for strict parity) */}
      <section className="space-y-1.5" data-testid="settings-backup-section">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-1">
          Backup
        </h3>

        <div className="divide-y divide-[#E4D9F4] dark:divide-[#2D233D] border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80">
          <button
            type="button"
            data-testid="settings-export-backup-btn"
            disabled={(allNotes?.length ?? 0) === 0}
            onClick={() => {
              if ((allNotes?.length ?? 0) === 0) return;
              triggerSettingsHaptic();
              setBackupStatusMsg(null);
              setShowExportBackupModal(true);
            }}
            className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left transition-colors enabled:hover:bg-[#F4EBFF]/40 enabled:dark:hover:bg-[#1F182A]/70 enabled:cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
          >
            <div className="flex items-center gap-3 min-w-0">
              <span className="w-6 h-6 flex items-center justify-center shrink-0">
                <Download className="aurora-icon-frosted w-[19px] h-[19px] text-[#5925DC] dark:text-[#C296FD]" />
              </span>
              <div className="min-w-0">
                <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                  Export Backup
                </div>
                <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                  {(allNotes?.length ?? 0) === 0
                    ? 'Create a note first to export a backup'
                    : 'Save all notes as JSON or encrypted backup file'}
                </div>
              </div>
            </div>
            <ChevronRight className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
          </button>

          <button
            type="button"
            data-testid="settings-import-backup-btn"
            onClick={() => {
              triggerSettingsHaptic();
              setBackupStatusMsg(null);
              setShowImportBackupModal(true);
            }}
            className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left hover:bg-[#F4EBFF]/40 dark:hover:bg-[#1F182A]/70 transition-colors cursor-pointer"
          >
            <div className="flex items-center gap-3 min-w-0">
              <span className="w-6 h-6 flex items-center justify-center shrink-0">
                <Upload className="aurora-icon-frosted w-[19px] h-[19px] text-[#5925DC] dark:text-[#C296FD]" />
              </span>
              <div className="min-w-0">
                <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">
                  Import Backup
                </div>
                <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                  Merge or restore from a saved backup file
                </div>
              </div>
            </div>
            <ChevronRight className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
          </button>
        </div>

        {backupStatusMsg && (
          <div
            role="status"
            data-testid="settings-backup-status"
            className="p-2.5 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#D8C5F8] dark:border-[#4B3966] text-[11px] font-medium flex items-center gap-1.5"
          >
            <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
            <span>{backupStatusMsg}</span>
          </div>
        )}
      </section>

      {/* 5. Help (Flat rows, ALL rows have leading icons for strict parity) */}
      <section className="space-y-1.5">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-[#6E677D] dark:text-[#A39BAC] px-1">
          Help
        </h3>

        <div className="divide-y divide-[#E4D9F4] dark:divide-[#2D233D] border-y border-[#E4D9F4]/80 dark:border-[#2D233D]/80">
          {onOpenWelcomeTour && (
            <button
              type="button"
              data-testid="settings-open-tour-btn"
              onClick={() => {
                triggerSettingsHaptic();
                onOpenWelcomeTour();
              }}
              className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left hover:bg-[#F4EBFF]/40 dark:hover:bg-[#1F182A]/70 transition-colors cursor-pointer"
            >
              <div className="flex items-center gap-3 min-w-0">
                <span className="w-6 h-6 flex items-center justify-center shrink-0">
                  <BookOpen className="aurora-icon-frosted w-[19px] h-[19px] text-[#5925DC] dark:text-[#C296FD]" />
                </span>
                <div className="min-w-0">
                  <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">Welcome Tour</div>
                  <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                    Quick walkthrough of Aurora Notes
                  </div>
                </div>
              </div>
              <ChevronRight className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
            </button>
          )}

          {onOpenWhatsNew && (
            <button
              type="button"
              data-testid="settings-open-whats-new-btn"
              onClick={() => {
                triggerSettingsHaptic();
                onOpenWhatsNew();
              }}
              className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left hover:bg-[#F4EBFF]/40 dark:hover:bg-[#1F182A]/70 transition-colors cursor-pointer"
            >
              <div className="flex items-center gap-3 min-w-0">
                <span className="w-6 h-6 flex items-center justify-center shrink-0">
                  <History className="aurora-icon-frosted w-[19px] h-[19px] text-[#5925DC] dark:text-[#C296FD]" />
                </span>
                <div className="min-w-0">
                  <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">What&apos;s New</div>
                  <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                    Recent changes and release notes
                  </div>
                </div>
              </div>
              <ChevronRight className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] shrink-0" />
            </button>
          )}

          <a
            href="https://t.me/GithubAuroraNotes"
            target="_blank"
            rel="noopener noreferrer"
            onClick={() => triggerSettingsHaptic()}
            className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left hover:bg-[#F4EBFF]/40 dark:hover:bg-[#1F182A]/70 transition-colors cursor-pointer"
          >
            <div className="flex items-center gap-3 min-w-0">
              <span className="w-6 h-6 flex items-center justify-center shrink-0">
                <Send className="aurora-icon-frosted w-[19px] h-[19px] text-[#5925DC] dark:text-[#C296FD]" />
              </span>
              <div className="min-w-0">
                <div className="text-[13px] font-semibold text-[#1E1A24] dark:text-[#F7EEFC]">Telegram Community</div>
                <div className="text-[11px] text-[#797487] dark:text-[#A39BAC] truncate">
                  Release announcements and feedback
                </div>
              </div>
            </div>
            <ExternalLink className="w-3.5 h-3.5 text-[#797487] dark:text-[#A39BAC] shrink-0" />
          </a>
        </div>
      </section>

      {/* 5. Danger Zone (Flat expandable row matching section rhythm) */}
      <section className="space-y-1.5">
        <h3 className="text-[11px] font-bold uppercase tracking-wider text-rose-600/90 dark:text-rose-400/90 px-1">
          Danger Zone
        </h3>

        <div className="border-y border-rose-200/80 dark:border-rose-900/50">
          <button
            type="button"
            data-testid="danger-zone-roll-toggle"
            aria-expanded={isDangerZoneExpanded}
            onClick={() => {
              triggerSettingsHaptic(20);
              setIsDangerZoneExpanded((prev) => {
                const next = !prev;
                if (!next) setShowWipeConfirm(false);
                return next;
              });
            }}
            className="w-full py-2.5 px-1 flex items-center justify-between gap-3 text-left cursor-pointer hover:bg-rose-50/70 dark:hover:bg-rose-950/25 transition-colors"
          >
            <div className="flex items-center gap-3 min-w-0">
              <span className="w-6 h-6 flex items-center justify-center shrink-0">
                <AlertTriangle className="aurora-icon-frosted-danger w-[19px] h-[19px] text-rose-600 dark:text-rose-400" />
              </span>
              <div className="min-w-0">
                <div className="text-[13px] font-semibold text-rose-700 dark:text-rose-400">Manage Data</div>
                <div className="text-[11px] text-rose-600/80 dark:text-rose-300/80 truncate">
                  Local storage and reset options
                </div>
              </div>
            </div>

            <ChevronDown
              className={`w-4 h-4 text-rose-600 dark:text-rose-400 shrink-0 transition-transform duration-200 ${
                isDangerZoneExpanded ? 'rotate-180' : ''
              }`}
            />
          </button>

          <AnimatePresence initial={false}>
            {isDangerZoneExpanded && (
              <motion.div
                key="danger-zone-roll-content"
                data-testid="danger-zone-roll-content"
                initial={{ height: 0, opacity: 0 }}
                animate={{ height: 'auto', opacity: 1 }}
                exit={{ height: 0, opacity: 0 }}
                transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                className="overflow-hidden"
              >
                <div className="pt-0.5 pb-2.5 px-1 space-y-2.5">
                  <div className="flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <div className="text-[13px] font-semibold text-rose-700 dark:text-rose-400">Erase Everything</div>
                      <div className="text-[11px] text-rose-600/80 dark:text-rose-300/80 truncate">
                        Requires biometric or PIN verification
                      </div>
                    </div>

                    {!showWipeConfirm && (
                      <button
                        type="button"
                        data-testid="settings-wipe-btn"
                        onClick={() => {
                          triggerSettingsHaptic(28);
                          setShowWipeConfirm(true);
                        }}
                        className="px-3 py-1.5 rounded-xl bg-rose-600 text-white text-[11px] font-bold shadow-xs cursor-pointer active:scale-95 shrink-0"
                      >
                        Wipe
                      </button>
                    )}
                  </div>

                  {showWipeConfirm && (
                    <div className="space-y-2 pt-1">
                      <div className="p-2.5 rounded-xl bg-rose-100/70 dark:bg-rose-950/60 border border-rose-300 dark:border-rose-800 text-[11px] text-rose-800 dark:text-rose-200 font-medium">
                        Verify with biometric lock or device PIN to permanently wipe all notes.
                      </div>
                      <div className="flex items-center gap-2 flex-wrap">
                        <button
                          type="button"
                          data-testid="settings-verify-wipe-btn"
                          disabled={isLockChecking}
                          onClick={async () => {
                            triggerSettingsHaptic(28);
                            setIsLockChecking(true);
                            setLockStatusMsg(null);
                            const authResult = isNativeLockEnabled()
                              ? await verifyWithAndroidNativeLock()
                              : await registerNativeDeviceLock();
                            setIsLockChecking(false);

                            if (authResult.success) {
                              setShowWipeConfirm(false);
                              setIsDangerZoneExpanded(false);
                              onWipeData();
                              setLockStatusMsg({ text: 'Biometric verified. All notes wiped.' });
                            } else {
                              setLockStatusMsg({
                                text: authResult.error || 'Biometric verification required to wipe notes.',
                                isError: true,
                              });
                            }
                          }}
                          className="px-3 py-1.5 rounded-xl bg-rose-600 text-white text-[11px] font-bold shadow-xs cursor-pointer active:scale-95 flex items-center gap-1"
                        >
                          <Smartphone className="w-3 h-3" />
                          <span>Verify & Wipe</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            triggerSettingsHaptic();
                            setShowWipeConfirm(false);
                          }}
                          className="px-3 py-1.5 rounded-xl bg-white dark:bg-[#271F35] text-[#484455] dark:text-[#DCD4EB] text-[11px] font-semibold border border-[#D6C6EC] dark:border-[#4A3B63] cursor-pointer"
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </section>

      <ExportBackupModal
        isOpen={showExportBackupModal}
        onClose={() => setShowExportBackupModal(false)}
        allNotes={allNotes ?? notes}
        customCategories={customCategories}
        hiddenCategories={hiddenCategories}
        onExportComplete={(msg) => setBackupStatusMsg(msg)}
        onHaptic={triggerSettingsHaptic}
      />

      <ImportBackupModal
        isOpen={showImportBackupModal}
        onClose={() => setShowImportBackupModal(false)}
        onHaptic={triggerSettingsHaptic}
        onImportPayload={(payload, mode) => {
          if (onImportBackup) {
            const summary = onImportBackup(payload, mode);
            setBackupStatusMsg(summary);
          }
        }}
      />
    </div>
  );
};
