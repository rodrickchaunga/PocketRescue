package com.pocketrescue.usb

import me.jahnen.libaums.core.fs.UsbFile
import me.jahnen.libaums.core.fs.UsbFileInputStream
import me.jahnen.libaums.core.fs.UsbFileOutputStream

data class BadSectorScanResult(
    val filesScanned: Int,
    val badFiles: List<String>, // file paths that threw read errors
    val usedSpaceBytesScanned: Long,
    val freeSpaceBytesScanned: Long,
    val freeSpaceErrors: Int,
    val healthPercent: Int
)

object BadSectorScan {

    private const val CHUNK_SIZE = 4 * 1024 * 1024 // 4MB
    private const val FREE_SPACE_TEST_FILE_PREFIX = "_pocketrescue_scan_"

    /**
     * Two passes, both read-only from the user's perspective:
     * 1. Reads every existing file fully — any read exception marks that file as bad.
     * 2. Fills current free space with throwaway data, reads it back checking for
     *    mismatches, then deletes it — this exercises the unused blocks without
     *    touching any of the user's real files.
     *
     * This avoids relying on libaums's internal raw block-device API, which isn't
     * reliably documented for this library version — safer to stick to the
     * confirmed-working file I/O layer.
     */
    fun run(rootDir: UsbFile, onProgress: (String) -> Unit = {}): BadSectorScanResult {
        val badFiles = mutableListOf<String>()
        var filesScanned = 0
        var usedBytesScanned = 0L

        fun scanDir(dir: UsbFile, path: String) {
            for (file in dir.listFiles()) {
                if (file.name.startsWith(FREE_SPACE_TEST_FILE_PREFIX)) continue // skip our own leftovers
                val fullPath = "$path/${file.name}"
                if (file.isDirectory) {
                    scanDir(file, fullPath)
                } else {
                    onProgress("Reading $fullPath")
                    try {
                        val inStream = UsbFileInputStream(file)
                        val buffer = ByteArray(CHUNK_SIZE)
                        var bytesThisFile = 0L
                        while (true) {
                            val n = inStream.read(buffer)
                            if (n <= 0) break
                            bytesThisFile += n
                        }
                        inStream.close()
                        usedBytesScanned += bytesThisFile
                        filesScanned++
                    } catch (e: Exception) {
                        badFiles.add(fullPath)
                    }
                }
            }
        }

        scanDir(rootDir, "")

        // Pass 2: fill free space with verified test data, read back, clean up.
        var freeBytesScanned = 0L
        var freeSpaceErrors = 0
        val testFiles = mutableListOf<UsbFile>()
        try {
            var fileIndex = 0
            val maxFreeSpaceToTest = 2_000L * 1024 * 1024 // cap at 2GB to keep scan time reasonable
            while (freeBytesScanned < maxFreeSpaceToTest) {
                val chunk = ByteArray(CHUNK_SIZE) { ((it + fileIndex) % 256).toByte() }
                val fileName = "$FREE_SPACE_TEST_FILE_PREFIX$fileIndex.tmp"
                onProgress("Testing free space, chunk $fileIndex")

                val testFile = try {
                    rootDir.createFile(fileName)
                } catch (e: Exception) {
                    break // drive is full — stop here, this is expected, not an error
                }
                testFiles.add(testFile)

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

                if (totalRead != CHUNK_SIZE || !chunk.contentEquals(readBack)) {
                    freeSpaceErrors++
                }

                freeBytesScanned += CHUNK_SIZE
                fileIndex++
            }
        } finally {
            // Always clean up test files, even if something above threw
            testFiles.forEach { try { it.delete() } catch (e: Exception) { } }
        }

        val totalIssues = badFiles.size + freeSpaceErrors
                val totalChecks = (filesScanned.toLong() + (freeBytesScanned / CHUNK_SIZE)).coerceAtLeast(1)
        val healthPercent = (100 - (totalIssues * 100L / totalChecks)).toInt().coerceIn(0, 100)

        return BadSectorScanResult(
            filesScanned = filesScanned,
            badFiles = badFiles,
            usedSpaceBytesScanned = usedBytesScanned,
            freeSpaceBytesScanned = freeBytesScanned,
            freeSpaceErrors = freeSpaceErrors,
            healthPercent = healthPercent
        )
    }
}
