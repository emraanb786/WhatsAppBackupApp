package com.example.wabackuppro

import android.os.Environment
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupManager {

    private fun getWhatsAppFolder(): File {
        val modernPath = File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp")
        val legacyPath = File(Environment.getExternalStorageDirectory(), "WhatsApp")
        return if (modernPath.exists()) modernPath else legacyPath
    }

    private fun getBackupFolder(): File {
        val folder = File(Environment.getExternalStorageDirectory(), "MyWABackups")
        if (!folder.exists()) {
            folder.mkdirs()
        }
        return folder
    }

    fun performBackup(): Boolean {
        val sourceFolder = getWhatsAppFolder()
        if (!sourceFolder.exists()) return false

        val zipFile = File(getBackupFolder(), "WhatsApp_Full_Backup.zip")
        return try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                zipFiles(sourceFolder, sourceFolder.absolutePath, zos)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun performRestore(): Boolean {
        val zipFile = File(getBackupFolder(), "WhatsApp_Full_Backup.zip")
        if (!zipFile.exists()) return false

        val targetDir = File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp")
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        return try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val file = File(targetDir, entry.name)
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

    private fun zipFiles(rootFolder: File, sourcePath: String, zos: ZipOutputStream) {
        val files = rootFolder.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                zipFiles(file, sourcePath, zos)
            } else {
                val entryName = file.absolutePath.substring(sourcePath.length + 1)
                val zipEntry = ZipEntry(entryName)
                zos.putNextEntry(zipEntry)
                FileInputStream(file).use { input -> input.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }
}
