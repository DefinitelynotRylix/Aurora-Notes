package com.aurora.notes.util

import android.util.Base64
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class NoteSortOption(val id: String, val label: String) {
    MANUAL("manual", "Manual order"),
    UPDATED_DESC("updated_desc", "Last updated"),
    CREATED_DESC("created_desc", "Date created"),
    DUE_ASC("due_asc", "Due date"),
    TITLE_ASC("title_asc", "Title (A–Z)"),
    COLOR("color", "Card color");

    companion object {
        fun fromId(raw: String?): NoteSortOption {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == clean } ?: MANUAL
        }
    }
}

private fun noteColorSortRank(cardColor: String?): Int = when (cardColor?.trim()?.lowercase()) {
    "lavender" -> 0
    "sky" -> 1
    "sage" -> 2
    "amber" -> 3
    "rose" -> 4
    "peach" -> 5
    else -> 6
}

fun sortNotesForDisplay(
    notes: List<Note>,
    sortOption: NoteSortOption,
    keepPinnedFirst: Boolean = true
): List<Note> {
    if (notes.size <= 1) return notes

    val comparator = Comparator<Note> { a, b ->
        when (sortOption) {
            NoteSortOption.UPDATED_DESC -> {
                val diff = b.updatedAt.compareTo(a.updatedAt)
                if (diff != 0) diff else a.title.compareTo(b.title, ignoreCase = true)
            }
            NoteSortOption.CREATED_DESC -> {
                val diff = b.createdAt.compareTo(a.createdAt)
                if (diff != 0) diff else b.updatedAt.compareTo(a.updatedAt)
            }
            NoteSortOption.DUE_ASC -> {
                val remA = a.reminderAt?.takeIf { it > 0L } ?: Long.MAX_VALUE
                val remB = b.reminderAt?.takeIf { it > 0L } ?: Long.MAX_VALUE
                if (remA != remB) remA.compareTo(remB)
                else {
                    val diff = b.updatedAt.compareTo(a.updatedAt)
                    if (diff != 0) diff else a.title.compareTo(b.title, ignoreCase = true)
                }
            }
            NoteSortOption.TITLE_ASC -> {
                val titleA = a.title.ifBlank { "Untitled Note" }.trim()
                val titleB = b.title.ifBlank { "Untitled Note" }.trim()
                val cmp = titleA.compareTo(titleB, ignoreCase = true)
                if (cmp != 0) cmp else b.updatedAt.compareTo(a.updatedAt)
            }
            NoteSortOption.COLOR -> {
                val rankA = noteColorSortRank(a.cardColor)
                val rankB = noteColorSortRank(b.cardColor)
                if (rankA != rankB) rankA.compareTo(rankB)
                else {
                    val diff = b.updatedAt.compareTo(a.updatedAt)
                    if (diff != 0) diff else a.title.compareTo(b.title, ignoreCase = true)
                }
            }
            NoteSortOption.MANUAL -> 0
        }
    }

    if (!keepPinnedFirst) {
        return if (sortOption == NoteSortOption.MANUAL) notes else notes.sortedWith(comparator)
    }

    val pinned = notes.filter { it.isPinned }
    val unpinned = notes.filter { !it.isPinned }
    return if (sortOption == NoteSortOption.MANUAL) {
        pinned + unpinned
    } else {
        pinned.sortedWith(comparator) + unpinned.sortedWith(comparator)
    }
}

enum class BackupImportMode {
    MERGE,
    REPLACE
}

data class BackupInkData(
    val pages: List<InkPage> = emptyList(),
    val strokes: List<InkStroke> = emptyList()
)

data class BackupPayload(
    val notes: List<Note>,
    val customCategories: List<String>,
    val hiddenCategories: List<String> = emptyList(),
    val inkData: BackupInkData = BackupInkData()
)

