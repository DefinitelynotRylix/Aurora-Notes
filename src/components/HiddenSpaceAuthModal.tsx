import React, { useEffect, useState } from 'react';
import { Lock, Fingerprint, ShieldCheck, X, KeyRound } from 'lucide-react';
import {
  ENC_STORAGE_PREFIX,
  HIDDEN_SPACE_PIN_STORAGE_KEY,
  decryptStoragePayload,
  encryptStoragePayload,
  generateHiddenPinSalt,
  hashHiddenSpacePin,
  isValidHiddenSpacePin,
  verifyHiddenSpacePin,
} from '../utils/editorRules';
import { isNativeLockEnabled, verifyWithAndroidNativeLock } from '../utils/nativeAuth';

interface StoredHiddenPinRecord {
  salt: string;
  hash: string;
}

interface HiddenSpaceAuthModalProps {
  isOpen: boolean;
  onClose: () => void;
  onUnlocked: () => void;
}

function readStoredPinRecord(): StoredHiddenPinRecord | null {
  try {
    const raw = localStorage.getItem(HIDDEN_SPACE_PIN_STORAGE_KEY);
    if (!raw) return null;
    const plain = raw.startsWith(ENC_STORAGE_PREFIX) ? decryptStoragePayload(raw) : raw;
    const parsed = JSON.parse(plain) as Partial<StoredHiddenPinRecord>;
    if (typeof parsed.salt === 'string' && typeof parsed.hash === 'string' && parsed.hash.length === 64) {
      return { salt: parsed.salt, hash: parsed.hash };
    }
  } catch {
    // ignore corrupt pin record
  }
  return null;
}

function saveStoredPinRecord(record: StoredHiddenPinRecord): void {
  const serialized = JSON.stringify(record);
  localStorage.setItem(HIDDEN_SPACE_PIN_STORAGE_KEY, encryptStoragePayload(serialized));
}

