package com.mokidown.novelaiv5.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.InflaterInputStream

data class PngPromptMetadata(
    val positive: String = "",
    val negative: String = "",
    val params: Map<String, String> = emptyMap(),
    val software: String = "",
)

/**
 * Extracts embedded NovelAI / Stable Diffusion prompt metadata from PNG tEXt / zTXt / iTXt chunks
 * without loading the full bitmap into memory.
 */
object PngMetadataReader {
    private val pngSignature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )
    private val json = Json { ignoreUnknownKeys = true }

    fun readFromFile(file: File): PngPromptMetadata? {
        if (!file.exists() || !file.name.endsWith(".png", ignoreCase = true)) return null
        return runCatching {
            file.inputStream().buffered().use { raw ->
                val header = ByteArray(8)
                if (raw.read(header) != 8 || !header.contentEquals(pngSignature)) return null
                val data = DataInputStream(raw)
                val fields = linkedMapOf<String, String>()

                while (true) {
                    val length = runCatching { data.readInt() }.getOrNull() ?: break
                    if (length < 0 || length > 2_000_000) break
                    val typeBytes = ByteArray(4)
                    data.readFully(typeBytes)
                    val chunkType = String(typeBytes, StandardCharsets.US_ASCII)
                    if (chunkType == "IDAT" || chunkType == "IEND") break

                    val payload = ByteArray(length)
                    data.readFully(payload)
                    data.readInt() // CRC

                    when (chunkType) {
                        "tEXt" -> parseTextChunk(payload)?.let { (k, v) -> fields[k] = v }
                        "zTXt" -> parseCompressedTextChunk(payload)?.let { (k, v) -> fields[k] = v }
                        "iTXt" -> parseInternationalTextChunk(payload)?.let { (k, v) -> fields[k] = v }
                    }
                }
                buildMetadata(fields)
            }
        }.getOrNull()
    }

    private fun buildMetadata(fields: Map<String, String>): PngPromptMetadata? {
        if (fields.isEmpty()) return null
        val software = fields["Software"].orEmpty()
        val comment = fields["Comment"].orEmpty()
        val description = fields["Description"].orEmpty()

        if (comment.isNotBlank()) {
            val obj = runCatching { json.parseToJsonElement(comment) as? JsonObject }.getOrNull()
            if (obj != null) {
                val pos = obj["prompt"]?.jsonPrimitive?.contentOrNull
                    ?: description
                val neg = obj["uc"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val params = linkedMapOf<String, String>()
                obj["steps"]?.jsonPrimitive?.contentOrNull?.let { params["steps"] = it }
                obj["scale"]?.jsonPrimitive?.contentOrNull?.let { params["scale"] = it }
                obj["cfg_rescale"]?.jsonPrimitive?.contentOrNull?.let { params["cfg_rescale"] = it }
                obj["sampler"]?.jsonPrimitive?.contentOrNull?.let { params["sampler"] = it }
                val w = obj["width"]?.jsonPrimitive?.contentOrNull
                val h = obj["height"]?.jsonPrimitive?.contentOrNull
                if (!w.isNullOrBlank() && !h.isNullOrBlank()) params["size"] = "${w}x${h}"
                if (pos.isNotBlank() || neg.isNotBlank()) {
                    return PngPromptMetadata(
                        positive = pos.trim(),
                        negative = neg.trim(),
                        params = params,
                        software = software,
                    )
                }
            }
        }

        if (description.isNotBlank() && software.contains("NovelAI", ignoreCase = true)) {
            return PngPromptMetadata(positive = description.trim(), software = software)
        }
        return null
    }

    private fun parseTextChunk(payload: ByteArray): Pair<String, String>? {
        val nul = payload.indexOf(0)
        if (nul <= 0 || nul >= payload.size - 1) return null
        val key = String(payload, 0, nul, StandardCharsets.ISO_8859_1)
        val value = String(payload, nul + 1, payload.size - nul - 1, StandardCharsets.ISO_8859_1)
        return key to value
    }

    private fun parseCompressedTextChunk(payload: ByteArray): Pair<String, String>? {
        val nul = payload.indexOf(0)
        if (nul <= 0 || nul + 2 >= payload.size) return null
        val key = String(payload, 0, nul, StandardCharsets.ISO_8859_1)
        val inflated = runCatching {
            InflaterInputStream(ByteArrayInputStream(payload, nul + 2, payload.size - nul - 2)).use {
                it.readBytes()
            }
        }.getOrNull() ?: return null
        return key to String(inflated, StandardCharsets.ISO_8859_1)
    }

    private fun parseInternationalTextChunk(payload: ByteArray): Pair<String, String>? {
        val nul1 = payload.indexOf(0)
        if (nul1 <= 0 || nul1 + 3 >= payload.size) return null
        val key = String(payload, 0, nul1, StandardCharsets.UTF_8)
        val compFlag = payload[nul1 + 1].toInt()
        var idx = nul1 + 3
        while (idx < payload.size && payload[idx].toInt() != 0) idx++ // language tag
        idx++
        while (idx < payload.size && payload[idx].toInt() != 0) idx++ // translated keyword
        idx++
        if (idx >= payload.size) return null
        val textBytes = if (compFlag == 1) {
            runCatching {
                InflaterInputStream(ByteArrayInputStream(payload, idx, payload.size - idx)).use { it.readBytes() }
            }.getOrNull() ?: return null
        } else {
            payload.copyOfRange(idx, payload.size)
        }
        return key to String(textBytes, StandardCharsets.UTF_8)
    }
}
