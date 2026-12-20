package com.hamdy.fileorganizer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdy.fileorganizer.core.Copier
import com.hamdy.fileorganizer.core.CopyResult
import com.hamdy.fileorganizer.core.Processor
import com.hamdy.fileorganizer.core.Proposal
import com.hamdy.fileorganizer.core.ReadSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, PROCESSING, REVIEW, DONE }

enum class ItemStatus(val label: String) {
    QUEUED("في الانتظار"),
    READING("جارٍ القراية…"),
    DONE("خلص"),
    FAILED("حصلت مشكلة في الملف ده")
}

/** One picked file and its (editable) proposal state on the review screen. */
class ItemState(val uriString: String, val originalName: String, val mimeType: String?) {
    var status by mutableStateOf(ItemStatus.QUEUED)
    var proposal by mutableStateOf<Proposal?>(null)
    var approved by mutableStateOf(false)
    var level1 by mutableStateOf("")
    var level2 by mutableStateOf("")
    var newBaseName by mutableStateOf("")
}

class OrganizerViewModel : ViewModel() {

    var screen by mutableStateOf(Screen.HOME)
    val items = mutableStateListOf<ItemState>()
    var processing by mutableStateOf(false)
    var applying by mutableStateOf(false)
    var outputTreeUri by mutableStateOf<Uri?>(null)
    var outputTreeName by mutableStateOf("")
    /** Dismissable on-screen error note (startup crash record / apply errors). */
    var errorNote by mutableStateOf<String?>(null)
    val copyResults = mutableStateListOf<CopyResult>()

    val approvedCount: Int get() = items.count { it.approved && it.proposal != null }

    fun startProcessing(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = context.applicationContext
        items.clear()
        copyResults.clear()
        screen = Screen.PROCESSING
        processing = true
        viewModelScope.launch {
            for (uri in uris) {
                try {
                    app.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (ignored: Exception) { }
                val (name, mime) = queryNameAndType(app, uri)
                val item = ItemState(uri.toString(), name, mime)
                items.add(item)
                item.status = ItemStatus.READING
                try {
                    val proposal = withContext(Dispatchers.IO) {
                        Processor.process(app, uri, name, mime)
                    }
                    item.proposal = proposal
                    item.level1 = proposal.level1
                    item.level2 = proposal.level2
                    item.newBaseName = proposal.newBaseName
                    // Review-bucket files start unapproved: Hamdy fixes and
                    // approves them consciously instead of rubber-stamping.
                    item.approved = proposal.source != ReadSource.REVIEW
                    item.status = ItemStatus.DONE
                } catch (e: Exception) {
                    item.status = ItemStatus.FAILED
                }
            }
            processing = false
            screen = Screen.REVIEW
        }
    }

    fun approveAll() {
        items.forEach { if (it.proposal != null) it.approved = true }
    }

    fun setOutputTree(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (ignored: Exception) { }
        outputTreeUri = uri
        outputTreeName = try {
            DocumentFile.fromTreeUri(context, uri)?.name ?: "مجلد مختار"
        } catch (e: Exception) {
            "مجلد مختار"
        }
    }

    fun applyApproved(context: Context) {
        val tree = outputTreeUri ?: return
        if (approvedCount == 0 || applying) return
        val app = context.applicationContext
        applying = true
        copyResults.clear()
        viewModelScope.launch {
            val targets = items.filter { it.approved && it.proposal != null }
            for (item in targets) {
                val result = withContext(Dispatchers.IO) {
                    Copier.copyOne(
                        app, tree, item.proposal!!,
                        item.level1, item.level2, item.newBaseName
                    )
                }
                copyResults.add(result)
            }
            applying = false
            screen = Screen.DONE
        }
    }

    fun reset() {
        items.clear()
        copyResults.clear()
        processing = false
        applying = false
        screen = Screen.HOME
    }

    private fun queryNameAndType(context: Context, uri: Uri): Pair<String, String?> {
        var name: String? = null
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = cursor.getString(idx)
                    }
                }
        } catch (ignored: Exception) { }
        val mime = try { context.contentResolver.getType(uri) } catch (e: Exception) { null }
        val fallback = uri.lastPathSegment?.substringAfterLast('/') ?: "ملف"
        return (name?.takeIf { it.isNotBlank() } ?: fallback) to mime
    }
}
