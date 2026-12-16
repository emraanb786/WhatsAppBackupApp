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
import com.google.android.material.switchmaterial.SwitchMaterial
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBackupNow: Button
    private lateinit var spTargetAccount: Spinner
    private lateinit var switchExcludeVideos: SwitchMaterial
    private lateinit var tvWhatsAppSize: TextView
    private lateinit var tvFreeSpace: TextView

    private var accounts: List<WhatsAppAccount> = emptyList()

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
        spTargetAccount = findViewById(R.id.spTargetAccount)
        switchExcludeVideos = findViewById(R.id.switchExcludeVideos)
        tvWhatsAppSize = findViewById(R.id.tvWhatsAppSize)
        tvFreeSpace = findViewById(R.id.tvFreeSpace)

        loadDashboardData()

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
            if (accounts.isEmpty()) {
                Toast.makeText(this, "Koi WhatsApp account nahi mila!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedAccount = accounts[spTargetAccount.selectedItemPosition]
            val excludeVideos = switchExcludeVideos.isChecked

            tvStatus.text = "Status: Backing up ${selectedAccount.name}..."
            progressBar.visibility = View.VISIBLE
            btnBackupNow.isEnabled = false

            Thread {
                val success = BackupManager.performBackup(selectedAccount, excludeVideos)
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnBackupNow.isEnabled = true
                    if (success) {
                        tvStatus.text = "Status: ${selectedAccount.name} Backup Mukammal! (/MyWABackups)"
                        Toast.makeText(this, "Backup 100% Kamyab raha!", Toast.LENGTH_LONG).show()
                        loadDashboardData()
                    } else {
                        tvStatus.text = "Status: Backup Fail! Storage ya permission check karein."
                        Toast.makeText(this, "Backup Fail!", Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }

        btnRestore.setOnClickListener {
            if (accounts.isEmpty()) return@setOnClickListener
            val selectedAccount = accounts[spTargetAccount.selectedItemPosition]

            tvStatus.text = "Status: Restoring ${selectedAccount.name}..."
            progressBar.visibility = View.VISIBLE

            Thread {
                val success = BackupManager.performRestore(selectedAccount)
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    if (success) {
                        tvStatus.text = "Status: ${selectedAccount.name} restored! Ab WhatsApp khol kar verify karein."
                        Toast.makeText(this, "Restore Mukammal!", Toast.LENGTH_LONG).show()
                    } else {
                        tvStatus.text = "Status: Restore fail. Backup file nahi mili."
                    }
                }
            }.start()
        }
    }

    private fun loadDashboardData() {
        Thread {
            accounts = BackupManager.detectAccounts()
            val accountNames = accounts.map { it.name }

            var totalBytes: Long = 0
            for (acc in accounts) {
                totalBytes += BackupManager.calculateSize(acc.path)
            }
            val freeBytes = BackupManager.getFreeSpace()

            runOnUiThread {
                val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, accountNames)
                spTargetAccount.adapter = adapter

                tvWhatsAppSize.text = String.format("%.2f GB", totalBytes / (1024.0 * 1024.0 * 1024.0))
                tvFreeSpace.text = String.format("%.2f GB Free", freeBytes / (1024.0 * 1024.0 * 1024.0))
            }
        }.start()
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
