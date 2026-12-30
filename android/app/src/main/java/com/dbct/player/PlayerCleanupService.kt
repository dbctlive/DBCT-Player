package com.dbct.player

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Process

/**
 * Lightweight cleanup service (stopWithTask="true").
 * Guarantees zero leftover RAM / background playback when the user closes
 * or swipes DBCT Player away from Recents.
 */
class PlayerCleanupService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (PlayerRuntime.activeDownloadCount > 0) {
            // Keep process alive solely until active background yt-dlp download finishes
            super.onTaskRemoved(rootIntent)
            return
        }
        PlayerRuntime.shutdownAll()
        stopSelf()
        super.onTaskRemoved(rootIntent)
        Process.killProcess(Process.myPid())
    }

    override fun onDestroy() {
        PlayerRuntime.shutdownAll()
        super.onDestroy()
    }
}
