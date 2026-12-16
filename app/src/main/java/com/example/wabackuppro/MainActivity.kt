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
import androidx.core.content.FileProvider
import androidx.work.*
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBackupNow: Button
    private lateinit var spTargetAccount: Spinner
    private lateinit var spDestination: Spinner
    private lateinit var switchExcludeVideos: SwitchMaterial
    private lateinit var tvWhatsAppSize: TextView
    private lateinit var tvFreeSpace: TextView
    private lateinit var tvLastBackupInfo: TextView
    private lateinit var btnShareBackup: Button

    private var accounts: List<WhatsAppAccount> = emptyList()
    private var destinations: List<StorageDestination> = emptyList()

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
        spDestination = findViewById(R.id.spDestination)
        switchExcludeVideos = findViewById(R.id.switchExcludeVideos)
        tvWhatsAppSize = findViewById(R.id.tvWhatsAppSize)
        tvFreeSpace = findViewById(R.id.tvFreeSpace)
        tvLastBackupInfo = findViewById(R.id.tvLastBackupInfo)
        btnShareBackup = findViewById(R.id.btnShareBackup)

        loadDashboardData()

        spDestination.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (destinations.isNotEmpty()) {
                    val dest = destinations[position]
                    tvFreeSpace.text = String.format("%.2f GB Free", dest.freeSpaceGb)
                    updateLastBackupCard(dest.folder)
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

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
            if (accounts.isEmpty() || destinations.isEmpty()) {
                Toast.makeText(this, "Account ya Storage Destination nahi mili!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedAccount = accounts[spTargetAccount.selectedItemPosition]
            val selectedDest = destinations[spDestination.selectedItemPosition]
            val excludeVideos = switchExcludeVideos.isChecked

            tvStatus.text = "Status: Backing up ${selectedAccount.name} to ${selectedDest.name}..."
            progressBar.visibility = View.VISIBLE
            btnBackupNow.isEnabled = false

            Thread {
                val success = BackupManager.performBackup(selectedAccount, selectedDest.folder, excludeVideos)
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnBackupNow.isEnabled = true
                    if (success) {
                        tvStatus.text = "Status: Backup Mukammal in ${selectedDest.name}!"
                        Toast.makeText(this, "Backup 100% Kamyab raha!", Toast.LENGTH_LONG).show()
                        loadDashboardData()
                        updateLastBackupCard(selectedDest.folder)
                    } else {
                        tvStatus.text = "Status: Backup Fail! Memory ya Permission check karein."
                        Toast.makeText(this, "Backup Fail!", Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }

        btnRestore.setOnClickListener {
            if (accounts.isEmpty() || destinations.isEmpty()) return@setOnClickListener
            val selectedAccount = accounts[spTargetAccount.selectedItemPosition]
            val selectedDest = destinations[spDestination.selectedItemPosition]

            tvStatus.text = "Status: Restoring from ${selectedDest.name}..."
            progressBar.visibility = View.VISIBLE

            Thread {
                val success = BackupManager.performRestore(selectedAccount, selectedDest.folder)
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    if (success) {
                        tvStatus.text = "Status: ${selectedAccount.name} restored! Ab WhatsApp open karein."
                        Toast.makeText(this, "Restore Mukammal!", Toast.LENGTH_LONG).show()
                    } else {
                        tvStatus.text = "Status: Restore fail. Backup file nahi mili."
                    }
                }
            }.start()
        }

        btnShareBackup.setOnClickListener {
            if (destinations.isEmpty()) return@setOnClickListener
            val selectedDest = destinations[spDestination.selectedItemPosition]
            val files = selectedDest.folder.listFiles()?.filter { it.extension == "zip" }

            if (files.isNullOrEmpty()) {
                Toast.makeText(this, "Koi backup file nahi mili share karne ke liye!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val latestFile = files.maxByOrNull { it.lastModified() } ?: return@setOnClickListener
            shareFile(latestFile)
        }
    }

    private fun updateLastBackupCard(folder: File) {
        val files = folder.listFiles()?.filter { it.extension == "zip" }
        if (!files.isNullOrEmpty()) {
            val latest = files.maxByOrNull { it.lastModified() }!!
            val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(latest.lastModified()))
            val sizeMb = latest.length() / (1024.0 * 1024.0)
            tvLastBackupInfo.text = "File: ${latest.name}\nSize: ${String.format("%.1f MB", sizeMb)} • Date: $date"
            btnShareBackup.isEnabled = true
        } else {
            tvLastBackupInfo.text = "Is folder mein abhi tak koi backup nahi mila."
            btnShareBackup.isEnabled = false
        }
    }

    private fun shareFile(file: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share WhatsApp Backup Via:"))
    }

    private fun loadDashboardData() {
        Thread {
            accounts = BackupManager.detectAccounts()
            destinations = BackupManager.getAvailableDestinations(this)

            var totalBytes: Long = 0
            for (acc in accounts) {
                totalBytes += BackupManager.calculateSize(acc.path)
            }

            runOnUiThread {
                val accountNames = accounts.map { it.name }
                spTargetAccount.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, accountNames)

                val destNames = destinations.map { "${it.name} (${String.format("%.1f", it.freeSpaceGb)} GB Free)" }
                spDestination.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, destNames)

                tvWhatsAppSize.text = String.format("%.2f GB", totalBytes / (1024.0 * 1024.0 * 1024.0))
                if (destinations.isNotEmpty()) {
                    tvFreeSpace.text = String.format("%.2f GB Free", destinations[0].freeSpaceGb)
                    updateLastBackupCard(destinations[0].folder)
                }
            }
        }.start()
    }

    private fun scheduleBackup(intervalDays: Long) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val backupRequest = PeriodicWorkRequestBuilder<BackupWorker>(intervalDays, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()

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
