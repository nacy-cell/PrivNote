package com.privnote.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.privnote.app.core.data.FileNames

@Composable
fun FolderPickerDialog(
    title: String,
    folders: List<String>,
    currentFolder: String,
    confirmLabel: String = "移动到此处",
    onConfirm: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(currentFolder) { mutableStateOf(currentFolder) }
    var creating by remember { mutableStateOf(false) }
    var newFolderPath by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                if (creating) {
                    OutlinedTextField(
                        value = newFolderPath,
                        onValueChange = { newFolderPath = it },
                        label = { Text("新文件夹路径（可用 / 分隔多级）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                creating = false
                                newFolderPath = ""
                            },
                        ) { Text("取消") }
                        TextButton(
                            enabled = FileNames.sanitizeFolder(newFolderPath).isNotEmpty(),
                            onClick = {
                                val clean = FileNames.sanitizeFolder(newFolderPath)
                                if (clean.isNotEmpty()) {
                                    onCreateFolder(clean)
                                    selected = clean
                                    creating = false
                                    newFolderPath = ""
                                }
                            },
                        ) { Text("创建并选择") }
                    }
                } else {
                    TextButton(
                        onClick = {
                            newFolderPath = if (selected.isBlank()) "" else "$selected/"
                            creating = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("新建文件夹")
                    }
                }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FolderOptionRow(
                        label = "根目录",
                        depth = 0,
                        selected = selected.isBlank(),
                        onSelect = { selected = "" },
                    )
                    folders.forEach { path ->
                        FolderOptionRow(
                            label = path.substringAfterLast('/'),
                            depth = path.count { it == '/' },
                            selected = selected == path,
                            onSelect = { selected = path },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !creating, onClick = { onConfirm(selected) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun FolderOptionRow(
    label: String,
    depth: Int,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .clickable(onClick = onSelect)
            .padding(start = 8.dp + (depth * 16).dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun CreateFolderDialog(
    parentPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var path by remember(parentPath) { mutableStateOf(if (parentPath.isBlank()) "" else "$parentPath/") }
    val clean = FileNames.sanitizeFolder(path)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建文件夹") },
        text = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("文件夹路径（可用 / 分隔多级）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = clean.isNotEmpty(),
                onClick = { if (clean.isNotEmpty()) onConfirm(clean) },
            ) { Text("创建") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun RenameFolderDialog(
    folderPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(folderPath) { mutableStateOf(folderPath.substringAfterLast('/')) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名文件夹") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("新名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim()) },
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
