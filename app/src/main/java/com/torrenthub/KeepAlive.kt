package com.torrenthub
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build

class KeepAlive : Service() {
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("th", "TorrentHub", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "th").setContentTitle("TorrentHub berjalan")
            .setSmallIcon(android.R.drawable.stat_sys_download).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(1, n)
        return START_STICKY
    }
}
