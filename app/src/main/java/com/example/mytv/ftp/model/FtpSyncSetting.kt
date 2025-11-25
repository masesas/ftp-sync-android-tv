package com.example.mytv.ftp.model

data class FtpSyncSetting(
    var dir: String,
    var lastDownloadDateStr: String,
    var isAutoSync: Boolean = false,
    var syncMinutes: Int = 15
) {
    fun clone(
        dir: String? = null,
        lastDownloadDateStr: String? = null,
        isAutoSync: Boolean? = null,
        syncMinutes: Int? = null
    ): FtpSyncSetting {
        return FtpSyncSetting(
            dir = dir ?: this.dir,
            lastDownloadDateStr = lastDownloadDateStr ?: this.lastDownloadDateStr,
            isAutoSync = isAutoSync ?: this.isAutoSync,
            syncMinutes = syncMinutes ?: this.syncMinutes
        )
    }
}
