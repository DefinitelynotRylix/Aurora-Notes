package com.aurora.notes.data

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.aurora.notes.model.ChecklistItem
import com.aurora.notes.model.InkPoint
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.NoteImage
import com.aurora.notes.model.NoteType
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromNoteType(type: NoteType?): String = (type ?: NoteType.TEXT).name

    @TypeConverter
    fun toNoteType(raw: String?): NoteType {
        if (raw.isNullOrBlank()) return NoteType.TEXT
        return runCatching { NoteType.valueOf(raw) }.getOrDefault(NoteType.TEXT)
    }

    @TypeConverter
    fun fromPageBackground(bg: PageBackground?): String = (bg ?: PageBackground.RULED).name

    @TypeConverter
    fun toPageBackground(raw: String?): PageBackground {
        if (raw.isNullOrBlank()) return PageBackground.RULED
        return runCatching { PageBackground.valueOf(raw) }.getOrDefault(PageBackground.RULED)
    }

    @TypeConverter
    fun fromStrokeTool(tool: StrokeTool?): String = (tool ?: StrokeTool.PEN).name

    @TypeConverter
    fun toStrokeTool(raw: String?): StrokeTool {
        if (raw.isNullOrBlank()) return StrokeTool.PEN
        return runCatching { StrokeTool.valueOf(raw) }.getOrDefault(StrokeTool.PEN)
    }

    @TypeConverter
    fun fromInkPoints(points: List<InkPoint>?): ByteArray {
        return InkPointBlobCodec.encode(points ?: emptyList())
    }

    @TypeConverter
    fun toInkPoints(bytes: ByteArray?): List<InkPoint> {
        return InkPointBlobCodec.decode(bytes)
    }

    @TypeConverter
    fun fromChecklist(list: List<ChecklistItem>?): String {
        return gson.toJson(list ?: emptyList<ChecklistItem>())
    }

    @TypeConverter
    fun toChecklist(json: String?): List<ChecklistItem> {
        if (json.isNullOrEmpty()) return emptyList()
        val type = object : TypeToken<List<ChecklistItem>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }

    @TypeConverter
    fun fromNoteImages(images: List<NoteImage>?): String {
        return gson.toJson(images ?: emptyList<NoteImage>())
    }

    @TypeConverter
    fun toNoteImages(json: String?): List<NoteImage> {
        if (json.isNullOrEmpty()) return emptyList()
        val type = object : TypeToken<List<NoteImage>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }

    @TypeConverter
    fun fromTags(tags: List<String>?): String {
        return gson.toJson(tags ?: emptyList<String>())
    }

    @TypeConverter
    fun toTags(json: String?): List<String> {
        if (json.isNullOrEmpty()) return emptyList()
        val type = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }
}