export const HiddenSpaceAuthModal: React.FC<HiddenSpaceAuthModalProps> = ({
  isOpen,
  onClose,
  onUnlocked,
}) => {
  const [hasExistingPin, setHasExistingPin] = useState(false);
  const [pinInput, setPinInput] = useState('');
  const [confirmPinInput, setConfirmPinInput] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [isBiometricBusy, setIsBiometricBusy] = useState(false);
  const [supportsNativeBiometric, setSupportsNativeBiometric] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    setPinInput('');
    setConfirmPinInput('');
    setErrorMsg(null);
    setHasExistingPin(readStoredPinRecord() !== null);
    const hasAndroidBridge =
      typeof window !== 'undefined' &&
      (Boolean((window as unknown as { AuroraNative?: unknown }).AuroraNative) ||
        isNativeLockEnabled());
    setSupportsNativeBiometric(hasAndroidBridge);
  }, [isOpen]);

  if (!isOpen) return null;

  const handleBiometricUnlock = async () => {
    setErrorMsg(null);
    setIsBiometricBusy(true);
    try {
      const result = await verifyWithAndroidNativeLock();
      if (result.success) {
        onUnlocked();
        return;
      }
      setErrorMsg(result.error || 'Biometric authentication did not succeed. Use your PIN.');
    } catch {
      setErrorMsg('Biometric authentication unavailable. Enter your PIN.');
    } finally {
      setIsBiometricBusy(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);

    const cleanedPin = pinInput.trim();
    if (!isValidHiddenSpacePin(cleanedPin)) {
      setErrorMsg('Enter a 4 to 6 digit numeric PIN.');
      return;
    }

    if (!hasExistingPin) {
      const cleanedConfirm = confirmPinInput.trim();
      if (cleanedPin !== cleanedConfirm) {
        setErrorMsg('PINs do not match.');
        return;
      }
      const salt = generateHiddenPinSalt();
      const hash = hashHiddenSpacePin(cleanedPin, salt);
      saveStoredPinRecord({ salt, hash });
      onUnlocked();
      return;
    }

    const record = readStoredPinRecord();
    if (!record) {
      setHasExistingPin(false);
      setErrorMsg('No PIN configured yet. Please set a new PIN.');
      return;
    }

    if (verifyHiddenSpacePin(cleanedPin, record)) {
      onUnlocked();
    } else {
      setErrorMsg('Incorrect PIN. Please try again.');
      setPinInput('');
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={hasExistingPin ? 'Unlock Hidden Space' : 'Set Hidden Space PIN'}
      data-testid="hidden-space-auth-modal"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/65 backdrop-blur-sm animate-fade-in"
      onClick={onClose}
    >
      <div
        className="w-full max-w-sm rounded-3xl bg-white/95 dark:bg-[#1B1524]/95 border border-[#EADBFC] dark:border-[#322742] shadow-2xl p-6 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-2xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] flex items-center justify-center border border-[#EADBFC] dark:border-[#322742] shrink-0">
              <Lock className="w-5 h-5" />
            </div>
            <div>
              <h2 className="font-bold text-base text-[#1E1A24] dark:text-[#F7EEFC]">
                {hasExistingPin ? 'Unlock Hidden Space' : 'Create Hidden Space PIN'}
              </h2>
              <p className="text-[11px] text-[#797487] dark:text-[#A39BAC]">
                {hasExistingPin
                  ? 'Authenticate with PIN or biometrics'
                  : 'Set a 4–6 digit PIN for your private second space'}
              </p>
            </div>
          </div>
          <button
            type="button"
            data-testid="hidden-auth-cancel-btn"
            aria-label="Cancel unlock"
            onClick={onClose}
            className="p-1.5 rounded-xl text-[#797487] hover:text-[#1E1A24] dark:text-[#A39BAC] dark:hover:text-white cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3">
          <div>
            <label
              htmlFor="hidden-auth-pin-input"
              className="block text-[10.5px] font-bold tracking-wider uppercase text-[#797487] dark:text-[#A39BAC] mb-1.5"
            >
              {hasExistingPin ? 'Hidden Space PIN' : 'New PIN (4–6 digits)'}
            </label>
            <div className="relative">
              <KeyRound className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                id="hidden-auth-pin-input"
                data-testid="hidden-auth-pin-input"
                type="password"
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength={6}
                autoFocus
                autoComplete="off"
                placeholder="••••"
                value={pinInput}
                onChange={(e) => setPinInput(e.target.value.replace(/\D/g, '').slice(0, 6))}
                className="w-full pl-9 pr-3 py-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-sm tracking-[0.3em] font-bold text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:border-[#5925DC] dark:focus:border-[#9D5AF5]"
              />
            </div>
          </div>

          {!hasExistingPin && (
            <div>
              <label
                htmlFor="hidden-auth-confirm-input"
                className="block text-[10.5px] font-bold tracking-wider uppercase text-[#797487] dark:text-[#A39BAC] mb-1.5"
              >
                Confirm PIN
              </label>
              <div className="relative">
                <ShieldCheck className="w-4 h-4 text-[#797487] dark:text-[#A39BAC] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
                <input
                  id="hidden-auth-confirm-input"
                  data-testid="hidden-auth-confirm-input"
                  type="password"
                  inputMode="numeric"
                  pattern="[0-9]*"
                  maxLength={6}
                  autoComplete="off"
                  placeholder="••••"
                  value={confirmPinInput}
                  onChange={(e) =>
                    setConfirmPinInput(e.target.value.replace(/\D/g, '').slice(0, 6))
                  }
                  className="w-full pl-9 pr-3 py-2.5 rounded-xl bg-[#FAF8FB] dark:bg-[#120E17] border border-[#EADBFC] dark:border-[#322742] text-sm tracking-[0.3em] font-bold text-[#1E1A24] dark:text-[#F7EEFC] focus:outline-none focus:border-[#5925DC] dark:focus:border-[#9D5AF5]"
                />
              </div>
            </div>
          )}

          {errorMsg && (
            <div
              data-testid="hidden-auth-error"
              className="px-3 py-2 rounded-xl bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900/60 text-rose-700 dark:text-rose-300 text-xs font-semibold"
            >
              {errorMsg}
            </div>
          )}

          <div className="flex flex-col gap-2 pt-1">
            <button
              type="submit"
              data-testid="hidden-auth-submit-btn"
              className="w-full py-2.5 rounded-xl bg-gradient-to-r from-[#5925DC] to-[#9B51E0] dark:from-[#9D5AF5] dark:to-[#C296FD] text-white font-bold text-xs shadow-md active:scale-95 transition-all cursor-pointer"
            >
              {hasExistingPin ? 'Unlock Hidden Space' : 'Save PIN & Unlock'}
            </button>

            {supportsNativeBiometric && (
              <button
                type="button"
                data-testid="hidden-auth-biometric-btn"
                disabled={isBiometricBusy}
                onClick={handleBiometricUnlock}
                className="w-full py-2.5 rounded-xl bg-[#F4EBFF] dark:bg-[#2B1E3E] text-[#5925DC] dark:text-[#C296FD] border border-[#EADBFC] dark:border-[#322742] font-bold text-xs flex items-center justify-center gap-2 active:scale-95 transition-all cursor-pointer"
              >
                <Fingerprint className="w-4 h-4" />
                <span>{isBiometricBusy ? 'Verifying...' : 'Unlock with Biometrics'}</span>
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
};
