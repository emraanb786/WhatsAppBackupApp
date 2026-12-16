package com.example.wabackuppro

import android.os.Environment
import android.os.StatFs
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WhatsAppAccount(val name: String, val path: File)

object BackupManager {

    private val backupFolder = File(Environment.getExternalStorageDirectory(), "MyWABackups")

    // Scan all installed WhatsApp & Business accounts (including clones/dual)
    fun detectAccounts(): List<WhatsAppAccount> {
        val list = mutableListOf<WhatsAppAccount>()

        val paths = listOf(
            // Regular WhatsApp Main
            "Regular WhatsApp (Main)" to File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp"),
            "Regular WhatsApp (Legacy)" to File(Environment.getExternalStorageDirectory(), "WhatsApp"),
            // Regular WhatsApp Dual / Clone (User 999 / 10)
            "Regular WhatsApp (Dual App)" to File("/storage/emulated/999/Android/media/com.whatsapp/WhatsApp"),
            "Regular WhatsApp (Dual Samsung)" to File("/storage/emulated/10/Android/media/com.whatsapp/WhatsApp"),

            // WhatsApp Business Main
            "Business WhatsApp (Main)" to File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp.w4b/WhatsApp Business"),
            // Business WhatsApp Dual / Clone
            "Business WhatsApp (Dual App)" to File("/storage/emulated/999/Android/media/com.whatsapp.w4b/WhatsApp Business"),
            "Business WhatsApp (Dual Samsung)" to File("/storage/emulated/10/Android/media/com.whatsapp.w4b/WhatsApp Business")
        )

        for ((name, folder) in paths) {
            if (folder.exists() && folder.canRead()) {
                list.add(WhatsAppAccount(name, folder))
            }
        }

        // If list is empty, add default path so user is never blocked
        if (list.isEmpty()) {
            list.add(WhatsAppAccount("All WhatsApp Data", File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp")))
        }

        return list
    }

    fun calculateSize(folder: File): Long {
        var size: Long = 0
        val files = folder.listFiles() ?: return 0
        for (file in files) {
            size += if (file.isDirectory) calculateSize(file) else file.length()
        }
        return size
    }

    fun getFreeSpace(): Long {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        return stat.availableBlocksLong * stat.blockSizeLong
    }

    fun performBackup(account: WhatsAppAccount, excludeVideos: Boolean): Boolean {
        if (!backupFolder.exists()) backupFolder.mkdirs()

        val safeName = account.name.replace(" ", "_").replace("(", "").replace(")", "")
        val zipFile = File(backupFolder, "${safeName}_Backup.zip")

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

    fun performRestore(account: WhatsAppAccount): Boolean {
        val safeName = account.name.replace(" ", "_").replace("(", "").replace(")", "")
        val zipFile = File(backupFolder, "${safeName}_Backup.zip")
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
                // If user chose to exclude videos, skip WhatsApp Video directories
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
