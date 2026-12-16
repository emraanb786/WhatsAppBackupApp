package com.example.wabackuppro

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val accounts = BackupManager.detectAccounts()
        var allSuccess = true

        for (account in accounts) {
            val success = BackupManager.performBackup(account, excludeVideos = false)
            if (!success) {
                allSuccess = false
            }
        }

        return if (allSuccess) Result.success() else Result.retry()
    }
}
