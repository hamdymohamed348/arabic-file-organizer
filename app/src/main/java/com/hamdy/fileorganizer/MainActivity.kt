package com.hamdy.fileorganizer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hamdy.fileorganizer.core.CrashNote
import com.hamdy.fileorganizer.core.ReadSource
import com.hamdy.fileorganizer.ui.ItemState
import com.hamdy.fileorganizer.ui.ItemStatus
import com.hamdy.fileorganizer.ui.OrganizerViewModel
import com.hamdy.fileorganizer.ui.Screen
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

/**
 * v2 — the simple rebuild. One activity, three screens (home → processing →
 * review → done), Arabic RTL, everything wrapped so a failure becomes an
 * on-screen note instead of the old app's silent exit.
 */
class MainActivity : ComponentActivity() {

    private val vm: OrganizerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            CrashNote.install(applicationContext)
            try {
                PDFBoxResourceLoader.init(applicationContext)
            } catch (ignored: Exception) { }
            CrashNote.read(applicationContext)?.let { last ->
                vm.errorNote = "آخر مرة التطبيق قفل فجأة. السبب المسجل: $last"
            }
            setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(modifier = Modifier.fillMaxSize()) {
                            OrganizerRoot(vm)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Startup itself failed: still show something readable.
            setContent {
                MaterialTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "حصلت مشكلة أثناء فتح التطبيق:\n${e.message ?: e.javaClass.simpleName}",
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
        }
    }
}

private val PICK_MIME_TYPES = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/msword",
    "application/vnd.ms-excel",
    "image/*"
)

@Composable
private fun OrganizerRoot(vm: OrganizerViewModel) {
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) vm.startProcessing(context, uris)
    }
    val treePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) vm.setOutputTree(context, uri)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "منظّم الملفات بالمحتوى",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        vm.errorNote?.let { note ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(text = note, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        vm.errorNote = null
                        CrashNote.clear(context)
                    }) { Text("تمام، إخفاء") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        when (vm.screen) {
            Screen.HOME -> HomeScreen(onPick = { filePicker.launch(PICK_MIME_TYPES) })
            Screen.PROCESSING -> ProcessingScreen(vm)
            Screen.REVIEW -> ReviewScreen(
                vm = vm,
                onPickTree = { treePicker.launch(null) },
                onApply = { vm.applyApproved(context) }
            )
            Screen.DONE -> DoneScreen(vm)
        }
    }
}

@Composable
private fun HomeScreen(onPick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "بيقرا نص الملف نفسه الأول، وقراية الصور حل أخير بس.\nالملفات الأصلية ما بتتمسش — اللي بيحصل نسخ بس.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPick, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Text(text = "اختر ملفات", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "PDF أو Word أو Excel أو صور",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProcessingScreen(vm: OrganizerViewModel) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (vm.processing) CircularProgressIndicator()
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (vm.processing) "جارٍ قراية الملفات…" else "خلصت القراية",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.items, key = { it.uriString }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.originalName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = item.status.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (item.status) {
                                ItemStatus.FAILED -> MaterialTheme.colorScheme.error
                                ItemStatus.DONE -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewScreen(vm: OrganizerViewModel, onPickTree: () -> Unit, onApply: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "راجع التصنيف واعتمد", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { vm.approveAll() }) { Text("اعتماد الكل") }
        }
        Spacer(Modifier.height(8.dp))
        if (vm.items.none { it.proposal != null }) {
            Text(
                text = "مفيش ملفات اتقرت بنجاح. ارجع وجرّب ملفات تانية.",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { vm.reset() }) { Text("رجوع") }
            return
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(vm.items, key = { it.uriString }) { item ->
                if (item.proposal != null) ProposalCard(item)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onPickTree, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (vm.outputTreeUri == null) "اختر مجلد الإخراج"
                else "مجلد الإخراج: ${vm.outputTreeName} (تغيير)"
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onApply,
            enabled = vm.outputTreeUri != null && vm.approvedCount > 0 && !vm.applying,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            if (vm.applying) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("نسخ الملفات المعتمدة (${vm.approvedCount})")
            }
        }
    }
}

@Composable
private fun ProposalCard(item: ItemState) {
    val proposal = item.proposal ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.originalName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                SourceBadge(proposal.source)
            }
            Spacer(Modifier.height(6.dp))
            Text(text = proposal.reason, style = MaterialTheme.typography.bodySmall)
            if (proposal.confidence > 0) {
                Text(
                    text = "الثقة: ${proposal.confidence}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = item.level1,
                onValueChange = { item.level1 = it },
                label = { Text("المجلد الرئيسي") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = item.level2,
                onValueChange = { item.level2 = it },
                label = { Text("المجلد الفرعي") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = item.newBaseName,
                    onValueChange = { item.newBaseName = it },
                    label = { Text("اسم الملف الجديد") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (proposal.extension.isNotEmpty()) {
                    Text(
                        text = ".${proposal.extension}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "اعتماد", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = item.approved, onCheckedChange = { item.approved = it })
            }
        }
    }
}

@Composable
private fun SourceBadge(source: ReadSource) {
    val (bg, fg) = when (source) {
        ReadSource.TEXT -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        ReadSource.OCR -> MaterialTheme.colorScheme.tertiaryContainer to
            MaterialTheme.colorScheme.onTertiaryContainer
        ReadSource.REVIEW -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(color = bg, shape = MaterialTheme.shapes.small) {
        Text(
            text = source.label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DoneScreen(vm: OrganizerViewModel) {
    val ok = vm.copyResults.count { it.destPath != null }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(text = "خلص النسخ", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "اتنسخ $ok من ${vm.copyResults.size} ملف — الأصول زي ما هي ما اتلمستش.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(vm.copyResults) { result ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(text = result.originalName, style = MaterialTheme.typography.bodyMedium)
                        if (result.destPath != null) {
                            Text(
                                text = "← ${result.destPath}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "ما اتنسخش: ${result.error ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = { vm.reset() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("تنظيم ملفات تانية")
        }
    }
}