data class BackupEncryptedHeader(
    val exportedAt: Long,
    val iterations: Int,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

sealed interface ParsedBackupResult {
    data class Plain(val exportedAt: Long, val payload: BackupPayload) : ParsedBackupResult
    data class Encrypted(val header: BackupEncryptedHeader) : ParsedBackupResult
    data class Error(val message: String) : ParsedBackupResult
}

data class BackupMergeResult(
    val notes: List<Note>,
    val addedCount: Int,
    val updatedCount: Int,
    val keptExistingCount: Int
)

/**
 * Portable backup serializer/deserializer sharing the exact JSON envelope format with the Web app:
 * - Plain JSON when passphrase is empty
 * - PBKDF2-HMAC-SHA256 (210,000 iterations, 16-byte random salt) + AES-256-GCM (12-byte random IV)
 *   when passphrase is supplied.
 */
object BackupManager {
    const val BACKUP_FORMAT = "aurora-notes-backup"
    const val BACKUP_VERSION = 1
    const val KDF_ITERATIONS = 210_000
    private const val MIN_KDF_ITERATIONS = 10_000
    private const val MAX_KDF_ITERATIONS = 2_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val gson = Gson()
    private val secureRandom = SecureRandom()

    private val passphraseWords = listOf(
        "amber", "anchor", "apple", "apricot", "arch", "arrow", "aspen", "atlas",
        "aurora", "badge", "bamboo", "beacon", "berry", "birch", "bloom", "breeze",
        "bridge", "brook", "canyon", "canvas", "cedar", "charm", "cherry", "citrus",
        "cliff", "cloud", "clover", "cobalt", "comet", "copper", "coral", "cotton",
        "creek", "crest", "crisp", "crown", "crystal", "daisy", "dawn", "delta",
        "drift", "dune", "echo", "elm", "ember", "fable", "falcon", "fern",
        "field", "finch", "flame", "flint", "flora", "forest", "frost", "garden",
        "garnet", "glade", "glow", "grain", "grape", "grove", "harbor", "harvest",
        "haven", "hazel", "hearth", "heather", "hill", "honey", "horizon", "indigo",
        "inlet", "iris", "island", "ivory", "jade", "jasmine", "jasper", "juniper",
        "kelp", "kite", "lagoon", "lake", "lantern", "larch", "larks", "laurel",
        "leaf", "lemon", "lilac", "linen", "lotus", "lunar", "maple", "marble",
        "marsh", "meadow", "melon", "mesa", "mint", "mist", "moon", "moss",
        "nectar", "nest", "north", "oak", "oasis", "ocean", "olive", "onyx",
        "opal", "orbit", "orchid", "oriole", "otter", "owl", "palm", "path",
        "pebble", "peony", "petal", "pine", "planet", "plover", "plum", "pond",
        "poplar", "poppy", "prism", "pulse", "quartz", "quill", "rain", "raven",
        "reed", "reef", "ridge", "ripple", "river", "robin", "rose", "rowan",
        "ruby", "saffron", "sage", "sand", "satin", "shell", "shore", "silk",
        "silver", "sky", "slate", "snow", "solar", "song", "spark", "sparrow",
        "spice", "spire", "spring", "spruce", "star", "stone", "storm", "stream",
        "summit", "sun", "swift", "teal", "thistle", "thyme", "tide", "timber",
        "topaz", "trail", "tulip", "umber", "vale", "valley", "velvet", "verge",
        "violet", "wave", "willow", "wind", "wisp", "wren", "yarrow", "zenith"
    )

    fun generateRecommendedPassphrase(wordCount: Int = 4): String {
        val safeCount = wordCount.coerceIn(3, 6)
        val picked = LinkedHashSet<String>(safeCount)
        while (picked.size < safeCount) {
            picked.add(passphraseWords[secureRandom.nextInt(passphraseWords.size)])
        }
        val suffix = 100 + secureRandom.nextInt(900)
        return "${picked.joinToString("-")}-$suffix"
    }

    private val passphraseWordSet: Set<String> = passphraseWords.toSet()

    fun isGeneratedPassphrase(value: String): Boolean {
        val clean = value.trim()
        if (!Regex("^[a-z]+(?:-[a-z]+){2,5}-\\d{3}$").matches(clean)) return false
        val parts = clean.split("-")
        val words = parts.dropLast(1)
        if (words.size !in 3..6) return false
        if (words.toSet().size != words.size) return false
        if (words.any { it !in passphraseWordSet }) return false
        val suffix = parts.last().toIntOrNull() ?: return false
        return suffix in 100..999
    }

    fun canExportEncryptedBackup(
        encrypted: Boolean,
        generatedPassphrase: String,
        exportedPassphrase: String?
    ): Boolean {
        if (!encrypted) return true
        val cleanCurrent = generatedPassphrase.trim()
        val cleanExported = exportedPassphrase?.trim().orEmpty()
        if (cleanCurrent.isEmpty() || cleanExported.isEmpty()) return false
        if (!isGeneratedPassphrase(cleanCurrent)) return false
        return cleanCurrent == cleanExported
    }

    fun buildPassphraseFilename(now: Date = Date()): String {
        val datePart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        return "aurora-notes-passphrase-$datePart.txt"
    }

    fun formatPassphraseExportContent(
        passphrase: String,
        backupFilename: String,
        now: Date = Date()
    ): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(now)
        return listOf(
            "Aurora Notes Backup Passphrase",
            "Created: $stamp",
            "Backup file: $backupFilename",
            "",
            "Passphrase:",
            passphrase.trim(),
            "",
            "Keep this file somewhere safe and separate from your encrypted backup.",
            "Without this passphrase, the backup cannot be unlocked or recovered.",
            ""
        ).joinToString("\n")
    }

    fun buildFilename(encrypted: Boolean, now: Date = Date()): String {
        val datePart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        val kind = if (encrypted) "encrypted" else "backup"
        return "aurora-notes-$kind-$datePart.json"
    }

    fun exportBackupToJson(
        payload: BackupPayload,
        passphrase: String = "",
        exportedAt: Long = System.currentTimeMillis()
    ): Pair<String, Boolean> {
        val payloadJson = buildPayloadJson(payload)
        val cleanPassphrase = passphrase.trim()

        if (cleanPassphrase.isEmpty()) {
            val envelope = JsonObject().apply {
                addProperty("format", BACKUP_FORMAT)
                addProperty("version", BACKUP_VERSION)
                addProperty("encrypted", false)
                addProperty("exportedAt", exportedAt)
                add("data", payloadJson)
            }
            return gson.toJson(envelope) to false
        }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val secretKey = deriveKey(cleanPassphrase, salt, KDF_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintextBytes = gson.toJson(payloadJson).toByteArray(Charsets.UTF_8)
        val ciphertextBytes = cipher.doFinal(plaintextBytes)

        val kdfObj = JsonObject().apply {
            addProperty("name", "PBKDF2")
            addProperty("hash", "SHA-256")
            addProperty("iterations", KDF_ITERATIONS)
            addProperty("saltBase64", Base64.encodeToString(salt, Base64.NO_WRAP))
        }
        val cipherObj = JsonObject().apply {
            addProperty("name", "AES-GCM")
            addProperty("ivBase64", Base64.encodeToString(iv, Base64.NO_WRAP))
        }
        val envelope = JsonObject().apply {
            addProperty("format", BACKUP_FORMAT)
            addProperty("version", BACKUP_VERSION)
            addProperty("encrypted", true)
            addProperty("exportedAt", exportedAt)
            add("kdf", kdfObj)
            add("cipher", cipherObj)
            addProperty("ciphertextBase64", Base64.encodeToString(ciphertextBytes, Base64.NO_WRAP))
        }
        return gson.toJson(envelope) to true
    }

    fun parseBackupEnvelope(rawText: String): ParsedBackupResult {
        if (rawText.isBlank()) {
            return ParsedBackupResult.Error("Selected file is empty.")
        }
        val root = try {
            JsonParser.parseString(rawText).asJsonObject
        } catch (_: Exception) {
            return ParsedBackupResult.Error("Selected file is not valid JSON.")
        }

        val format = root.get("format")?.takeIf { it.isJsonPrimitive }?.asString
        if (format != BACKUP_FORMAT) {
            return ParsedBackupResult.Error("This file is not an Aurora Notes backup.")
        }
        val version = root.get("version")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
        if (version != BACKUP_VERSION) {
            return ParsedBackupResult.Error("Unsupported backup file version.")
        }
        val exportedAt = root.get("exportedAt")?.takeIf { it.isJsonPrimitive }?.asLong
            ?: System.currentTimeMillis()
        val encrypted = root.get("encrypted")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false

        if (encrypted) {
            return try {
                val kdf = root.getAsJsonObject("kdf")
                val cipher = root.getAsJsonObject("cipher")
                val kdfName = kdf.get("name")?.asString
                val kdfHash = kdf.get("hash")?.asString
                val iterations = kdf.get("iterations")?.asInt ?: 0
                val saltBase64 = kdf.get("saltBase64")?.asString.orEmpty()
                val cipherName = cipher.get("name")?.asString
                val ivBase64 = cipher.get("ivBase64")?.asString.orEmpty()
                val ciphertextBase64 = root.get("ciphertextBase64")?.asString.orEmpty()

                if (kdfName != "PBKDF2" || kdfHash != "SHA-256" ||
                    iterations !in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS ||
                    saltBase64.isBlank() || cipherName != "AES-GCM" || ivBase64.isBlank() ||
                    ciphertextBase64.isBlank()
                ) {
                    ParsedBackupResult.Error("Encrypted backup header is incomplete or corrupted.")
                } else {
                    ParsedBackupResult.Encrypted(
                        BackupEncryptedHeader(
                            exportedAt = exportedAt,
                            iterations = iterations,
                            saltBase64 = saltBase64,
                            ivBase64 = ivBase64,
                            ciphertextBase64 = ciphertextBase64
                        )
                    )
                }
            } catch (_: Exception) {
                ParsedBackupResult.Error("Encrypted backup header is incomplete or corrupted.")
            }
        }

        return try {
            val dataObj = root.getAsJsonObject("data")
                ?: return ParsedBackupResult.Error("Backup is missing note data.")
            val payload = parsePayloadJson(dataObj)
                ?: return ParsedBackupResult.Error("Backup data could not be validated.")
            ParsedBackupResult.Plain(exportedAt, payload)
        } catch (_: Exception) {
            ParsedBackupResult.Error("Backup data could not be validated.")
        }
    }

    fun decryptBackupEnvelope(
        header: BackupEncryptedHeader,
        passphrase: String
    ): Result<BackupPayload> {
        val cleanPassphrase = passphrase.trim()
        if (cleanPassphrase.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the passphrase to unlock this backup."))
        }
        return try {
            if (header.iterations !in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
                return Result.failure(IllegalStateException("Backup encryption parameters are out of supported bounds."))
            }
            val salt = Base64.decode(header.saltBase64, Base64.NO_WRAP)
            val iv = Base64.decode(header.ivBase64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(header.ciphertextBase64, Base64.NO_WRAP)
            if (salt.size < SALT_BYTES || iv.size != IV_BYTES || ciphertext.size < 16) {
                return Result.failure(IllegalStateException("Encrypted backup header is incomplete or corrupted."))
            }
            val secretKey = deriveKey(cleanPassphrase, salt, header.iterations)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintextBytes = cipher.doFinal(ciphertext)
            val payloadObj = JsonParser.parseString(String(plaintextBytes, Charsets.UTF_8)).asJsonObject
            val payload = parsePayloadJson(payloadObj)
                ?: return Result.failure(IllegalStateException("Decrypted backup data is invalid."))
            Result.success(payload)
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Incorrect passphrase or damaged backup file."))
        }
    }

    fun mergeNotes(
        existing: List<Note>,
        incoming: List<Note>,
        mode: BackupImportMode
    ): BackupMergeResult {
        if (mode == BackupImportMode.REPLACE) {
            val deduped = LinkedHashMap<String, Note>()
            for (note in incoming) {
                val prev = deduped[note.id]
                if (prev == null || note.updatedAt >= prev.updatedAt) {
                    deduped[note.id] = note
                }
            }
            return BackupMergeResult(
                notes = deduped.values.toList(),
                addedCount = deduped.size,
                updatedCount = 0,
                keptExistingCount = 0
            )
        }

        val merged = LinkedHashMap<String, Note>()
        existing.forEach { merged[it.id] = it }

        var added = 0
        var updated = 0
        var kept = 0

        for (note in incoming) {
            val current = merged[note.id]
            when {
                current == null -> {
                    merged[note.id] = note
                    added++
                }
                note.updatedAt > current.updatedAt -> {
                    merged[note.id] = note
                    updated++
                }
                else -> kept++
            }
        }

        return BackupMergeResult(
            notes = merged.values.toList(),
            addedCount = added,
            updatedCount = updated,
            keptExistingCount = kept
        )
    }

    fun mergeTags(
        existing: List<String>,
        incoming: List<String>,
        mode: BackupImportMode
    ): List<String> {
        fun cleanList(list: List<String>): List<String> =
            list.map { it.trim().removePrefix("#").trim() }
                .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }

        val source = if (mode == BackupImportMode.REPLACE) {
            cleanList(incoming)
        } else {
            cleanList(existing) + cleanList(incoming)
        }
        return source.distinctBy { it.lowercase() }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun buildPayloadJson(payload: BackupPayload): JsonObject {
        val obj = JsonObject()
        obj.add("notes", gson.toJsonTree(payload.notes))
        obj.add("customCategories", gson.toJsonTree(payload.customCategories))
        obj.add("hiddenCategories", gson.toJsonTree(payload.hiddenCategories))

        if (payload.inkData.pages.isNotEmpty() || payload.inkData.strokes.isNotEmpty()) {
            val inkObj = JsonObject()
            val pagesArr = JsonArray()
            payload.inkData.pages.forEach { page ->
                val pObj = JsonObject().apply {
                    addProperty("id", page.id)
                    addProperty("noteId", page.noteId)
                    addProperty("pageIndex", page.pageIndex)
                    addProperty("background", page.background.name)
                    addProperty("createdAt", page.createdAt)
                    page.previewPng?.let {
                        addProperty("previewPngBase64", Base64.encodeToString(it, Base64.NO_WRAP))
                    }
                }
                pagesArr.add(pObj)
            }
            val strokesArr = JsonArray()
            payload.inkData.strokes.forEach { stroke ->
                val sObj = JsonObject().apply {
                    addProperty("id", stroke.id)
                    addProperty("pageId", stroke.pageId)
                    addProperty("zOrder", stroke.zOrder)
                    addProperty("tool", stroke.tool.name)
                    addProperty("colorArgb", stroke.colorArgb)
                    addProperty("baseWidthPx", stroke.baseWidthPx)
                    addProperty("isErased", stroke.isErased)
                    addProperty("pointsBase64", Base64.encodeToString(stroke.points, Base64.NO_WRAP))
                }
                strokesArr.add(sObj)
            }
            inkObj.add("pages", pagesArr)
            inkObj.add("strokes", strokesArr)
            obj.add("androidInkData", inkObj)
        }
        return obj
    }

    private fun parsePayloadJson(dataObj: JsonObject): BackupPayload? {
        val notesEl = dataObj.get("notes") ?: return null
        if (!notesEl.isJsonArray) return null
        val noteListType = object : TypeToken<List<Note>>() {}.type
        val notes: List<Note> = try {
            gson.fromJson<List<Note>>(notesEl, noteListType) ?: return null
        } catch (_: Exception) {
            return null
        }
        if (notes.any { it.id.isBlank() }) return null

        val strListType = object : TypeToken<List<String>>() {}.type
        val customCategories = try {
            gson.fromJson<List<String>>(dataObj.get("customCategories"), strListType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val hiddenCategories = try {
            gson.fromJson<List<String>>(dataObj.get("hiddenCategories"), strListType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        val inkData = try {
            val inkObj = dataObj.getAsJsonObject("androidInkData")
            if (inkObj == null) {
                BackupInkData()
            } else {
                val pages = ArrayList<InkPage>()
                inkObj.getAsJsonArray("pages")?.forEach { el ->
                    val p = el.asJsonObject
                    val bgName = p.get("background")?.asString ?: PageBackground.RULED.name
                    val bg = PageBackground.entries.firstOrNull { it.name == bgName } ?: PageBackground.RULED
                    val previewB64 = p.get("previewPngBase64")?.takeIf { !it.isJsonNull }?.asString
                    pages.add(
                        InkPage(
                            id = p.get("id").asString,
                            noteId = p.get("noteId").asString,
                            pageIndex = p.get("pageIndex")?.asInt ?: 0,
                            background = bg,
                            createdAt = p.get("createdAt")?.asLong ?: System.currentTimeMillis(),
                            previewPng = previewB64?.let { Base64.decode(it, Base64.NO_WRAP) }
                        )
                    )
                }
                val strokes = ArrayList<InkStroke>()
                inkObj.getAsJsonArray("strokes")?.forEach { el ->
                    val s = el.asJsonObject
                    val toolName = s.get("tool")?.asString ?: StrokeTool.PEN.name
                    val tool = StrokeTool.entries.firstOrNull { it.name == toolName } ?: StrokeTool.PEN
                    val pointsB64 = s.get("pointsBase64")?.asString.orEmpty()
                    strokes.add(
                        InkStroke(
                            id = s.get("id").asString,
                            pageId = s.get("pageId").asString,
                            zOrder = s.get("zOrder")?.asInt ?: 0,
                            tool = tool,
                            colorArgb = s.get("colorArgb")?.asInt ?: 0xFF000000.toInt(),
                            baseWidthPx = s.get("baseWidthPx")?.asFloat ?: 3f,
                            isErased = s.get("isErased")?.asBoolean ?: false,
                            points = if (pointsB64.isNotBlank()) Base64.decode(pointsB64, Base64.NO_WRAP) else ByteArray(0)
                        )
                    )
                }
                BackupInkData(pages = pages, strokes = strokes)
            }
        } catch (_: Exception) {
            BackupInkData()
        }

        return BackupPayload(
            notes = notes,
            customCategories = customCategories,
            hiddenCategories = hiddenCategories,
            inkData = inkData
        )
    }
}
