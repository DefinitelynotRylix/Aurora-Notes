import {
  BACKUP_FORMAT,
  BACKUP_KDF_ITERATIONS,
  BACKUP_VERSION,
  BackupEncryptedEnvelope,
  BackupNoteLike,
  BackupPayload,
  BackupPlainEnvelope,
  validateBackupPayload,
} from './editorRules';

function bytesToBase64(bytes: Uint8Array): string {
  if (typeof Buffer !== 'undefined') {
    return Buffer.from(bytes).toString('base64');
  }
  let binary = '';
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const slice = bytes.subarray(i, i + chunkSize);
    binary += String.fromCharCode(...slice);
  }
  return btoa(binary);
}

function base64ToBytes(base64: string): Uint8Array {
  if (typeof Buffer !== 'undefined') {
    return new Uint8Array(Buffer.from(base64, 'base64'));
  }
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function toArrayBuffer(bytes: Uint8Array): ArrayBuffer {
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  return copy.buffer;
}

async function deriveAesGcmKey(
  passphrase: string,
  salt: Uint8Array,
  iterations: number
): Promise<CryptoKey> {
  const subtle = globalThis.crypto?.subtle;
  if (!subtle) {
    throw new Error('Secure cryptography is unavailable in this environment.');
  }
  const encoder = new TextEncoder();
  const baseKey = await subtle.importKey(
    'raw',
    encoder.encode(passphrase),
    { name: 'PBKDF2' },
    false,
    ['deriveKey']
  );
  return subtle.deriveKey(
    {
      name: 'PBKDF2',
      salt: toArrayBuffer(salt),
      iterations,
      hash: 'SHA-256',
    },
    baseKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt', 'decrypt']
  );
}

export interface CreateBackupOptions {
  requireGeneratedPassphrase?: boolean;
  exportedPassphrase?: string | null;
  requireNonEmptyNotes?: boolean;
}

export async function createBackupFileContent<TNote extends BackupNoteLike>(
  payload: BackupPayload<TNote>,
  passphrase?: string,
  exportedAt: number = Date.now(),
  options?: CreateBackupOptions
): Promise<{ content: string; encrypted: boolean }> {
  if (options?.requireNonEmptyNotes && (!Array.isArray(payload.notes) || payload.notes.length === 0)) {
    throw new Error('No notes available to export.');
  }

  const cleanPassphrase = (passphrase || '').trim();
  if (!cleanPassphrase) {
    const plainEnvelope: BackupPlainEnvelope<TNote> = {
      format: BACKUP_FORMAT,
      version: BACKUP_VERSION,
      encrypted: false,
      exportedAt,
      data: payload,
    };
    return {
      content: JSON.stringify(plainEnvelope, null, 2),
      encrypted: false,
    };
  }

  if (options?.requireGeneratedPassphrase) {
    if (!isGeneratedBackupPassphrase(cleanPassphrase)) {
      throw new Error('Only generated passphrases can be used to encrypt backups.');
    }
    if (!canExportEncryptedBackup(true, cleanPassphrase, options.exportedPassphrase ?? null)) {
      throw new Error('Save the generated passphrase file before exporting an encrypted backup.');
    }
  }

  const subtle = globalThis.crypto?.subtle;
  if (!subtle) {
    throw new Error('Secure encryption is unavailable in this browser.');
  }

  const salt = new Uint8Array(16);
  const iv = new Uint8Array(12);
  globalThis.crypto.getRandomValues(salt);
  globalThis.crypto.getRandomValues(iv);

  const key = await deriveAesGcmKey(cleanPassphrase, salt, BACKUP_KDF_ITERATIONS);
  const plaintext = new TextEncoder().encode(JSON.stringify(payload));
  const ciphertextBuffer = await subtle.encrypt(
    { name: 'AES-GCM', iv: toArrayBuffer(iv) },
    key,
    plaintext
  );

  const encryptedEnvelope: BackupEncryptedEnvelope = {
    format: BACKUP_FORMAT,
    version: BACKUP_VERSION,
    encrypted: true,
    exportedAt,
    kdf: {
      name: 'PBKDF2',
      hash: 'SHA-256',
      iterations: BACKUP_KDF_ITERATIONS,
      saltBase64: bytesToBase64(salt),
    },
    cipher: {
      name: 'AES-GCM',
      ivBase64: bytesToBase64(iv),
    },
    ciphertextBase64: bytesToBase64(new Uint8Array(ciphertextBuffer)),
  };

  return {
    content: JSON.stringify(encryptedEnvelope, null, 2),
    encrypted: true,
  };
}

export async function decryptBackupEnvelope<TNote extends BackupNoteLike>(
  envelope: BackupEncryptedEnvelope,
  passphrase: string
): Promise<{ ok: boolean; payload?: BackupPayload<TNote>; error?: string }> {
  const cleanPassphrase = (passphrase || '').trim();
  if (!cleanPassphrase) {
    return { ok: false, error: 'Enter the passphrase to unlock this backup.' };
  }

  const subtle = globalThis.crypto?.subtle;
  if (!subtle) {
    return { ok: false, error: 'Secure decryption is unavailable in this browser.' };
  }

  try {
    const iterations = Math.floor(envelope.kdf.iterations);
    if (!Number.isFinite(iterations) || iterations < 10_000 || iterations > 2_000_000) {
      return { ok: false, error: 'Backup encryption parameters are out of supported bounds.' };
    }
    const salt = base64ToBytes(envelope.kdf.saltBase64);
    const iv = base64ToBytes(envelope.cipher.ivBase64);
    const ciphertext = base64ToBytes(envelope.ciphertextBase64);
    if (salt.byteLength < 16 || iv.byteLength !== 12 || ciphertext.byteLength < 16) {
      return { ok: false, error: 'Encrypted backup header is incomplete or corrupted.' };
    }

    const key = await deriveAesGcmKey(cleanPassphrase, salt, iterations);
    const plaintextBuffer = await subtle.decrypt(
      { name: 'AES-GCM', iv: toArrayBuffer(iv) },
      key,
      toArrayBuffer(ciphertext)
    );
    const jsonText = new TextDecoder().decode(plaintextBuffer);
    const parsed = JSON.parse(jsonText) as unknown;
    const validated = validateBackupPayload<TNote>(parsed);
    if (!validated.ok || !validated.payload) {
      return { ok: false, error: validated.error || 'Decrypted backup data is invalid.' };
    }
    return { ok: true, payload: validated.payload };
  } catch {
    return { ok: false, error: 'Incorrect passphrase or damaged backup file.' };
  }
}

export function triggerBackupDownload(content: string, filename: string): void {
  const blob = new Blob([content], { type: 'application/json;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

const BACKUP_PASSPHRASE_WORDS: readonly string[] = [
  'amber', 'anchor', 'apple', 'apricot', 'arch', 'arrow', 'aspen', 'atlas',
  'aurora', 'badge', 'bamboo', 'beacon', 'berry', 'birch', 'bloom', 'breeze',
  'bridge', 'brook', 'canyon', 'canvas', 'cedar', 'charm', 'cherry', 'citrus',
  'cliff', 'cloud', 'clover', 'cobalt', 'comet', 'copper', 'coral', 'cotton',
  'creek', 'crest', 'crisp', 'crown', 'crystal', 'daisy', 'dawn', 'delta',
  'drift', 'dune', 'echo', 'elm', 'ember', 'fable', 'falcon', 'fern',
  'field', 'finch', 'flame', 'flint', 'flora', 'forest', 'frost', 'garden',
  'garnet', 'glade', 'glow', 'grain', 'grape', 'grove', 'harbor', 'harvest',
  'haven', 'hazel', 'hearth', 'heather', 'hill', 'honey', 'horizon', 'indigo',
  'inlet', 'iris', 'island', 'ivory', 'jade', 'jasmine', 'jasper', 'juniper',
  'kelp', 'kite', 'lagoon', 'lake', 'lantern', 'larch', 'larks', 'laurel',
  'leaf', 'lemon', 'lilac', 'linen', 'lotus', 'lunar', 'maple', 'marble',
  'marsh', 'meadow', 'melon', 'mesa', 'mint', 'mist', 'moon', 'moss',
  'nectar', 'nest', 'north', 'oak', 'oasis', 'ocean', 'olive', 'onyx',
  'opal', 'orbit', 'orchid', 'oriole', 'otter', 'owl', 'palm', 'path',
  'pebble', 'peony', 'petal', 'pine', 'planet', 'plover', 'plum', 'pond',
  'poplar', 'poppy', 'prism', 'pulse', 'quartz', 'quill', 'rain', 'raven',
  'reed', 'reef', 'ridge', 'ripple', 'river', 'robin', 'rose', 'rowan',
  'ruby', 'saffron', 'sage', 'sand', 'satin', 'shell', 'shore', 'silk',
  'silver', 'sky', 'slate', 'snow', 'solar', 'song', 'spark', 'sparrow',
  'spice', 'spire', 'spring', 'spruce', 'star', 'stone', 'storm', 'stream',
  'summit', 'sun', 'swift', 'teal', 'thistle', 'thyme', 'tide', 'timber',
  'topaz', 'trail', 'tulip', 'umber', 'vale', 'valley', 'velvet', 'verge',
  'violet', 'wave', 'willow', 'wind', 'wisp', 'wren', 'yarrow', 'zenith',
];

function drawUnbiasedInt(maxExclusive: number, nextUint32: () => number): number {
  const limit = Math.floor(0x100000000 / maxExclusive) * maxExclusive;
  let value = nextUint32();
  while (value >= limit) {
    value = nextUint32();
  }
  return value % maxExclusive;
}

export function generateRecommendedPassphrase(
  wordCount: number = 4,
  nextUint32?: () => number
): string {
  const safeWordCount = Math.max(3, Math.min(6, Math.floor(wordCount)));
  const getRandom =
    nextUint32 ||
    (() => {
      const cryptoObj = globalThis.crypto;
      if (!cryptoObj?.getRandomValues) {
        throw new Error('Secure random generator is unavailable in this environment.');
      }
      const buf = new Uint32Array(1);
      cryptoObj.getRandomValues(buf);
      return buf[0];
    });

  const picked = new Set<string>();
  const words: string[] = [];
  while (words.length < safeWordCount) {
    const idx = drawUnbiasedInt(BACKUP_PASSPHRASE_WORDS.length, getRandom);
    const word = BACKUP_PASSPHRASE_WORDS[idx];
    if (!picked.has(word) || picked.size >= BACKUP_PASSPHRASE_WORDS.length) {
      picked.add(word);
      words.push(word);
    }
  }
  const suffix = String(100 + drawUnbiasedInt(900, getRandom));
  return `${words.join('-')}-${suffix}`;
}

const BACKUP_PASSPHRASE_WORD_SET: ReadonlySet<string> = new Set(BACKUP_PASSPHRASE_WORDS);

export function isGeneratedBackupPassphrase(value: string): boolean {
  const clean = (value || '').trim();
  if (!/^[a-z]+(?:-[a-z]+){2,5}-\d{3}$/.test(clean)) return false;
  const parts = clean.split('-');
  const words = parts.slice(0, -1);
  if (words.length < 3 || words.length > 6) return false;
  const unique = new Set<string>();
  for (const w of words) {
    if (!BACKUP_PASSPHRASE_WORD_SET.has(w)) return false;
    if (unique.has(w)) return false;
    unique.add(w);
  }
  const num = Number(parts[parts.length - 1]);
  return Number.isInteger(num) && num >= 100 && num <= 999;
}

export function canExportEncryptedBackup(
  encrypted: boolean,
  generatedPassphrase: string,
  exportedPassphrase: string | null
): boolean {
  if (!encrypted) return true;
  const cleanCurrent = (generatedPassphrase || '').trim();
  const cleanExported = (exportedPassphrase || '').trim();
  if (!cleanCurrent || !cleanExported) return false;
  if (!isGeneratedBackupPassphrase(cleanCurrent)) return false;
  return cleanCurrent === cleanExported;
}

export function buildPassphraseFilename(date: Date = new Date()): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `aurora-notes-passphrase-${y}-${m}-${d}.txt`;
}

export function formatPassphraseExportContent(
  passphrase: string,
  backupFilename: string,
  date: Date = new Date()
): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  const stamp = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
  return [
    'Aurora Notes Backup Passphrase',
    `Created: ${stamp}`,
    `Backup file: ${backupFilename}`,
    '',
    'Passphrase:',
    passphrase.trim(),
    '',
    'Keep this file somewhere safe and separate from your encrypted backup.',
    'Without this passphrase, the backup cannot be unlocked or recovered.',
    '',
  ].join('\n');
}

export function triggerTextDownload(content: string, filename: string): void {
  const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}


