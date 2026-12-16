package com.example.wabackuppro

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val accounts = BackupManager.detectAccounts()
        val destinations = BackupManager.getAvailableDestinations(applicationContext)
        if (destinations.isEmpty()) return Result.failure()

        // Default to first destination (SD Card if available, else Internal)
        val targetFolder = destinations.last().folder
        var allSuccess = true

        for (account in accounts) {
            val success = BackupManager.performBackup(account, targetFolder, excludeVideos = true)
            if (!success) {
                allSuccess = false
            }
        }

        return if (allSuccess) Result.success() else Result.retry()
    }
}
