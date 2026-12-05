package com.bekroid.android.vm

import android.content.Context
import android.os.StatFs
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Installs the verified ARM64 Bekroid PC OS payload into app-private storage.
 *
 * The kernel and baseline root disk are versioned and treated as immutable.
 * The writable machine disk is created only once and is never replaced by an
 * app update, so the guest's files survive future Bekroid APK updates.
 */
object BekroidGuestInstaller {
    data class GuestFiles(
        val kernel: File,
        val rootDisk: File,
        val sourceCommit: String
    )

    @Throws(IOException::class)
    fun ensureInstalled(context: Context, profileName: String = "Bekroid PC"): GuestFiles {
        val manifestText = context.assets.open("pc-os/manifest.json").bufferedReader().use { it.readText() }
        val manifest = try {
            JSONObject(manifestText)
        } catch (error: Exception) {
            throw IOException("Bekroid PC OS manifest is invalid.", error)
        }

        if (manifest.optInt("schema_version", -1) != 1 ||
            manifest.optString("product") != "Bekroid PC OS" ||
            manifest.optString("architecture") != "aarch64") {
            throw IOException("This Bekroid PC OS package is not a supported ARM64 guest.")
        }

        val sourceCommit = manifest.optString("source_commit")
        if (!sourceCommit.matches(Regex("[a-fA-F0-9]{40}"))) {
            throw IOException("Bekroid PC OS package has an invalid build identifier.")
        }

        val kernelInfo = manifest.optJSONObject("kernel")
            ?: throw IOException("Bekroid PC OS kernel information is missing.")
        val diskInfo = manifest.optJSONObject("root_disk")
            ?: throw IOException("Bekroid PC OS root-disk information is missing.")

        val kernelAsset = checkedAssetName(kernelInfo.optString("asset"), "Image.gzip")
        val diskAsset = checkedAssetName(diskInfo.optString("asset"), "rootfs.ext4.gzip")
        val kernelSize = checkedSize(kernelInfo.optLong("size_bytes", -1L), "kernel")
        val diskSize = checkedSize(diskInfo.optLong("size_bytes", -1L), "root disk")
        val kernelHash = checkedHash(kernelInfo.optString("sha256"), "kernel")
        val diskHash = checkedHash(diskInfo.optString("sha256"), "root disk")

        val baseDirectory = File(context.filesDir, "bekroid-pc-os/versions/$sourceCommit")
        val kernelFile = File(baseDirectory, "Image")
        val baseDiskFile = File(baseDirectory, "rootfs.ext4")
        val safeProfile = profileName.replace(Regex("[^A-Za-z0-9 _-]"), "_").trim().take(32).ifBlank { "Bekroid PC" }
        val profileDirectory = safeProfile.replace(Regex("\\s+"), "-")
        val machineDirectory = File(context.filesDir, "bekroid-pc-os/machines/$profileDirectory")
        val writableDisk = File(machineDirectory, "rootfs.ext4")

        val extractionBytes =
            (if (isVerified(kernelFile, kernelSize, kernelHash)) 0L else kernelSize) +
            (if (isVerified(baseDiskFile, diskSize, diskHash)) 0L else diskSize)
        val workingDiskBytes = if (writableDisk.exists()) 0L else diskSize
        val requiredBytes = extractionBytes + workingDiskBytes + (16L * 1024L * 1024L)
        val availableBytes = StatFs(context.filesDir.absolutePath).availableBytes
        if (availableBytes < requiredBytes) {
            throw IOException(
                "Bekroid needs ${formatBytes(requiredBytes)} free to prepare PC Mode, " +
                    "but only ${formatBytes(availableBytes)} is available."
            )
        }

        installGzipAsset(context, "pc-os/$kernelAsset", kernelFile, kernelSize, kernelHash)
        installGzipAsset(context, "pc-os/$diskAsset", baseDiskFile, diskSize, diskHash)

        if (!machineDirectory.exists() && !machineDirectory.mkdirs()) {
            throw IOException("Bekroid could not create its private PC OS machine folder.")
        }
        if (!writableDisk.exists()) {
            copyAtomically(baseDiskFile, writableDisk)
        } else if (!writableDisk.isFile || writableDisk.length() < diskSize) {
            throw IOException(
                "The existing Bekroid PC OS disk is smaller than the original image. " +
                    "It was not replaced, to protect any existing guest data."
            )
        }

        return GuestFiles(kernelFile, writableDisk, sourceCommit)
    }

