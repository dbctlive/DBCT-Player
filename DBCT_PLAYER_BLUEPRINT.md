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
- `D:\DBCT_Player\DBCT_Player.spec` — PyInstaller build spec (excludes unused ML packages)
- `D:\DBCT_Player\LICENSE.txt` — DBCT Official (DBCT Tahir) End-User License Agreement + Third-Party Notices
- `D:\DBCT_Player\README.md` & `D:\DBCT_Player\.gitignore` — GitHub documentation and ignore rules
- `D:\DBCT_Player\DBCT_Player_Setup.iss` — Inno Setup 6 installer/uninstaller configuration
- `D:\DBCT_Player\dist\DBCT_Player_Setup_v4.0.exe` — Official Windows Setup Installer (`305.5 MB`, License + Folder Picker + Clean Uninstaller)
- `D:\DBCT_Player\requirements.txt` — Portable Python dependencies (no VLC required)
- `D:\DBCT_Player\lib\libmpv-2.dll` — Bundled universal x86_64 `libmpv` video engine
- `D:\DBCT_Player\shaders\` — Real-time AI GLSL shaders (`FSRCNNX_x2_8-0-4-1.glsl`, `FSRCNNX_x2_16-0-4-1.glsl`, `Anime4K_*.glsl`, `DBCT_AI_Enhance.glsl`, `DBCT_AI_Enhance_Ultra.glsl`, `DBCT_AI_Enhance_Split.glsl`)
- `D:\DBCT_Player\run_dbct_player.bat` — Silent batch launcher
- `D:\DBCT_Player\dbct_player.ico` — Custom matte black dark-neon icon
- `D:\DBCT_Player\theme.json` — Saved skin colors, visualizer mode & AI upscaling state
- `D:\DBCT_Player\Downloads\` & `D:\DBCT_Player\Snapshots\`

---

## 4. Android Edition (`D:\MyNewApp\DBCT_Player\android\`) — `v3.5 PRO (1–2 Day Live Trial → Then GitHub Public Release)`
- **APK:** `D:\MyNewApp\DBCT_Player\DBCT-Player-v3.5.apk` (`minSdk 26` / `targetSdk 34`, `versionCode = 16`, `versionName = "3.5"`, universal ABIs: `arm64-v8a` + `armeabi-v7a`; older `v3.4` APK deleted per Keep Only Latest APK rule)
- **MX-Style Resume / Start Over Prompt (`v3.5 PRO`):** Reopening any video with a saved timestamp (`>3s` and not near end) now asks cleanly **`Resume (MM:SS)`** vs **`Start Over`** (clears saved slot on Start Over; `Continue Watching` card still resumes directly in 1 tap).
- **1–2 Day Live Trial Checklist (Before GitHub Publish):**
  - [ ] Test **MX Folder Cards** + theme color + `Folders / All` toggle.
  - [ ] Test **Studio Vector UI** (`‹` Back, Play/Pause, Lock, Rotate, PiP, Audio, CC, More).
  - [ ] Test **2-Finger Pinch-to-Zoom (`1–4×`) + Pan** + **live Slide Seek**.
  - [ ] Test **Resume vs Start Over prompt** on reopened videos.
  - [ ] Test **YouTube Ad-Shield (zero freeze)** + **smart auto-codec `yt-dlp` download**.
  - [ ] Test **`❓ Help Guide`** + **`⚙ Settings`** (`Sleep Timer`, `A–B Loop`, `EQ`, `Sub Size/Color`, `LAN Stream`).
  - [ ] Final **GitHub Publish** (clean `README`, APK release tag, **CodeRabbit review**).
- **MX Player-Style Folder Browser (`v3.4 PRO`):**
  - Default Lobby view shows clean themed **Folder Cards** (`FolderIconView` custom vector icon + folder name + video count + total size).
  - Tap any folder → opens videos inside with **`‹  <Folder Name>  (N videos)`** back bar (hardware/gesture Back returns cleanly to Folder List!).
  - Toggle chips **`Folders`** ↔ **`All (N)`** right at top; Search automatically searches across all videos.
- **Universal Device Adaptive Engine (`DeviceProfile` + `detectDeviceProfile()`):**
  - Automatically adapts for **ANY Android phone or tablet** (budget 3 GB phone → flagship 12 GB tablet)!
  - Detects form factor (`PHONE` / `TABLET` `sw600dp`), RAM tier (auto-tunes `libVLC` `file-caching` `900/1300/1800 ms` & `network-caching` `1200/1600/2200 ms`), and real hardware video codecs (`AV1`, `VP9`, `HEVC`, `H.264` via `MediaCodecList`).
  - Auto-selects optimal YouTube download codec & max resolution (`AV1` only if real HW AV1 exists, else `VP9`, else `H.264`).
- **Studio Vector Player UI (`PlayerIconView` — Zero Emojis inside Player HUD!):**
  - Custom anti-aliased `Canvas` vector icons (`BACK` clean borderless chevron, `PLAY/PAUSE`, `PREV/NEXT`, `REW10/FWD10`, `LOCK/UNLOCK`, `ROTATE`, `PIP`, `AUDIO`, `SUBTITLE`, `MORE`, `INFO`, `ENHANCE`) scaled dynamically by phone/tablet form factor!
- **Pinch-to-Zoom, Pan & Butter-Smooth Slide Seek:**
  - True 2-finger `ScaleGestureDetector` **`1.0×` → `4.0×` zoom** + clamped **1-finger pan** + floating `100% • Reset` pill.
  - **`--input-fast-seek`** + throttled **`130–140 ms` live video seek** + synced `SeekBar`/`pCurTv` during horizontal swipe & scrubber drag!
  - Auto-reapplies saved **`Audio EQ` preset** on every video + **`Subtitle Color` (`White / Yellow / Cyan`)** option.
- **Root-Cause Fix & Pro Features (`v3.2 PRO`):**
  - **Fixed `"Can't create VLCObject instance"` (`openVideo()`):** Caused by raw fullwidth Unicode chars (`｜` U+FF5C) in YouTube titles passed to `Media(vlc, rawPath)`! Replaced with a **3-tier safe `Media` loader** (`Uri.fromFile()` for non-ASCII paths → `ParcelFileDescriptor` → `v.uri`) + `libVlc.isReleased` auto re-init + `sanitizeFileName()` on all future downloads.
  - **Confirmed Codec:** Verified downloaded 504 MB video is **`vp09` (VP9)** — natively hardware-accelerated on Xiaomi Pad 6 (`OMX.qcom.video.decoder.vp9` Level 6.1)!
  - **Added MX Pro Power Features:** **😴 Sleep Timer** (`15/30/45/60 min` auto-pause), **🔁 A–B Repeat Loop**, **💬 Subtitle Size** (`75% / 100% / 125% / 150%`), **🎚 Audio EQ Presets** (`Flat / Bass Boost / Vocal / Night / Cinema` via `VlcMediaPlayer.Equalizer`), and **🌐 Network / LAN Stream URL** (`HTTP/HTTPS/RTSP/SMB`). Updated `❓ Help & Features Guide`.
- **Root-Cause Fixes (`v3.1 PRO`):**
  - **Visible MX-Style Top-Left Back Arrow (`←`):** Replaced clipped Material `Button` (`minWidth=88dp`) inside `36dp` with a crisp `40×40dp` circular `TextView` + set `minimumWidth=0 / minWidth=0 / minimumHeight=0 / minHeight=0` on all player chips (`HW+`, `🎵`, `CC`, `⋮`, side pills).
  - **Smart Hardware-Aware `yt-dlp` Downloader (`hasHardwareDecoder("video/av01")`):** `dumpsys media.player` proved **Xiaomi Pad 6 (Snapdragon 870) has NO hardware `AV1` decoder** (`c2.android.av1` is software-only!). Default YouTube 8K `AV1` downloads choked CPU; `v3.1` now checks real device hardware codecs and auto-prefers **`VP9 / H.264`** (`🎬 Best 4K HW-Smooth`, `🚀 Max 8K VP9 (No AV1)`, `1080p H.264`, `720p`, `480p`, `MP3`).
- **All P0 + P1 Audit Fixes (`v3.0 PRO`):**
  - **4K/8K Stability:** Removed `:mediacodec-tunneled-playback` (fixes Xiaomi/Snapdragon black screen, freeze, seek lag & A/V desync); kept smooth zero-copy `:mediacodec-dr`.
  - **Anti-Freeze YouTube Ad-Shield (`400ms`):** Fixed manual-mute override using `__dbctMutedByAd`, single-skip lock (`readyState >= 2 && !seeking`), **`v.play()` auto-resume after ad clears** (zero post-skip freeze!), and CSS banner ad hiding.
  - **YouTube True Fullscreen & Battery Save:** Added `WebChromeClient.onShowCustomView` / `onHideCustomView` (auto-landscape) + `ytWebView.onPause()` / `onResume()`.
  - **`AudioFocus` + Active Download Protection:** Auto-pauses on calls/WhatsApp/Reels and resumes cleanly; `PlayerCleanupService` & `finishAndKillIfEnabled()` preserve active background `yt-dlp` downloads (`PlayerRuntime.activeDownloadCount`).
  - **Custom Download Folder (`yt_download_tree`) Honored:** Uses SAF `DocumentsContract.createDocument()` with fallback to `Downloads/DBCT Player/`.
  - **Per-Video Resume Map (50 Videos):** Remembers exact timestamps per video (`resume_map_json`) instead of 1 global slot!
  - **Fixed `CROP`/`FILL` Swap**, **`2.0x` + swipe gesture conflict**, **`playGen` & `scanGen` race guards**, **`cacheDir` temp `.srt` cleanup**, and **`ytDlpUpdating = false` in `finally`**.
- **Pro MX Features + Complete Settings + Built-In Help (`v3.0 PRO`):**
  - **MX Edge Visual Bars:** Live Brightness & Volume bar meter (`gBarWrap`) + SeekBar drag timestamp HUD.
  - **Audio & Subtitle Sync Delay (`±ms`)** dialog (`-200 / -50 / 0 / +50 / +200 ms`).
  - **Lobby `⇅ Sort`** (`Newest`, `Name A-Z`, `Size`, `Duration`) + **Delete Video** confirmation.
  - **Organized Pro Settings (`⚙`)** with Playback, Display, Folders, `yt-dlp`, and System toggles (`HW+`, `Auto-Landscape`, `Keep Awake`, `Resume 50 Videos`, `Auto-Update yt-dlp`, `Auto-Kill`).
  - **Built-In `❓ Help & Features Guide`** (in Header `?`, Settings, and Player `⋮` Menu) explaining every button, gesture, decoder, audio/sub, YouTube, and privacy feature in simple Hinglish!
- **4K/8K Smooth Hardware Engine (`v2.6`):** Replaced stutter-causing `--no-drop-late-frames` / `--no-skip-frames` with `--drop-late-frames`, `--skip-frames`, `--avcodec-hw=any`, `--avcodec-fast`, `--avcodec-skiploopfilter=1`, larger `--file-caching=1500` & `--network-caching=2000`, and forced `MediaCodec` zero-copy GPU decoding (`setHWDecoderEnabled(true, true)` + `:mediacodec-dr` + `:mediacodec-tunneled-playback`), with safe automatic `SW` fallback only on `EncounteredError`.
- **Auto-Landscape & Keep Screen Awake (`v2.6`):** Automatically enters `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` when any video starts (resets cleanly on exit); adds `FLAG_KEEP_SCREEN_ON` + `playerOverlay.keepScreenOn = true` while playing so Android never dims or turns off the screen mid-video (clears on pause/close).
- **MX Player Pro HUD (`v2.6`):** Top gradient bar (`←`, title, `HW+/SW`, `🎵`, `CC`, `⋮` More Menu), floating left strip (`🔓 Lock`, `⟳ Rotate` with HUD toast), floating right strip (`🪟 PiP`, `Speed`, `Boost %`, `Enhance`), and clean 2-row bottom gradient transport (`SeekBar` + `ℹ ⏮ ↺10 ⏸ 10↻ ⏭ FIT`).
- **Immersive Sticky Fullscreen (`v2.2`):** Uses `WindowCompat.setDecorFitsSystemWindows(window, false)`, `WindowInsetsControllerCompat` (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` hiding both status & navigation bars — Back/Home/Recents), and `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` (edge-to-edge into notch/cutout), re-applied on `openVideo`, `onWindowFocusChanged`, `onConfigurationChanged`, `onPictureInPictureModeChanged`, `toggleLock`, and `setControlsVisible`, and restored cleanly on `closePlayer`.
- **Real MX-Killer `libVLC` Engine (`org.videolan.android:libvlc-all:3.6.0`):**
  - **Root-Cause Playback Fix (`v2.1`):** Prefers direct readable file path (`.mkv`/`.mp4`/`.avi`/`.ts` etc.) over `content://` FD so `libVLC` properly parses **4K IMAX**, **dual-audio tracks**, and **embedded subtitles**; keeps `activePfd` alive when using Scoped Storage fallback; removed brittle `:codec=` override.
  - **Live `EventListener` + Auto `HW+` → `SW` Fallback:** Automatically tracks `ESAdded`/`Playing` to display live track count badges (`🎵2`, `CC3`) in the player top bar, and auto-retries in `SW` decoder at exact timestamp if `HW+` encounters an error.
  - **28+ Audio-Only Formats Hidden:** Strictly skips `mp3/m4a/aac/wav/flac/ogg/opus/wma/ac3/dts/mka` etc. in both `MediaStore` and custom folder scans.
  - **Always-Visible Hindi Auto-Translate (`CC`):** Shows **`🇮🇳 Auto-Translate Sub → Hindi (Always Available)`** inside the `CC` Menu (translates loaded sub immediately or opens `.srt/.vtt` picker, caches Hindi `.srt`, and attaches via `addSlave`).
  - Live **`HW+` / `SW` Decoder Switcher** right in the Player Top Bar (`HW+` = GPU/MediaCodec video + FFmpeg audio/subs for smooth **4K IMAX**, `SW` = full CPU decode fallback) — switches seamlessly at exact timestamp.
  - Plays **4K IMAX / HEVC / MKV / MP4 / AVI / TS** + **AC3 / EAC3 / DTS / TrueHD / AAC**.
  - **Dual / Multi Audio Track Auto-Scan (`🎵`):** Queries `vlcPlayer.audioTracks` and switches live via `vlcPlayer.audioTrack = id`.
  - **Embedded Subtitle Auto-Scan (`CC`):** Queries `vlcPlayer.spuTracks` (`SRT / ASS / SSA / VTT / PGS / VobSub`) + external `.srt/.vtt/.ass` via `addSlave(...)` + **Custom Subtitle Folder** + **`🇮🇳 Auto-Translate Loaded Sub → Hindi`** (lightweight background HTTP translate cached to temp `.srt` and attached via `addSlave(...)`).
  - **Real `VLCVideoLayout` Aspect/Crop/Fit:** Native `videoScale` (`FIT`, `CROP`, `FILL`, `16:9`, `4:3`).
  - **Real `200%` Software Volume Boost** (`vlcPlayer.volume = 100/150/200`), Speed (`0.5x – 2.0x`), Long-Press `2.0x`, Double-Tap `±10s` (auto-hide HUD), Brightness/Volume/Seek swipe gestures, Lock (`🔒`), Rotate (`⟳`), Floating **PiP (`🪟`)**, Prev/Next (`⏮`/`⏭`), and `ℹ Info`.
