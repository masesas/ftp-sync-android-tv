package com.example.mytv.ftp.model

sealed class SyncResult {
    object Success : SyncResult()
    data class Failure(val message: String) : SyncResult()
    object ValidationFailure : SyncResult()
    object AlreadyScheduled : SyncResult()
}