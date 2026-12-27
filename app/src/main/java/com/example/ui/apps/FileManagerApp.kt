package com.example.ui.apps

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FfvLanguage
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import com.example.window.spatialScrollTarget
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "import_${System.currentTimeMillis()}"
}

/**
 * Privacy-friendly, zero-permission File Manager operating on the local FFV workspace directory
 * plus Android Storage Access Framework (OpenDocument) imports.
 */
@Composable
fun FileManagerApp(
    language: FfvLanguage,
    windowZOrder: Int
) {
    val context = LocalContext.current
    val rootDir = remember {
        File(context.filesDir, "ffv_workspace").apply {
            if (!exists()) {
                mkdirs()
                File(this, "Udvozlo.txt").writeText(
                    "Üdvözöl a FFV – Future Floating Vision fájlkezelő!\n\n" +
                        "Minden fájl 100%-ban helyben, ezen az eszközön tárolódik.\n" +
                        "Használd az Importálás gombot dokumentumok, képek vagy hangfájlok betöltéséhez."
                )
            }
        }
    }

    var currentDir by remember { mutableStateOf(rootDir) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewTextDialog by remember { mutableStateOf(false) }
    var dialogName by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val safeName = queryDisplayName(context, uri).replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dest = File(currentDir, safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                refreshKey++
            }
        }
    }

    val entries = remember(currentDir, refreshKey) {
        currentDir.listFiles()
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }

    val totalBytes = remember(currentDir, refreshKey) {
        rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    val preview = previewFile
    if (preview != null) {
        val ext = preview.extension.lowercase()
        val isImage = ext in listOf("jpg", "jpeg", "png", "webp", "gif")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { previewFile = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Vissza", tint = FfvWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(preview.name, style = MaterialTheme.typography.titleMedium, color = FfvWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatFileSize(preview.length()), style = MaterialTheme.typography.labelSmall, color = FfvMuted)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (isImage) {
                AsyncImage(
                    model = preview,
                    contentDescription = preview.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                )
            } else {
                val textContent = remember(preview) {
                    runCatching { preview.readText().take(8000) }.getOrDefault("A fájl bináris tartalmú vagy nem olvasható szövegként.")
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.3f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = textContent,
                        style = MaterialTheme.typography.bodySmall,
                        color = FfvWhiteSoft
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            // Path header + actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (currentDir.canonicalPath != rootDir.canonicalPath) {
                    IconButton(onClick = { currentDir = currentDir.parentFile ?: rootDir }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Feljebb", tint = FfvWhite)
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = FfvIceBlue,
                        modifier = Modifier.padding(start = 4.dp, end = 8.dp).size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentDir == rootDir) "FFV Tárhely" else currentDir.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = FfvWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entries.size} elem · ${formatFileSize(totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = FfvMuted
                    )
                }
                IconButton(onClick = { dialogName = ""; showNewFolderDialog = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Új mappa", tint = FfvAmber, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { dialogName = ""; showNewTextDialog = true }) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = "Új szövegfájl", tint = FfvIceBlue, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FfvIceBlue.copy(alpha = 0.24f),
                    contentColor = FfvIceBlue
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .spatialClickTarget("files_import", windowZOrder + 5) {
                        importLauncher.launch(arrayOf("*/*"))
                    }
            ) {
                Text(if (language == FfvLanguage.HU) "Fájl importálása (SAF)" else "Import file (SAF)")
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .spatialScrollTarget("files_list", windowZOrder + 4) { dyPx ->
                        scope.launch { listState.scrollBy(dyPx) }
                    }
            ) {
                items(entries, key = { it.absolutePath }) { file ->
                    val ext = file.extension.lowercase()
                    val icon = when {
                        file.isDirectory -> Icons.Rounded.Folder
                        ext in listOf("jpg", "jpeg", "png", "webp") -> Icons.Rounded.Image
                        ext in listOf("mp3", "wav", "m4a", "ogg") -> Icons.Rounded.MusicNote
                        ext in listOf("txt", "md", "json", "csv") -> Icons.Rounded.Description
                        else -> Icons.Rounded.InsertDriveFile
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable {
                                if (file.isDirectory) currentDir = file else previewFile = file
                            }
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (file.isDirectory) FfvAmber else FfvIceBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FfvWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (file.isDirectory) "${file.listFiles()?.size ?: 0} elem"
                                else formatFileSize(file.length()),
                                style = MaterialTheme.typography.labelSmall,
                                color = FfvMuted
                            )
                        }
                        IconButton(
                            onClick = {
                                runCatching { file.deleteRecursively() }
                                refreshKey++
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Törlés",
                                tint = FfvRed.copy(alpha = 0.75f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(if (language == FfvLanguage.HU) "Új mappa" else "New folder") },
            text = {
                OutlinedTextField(
                    value = dialogName,
                    onValueChange = { dialogName = it },
                    label = { Text("Mappa neve") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = dialogName.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "")
                    if (clean.isNotEmpty()) {
                        File(currentDir, clean).mkdirs()
                        refreshKey++
                    }
                    showNewFolderDialog = false
                }) { Text("Létrehozás") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Mégse") }
            }
        )
    }

    if (showNewTextDialog) {
        AlertDialog(
            onDismissRequest = { showNewTextDialog = false },
            title = { Text(if (language == FfvLanguage.HU) "Új szövegfájl" else "New text file") },
            text = {
                OutlinedTextField(
                    value = dialogName,
                    onValueChange = { dialogName = it },
                    label = { Text("Fájlnév (.txt)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val raw = dialogName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "")
                    if (raw.isNotEmpty()) {
                        val fileName = if (raw.contains('.')) raw else "$raw.txt"
                        File(currentDir, fileName).writeText("")
                        refreshKey++
                    }
                    showNewTextDialog = false
                }) { Text("Létrehozás") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showNewTextDialog = false }) { Text("Mégse") }
            }
        )
    }
}
