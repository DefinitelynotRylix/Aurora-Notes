# Aurora Notes — Native Android (Jetpack Compose)

Aurora Notes is an offline, privacy-first note-taking app built with **Kotlin** and **Jetpack Compose**, combining rich text editing, adaptive pastel card colors, and native **finger & stylus handwriting** on phones and tablets.

> **Local-First & Zero Telemetry:** Built with the help of **Gemini 4** and actively maintained with zero tracking or cloud sync. All notes, checklists, images, tags, and handwriting strokes stay 100% locally on your device, encrypted at rest with **AndroidKeyStore AES-256-GCM**.

---

## ✨ Handwriting Mode (Phone & Tablet)

Open a dedicated paper canvas from the editor's **Paintbrush** button on any phone or tablet:

- **Finger & Stylus Ink**: Write naturally with a finger or stylus (with automatic palm rejection and pure ink preservation without OCR text conversion).
- **Smooth Curves & Pinch-to-Zoom**: 60+ FPS Catmull-Rom strokes, View/Pan mode with pinch-to-zoom, and transparent floating toolbars for maximum canvas space.
- **Instant Save, Brushes & Area Eraser**: Strokes save immediately on touch down, with 5 distinct brushes (Pen, square-capped Marker, seamless Highlighter, textured graphite Pencil, and Calligraphy), a single row of 6 basic ink colors plus a custom color picker, a 3-size circular stroke-splitting eraser, full Undo/Redo, and **Blank**, **Ruled**, or **Grid** paper.
- **`.png` Export**: Share or save handwritten pages as `.png` images via the Android share sheet or File Picker.

---

## Visual Showcase

| 📝 Title & Tags | 🗑️ Local Trash | ⚙️ Settings & Updates | ✍️ Handwriting Mode |
| :---: | :---: | :---: | :---: |
| <a href="./docs/screenshots/NoteDetails.jpg"><img src="./docs/screenshots/NoteDetails.jpg" width="195" alt="Title and Tag Management" /></a> | <a href="./docs/screenshots/Trash.jpg"><img src="./docs/screenshots/Trash.jpg" width="195" alt="Local Trash and Note Recovery" /></a> | <a href="./docs/screenshots/Settings.jpg"><img src="./docs/screenshots/Settings.jpg" width="195" alt="Settings & Appearance Theme Selector" /></a> | <a href="./docs/screenshots/Handwriting.jpg"><img src="./docs/screenshots/Handwriting.jpg" width="195" alt="Handwriting Mode Paper Canvas" /></a> |

---

## 🔐 Hidden Space & Capture Protection

Keep sensitive notes in an isolated, hardware-encrypted private vault:

- **Native Pull-Down Lock Trigger**: Hide single or selected notes from the Notes menu, then pull down at the top of Notes until the circular lock emblem appears and release to unlock directly via your **native Android lockscreen** (**Biometric or System PIN/Pattern/Password** via `BiometricPrompt` with `BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL`).
- **Screenshot & Screen Recording Prevention**: Automatically enables `WindowManager.LayoutParams.FLAG_SECURE` on the lock screen, inside Hidden Space, and on any open hidden note so screenshots and screen recordings stay blocked silently.
- **Minimal, Focused Workspace**: Contains only search, frosted Grid/Column view switching, isolated tags, and frosted **Regular Note** and **Handwritten Note** creation buttons—with auto-locking on background return and no extra header labels, Lock button, Archive, Trash, or Settings inside the vault. Navigate back to return to regular Notes, or restore notes anytime before archiving or deleting them.

---

## Key Features

- **Hardware-Backed Privacy & Hidden Space**: Local Room storage and mirrored private attachments stay encrypted on-device with OS cloud backup and device transfer disabled, complemented by optional Biometric / System PIN app lock (auto-locking after returning from background), **Hidden Space**, hardened link/backup/updater validation, a collapsible **Manage Data** danger zone guarding **Erase Everything**, and automatic cleanup of orphaned or temp files.
- **Full Backup & Restore**: Export and import complete local backups (notes, tags, and handwriting ink) via Storage Access Framework as plain JSON or encrypted files using **generated-only passphrases**—save the generated passphrase `.txt` file first to unlock encrypted export, with **Merge** or **Replace all** restore modes.
- **Adaptive Jetpack Compose UI**: Material 3 interface across phones and tablets (Light, Dark, and System themes) featuring swipe navigation between **Notes → Archive → Trash → Settings**, a smooth moving glow effect across the navigation pill, frosted glass view/sort dropdowns and Hidden Space creation controls, instant Masonry/Column view switching, pinning, pastel card colors, and custom tags.
- **Sort, Quick Undo & Rich Editor**: Rollable **Sort menu** (manual order, last updated, date created, title A–Z, or card color), an **Undo snackbar** after archiving or trashing notes, auto-save, automatic scroll-while-typing above the editing toolbar and keyboard, word-aware Undo/Redo, body-only word/letter counter, clickable links, H1/H2 headings, bold/italic/underline/strikethrough, text alignment, inline highlights, bullets, auto-continuing numbered lists, checklists, and inline images in a horizontally scrollable single-row toolbar.
- **Archive, Trash & Export**: Read-only Archive and Trash viewers with automatic unused-tag cleanup, one-tap restore or permanent delete, `.md` file opening, and `.md`, `.txt`, and color-matched `.png` exports.

---

## Verify Releases (SHA-256 & GPG)

Every release publishes `SHA256SUMS.txt` alongside `Aurora Notes.apk`, and signed releases also attach detached GPG signatures (`Aurora Notes.apk.asc` and `SHA256SUMS.txt.asc`).

- **Public Key:** [`aurora-notes-public.asc`](./aurora-notes-public.asc)
- **Fingerprint:** `19D8095A5E3AA22D744B304028018FE6E601DC3D`

```bash
gpg --import aurora-notes-public.asc
sha256sum -c SHA256SUMS.txt
gpg --verify "Aurora Notes.apk.asc" "Aurora Notes.apk"
```

## Open Source License

Licensed under the **[GNU General Public License v3.0 (GPL-3.0)](./LICENSE)** — free, open-source software requiring modified forks and distributions to remain open source under GPL-3.0 with the same local-first privacy guarantees.

## Community

👉 **[Join Aurora Notes Community Server (Telegram)](https://t.me/GithubAuroraNotes)**
