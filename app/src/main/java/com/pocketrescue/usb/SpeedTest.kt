package com.pocketrescue.usb

import me.jahnen.libaums.core.fs.UsbFile
import me.jahnen.libaums.core.fs.UsbFileInputStream
import me.jahnen.libaums.core.fs.UsbFileOutputStream
import kotlin.math.roundToInt

data class SpeedTestResult(
    val writeSpeedMbps: Double,
    val readSpeedMbps: Double,
    val rating: String
)

object SpeedTest {

    private const val TEST_FILE_NAME = "_pocketrescue_speedtest.tmp"
    private const val CHUNK_SIZE = 4 * 1024 * 1024 // 4MB chunks
    private const val TEST_FILE_SIZE_MB = 200

    /**
     * Writes a 200MB file in 4MB chunks, measures write speed,
     * reads it back and measures read speed, then deletes it.
     * Run this from a background thread/coroutine, never the main thread.
     */
    fun run(rootDir: UsbFile): SpeedTestResult {
        // Clean up any leftover file from a previous failed run
        rootDir.listFiles().firstOrNull { it.name == TEST_FILE_NAME }?.delete()

        val testFile = rootDir.createFile(TEST_FILE_NAME)
        val totalBytes = TEST_FILE_SIZE_MB * 1024L * 1024L
        testFile.length = totalBytes // pre-set length, per libaums' own efficiency guidance

        val chunk = ByteArray(CHUNK_SIZE) { (it % 256).toByte() }
        var written = 0L

        val writeStart = System.nanoTime()
        val outStream = UsbFileOutputStream(testFile)
        while (written < totalBytes) {
            val remaining = (totalBytes - written).coerceAtMost(CHUNK_SIZE.toLong()).toInt()
            outStream.write(chunk, 0, remaining)
            written += remaining
        }
        outStream.flush()
        outStream.close()
        val writeEnd = System.nanoTime()

        val writeSeconds = (writeEnd - writeStart) / 1_000_000_000.0
        val writeSpeedMbps = TEST_FILE_SIZE_MB / writeSeconds

        var readBytes = 0L
        val readStart = System.nanoTime()
        val inStream = UsbFileInputStream(testFile)
        val buffer = ByteArray(CHUNK_SIZE)
        while (true) {
            val n = inStream.read(buffer)
            if (n <= 0) break
            readBytes += n
        }
        inStream.close()
        val readEnd = System.nanoTime()

        val readSeconds = (readEnd - readStart) / 1_000_000_000.0
        val readSpeedMbps = (readBytes / (1024.0 * 1024.0)) / readSeconds

        testFile.delete()

        val rating = when {
            readSpeedMbps >= 60 -> "Fast (USB 3.0-class)"
            readSpeedMbps >= 15 -> "Normal (USB 2.0-class)"
            else -> "Slow (check cable/adapter or drive health)"
        }

        return SpeedTestResult(
            writeSpeedMbps = writeSpeedMbps.roundTo2(),
            readSpeedMbps = readSpeedMbps.roundTo2(),
            rating = rating
        )
    }

    private fun Double.roundTo2(): Double {
        val factor = 100.0
        return (this * factor).roundToInt() / factor
    }
}
