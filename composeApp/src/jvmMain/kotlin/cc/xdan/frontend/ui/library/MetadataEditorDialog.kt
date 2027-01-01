@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package cc.xdan.frontend.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameMeta
import cc.xdan.frontend.ui.theme.LocalApp

/**
 * Expressive Metadata, Tags & Personal Notes editor for any game in the library.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetadataEditorDialog(game: Game, onDismiss: () -> Unit) {
    val app = LocalApp.current
    var title by remember(game.id) { mutableStateOf(game.title) }
    var developer by remember(game.id) { mutableStateOf(game.meta.developer.orEmpty()) }
    var publisher by remember(game.id) { mutableStateOf(game.meta.publisher.orEmpty()) }
    var yearText by remember(game.id) { mutableStateOf(game.meta.releaseYear?.toString().orEmpty()) }
    var genresText by remember(game.id) { mutableStateOf(game.meta.genres.joinToString(", ")) }
    var description by remember(game.id) { mutableStateOf(game.meta.description.orEmpty()) }
    var notes by remember(game.id) { mutableStateOf(game.notes.orEmpty()) }
    val tags = remember(game.id) { mutableStateListOf<String>().apply { addAll(game.tags) } }
    var newTag by remember { mutableStateOf("") }

    fun appendTag() {
        val clean = newTag.trim()
        if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
            tags += clean
        }
        newTag = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit metadata", style = MaterialTheme.typography.headlineSmallEmphasized) },
        text = {
            Column(
                Modifier.width(560.dp).heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = developer,
                        onValueChange = { developer = it },
                        label = { Text("Developer") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = publisher,
                        onValueChange = { publisher = it },
                        label = { Text("Publisher") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Release year") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.width(140.dp),
                    )
                    OutlinedTextField(
                        value = genresText,
                        onValueChange = { genresText = it },
                        label = { Text("Genres (comma-separated)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Custom tags
                Text("Custom tags", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        placeholder = { Text("Add a tag (e.g. Co-op, Backlog, Completed)…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = ::appendTag,
                        enabled = newTag.isNotBlank(),
                    ) {
                        Icon(Icons.Outlined.Add, "Add tag")
                    }
                }
                if (tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { tags.remove(tag) },
                                label = { Text(tag) },
                                trailingIcon = { Icon(Icons.Outlined.Close, "Remove $tag", Modifier.size(16.dp)) },
                                shape = RoundedCornerShape(20.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Personal notes") },
                    placeholder = { Text("Controller tweaks, mods, progression reminders…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                enabled = title.isNotBlank(),
                onClick = {
                    val parsedYear = yearText.toIntOrNull()?.takeIf { it in 1950..2100 }
                    val parsedGenres = genresText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val updatedMeta = game.meta.copy(
                        developer = developer.trim().ifEmpty { null },
                        publisher = publisher.trim().ifEmpty { null },
                        releaseYear = parsedYear,
                        genres = parsedGenres,
                        description = description.trim().ifEmpty { null },
                    )
                    app.updateMetadata(game.id, title.trim(), updatedMeta, tags.toList(), notes)
                    onDismiss()
                },
            ) {
                Text("Save changes")
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
