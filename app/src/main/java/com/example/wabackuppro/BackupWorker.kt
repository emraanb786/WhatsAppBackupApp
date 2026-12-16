package com.example.wabackuppro

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val isSuccessful = BackupManager.performBackup()
        return if (isSuccessful) Result.success() else Result.retry()
    }
}
