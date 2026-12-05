package com.mokidown.novelaiv5.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.RatingLevel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateDocumentScreen(
    isSaving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (NewDocumentDraft, List<Uri>) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var botSource by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var rating by rememberSaveable { mutableStateOf(RatingLevel.G) }
    var imageUris by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var showRatings by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        imageUris = ArrayList((imageUris + uris.map(Uri::toString)).distinct())
    }

    BackHandler(enabled = isSaving) {}
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新建 .naiv5") },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !isSaving) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("文档名称") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = botSource,
                onValueChange = { botSource = it },
                label = { Text("Bot 源码") },
                placeholder = { Text("粘贴 novelaiv5 draw 指令或提示词") },
                minLines = 4,
                maxLines = 8,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            Box {
                OutlinedButton(
                    enabled = !isSaving,
                    onClick = { showRatings = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("年龄分级 · ${rating.label}", modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = showRatings, onDismissRequest = { showRatings = false }) {
                    RatingLevel.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                rating = option
                                showRatings = false
                            },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选）") },
                minLines = 2,
                maxLines = 4,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("示例图片", modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("image/*")) },
                        enabled = !isSaving,
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("选择图片", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                if (imageUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(imageUris, key = { it }) { uri ->
                            Box {
                                AsyncImage(
                                    model = Uri.parse(uri),
                                    contentDescription = "已选择的示例图",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(8.dp)),
                                )
                                IconButton(
                                    onClick = { imageUris = ArrayList(imageUris.filterNot { it == uri }) },
                                    enabled = !isSaving,
                                    modifier = Modifier.align(Alignment.TopEnd),
                                ) {
                                    Surface(shape = RoundedCornerShape(24.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "移除此图片", modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (error != null) {
                Text(text = error, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSave(NewDocumentDraft(title, botSource, rating, note), imageUris.map(Uri::parse))
                },
                enabled = !isSaving && title.isNotBlank() && (botSource.isNotBlank() || imageUris.isNotEmpty()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("正在保存", modifier = Modifier.padding(start = 8.dp))
                } else {
                    Text("保存到图库")
                }
            }
        }
    }
}