    private fun checkedAssetName(value: String, expected: String): String {
        if (value != expected) {
            throw IOException("Bekroid PC OS package contains an unexpected asset name.")
        }
        return value
    }

    private fun checkedSize(value: Long, label: String): Long {
        if (value <= 0L || value > 1024L * 1024L * 1024L) {
            throw IOException("Bekroid PC OS $label size is invalid.")
        }
        return value
    }

    private fun checkedHash(value: String, label: String): String {
        if (!value.matches(Regex("[a-fA-F0-9]{64}"))) {
            throw IOException("Bekroid PC OS $label checksum is invalid.")
        }
        return value.lowercase(Locale.ROOT)
    }

    private fun isVerified(file: File, expectedSize: Long, expectedHash: String): Boolean {
        return file.isFile && file.length() == expectedSize &&
            sha256(file).equals(expectedHash, ignoreCase = true)
    }

    @Throws(IOException::class)
    private fun installGzipAsset(
        context: Context,
        assetPath: String,
        destination: File,
        expectedSize: Long,
        expectedHash: String
    ) {
        if (isVerified(destination, expectedSize, expectedHash)) return
        val parent = destination.parentFile
        if (parent == null || (!parent.exists() && !parent.mkdirs())) {
            throw IOException("Bekroid could not create a private PC OS folder.")
        }

        val temporary = File(parent, destination.name + ".installing")
        if (temporary.exists() && !temporary.delete()) {
            throw IOException("Bekroid could not clear an interrupted PC OS installation.")
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var written = 0L
        try {
            GZIPInputStream(context.assets.open(assetPath)).use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        if (written > expectedSize) {
                            throw IOException("Bekroid PC OS $assetPath is larger than its manifest.")
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
        } catch (error: Exception) {
            temporary.delete()
            if (error is IOException) throw error
            throw IOException("Bekroid could not extract $assetPath.", error)
        }

        val actualHash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        if (written != expectedSize || !actualHash.equals(expectedHash, ignoreCase = true)) {
            temporary.delete()
            throw IOException("Bekroid PC OS $assetPath failed its size or SHA-256 check.")
        }

        if (destination.exists() && !destination.delete()) {
            temporary.delete()
            throw IOException("Bekroid could not replace an invalid cached PC OS image.")
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Bekroid could not finish installing the PC OS image.")
        }
    }

    @Throws(IOException::class)
    private fun copyAtomically(source: File, destination: File) {
        val temporary = File(destination.parentFile, destination.name + ".creating")
        if (temporary.exists() && !temporary.delete()) {
            throw IOException("Bekroid could not clear an interrupted guest-disk copy.")
        }
        try {
            FileInputStream(source).use { input ->
                FileOutputStream(temporary).use { output ->
                    input.copyTo(output, 64 * 1024)
                    output.fd.sync()
                }
            }
        } catch (error: Exception) {
            temporary.delete()
            if (error is IOException) throw error
            throw IOException("Bekroid could not create the writable PC OS disk.", error)
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw IOException("Bekroid could not finish creating the writable PC OS disk.")
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun formatBytes(value: Long): String {
        if (value < 1024L) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var size = value.toDouble()
        var unit = -1
        while (size >= 1024.0 && unit < units.lastIndex) {
            size /= 1024.0
            unit++
        }
        return String.format(Locale.ROOT, "%.1f %s", size, units[unit])
    }
}
