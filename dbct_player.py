"""
==============================================================================
DBCT PLAYER v4.0 - PRO GAMING & AI UPSCALING EDITION
Brand: DBCT (DBCT Live / DBCT Tahir)
Features:
  - Bundled libmpv + GLSL AI Engine (Zero external VLC install required!)
  - Smart PC Hardware Tier Scanner (AUTO / HIGH / MID / LOW) for any PC
  - Real-Time GPU AI Upscaling ON/OFF (FSRCNNX Movies + Anime4K CNN Shaders)
  - Floating PiP Mini Window (Local & YouTube) with 4-Border/4-Corner Resize
  - Flowing Neon Aurora Backdrop + Single Left-Side 4-Mode Custom Equalizer
  - OpenCV Async Seekbar Previews + Right-Click Menu + MX Gestures
  - Built-in 60-144 FPS YouTube Browser with DBCT Ad-Shield + yt-dlp/FFmpeg
  - Strict Clean Exit (Zero background processes)
==============================================================================
"""

import sys
import os
import time
import json
import math
import shutil
import random
import ctypes
import winreg
import threading
from datetime import datetime

os.environ["QTWEBENGINE_CHROMIUM_FLAGS"] = (
    "--no-sandbox "
    "--disable-logging "
    "--disable-gpu-watchdog "
    "--enable-gpu-rasterization "
    "--ignore-gpu-blocklist "
    "--enable-zero-copy "
    "--smooth-scrolling"
)

BUNDLE_DIR = getattr(sys, "_MEIPASS", os.path.dirname(os.path.abspath(__file__)))
APP_DIR = os.path.dirname(sys.executable) if getattr(sys, "frozen", False) else os.path.dirname(os.path.abspath(__file__))
for _dll_dir in (
    os.path.join(APP_DIR, "lib"),
    os.path.join(BUNDLE_DIR, "lib"),
    APP_DIR,
    BUNDLE_DIR,
):
    if os.path.isdir(_dll_dir):
        try:
            os.add_dll_directory(_dll_dir)
        except Exception:
            pass
        os.environ["PATH"] = _dll_dir + os.pathsep + os.environ.get("PATH", "")

import cv2
import mpv
import yt_dlp

from PyQt6.QtCore import Qt, QUrl, QTimer, QThread, pyqtSignal, QSize, QPoint, QEvent
from PyQt6.QtGui import (
    QIcon, QKeySequence, QShortcut, QDragEnterEvent, QDropEvent,
    QPainter, QColor, QPen, QLinearGradient, QRadialGradient, QImage, QPixmap, QPainterPath
)
from PyQt6.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QSlider, QListWidget, QListWidgetItem,
    QFileDialog, QFrame, QStackedWidget, QSplitter, QLineEdit,
    QProgressBar, QMessageBox, QComboBox, QMenu, QColorDialog, QSizeGrip,
    QDialog, QTextBrowser
)
from PyQt6.QtWebEngineWidgets import QWebEngineView
from PyQt6.QtWebEngineCore import (
    QWebEnginePage, QWebEngineProfile, QWebEngineUrlRequestInterceptor,
    QWebEngineUrlRequestInfo, QWebEngineScript, QWebEngineSettings
)

def _is_dir_writable(d: str) -> bool:
    try:
        probe = os.path.join(d, ".dbct_write_test")
        with open(probe, "w", encoding="utf-8") as f:
            f.write("ok")
        os.remove(probe)
        return True
    except Exception:
        return False


if _is_dir_writable(APP_DIR):
    DATA_DIR = APP_DIR
    DOWNLOAD_DIR = os.path.join(APP_DIR, "Downloads")
else:
    DATA_DIR = os.path.join(os.environ.get("LOCALAPPDATA", os.path.expanduser("~")), "DBCT_Player")
    DOWNLOAD_DIR = os.path.join(os.path.expanduser("~"), "Downloads", "DBCT_Player")

SNAPSHOT_DIR = os.path.join(DATA_DIR, "Snapshots")
SHADER_DIR = os.path.join(APP_DIR, "shaders") if os.path.isdir(os.path.join(APP_DIR, "shaders")) else os.path.join(BUNDLE_DIR, "shaders")
THEME_FILE = os.path.join(DATA_DIR, "theme.json")
FFMPEG_PATH = next(
    (p for p in (
        os.path.join(APP_DIR, "ffmpeg.exe"),
        os.path.join(BUNDLE_DIR, "ffmpeg.exe"),
        shutil.which("ffmpeg") or "",
    ) if p and os.path.isfile(p)),
    "",
)
os.makedirs(DATA_DIR, exist_ok=True)
os.makedirs(DOWNLOAD_DIR, exist_ok=True)
os.makedirs(SNAPSHOT_DIR, exist_ok=True)

AI_MODE_LIST = [
    "Auto (PC Scan)",
    "Movies AI (FSRCNNX 8x)",
    "Movies Ultra 4K (FSRCNNX 16x)",
    "Anime / Gaming AI (Anime4K L)",
    "Fast Crisp AI (Anime4K M)",
]

SKIN_PRESETS = {
    "Cyber Orange": ("#ff6b1a", "#00e5ff"),
    "Emerald Neon": ("#10b981", "#38bdf8"),
    "Cyber Cyan": ("#0ea5e9", "#6366f1"),
    "Gemini Violet": ("#8b5cf6", "#38bdf8"),
    "Crimson Gamer": ("#ef4444", "#f97316"),
}


def detect_system_gpu() -> str:
    """Dynamically detects the active PC GPU (NVIDIA / AMD / Intel) for any machine."""
    gpus = []
    base = r"SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}"
    try:
        with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE, base) as k:
            for i in range(10):
                try:
                    with winreg.OpenKey(k, f"{i:04d}") as sk:
                        desc, _ = winreg.QueryValueEx(sk, "DriverDesc")
                        if desc and "Microsoft Basic" not in desc:
                            gpus.append(desc.strip())
                except OSError:
                    pass
    except Exception:
        pass
    return gpus[0] if gpus else "Hardware GPU"


def detect_ram_gb() -> int:
    class MEMORYSTATUSEX(ctypes.Structure):
        _fields_ = [
            ("dwLength", ctypes.c_ulong), ("dwMemoryLoad", ctypes.c_ulong),
            ("ullTotalPhys", ctypes.c_ulonglong), ("ullAvailPhys", ctypes.c_ulonglong),
            ("ullTotalPageFile", ctypes.c_ulonglong), ("ullAvailPageFile", ctypes.c_ulonglong),
            ("ullTotalVirtual", ctypes.c_ulonglong), ("ullAvailVirtual", ctypes.c_ulonglong),
            ("sullAvailExtendedVirtual", ctypes.c_ulonglong),
        ]
    try:
        m = MEMORYSTATUSEX()
        m.dwLength = ctypes.sizeof(MEMORYSTATUSEX)
        ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(m))
        return max(1, round(m.ullTotalPhys / (1024 ** 3)))
    except Exception:
        return 8


def detect_hardware_tier(gpu_name: str, ram_gb: int):
    """Scans any PC's GPU/RAM/CPU to auto-select a crash-free AI upscaling profile."""
    low = (gpu_name or "").lower()
    cores = os.cpu_count() or 4
    high_keys = ("rtx 50", "rtx 40", "rtx 30", "rtx 20", "rtx ", "rx 90", "rx 79", "rx 78", "rx 77", "rx 69", "rx 68", "rx 67", "arc a7", "arc b5")
    mid_keys = ("gtx 16", "gtx 10", "rx 66", "rx 65", "rx 76", "rx 5", "arc ", "iris xe", "quadro")
    if any(k in low for k in high_keys) and ram_gb >= 12:
        return "ULTRA-AI", True, "Movies AI (FSRCNNX 8x)", f"ULTRA-AI ({cores} Threads • Shader Ready)"
    if any(k in low for k in mid_keys) and ram_gb >= 8:
        return "FAST-AI", True, "Fast Crisp AI (Anime4K M)", f"FAST-AI ({cores} Threads • Smooth 60FPS)"
    return "ECO-HW", False, "Fast Crisp AI (Anime4K M)", f"ECO-HW ({cores} Threads • Integrated/Low GPU Safe)"


# ==============================================================================
# DBCT AD-SHIELD FOR YOUTUBE
# ==============================================================================
AD_DOMAINS = {
    "doubleclick.net", "googleadservices.com", "googlesyndication.com",
    "adservice.google.com", "pagead2.googlesyndication.com",
    "tpc.googlesyndication.com", "adnxs.com", "taboola.com", "outbrain.com"
}

AD_SKIP_JS = """
(function() {
    if (window.__dbctYtShield) return;
    window.__dbctYtShield = true;
    window.__dbctMutedByAd = false;
    setInterval(function() {
        var skip = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern');
        if (skip) skip.click();
        var v = document.querySelector('video');
        var ad = document.querySelector('.ad-showing');
        if (v && ad && v.duration && isFinite(v.duration)) {
            if (!v.muted) {
                window.__dbctMutedByAd = true;
                v.muted = true;
            }
            v.currentTime = v.duration;
        } else if (v && !ad && window.__dbctMutedByAd) {
            window.__dbctMutedByAd = false;
            v.muted = false;
        }
        document.querySelectorAll('ytd-ad-slot-renderer, ytd-banner-promo-renderer, #masthead-ad, .ytp-ad-overlay-container')
            .forEach(function(e) { e.remove(); });
    }, 1500);
})();
"""


class DBCTAdShield(QWebEngineUrlRequestInterceptor):
    def __init__(self, parent=None):
        super().__init__(parent)
        self.enabled = True
        self.blocked_count = 0
        self.on_blocked = None

    def interceptRequest(self, info: QWebEngineUrlRequestInfo):
        if not self.enabled:
            return
        url_str = info.requestUrl().toString().lower()
        host = info.requestUrl().host().lower()
        if any(host == d or host.endswith("." + d) for d in AD_DOMAINS) or "/pagead/" in url_str or "/api/stats/ads" in url_str:
            info.block(True)
            self.blocked_count += 1
            if self.on_blocked:
                self.on_blocked(self.blocked_count)


# ==============================================================================
# YT-DLP BEST QUALITY DOWNLOAD WORKER
# ==============================================================================
class YtDownloadWorker(QThread):
    progress = pyqtSignal(int, str)
    finished_ok = pyqtSignal(bool, str, str)

    def __init__(self, url: str, out_dir: str, quality_mode: str):
        super().__init__()
        self.url = url
        self.out_dir = out_dir
        self.quality_mode = quality_mode

    def run(self):
        def hook(d):
            if d.get("status") == "downloading":
                total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
                dl = d.get("downloaded_bytes", 0)
                pct = int((dl / total) * 100) if total > 0 else 0
                spd = d.get("_speed_str", "").strip()
                self.progress.emit(pct, f"Downloading: {pct}% ({spd})")
            elif d.get("status") == "finished":
                self.progress.emit(98, "Merging best video + audio with FFmpeg...")

        fmt = {
            "Best Available (4K/1440p/1080p MP4)": "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best",
            "1080p Full HD (MP4)": "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/best[height<=1080]/best",
            "720p HD (Fast)": "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/best[height<=720]/best",
            "Audio Only (MP3)": "bestaudio/best",
        }.get(self.quality_mode, "bestvideo+bestaudio/best")

        opts = {
            "format": fmt,
            "outtmpl": os.path.join(self.out_dir, "%(title).100s.%(ext)s"),
            "progress_hooks": [hook],
            "quiet": True,
            "no_warnings": True,
            "noplaylist": True,
            "merge_output_format": "mp4",
        }
        if os.path.isfile(FFMPEG_PATH):
            opts["ffmpeg_location"] = FFMPEG_PATH

        if self.quality_mode == "Audio Only (MP3)":
            opts["postprocessors"] = [{"key": "FFmpegExtractAudio", "preferredcodec": "mp3", "preferredquality": "320"}]
            opts.pop("merge_output_format", None)

        try:
            with yt_dlp.YoutubeDL(opts) as ydl:
                info = ydl.extract_info(self.url, download=True)
                final_path = ydl.prepare_filename(info)
                if self.quality_mode == "Audio Only (MP3)":
                    final_path = os.path.splitext(final_path)[0] + ".mp3"
                else:
                    mp4_candidate = os.path.splitext(final_path)[0] + ".mp4"
                    if os.path.isfile(mp4_candidate):
                        final_path = mp4_candidate
                self.finished_ok.emit(True, f"Downloaded: {os.path.basename(final_path)}", final_path)
        except Exception as e:
            self.finished_ok.emit(False, f"Download error: {e}", "")


# ==============================================================================
# SEEKBAR THUMBNAIL PREVIEW CARD (ASYNC THREADED OPENCV - ZERO UI LAG)
# ==============================================================================
def open_hw_capture(path: str):
    """Opens OpenCV capture using GPU D3D11/DXVA acceleration (20x lower CPU on seek)."""
    try:
        cap = cv2.VideoCapture(path, cv2.CAP_FFMPEG, [cv2.CAP_PROP_HW_ACCELERATION, cv2.VIDEO_ACCELERATION_ANY])
        if cap is not None and cap.isOpened():
            return cap
        if cap is not None:
            cap.release()
    except Exception:
        pass
    return cv2.VideoCapture(path)


