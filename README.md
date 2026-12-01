# AeroNotes

AI-powered Android tablet notes app built with Kotlin & Jetpack Compose for aerospace engineering students.

## Features
- **Stylus-First Canvas**: Low-latency quadratic Bézier ink, highlighter, stroke eraser (plus hardware stylus eraser support), undo/redo, 2-finger pinch-zoom & pan, and **Stylus Only / Palm Rejection** toggle.
- **Circle-to-AI Math & Matrix Solver**: Circle any handwritten matrix multiplication, equation, or imported PDF problem with the **AI Circle** tool and get step-by-step solutions powered by Google Gemini Vision (`gemini-2.5-flash` / `gemini-2.5-pro`).
- **Study Modes**: *Solve Step-by-Step*, *Check My Work*, *Hint Only*, and *Explain Concept*, plus inline follow-up questions and one-tap **Insert** to pin draggable AI cards onto your page.
- **Offline LaTeX Renderer**: Native Compose renderer for matrices (`bmatrix`, `pmatrix`, `vmatrix`), fractions, roots, subscripts/superscripts, vector accents, and Greek symbols.
- **PDF Import & Course Folders**: Organize notebooks by aerospace subject and import problem sheets/slides for annotation.
- **GitHub OTA In-App Updater**: Automatically checks `T3o46/AeroNotes` GitHub Releases and downloads/installs `.apk` updates directly on your tablet.

## Setup on Tablet
1. Open **AeroNotes** and tap **Setup Gemini API Key** (or **Settings**).
2. Paste your free Google AI Studio key (`aistudio.google.com/apikey`) and tap **Test Connection**.
3. Open **Matrix & Linear Algebra Practice**, tap **AI Circle**, and circle the matrix multiplication.

## Publishing New OTA Releases
Use `publish-release.ps1` (requires JDK 21 and `gh` CLI) to build and publish a new GitHub Release with the APK attached:
```powershell
.\publish-release.ps1 -Version "1.0.1" -Notes "Bug fixes and improvements"
```
