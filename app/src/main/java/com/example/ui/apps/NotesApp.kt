package com.example.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FfvLanguage
import com.example.data.model.NoteEntity
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.ui.theme.NoteColors
import com.example.window.spatialClickTarget
import com.example.window.spatialScrollTarget
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesApp(
    notes: List<NoteEntity>,
    language: FfvLanguage,
    windowZOrder: Int,
    onSaveNote: (NoteEntity) -> Unit,
    onDeleteNote: (Int) -> Unit
) {
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val currentEdit = editingNote
    if (currentEdit != null) {
        var title by remember(currentEdit.id) { mutableStateOf(currentEdit.title) }
        var body by remember(currentEdit.id) { mutableStateOf(currentEdit.content) }
        var colorIdx by remember(currentEdit.id) { mutableIntStateOf(currentEdit.colorIndex) }
        var pinned by remember(currentEdit.id) { mutableStateOf(currentEdit.isPinned) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { editingNote = null },
                    modifier = Modifier.spatialClickTarget("notes_back", windowZOrder + 5) {
                        editingNote = null
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Vissza",
                        tint = FfvWhite
                    )
                }
                Text(
                    text = if (language == FfvLanguage.HU) "Jegyzet szerkesztése" else "Edit note",
                    style = MaterialTheme.typography.titleMedium,
                    color = FfvWhite,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { pinned = !pinned }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Rögzítés",
                        tint = if (pinned) FfvAmber else FfvMuted
                    )
                }
                if (currentEdit.id != 0) {
                    IconButton(
                        onClick = {
                            onDeleteNote(currentEdit.id)
                            editingNote = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Törlés",
                            tint = FfvRed
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Color selector dots
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoteColors.forEachIndexed { idx, color ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { colorIdx = idx }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (colorIdx == idx) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(FfvIceBlue)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (language == FfvLanguage.HU) "Cím" else "Title") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FfvIceBlue,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedTextColor = FfvWhite,
                    unfocusedTextColor = FfvWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input")
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(if (language == FfvLanguage.HU) "Jegyzet szövege…" else "Note content…") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FfvIceBlue,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedTextColor = FfvWhite,
                    unfocusedTextColor = FfvWhite
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("note_body_input")
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    val finalTitle = title.trim().ifEmpty {
                        if (language == FfvLanguage.HU) "Névtelen jegyzet" else "Untitled note"
                    }
                    onSaveNote(
                        currentEdit.copy(
                            title = finalTitle,
                            content = body,
                            colorIndex = colorIdx,
                            isPinned = pinned
                        )
                    )
                    editingNote = null
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FfvIceBlue,
                    contentColor = FfvVoidBlack
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("note_save_button")
                    .spatialClickTarget("note_save", windowZOrder + 6) {
                        val finalTitle = title.trim().ifEmpty { "Névtelen jegyzet" }
                        onSaveNote(
                            currentEdit.copy(
                                title = finalTitle,
                                content = body,
                                colorIndex = colorIdx,
                                isPinned = pinned
                            )
                        )
                        editingNote = null
                    }
            ) {
                Text(
                    text = if (language == FfvLanguage.HU) "Mentés helyben" else "Save locally",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    } else {
        val filtered = remember(notes, searchQuery) {
            if (searchQuery.isBlank()) notes
            else notes.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.content.contains(searchQuery, ignoreCase = true)
            }
        }
        val dateFmt = remember { SimpleDateFormat("MM.dd. HH:mm", Locale.getDefault()) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (language == FfvLanguage.HU) "Keresés…" else "Search…",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FfvIceBlue,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = FfvWhite,
                        unfocusedTextColor = FfvWhite
                    ),
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = { editingNote = NoteEntity(title = "", content = "") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FfvIceBlue,
                        contentColor = FfvVoidBlack
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("notes_new_button")
                        .spatialClickTarget("notes_new", windowZOrder + 5) {
                            editingNote = NoteEntity(title = "", content = "")
                        }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (language == FfvLanguage.HU) "Új" else "New")
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = FfvMuted.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (language == FfvLanguage.HU)
                                "Még nincsenek jegyzetek. Koppints az Új gombra!"
                            else
                                "No notes yet. Tap New to create one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FfvMuted
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .spatialScrollTarget("notes_list", windowZOrder + 4) { dyPx ->
                            scope.launch { listState.scrollBy(dyPx) }
                        }
                ) {
                    items(filtered, key = { it.id }) { note ->
                        val cardColor = NoteColors.getOrElse(note.colorIndex) { NoteColors.first() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardColor.copy(alpha = 0.65f))
                                .spatialClickTarget("note_item_${note.id}", windowZOrder + 5) {
                                    editingNote = note
                                }
                                .clickable { editingNote = note }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (note.isPinned) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = "Rögzített",
                                            tint = FfvAmber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FfvWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (note.content.isNotBlank()) {
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FfvWhiteSoft,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = dateFmt.format(Date(note.updatedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FfvMuted
                                )
                            }
                            IconButton(
                                onClick = { onDeleteNote(note.id) },
                                modifier = Modifier.spatialClickTarget("note_del_${note.id}", windowZOrder + 6) {
                                    onDeleteNote(note.id)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Törlés",
                                    tint = FfvWhiteSoft.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
