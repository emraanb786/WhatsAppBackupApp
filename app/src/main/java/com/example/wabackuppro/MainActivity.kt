package com.example.wabackuppro

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBackupNow: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        checkPermissions()

        val rgSchedule = findViewById<RadioGroup>(R.id.rgSchedule)
        val btnSetSchedule = findViewById<Button>(R.id.btnSetSchedule)
        btnBackupNow = findViewById(R.id.btnBackupNow)
        val btnRestore = findViewById<Button>(R.id.btnRestore)
        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)

        btnSetSchedule.setOnClickListener {
            val days: Long = when (rgSchedule.checkedRadioButtonId) {
                R.id.rbDaily -> 1
                R.id.rbWeekly -> 7
                R.id.rbMonthly -> 30
                else -> 1
            }
            scheduleBackup(days)
            Toast.makeText(this, "Schedule Set: Har $days din baad auto-backup hoga", Toast.LENGTH_SHORT).show()
            tvStatus.text = "Status: Auto-backup active (Every $days days)"
        }

        btnBackupNow.setOnClickListener {
            tvStatus.text = "Status: 12GB Backup ban raha hai, mobile use na karein..."
            progressBar.visibility = View.VISIBLE
            btnBackupNow.isEnabled = false

            Thread {
                val success = BackupManager.performBackup()
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnBackupNow.isEnabled = true
                    if (success) {
                        tvStatus.text = "Status: Backup Mukammal! Folder: /MyWABackups"
                        Toast.makeText(this, "Backup 100% Kamyab raha!", Toast.LENGTH_LONG).show()
                    } else {
                        tvStatus.text = "Status: Backup Fail! Storage memory check karein."
                        Toast.makeText(this, "Backup Fail!", Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }

        btnRestore.setOnClickListener {
            tvStatus.text = "Status: Data restore ho raha hai..."
            progressBar.visibility = View.VISIBLE

            Thread {
                val success = BackupManager.performRestore()
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    if (success) {
                        tvStatus.text = "Status: Restore complete! Ab WhatsApp open karein."
                        Toast.makeText(this, "Restore Mukammal!", Toast.LENGTH_LONG).show()
                    } else {
                        tvStatus.text = "Status: Restore fail. Backup file nahi mili."
                    }
                }
            }.start()
        }
    }

    private fun scheduleBackup(intervalDays: Long) {
        val backupRequest = PeriodicWorkRequestBuilder<BackupWorker>(intervalDays, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "WABackupTask",
            ExistingPeriodicWorkPolicy.UPDATE,
            backupRequest
        )
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
        }
    }
}
