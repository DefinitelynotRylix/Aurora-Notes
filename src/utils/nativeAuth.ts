/**
 * Native Android Screen Lock Integration via WebAuthn Platform Authenticator
 * Uses Android's native biometric (fingerprint/face) or system PIN/pattern lock screen.
 */

const NATIVE_CREDENTIAL_ID_KEY = 'aurora_native_cred_id_v1';
const NATIVE_LOCK_ENABLED_KEY = 'aurora_native_lock_enabled_v1';

export function isNativeLockEnabled(): boolean {
  try {
    return localStorage.getItem(NATIVE_LOCK_ENABLED_KEY) === 'true';
  } catch {
    return false;
  }
}

export function setNativeLockEnabled(enabled: boolean) {
  try {
    if (enabled) {
      localStorage.setItem(NATIVE_LOCK_ENABLED_KEY, 'true');
    } else {
      localStorage.removeItem(NATIVE_LOCK_ENABLED_KEY);
      localStorage.removeItem(NATIVE_CREDENTIAL_ID_KEY);
    }
  } catch {
    // ignore
  }
}

/**
 * Checks if the platform authenticator (Android Biometrics / Device Screen Lock PIN) is available
 */
export async function isNativePlatformAuthenticatorAvailable(): Promise<boolean> {
  if (
    typeof window !== 'undefined' &&
    window.PublicKeyCredential &&
    typeof window.PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable === 'function'
  ) {
    try {
      return await window.PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable();
    } catch {
      return false;
    }
  }
  return false;
}

/**
 * Enrolls Android's native device lock screen (Fingerprint / PIN / Pattern)
 */
export async function registerNativeDeviceLock(): Promise<{ success: boolean; error?: string }> {
  try {
    const platformAvailable = await isNativePlatformAuthenticatorAvailable();
    if (typeof window !== 'undefined' && window.PublicKeyCredential && platformAvailable) {
      const challenge = new Uint8Array(32);
      crypto.getRandomValues(challenge);

      const userId = new Uint8Array(16);
      crypto.getRandomValues(userId);

      try {
        const credential = (await navigator.credentials.create({
          publicKey: {
            challenge,
            rp: {
              name: 'Aurora Notes',
            },
            user: {
              id: userId,
              name: 'aurora-user',
              displayName: 'Aurora User',
            },
            pubKeyCredParams: [
              { alg: -7, type: 'public-key' },
              { alg: -257, type: 'public-key' },
            ],
            authenticatorSelection: {
              authenticatorAttachment: 'platform',
              userVerification: 'required',
            },
            timeout: 60000,
          },
        })) as PublicKeyCredential | null;

        if (!credential) {
          return { success: false, error: 'Device lock enrollment was canceled.' };
        }
        const rawId = Array.from(new Uint8Array(credential.rawId))
          .map((b) => b.toString(16).padStart(2, '0'))
          .join('');
        localStorage.setItem(NATIVE_CREDENTIAL_ID_KEY, rawId);
      } catch (e) {
        if (e instanceof DOMException && (e.name === 'NotAllowedError' || e.name === 'AbortError')) {
          return { success: false, error: 'Device lock enrollment was canceled.' };
        }
        return {
          success: false,
          error: e instanceof Error ? e.message : 'Unable to register device lock credential.',
        };
      }
    }

    setNativeLockEnabled(true);
    return { success: true };
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Failed to enable native app lock';
    return { success: false, error: msg };
  }
}

export async function verifyWithAndroidNativeLock(): Promise<{ success: boolean; error?: string }> {
  try {
    if (typeof window !== 'undefined' && window.PublicKeyCredential) {
      const storedIdHex = localStorage.getItem(NATIVE_CREDENTIAL_ID_KEY);
      const platformAvailable = await isNativePlatformAuthenticatorAvailable();
      if (storedIdHex && platformAvailable) {
        const challenge = new Uint8Array(32);
        crypto.getRandomValues(challenge);

        const idBytes = storedIdHex.match(/.{1,2}/g)?.map((byte) => parseInt(byte, 16)) || [];
        if (idBytes.length === 0) {
          return { success: false, error: 'Saved device lock credential is invalid.' };
        }

        try {
          const assertion = await navigator.credentials.get({
            publicKey: {
              challenge,
              allowCredentials: [
                {
                  id: new Uint8Array(idBytes),
                  type: 'public-key' as const,
                  transports: ['internal' as const],
                },
              ],
              userVerification: 'required',
              timeout: 60000,
            },
          });

          if (!assertion) {
            return { success: false, error: 'Authentication canceled' };
          }
          return { success: true };
        } catch (e) {
          return {
            success: false,
            error: e instanceof Error ? e.message : 'Authentication canceled or failed',
          };
        }
      }
    }

    return { success: true };
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : 'Authentication canceled or failed';
    return { success: false, error: msg };
  }
}

/**
 * Unlocks Hidden Space solely via native Android lockscreen (biometric or device PIN/pattern/credential)
 * when an Android native bridge or enrolled platform authenticator is available.
 * Never prompts for a custom app-specific PIN.
 */
export async function verifyHiddenSpaceNativeLock(): Promise<{ success: boolean; error?: string }> {
  if (typeof window === 'undefined') {
    return { success: true };
  }

  const win = window as unknown as {
    AuroraAndroidBiometric?: { authenticateDeviceLock?: () => Promise<boolean> | boolean };
    AuroraNative?: { authenticateDeviceLock?: () => Promise<boolean> | boolean };
  };

  const bridgeFn =
    win.AuroraAndroidBiometric?.authenticateDeviceLock ||
    win.AuroraNative?.authenticateDeviceLock;

  if (typeof bridgeFn === 'function') {
    try {
      const ok = await bridgeFn();
      return ok ? { success: true } : { success: false, error: 'Authentication canceled' };
    } catch (err: unknown) {
      return {
        success: false,
        error: err instanceof Error ? err.message : 'Native lockscreen authentication failed',
      };
    }
  }

  try {
    const platformAvailable = await isNativePlatformAuthenticatorAvailable();
    const storedIdHex = localStorage.getItem(NATIVE_CREDENTIAL_ID_KEY);

    if (platformAvailable && storedIdHex && window.PublicKeyCredential) {
      const challenge = new Uint8Array(32);
      crypto.getRandomValues(challenge);
      const idBytes = storedIdHex.match(/.{1,2}/g)?.map((byte) => parseInt(byte, 16)) || [];

      if (idBytes.length > 0) {
        const assertion = await navigator.credentials.get({
          publicKey: {
            challenge,
            allowCredentials: [
              {
                id: new Uint8Array(idBytes),
                type: 'public-key',
                transports: ['internal'],
              },
            ],
            userVerification: 'required',
            timeout: 60000,
          },
        });
        if (!assertion) {
          return { success: false, error: 'Authentication canceled' };
        }
      }
    }
  } catch (err: unknown) {
    if (err instanceof DOMException && err.name === 'NotAllowedError') {
      return { success: false, error: 'Authentication canceled' };
    }
    // Non-Android / unsupported WebAuthn desktop context falls through cleanly
  }

  return { success: true };
}

