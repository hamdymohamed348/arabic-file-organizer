package com.hamdy.fileorganizer.core

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.Locale

/** Outcome of copying one approved file. */
data class CopyResult(
    val originalName: String,
    /** Destination path relative to the picked output folder, when copied. */
    val destPath: String?,
    val error: String? = null
)

/**
 * Applies approved proposals: COPY each file into
 * <output>/<level1>/<level2>/<new name>. Originals are only ever read —
 * never moved, renamed or deleted (the user's standing rule).
 */
object Copier {

    fun copyOne(
        context: Context,
        treeUri: Uri,
        proposal: Proposal,
        level1: String,
        level2: String,
        newBaseName: String
    ): CopyResult {
        return try {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: return CopyResult(proposal.originalName, null, "مجلد الإخراج غير متاح")
            val dir1 = findOrCreateDir(root, sanitize(level1, "بدون تصنيف"))
            val dir2 = if (level2.isBlank()) dir1
            else findOrCreateDir(dir1, sanitize(level2, "عام"))
            val mime = proposal.mimeType ?: mimeFromExtension(proposal.extension)
            val fileName = uniqueName(dir2, newBaseName, proposal.extension)
            val dest = dir2.createFile(mime, fileName)
                ?: return CopyResult(proposal.originalName, null, "تعذّر إنشاء الملف في مجلد الإخراج")
            val srcUri = Uri.parse(proposal.uriString)
            context.contentResolver.openInputStream(srcUri)?.use { input ->
                context.contentResolver.openOutputStream(dest.uri)?.use { output ->
                    input.copyTo(output, 64 * 1024)
                } ?: return CopyResult(proposal.originalName, null, "تعذّر فتح ملف الإخراج للكتابة")
            } ?: return CopyResult(proposal.originalName, null, "تعذّر قراية الملف الأصلي")
            val rel = buildString {
                append(sanitize(level1, "بدون تصنيف"))
                if (level2.isNotBlank()) append('/').append(sanitize(level2, "عام"))
                append('/').append(fileName)
            }
            CopyResult(proposal.originalName, rel)
        } catch (e: Exception) {
            CopyResult(proposal.originalName, null, e.message ?: "خطأ غير معروف")
        }
    }

    private fun findOrCreateDir(parent: DocumentFile, name: String): DocumentFile {
        parent.findFile(name)?.let { if (it.isDirectory) return it }
        return parent.createDirectory(name)
            ?: throw IllegalStateException("تعذّر إنشاء المجلد: $name")
    }

    /** Avoids overwriting an earlier copy: «name (2).pdf», «name (3).pdf», … */
    private fun uniqueName(dir: DocumentFile, base: String, extension: String): String {
        val cleanBase = sanitize(base, "ملف").ifBlank { "ملف" }
        val ext = extension.lowercase(Locale.ROOT)
        fun full(b: String) = if (ext.isNotEmpty()) "$b.$ext" else b
        if (dir.findFile(full(cleanBase)) == null) return full(cleanBase)
        var n = 2
        while (dir.findFile(full("$cleanBase ($n)")) != null) n++
        return full("$cleanBase ($n)")
    }

    /** Folder/file-name hygiene: no path separators or hostile characters. */
    fun sanitize(raw: String, fallback: String): String {
        val cleaned = raw
            .replace(Regex("""[\\/:*?"<>|]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(80)
        return cleaned.ifBlank { fallback }
    }

    private fun mimeFromExtension(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }
}
