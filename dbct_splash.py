"""
DBCT Unity-Style Startup Branding Splash (Reusable PyQt6 Component)
Plays a crisp ~1.8-2.4s Obsidian True-Black animation while the app
initializes & optimizes for the user's PC / connected phone or tablet.
Click anywhere or press Esc to skip immediately.
"""
from __future__ import annotations

import math
import time
from pathlib import Path

from PyQt6.QtCore import QPointF, QRectF, Qt, QTimer, pyqtSignal
from PyQt6.QtGui import (
    QColor,
    QFont,
    QIcon,
    QLinearGradient,
    QPainter,
    QPainterPath,
    QPen,
    QPixmap,
    QRadialGradient,
)
from PyQt6.QtWidgets import QWidget


def _ease_out_cubic(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 1.0 - (1.0 - t) ** 3


def _ease_in_out(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return t * t * (3.0 - 2.0 * t)


class DBCTSplash(QWidget):
    """Frameless antialiased Unity-style DBCT branding intro overlay."""
    done = pyqtSignal()

    def __init__(
        self,
        app_name: str = "MOBILE CAST PRO v2.2",
        brand_name: str = "DBCT LIVE",
        tagline: str = "OFFICIAL APP BY DBCT LIVE",
        logo_path: str | Path | None = None,
        min_duration: float = 1.9,
        max_duration: float = 3.2,
    ):
        super().__init__(None)
        self.app_name = app_name
        self.brand_name = brand_name
        self.tagline = tagline
        self.min_duration = min_duration
        self.max_duration = max_duration
        self._status = "Initializing & optimizing for your device..."
        self._progress = 0.08
        self._ready_to_close = False
        self._closing = False
        self._close_started = 0.0
        self._start = time.monotonic()

        self._logo = QPixmap()
        if logo_path and Path(logo_path).exists():
            lp = Path(logo_path)
            if lp.suffix.lower() == ".ico":
                self._logo = QIcon(str(lp)).pixmap(256, 256)
            else:
                self._logo = QPixmap(str(lp))

        self.setWindowFlags(
            Qt.WindowType.FramelessWindowHint
            | Qt.WindowType.WindowStaysOnTopHint
            | Qt.WindowType.SplashScreen
        )
        self.setAttribute(Qt.WidgetAttribute.WA_TranslucentBackground, True)
        self.setFixedSize(620, 360)
        self._center_on_screen()

        self._timer = QTimer(self)
        self._timer.setInterval(16)  # ~60 FPS smooth easing
        self._timer.timeout.connect(self._tick)
        self._timer.start()

    def _center_on_screen(self):
        scr = self.screen()
        if scr is not None:
            geo = scr.availableGeometry()
            self.move(geo.center().x() - self.width() // 2, geo.center().y() - self.height() // 2)

    def set_status(self, text: str, progress: float | None = None):
        self._status = text
        if progress is not None:
            self._progress = max(self._progress, min(1.0, progress))
        self.update()

    def finish(self, final_text: str | None = None):
        """Signal that background init/device optimization completed."""
        if final_text:
            self._status = final_text
        self._progress = 1.0
        self._ready_to_close = True

    def _begin_fade(self):
        if not self._closing:
            self._closing = True
            self._close_started = time.monotonic()

    def mousePressEvent(self, _event):
        self._begin_fade()

    def keyPressEvent(self, event):
        if event.key() in (Qt.Key.Key_Escape, Qt.Key.Key_Space, Qt.Key.Key_Return):
            self._begin_fade()

    def _tick(self):
        elapsed = time.monotonic() - self._start
        if not self._closing:
            # Auto-creep progress gracefully while scanning
            target = 0.92 if not self._ready_to_close else 1.0
            creep = _ease_out_cubic(elapsed / max(0.5, self.min_duration)) * 0.88
            self._progress = max(self._progress, min(target, creep))
            if (self._ready_to_close and elapsed >= self.min_duration) or elapsed >= self.max_duration:
                self._progress = 1.0
                self._begin_fade()
        else:
            fade_t = (time.monotonic() - self._close_started) / 0.34
            if fade_t >= 1.0:
                self._timer.stop()
                self.hide()
                self.done.emit()
                return
        self.update()

    def paintEvent(self, _event):
        now = time.monotonic()
        elapsed = now - self._start
        fade_alpha = 1.0
        if self._closing:
            fade_alpha = max(0.0, 1.0 - _ease_in_out((now - self._close_started) / 0.34))
        elif elapsed < 0.28:
            fade_alpha = _ease_out_cubic(elapsed / 0.28)

        p = QPainter(self)
        p.setRenderHint(QPainter.RenderHint.Antialiasing, True)
        p.setRenderHint(QPainter.RenderHint.SmoothPixmapTransform, True)
        p.setOpacity(fade_alpha)

        w, h = float(self.width()), float(self.height())
        card = QRectF(8, 8, w - 16, h - 16)

        # Clip rounded Obsidian True-Black studio plate
        clip = QPainterPath()
        clip.addRoundedRect(card, 22, 22)
        p.save()
        p.setClipPath(clip)

        # True-black base + subtle emerald-cyan ambient glow
        bg = QLinearGradient(0, 0, w, h)
        bg.setColorAt(0.0, QColor("#040507"))
        bg.setColorAt(0.5, QColor("#080b10"))
        bg.setColorAt(1.0, QColor("#05090a"))
        p.fillRect(card, bg)

        cx, cy = w / 2.0, h / 2.0 - 46.0
        halo = QRadialGradient(QPointF(cx, cy), 175.0)
        pulse = 0.20 + 0.06 * math.sin(elapsed * 3.4)
        halo.setColorAt(0.0, QColor(16, 185, 129, int(255 * pulse)))
        halo.setColorAt(0.45, QColor(6, 182, 212, int(255 * pulse * 0.42)))
        halo.setColorAt(1.0, QColor(4, 5, 7, 0))
        p.fillRect(card, halo)

        # Subtle scanning light sheen across card (Unity / cinematic reveal!)
        sheen_pos = -0.3 + (elapsed * 0.55) % 1.8
        sx = card.left() + card.width() * sheen_pos
        sheen = QLinearGradient(sx - 90, 0, sx + 90, h * 0.5)
        sheen.setColorAt(0.0, QColor(255, 255, 255, 0))
        sheen.setColorAt(0.5, QColor(52, 211, 153, 14))
        sheen.setColorAt(1.0, QColor(255, 255, 255, 0))
        p.fillRect(card, sheen)

        # Orbital Unity-style segmented progress rings around logo
        ring_r = 62.0
        ring_rect = QRectF(cx - ring_r, cy - ring_r, ring_r * 2, ring_r * 2)
        p.setPen(QPen(QColor(255, 255, 255, 18), 2.0))
        p.setBrush(Qt.BrushStyle.NoBrush)
        p.drawEllipse(ring_rect)

        sweep_deg = int(((elapsed * 210.0) % 360.0) * 16)
        arc_pen = QPen(QColor("#10b981"), 3.0, Qt.PenStyle.SolidLine, Qt.PenCapStyle.RoundCap)
        p.setPen(arc_pen)
        p.drawArc(ring_rect, -sweep_deg, 110 * 16)

        outer_r = 72.0
        outer_rect = QRectF(cx - outer_r, cy - outer_r, outer_r * 2, outer_r * 2)
        arc_pen2 = QPen(QColor(34, 211, 238, 120), 1.5, Qt.PenStyle.SolidLine, Qt.PenCapStyle.RoundCap)
        p.setPen(arc_pen2)
        p.drawArc(outer_rect, int(((elapsed * -130.0) % 360.0) * 16), 75 * 16)

        # Logo icon with gentle ease-out zoom-in
        scale_t = _ease_out_cubic(elapsed / 0.65)
        logo_sz = 84.0 * (0.80 + 0.20 * scale_t)
        logo_rect = QRectF(cx - logo_sz / 2, cy - logo_sz / 2, logo_sz, logo_sz)
        if not self._logo.isNull():
            lclip = QPainterPath()
            lclip.addRoundedRect(logo_rect, 20, 20)
            p.save()
            p.setClipPath(lclip)
            p.drawPixmap(logo_rect.toRect(), self._logo)
            p.restore()
        else:
            p.setPen(Qt.PenStyle.NoPen)
            p.setBrush(QColor("#10b981"))
            p.drawRoundedRect(logo_rect, 20, 20)
            f_fb = QFont("Segoe UI", 22, QFont.Weight.Black)
            p.setFont(f_fb)
            p.setPen(QColor("#04130f"))
            p.drawText(logo_rect, Qt.AlignmentFlag.AlignCenter, "D")

        # Kinetic DBCT brand wordmark + app name + tagline
        text_t = _ease_out_cubic((elapsed - 0.18) / 0.6)
        p.save()
        p.setOpacity(fade_alpha * text_t)
        y_off = (1.0 - text_t) * 10.0

        f_brand = QFont("Segoe UI", 26, QFont.Weight.Black)
        f_brand.setLetterSpacing(QFont.SpacingType.AbsoluteSpacing, 5.5)
        p.setFont(f_brand)
        p.setPen(QColor("#fafafa"))
        p.drawText(QRectF(0, cy + 84 + y_off, w, 40), Qt.AlignmentFlag.AlignCenter, self.brand_name)

        f_app = QFont("Segoe UI", 10, QFont.Weight.Bold)
        f_app.setLetterSpacing(QFont.SpacingType.AbsoluteSpacing, 2.2)
        p.setFont(f_app)
        p.setPen(QColor("#34d399"))
        p.drawText(QRectF(0, cy + 124 + y_off, w, 20), Qt.AlignmentFlag.AlignCenter, self.app_name)

        f_tag = QFont("Segoe UI", 8, QFont.Weight.Bold)
        f_tag.setLetterSpacing(QFont.SpacingType.AbsoluteSpacing, 1.8)
        p.setFont(f_tag)
        p.setPen(QColor("#71717a"))
        p.drawText(QRectF(0, cy + 145 + y_off, w, 16), Qt.AlignmentFlag.AlignCenter, self.tagline)
        p.restore()

        # Thin bottom live optimization progress bar + status text
        bar_w = w - 120.0
        bar_x = 60.0
        bar_y = h - 42.0
        p.setPen(Qt.PenStyle.NoPen)
        p.setBrush(QColor(255, 255, 255, 22))
        p.drawRoundedRect(QRectF(bar_x, bar_y, bar_w, 3.0), 1.5, 1.5)

        fill_w = max(8.0, bar_w * self._progress)
        fg = QLinearGradient(bar_x, 0, bar_x + bar_w, 0)
        fg.setColorAt(0.0, QColor("#10b981"))
        fg.setColorAt(1.0, QColor("#22d3ee"))
        p.setBrush(fg)
        p.drawRoundedRect(QRectF(bar_x, bar_y, fill_w, 3.0), 1.5, 1.5)

        f_st = QFont("Segoe UI", 8, QFont.Weight.DemiBold)
        p.setFont(f_st)
        p.setPen(QColor("#a1a1aa"))
        p.drawText(QRectF(bar_x, bar_y + 7, bar_w, 16), Qt.AlignmentFlag.AlignCenter, self._status)

        # Tiny subtle skip hint in top-right
        f_sk = QFont("Segoe UI", 7)
        p.setFont(f_sk)
        p.setPen(QColor(161, 161, 170, 110))
        p.drawText(QRectF(w - 92, 18, 70, 14), Qt.AlignmentFlag.AlignRight, "Click to skip")

        p.restore()

        # Crisp outer hairline border
        p.setPen(QPen(QColor("#1e293b"), 1.2))
        p.setBrush(Qt.BrushStyle.NoBrush)
        p.drawRoundedRect(card, 22, 22)
        p.end()
