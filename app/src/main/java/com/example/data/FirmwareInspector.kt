package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.FirmwareImageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object FirmwareInspector {

    suspend fun inspectUri(context: Context, uri: Uri): Result<FirmwareImageInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "firmware.bin"
            var reportedSize = -1L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            val sha256 = MessageDigest.getInstance("SHA-256")
            val md5 = MessageDigest.getInstance("MD5")
            val headerBytes = ByteArray(4096)
            var headerCaptured = 0
            var actualSize = 0L

            resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    if (headerCaptured < headerBytes.size) {
                        val toCopy = minOf(read, headerBytes.size - headerCaptured)
                        System.arraycopy(buffer, 0, headerBytes, headerCaptured, toCopy)
                        headerCaptured += toCopy
                    }
                    sha256.update(buffer, 0, read)
                    md5.update(buffer, 0, read)
                    actualSize += read
                }
            } ?: error("Unable to open selected file stream.")

            val finalSize = if (actualSize > 0L) actualSize else maxOf(0L, reportedSize)
            val previewLen = minOf(64, headerCaptured)
            val hexPreview = (0 until previewLen).joinToString(" ") { idx ->
                "%02X".format(headerBytes[idx])
            }
            val asciiPreview = buildString {
                for (idx in 0 until previewLen) {
                    val b = headerBytes[idx].toInt() and 0xFF
                    append(if (b in 32..126) b.toChar() else '.')
                }
            }

            val headerSlice = headerBytes.copyOf(headerCaptured)
            val signatures = detectSignatures(headerSlice)
            val formatLabel = determineFormatLabel(headerSlice, signatures)
            val warnings = buildWarnings(displayName, finalSize, signatures)

            FirmwareImageInfo(
                uriString = uri.toString(),
                fileName = displayName,
                sizeBytes = finalSize,
                sha256 = sha256.digest().joinToString("") { "%02x".format(it) },
                md5 = md5.digest().joinToString("") { "%02x".format(it) },
                detectedFormat = formatLabel,
                magicHexPreview = hexPreview.ifEmpty { "Empty file" },
                asciiHeaderPreview = asciiPreview.ifEmpty { "—" },
                detectedSignatures = signatures,
                isSizeSanityOk = finalSize in (1024L * 1024L)..(256L * 1024L * 1024L),
                warnings = warnings
            )
        }
    }

    private fun detectSignatures(header: ByteArray): List<String> {
        val found = mutableListOf<String>()
        if (header.size >= 4) {
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF

            if (b0 == 0x27 && b1 == 0x05 && b2 == 0x19 && b3 == 0x56) {
                found += "U-Boot uImage (27051956)"
            }
            if ((b0 == 0x68 && b1 == 0x73 && b2 == 0x71 && b3 == 0x73) ||
                (b0 == 0x73 && b1 == 0x71 && b2 == 0x73 && b3 == 0x68)
            ) {
                found += "SquashFS Filesystem"
            }
            if (b0 == 0x55 && b1 == 0x42 && b2 == 0x49 && b3 == 0x23) {
                found += "UBI NAND Image (UBI#)"
            }
            if (b0 == 0x48 && b1 == 0x44 && b2 == 0x52 && b3 == 0x30) {
                found += "TRX Firmware Header (HDR0)"
            }
            if ((b0 == 0x19 && b1 == 0x85) || (b0 == 0x85 && b1 == 0x19)) {
                found += "JFFS2 Partition"
            }
        }

        val asciiWindow = buildString(header.size) {
            for (byte in header) {
                val c = byte.toInt() and 0xFF
                append(if (c in 32..126) c.toChar() else ' ')
            }
        }
        listOf("HG6245", "FiberHome", "RP2", "Linux", "UBoot", "BRA", "BR_").forEach { token ->
            if (asciiWindow.contains(token, ignoreCase = true)) {
                found += "String match: $token"
            }
        }

        return found.distinct()
    }

    private fun determineFormatLabel(header: ByteArray, signatures: List<String>): String {
        if (signatures.isNotEmpty()) {
            return signatures.first()
        }
        if (header.size >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
            return "ZIP Archive (Extract .bin first)"
        }
        return "Raw Binary / Vendor Packed Image"
    }

    private fun buildWarnings(fileName: String, sizeBytes: Long, signatures: List<String>): List<String> {
        val warnings = mutableListOf<String>()
        if (!fileName.lowercase().endsWith(".bin") && !fileName.lowercase().endsWith(".img")) {
            warnings += "File extension is not .bin or .img. Verify this is an extracted HG6245D firmware image."
        }
        if (signatures.any { it.startsWith("ZIP Archive") }) {
            warnings += "File starts with PK (ZIP). Extract the inner .bin file before serving to the ONT."
        }
        if (sizeBytes < 1024L * 1024L) {
            warnings += "File is under 1 MB. Usually HG6245D full/rootfs firmware images are 16 MB–64 MB; confirm if this is only a bootloader or partial MTD image."
        } else if (sizeBytes > 256L * 1024L * 1024L) {
            warnings += "File exceeds 256 MB, which is larger than typical HG6245D SPI/NAND flash layouts."
        }
        return warnings
    }
}
