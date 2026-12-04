# Aurora Notes — Native Android (Jetpack Compose)

Aurora Notes is a privacy-first, local-only note-taking app built natively for Android using **Kotlin** and **Jetpack Compose**, protected by mandatory **hardware-backed AES-256-GCM cryptography** — now featuring **native Finger & Stylus Handwriting Mode** on both phones and tablets.

> ### Care, Maintenance, Cryptography & Privacy Notice
> **Aurora Notes** has been created with the help of **Gemini 4**. This app receives its deserved care and ongoing maintenance while strictly respecting the user's privacy — all handwritten ink strokes, notes, checklists, images, and categories stay 100% locally on your device with zero tracking or telemetry. Every note in the Room SQLite database and mirrored private device storage is permanently encrypted at rest using **AndroidKeyStore AES-256-GCM cryptography**.

---

## ✨ Major Update: Handwriting Mode (Phone & Tablet)

Aurora Notes now includes a dedicated **Paper-Like Handwriting Canvas** accessible right from the note editor toolbar via the **Paintbrush** toggle on both **phones and tablets**:

- **Finger & Stylus Support Everywhere**: Write naturally with your **human fingers** or a **stylus** anywhere on the canvas — no tablet or external pen hardware required (with smart automatic palm rejection whenever an active stylus is hovering or in range).
- **Pure Ink-Only Experience (Zero OCR / Zero Text Conversion)**: Switching to Handwriting Mode hides keyboard input and turns the note into a true paper sheet — what you write is preserved purely as your handwriting without converting strokes into text.
- **Instant Save on Touch Down**: Strokes render smoothly at 60+ FPS using **Catmull-Rom curve smoothing** and pressure/velocity-responsive nib widths, and persist to encrypted storage **immediately as soon as your finger or stylus touches the screen** — so lines never disappear and survive closing or reopening the app cleanly.
- **Real 3-Size Circular Area Eraser (`Small` • `Medium` • `Large`)**: Switch to the Eraser and pick from three circular area sizes to cleanly erase only the exact parts of letters or drawings inside the circle, splitting touched strokes into intact vector segments with full **Undo / Redo** support.
- **Custom Ink Palette & Paper Backgrounds**: Choose from multiple ink colors, 4 nib widths, and **Blank**, **Ruled**, or **Grid** paper styles.
- **`.png`-Only Export & Sharing**: Share or save handwritten notes directly as crisp `.png` images via the Android share sheet or native File Picker.

---

## Visual Showcase

| 📝 Note Details & Tags | 🗑️ Local Trash | ⚙️ Settings & Updates | ✨ What's New |
| :---: | :---: | :---: | :---: |
| <a href="./docs/screenshots/NoteDetails.jpg"><img src="./docs/screenshots/NoteDetails.jpg" width="195" alt="Save Note Details and Tag Management" /></a> | <a href="./docs/screenshots/Trash.jpg"><img src="./docs/screenshots/Trash.jpg" width="195" alt="Local Trash and Note Recovery" /></a> | <a href="./docs/screenshots/Settings.jpg"><img src="./docs/screenshots/Settings.jpg" width="195" alt="Settings & Appearance Theme Selector" /></a> | <a href="./docs/screenshots/WhatsNew.jpg"><img src="./docs/screenshots/WhatsNew.jpg" width="195" alt="What's New In-App Release Notes" /></a> |
| **Custom Tags & Pinning** | **Search & One-Tap Restore** | **Self-Update & Themes** | **In-App Release Notes** |

---

## Architecture & Features

1. **Mandatory AES-256-GCM Cryptography & Private Device Storage**:
   - **Hardware-Backed Encryption**: All Room SQLite database records (including text notes and vector `ink_pages` / `ink_strokes`) and mirrored device storage files (`/Android/data/com.aurora.notes/files/aurora_private_notes`) are permanently encrypted at rest using AndroidKeyStore **AES-256-GCM** authenticated encryption (`ENCv1:` envelope with 96-bit IV + 128-bit GCM auth tag).
   - **Automatic Orphaned & Temp File Cleanup**: Automatically sweeps orphaned note files, incomplete `.tmp` atomic writes, and stale shared/update cache files on app launch, resume, and every note change.
   - **Biometric / System PIN Lock**: Optional native Android hardware biometric lock (Fingerprint, Face Unlock, or Device PIN) on launch and mandatory verification before wiping app data.

