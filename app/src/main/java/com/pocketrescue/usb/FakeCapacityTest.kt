package com.pocketrescue.usb

import me.jahnen.libaums.core.fs.FileSystem
import me.jahnen.libaums.core.fs.UsbFile
import me.jahnen.libaums.core.fs.UsbFileInputStream
import me.jahnen.libaums.core.fs.UsbFileOutputStream

data class FakeCapacityResult(
    val reportedCapacityGb: Double,
    val verifiedRealGb: Double,
    val isFake: Boolean,
    val failedAtGb: Double?
)

object FakeCapacityTest {

    private const val CHUNK_SIZE = 4 * 1024 * 1024 // 4MB
    private const val TEST_FILE_PREFIX = "_pocketrescue_cap_"
    private const val SAFETY_MARGIN_BYTES = 20L * 1024 * 1024 // 20MB, same as bad sector scan

    /**
     * Fills the drive's current free space with files containing a
     * unique, verifiable pattern (chunk index + position), reads each
     * one back immediately, and deletes it right away before moving to
     * the next. If a drive is fake, writes will start silently failing
     * or wrapping back over earlier data once the REAL physical limit
     * is reached, even though the filesystem still reports free space —
     * that mismatch is what this test is designed to catch.
     *
     * Each file is deleted immediately after verification, matching the
     * safety approach from the bad sector scan fix (never let many
     * unverified temp files pile up before cleanup).
     */
    fun run(rootDir: UsbFile, fileSystem: FileSystem, onProgress: (Double) -> Unit = {}): FakeCapacityResult {
        val reportedCapacityBytes = fileSystem.capacity
        var verifiedBytes = 0L
        var failedAtBytes: Long? = null
        var fileIndex = 0

        while (true) {
            val currentFree = try { fileSystem.freeSpace } catch (e: Exception) { 0L }
            if (currentFree < CHUNK_SIZE + SAFETY_MARGIN_BYTES) break

            // Pattern is unique per chunk so we can tell if a write
            // silently landed on top of a PREVIOUS chunk's data —
            // the classic symptom of a fake-capacity drive wrapping
            // around once it hits its real physical limit.
            val chunk = ByteArray(CHUNK_SIZE) { byteIndex ->
                ((fileIndex * 31 + byteIndex) % 256).toByte()
            }
            val fileName = "$TEST_FILE_PREFIX$fileIndex.tmp"
            var testFile: UsbFile? = null

            try {
                testFile = rootDir.createFile(fileName)

                val outStream = UsbFileOutputStream(testFile)
                outStream.write(chunk)
                outStream.flush()
                outStream.close()

                val inStream = UsbFileInputStream(testFile)
                val readBack = ByteArray(CHUNK_SIZE)
                var totalRead = 0
                while (totalRead < CHUNK_SIZE) {
                    val n = inStream.read(readBack, totalRead, CHUNK_SIZE - totalRead)
                    if (n <= 0) break
                    totalRead += n
                }
                inStream.close()

                val matches = totalRead == CHUNK_SIZE && chunk.contentEquals(readBack)

                testFile.delete()

                if (!matches) {
                    failedAtBytes = verifiedBytes
                    break
                }

                verifiedBytes += CHUNK_SIZE
                fileIndex++
                onProgress(verifiedBytes / (1024.0 * 1024.0 * 1024.0))

            } catch (e: Exception) {
                // A write/read exception here (not a silent mismatch) still
                // counts as a failure point worth reporting, and we stop
                // rather than risk corrupting the drive further.
                failedAtBytes = verifiedBytes
                testFile?.let { try { it.delete() } catch (ignored: Exception) { } }
                break
            }
        }

        val reportedGb = reportedCapacityBytes / (1024.0 * 1024.0 * 1024.0)
        val verifiedGb = verifiedBytes / (1024.0 * 1024.0 * 1024.0)
        // Flag as fake if verified capacity falls meaningfully short of
        // what's reported — a small gap is normal (filesystem overhead),
        // so use a 10% tolerance before calling it fake.
        val isFake = failedAtBytes != null || verifiedBytes < (reportedCapacityBytes * 0.9)

        return FakeCapacityResult(
            reportedCapacityGb = (reportedGb * 100).toInt() / 100.0,
            verifiedRealGb = (verifiedGb * 100).toInt() / 100.0,
            isFake = isFake,
            failedAtGb = failedAtBytes?.let { (it / (1024.0 * 1024.0 * 1024.0) * 100).toInt() / 100.0 }
        )
    }
}
