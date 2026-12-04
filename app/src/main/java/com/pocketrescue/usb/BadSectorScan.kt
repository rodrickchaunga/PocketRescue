package com.pocketrescue.usb

import me.jahnen.libaums.core.fs.UsbFile
import me.jahnen.libaums.core.fs.UsbFileInputStream
import me.jahnen.libaums.core.fs.UsbFileOutputStream

data class BadSectorScanResult(
    val filesScanned: Int,
    val badFiles: List<String>,
    val usedSpaceBytesScanned: Long,
    val freeSpaceBytesScanned: Long,
    val freeSpaceErrors: Int,
    val healthPercent: Int
)

object BadSectorScan {

    private const val CHUNK_SIZE = 4 * 1024 * 1024 // 4MB
    private const val FREE_SPACE_TEST_FILE_PREFIX = "_pocketrescue_scan_"
    // Stop testing free space with margin left, instead of trying to hit
    // the drive exactly full — that edge case is what risked a corrupted
    // partial write (and the LOST.DIR recovery we saw).
    private const val SAFETY_MARGIN_BYTES = 20L * 1024 * 1024 // 20MB

        fun run(rootDir: UsbFile, fileSystem: me.jahnen.libaums.core.fs.FileSystem, onProgress: (String) -> Unit = {}): BadSectorScanResult {
        val badFiles = mutableListOf<String>()
        var filesScanned = 0
        var usedBytesScanned = 0L

        fun scanDir(dir: UsbFile, path: String) {
            for (file in dir.listFiles()) {
                if (file.name.startsWith(FREE_SPACE_TEST_FILE_PREFIX)) continue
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

        var freeBytesScanned = 0L
        var freeSpaceErrors = 0
        val testFiles = mutableListOf<UsbFile>()
        try {
            var fileIndex = 0
            val maxFreeSpaceToTest = 2_000L * 1024 * 1024 // cap at 2GB

            while (freeBytesScanned < maxFreeSpaceToTest) {
                // Check real remaining free space each loop, and stop with
                // a safety margin rather than writing right up to the edge.
                                val currentFree = try { fileSystem.freeSpace } catch (e: Exception) { 0L }
                if (currentFree < CHUNK_SIZE + SAFETY_MARGIN_BYTES) {
                    onProgress("Stopping free-space test early (safety margin reached)")
                    break
                }

                val chunk = ByteArray(CHUNK_SIZE) { ((it + fileIndex) % 256).toByte() }
                val fileName = "$FREE_SPACE_TEST_FILE_PREFIX$fileIndex.tmp"
                onProgress("Testing free space, chunk $fileIndex")

                var testFile: UsbFile? = null
                try {
	                    testFile = rootDir.createFile(fileName)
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

                    // Success — delete this chunk immediately rather than
                    // waiting until the very end, so a crash partway through
                    // leaves at most one orphaned file instead of many.
                    testFile.delete()
                    testFiles.remove(testFile)

                    freeBytesScanned += CHUNK_SIZE
                    fileIndex++
                } catch (e: Exception) {
                    // Treat any write/read failure here as "stop testing free
                    // space" rather than letting it propagate — a half-written
                    // file is exactly what risks filesystem corruption.
                    onProgress("Free space test stopped: ${e.message}")
                    testFile?.let {
                        try { it.delete() } catch (ignored: Exception) { }
                    }
                    break
                }
            }
        } finally {
            // Best-effort cleanup of anything still left (shouldn't normally
            // be anything, since we delete immediately after each chunk now).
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