2. **Jetpack Compose UI, Adaptive Layouts & Smooth Navigation**:
   - Modern declarative UI built for **Android SDK 37** and **Gradle 9.9.3**, scaling cleanly across **phones** and **tablets** (3-column portrait / 4-column landscape adaptive grids).
   - **Interactive Swipe Navigation & Stretchable Pill**: Preloaded menus let you swipe directly across **Notes → Archive → Trash → Settings** with live adjacent-page peeking, a tactile hold-to-thicken floating navigation pill, rollable view-mode switching, and continuous Masonry-to-Column morphing.
   - Dual theme support (Light, Dark & System mode) with Royal Violet (`#5925DC`) accents and exact **Last Edited Timestamps** (`MMM d, h:mm a`).

3. **Full-Screen Note Editor & Finger/Stylus Handwriting Canvas**:
   - Maximized editor window with **Auto-Save**, word-aware Undo/Redo history, live **Word & Letter Counter** (`w • l`), and **Clickable Purple Links**.
   - **Paintbrush Handwriting Canvas**: Full-screen paper canvas supporting both **human finger** and **stylus** ink, instant save on touch down, customizable pen colors/widths, Blank/Ruled/Grid paper, **3-size circular area eraser**, and **`.png` image export**.
   - **Sticky Mobile Keyboard Toolbar**: Outline/bullet formatting, 3 text sizes (Small, Medium, Large), Bold & Italic toggles, and Line-Isolated Checklists.

4. **Read-Only Archive & Trashed Note Viewers + File Picker Export**:
   - Press and hold one or multiple notes in **Notes** to archive in a single tap. Both **Archive** and **Trash** open notes in **read-only mode** so contents cannot be accidentally modified while keeping **Restore** and **Delete** one tap away.
   - Open `.md` files directly from your file manager, use the home-screen app icon **New Note** shortcut, and export text notes (`.md` / `.txt`) or handwritten notes (`.png`) via the **Android Storage Access Framework (File Picker)**.

5. **Local Trash & Instant Recovery**:
   - Soft-deleted notes move to local Trash where you can search, read in read-only mode, restore in one tap, permanently delete individually, or bulk Empty Trash with a confirmation dialog.

---

## Open Source License (GNU General Public License v3.0)

Under GitHub's terms and standard copyright law, a public repository without a license file defaults to *"All Rights Reserved"*, meaning it is not legally open source unless a license is explicitly declared.

To safeguard user freedom, prevent closed-source proprietary forks, and guarantee that Aurora Notes remains 100% free software forever, this project is licensed under the **[GNU General Public License v3.0 (GPL-3.0)](./LICENSE)**:

- **Strong Copyleft Protection**: Anyone is free to inspect, run, modify, and distribute Aurora Notes. However, any modified versions, forks, or derivative works distributed to others (including modified APKs or web distributions) **must also remain open source under the GPL-3.0** with corresponding source code made publicly available.
- **Privacy & Security Integrity**: Guarantees that no third party can strip out the offline-only, zero-telemetry, AES-256-GCM encryption architecture and turn it into a closed proprietary tracking or subscription service.
- **Explicit Patent Protection**: Protects contributors and end users through express patent grants against patent claims or patent troll litigation.
- **Anti-Tivoization**: Guarantees users the right and capability to run modified versions of the software on their own devices.

---

## Community & Discussion

Join the official **Aurora Notes Community** on Telegram to share feedback, ask questions, propose new features, and connect with other users:

👉 **[Join Aurora Notes Community Server (Telegram)](https://t.me/GithubAuroraNotes)**