class FramePreviewWorker(QThread):
    frame_ready = pyqtSignal(QImage, str)

    def __init__(self):
        super().__init__()
        self._lock = threading.Lock()
        self._cond = threading.Condition(self._lock)
        self._path = ""
        self._target_ms = -1
        self._running = True
        self._cap = None
        self._cap_path = ""
        self._cache = {}
        self._last_bucket = -1

    def set_video(self, path: str):
        with self._lock:
            self._path = path
            self._target_ms = -1
            self._cache.clear()
            self._last_bucket = -1
            self._cond.notify_all()

    def request_frame(self, ms: int):
        bucket = (max(0, ms) // 2000) * 2000
        with self._lock:
            if bucket == self._last_bucket and bucket in self._cache:
                return
            self._target_ms = bucket
            self._cond.notify_all()

    def stop(self):
        with self._lock:
            self._running = False
            self._cond.notify_all()
        self.wait(300)

    def run(self):
        while True:
            with self._lock:
                while self._running and self._target_ms < 0:
                    self._cond.wait(timeout=0.3)
                if not self._running:
                    break
            # Coalesce rapid mouse-hover scrubbing bursts (~90ms) so CPU never floods
            time.sleep(0.09)
            with self._lock:
                if not self._running:
                    break
                path = self._path
                ms = self._target_ms
                self._target_ms = -1
                if ms < 0:
                    continue
                if path == self._cap_path and ms in self._cache:
                    qimg, ts = self._cache[ms]
                    self._last_bucket = ms
                    self.frame_ready.emit(qimg, ts)
                    continue

            if not path:
                continue
            try:
                if self._cap_path != path:
                    if self._cap is not None:
                        self._cap.release()
                    self._cap = open_hw_capture(path)
                    self._cap_path = path
                if self._cap is not None and self._cap.isOpened():
                    self._cap.set(cv2.CAP_PROP_POS_MSEC, float(ms))
                    ok, frame = self._cap.read()
                    if ok and frame is not None:
                        rgb = cv2.cvtColor(cv2.resize(frame, (194, 108)), cv2.COLOR_BGR2RGB)
                        qimg = QImage(rgb.data, rgb.shape[1], rgb.shape[0], rgb.strides[0], QImage.Format.Format_RGB888).copy()
                        s = max(0, ms // 1000)
                        m, sec = divmod(s, 60)
                        h, m = divmod(m, 60)
                        ts = f"{h:d}:{m:02d}:{sec:02d}" if h else f"{m:02d}:{sec:02d}"
                        with self._lock:
                            if len(self._cache) >= 80:
                                self._cache.pop(next(iter(self._cache)))
                            self._cache[ms] = (qimg, ts)
                            self._last_bucket = ms
                        self.frame_ready.emit(qimg, ts)
            except Exception:
                pass
        if self._cap is not None:
            try:
                self._cap.release()
            except Exception:
                pass


class SeekPreviewPopup(QFrame):
    def __init__(self, parent=None):
        super().__init__(parent, Qt.WindowType.ToolTip | Qt.WindowType.FramelessWindowHint)
        self.setAttribute(Qt.WidgetAttribute.WA_ShowWithoutActivating)
        self.setFixedSize(208, 142)
        layout = QVBoxLayout(self)
        layout.setContentsMargins(6, 6, 6, 6)
        layout.setSpacing(4)
        self.img_lbl = QLabel("Loading...")
        self.img_lbl.setFixedSize(194, 108)
        self.img_lbl.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self.img_lbl.setStyleSheet("background-color: #020408; border-radius: 5px; color: #64748b;")
        self.time_lbl = QLabel("00:00")
        self.time_lbl.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self.time_lbl.setStyleSheet("color: #f8fafc; font-weight: 800; font-size: 11px;")
        layout.addWidget(self.img_lbl)
        layout.addWidget(self.time_lbl)
        self.update_style("#ff6b1a")

    def update_style(self, accent: str):
        self.setStyleSheet(f"QFrame {{ background-color: #0b101b; border: 2px solid {accent}; border-radius: 9px; }}")


class PreviewSeekSlider(QSlider):
    preview_requested = pyqtSignal(int, QPoint)
    preview_hidden = pyqtSignal()
    jump_requested = pyqtSignal(int)

    def __init__(self, parent=None):
        super().__init__(Qt.Orientation.Horizontal, parent)
        self.setMouseTracking(True)
        self._last_jump_ts = 0.0
        self._last_prev_ts = 0.0

    def _val_from_x(self, x: float) -> int:
        if self.width() <= 0:
            return 0
        ratio = max(0.0, min(1.0, x / self.width()))
        return int(ratio * self.maximum())

    def mousePressEvent(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            val = self._val_from_x(event.position().x())
            self.setValue(val)
            self._last_jump_ts = time.monotonic()
            self.jump_requested.emit(val)
            gpos = self.mapToGlobal(QPoint(int(event.position().x()), 0))
            self.preview_requested.emit(val, gpos)
            event.accept()
            return
        super().mousePressEvent(event)

    def mouseMoveEvent(self, event):
        val = self._val_from_x(event.position().x())
        now = time.monotonic()
        if event.buttons() & Qt.MouseButton.LeftButton:
            self.setValue(val)
            if (now - self._last_jump_ts) >= 0.20:
                self._last_jump_ts = now
                self.jump_requested.emit(val)
        if (now - self._last_prev_ts) >= 0.12:
            self._last_prev_ts = now
            gpos = self.mapToGlobal(QPoint(int(event.position().x()), 0))
            self.preview_requested.emit(val, gpos)
        super().mouseMoveEvent(event)

    def leaveEvent(self, event):
        super().leaveEvent(event)
        self.preview_hidden.emit()


# ==============================================================================
# FLOWING NEON AURORA BACKDROP (BEHIND SIDE AREAS & CARDS)
# ==============================================================================
class NeonAuroraBackdrop(QWidget):
    def __init__(self, parent=None):
        super().__init__(parent)
        self.accent = "#ff6b1a"
        self.sec = "#00e5ff"
        self.phase = 0.0
        self.paused = False

    def set_colors(self, accent: str, sec: str):
        self.accent = accent
        self.sec = sec
        self.update()

    def tick(self):
        if not self.paused:
            self.phase = (self.phase + 0.045) % (math.pi * 20)
            self.update()

    def paintEvent(self, event):
        win_p = QPainter(self)
        w, h = self.width(), self.height()
        if self.paused or w <= 0 or h <= 0:
            win_p.fillRect(0, 0, w, h, QColor("#04060b"))
            return

        # Render soft aurora gradients at 1/4 scale into offscreen QPixmap (90% less CPU load!)
        bw = max(160, w // 4)
        bh = max(90, h // 4)
        buf = QPixmap(bw, bh)
        buf.fill(QColor("#04060b"))
        p = QPainter(buf)
        p.setRenderHint(QPainter.RenderHint.Antialiasing)

        c_accent = QColor(self.accent)
        c_accent.setAlpha(125)
        c_sec = QColor(self.sec)
        c_sec.setAlpha(120)
        c_blue = QColor("#3b82f6")
        c_blue.setAlpha(115)
        c_violet = QColor("#8b5cf6")
        c_violet.setAlpha(115)

        self._draw_blob(p, bw * (0.84 + 0.08 * math.sin(self.phase)), bh * (0.28 + 0.16 * math.cos(self.phase * 0.8)), bw * 0.34, c_blue)
        self._draw_blob(p, bw * (0.86 + 0.07 * math.cos(self.phase * 1.1)), bh * (0.64 + 0.16 * math.sin(self.phase * 0.7)), bw * 0.34, c_violet)
        self._draw_blob(p, bw * (0.78 + 0.09 * math.sin(self.phase + 1.5)), bh * (0.84 + 0.10 * math.cos(self.phase)), bw * 0.30, c_accent)
        self._draw_blob(p, bw * (0.25 + 0.20 * math.cos(self.phase * 0.9)), bh * (0.90 + 0.06 * math.sin(self.phase)), bw * 0.34, c_sec)
        self._draw_blob(p, bw * (0.55 + 0.18 * math.sin(self.phase + 2.2)), bh * (0.88 + 0.07 * math.cos(self.phase * 1.2)), bw * 0.32, c_violet)

        for y_frac, amp, col in ((0.35, 5.5, c_blue), (0.58, 4.5, c_violet), (0.86, 4.0, c_sec)):
            path = QPainterPath()
            base_y = bh * y_frac
            path.moveTo(0, base_y)
            x = 0.0
            while x <= bw:
                ny = base_y + math.sin((x / max(1, bw)) * math.pi * 2.5 + self.phase) * amp
                path.lineTo(x, ny)
                x += 8.0
            p.setPen(QPen(col, 1.2))
            p.drawPath(path)
        p.end()

        win_p.setRenderHint(QPainter.RenderHint.SmoothPixmapTransform)
        win_p.drawPixmap(0, 0, w, h, buf)

    def _draw_blob(self, p: QPainter, cx: float, cy: float, r: float, col: QColor):
        grad = QRadialGradient(cx, cy, r)
        grad.setColorAt(0.0, col)
        grad.setColorAt(1.0, QColor(0, 0, 0, 0))
        p.setPen(Qt.PenStyle.NoPen)
        p.setBrush(grad)
        p.drawEllipse(int(cx - r), int(cy - r), int(r * 2), int(r * 2))


# ==============================================================================
# HUD CORNER-BRACKET VIDEO STAGE & DUAL SPECTRUM VISUALIZER
# ==============================================================================
class VideoFrameHud(QFrame):
    def __init__(self, parent=None):
        super().__init__(parent)
        self.accent = "#ff6b1a"
        self.sec = "#00e5ff"
        self.is_fs = False

    def set_colors(self, accent: str, sec: str):
        self.accent = accent
        self.sec = sec
        self.update()

    def set_fullscreen_mode(self, fs: bool):
        self.is_fs = fs
        self.setStyleSheet("background-color: #000000; border: none; border-radius: 0px;" if fs else "")
        self.update()

    def paintEvent(self, event):
        super().paintEvent(event)
        if self.is_fs:
            return
        p = QPainter(self)
        p.setRenderHint(QPainter.RenderHint.Antialiasing)
        w, h = self.width(), self.height()
        c_sec = QColor(self.sec)
        c_sec.setAlpha(200)
        p.setPen(QPen(c_sec, 2))
        ln = 24
        p.drawLine(4, 4, 4 + ln, 4)
        p.drawLine(4, 4, 4, 4 + ln)
        p.drawLine(w - 4, 4, w - 4 - ln, 4)
        p.drawLine(w - 4, 4, w - 4, 4 + ln)
        p.drawLine(4, h - 4, 4 + ln, h - 4)
        p.drawLine(4, h - 4, 4, h - 4 - ln)
        p.drawLine(w - 4, h - 4, w - 4 - ln, h - 4)
        p.drawLine(w - 4, h - 4, w - 4, h - 4 - ln)


class VideoSurface(QFrame):
    files_dropped = pyqtSignal(list)
    double_clicked = pyqtSignal()
    mouse_moved = pyqtSignal()
    right_clicked = pyqtSignal(QPoint)
    gesture_brightness = pyqtSignal(int)
    gesture_volume = pyqtSignal(int)
    gesture_seek = pyqtSignal(int)
    wheel_volume = pyqtSignal(int)
    drag_window = pyqtSignal(QPoint)

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setAcceptDrops(True)
        self.setMouseTracking(True)
        self.setStyleSheet("background-color: #020408; border-radius: 6px;")
        self.floating_mode = False
        self._win_drag_pos = None
        self._drag_start = None
        self._drag_last = None
        self._drag_mode = None
        self._last_gesture_seek_ts = 0.0

    def dragEnterEvent(self, event: QDragEnterEvent):
        if event.mimeData().hasUrls():
            event.acceptProposedAction()

    def dropEvent(self, event: QDropEvent):
        if event.mimeData().hasUrls():
            paths = [u.toLocalFile() for u in event.mimeData().urls() if u.toLocalFile()]
            if paths:
                self.files_dropped.emit(paths)

    def mouseDoubleClickEvent(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            self.double_clicked.emit()

    def _resize_edges(self, pos) -> Qt.Edge:
        m = 10
        edges = Qt.Edge(0)
        if pos.x() <= m:
            edges |= Qt.Edge.LeftEdge
        elif pos.x() >= self.width() - m:
            edges |= Qt.Edge.RightEdge
        if pos.y() <= m:
            edges |= Qt.Edge.TopEdge
        elif pos.y() >= self.height() - m:
            edges |= Qt.Edge.BottomEdge
        return edges

    def _update_resize_cursor(self, edges: Qt.Edge):
        if edges in (Qt.Edge.LeftEdge | Qt.Edge.TopEdge, Qt.Edge.RightEdge | Qt.Edge.BottomEdge):
            self.setCursor(Qt.CursorShape.SizeFDiagCursor)
        elif edges in (Qt.Edge.RightEdge | Qt.Edge.TopEdge, Qt.Edge.LeftEdge | Qt.Edge.BottomEdge):
            self.setCursor(Qt.CursorShape.SizeBDiagCursor)
        elif edges & (Qt.Edge.LeftEdge | Qt.Edge.RightEdge):
            self.setCursor(Qt.CursorShape.SizeHorCursor)
        elif edges & (Qt.Edge.TopEdge | Qt.Edge.BottomEdge):
            self.setCursor(Qt.CursorShape.SizeVerCursor)
        else:
            self.setCursor(Qt.CursorShape.ArrowCursor)

    def mousePressEvent(self, event):
        if event.button() == Qt.MouseButton.RightButton:
            self.right_clicked.emit(event.globalPosition().toPoint())
            return
        if event.button() == Qt.MouseButton.LeftButton:
            if self.floating_mode:
                edges = self._resize_edges(event.position())
                if edges:
                    wh = self.window().windowHandle()
                    if wh is not None and wh.startSystemResize(edges):
                        return
                self._win_drag_pos = event.globalPosition().toPoint()
            self._drag_start = event.position()
            self._drag_last = event.position()
            self._drag_mode = None
        super().mousePressEvent(event)

    def mouseMoveEvent(self, event):
        super().mouseMoveEvent(event)
        self.mouse_moved.emit()
        if self.floating_mode and not (event.buttons() & Qt.MouseButton.LeftButton):
            self._update_resize_cursor(self._resize_edges(event.position()))
        if self.floating_mode and (event.buttons() & Qt.MouseButton.LeftButton) and self._win_drag_pos is not None:
            cur_pos = event.globalPosition().toPoint()
            self.drag_window.emit(cur_pos - self._win_drag_pos)
            self._win_drag_pos = cur_pos
            return
        if self._drag_start is not None and (event.buttons() & Qt.MouseButton.LeftButton):
            dx = event.position().x() - self._drag_last.x()
            dy = event.position().y() - self._drag_last.y()
            if self._drag_mode is None:
                total_dx = abs(event.position().x() - self._drag_start.x())
                total_dy = abs(event.position().y() - self._drag_start.y())
                if total_dx > 14 or total_dy > 14:
                    if total_dx > total_dy:
                        self._drag_mode = "seek"
                    elif self._drag_start.x() < self.width() * 0.5:
                        self._drag_mode = "bright"
                    else:
                        self._drag_mode = "vol"
            if self._drag_mode == "bright" and abs(dy) >= 3:
                self.gesture_brightness.emit(int(-dy * 0.6))
                self._drag_last = event.position()
            elif self._drag_mode == "vol" and abs(dy) >= 3:
                self.gesture_volume.emit(int(-dy * 0.6))
                self._drag_last = event.position()
            elif self._drag_mode == "seek" and abs(dx) >= 10:
                now = time.monotonic()
                if (now - self._last_gesture_seek_ts) >= 0.16:
                    self._last_gesture_seek_ts = now
                    self.gesture_seek.emit(int(dx * 140))
                    self._drag_last = event.position()

    def mouseReleaseEvent(self, event):
        self._win_drag_pos = None
        self._drag_start = None
        self._drag_last = None
        self._drag_mode = None
        self._last_gesture_seek_ts = 0.0
        super().mouseReleaseEvent(event)

    def wheelEvent(self, event):
        self.wheel_volume.emit(5 if event.angleDelta().y() > 0 else -5)


class HexPlayButton(QPushButton):
    """Razor-sharp double-beveled octagon gaming Play/Pause button with vector symbol."""
    def __init__(self, parent=None):
        super().__init__("", parent)
        self.accent = "#ff6b1a"
        self.sec = "#00e5ff"
        self.playing = False
        self.setFixedSize(52, 44)
        self.setCursor(Qt.CursorShape.PointingHandCursor)

    def set_colors(self, accent: str, sec: str):
        self.accent = accent
        self.sec = sec
        self.update()

    def set_playing(self, playing: bool):
        if self.playing != playing:
            self.playing = playing
            self.update()

    def _oct_path(self, m: float, c: float) -> QPainterPath:
        w, h = float(self.width()), float(self.height())
        poly = QPainterPath()
        poly.moveTo(m + c, m)
        poly.lineTo(w - m - c, m)
        poly.lineTo(w - m, m + c)
        poly.lineTo(w - m, h - m - c)
        poly.lineTo(w - m - c, h - m)
        poly.lineTo(m + c, h - m)
        poly.lineTo(m, h - m - c)
        poly.lineTo(m, m + c)
        poly.closeSubpath()
        return poly

    def paintEvent(self, event):
        p = QPainter(self)
        p.setRenderHint(QPainter.RenderHint.Antialiasing)
        w, h = self.width(), self.height()

        # Soft outer neon glow
        glow = QColor(self.accent)
        glow.setAlpha(75 if not self.underMouse() else 125)
        p.setPen(QPen(glow, 5.0))
        p.drawPath(self._oct_path(3.0, 9.0))

        # Dark metallic gradient core
        outer = self._oct_path(3.0, 9.0)
        grad = QLinearGradient(0, 0, 0, h)
        grad.setColorAt(0.0, QColor("#1f2937" if not self.underMouse() else "#2d2220"))
        grad.setColorAt(1.0, QColor("#0b0f19"))
        p.fillPath(outer, grad)
        p.setPen(QPen(QColor(self.accent), 2.0))
        p.drawPath(outer)

        # Inner subtle rim
        p.setPen(QPen(QColor(255, 255, 255, 45), 1.0))
        p.drawPath(self._oct_path(6.0, 7.0))

        # Crisp vector Play triangle or Pause bars
        cx, cy = w * 0.5, h * 0.5
        p.setPen(Qt.PenStyle.NoPen)
        p.setBrush(QColor("#f8fafc"))
        if self.playing:
            p.drawRoundedRect(int(cx - 6), int(cy - 7), 4, 14, 1.5, 1.5)
            p.drawRoundedRect(int(cx + 2), int(cy - 7), 4, 14, 1.5, 1.5)
        else:
            tri = QPainterPath()
            tri.moveTo(cx - 5, cy - 8)
            tri.lineTo(cx + 8, cy)
            tri.lineTo(cx - 5, cy + 8)
            tri.closeSubpath()
            p.drawPath(tri)


class HudIconButton(QPushButton):
    """Crisp anti-aliased vector icon button (zero clunky Windows emojis)."""
    def __init__(self, icon_kind: str, w: int = 36, h: int = 32, parent=None):
        super().__init__("", parent)
        self.icon_kind = icon_kind
        self.accent = "#ff6b1a"
        self.active = False
        self.setFixedSize(w, h)
        self.setCursor(Qt.CursorShape.PointingHandCursor)

    def set_active(self, active: bool, accent: str = None):
        self.active = active
        if accent:
            self.accent = accent
        self.update()

    def set_kind(self, kind: str):
        self.icon_kind = kind
        self.update()

    def paintEvent(self, event):
        p = QPainter(self)
        p.setRenderHint(QPainter.RenderHint.Antialiasing)
        w, h = self.width(), self.height()

        # Sleek beveled dark-glass pill background
        bg_rect = self.rect().adjusted(1, 1, -1, -1)
        grad = QLinearGradient(0, 0, 0, h)
        if self.active:
            grad.setColorAt(0.0, QColor(30, 41, 59, 230))
            grad.setColorAt(1.0, QColor(15, 23, 42, 240))
            border = QColor(self.accent)
        elif self.underMouse():
            grad.setColorAt(0.0, QColor(36, 48, 70, 225))
            grad.setColorAt(1.0, QColor(18, 26, 42, 235))
            border = QColor(self.accent)
        else:
            grad.setColorAt(0.0, QColor(22, 30, 46, 175))
            grad.setColorAt(1.0, QColor(11, 16, 28, 195))
            border = QColor(100, 116, 139, 75)

        p.setBrush(grad)
        p.setPen(QPen(border, 1.2))
        p.drawRoundedRect(bg_rect, 7, 7)

        fg = QColor(self.accent) if self.active else QColor("#e2e8f0" if self.underMouse() else "#cbd5e1")
        pen = QPen(fg, 1.7, Qt.PenStyle.SolidLine, Qt.PenCapStyle.RoundCap, Qt.PenJoinStyle.RoundJoin)
        p.setPen(pen)
        p.setBrush(Qt.BrushStyle.NoBrush)

        cx, cy = w * 0.5, h * 0.5
        k = self.icon_kind

        if k == "prev":
            p.setBrush(fg)
            p.drawRect(int(cx - 7), int(cy - 5), 2, 10)
            for ox in (-3, 3):
                t = QPainterPath()
                t.moveTo(cx + ox - 4, cy)
                t.lineTo(cx + ox + 2, cy - 5)
                t.lineTo(cx + ox + 2, cy + 5)
                t.closeSubpath()
                p.drawPath(t)
        elif k == "next":
            p.setBrush(fg)
            p.drawRect(int(cx + 5), int(cy - 5), 2, 10)
            for ox in (-3, 3):
                t = QPainterPath()
                t.moveTo(cx + ox + 2, cy)
                t.lineTo(cx + ox - 4, cy - 5)
                t.lineTo(cx + ox - 4, cy + 5)
                t.closeSubpath()
                p.drawPath(t)
        elif k == "rew10":
            p.drawArc(int(cx - 7), int(cy - 7), 14, 14, 60 * 16, 265 * 16)
            p.drawLine(int(cx - 4), int(cy - 7), int(cx - 7), int(cy - 4))
            f = self.font(); f.setPointSize(7); f.setBold(True); p.setFont(f)
            p.drawText(self.rect(), Qt.AlignmentFlag.AlignCenter, "10")
        elif k == "fwd10":
            p.drawArc(int(cx - 7), int(cy - 7), 14, 14, -145 * 16, 265 * 16)
            p.drawLine(int(cx + 4), int(cy - 7), int(cx + 7), int(cy - 4))
            f = self.font(); f.setPointSize(7); f.setBold(True); p.setFont(f)
            p.drawText(self.rect(), Qt.AlignmentFlag.AlignCenter, "10")
        elif k == "stop":
            p.setBrush(fg)
            p.drawRoundedRect(int(cx - 4), int(cy - 4), 8, 8, 1.5, 1.5)
        elif k == "loop":
            p.drawRoundedRect(int(cx - 6), int(cy - 4), 12, 8, 3, 3)
            p.drawLine(int(cx + 3), int(cy - 6), int(cx + 6), int(cy - 4))
            p.drawLine(int(cx - 3), int(cy + 6), int(cx - 6), int(cy + 4))
        elif k in ("vol", "mute"):
            sp = QPainterPath()
            sp.moveTo(cx - 6, cy - 2); sp.lineTo(cx - 3, cy - 2); sp.lineTo(cx + 1, cy - 5)
            sp.lineTo(cx + 1, cy + 5); sp.lineTo(cx - 3, cy + 2); sp.lineTo(cx - 6, cy + 2)
            sp.closeSubpath()
            p.setBrush(fg)
            p.drawPath(sp)
            p.setBrush(Qt.BrushStyle.NoBrush)
            if k == "vol":
                p.drawArc(int(cx), int(cy - 4), 5, 8, -60 * 16, 120 * 16)
                p.drawArc(int(cx + 2), int(cy - 6), 6, 12, -60 * 16, 120 * 16)
            else:
                p.setPen(QPen(QColor("#ef4444"), 1.8))
                p.drawLine(int(cx + 3), int(cy - 3), int(cx + 7), int(cy + 3))
                p.drawLine(int(cx + 7), int(cy - 3), int(cx + 3), int(cy + 3))
        elif k == "boost":
            bolt = QPainterPath()
            bolt.moveTo(cx + 1, cy - 6); bolt.lineTo(cx - 4, cy + 1); bolt.lineTo(cx, cy + 1)
            bolt.lineTo(cx - 1, cy + 6); bolt.lineTo(cx + 4, cy - 1); bolt.lineTo(cx, cy - 1)
            bolt.closeSubpath()
            p.setBrush(fg)
            p.drawPath(bolt)
        elif k == "snap":
            p.drawRoundedRect(int(cx - 7), int(cy - 4), 14, 9, 2, 2)
            p.drawRect(int(cx - 3), int(cy - 6), 6, 2)
            p.drawEllipse(int(cx - 2), int(cy - 2), 5, 5)
        elif k == "info":
            p.drawEllipse(int(cx - 6), int(cy - 6), 12, 12)
            p.drawLine(int(cx), int(cy - 1), int(cx), int(cy + 3))
            p.drawPoint(int(cx), int(cy - 3))
        elif k in ("lock", "unlock"):
            p.drawRoundedRect(int(cx - 5), int(cy - 1), 10, 7, 2, 2)
            if k == "lock":
                p.drawArc(int(cx - 3), int(cy - 6), 6, 8, 0, 180 * 16)
            else:
                p.drawArc(int(cx - 3), int(cy - 7), 6, 8, 20 * 16, 140 * 16)
        elif k == "full":
            for sx, sy, dx, dy in ((-6, -5, 4, 4), (6, -5, -4, 4), (-6, 5, 4, -4), (6, 5, -4, -4)):
                p.drawLine(int(cx + sx), int(cy + sy), int(cx + sx + dx), int(cy + sy))
                p.drawLine(int(cx + sx), int(cy + sy), int(cx + sx), int(cy + sy + dy))
        elif k == "pip":
            p.drawRoundedRect(int(cx - 7), int(cy - 5), 14, 10, 2, 2)
            p.setBrush(QColor(self.accent) if self.active else fg)
            p.drawRoundedRect(int(cx), int(cy), 6, 4, 1, 1)
        elif k == "close":
            p.setPen(QPen(QColor("#f87171") if self.underMouse() else fg, 1.8, Qt.PenStyle.SolidLine, Qt.PenCapStyle.RoundCap))
            p.drawLine(int(cx - 4), int(cy - 4), int(cx + 4), int(cy + 4))
            p.drawLine(int(cx + 4), int(cy - 4), int(cx - 4), int(cy + 4))
        elif k == "mini_play":
            p.setBrush(fg)
            t = QPainterPath()
            t.moveTo(cx - 3, cy - 5); t.lineTo(cx + 5, cy); t.lineTo(cx - 3, cy + 5); t.closeSubpath()
            p.drawPath(t)
        elif k == "mini_pause":
            p.setBrush(fg)
            p.drawRoundedRect(int(cx - 4), int(cy - 5), 3, 10, 1, 1)
            p.drawRoundedRect(int(cx + 1), int(cy - 5), 3, 10, 1, 1)
        elif k == "minus":
            p.drawLine(int(cx - 5), int(cy), int(cx + 5), int(cy))
        elif k == "plus":
            p.drawLine(int(cx - 5), int(cy), int(cx + 5), int(cy))
            p.drawLine(int(cx), int(cy - 5), int(cx), int(cy + 5))


class SpectrumVisualizer(QWidget):
    clicked = pyqtSignal()

    def __init__(self, bar_count: int = 22, height_px: int = 38, parent=None):
        super().__init__(parent)
        self.setFixedHeight(height_px)
        self.setCursor(Qt.CursorShape.PointingHandCursor)
        self.setToolTip("Click to switch Equalizer Mode (Mario Runner / Cyber Bars / Neon Wave)")
        self.accent = "#ff6b1a"
        self.sec = "#00e5ff"
        self.mode = "MARIO"  # MARIO, BARS, WAVE
        self.bars = [0.15] * bar_count
        self.peaks = [0.20] * bar_count
        self.phase = random.uniform(0, 3.14)
        self.runner_x = 0.2
        self.runner_dir = 1
        self.is_playing = False

    def set_colors(self, accent: str, sec: str):
        self.accent = accent
        self.sec = sec
        self.update()

    def set_mode(self, mode: str):
        self.mode = mode
        self.update()

    def mousePressEvent(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            self.clicked.emit()
        super().mousePressEvent(event)

    def tick(self, playing: bool):
        self.is_playing = playing
        self.phase += 0.32 if playing else 0.08
        for i in range(len(self.bars)):
            if playing:
                target = 0.22 + 0.74 * abs(math.sin(self.phase + i * 0.48)) * random.uniform(0.65, 1.0)
            else:
                target = 0.10 + 0.05 * abs(math.sin(self.phase + i * 0.3))
            self.bars[i] = self.bars[i] * 0.52 + target * 0.48
            if self.bars[i] > self.peaks[i]:
                self.peaks[i] = self.bars[i]
            else:
                self.peaks[i] = max(0.12, self.peaks[i] - 0.035)

        if self.mode == "MARIO" and playing:
            self.runner_x += 0.028 * self.runner_dir
            if self.runner_x >= 0.90:
                self.runner_x = 0.90
                self.runner_dir = -1
            elif self.runner_x <= 0.06:
                self.runner_x = 0.06
                self.runner_dir = 1
        self.update()

    def paintEvent(self, event):
        p = QPainter(self)
        p.setRenderHint(QPainter.RenderHint.Antialiasing)
        w, h = self.width(), self.height()
        if w < 10 or h < 10:
            return

        if self.mode == "MARIO":
            self._paint_mario(p, w, h)
        elif self.mode == "CONTRA":
            self._paint_contra(p, w, h)
        elif self.mode == "WAVE":
            self._paint_wave(p, w, h)
        else:
            self._paint_bars(p, w, h)

    def _paint_bars(self, p: QPainter, w: int, h: int):
        grad = QLinearGradient(0, 0, w, 0)
        grad.setColorAt(0.0, QColor(self.accent))
        grad.setColorAt(0.5, QColor("#a855f7"))
        grad.setColorAt(1.0, QColor(self.sec))
        p.setPen(Qt.PenStyle.NoPen)

        count = len(self.bars)
        step = w / max(1, count)
        bw = max(2.0, step * 0.56)
        for i, val in enumerate(self.bars):
            bh = max(4.0, val * (h - 8))
            x = i * step + (step - bw) * 0.5
            p.setBrush(grad)
            p.drawRoundedRect(int(x), int(h - bh - 2), int(bw), int(bh), 2, 2)
            # Studio Peak-Hold Cap
            py = h - max(6.0, self.peaks[i] * (h - 8)) - 4
            p.setBrush(QColor("#ffffff"))
            p.drawRoundedRect(int(x), int(py), int(bw), 2, 1, 1)

    def _paint_wave(self, p: QPainter, w: int, h: int):
        mid = h * 0.5
        for offset, col_str, width_px in ((0.0, self.accent, 2.5), (1.3, self.sec, 2.0)):
            path = QPainterPath()
            path.moveTo(0, mid)
            x = 0.0
            while x <= w:
                amp = (h * 0.36) if self.is_playing else (h * 0.08)
                ny = mid + math.sin((x / max(1, w)) * math.pi * 4.5 + self.phase + offset) * amp * math.cos(self.phase * 0.35 + x * 0.02)
                path.lineTo(x, ny)
                x += 8.0
            p.setPen(QPen(QColor(col_str), width_px))
            p.setBrush(Qt.BrushStyle.NoBrush)
            p.drawPath(path)

    def _paint_mario(self, p: QPainter, w: int, h: int):
        # 1. Faint beat bars in the background
        p.setPen(Qt.PenStyle.NoPen)
        count = len(self.bars)
        step = w / max(1, count)
        bw = max(2.0, step * 0.52)
        bar_col = QColor(self.sec)
        bar_col.setAlpha(75)
        p.setBrush(bar_col)
        for i, val in enumerate(self.bars):
            bh = max(3.0, val * (h - 10))
            x = i * step + (step - bw) * 0.5
            p.drawRoundedRect(int(x), int(h - bh - 4), int(bw), int(bh), 2, 2)

        # 2. Neon ground track
        p.setBrush(QColor(self.accent))
        p.drawRect(0, h - 3, w, 2)

        # 3. Detailed 12x14 Pixel-Art Mario Runner Sprite
        u = 2
        px = int(self.runner_x * (w - 28))
        jump = int(abs(math.sin(self.phase * 1.4)) * (h * 0.28)) if self.is_playing else 0
        py = h - 30 - jump
        pal = {
            "R": QColor("#ef4444"),  # Cap / Shirt
            "S": QColor("#fcd34d"),  # Skin
            "H": QColor("#78350f"),  # Hair / Mustache / Boots
            "B": QColor("#2563eb"),  # Overalls
            "Y": QColor("#facc15"),  # Buttons
            "E": QColor("#0f172a"),  # Eyes
        }
        sprite_run1 = [
            "...RRRRR....",
            "..RRRRRRRRR.",
            "..HHHSSES...",
            ".HSHSSSHSS..",
            ".HSHHSSSHHH.",
            "..SSSSHHHH..",
            "...RRRRBR...",
            "..RRRBRRBR..",
            ".SSRRBBBBSS.",
            ".SS.BYBBY...",
            "....BBBBBB..",
            "...BBB..BBB.",
            "..HHH....HHH",
            ".HHHH....HHH",
        ]
        sprite_run2 = [
            "...RRRRR....",
            "..RRRRRRRRR.",
            "..HHHSSES...",
            ".HSHSSSHSS..",
            ".HSHHSSSHHH.",
            "..SSSSHHHH..",
            "...RRRRBR...",
            "..RRRRBBBB..",
            "...SSBBBBSS.",
            "....BYBBY...",
            "...BBBBBB...",
            "....BBBB....",
            "...HHHH.....",
            "...HHHH.....",
        ]
        rows = sprite_run1 if (not self.is_playing or int(self.phase * 3) % 2 == 0) else sprite_run2
        for ry, row in enumerate(rows):
            line = row if self.runner_dir > 0 else row[::-1]
            for rx, ch in enumerate(line):
                c = pal.get(ch)
                if c:
                    p.setBrush(c)
                    p.drawRect(px + rx * u, py + ry * u, u, u)

        # 4. Floating Golden Coin pulsing on beat
        cx = int(w * 0.5)
        cy = 4 + int(abs(math.cos(self.phase * 1.2)) * 4)
        p.setBrush(QColor("#facc15"))
        p.drawEllipse(cx - 4, cy, 8, 9)
        p.setBrush(QColor("#fef08a"))
        p.drawRect(cx - 1, cy + 2, 2, 5)

    def _paint_contra(self, p: QPainter, w: int, h: int):
        p.setPen(Qt.PenStyle.NoPen)
        p.setBrush(QColor(self.sec))
        p.drawRect(0, h - 3, w, 2)

        # Detailed 14x14 Pixel-Art Contra Commando standing on left
        u = 2
        sx, sy = 6, h - 30
        pal = {
            "R": QColor("#ef4444"),  # Red headband
            "S": QColor("#fcd34d"),  # Skin
            "H": QColor("#451a03"),  # Hair
            "B": QColor("#2563eb"),  # Blue combat pants
            "G": QColor("#94a3b8"),  # Gun metal
            "D": QColor("#334155"),  # Dark boots/vest
            "E": QColor("#0f172a"),  # Eye
        }
        contra_sprite = [
            "....HHHH......",
            "...RRRRRR.....",
            "..RR.SSES.....",
            ".....SSSSS....",
            "....SSSSSS....",
            "...DDSSSSDD...",
            "..SSDDDDGGGGGG",
            "..SSDDDDGGGG..",
            "....BBBBBB....",
            "...BBBBBBBB...",
            "...BBB..BBB...",
            "..BBB....BBB..",
            "..DDD....DDD..",
            ".DDDD....DDDD.",
        ]
        recoil = -1 if (self.is_playing and math.sin(self.phase * 3.0) > 0.3) else 0
        for ry, row in enumerate(contra_sprite):
            for rx, ch in enumerate(row):
                c = pal.get(ch)
                if c:
                    p.setBrush(c)
                    p.drawRect(sx + recoil + rx * u, sy + ry * u, u, u)

        gun_x = sx + recoil + 14 * u
        gun_y = sy + 6 * u

        # Muzzle flash on beat
        if self.is_playing and math.sin(self.phase * 3.0) > 0.15:
            p.setBrush(QColor("#facc15"))
            p.drawEllipse(gun_x, gun_y - 3, 9, 8)
            p.setBrush(QColor("#ffffff"))
            p.drawEllipse(gun_x + 2, gun_y - 1, 4, 4)

        # Bullets flying out of rifle forming dynamic equalizer bars!
        start_x = gun_x + 10
        usable_w = max(20, w - start_x - 4)
        count = len(self.bars)
        step = usable_w / max(1, count)
        bw = max(3.0, step * 0.56)
        for i, val in enumerate(self.bars):
            bx = start_x + i * step
            travel = ((self.phase * 1.6 + i * 0.35) % 1.0)
            bh = max(3.0, val * (h - 10))
            by = h - 4 - bh
            col = QColor(self.accent if i % 2 == 0 else self.sec)
            col.setAlpha(155)
            p.setBrush(col)
            p.drawRoundedRect(int(bx), int(by), int(bw), int(bh), 2, 2)
            proj_y = gun_y - int(math.sin(self.phase * 2.0 + i) * (h * 0.22 * val))
            p.setBrush(QColor("#ffffff" if travel > 0.7 else "#facc15"))
            p.drawRoundedRect(int(bx), max(3, min(h - 7, proj_y)), max(5, int(bw)), 3, 1, 1)


class FloatDragHandle(QLabel):
    """Draggable grip handle for YouTube Floating Window mode."""
    def __init__(self, text="⠿ YT", parent=None):
        super().__init__(text, parent)
        self.setCursor(Qt.CursorShape.SizeAllCursor)
        self.setStyleSheet("color: #38bdf8; font-weight: 800; font-size: 11px; padding: 0 5px;")
        self._drag_pos = None

    def mousePressEvent(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            wh = self.window().windowHandle()
            if wh is not None and wh.startSystemMove():
                return
            self._drag_pos = event.globalPosition().toPoint()

    def mouseMoveEvent(self, event):
        if (event.buttons() & Qt.MouseButton.LeftButton) and self._drag_pos is not None:
            cur = event.globalPosition().toPoint()
            self.window().move(self.window().pos() + (cur - self._drag_pos))
            self._drag_pos = cur

    def mouseReleaseEvent(self, event):
        self._drag_pos = None


class HelpCenterDialog(QDialog):
    """Dark-neon interactive Help Center listing all commands, shortcuts, AI & PiP guides."""
    def __init__(self, accent: str, sec: str, gpu_name: str, ram_gb: int, hw_tier: str, parent=None):
        super().__init__(parent)
        self.setWindowTitle("DBCT PLAYER v4.1 — Help & Command Center")
        self.resize(740, 580)
        self.setStyleSheet(f"""
            QDialog {{ background-color: #060911; color: #e2e8f0; border: 1px solid {accent}; }}
            QTextBrowser {{
                background-color: #0b101b; color: #e2e8f0; border: 1px solid #1e293b;
                border-radius: 10px; padding: 12px; font-family: 'Segoe UI', sans-serif; font-size: 13px;
            }}
            QPushButton {{
                background-color: #111827; color: #e2e8f0; border: 1px solid {accent};
                border-radius: 8px; padding: 7px 18px; font-weight: 700;
            }}
            QPushButton:hover {{ background-color: {accent}; color: #05070c; }}
        """)
        lay = QVBoxLayout(self)
        lay.setContentsMargins(14, 14, 14, 14)
        lay.setSpacing(10)

        hdr = QLabel(f"❓ DBCT PLAYER HELP CENTER   •   Your PC: {gpu_name} | {ram_gb}GB RAM | {hw_tier}")
        hdr.setStyleSheet(f"color: {sec}; font-size: 13px; font-weight: 800;")
        lay.addWidget(hdr)

        browser = QTextBrowser()
        browser.setOpenExternalLinks(False)
        browser.setHtml(f"""
        <h3 style="color:{accent}; margin-top:0;">⌨ Keyboard Shortcuts</h3>
        <table width="100%" cellspacing="4" cellpadding="4">
          <tr><td><b>Space</b></td><td>Play / Pause local video</td><td><b>F</b> / Double-Click</td><td>Edge-to-Edge Fullscreen</td></tr>
          <tr><td><b>P</b> / <b>Esc</b></td><td>Floating Window (Mini PiP) On / Off</td><td><b>A</b></td><td>AI Video Upscaling On / Off</td></tr>
          <tr><td><b>C</b></td><td>Before / After Split Compare On / Off</td><td><b>← / →</b></td><td>Seek Back / Forward 5 seconds</td></tr>
          <tr><td><b>Ctrl + I</b></td><td>Media Information &amp; Hardware Stats</td><td><b>F1</b></td><td>Open this Help Center</td></tr>
        </table>

        <h3 style="color:{accent};">🖱 Mouse &amp; MX Player Gestures</h3>
        <ul>
          <li><b>Left Vertical Drag:</b> Screen Brightness adjust</li>
          <li><b>Right Vertical Drag / Mouse Wheel:</b> Volume control (0% – 150% Boost)</li>
          <li><b>Horizontal Drag:</b> Fast Seek forward / backward</li>
          <li><b>Right-Click on Video:</b> Full Player Context Menu (AI Mode, Aspect Ratio, Speed, Audio Tracks, Subtitles, Snapshot)</li>
          <li><b>Gesture Lock (🔓 / 🔒):</b> Accidental touch/drag gestures ko lock karne ke liye</li>
        </ul>

        <h3 style="color:{accent};">🤖 Real-Time AI Video Upscaling (Zero Lag / Toggleable)</h3>
        <ul>
          <li><b>AI: ON / OFF (A key):</b> OFF karne par 0% extra GPU load lagta hai; ON karne par live GLSL shaders video ko sharp banate hain.</li>
          <li><b>Auto (PC Scan):</b> Har PC ka GPU aur RAM scan karke safe profile choose karta hai:
            <br>• <b>ULTRA-AI</b> (RTX 20/30/40/50, RX 6700/7700+, ≥12GB RAM) — <i>FSRCNNX + DBCT CAS + Micro-HDR</i>
            <br>• <b>FAST-AI</b> (GTX 10/16, RX 500/6600, Intel Arc) — <i>Fast Crisp Anime4K M</i>
            <br>• <b>ECO-HW</b> (Integrated Intel UHD / Vega / Low-RAM) — <i>Default AI OFF for crash-free smooth playback</i>
          </li>
          <li><b>Split Compare (C):</b> Left side = Raw Original | Right side = DBCT AI Enhanced (Cyan divider line ke saath live fark dekhein).</li>
        </ul>

        <h3 style="color:{accent};">🪟 Floating Window / Mini Player (Local &amp; YouTube)</h3>
        <ul>
          <li><b>P button ya PiP icon</b> click karke player ko <b>Always-on-Top</b> mini window mein badal sakte hain (Games/Browser ke upar).</li>
          <li><b>Resize:</b> Kisi bhi <b>4 Border</b> ya <b>4 Corner</b> se drag karke chhota/bada karein (min 260×146), ya <b>− / +</b> buttons use karein.</li>
          <li><b>Move:</b> Local video ko pakad kar drag karein; YouTube tab mein upar <b>⠿ YT</b> grip handle se drag karein.</li>
        </ul>

        <h3 style="color:{accent};">🎛 Equalizer, YouTube + Downloader &amp; Portable Engine</h3>
        <ul>
          <li><b>Equalizer Click:</b> Left visualizer par click karke modes badlein — <i>Mario Runner, Contra Blaster, Cyber Bars, Neon Pulse Wave</i>.</li>
          <li><b>YouTube + DL:</b> Ad-Shield built-in hai + <b>4K / 1080p / 720p / MP3</b> download <code>Downloads/</code> folder mein save hota hai.</li>
          <li><b>No External VLC Needed:</b> Bundled <code>libmpv-2.dll</code> + GLSL shader pack ke saath har Windows PC par chalta hai.</li>
        </ul>

        <h3 style="color:{accent};">Official DBCT Live</h3>
        <p style="color:#94a3b8;"><b>Thank you for download! Thank you for support!</b><br>
        YouTube: https://www.youtube.com/@dbctlive &nbsp;•&nbsp;
        Instagram: https://www.instagram.com/dbctlive/ &nbsp;•&nbsp;
        Discord: https://discord.gg/cAP2JqGvm3 &nbsp;•&nbsp;
        GitHub: https://github.com/dbctlive</p>
        """)
        lay.addWidget(browser, stretch=1)

        btn_row = QHBoxLayout()
        about_b = QPushButton("ℹ About DBCT Live")
        about_b.clicked.connect(lambda: AboutDbctDialog(accent, sec, self).exec())
        btn_row.addWidget(about_b)
        btn_row.addStretch()
        close_b = QPushButton("Close (Esc)")
        close_b.clicked.connect(self.accept)
        btn_row.addWidget(close_b)
        lay.addLayout(btn_row)


class AboutDbctDialog(QDialog):
    """Official DBCT Live About & Community Links dialog."""
    def __init__(self, accent: str, sec: str, parent=None):
        super().__init__(parent)
        import webbrowser
        self.setWindowTitle("About & Support — DBCT Live")
        self.setMinimumWidth(460)
        self.setStyleSheet(f"""
            QDialog {{ background-color: #060911; color: #e2e8f0; border: 1px solid {accent}; }}
            QLabel {{ background: transparent; border: none; }}
            QPushButton {{
                background-color: #111827; color: #f1f5f9; border: 1px solid #334155;
                border-radius: 9px; padding: 9px 14px; font-weight: 700; font-size: 12px;
            }}
            QPushButton:hover {{ border-color: {accent}; color: #ffffff; }}
        """)
        lay = QVBoxLayout(self)
        lay.setContentsMargins(24, 22, 24, 20)
        lay.setSpacing(10)

        h = QLabel("⚡ DBCT LIVE")
        h.setAlignment(Qt.AlignmentFlag.AlignCenter)
        h.setStyleSheet(f"color: {accent}; font-size: 28px; font-weight: 900; letter-spacing: 2px;")
        lay.addWidget(h)

        sub = QLabel("DBCT PLAYER v4.1 AI • OFFICIAL APP BY DBCT LIVE")
        sub.setAlignment(Qt.AlignmentFlag.AlignCenter)
        sub.setStyleSheet(f"color: {sec}; font-size: 10px; font-weight: 800; letter-spacing: 1px;")
        lay.addWidget(sub)

        msg = QLabel(
            "Thank you for download! Thank you for support!\n\n"
            "Ye player 100% free, zero-watermark aur lightweight banaya gaya hai "
            "DBCT Live community ke liye. Support ke liye channel subscribe karein "
            "aur Discord join karein!"
        )
        msg.setWordWrap(True)
        msg.setMinimumHeight(96)
        msg.setAlignment(Qt.AlignmentFlag.AlignCenter)
        msg.setStyleSheet("background: #0b101b; border: 1px solid #1e293b; border-radius: 12px; padding: 14px; font-size: 12.5px;")
        lay.addWidget(msg)

        for lbl, url, col in (
            ("▶  YouTube — @dbctlive", "https://www.youtube.com/@dbctlive", "#EF4444"),
            ("◎  Instagram — @dbctlive", "https://www.instagram.com/dbctlive/", "#EC4899"),
            ("✦  Discord Community", "https://discord.gg/cAP2JqGvm3", "#6366F1"),
            ("◈  GitHub — dbctlive", "https://github.com/dbctlive", "#10B981"),
        ):
            b = QPushButton(lbl)
            b.setStyleSheet(f"background: #0f172a; border: 1px solid {col}; border-radius: 9px; padding: 9px; font-weight: 700; color: #f8fafc;")
            b.clicked.connect(lambda _, u=url: webbrowser.open(u))
            lay.addWidget(b)

        close_b = QPushButton("Close")
        close_b.clicked.connect(self.accept)
        lay.addWidget(close_b, alignment=Qt.AlignmentFlag.AlignRight)


# ==============================================================================
# MAIN WINDOW (DBCT PLAYER v2.5 - PRO GAMING EDITION)
# ==============================================================================
class DBCTPlayerWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("DBCT PLAYER v4.1 - Pro Gaming & AI Edition")
        self.resize(1320, 790)
        self.setMinimumSize(980, 640)

        ico = os.path.join(APP_DIR, "dbct_player.ico")
        if not os.path.isfile(ico):
            ico = os.path.join(BUNDLE_DIR, "dbct_player.ico")
        if os.path.isfile(ico):
            self.setWindowIcon(QIcon(ico))
            QApplication.setWindowIcon(QIcon(ico))

        self.gpu_name = detect_system_gpu()
        self.ram_gb = detect_ram_gb()
        self.hw_tier, self.hw_default_ai, self.hw_default_mode, self.hw_tier_desc = detect_hardware_tier(self.gpu_name, self.ram_gb)
        self.accent_color, self.sec_color, self.viz_mode, self.ai_enabled, self.ai_mode = self.load_theme()
        self.playlist = []
        self.current_index = -1
        self.is_fullscreen = False
        self.is_floating = False
        self._was_maximized = False
        self._normal_geometry = None
        self._float_geometry = None
        self.controls_locked = False
        self.dl_worker = None
        self.is_seeking = False
        self.ai_split_compare = False
        self.loop_enabled = False
        self.db_boost_on = False
        self.yt_muted = False
        self.local_muted = False
        self.pre_mute_vol = 100

        self.preview_popup = SeekPreviewPopup(self)
        self.preview_worker = FramePreviewWorker()
        self.preview_worker.frame_ready.connect(self.on_preview_frame_ready)
        self.preview_worker.start()

        self.player = mpv.MPV(
            hwdec="auto-safe",
            vo="gpu",
            gpu_api="auto",
            hr_seek="no",
            hr_seek_framedrop="yes",
            vd_lavc_threads=4,
            demuxer_max_bytes="64MiB",
            keep_open="yes",
            osc=False,
            input_default_bindings=False,
            input_vo_keyboard=False,
            volume_max=150,
            screenshot_format="png",
        )

        self.build_ui()
        self.apply_theme()
        self.apply_ai_upscaling(show_toast=False)
        self.setup_shortcuts()
        if QApplication.instance() is not None:
            QApplication.instance().installEventFilter(self)

        self.player.wid = str(int(self.video_surface.winId()))
        self.player.volume = 100

        self.ui_timer = QTimer(self)
        self.ui_timer.setInterval(120)
        self.ui_timer.timeout.connect(self.update_playback_ui)
        self.ui_timer.start()

        self.fs_hide_timer = QTimer(self)
        self.fs_hide_timer.setSingleShot(True)
        self.fs_hide_timer.timeout.connect(self.hide_fs_controls)

        self.float_hide_timer = QTimer(self)
        self.float_hide_timer.setSingleShot(True)
        self.float_hide_timer.timeout.connect(self.hide_float_controls)

        self.osd_timer = QTimer(self)
        self.osd_timer.setSingleShot(True)
        self.osd_timer.timeout.connect(lambda: self.osd_lbl.hide())

    def load_theme(self):
        try:
            if os.path.isfile(THEME_FILE):
                with open(THEME_FILE, "r", encoding="utf-8") as f:
                    d = json.load(f)
                return (
                    d.get("accent", "#ff6b1a"),
                    d.get("sec", "#00e5ff"),
                    d.get("viz_mode", "MARIO"),
                    bool(d.get("ai_enabled", self.hw_default_ai)),
                    d.get("ai_mode", "Auto (PC Scan)"),
                )
        except Exception:
            pass
        return "#ff6b1a", "#00e5ff", "MARIO", self.hw_default_ai, "Auto (PC Scan)"

    def save_theme(self, accent: str, sec: str):
        self.accent_color = accent
        self.sec_color = sec
        try:
            with open(THEME_FILE, "w", encoding="utf-8") as f:
                json.dump({
                    "accent": accent,
                    "sec": sec,
                    "viz_mode": self.viz_mode,
                    "ai_enabled": self.ai_enabled,
                    "ai_mode": self.ai_mode,
                }, f)
        except Exception:
            pass
        self.apply_theme()

    def apply_theme(self):
        ac = self.accent_color
        sc = self.sec_color
        self.setStyleSheet(f"""
            QMainWindow {{
                background-color: #04060b;
                color: #cbd5e1;
                font-family: 'Segoe UI', sans-serif;
                font-size: 12px;
            }}
            QWidget {{
                color: #cbd5e1;
                font-family: 'Segoe UI', sans-serif;
                font-size: 12px;
            }}
            QFrame#HudBar, QFrame#HudCard {{
                background-color: rgba(8, 12, 22, 125);
                border: 1px solid rgba(148, 163, 184, 55);
                border-radius: 12px;
            }}
            QFrame#HudDeck {{
                background-color: rgba(8, 12, 22, 135);
                border: 1px solid rgba(148, 163, 184, 55);
                border-top: 2px solid {ac};
                border-radius: 12px;
            }}
            QFrame#TransportDock {{
                background-color: rgba(15, 23, 42, 175);
                border: 1px solid rgba(148, 163, 184, 70);
                border-radius: 14px;
            }}
            QPushButton#DeckBtn {{
                background-color: transparent;
                border: 1px solid transparent;
                border-radius: 9px;
                padding: 4px;
                font-size: 13px;
                font-weight: 700;
                color: #cbd5e1;
            }}
            QPushButton#DeckBtn:hover {{
                background-color: rgba(255, 255, 255, 20);
                border: 1px solid {ac};
                color: #ffffff;
            }}
            QPushButton {{
                background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 rgba(30, 41, 59, 185), stop:1 rgba(15, 23, 42, 195));
                border: 1px solid rgba(100, 116, 139, 95);
                border-radius: 8px;
                padding: 6px 12px;
                font-weight: 700;
                color: #e2e8f0;
            }}
            QPushButton:hover {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(30, 58, 95, 210), stop:1 rgba(49, 46, 129, 210));
                border: 1px solid {ac};
                color: #ffffff;
            }}
            QPushButton#MenuActive {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 rgba(16, 45, 58, 215), stop:1 rgba(30, 27, 75, 215));
                border: 1px solid {ac};
                border-bottom: 2px solid {sc};
                color: #ffffff;
            }}
            QPushButton#PlayCore {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 {ac}, stop:1 {sc});
                border: 2px solid rgba(255, 255, 255, 160);
                border-radius: 10px;
                color: #ffffff;
                font-size: 17px;
                font-weight: 900;
            }}
            QPushButton#PlayCore:hover {{
                border: 2px solid #ffffff;
            }}
            QPushButton#PrimaryBtn {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 {ac}, stop:1 {sc});
                border: 1px solid #ffffff66;
                border-radius: 8px;
                color: #ffffff;
                font-weight: 800;
            }}
            QListWidget {{
                background-color: rgba(5, 8, 16, 95);
                border: 1px solid rgba(148, 163, 184, 45);
                border-radius: 9px;
                padding: 5px;
            }}
            QListWidget::item {{
                padding: 7px 8px;
                border-radius: 7px;
                margin-bottom: 5px;
                background-color: rgba(15, 23, 42, 130);
                border: 1px solid rgba(100, 116, 139, 55);
            }}
            QListWidget::item:selected {{
                background-color: rgba(20, 42, 56, 175);
                border: 1px solid {ac};
                color: #ffffff;
                font-weight: 700;
            }}
            QLineEdit, QComboBox {{
                background-color: #070a12;
                border: 1px solid #1e293b;
                border-radius: 7px;
                padding: 5px 9px;
                color: #e2e8f0;
            }}
            QMenu {{
                background-color: #0b101b;
                border: 1px solid {ac};
                color: #e2e8f0;
                padding: 4px;
            }}
            QMenu::item {{
                padding: 6px 20px;
                border-radius: 4px;
            }}
            QMenu::item:selected {{
                background-color: {ac};
                color: #ffffff;
            }}
            QSlider::groove:horizontal {{
                height: 6px;
                background: #1a2234;
                border-radius: 3px;
            }}
            QSlider::handle:horizontal {{
                background: #ffffff;
                border: 2px solid {ac};
                width: 14px;
                margin: -5px 0;
                border-radius: 8px;
            }}
            QSlider::sub-page:horizontal {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 {ac}, stop:1 {sc});
                border-radius: 3px;
            }}
            QProgressBar {{
                background-color: #070a12;
                border: 1px solid #1e293b;
                border-radius: 7px;
                text-align: center;
                height: 18px;
                font-weight: 700;
            }}
            QProgressBar::chunk {{
                background: qlineargradient(x1:0, y1:0, x2:1, y2:0, stop:0 {ac}, stop:1 {sc});
                border-radius: 6px;
            }}
        """)
        self.brand_lbl.setStyleSheet(f"font-size: 17px; font-weight: 900; color: {ac}; letter-spacing: 1px;")
        self.ver_pill.setStyleSheet(f"background-color: {ac}; color: #05070c; border-radius: 4px; padding: 2px 6px; font-size: 10px; font-weight: 900;")
        self.hw_pill.setStyleSheet(f"background-color: #07131d; color: {sc}; border: 1px solid {sc}; border-radius: 7px; padding: 4px 10px; font-size: 11px; font-weight: 700;")
        self.aurora_bg.set_colors(ac, sc)
        self.video_hud.set_colors(ac, sc)
        self.viz_main.set_colors(ac, sc)
        self.viz_main.set_mode(self.viz_mode)
        self.play_btn.set_colors(ac, sc)
        self.preview_popup.update_style(ac)
        self._sync_ai_buttons()

    def build_ui(self):
        # Flowing Neon Aurora Backdrop as Central Widget
        self.aurora_bg = NeonAuroraBackdrop()
        self.setCentralWidget(self.aurora_bg)

        self.root_layout = QVBoxLayout(self.aurora_bg)
        self.root_layout.setContentsMargins(10, 8, 10, 8)
        self.root_layout.setSpacing(8)
        root = self.root_layout

        # Top Gaming HUD Bar
        self.top_bar = QFrame()
        self.top_bar.setObjectName("HudBar")
        tb = QHBoxLayout(self.top_bar)
        tb.setContentsMargins(12, 7, 12, 7)
        tb.setSpacing(6)

        self.brand_lbl = QLabel("▶ DBCT PLAYER")
        self.ver_pill = QLabel("v4.1 AI")
        sub_lbl = QLabel("// PRO GAMING EDITION")
        sub_lbl.setStyleSheet("color: #64748b; font-size: 10px; font-weight: 700;")
        tb.addWidget(self.brand_lbl)
        tb.addWidget(self.ver_pill)
        tb.addWidget(sub_lbl)
        tb.addSpacing(10)

        self.btn_file = QPushButton("LIBRARY")
        self.btn_file.clicked.connect(self.open_files_dialog)

        self.btn_queue = QPushButton("PLAYER")
        self.btn_queue.setObjectName("MenuActive")
        self.btn_queue.clicked.connect(lambda: self.switch_side_panel(0))

        self.btn_video_fx = QPushButton("GRAPHICS ENGINE")
        self.btn_video_fx.clicked.connect(lambda: self.switch_side_panel(1))

        self.btn_yt = QPushButton("YOUTUBE + DL")
        self.btn_yt.clicked.connect(lambda: self.switch_main_view(1 if self.main_stack.currentIndex() == 0 else 0))

        self.btn_ai = QPushButton("⚡ AI: ON" if self.ai_enabled else "⚡ AI: OFF")
        self.btn_ai.setToolTip("Toggle Real-Time AI Video Upscaling (A)")
        self.btn_ai.clicked.connect(self.toggle_ai_upscale)

        self.btn_skin = QPushButton("🎨 SKIN")
        self.btn_skin.clicked.connect(self.open_skin_menu)

        self.btn_help = QPushButton("❓ HELP")
        self.btn_help.setToolTip("Help & Command Center (F1)")
        self.btn_help.clicked.connect(self.open_help_center)

        self.btn_about = QPushButton("ℹ ABOUT")
        self.btn_about.setToolTip("About & Support DBCT Live")
        self.btn_about.clicked.connect(self.open_about_dialog)

        for b in (self.btn_file, self.btn_queue, self.btn_video_fx, self.btn_yt, self.btn_ai, self.btn_skin, self.btn_help, self.btn_about):
            tb.addWidget(b)

        tb.addStretch()
        gpu_short = self.gpu_name.replace("NVIDIA GeForce ", "").replace("AMD Radeon ", "")
        self.hw_pill = QLabel(f"4K • {gpu_short} • {self.ram_gb}GB • {self.hw_tier}")
        tb.addWidget(self.hw_pill)
        root.addWidget(self.top_bar)

        self.main_stack = QStackedWidget()
        self.main_stack.setMinimumSize(1, 1)
        root.addWidget(self.main_stack, stretch=1)

        # Page 0: Local Player
        local_page = QWidget()
        self.lp_layout = QVBoxLayout(local_page)
        lp = self.lp_layout
        lp.setContentsMargins(0, 0, 0, 0)
        lp.setSpacing(8)

        splitter = QSplitter(Qt.Orientation.Horizontal)

        stage_wrap = QWidget()
        sw = QVBoxLayout(stage_wrap)
        sw.setContentsMargins(0, 0, 0, 0)
        sw.setSpacing(4)

        self.video_hud = VideoFrameHud()
        self.video_hud.setObjectName("HudCard")
        self.vh_layout = QVBoxLayout(self.video_hud)
        vh = self.vh_layout
        vh.setContentsMargins(10, 10, 10, 10)
        self.video_surface = VideoSurface()
        self.video_surface.files_dropped.connect(self.add_files_to_playlist)
        self.video_surface.double_clicked.connect(self.on_video_double_click)
        self.video_surface.drag_window.connect(self.move_floating_window)
        self.video_surface.mouse_moved.connect(self.on_video_mouse_move)
        self.video_surface.right_clicked.connect(self.show_vlc_context_menu)
        self.video_surface.gesture_brightness.connect(self.on_gesture_brightness)
        self.video_surface.gesture_volume.connect(self.on_gesture_volume)
        self.video_surface.gesture_seek.connect(self.on_gesture_seek)
        self.video_surface.wheel_volume.connect(self.on_gesture_volume)
        vh.addWidget(self.video_surface)

        self.osd_lbl = QLabel("", self.video_hud)
        self.osd_lbl.setStyleSheet("background-color: rgba(8, 12, 20, 215); color: #ffffff; border: 1px solid #38bdf8; border-radius: 10px; padding: 8px 16px; font-size: 14px; font-weight: 800;")
        self.osd_lbl.hide()

        self.float_controls = QFrame(self.video_hud)
        self.float_controls.setStyleSheet(
            "QFrame { background-color: rgba(8, 12, 22, 220); border: 1px solid rgba(56, 189, 248, 150); border-radius: 10px; }"
        )
        fc_l = QHBoxLayout(self.float_controls)
        fc_l.setContentsMargins(6, 3, 6, 3)
        fc_l.setSpacing(3)
        self.float_rew_btn = HudIconButton("rew10", 26, 24)
        self.float_rew_btn.setToolTip("Back 10s")
        self.float_rew_btn.clicked.connect(lambda: self.seek_relative(-10000))
        self.float_play_btn = HudIconButton("mini_play", 28, 24)
        self.float_play_btn.setToolTip("Play / Pause (Space)")
        self.float_play_btn.clicked.connect(self.toggle_play_pause)
        self.float_fwd_btn = HudIconButton("fwd10", 26, 24)
        self.float_fwd_btn.setToolTip("Forward 10s")
        self.float_fwd_btn.clicked.connect(lambda: self.seek_relative(10000))
        self.float_mute_btn = HudIconButton("vol", 26, 24)
        self.float_mute_btn.setToolTip("Mute / Unmute")
        self.float_mute_btn.clicked.connect(self.toggle_local_mute)
        self.float_shrink_btn = HudIconButton("minus", 25, 24)
        self.float_shrink_btn.setToolTip("Chhota Karein (Shrink)")
        self.float_shrink_btn.clicked.connect(lambda: self.adjust_floating_size(-80))
        self.float_grow_btn = HudIconButton("plus", 25, 24)
        self.float_grow_btn.setToolTip("Bada Karein (Grow)")
        self.float_grow_btn.clicked.connect(lambda: self.adjust_floating_size(80))
        self.float_expand_btn = HudIconButton("pip", 26, 24)
        self.float_expand_btn.setToolTip("Back to Normal Window (P / Esc)")
        self.float_expand_btn.clicked.connect(self.toggle_floating)
        self.float_close_btn = HudIconButton("close", 25, 24)
        self.float_close_btn.setToolTip("Close DBCT Player")
        self.float_close_btn.clicked.connect(self.close)
        for fb in (
            self.float_rew_btn, self.float_play_btn, self.float_fwd_btn,
            self.float_mute_btn, self.float_shrink_btn, self.float_grow_btn,
            self.float_expand_btn, self.float_close_btn,
        ):
            fc_l.addWidget(fb)
        self.float_controls.adjustSize()
        self.float_controls.hide()

        self.float_grip = QSizeGrip(self.video_hud)
        self.float_grip.setStyleSheet("background: transparent;")
        self.float_grip.setFixedSize(16, 16)
        self.float_grip.hide()

        sw.addWidget(self.video_hud, stretch=1)

        self.now_playing_lbl = QLabel("▶ READY — Right-click video for VLC Menu, or drag & drop media")
        self.now_playing_lbl.setStyleSheet("color: #94a3b8; font-weight: 700; padding-left: 6px;")
        sw.addWidget(self.now_playing_lbl)
        splitter.addWidget(stage_wrap)

        # Right Sidebar: GAME MEDIA & QUEUE / GRAPHICS ENGINE
        self.side_panel = QFrame()
        self.side_panel.setObjectName("HudCard")
        self.side_panel.setMinimumWidth(300)
        self.side_panel.setMaximumWidth(370)
        sp = QVBoxLayout(self.side_panel)
        sp.setContentsMargins(10, 10, 10, 10)
        sp.setSpacing(8)

        side_tabs = QHBoxLayout()
        side_tabs.setSpacing(6)
        st_q = QPushButton("GAME MEDIA && QUEUE")
        st_q.clicked.connect(lambda: self.switch_side_panel(0))
        st_v = QPushButton("GRAPHICS ENGINE")
        st_v.clicked.connect(lambda: self.switch_side_panel(1))
        side_tabs.addWidget(st_q)
        side_tabs.addWidget(st_v)
        sp.addLayout(side_tabs)

        self.side_stack = QStackedWidget()

        q_page = QWidget()
        qp = QVBoxLayout(q_page)
        qp.setContentsMargins(0, 0, 0, 0)
        self.playlist_widget = QListWidget()
        self.playlist_widget.setIconSize(QSize(96, 54))
        self.playlist_widget.itemDoubleClicked.connect(self.on_playlist_double_click)
        qp.addWidget(self.playlist_widget, stretch=1)
        q_btns = QHBoxLayout()
        add_btn = QPushButton("+ Add Media")
        add_btn.clicked.connect(self.open_files_dialog)
        dl_dir_btn = QPushButton("Downloads")
        dl_dir_btn.clicked.connect(lambda: os.startfile(DOWNLOAD_DIR))
        q_btns.addWidget(add_btn)
        q_btns.addWidget(dl_dir_btn)
        qp.addLayout(q_btns)
        self.side_stack.addWidget(q_page)

        v_page = QWidget()
        vp = QVBoxLayout(v_page)
        vp.setContentsMargins(0, 4, 0, 0)
        vp.setSpacing(9)

        ai_box = QFrame()
        ai_box.setObjectName("HudBar")
        ai_l = QVBoxLayout(ai_box)
        ai_l.setContentsMargins(9, 8, 9, 8)
        ai_l.setSpacing(6)
        ai_top = QHBoxLayout()
        ai_hdr = QLabel("🤖 AI VIDEO UPSCALING")
        ai_hdr.setStyleSheet("font-weight: 800; color: #38bdf8; font-size: 11px;")
        self.ai_split_btn = QPushButton("Split")
        self.ai_split_btn.setToolTip("Before / After Split Compare (C)")
        self.ai_split_btn.setFixedWidth(54)
        self.ai_split_btn.clicked.connect(self.toggle_ai_split)
        self.ai_toggle_btn = QPushButton("ON" if self.ai_enabled else "OFF")
        self.ai_toggle_btn.setFixedWidth(58)
        self.ai_toggle_btn.clicked.connect(self.toggle_ai_upscale)
        ai_top.addWidget(ai_hdr)
        ai_top.addStretch()
        ai_top.addWidget(self.ai_split_btn)
        ai_top.addWidget(self.ai_toggle_btn)
        ai_l.addLayout(ai_top)

        self.ai_mode_combo = QComboBox()
        self.ai_mode_combo.addItems(AI_MODE_LIST)
        if self.ai_mode in AI_MODE_LIST:
            self.ai_mode_combo.setCurrentText(self.ai_mode)
        self.ai_mode_combo.currentTextChanged.connect(self.on_ai_mode_changed)
        ai_l.addWidget(self.ai_mode_combo)

        ai_scan_row = QHBoxLayout()
        self.ai_scan_lbl = QLabel(f"PC Scan: {self.hw_tier_desc}")
        self.ai_scan_lbl.setStyleSheet("color: #94a3b8; font-size: 10px;")
        self.ai_scan_lbl.setWordWrap(True)
        rescan_btn = QPushButton("Rescan")
        rescan_btn.setFixedWidth(62)
        rescan_btn.clicked.connect(self.rescan_pc_hardware)
        ai_scan_row.addWidget(self.ai_scan_lbl, stretch=1)
        ai_scan_row.addWidget(rescan_btn)
        ai_l.addLayout(ai_scan_row)
        vp.addWidget(ai_box)

        preset_row = QHBoxLayout()
        self.preset_combo = QComboBox()
        self.preset_combo.addItems(["Normal", "Cinema HDR", "Crisp Boost", "Gaming / Anime", "Night Soft"])
        self.preset_combo.currentTextChanged.connect(self.apply_preset)
        reset_enh_btn = QPushButton("Reset")
        reset_enh_btn.clicked.connect(lambda: self.preset_combo.setCurrentText("Normal"))
        preset_row.addWidget(self.preset_combo, stretch=1)
        preset_row.addWidget(reset_enh_btn)
        vp.addLayout(preset_row)

        self.sliders = {}
        for name, mn, mx, default in [
            ("Contrast", 50, 200, 100),
            ("Brightness", 50, 200, 100),
            ("Saturation", 0, 250, 100),
            ("Gamma", 50, 250, 100),
            ("Hue", 0, 360, 0),
        ]:
            r = QHBoxLayout()
            lbl = QLabel(f"{name}:")
            lbl.setFixedWidth(74)
            sl = QSlider(Qt.Orientation.Horizontal)
            sl.setRange(mn, mx)
            sl.setValue(default)
            sl.valueChanged.connect(self.apply_video_adjustments)
            r.addWidget(lbl)
            r.addWidget(sl)
            vp.addLayout(r)
            self.sliders[name] = sl
        vp.addStretch()
        self.side_stack.addWidget(v_page)

        sp.addWidget(self.side_stack, stretch=1)

        splitter.addWidget(self.side_panel)
        splitter.setSizes([940, 340])
        lp.addWidget(splitter, stretch=1)

        # Bottom v2.5 Control Deck with Dual Neon Spectrums
        self.controls_bar = QFrame()
        self.controls_bar.setObjectName("HudDeck")
        cb = QVBoxLayout(self.controls_bar)
        cb.setContentsMargins(14, 8, 14, 8)
        cb.setSpacing(6)

        seek_row = QHBoxLayout()
        seek_icon = QLabel("▶")
        seek_icon.setStyleSheet("color: #ffffff; font-size: 11px;")
        self.seek_slider = PreviewSeekSlider()
        self.seek_slider.setRange(0, 1000)
        self.seek_slider.sliderPressed.connect(lambda: setattr(self, "is_seeking", True))
        self.seek_slider.sliderReleased.connect(self.on_seek_released)
        self.seek_slider.jump_requested.connect(self.on_seek_jump)
        self.seek_slider.preview_requested.connect(self.show_seek_preview)
        self.seek_slider.preview_hidden.connect(lambda: self.preview_popup.hide())
        self.time_lbl = QLabel("00:00 / 00:00")
        self.time_lbl.setStyleSheet("font-weight: 700; color: #e2e8f0;")
        seek_row.addWidget(seek_icon)
        seek_row.addSpacing(6)
        seek_row.addWidget(self.seek_slider, stretch=1)
        seek_row.addSpacing(8)
        seek_row.addWidget(self.time_lbl)
        cb.addLayout(seek_row)

        deck_row = QHBoxLayout()
        deck_row.setSpacing(6)

        # LEFT: Single Long Custom Equalizer (Mario / Contra / Bars / Wave)
        self.viz_main = SpectrumVisualizer(bar_count=26, height_px=44)
        self.viz_main.setMinimumWidth(260)
        self.viz_main.clicked.connect(self.cycle_viz_mode)
        deck_row.addWidget(self.viz_main, stretch=1)

        # CENTER: Symmetrical 3 - 1 - 3 Vector HUD Transport Dock
        dock = QFrame()
        dock.setObjectName("TransportDock")
        dl = QHBoxLayout(dock)
        dl.setContentsMargins(10, 4, 10, 4)
        dl.setSpacing(6)

        prev_btn = HudIconButton("prev", 36, 32)
        prev_btn.setToolTip("Previous")
        prev_btn.clicked.connect(self.play_prev)

        back10_btn = HudIconButton("rew10", 36, 32)
        back10_btn.setToolTip("Rewind 10s")
        back10_btn.clicked.connect(lambda: self.seek_relative(-10000))

        stop_btn = HudIconButton("stop", 36, 32)
        stop_btn.setToolTip("Stop")
        stop_btn.clicked.connect(self.stop_playback)

        self.play_btn = HexPlayButton()
        self.play_btn.clicked.connect(self.toggle_play_pause)

        self.loop_btn = HudIconButton("loop", 36, 32)
        self.loop_btn.setToolTip("Loop Current")
        self.loop_btn.clicked.connect(self.toggle_loop)

        fwd10_btn = HudIconButton("fwd10", 36, 32)
        fwd10_btn.setToolTip("Forward 10s")
        fwd10_btn.clicked.connect(lambda: self.seek_relative(10000))

        next_btn = HudIconButton("next", 36, 32)
        next_btn.setToolTip("Next")
        next_btn.clicked.connect(self.play_next)

        for b in (prev_btn, back10_btn, stop_btn, self.play_btn, self.loop_btn, fwd10_btn, next_btn):
            dl.addWidget(b)
        deck_row.addWidget(dock)

        # RIGHT: Clean 2-Row Balanced Vector Audio + Tool Grid
        right_grid = QVBoxLayout()
        right_grid.setSpacing(4)

        r1 = QHBoxLayout()
        r1.setSpacing(5)
        self.local_mute_btn = HudIconButton("vol", 32, 26)
        self.local_mute_btn.setToolTip("Mute / Unmute")
        self.local_mute_btn.clicked.connect(self.toggle_local_mute)

        self.vol_slider = QSlider(Qt.Orientation.Horizontal)
        self.vol_slider.setRange(0, 150)
        self.vol_slider.setValue(100)
        self.vol_slider.setFixedWidth(78)
        self.vol_slider.valueChanged.connect(lambda v: setattr(self.player, "volume", v))
        self.vol_pct_lbl = QLabel("100%")
        self.vol_pct_lbl.setFixedWidth(34)
        self.vol_slider.valueChanged.connect(lambda v: self.vol_pct_lbl.setText(f"{v}%"))

        self.boost_btn = HudIconButton("boost", 32, 26)
        self.boost_btn.setToolTip("150% Volume Boost")
        self.boost_btn.clicked.connect(self.toggle_db_boost)

        self.aspect_combo = QComboBox()
        self.aspect_combo.addItems(["Fit: Auto", "Wide 16:9", "Cinema 21:9", "Classic 4:3", "Fill Screen", "Crop 16:9"])
        self.aspect_combo.setFixedHeight(26)
        self.aspect_combo.currentTextChanged.connect(self.apply_aspect_mode)

        for w_item in (self.local_mute_btn, self.vol_slider, self.vol_pct_lbl, self.boost_btn, self.aspect_combo):
            r1.addWidget(w_item)
        right_grid.addLayout(r1)

        r2 = QHBoxLayout()
        r2.setSpacing(5)
        self.speed_combo = QComboBox()
        self.speed_combo.addItems(["0.5x", "1.0x", "1.25x", "1.5x", "2.0x"])
        self.speed_combo.setCurrentText("1.0x")
        self.speed_combo.setFixedHeight(26)
        self.speed_combo.currentTextChanged.connect(lambda t: setattr(self.player, "speed", float(t.replace("x", ""))))

        snap_btn = HudIconButton("snap", 38, 26)
        snap_btn.setToolTip("Take Snapshot")
        snap_btn.clicked.connect(self.take_snapshot)
        info_btn = HudIconButton("info", 38, 26)
        info_btn.setToolTip("Media Information (Ctrl+I)")
        info_btn.clicked.connect(self.show_media_info)
        self.lock_btn = HudIconButton("unlock", 38, 26)
        self.lock_btn.setToolTip("Lock / Unlock Gestures")
        self.lock_btn.clicked.connect(self.toggle_lock_controls)
        self.pip_btn = HudIconButton("pip", 38, 26)
        self.pip_btn.setToolTip("Floating Window / Mini Player (P)")
        self.pip_btn.clicked.connect(self.toggle_floating)
        fs_btn = HudIconButton("full", 38, 26)
        fs_btn.setToolTip("Fullscreen (F)")
        fs_btn.clicked.connect(self.toggle_fullscreen)

        for w_item in (self.speed_combo, snap_btn, info_btn, self.lock_btn, self.pip_btn, fs_btn):
            r2.addWidget(w_item)
        right_grid.addLayout(r2)
        deck_row.addLayout(right_grid)
        cb.addLayout(deck_row)

        lp.addWidget(self.controls_bar)
        self.main_stack.addWidget(local_page)

        # Page 1: YouTube Browser + Ad-Shield + Downloader
        yt_page = QWidget()
        self.yt_page = yt_page
        self.yt_layout = QVBoxLayout(yt_page)
        yt_layout = self.yt_layout
        yt_layout.setContentsMargins(0, 0, 0, 0)
        yt_layout.setSpacing(8)

        self.yt_nav = QFrame()
        yt_nav = self.yt_nav
        yt_nav.setObjectName("HudBar")
        yn = QHBoxLayout(yt_nav)
        yn.setContentsMargins(10, 7, 10, 7)

        back_btn = QPushButton("◀")
        back_btn.clicked.connect(lambda: self.yt_web.back())
        home_btn = QPushButton("🏠 YT Home")
        home_btn.clicked.connect(lambda: self.yt_web.setUrl(QUrl("https://www.youtube.com")))
        self.yt_url_bar = QLineEdit("https://www.youtube.com")
        self.yt_url_bar.returnPressed.connect(lambda: self.yt_web.setUrl(QUrl(self.yt_url_bar.text().strip())))
        self.yt_mute_btn = QPushButton("🔊 YT Sound")
        self.yt_mute_btn.clicked.connect(self.toggle_yt_mute)
        self.shield_lbl = QLabel("🛡 Ad-Shield: ON (0)")
        self.shield_lbl.setStyleSheet("color: #34d399; font-weight: 700; padding: 0 6px;")

        self.quality_combo = QComboBox()
        self.quality_combo.addItems([
            "Best Available (4K/1440p/1080p MP4)",
            "1080p Full HD (MP4)",
            "720p HD (Fast)",
            "Audio Only (MP3)"
        ])
        self.dl_btn = QPushButton("⬇ Download Video")
        self.dl_btn.setObjectName("PrimaryBtn")
        self.dl_btn.clicked.connect(self.start_yt_download)

        self.yt_pip_btn = HudIconButton("pip", 36, 28)
        self.yt_pip_btn.setToolTip("Floating Window / Mini YouTube (P)")
        self.yt_pip_btn.clicked.connect(self.toggle_floating)

        yn.addWidget(back_btn)
        yn.addWidget(home_btn)
        yn.addWidget(self.yt_url_bar, stretch=1)
        yn.addWidget(self.yt_mute_btn)
        yn.addWidget(self.shield_lbl)
        yn.addWidget(self.quality_combo)
        yn.addWidget(self.dl_btn)
        yn.addWidget(self.yt_pip_btn)
        yt_layout.addWidget(yt_nav)

        self.yt_profile = QWebEngineProfile("DBCTPlayerYT", self)
        self.yt_profile.setPersistentStoragePath(os.path.join(DATA_DIR, "yt_storage"))
        self.yt_profile.setCachePath(os.path.join(DATA_DIR, "yt_cache"))
        self.yt_profile.setPersistentCookiesPolicy(QWebEngineProfile.PersistentCookiesPolicy.ForcePersistentCookies)
        ws = self.yt_profile.settings()
        ws.setAttribute(QWebEngineSettings.WebAttribute.PlaybackRequiresUserGesture, False)
        ws.setAttribute(QWebEngineSettings.WebAttribute.JavascriptEnabled, True)
        self.ad_shield = DBCTAdShield(self)
        self.ad_shield.on_blocked = lambda c: QTimer.singleShot(0, lambda: self.shield_lbl.setText(f"🛡 Ad-Shield: ON ({c})"))
        self.yt_profile.setUrlRequestInterceptor(self.ad_shield)

        script = QWebEngineScript()
        script.setName("DBCTYTShield")
        script.setSourceCode(AD_SKIP_JS)
        script.setInjectionPoint(QWebEngineScript.InjectionPoint.DocumentReady)
        script.setWorldId(QWebEngineScript.ScriptWorldId.MainWorld)
        self.yt_profile.scripts().insert(script)

        self.yt_web = QWebEngineView()
        self.yt_web.setMinimumSize(1, 1)
        self.yt_page_obj = QWebEnginePage(self.yt_profile, self.yt_web)
        self.yt_page_obj.setAudioMuted(False)
        self.yt_web.setPage(self.yt_page_obj)
        self.yt_web.urlChanged.connect(lambda u: self.yt_url_bar.setText(u.toString()))
        self.yt_web.loadFinished.connect(lambda _: self.yt_web.page().runJavaScript(AD_SKIP_JS))
        yt_layout.addWidget(self.yt_web, stretch=1)

        self.yt_dl_bar = QFrame()
        dl_bar = self.yt_dl_bar
        dl_bar.setObjectName("HudBar")
        dl_l = QHBoxLayout(dl_bar)
        dl_l.setContentsMargins(10, 6, 10, 6)
        self.dl_status_lbl = QLabel(f"Save Folder: {DOWNLOAD_DIR}")
        self.dl_status_lbl.setStyleSheet("color: #38bdf8; font-weight: 600;")
        self.dl_progress = QProgressBar()
        self.dl_progress.setValue(0)
        self.dl_progress.setFixedWidth(260)
        open_dl_folder_btn = QPushButton("Open Downloads")
        open_dl_folder_btn.clicked.connect(lambda: os.startfile(DOWNLOAD_DIR))
        dl_l.addWidget(self.dl_status_lbl, stretch=1)
        dl_l.addWidget(self.dl_progress)
        dl_l.addWidget(open_dl_folder_btn)
        yt_layout.addWidget(dl_bar)

        self.yt_float_bar = QFrame(yt_page)
        self.yt_float_bar.setStyleSheet(
            "QFrame { background-color: rgba(8, 12, 22, 225); border: 1px solid rgba(56, 189, 248, 160); border-radius: 10px; }"
        )
        yfb_l = QHBoxLayout(self.yt_float_bar)
        yfb_l.setContentsMargins(6, 3, 6, 3)
        yfb_l.setSpacing(3)
        self.yt_drag_lbl = FloatDragHandle("⠿ YT", self.yt_float_bar)
        self.yt_float_shrink = HudIconButton("minus", 24, 22)
        self.yt_float_shrink.setToolTip("Chhota Karein (Shrink)")
        self.yt_float_shrink.clicked.connect(lambda: self.adjust_floating_size(-80))
        self.yt_float_grow = HudIconButton("plus", 24, 22)
        self.yt_float_grow.setToolTip("Bada Karein (Grow)")
        self.yt_float_grow.clicked.connect(lambda: self.adjust_floating_size(80))
        self.yt_float_expand = HudIconButton("pip", 24, 22)
        self.yt_float_expand.setToolTip("Back to Normal Window (P / Esc)")
        self.yt_float_expand.clicked.connect(self.toggle_floating)
        self.yt_float_close = HudIconButton("close", 24, 22)
        self.yt_float_close.setToolTip("Close DBCT Player")
        self.yt_float_close.clicked.connect(self.close)
        for w_fb in (self.yt_drag_lbl, self.yt_float_shrink, self.yt_float_grow, self.yt_float_expand, self.yt_float_close):
            yfb_l.addWidget(w_fb)
        self.yt_float_bar.adjustSize()
        self.yt_float_bar.hide()

        self.yt_grip = QSizeGrip(yt_page)
        self.yt_grip.setStyleSheet("background: transparent;")
        self.yt_grip.setFixedSize(18, 18)
        self.yt_grip.hide()

        self.main_stack.addWidget(yt_page)

    def setup_shortcuts(self):
        QShortcut(QKeySequence(Qt.Key.Key_Space), self, activated=self.toggle_play_pause)
        QShortcut(QKeySequence(Qt.Key.Key_A), self, activated=self.toggle_ai_upscale)
        QShortcut(QKeySequence(Qt.Key.Key_C), self, activated=self.toggle_ai_split)
        QShortcut(QKeySequence(Qt.Key.Key_F), self, activated=self.toggle_fullscreen)
        QShortcut(QKeySequence(Qt.Key.Key_P), self, activated=self.toggle_floating)
        QShortcut(QKeySequence(Qt.Key.Key_Escape), self, activated=lambda: self.toggle_floating() if self.is_floating else (self.toggle_fullscreen() if self.is_fullscreen else None))
        QShortcut(QKeySequence(Qt.Key.Key_Right), self, activated=lambda: self.seek_relative(5000))
        QShortcut(QKeySequence(Qt.Key.Key_Left), self, activated=lambda: self.seek_relative(-5000))
        QShortcut(QKeySequence("Ctrl+I"), self, activated=self.show_media_info)
        QShortcut(QKeySequence(Qt.Key.Key_F1), self, activated=self.open_help_center)

    def _is_mpv_playing(self) -> bool:
        try:
            return bool(self.player.time_pos is not None and not self.player.pause and not self.player.eof_reached)
        except Exception:
            return False

    def stop_playback(self):
        try:
            self.player.command("stop")
        except Exception:
            pass

    def _effective_ai_mode(self) -> str:
        if self.ai_mode == "Auto (PC Scan)":
            return self.hw_default_mode
        return self.ai_mode

    def _sync_ai_buttons(self):
        if hasattr(self, "btn_ai"):
            self.btn_ai.setText("⚡ AI: ON" if self.ai_enabled else "⚡ AI: OFF")
            self.btn_ai.setObjectName("MenuActive" if self.ai_enabled else "")
            self.btn_ai.setStyle(self.btn_ai.style())
        if hasattr(self, "ai_toggle_btn"):
            self.ai_toggle_btn.setText("ON" if self.ai_enabled else "OFF")
            self.ai_toggle_btn.setObjectName("MenuActive" if self.ai_enabled else "")
            self.ai_toggle_btn.setStyle(self.ai_toggle_btn.style())
        if hasattr(self, "ai_split_btn"):
            self.ai_split_btn.setObjectName("MenuActive" if (self.ai_enabled and self.ai_split_compare) else "")
            self.ai_split_btn.setStyle(self.ai_split_btn.style())
        if hasattr(self, "hw_pill"):
            gpu_short = self.gpu_name.replace("NVIDIA GeForce ", "").replace("AMD Radeon ", "")
            self.hw_pill.setText(f"4K • {gpu_short} • {self.ram_gb}GB • {self.hw_tier} • AI:{'ON' if self.ai_enabled else 'OFF'}")

    def apply_ai_upscaling(self, show_toast: bool = True):
        self._sync_ai_buttons()
        if not self.ai_enabled:
            try:
                self.player["glsl-shaders"] = []
                self.player["scale"] = "bilinear"
                self.player["cscale"] = "bilinear"
                self.player["dscale"] = "bilinear"
                self.player["deband"] = "no"
                self.player["sharpen"] = 0.0
            except Exception:
                pass
            if show_toast:
                self.show_osd("⚡ AI Upscaling: OFF (0% Extra GPU Load)")
            return

        mode = self._effective_ai_mode()
        shader_map = {
            "Movies AI (FSRCNNX 8x)": (["Anime4K_Restore_CNN_M.glsl", "FSRCNNX_x2_8-0-4-1.glsl", "DBCT_AI_Enhance.glsl"], "ewa_lanczossharp", "ewa_lanczos", 0.35, "yes"),
            "Movies Ultra 4K (FSRCNNX 16x)": (["Anime4K_Restore_CNN_M.glsl", "FSRCNNX_x2_16-0-4-1.glsl", "DBCT_AI_Enhance_Ultra.glsl"], "ewa_lanczossharp", "ewa_lanczossharp", 0.50, "yes"),
            "Anime / Gaming AI (Anime4K L)": (["Anime4K_Clamp_Highlights.glsl", "Anime4K_Restore_CNN_M.glsl", "Anime4K_Upscale_CNN_x2_L.glsl", "DBCT_AI_Enhance.glsl"], "ewa_lanczos", "ewa_lanczos", 0.30, "no"),
            "Fast Crisp AI (Anime4K M)": (["Anime4K_Upscale_CNN_x2_M.glsl", "DBCT_AI_Enhance.glsl"], "spline36", "bilinear", 0.28, "no"),
        }
        files, sc, csc, shp, deb = shader_map.get(mode, shader_map["Fast Crisp AI (Anime4K M)"])
        if self.ai_split_compare:
            files = ["DBCT_AI_Enhance_Split.glsl"]
            shp = 0.0
        full_paths = [os.path.join(SHADER_DIR, f) for f in files if os.path.isfile(os.path.join(SHADER_DIR, f))]
        try:
            self.player["glsl-shaders"] = full_paths
            self.player["scale"] = sc
            self.player["cscale"] = csc
            self.player["dscale"] = "ewa_lanczossharp"
            self.player["deband"] = deb
            self.player["sharpen"] = shp
        except Exception:
            pass
        if show_toast:
            suffix = " [SPLIT COMPARE]" if self.ai_split_compare else ""
            self.show_osd(f"⚡ AI: ON — {mode}{suffix}")

    def toggle_ai_split(self):
        self.ai_split_compare = not self.ai_split_compare
        if self.ai_split_compare and not self.ai_enabled:
            self.ai_enabled = True
        self.save_theme(self.accent_color, self.sec_color)
        self.apply_ai_upscaling(show_toast=True)

    def toggle_ai_upscale(self):
        self.ai_enabled = not self.ai_enabled
        self.save_theme(self.accent_color, self.sec_color)
        self.apply_ai_upscaling(show_toast=True)

    def on_ai_mode_changed(self, mode: str):
        self.ai_mode = mode
        if not self.ai_enabled:
            self.ai_enabled = True
        self.save_theme(self.accent_color, self.sec_color)
        self.apply_ai_upscaling(show_toast=True)

    def rescan_pc_hardware(self):
        self.gpu_name = detect_system_gpu()
        self.ram_gb = detect_ram_gb()
        self.hw_tier, self.hw_default_ai, self.hw_default_mode, self.hw_tier_desc = detect_hardware_tier(self.gpu_name, self.ram_gb)
        self.ai_scan_lbl.setText(f"PC Scan: {self.hw_tier_desc}")
        self.ai_enabled = self.hw_default_ai
        self.ai_mode = "Auto (PC Scan)"
        self.ai_mode_combo.setCurrentText(self.ai_mode)
        self.save_theme(self.accent_color, self.sec_color)
        self.apply_ai_upscaling(show_toast=False)
        self.show_osd(f"🔍 Scan: {self.gpu_name} → {self.hw_tier}")

    # ==========================================================================
    # PLAYER RIGHT-CLICK CONTEXT MENU
    # ==========================================================================
    def show_vlc_context_menu(self, global_pos: QPoint):
        menu = QMenu(self)
        playing = self._is_mpv_playing()
        menu.addAction("⏸ Pause" if playing else "▶ Play", self.toggle_play_pause)
        menu.addAction("⏹ Stop", self.stop_playback)
        menu.addAction("⏮ Previous", self.play_prev)
        menu.addAction("⏭ Next", self.play_next)
        menu.addSeparator()
        menu.addAction("⏩ Jump Forward (+10s)", lambda: self.seek_relative(10000))
        menu.addAction("⏪ Jump Back (-10s)", lambda: self.seek_relative(-10000))
        menu.addSeparator()

        menu.addAction(("✓ ⚡ AI Upscaling: ON (A)" if self.ai_enabled else "⚡ Turn ON AI Upscaling (A)"), self.toggle_ai_upscale)
        menu.addAction(("✓ ◫ Before / After Split Compare (C)" if (self.ai_enabled and self.ai_split_compare) else "◫ Before / After Split Compare (C)"), self.toggle_ai_split)
        ai_menu = menu.addMenu("🤖 AI Upscale Mode")
        for m in AI_MODE_LIST:
            ai_menu.addAction(("✓ " if self.ai_mode == m else "   ") + m, lambda mode=m: self.ai_mode_combo.setCurrentText(mode))

        aspect_menu = menu.addMenu("📐 Video Aspect / Fit")
        for m in ("Fit: Auto", "Wide 16:9", "Cinema 21:9", "Classic 4:3", "Fill Screen", "Crop 16:9"):
            aspect_menu.addAction(("✓ " if self.aspect_combo.currentText() == m else "   ") + m, lambda mode=m: self.aspect_combo.setCurrentText(mode))

        speed_menu = menu.addMenu("⏱ Playback Speed")
        for s in ("0.5x", "1.0x", "1.25x", "1.5x", "2.0x"):
            speed_menu.addAction(("✓ " if self.speed_combo.currentText() == s else "   ") + s, lambda sp=s: self.speed_combo.setCurrentText(sp))

        enh_menu = menu.addMenu("✨ Graphics Enhancement")
        for p_name in ("Normal", "Cinema HDR", "Crisp Boost", "Gaming / Anime", "Night Soft"):
            enh_menu.addAction(("✓ " if self.preset_combo.currentText() == p_name else "   ") + p_name, lambda pn=p_name: self.preset_combo.setCurrentText(pn))

        viz_menu = menu.addMenu("🎛 Equalizer Mode")
        for vm, label in (("MARIO", "🏃 Mario Runner"), ("CONTRA", "🔫 Contra Blaster"), ("BARS", "📊 Cyber Bars + Peaks"), ("WAVE", "🌊 Neon Pulse Wave")):
            viz_menu.addAction(("✓ " if self.viz_mode == vm else "   ") + label, lambda m=vm: self.set_viz_mode(m))

        menu.addSeparator()
        menu.addAction("ℹ Media Information (Ctrl+I)", self.show_media_info)
        menu.addAction("❓ Help & Commands (F1)", self.open_help_center)
        menu.addAction("⚡ About DBCT Live", self.open_about_dialog)
        menu.addAction("🔊 Switch Audio Track", self.cycle_audio_track)
        menu.addAction("💬 Load Subtitle...", self.load_subtitle_dialog)
        menu.addAction("📷 Take Snapshot", self.take_snapshot)
        menu.addAction("📂 Open File...", self.open_files_dialog)
        menu.addSeparator()
        menu.addAction("🗗 Exit Floating Window (P)" if self.is_floating else "🗗 Floating Window / Mini Player (P)", self.toggle_floating)
        menu.addAction("⛶ Exit Fullscreen" if self.is_fullscreen else "⛶ Fullscreen", self.toggle_fullscreen)
        menu.exec(global_pos)

    def open_help_center(self):
        dlg = HelpCenterDialog(
            self.accent_color, self.sec_color,
            self.gpu_name, self.ram_gb, self.hw_tier, self
        )
        dlg.exec()

    def open_about_dialog(self):
        AboutDbctDialog(self.accent_color, self.sec_color, self).exec()

    def set_viz_mode(self, mode: str):
        self.viz_mode = mode
        self.save_theme(self.accent_color, self.sec_color)
        names = {"MARIO": "🏃 Mario Runner", "CONTRA": "🔫 Contra Blaster", "BARS": "📊 Cyber Bars + Peaks", "WAVE": "🌊 Neon Pulse Wave"}
        self.show_osd(f"Equalizer: {names.get(mode, mode)}")

    def cycle_viz_mode(self):
        order = ["MARIO", "CONTRA", "BARS", "WAVE"]
        nxt = order[(order.index(self.viz_mode) + 1) % len(order)] if self.viz_mode in order else "MARIO"
        self.set_viz_mode(nxt)

    def show_media_info(self):
        if self.current_index < 0 or self.current_index >= len(self.playlist):
            QMessageBox.information(self, "Media Information", "Abhi koi local video/audio play nahi ho rahi hai.")
            return
        path = self.playlist[self.current_index]
        size_mb = os.path.getsize(path) / (1024 * 1024) if os.path.isfile(path) else 0
        dur_s = self.player.duration or 0
        length_ms = int(dur_s * 1000) if dur_s > 0 else 0
        dur_str = self.fmt_ms(length_ms) if length_ms > 0 else "Unknown"

        res_str, fps_str = "Audio / Unknown", "-"
        try:
            cap = cv2.VideoCapture(path)
            w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
            h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
            fps = cap.get(cv2.CAP_PROP_FPS)
            cap.release()
            if w > 0 and h > 0:
                res_str = f"{w} x {h}"
            if fps > 0:
                fps_str = f"{fps:.2f} FPS"
        except Exception:
            pass

        tracks = self.player.track_list or []
        audio_tracks = len([t for t in tracks if t.get("type") == "audio"])
        sub_tracks = len([t for t in tracks if t.get("type") == "sub"])
        ai_txt = f"ON ({self._effective_ai_mode()})" if self.ai_enabled else "OFF"
        info = (
            f"File: {os.path.basename(path)}\n"
            f"Path: {path}\n"
            f"Size: {size_mb:.2f} MB\n"
            f"Duration: {dur_str}\n"
            f"Resolution: {res_str}\n"
            f"Frame Rate: {fps_str}\n"
            f"Audio Tracks: {audio_tracks}  |  Subtitle Tracks: {sub_tracks}\n"
            f"Engine: Bundled libmpv + GPU VO ({self.gpu_name} | {self.hw_tier})\n"
            f"AI Upscaler: {ai_txt}"
        )
        QMessageBox.information(self, "ℹ Media Information", info)

    def toggle_yt_mute(self):
        self.yt_muted = not self.yt_muted
        self.yt_page_obj.setAudioMuted(self.yt_muted)
        self.yt_web.page().runJavaScript(f"var v=document.querySelector('video'); if(v) v.muted={str(self.yt_muted).lower()};")
        self.yt_mute_btn.setText("🔇 YT Muted" if self.yt_muted else "🔊 YT Sound")
        self.yt_mute_btn.setObjectName("MenuActive" if self.yt_muted else "")
        self.yt_mute_btn.setStyle(self.yt_mute_btn.style())

    def open_skin_menu(self):
        menu = QMenu(self)
        for name, (ac, sc) in SKIN_PRESETS.items():
            menu.addAction(f"● {name}", lambda a=ac, s=sc: self.save_theme(a, s))
        menu.addSeparator()
        menu.addAction("🎨 Pick Custom Color...", self.pick_custom_skin)
        menu.exec(self.btn_skin.mapToGlobal(self.btn_skin.rect().bottomLeft()))

    def pick_custom_skin(self):
        col = QColorDialog.getColor(QColor(self.accent_color), self, "Choose DBCT Player Accent Color")
        if col.isValid():
            self.save_theme(col.name(), self.sec_color)

    def switch_side_panel(self, idx: int):
        self.switch_main_view(0)
        self.side_stack.setCurrentIndex(idx)
        self.btn_queue.setObjectName("MenuActive" if idx == 0 else "")
        self.btn_video_fx.setObjectName("MenuActive" if idx == 1 else "")
        self.btn_queue.setStyle(self.btn_queue.style())
        self.btn_video_fx.setStyle(self.btn_video_fx.style())

    def switch_main_view(self, idx: int):
        self.main_stack.setCurrentIndex(idx)
        self.btn_yt.setObjectName("MenuActive" if idx == 1 else "")
        self.btn_yt.setStyle(self.btn_yt.style())
        self.aurora_bg.paused = (idx == 1) or self.is_fullscreen
        if idx == 1:
            # Pause UI/visualizer timer so Chromium YouTube runs at full 60-144 FPS with zero UI-thread contention
            self.ui_timer.stop()
            if self._is_mpv_playing():
                self.player.pause = True
            if self.yt_web.url().isEmpty():
                self.yt_web.setUrl(QUrl("https://www.youtube.com"))
        else:
            if not self.ui_timer.isActive():
                self.ui_timer.start()

    def open_files_dialog(self):
        files, _ = QFileDialog.getOpenFileNames(
            self, "Select Video / Audio Files", "",
            "Media Files (*.mp4 *.mkv *.avi *.mov *.webm *.flv *.wmv *.mp3 *.m4a *.wav);;All Files (*.*)"
        )
        if files:
            self.add_files_to_playlist(files)

    def extract_thumb_icon(self, path: str) -> QIcon:
        try:
            cap = open_hw_capture(path)
            total = cap.get(cv2.CAP_PROP_FRAME_COUNT)
            if total > 10:
                cap.set(cv2.CAP_PROP_POS_FRAMES, int(total * 0.12))
            ok, frame = cap.read()
            cap.release()
            if ok and frame is not None:
                rgb = cv2.cvtColor(cv2.resize(frame, (128, 72)), cv2.COLOR_BGR2RGB)
                qimg = QImage(rgb.data, rgb.shape[1], rgb.shape[0], rgb.strides[0], QImage.Format.Format_RGB888).copy()
                return QIcon(QPixmap.fromImage(qimg))
        except Exception:
            pass
        return QIcon()

    def add_files_to_playlist(self, paths: list):
        first_new = len(self.playlist)
        for p in paths:
            if os.path.isfile(p) and p not in self.playlist:
                self.playlist.append(p)
                item = QListWidgetItem(f"{len(self.playlist):02d} // {os.path.basename(p)}")
                icon = self.extract_thumb_icon(p)
                if not icon.isNull():
                    item.setIcon(icon)
                self.playlist_widget.addItem(item)
        if len(self.playlist) > first_new and self.current_index == -1:
            self.play_index(first_new)

    def on_playlist_double_click(self, item: QListWidgetItem):
        self.play_index(self.playlist_widget.row(item))

    def play_index(self, idx: int):
        if idx < 0 or idx >= len(self.playlist):
            return
        self.current_index = idx
        self.playlist_widget.setCurrentRow(idx)
        path = self.playlist[idx]

        self.preview_worker.set_video(path)

        self.player.play(path)
        self.player.pause = False
        self.now_playing_lbl.setText(f"▶ PLAYING: {os.path.basename(path)}")
        self.setWindowTitle(f"DBCT PLAYER v4.0 — {os.path.basename(path)}")
        QTimer.singleShot(350, self.apply_video_adjustments)
        QTimer.singleShot(400, lambda: self.apply_aspect_mode(self.aspect_combo.currentText()))

    def on_preview_frame_ready(self, qimg: QImage, ts: str):
        self.preview_popup.img_lbl.setPixmap(QPixmap.fromImage(qimg))
        self.preview_popup.time_lbl.setText(ts)

    def show_seek_preview(self, permille: int, global_pos: QPoint):
        dur_s = self.player.duration or 0
        if dur_s <= 0:
            return
        target_ms = int((permille / 1000.0) * dur_s * 1000)
        self.preview_popup.time_lbl.setText(self.fmt_ms(target_ms))
        self.preview_popup.move(global_pos.x() - self.preview_popup.width() // 2, global_pos.y() - self.preview_popup.height() - 10)
        self.preview_popup.show()
        self.preview_worker.request_frame(target_ms)

    def on_seek_jump(self, permille: int):
        dur_s = self.player.duration or 0
        if dur_s > 0:
            self.player.seek((permille / 1000.0) * dur_s, reference="absolute")

    def apply_aspect_mode(self, mode: str):
        try:
            self.player["panscan"] = 0.0
            if mode == "Fit: Auto":
                self.player["video-aspect-override"] = "-1"
            elif mode == "Wide 16:9":
                self.player["video-aspect-override"] = "16:9"
            elif mode == "Cinema 21:9":
                self.player["video-aspect-override"] = "21:9"
            elif mode == "Classic 4:3":
                self.player["video-aspect-override"] = "4:3"
            elif mode == "Fill Screen":
                w = max(1, self.video_surface.width())
                h = max(1, self.video_surface.height())
                self.player["video-aspect-override"] = f"{w}:{h}"
            elif mode == "Crop 16:9":
                self.player["video-aspect-override"] = "-1"
                self.player["panscan"] = 1.0
        except Exception:
            pass

    def toggle_play_pause(self):
        if self.main_stack.currentIndex() != 0:
            return
        if self.current_index == -1 and self.playlist:
            self.play_index(0)
            return
        if self.player.eof_reached:
            self.play_index(self.current_index)
            return
        self.player.pause = not bool(self.player.pause)

    def play_next(self):
        if self.playlist:
            self.play_index((self.current_index + 1) % len(self.playlist))

    def play_prev(self):
        if self.playlist:
            self.play_index((self.current_index - 1) % len(self.playlist))

    def seek_relative(self, delta_ms: int):
        if self.main_stack.currentIndex() != 0:
            return
        dur_s = self.player.duration or 0
        if dur_s > 0:
            cur_s = self.player.time_pos or 0.0
            target = max(0.0, min(dur_s, cur_s + (delta_ms / 1000.0)))
            self.player.seek(target, reference="absolute")

    def on_seek_released(self):
        self.is_seeking = False
        self.preview_popup.hide()
        dur_s = self.player.duration or 0
        if dur_s > 0:
            self.player.seek((self.seek_slider.value() / 1000.0) * dur_s, reference="absolute")

    def toggle_local_mute(self):
        self.local_muted = not self.local_muted
        if self.local_muted:
            self.pre_mute_vol = max(10, self.vol_slider.value())
            self.player.mute = True
            self.vol_slider.setValue(0)
            self.local_mute_btn.set_kind("mute")
            self.local_mute_btn.set_active(True, self.accent_color)
            self.float_mute_btn.set_kind("mute")
            self.float_mute_btn.set_active(True, self.accent_color)
            self.show_osd("Muted")
        else:
            self.player.mute = False
            self.vol_slider.setValue(self.pre_mute_vol)
            self.local_mute_btn.set_kind("vol")
            self.local_mute_btn.set_active(False)
            self.float_mute_btn.set_kind("vol")
            self.float_mute_btn.set_active(False)
            self.show_osd(f"Volume: {self.pre_mute_vol}%")

    def toggle_db_boost(self):
        self.db_boost_on = not self.db_boost_on
        self.vol_slider.setValue(150 if self.db_boost_on else 100)
        self.boost_btn.set_active(self.db_boost_on, self.accent_color)

    def toggle_loop(self):
        self.loop_enabled = not self.loop_enabled
        self.loop_btn.set_active(self.loop_enabled, self.accent_color)

    def cycle_audio_track(self):
        tracks = [t for t in (self.player.track_list or []) if t.get("type") == "audio"]
        if len(tracks) <= 1:
            QMessageBox.information(self, "Audio Tracks", "Sirf 1 audio track available hai.")
            return
        ids = [t["id"] for t in tracks if "id" in t]
        cur = self.player.aid
        if ids:
            nxt = ids[(ids.index(cur) + 1) % len(ids)] if cur in ids else ids[0]
            self.player.aid = nxt
            self.show_osd(f"Audio Track #{nxt}")

    def load_subtitle_dialog(self):
        sub, _ = QFileDialog.getOpenFileName(self, "Select Subtitle File", "", "Subtitles (*.srt *.ass *.vtt);;All (*.*)")
        if sub:
            self.player.sub_add(sub)
            self.show_osd(f"Subtitle Loaded: {os.path.basename(sub)}")

    def apply_preset(self, name: str):
        presets = {
            "Normal": (100, 100, 100, 100, 0),
            "Cinema HDR": (118, 98, 122, 112, 0),
            "Crisp Boost": (124, 104, 115, 105, 0),
            "Gaming / Anime": (116, 105, 138, 108, 0),
            "Night Soft": (94, 88, 92, 115, 0),
        }
        c, b, s, g, h = presets.get(name, (100, 100, 100, 100, 0))
        self.sliders["Contrast"].setValue(c)
        self.sliders["Brightness"].setValue(b)
        self.sliders["Saturation"].setValue(s)
        self.sliders["Gamma"].setValue(g)
        self.sliders["Hue"].setValue(h)
        self.apply_video_adjustments()

    def apply_video_adjustments(self):
        try:
            self.player.contrast = max(-100, min(100, self.sliders["Contrast"].value() - 100))
            self.player.brightness = max(-100, min(100, self.sliders["Brightness"].value() - 100))
            self.player.saturation = max(-100, min(100, self.sliders["Saturation"].value() - 100))
            self.player.gamma = max(-100, min(100, self.sliders["Gamma"].value() - 100))
            hue_raw = self.sliders["Hue"].value()
            hue_mpv = int(((hue_raw + 180) % 360 - 180) * (100.0 / 180.0))
            self.player.hue = max(-100, min(100, hue_mpv))
        except Exception:
            pass

    def take_snapshot(self):
        if self.current_index == -1:
            return
        out = os.path.join(SNAPSHOT_DIR, f"DBCT_Snap_{datetime.now().strftime('%Y%m%d_%H%M%S')}.png")
        try:
            self.player.screenshot_to_file(out)
            QMessageBox.information(self, "Snapshot Saved", f"Saved to:\n{out}")
        except Exception as e:
            QMessageBox.warning(self, "Snapshot Failed", str(e))

    def on_video_double_click(self):
        if self.is_floating:
            self.toggle_floating()
        else:
            self.toggle_fullscreen()

    def toggle_floating(self):
        if not self.is_floating:
            if self.is_fullscreen:
                self.toggle_fullscreen()
            self._was_maximized = self.isMaximized()
            if not self._was_maximized:
                self._normal_geometry = self.geometry()
            if self._was_maximized:
                self.setWindowState(Qt.WindowState.WindowNoState)
                self.showNormal()
            self.is_floating = True
            is_yt = (self.main_stack.currentIndex() == 1)
            self.aurora_bg.paused = True
            self.top_bar.setVisible(False)
            self.root_layout.setContentsMargins(0, 0, 0, 0)
            self.root_layout.setSpacing(0)

            if is_yt:
                self.yt_nav.setVisible(False)
                self.yt_dl_bar.setVisible(False)
                self.yt_layout.setContentsMargins(8, 8, 8, 8)
                self.yt_layout.setSpacing(0)
                self.yt_page.setObjectName("YtFloatFrame")
                self.yt_page.setStyleSheet("QWidget#YtFloatFrame { background-color: #020408; border: 1.5px solid #38bdf8; }")
                self.setMouseTracking(True)
                self.centralWidget().setMouseTracking(True)
                self.main_stack.setMouseTracking(True)
                self.yt_page.setMouseTracking(True)
            else:
                self.video_surface.floating_mode = True
                self.side_panel.setVisible(False)
                self.now_playing_lbl.setVisible(False)
                self.controls_bar.setVisible(False)
                self.lp_layout.setSpacing(0)
                self.vh_layout.setContentsMargins(0, 0, 0, 0)
                self.video_hud.set_fullscreen_mode(True)
                self.video_surface.setStyleSheet("background-color: #000000; border: 1px solid #38bdf8; border-radius: 0px;")

            self.setWindowFlags(
                Qt.WindowType.Window
                | Qt.WindowType.FramelessWindowHint
                | Qt.WindowType.WindowStaysOnTopHint
            )
            self.setMinimumSize(260, 146)
            if self._float_geometry is not None:
                target_geo = self._float_geometry
            else:
                screen = QApplication.primaryScreen().availableGeometry()
                w, h = 440, 248
                target_geo = (screen.right() - w - 24, screen.bottom() - h - 24, w, h)
            self.pip_btn.set_active(True, self.accent_color)
            self.float_expand_btn.set_active(True, self.accent_color)
            self.yt_pip_btn.set_active(True, self.accent_color)
            self.yt_float_expand.set_active(True, self.accent_color)
            self.show()
            if isinstance(target_geo, tuple):
                self.setGeometry(*target_geo)
            else:
                self.setGeometry(target_geo)

            if is_yt:
                self.yt_float_bar.show()
                self.yt_float_bar.raise_()
                self.yt_grip.show()
                self.yt_grip.raise_()
            else:
                self.float_controls.show()
                self.float_controls.raise_()
                self.float_grip.show()
                self.float_grip.raise_()
                self.float_hide_timer.start(2500)
                QTimer.singleShot(120, lambda: self.apply_aspect_mode(self.aspect_combo.currentText()))
            self.position_float_overlays()
            QTimer.singleShot(50, self.position_float_overlays)
        else:
            self._float_geometry = self.geometry()
            self.float_hide_timer.stop()
            self.float_controls.hide()
            self.float_grip.hide()
            self.yt_float_bar.hide()
            self.yt_grip.hide()
            self.is_floating = False
            self.video_surface.floating_mode = False
            self.video_surface.setCursor(Qt.CursorShape.ArrowCursor)
            self.setCursor(Qt.CursorShape.ArrowCursor)
            self.setMouseTracking(False)
            self.video_hud.set_fullscreen_mode(False)
            self.aurora_bg.paused = (self.main_stack.currentIndex() == 1)
            self.setWindowFlags(Qt.WindowType.Window)
            self.setMinimumSize(980, 640)
            self.root_layout.setContentsMargins(10, 8, 10, 8)
            self.root_layout.setSpacing(8)
            self.lp_layout.setSpacing(8)
            self.vh_layout.setContentsMargins(10, 10, 10, 10)
            self.video_surface.setStyleSheet("background-color: #020408; border-radius: 6px;")
            self.yt_layout.setContentsMargins(0, 0, 0, 0)
            self.yt_layout.setSpacing(8)
            self.yt_page.setObjectName("")
            self.yt_page.setStyleSheet("")
            self.yt_nav.setVisible(True)
            self.yt_dl_bar.setVisible(True)
            self.top_bar.setVisible(True)
            self.side_panel.setVisible(True)
            self.now_playing_lbl.setVisible(True)
            self.controls_bar.setVisible(True)
            self.pip_btn.set_active(False)
            self.float_expand_btn.set_active(False)
            self.yt_pip_btn.set_active(False)
            self.yt_float_expand.set_active(False)
            if self._was_maximized:
                self.showMaximized()
            else:
                if self._normal_geometry is not None:
                    self.setGeometry(self._normal_geometry)
                self.showNormal()
            self.activateWindow()
            QTimer.singleShot(120, lambda: self.apply_aspect_mode(self.aspect_combo.currentText()))

    def adjust_floating_size(self, delta_w: int):
        if not self.is_floating:
            return
        cur = self.geometry()
        new_w = max(260, min(880, cur.width() + delta_w))
        new_h = max(146, int(round(new_w * 9 / 16)))
        screen = QApplication.primaryScreen().availableGeometry()
        new_x = max(screen.left(), min(cur.right() - new_w + 1, screen.right() - new_w))
        new_y = max(screen.top(), min(cur.bottom() - new_h + 1, screen.bottom() - new_h))
        self.setGeometry(new_x, new_y, new_w, new_h)
        self.position_float_overlays()
        self.float_hide_timer.start(2500)

    def move_floating_window(self, delta: QPoint):
        if self.is_floating:
            self.move(self.pos() + delta)

    def position_float_overlays(self):
        if not self.is_floating:
            return
        if self.main_stack.currentIndex() == 1:
            self.yt_float_bar.adjustSize()
            yw, yh = self.yt_page.width(), self.yt_page.height()
            self.yt_float_bar.move(max(10, yw - self.yt_float_bar.width() - 12), 10)
            self.yt_float_bar.raise_()
            self.yt_grip.move(max(0, yw - 20), max(0, yh - 20))
            self.yt_grip.raise_()
            return
        w, h = self.video_hud.width(), self.video_hud.height()
        self.float_controls.adjustSize()
        fw, fh = self.float_controls.width(), self.float_controls.height()
        self.float_controls.move(max(6, (w - fw) // 2), max(6, h - fh - 10))
        self.float_controls.raise_()
        self.float_grip.move(max(0, w - 18), max(0, h - 18))
        self.float_grip.raise_()

    def _window_resize_edges(self, pos) -> Qt.Edge:
        m = 12
        edges = Qt.Edge(0)
        if pos.x() <= m:
            edges |= Qt.Edge.LeftEdge
        elif pos.x() >= self.width() - m:
            edges |= Qt.Edge.RightEdge
        if pos.y() <= m:
            edges |= Qt.Edge.TopEdge
        elif pos.y() >= self.height() - m:
            edges |= Qt.Edge.BottomEdge
        return edges

    def _apply_edge_cursor(self, widget, edges: Qt.Edge):
        if edges in (Qt.Edge.LeftEdge | Qt.Edge.TopEdge, Qt.Edge.RightEdge | Qt.Edge.BottomEdge):
            cur = Qt.CursorShape.SizeFDiagCursor
        elif edges in (Qt.Edge.RightEdge | Qt.Edge.TopEdge, Qt.Edge.LeftEdge | Qt.Edge.BottomEdge):
            cur = Qt.CursorShape.SizeBDiagCursor
        elif edges & (Qt.Edge.LeftEdge | Qt.Edge.RightEdge):
            cur = Qt.CursorShape.SizeHorCursor
        elif edges & (Qt.Edge.TopEdge | Qt.Edge.BottomEdge):
            cur = Qt.CursorShape.SizeVerCursor
        else:
            cur = Qt.CursorShape.ArrowCursor
        if hasattr(widget, "setCursor"):
            widget.setCursor(cur)

    def eventFilter(self, obj, event):
        if self.is_floating and self.main_stack.currentIndex() == 1:
            et = event.type()
            if et in (QEvent.Type.MouseMove, QEvent.Type.HoverMove, QEvent.Type.MouseButtonPress):
                if hasattr(event, "globalPosition"):
                    gpos = event.globalPosition().toPoint()
                    local = self.mapFromGlobal(gpos)
                    if 0 <= local.x() <= self.width() and 0 <= local.y() <= self.height():
                        edges = self._window_resize_edges(local)
                        if edges:
                            self._apply_edge_cursor(self, edges)
                            if obj is not self:
                                self._apply_edge_cursor(obj, edges)
                            if et == QEvent.Type.MouseButtonPress and event.button() == Qt.MouseButton.LeftButton:
                                wh = self.windowHandle()
                                if wh is not None and wh.startSystemResize(edges):
                                    return True
                        elif obj is self or obj is self.yt_page:
                            self._apply_edge_cursor(self, Qt.Edge(0))
        return super().eventFilter(obj, event)

    def resizeEvent(self, event):
        super().resizeEvent(event)
        if self.is_floating:
            self.position_float_overlays()

    def toggle_fullscreen(self):
        if self.is_floating:
            self.toggle_floating()
        self.is_fullscreen = not self.is_fullscreen
        self.aurora_bg.paused = self.is_fullscreen or (self.main_stack.currentIndex() == 1)
        self.top_bar.setVisible(not self.is_fullscreen)
        self.side_panel.setVisible(not self.is_fullscreen)
        self.now_playing_lbl.setVisible(not self.is_fullscreen)
        self.controls_bar.setVisible(not self.is_fullscreen)
        if self.is_fullscreen:
            self.root_layout.setContentsMargins(0, 0, 0, 0)
            self.root_layout.setSpacing(0)
            self.lp_layout.setSpacing(0)
            self.vh_layout.setContentsMargins(0, 0, 0, 0)
            self.video_hud.set_fullscreen_mode(True)
            self.video_surface.setStyleSheet("background-color: #000000; border-radius: 0px;")
            self.showFullScreen()
            QTimer.singleShot(120, lambda: self.apply_aspect_mode(self.aspect_combo.currentText()))
        else:
            self.fs_hide_timer.stop()
            self.root_layout.setContentsMargins(10, 8, 10, 8)
            self.root_layout.setSpacing(8)
            self.lp_layout.setSpacing(8)
            self.vh_layout.setContentsMargins(10, 10, 10, 10)
            self.video_hud.set_fullscreen_mode(False)
            self.video_surface.setStyleSheet("background-color: #020408; border-radius: 6px;")
            self.showNormal()
            QTimer.singleShot(120, lambda: self.apply_aspect_mode(self.aspect_combo.currentText()))

    def show_osd(self, msg: str):
        self.osd_lbl.setText(msg)
        self.osd_lbl.adjustSize()
        x = max(12, (self.video_hud.width() - self.osd_lbl.width()) // 2)
        y = max(12, (self.video_hud.height() - self.osd_lbl.height()) // 2)
        self.osd_lbl.move(x, y)
        self.osd_lbl.show()
        self.osd_lbl.raise_()
        self.osd_timer.start(1000)

    def on_gesture_brightness(self, delta: int):
        if self.controls_locked:
            return
        sl = self.sliders["Brightness"]
        val = max(sl.minimum(), min(sl.maximum(), sl.value() + delta))
        sl.setValue(val)
        self.show_osd(f"☀ Brightness: {val}%")

    def on_gesture_volume(self, delta: int):
        if self.controls_locked:
            return
        val = max(0, min(150, self.vol_slider.value() + delta))
        self.vol_slider.setValue(val)
        self.show_osd(f"🔊 Volume: {val}%")

    def on_gesture_seek(self, delta_ms: int):
        if self.controls_locked:
            return
        self.seek_relative(delta_ms)
        sec = delta_ms // 1000
        sign = "+" if sec >= 0 else ""
        self.show_osd(f"⏩ Seek {sign}{sec}s")

    def toggle_lock_controls(self):
        self.controls_locked = not self.controls_locked
        self.lock_btn.set_kind("lock" if self.controls_locked else "unlock")
        self.lock_btn.set_active(self.controls_locked, self.accent_color)
        self.show_osd("Gestures Locked" if self.controls_locked else "Gestures Unlocked")

    def on_video_mouse_move(self):
        if self.is_floating:
            self.position_float_overlays()
            self.float_controls.show()
            self.float_controls.raise_()
            self.float_grip.show()
            self.float_grip.raise_()
            self.float_hide_timer.start(2200)
        elif self.is_fullscreen:
            self.controls_bar.setVisible(True)
            self.fs_hide_timer.start(2500)

    def hide_fs_controls(self):
        if self.is_fullscreen and not self.controls_bar.underMouse():
            self.controls_bar.setVisible(False)

    def hide_float_controls(self):
        if self.is_floating and not self.float_controls.underMouse() and not self.float_grip.underMouse():
            self.float_controls.hide()

    def update_playback_ui(self):
        if self.main_stack.currentIndex() != 0:
            return
        playing = self._is_mpv_playing()
        self.play_btn.set_playing(playing)
        self.float_play_btn.set_kind("mini_pause" if playing else "mini_play")
        self.aurora_bg.tick()
        self.viz_main.tick(playing)

        if self.current_index != -1 and self.player.eof_reached:
            if self.loop_enabled:
                self.player.seek(0.0, reference="absolute")
                self.player.pause = False
            elif len(self.playlist) > 1:
                self.play_next()

        dur_s = self.player.duration or 0
        pos_s = self.player.time_pos or 0
        if dur_s > 0 and pos_s >= 0:
            length = int(dur_s * 1000)
            cur = int(pos_s * 1000)
            self.time_lbl.setText(f"{self.fmt_ms(cur)} / {self.fmt_ms(length)}")
            if not self.is_seeking:
                self.seek_slider.setValue(int((cur / length) * 1000))

    @staticmethod
    def fmt_ms(ms: int) -> str:
        s = max(0, ms // 1000)
        m, s = divmod(s, 60)
        h, m = divmod(m, 60)
        return f"{h:d}:{m:02d}:{s:02d}" if h else f"{m:02d}:{s:02d}"

    def start_yt_download(self):
        if self.dl_worker and self.dl_worker.isRunning():
            QMessageBox.information(self, "Busy", "Ek download pehle se chal raha hai.")
            return
        url = self.yt_url_bar.text().strip()
        if "youtube.com" not in url and "youtu.be" not in url:
            QMessageBox.warning(self, "Invalid URL", "Pehle koi YouTube video kholein ya link paste karein.")
            return
        self.dl_btn.setEnabled(False)
        self.dl_progress.setValue(0)
        self.dl_status_lbl.setText("Starting best-quality download...")
        self.dl_worker = YtDownloadWorker(url, DOWNLOAD_DIR, self.quality_combo.currentText())
        self.dl_worker.progress.connect(lambda pct, msg: (self.dl_progress.setValue(pct), self.dl_status_lbl.setText(msg)))
        self.dl_worker.finished_ok.connect(self.on_yt_download_done)
        self.dl_worker.start()

    def on_yt_download_done(self, ok: bool, msg: str, file_path: str):
        self.dl_btn.setEnabled(True)
        self.dl_status_lbl.setText(msg)
        if ok and file_path and os.path.isfile(file_path):
            self.dl_progress.setValue(100)
            self.add_files_to_playlist([file_path])
            ans = QMessageBox.question(
                self, "Download Complete",
                f"{msg}\n\nKya ise abhi DBCT Player me play karein?",
                QMessageBox.StandardButton.Yes | QMessageBox.StandardButton.No
            )
            if ans == QMessageBox.StandardButton.Yes:
                self.switch_main_view(0)
                self.play_index(self.playlist.index(file_path))
        elif not ok:
            QMessageBox.warning(self, "Download Failed", msg)

    def closeEvent(self, event):
        self.hide()
        try:
            self.preview_popup.hide()
            self.ui_timer.stop()
            self.fs_hide_timer.stop()
            self.float_hide_timer.stop()
        except Exception:
            pass
        try:
            self.preview_worker.stop()
        except Exception:
            pass
        try:
            if self.dl_worker and self.dl_worker.isRunning():
                self.dl_worker.terminate()
        except Exception:
            pass
        try:
            self.yt_web.stop()
            self.yt_web.setUrl(QUrl("about:blank"))
            self.yt_page_obj.deleteLater()
            self.yt_web.deleteLater()
            self.yt_profile.deleteLater()
        except Exception:
            pass
        t = threading.Thread(target=lambda: self.player.terminate(), daemon=True)
        t.start()
        t.join(timeout=0.18)
        try:
            import psutil
            me = psutil.Process(os.getpid())
            for ch in me.children(recursive=True):
                try:
                    ch.kill()
                except Exception:
                    pass
        except Exception:
            pass
        event.accept()
        os._exit(0)


def main():
    app = QApplication(sys.argv)
    ico = os.path.join(os.path.dirname(os.path.abspath(__file__)), "dbct_player.ico")
    win = DBCTPlayerWindow()
    try:
        from dbct_splash import DBCTSplash
        sp = DBCTSplash(
            brand_name="DBCT LIVE",
            app_name="DBCT PLAYER PRO",
            tagline="OFFICIAL APP BY DBCT LIVE",
            logo_path=ico if os.path.exists(ico) else None,
            min_duration=1.8,
            max_duration=2.6,
        )
        sp.show()
        sp.set_status("Initializing hardware video engine...", 0.35)
        sp.finish("Ready — Enjoy 4K/8K Playback!")
        sp.done.connect(lambda: (win.show(), win.raise_(), win.activateWindow()))
    except Exception:
        win.show()
    sys.exit(app.exec())


if __name__ == "__main__":
    main()