- **Top DBCT Branding + Themes + Custom Color Picker (`🎨`):** Custom vector `DbctPlayerLogoView` + 5 matte-neon presets + **Custom Hue Slider (`0–360°`)**.
- **Lobby Screen (`🎬 Lobby`):** Auto-detected device RAM/tier (`SMOOTH-HW+` / `PRO-HW+`), `Continue Watching` resume card, Search bar, Folder Filter Chips, async LRU-cached thumbnails, **`📁 Folder` Custom Folder Scanner**, and long-press menu (`Play`, `Media Info`, `Share Video`).
- **Lazy YouTube Tab (`🌐 YouTube`) + Direct Built-In `yt-dlp` + `FFmpeg` Downloader with Auto-Update (`v2.5`):** Zero Chromium/Python RAM until opened! Bundled **`io.github.junkfood02.youtubedl-android:library:0.18.1` + `ffmpeg:0.18.1`** (`useLegacyPackaging = true` + `extractNativeLibs = true`). Built-in **`← | ↻ | 🏠 | ⬇ Download | 📁 Saved`** toolbar + **`Paste YouTube link here... | 📋 | ▶ Open | ⬇`** bar.
  - **Auto-Update & Smart Outdated Detection (`v2.5`):** Automatically checks `YoutubeDL.getInstance().versionName(context)` age (`YYYY.MM.DD`) and compares against GitHub's latest `yt-dlp` release (`api.github.com/repos/yt-dlp/yt-dlp/releases/latest`) once every 24h (or immediately if ≥60 days old) when opening the YouTube tab.
  - **Auto-Update Toggle + In-App Dialog:** Settings (`⚙`) includes **`Auto-Update yt-dlp Engine (Recommended)`** switch (ON by default — silently updates via `YoutubeDL.UpdateChannel.STABLE`) plus live version/age badge (`yt-dlp <ver> (<N>d old)`). When auto-update is off or user manually checks, shows an in-app **`🔄 yt-dlp Update Available`** dialog with **`Update Now (Stable)`**, **`Nightly Build`**, and **`Later`**.
  - **Auto-Recovery on Download Errors (`v2.5`):** Detects YouTube/yt-dlp errors (`older than 90 days`, `outdated`, `signature`, `nsig`, `HTTP Error 403`, `Unable to extract`, `Requested format`) and prompts **`🔄 Update & Retry`** or **`⚡ Nightly & Retry`** to update in-app and immediately re-run the failed download!
  - **`showYtDownloadSheet()`** shows live `yt-dlp` version status + **`🎬 Best Quality (1080p / 4K MP4)`**, **`📺 HD 720p (MP4)`**, **`📱 Fast 480p (MP4)`**, **`🎵 Audio Only (MP3)`**, **`🔄 Update yt-dlp Engine (Stable / Check)`**, and **`⚡ Force Nightly yt-dlp (Latest Fix)`**. Uses Android `MediaStore.Downloads` (Scoped Storage safe on Android 10–15) to save directly into **`Downloads/DBCT Player/`** and auto-refreshes the Lobby! Still uses Android `DownloadManager` for direct `.mp4/.mp3` URLs, `DBCT Ad-Shield`, and Settings (`⚙`).
- **Top-Level Subtitles OFF Toggle (`v2.3`):** `CC` Menu now shows **`🚫 Turn Subtitles OFF`** / **`✓ 🚫 Subtitles OFF (Disabled)`** right at the top, clearing both embedded (`spuTrack = -1`) and external subtitles.
- **Auto-Kill Task Guarantee (`PlayerCleanupService.kt`):** `android:stopWithTask="true"` + `PlayerRuntime.shutdownAll()` + `Process.killProcess(Process.myPid())` ensures **0 background RAM** when closed or swiped away.
- **Files:**
  - `android\app\src\main\java\com\dbct\player\MainActivity.kt`
  - `android\app\src\main\java\com\dbct\player\PlayerCleanupService.kt`
  - `android\app\src\main\AndroidManifest.xml` & `android\app\src\main\res\xml\file_paths.xml`
  - `android\build_apk.bat` — One-click build (`OpenJDK 17` + `Android SDK 34` + `Gradle 8.5`)
