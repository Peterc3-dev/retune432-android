package com.retune432.app.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ConversionResult(
    val inputName: String,
    val outputPath: String?,
    val status: Status,
    val message: String,
    val durationMs: Long
) {
    enum class Status { SUCCESS, SKIPPED, FAILED }
}

object AudioConverter {

    /** 432/440 pitch ratio — shifts A440 down to A432 (~31.77 cents) */
    const val RATIO = 432.0 / 440.0

    val SUPPORTED_EXTENSIONS = setOf("mp3", "flac", "wav", "ogg", "aac", "m4a")

    private fun getOutputDir(): File {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Retune432"
        )
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex >= 0) {
                return cursor.getString(nameIndex)
            }
        }
        return uri.lastPathSegment
    }

    fun getExtension(filename: String): String {
        return filename.substringAfterLast('.', "").lowercase()
    }

    fun isSupported(filename: String): Boolean {
        return getExtension(filename) in SUPPORTED_EXTENSIONS
    }

    suspend fun convert(context: Context, uri: Uri): ConversionResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val fileName = getFileName(context, uri) ?: "unknown"
        val extension = getExtension(fileName)

        if (!isSupported(fileName)) {
            return@withContext ConversionResult(
                fileName, null, ConversionResult.Status.SKIPPED,
                "Unsupported format: $extension",
                System.currentTimeMillis() - startTime
            )
        }

        val outputDir = getOutputDir()
        val outputFile = File(outputDir, fileName)

        if (outputFile.exists()) {
            return@withContext ConversionResult(
                fileName, outputFile.absolutePath, ConversionResult.Status.SKIPPED,
                "Already exists in Retune432/",
                System.currentTimeMillis() - startTime
            )
        }

        // Register input URI with ffmpeg-kit so it can read content:// URIs
        val inputPath = FFmpegKitConfig.getSafParameterForRead(context, uri)
        val tempFile = File(context.cacheDir, "retune432_temp_$fileName")

        try {
            // Try primary method: rubberband pitch shift (best quality)
            val result = tryRubberband(inputPath, tempFile.absolutePath, extension)

            if (result) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
                return@withContext ConversionResult(
                    fileName, outputFile.absolutePath, ConversionResult.Status.SUCCESS,
                    "Converted (rubberband)",
                    System.currentTimeMillis() - startTime
                )
            }

            // Fallback: asetrate + aresample
            val sampleRate = probeSampleRate(inputPath)
            if (sampleRate != null) {
                val fallbackResult = tryAsetrate(inputPath, tempFile.absolutePath, extension, sampleRate)
                if (fallbackResult) {
                    tempFile.copyTo(outputFile, overwrite = true)
                    tempFile.delete()
                    return@withContext ConversionResult(
                        fileName, outputFile.absolutePath, ConversionResult.Status.SUCCESS,
                        "Converted (asetrate fallback)",
                        System.currentTimeMillis() - startTime
                    )
                }
            }

            tempFile.delete()
            return@withContext ConversionResult(
                fileName, null, ConversionResult.Status.FAILED,
                "Both conversion methods failed",
                System.currentTimeMillis() - startTime
            )
        } catch (e: Exception) {
            tempFile.delete()
            return@withContext ConversionResult(
                fileName, null, ConversionResult.Status.FAILED,
                "Error: ${e.message}",
                System.currentTimeMillis() - startTime
            )
        }
    }

    private fun getCodecArgs(extension: String): List<String> {
        return when (extension) {
            "mp3" -> listOf("-codec:a", "libmp3lame", "-q:a", "2")
            "flac" -> listOf("-codec:a", "flac")
            "wav" -> listOf("-codec:a", "pcm_s16le")
            "ogg" -> listOf("-codec:a", "libvorbis", "-q:a", "6")
            "aac", "m4a" -> listOf("-codec:a", "aac", "-b:a", "256k")
            else -> emptyList()
        }
    }

    private fun tryRubberband(inputPath: String, outputPath: String, extension: String): Boolean {
        val codecArgs = getCodecArgs(extension).joinToString(" ")
        val cmd = "-y -i $inputPath -af rubberband=pitch=$RATIO " +
                "-map_metadata 0 -id3v2_version 3 $codecArgs $outputPath"

        val session = FFmpegKit.execute(cmd)
        return ReturnCode.isSuccess(session.returnCode)
    }

    private fun tryAsetrate(
        inputPath: String,
        outputPath: String,
        extension: String,
        sampleRate: Int
    ): Boolean {
        val newRate = (sampleRate * RATIO).toInt()
        val codecArgs = getCodecArgs(extension).joinToString(" ")
        val cmd = "-y -i $inputPath -af asetrate=$newRate,aresample=$sampleRate " +
                "-map_metadata 0 -id3v2_version 3 $codecArgs $outputPath"

        val session = FFmpegKit.execute(cmd)
        return ReturnCode.isSuccess(session.returnCode)
    }

    private fun probeSampleRate(inputPath: String): Int? {
        val session = FFprobeKit.execute(
            "-v quiet -print_format json -show_streams $inputPath"
        )
        if (!ReturnCode.isSuccess(session.returnCode)) return null

        return try {
            val output = session.output
            // Parse sample_rate from JSON output
            val regex = """"sample_rate"\s*:\s*"(\d+)"""".toRegex()
            regex.find(output)?.groupValues?.get(1)?.toIntOrNull()
        } catch (_: Exception) {
            null
        }
    }
}
