package org.vita3k.emulator.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Identity and archive preflight for the single-game Attack on Titan build.
 *
 * The importer accepts a Vita3K-supported ZIP game dump containing sce_sys/param.sfo.
 * It does not decrypt PKGs, create licenses, or bypass Vita3K's existing install checks.
 */
internal object AttackOnTitanGame {
    val titleIds: Set<String> = setOf(
        "PCSE00812", // USA
        "PCSB00898", // Europe / Australia
        "PCSG00762", // Japan
        "PCSH00253", // Asia
        "PCSH00257"  // Korea
    )

    fun matches(titleId: String?): Boolean =
        titleId?.trim()?.uppercase(Locale.ROOT) in titleIds

    /**
     * Returns the embedded Vita TITLE_ID or null when the archive has no readable
     * sce_sys/param.sfo. The caller must still compare the returned ID to [titleIds].
     */
    fun readTitleIdFromZip(path: String): String? {
        val file = File(path)
        require(file.isFile && file.canRead()) { "Selected ZIP cannot be read." }

        ZipFile(file).use { zip ->
            val entries = zip.entries()
            var visited = 0
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                visited++
                require(visited <= MAX_ARCHIVE_ENTRIES) {
                    "ZIP contains too many entries to inspect safely."
                }

                val normalized = entry.name.replace(92.toChar(), '/').lowercase()
                val isParamSfo = normalized == "sce_sys/param.sfo" ||
                    normalized.endsWith("/sce_sys/param.sfo")
                if (!entry.isDirectory && isParamSfo) {
                    if (entry.size > MAX_PARAM_SFO_BYTES || entry.size == 0L) {
                        return null
                    }
                    val bytes = zip.getInputStream(entry).use {
                        readBounded(it, MAX_PARAM_SFO_BYTES)
                    }
                    return parseTitleId(bytes)
                }
            }
        }
        return null
    }

    private fun readBounded(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > limit) {
                throw IllegalArgumentException("param.sfo is larger than the allowed inspection limit.")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parseTitleId(data: ByteArray): String? {
        if (data.size < PSF_HEADER_SIZE) return null
        if (data[0] != 0.toByte() ||
            data[1] != 'P'.code.toByte() ||
            data[2] != 'S'.code.toByte() ||
            data[3] != 'F'.code.toByte()
        ) return null

        val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val keyTableOffset = buffer.getInt(8)
        val dataTableOffset = buffer.getInt(12)
        val entryCount = buffer.getInt(16)

        if (keyTableOffset < PSF_HEADER_SIZE ||
            dataTableOffset < keyTableOffset ||
            entryCount !in 1..MAX_PSF_ENTRIES
        ) return null

        val indexEnd = PSF_HEADER_SIZE.toLong() + entryCount.toLong() * PSF_INDEX_ENTRY_SIZE
        if (indexEnd > data.size) return null

        for (index in 0 until entryCount) {
            val entryOffset = PSF_HEADER_SIZE + index * PSF_INDEX_ENTRY_SIZE
            val keyOffset = buffer.getShort(entryOffset).toInt() and 0xFFFF
            val valueLength = buffer.getInt(entryOffset + 4)
            val valueOffset = buffer.getInt(entryOffset + 12)
            if (valueLength <= 0 || valueLength > MAX_TITLE_ID_BYTES) continue

            val keyStart = keyTableOffset.toLong() + keyOffset.toLong()
            if (keyStart < 0 || keyStart >= data.size) continue
            val key = readCString(data, keyStart.toInt(), data.size) ?: continue
            if (key != "TITLE_ID") continue

            val valueStart = dataTableOffset.toLong() + valueOffset.toLong()
            val valueEnd = valueStart + valueLength.toLong()
            if (valueStart < 0 || valueEnd > data.size || valueEnd < valueStart) return null

            return String(data, valueStart.toInt(), valueLength, Charsets.UTF_8)
                .trimEnd(0.toChar(), ' ', 10.toChar(), 13.toChar())
                .uppercase()
        }
        return null
    }

    private fun readCString(data: ByteArray, start: Int, end: Int): String? {
        if (start < 0 || start >= end || end > data.size) return null
        var cursor = start
        while (cursor < end && data[cursor] != 0.toByte()) cursor++
        if (cursor >= end) return null
        return String(data, start, cursor - start, Charsets.UTF_8)
    }

    private const val PSF_HEADER_SIZE = 20
    private const val PSF_INDEX_ENTRY_SIZE = 16
    private const val MAX_PSF_ENTRIES = 4096
    private const val MAX_PARAM_SFO_BYTES = 1024 * 1024
    private const val MAX_TITLE_ID_BYTES = 64
    private const val MAX_ARCHIVE_ENTRIES = 100_000
}
