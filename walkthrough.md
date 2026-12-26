# Security Summary

- **Reviewed Files:** 21 files across the Web preview and Android app (`index.html`, `package.json`, `src/utils/linkUtils.ts`, `src/utils/backup.ts`, `src/utils/nativeAuth.ts`, `src/utils/editorRules.ts`, `src/components/NoteEditorModal.tsx`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/file_paths.xml`, `app/src/main/java/com/aurora/notes/util/LinkHelper.kt`, `PrivateStorageManager.kt`, `NoteShareHelper.kt`, `AppUpdateManager.kt`, `BackupManager.kt`, `ReminderReceiver.kt`, `ReminderScheduler.kt`, `app/src/main/java/com/aurora/notes/viewmodel/NotesViewModel.kt`, `app/src/main/java/com/aurora/notes/MainActivity.kt`, and `NoteShowcaseWidgetProvider.kt`).
- **Issues Resolved:** 10 concrete hardening fixes across Web and Android, preserving all existing app behavior, desktop preview usability, and key-migration warnings.

### Issues Resolved

| Area | Improvement | Platform |
| --- | --- | --- |
| Device backups & file sharing | Disabled OS cloud backup and device-to-device data extraction for private notes, preferences, databases, and external files; removed unused shared-file path declarations. | Android |
| Safe links | Blocked unsafe URL schemes (`javascript:`, `data:`, `file:`, and control-character obfuscation) and required valid `http://` or `https://` URLs with a non-empty host. | Web & Android |
| Private storage & file paths | Prevented unencrypted fallback writes when encryption fails; restricted decrypted image loads and shared PNG/Markdown exports strictly to their intended directories. | Android |
| App updater downloads | Enforced strict `owner/repo` slug validation, allowlisted GitHub HTTPS download hosts on both the initial request and every redirect hop, and added a 150 MB streaming download limit. | Android |
| Device lock verification | Changed platform biometric/passkey registration and unlock checks to fail closed on cancelled prompts or errors instead of treating failures as success, while keeping non-WebAuthn desktop preview usable. | Web |
| Backup decryption limits | Bounded password-derivation iterations to `10,000–2,000,000` and validated minimum salt, IV, and ciphertext lengths before decrypting backups. | Web & Android |
| Auto-lock after backgrounding | Added automatic re-locking when returning from the background (Hidden Space locks after 5 seconds away; App Lock re-locks after 30 seconds away when enabled). | Android |
| Screenshot & recording protection | Moved the screen-capture protection effect outside the unlocked UI branch so screenshots and screen recordings are blocked on the lock screen as well as in Hidden Space and open hidden notes. | Android |
| HTML parsing & referrer privacy | Routed temporary HTML parsing in the note editor through `sanitizeNoteHtml` and added a `no-referrer` policy to prevent leaking page URLs when opening external links. | Web |

### Safeguards Verified

| Check | Result |
| --- | --- |
| Dependency security scan (`bun audit`) | 0 vulnerabilities found across 89 checked packages. |
| Widget & reminder privacy | Home-screen widgets and reminders exclude deleted, archived, and hidden notes. |
| Note HTML sanitization | Active markup sanitization strips `<script>`, inline event handlers, and unsafe link targets across editor load/import flows. |
| Update key-mismatch notice | Existing signature-mismatch warning in Settings remains intact so users are alerted before installing an update signed with a different key. |
| Build, types, and unit tests | Web build (`vite build`), TypeScript check (`tsc --noEmit`), and all 94 unit tests pass. |
| Android syntax & manifest checks | All 4 modified/added XML files parse cleanly and all 7 modified Kotlin files pass delimiter-balance verification. |

## PoC Verification

1. **Unsafe link blocking (Web & Android)**
   - *Scenario:* Pass obfuscated and dangerous URLs (`javascript:alert(1)`, `JAVA\tSCRIPT:alert(1)`, `data:text/html,<script>alert(1)</script>`, `file:///etc/passwd`, `http://`) into `normalizeBrowserUrl` and `parseTextWithLinks`.
   - *Verified output:* Every unsafe or malformed input returned `""`, while `https://example.com/notes` and `example.com/docs` normalized to valid `https://` links. In `parseTextWithLinks("See javascript:alert(1) and https://aurora.example/ok")`, only `https://aurora.example/ok` was emitted as a clickable link; `javascript:alert(1)` remained plain text.

2. **Backup header bounds & DoS protection (Web & Android)**
   - *Scenario:* Submit encrypted backup envelopes with extreme, low, negative, or non-finite PBKDF2 iteration counts (`999999999`, `1000`, `-5`, `NaN`) and truncated salt/IV bytes.
   - *Verified output:* Both `parseBackupEnvelope` and `decryptBackupEnvelope` rejected all out-of-bounds iteration counts and short salt/IV inputs immediately without invoking key derivation.

3. **Note HTML sanitization (Web)**
   - *Scenario:* Parse `<p onclick="alert(1)">Hello</p><script>alert(2)</script><a href="javascript:alert(3)">Bad</a>` through `sanitizeNoteHtml`.
   - *Verified output:* `<p>Hello</p><a>Bad</a>` — `<script>`, `onclick`, and the `javascript:` `href` were all removed.

4. **Fail-closed lock verification (Web)**
   - *Scenario:* Platform authenticator prompt returns `null` or throws an error during registration or unlock on a device that supports platform authentication.
   - *Verified behavior:* `registerNativeDeviceLock` and `verifyWithAndroidNativeLock` now return `{ success: false }` instead of proceeding as unlocked. Desktop preview without a platform authenticator remains usable.

5. **Android backup, file-path, updater, and screen-capture checks (Android)**
   - *Backup exclusion:* `AndroidManifest.xml` sets `android:allowBackup="false"` and references `@xml/backup_rules`; both `backup_rules.xml` and `data_extraction_rules.xml` exclude `sharedpref`, `database`, `file`, and `external`.
   - *Path restriction:* `file_paths.xml` exposes only `shared_notes/` and `apk_updates/` cache directories; `PrivateStorageManager.kt` verifies canonical paths stay inside the private images directory and aborts writes when encryption fails; `NoteShareHelper.kt` strips `..` sequences and verifies canonical output paths before writing PNG/Markdown shares.
   - *Updater protection:* `AppUpdateManager.kt` validates `owner/repo` slugs, checks every download URL and redirect hop against allowlisted GitHub HTTPS hosts, and enforces a 150 MB streaming cap.
   - *Lock-screen capture protection:* `MainActivity.kt` now evaluates `FLAG_SECURE` before the `if (isAppLocked)` branch so the lock screen, Hidden Space, and open hidden notes are all protected from screenshots and screen recordings.
