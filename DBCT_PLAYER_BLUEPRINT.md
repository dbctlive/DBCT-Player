# DBCT Player v4.0 AI (Gaming & AI Upscaling Edition) — Complete Workflow Blueprint

## 1. Project Overview
- **Brand:** DBCT (`DBCT Live` / `DBCT Tahir`)
- **Version:** `v4.0 AI // PRO GAMING EDITION`
- **Project Folder:** `D:\DBCT_Player\`
- **Zero External VLC Requirement (Portable `.exe` Ready):** Powered by bundled `libmpv-2.dll` (`D:\DBCT_Player\lib\libmpv-2.dll` + `python-mpv`) and real-time GLSL AI shaders (`D:\DBCT_Player\shaders\`), so users on GitHub or `.exe` builds never need VLC pre-installed.
- **Smart PC Hardware Tier Scanner (`detect_hardware_tier()`):** Automatically queries GPU (`detect_system_gpu()`), RAM (`detect_ram_gb()`), and CPU threads (`os.cpu_count()`), assigning `ULTRA-AI` (RTX / High-end), `FAST-AI` (GTX / Mid-range), or `ECO-HW` (Integrated / Low-end safe, AI default OFF) so it runs smoothly without crashing on any PC.
- **Purpose:** Pro Gaming HUD + MX Player-inspired desktop video player with real-time AI Video Upscaling (`ON/OFF` toggle, `FSRCNNX` + `Anime4K` CNN shaders) + `NeonAuroraBackdrop` flowing Gemini Live neon colors + Single Wide Left-Side 4-Mode Custom Equalizer + Vector HUD Icons + `OpenCV` async threaded seekbar frame previews + Right-Click Menu + MX Gestures + Floating PiP Windows (Local & YouTube) + Built-in 60–144 FPS YouTube + DBCT Ad-Shield + Best Quality Downloader + Strict Zero-Background-Process Exit.

---

## 2. Core Features & Workflow

### A. Pro Gaming HUD, Gemini Aurora Backdrop & Vector Icons
- **Neon Aurora Backdrop (`NeonAuroraBackdrop`):** Vivid Gemini Live flowing glows (`Electric Blue`, `Gemini Violet`, `Cyan`, `Theme Accent`) and silk waves visible behind translucent dark-glass HUD panels (`rgba(8, 12, 22, 125)`) and the Media Queue (`rgba(5, 8, 16, 95)`). Automatically pauses in Fullscreen and YouTube mode for zero lag.
- **Top HUD Bar:** `LIBRARY`, `PLAYER`, `GRAPHICS ENGINE`, `YOUTUBE + DL`, `⚡ AI: ON/OFF`, `🎨 SKIN`, `❓ HELP` + compact hardware telemetry pill (`4K • RTX 3060 Ti • <RAM>GB • <TIER> • AI:<ON/OFF>`) so there is zero right-edge overflow, plus properly escaped `GAME MEDIA && QUEUE` sidebar label.
- **Help & Command Center (`HelpCenterDialog` / `❓ HELP` / `F1` / Right-Click Menu):** Built-in dark-neon guide covering all Keyboard Shortcuts, MX Mouse Gestures, AI Upscaling Tiers (`ULTRA-AI` / `FAST-AI` / `ECO-HW`), Before/After Split Compare (`C`), Floating Mini Player (`P` + 4-border/corner resize), Equalizer Modes, and YouTube Ad-Shield + Downloader.
- **Real-Time AI Video Upscaling (`apply_ai_upscaling` / `A` Shortcut / Top Bar / Sidebar / Right-Click Menu):** Toggleable ON/OFF in 1 click (0% extra GPU load when OFF). Combines halo-free AMD FidelityFX CAS (`sqrt` weighting + `mnRGB2..mxRGB2` clamp) **`DBCT_AI_Enhance.glsl` / `DBCT_AI_Enhance_Ultra.glsl`** (Contrast Adaptive Sharpening + Micro-HDR detail pop with zero edge-speckle artifacts) + **`Anime4K_Restore_CNN_M.glsl`** (compression restoration) + **`FSRCNNX` (`8x`/`16x`) & `Anime4K` (`M`/`L`)** upscalers, plus **`◫ Before / After Split Compare` (`C` key / `Split` button)** using `DBCT_AI_Enhance_Split.glsl` (Left = Raw Original, Right = AI Enhanced). Includes `Rescan` button in `GRAPHICS ENGINE`; settings persisted in `theme.json`.
- **Crisp Vector HUD Buttons (`HudIconButton` & `HexPlayButton`):** Zero Windows emojis — every transport and tool icon is drawn with razor-sharp anti-aliased `QPainter` vector paths inside beveled dark-glass pills, with a **3 – 1 – 3 symmetrical TransportDock** (`|◀◀`, `↺10`, `■` | **Double-Beveled Octagon Play/Pause** | `↻`, `10↻`, `▶▶|`).
- **Single Left-Side 4-Mode Equalizer (`SpectrumVisualizer`):**
  1. `🏃 Mario Runner`: 12×14 2-frame pixel-art runner + pulsing golden coin + beat bars
  2. `🔫 Contra Blaster`: 14×14 pixel-art commando firing glowing bullets forming beat-synced equalizer bars
  3. `📊 Cyber Bars + Peaks`: Dual-gradient studio equalizer bars with falling white peak-hold caps
  4. `🌊 Neon Pulse Wave`: Dual-color glowing oscilloscope wave ribbons
  - Click the equalizer or use Right-Click → `🎛 Equalizer Mode` to switch (persisted in `theme.json`).

### B. Playback, Preview, Aspect, MX Gestures & Media Info
- **Zero-Latency Timeline & Hardware-Accelerated Low-CPU Seeking (`open_hw_capture` + `PreviewSeekSlider` + `FramePreviewWorker` + `mpv` Keyframe Seek):** Dragging/scrubbing throttles `mpv.seek()` to `200ms`, hover previews to `120ms`, and horizontal MX gesture-seek to `160ms`. `FramePreviewWorker` and `extract_thumb_icon()` use GPU-accelerated `cv2.VIDEO_ACCELERATION_ANY` (`D3D11`/`DXVA`, cutting seek decode CPU from ~55–90% down to ~6% total PC CPU) with `90ms` burst coalescing and an 80-slot `2s`-bucket LRU cache; `libmpv` uses `hr_seek="no"`, `hr_seek_framedrop="yes"`, `vd_lavc_threads=4`, and `NeonAuroraBackdrop` renders at `1/4` scale onto an offscreen `QPixmap`.
- **Player Right-Click Menu:** Right-clicking video opens `Play/Pause`, `Stop`, `Prev/Next`, `Jump ±10s`, `AI Upscaling ON/OFF (A)`, `AI Upscale Mode`, `Video Aspect/Fit`, `Playback Speed`, `Graphics Enhancement Presets`, `Equalizer Mode`, `Media Information (Ctrl+I)`, `Switch Audio Track`, `Load Subtitle`, `Take Snapshot`, `Open File`, `Floating Window (P)`, and `Fullscreen`.
- **Media Information (`Ctrl+I` / `ℹ`):** Shows File Name, Path, Size (`MB`), Duration, Resolution, FPS, Audio/Subtitle track counts, `Bundled libmpv + GPU VO` + detected GPU/Tier, and active AI Upscaler status.
- **MX Gestures, Floating PiP Window & Edge-to-Edge Fullscreen:** Left drag = Brightness, Right drag = Volume, Horizontal drag = Seek, Wheel = Volume, `🔓/🔒` Gesture Lock, `150%` Boost, `Fit: Auto / Wide 16:9 / Cinema 21:9 / Classic 4:3 / Fill Screen / Crop 16:9`, and `0px` margin Fullscreen.
- **Floating Window / Mini Player (`P` / PiP Button / Right-Click Menu):** Switches `DBCTPlayerWindow` cleanly (even from Maximized state via `WindowNoState` + `showNormal()`) to a frameless `WindowStaysOnTopHint` mini-window (`440×248` default at bottom-right). Supports **native Windows 4-border & 4-corner resizing** (`VideoSurface._resize_edges` + `windowHandle().startSystemResize` with dynamic resize cursors) plus 1-click **`−` Shrink / `+` Grow** buttons down to **`260×146`** and up to `880×495`, left-drag to move, and double-click or `P`/`Esc` to restore normal/maximized window. Includes an auto-hiding translucent `float_controls` mini-HUD (`-10s`, `Play/Pause`, `+10s`, `Mute`, `−`, `+`, `Expand`, `Close`).

### C. YouTube Tab (60–144 FPS) + DBCT Ad-Shield + Downloader
- **60–144 FPS Optimization:** Switching to YouTube pauses `ui_timer` and `NeonAuroraBackdrop`, and enables `--enable-zero-copy --disable-gpu-watchdog --enable-gpu-rasterization`.
- **Safe Audio & Ad-Shield:** `PlaybackRequiresUserGesture = False`, `🔊/🔇 YT Sound` toggle, and `__dbctMutedByAd` tracking so user's manual mute is never overridden.
- **YouTube Floating Window (`yt_pip_btn` / `P` Shortcut):** Hides the top bar, URL/navigation bar, and download bar to float YouTube (`yt_web`) as a frameless `WindowStaysOnTopHint` mini-window (`440×248` default, `260×146` minimum) with an **`8px` neon-bordered Qt resize frame** (`12px` `eventFilter` hit-zone + `startSystemResize` on all 4 borders & 4 corners + `yt_grip` bottom-right `QSizeGrip`) and top-right `yt_float_bar` (`FloatDragHandle` `"⠿ YT"` drag handle, `−` Shrink, `+` Grow, `PiP` Expand, `✕` Close).
- **Downloader (`yt-dlp` + `FFmpeg`):** Downloads `Best Available (4K/1440p/1080p MP4)`, `1080p`, `720p`, or `Audio Only (MP3)` via `D:\stream video clipper\ffmpeg.exe` into `D:\DBCT_Player\Downloads\`.

### D. Strict Clean Exit (Zero Background Processes)
- **Portable & `Program Files`-Safe Paths (`sys.frozen` / `_MEIPASS` / `_is_dir_writable`):** Automatically saves `theme.json`, `Snapshots\`, `Downloads\`, `yt_storage\`, and `yt_cache\` alongside `DBCT_Player.exe` in portable mode, or safely redirects to `%LOCALAPPDATA%\DBCT_Player` & `%USERPROFILE%\Downloads\DBCT_Player` when installed inside read-only folders like `C:\Program Files\`.
- **Official Windows Installer & Clean Uninstaller (`DBCT_Player_Setup_v4.0.exe` / Inno Setup 6.7.3):** Full Windows Setup Wizard (`305.5 MB` LZMA2 compressed) featuring **DBCT Official (DBCT Tahir) EULA License Agreement** (`LICENSE.txt`), **Browse Destination Folder Picker**, optional Desktop + Start Menu icons, Windows Settings → Apps integration, and `[UninstallDelete]` that wipes the entire install folder and user data on uninstall.
- **Strict Zero-Orphan Exit:** `closeEvent` stops timers & `FramePreviewWorker`, tears down `yt_web` / `yt_page_obj` / `yt_profile`, terminates `libmpv` asynchronously (180ms max), kills any child processes (`psutil` recursive child cleanup), and calls `os._exit(0)`.

---

## 3. Files (`D:\DBCT_Player\`)
- `D:\DBCT_Player\DBCT Player.lnk` — Custom-icon Windows launcher shortcut
- `D:\DBCT_Player\dbct_player.py` — Main PyQt6 Pro Gaming & AI HUD application (`v4.0 AI`)
- `D:\DBCT_Player\build_exe.bat` — One-click PyInstaller + Inno Setup build script
- `D:\DBCT_Player\LICENSE.txt` — DBCT Official (DBCT Tahir) End-User License Agreement + Third-Party Notices
- `D:\DBCT_Player\DBCT_Player_Setup.iss` — Inno Setup 6 installer/uninstaller configuration
- `D:\DBCT_Player\dist\DBCT_Player_Setup_v4.0.exe` — Official Windows Setup Installer (`305.5 MB`, License + Folder Picker + Clean Uninstaller)
- `D:\DBCT_Player\dist\DBCT_Player\DBCT_Player.exe` — Portable standalone Windows `.exe` bundle (`libmpv-2.dll`, 9 GLSL AI shaders, `dbct_player.ico`, `ffmpeg.exe`)
- `D:\DBCT_Player\requirements.txt` — Portable Python dependencies (no VLC required)
- `D:\DBCT_Player\lib\libmpv-2.dll` — Bundled universal x86_64 `libmpv` video engine
- `D:\DBCT_Player\shaders\` — Real-time AI GLSL shaders (`FSRCNNX_x2_8-0-4-1.glsl`, `FSRCNNX_x2_16-0-4-1.glsl`, `Anime4K_*.glsl`, `DBCT_AI_Enhance.glsl`, `DBCT_AI_Enhance_Ultra.glsl`, `DBCT_AI_Enhance_Split.glsl`)
- `D:\DBCT_Player\run_dbct_player.bat` — Silent batch launcher
- `D:\DBCT_Player\dbct_player.ico` — Custom matte black dark-neon icon
- `D:\DBCT_Player\theme.json` — Saved skin colors, visualizer mode & AI upscaling state
- `D:\DBCT_Player\Downloads\` & `D:\DBCT_Player\Snapshots\`
