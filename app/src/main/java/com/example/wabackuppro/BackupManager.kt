package com.example.wabackuppro

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WhatsAppAccount(val name: String, val path: File)
data class StorageDestination(val name: String, val folder: File, val freeSpaceGb: Double)

object BackupManager {

    // Scan all installed WhatsApp & Business accounts
    fun detectAccounts(): List<WhatsAppAccount> {
        val list = mutableListOf<WhatsAppAccount>()

        val paths = listOf(
            "Business WhatsApp (Main)" to File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp.w4b/WhatsApp Business"),
            "Business WhatsApp (Dual/Clone)" to File("/storage/emulated/999/Android/media/com.whatsapp.w4b/WhatsApp Business"),
            "Regular WhatsApp (Main)" to File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp"),
            "Regular WhatsApp (Dual/Clone)" to File("/storage/emulated/999/Android/media/com.whatsapp/WhatsApp"),
            "Regular WhatsApp (Legacy)" to File(Environment.getExternalStorageDirectory(), "WhatsApp")
        )

        for ((name, folder) in paths) {
            if (folder.exists() && folder.canRead()) {
                list.add(WhatsAppAccount(name, folder))
            }
        }

        if (list.isEmpty()) {
            list.add(WhatsAppAccount("WhatsApp Main", File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp")))
        }

        return list
    }

    // Detect Internal Storage AND External SD Card
    fun getAvailableDestinations(context: Context): List<StorageDestination> {
        val destinations = mutableListOf<StorageDestination>()

        // 1. Internal Storage
        val internalDir = File(Environment.getExternalStorageDirectory(), "MyWABackups")
        val internalFree = getFolderFreeSpace(Environment.getExternalStorageDirectory())
        destinations.add(StorageDestination("📱 Phone Internal Storage", internalDir, internalFree))

        // 2. Scan for Removable SD Card
        val externalDirs = ContextCompat.getExternalFilesDirs(context, null)
        for (dir in externalDirs) {
            if (dir != null && Environment.isExternalStorageRemovable(dir)) {
                // Extract root SD card path (e.g. /storage/0000-0000/)
                val parts = dir.absolutePath.split("/Android")
                if (parts.isNotEmpty()) {
                    val sdRoot = File(parts[0])
                    val sdBackupDir = File(sdRoot, "MyWABackups")
                    val sdFree = getFolderFreeSpace(sdRoot)
                    destinations.add(StorageDestination("💾 Memory Card (SD Card)", sdBackupDir, sdFree))
                    break
                }
            }
        }

        return destinations
    }

    fun getFolderFreeSpace(dir: File): Double {
        return try {
            val stat = StatFs(dir.path)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        } catch (e: Exception) {
            0.0
        }
    }

    fun calculateSize(folder: File): Long {
        var size: Long = 0
        val files = folder.listFiles() ?: return 0
        for (file in files) {
            size += if (file.isDirectory) calculateSize(file) else file.length()
        }
        return size
    }

    fun performBackup(account: WhatsAppAccount, targetFolder: File, excludeVideos: Boolean): Boolean {
        if (!targetFolder.exists()) {
            targetFolder.mkdirs()
        }

        val safeName = account.name.replace(" ", "_").replace("(", "").replace(")", "").replace("/", "_")
        val zipFile = File(targetFolder, "${safeName}_Backup.zip")

        return try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                zipFiles(account.path, account.path.absolutePath, zos, excludeVideos)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun performRestore(account: WhatsAppAccount, sourceFolder: File): Boolean {
        val safeName = account.name.replace(" ", "_").replace("(", "").replace(")", "").replace("/", "_")
        val zipFile = File(sourceFolder, "${safeName}_Backup.zip")
        if (!zipFile.exists()) return false

        return try {
            if (!account.path.exists()) account.path.mkdirs()
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val file = File(account.path, entry.name)
                    if (entry.isDirectory) {
                        file.mkdirs()
                    } else {
                        file.parentFile?.mkdirs()
                        FileOutputStream(file).use { output -> zis.copyTo(output) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun zipFiles(rootFolder: File, sourcePath: String, zos: ZipOutputStream, excludeVideos: Boolean) {
        val files = rootFolder.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                if (excludeVideos && file.name.contains("Video", ignoreCase = true)) {
                    continue
                }
                zipFiles(file, sourcePath, zos, excludeVideos)
            } else {
                if (excludeVideos && (file.name.endsWith(".mp4", true) || file.name.endsWith(".mkv", true))) {
                    continue
                }
                val entryName = file.absolutePath.substring(sourcePath.length + 1)
                val zipEntry = ZipEntry(entryName)
                zos.putNextEntry(zipEntry)
                FileInputStream(file).use { input -> input.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }
}
