package com.privnote.app.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privnote.app.core.markdown.MarkdownView

@Composable
fun EditorRoute(
    onBack: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    DisposableEffect(Unit) {
        onDispose { viewModel.flush() }
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }
    LaunchedEffect(state.draftRecovered) {
        if (state.draftRecovered) {
            snackbarHostState.showSnackbar("已恢复上次未保存的草稿")
            viewModel.dismissDraftRecovered()
        }
    }
    LaunchedEffect(state.message) {
        val current = state.message
        if (current != null) {
            snackbarHostState.showSnackbar(current)
            viewModel.dismissMessage()
        }
    }
    BackHandler {
        viewModel.flush()
        onBack()
    }
    EditorScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = {
            viewModel.flush()
            onBack()
        },
        onTitleChange = viewModel::onTitleChange,
        onContentChange = viewModel::onContentChange,
        onCycleMode = viewModel::cycleMode,
        onSetPinned = viewModel::setPinned,
        onSetFolder = viewModel::setFolder,
        onSetTags = viewModel::setTags,
        onDelete = viewModel::delete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCycleMode: () -> Unit,
    onSetPinned: (Boolean) -> Unit,
    onSetFolder: (String) -> Unit,
    onSetTags: (String) -> Unit,
    onDelete: () -> Unit,
) {
    if (!state.loaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (state.missing) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = "笔记不存在或已被删除", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.padding(8.dp))
            Button(onClick = onBack) { Text("返回") }
        }
        return
    }

    var contentField by remember { mutableStateOf(TextFieldValue(state.content)) }
    var menuOpen by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.title.ifBlank { "未命名笔记" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!state.saved) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "保存中…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = onCycleMode) {
                        Text(
                            text = when (state.mode) {
                                EditorMode.Edit -> "编辑"
                                EditorMode.Split -> "实时"
                                EditorMode.Preview -> "预览"
                            },
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (state.pinned) "取消收藏" else "收藏") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onSetPinned(!state.pinned)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("移动到文件夹") },
                                leadingIcon = { Icon(imageVector = Icons.Outlined.Folder, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showFolderDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("编辑标签") },
                                leadingIcon = { Icon(imageVector = Icons.AutoMirrored.Outlined.Label, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showTagsDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("删除") },
                                leadingIcon = { Icon(imageVector = Icons.Outlined.Delete, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            val onFieldChange: (TextFieldValue) -> Unit = { updated ->
                contentField = updated
                onContentChange(updated.text)
            }
            when (state.mode) {
                EditorMode.Edit -> EditPane(
                    title = state.title,
                    onTitleChange = onTitleChange,
                    contentField = contentField,
                    onContentFieldChange = onFieldChange,
                    words = state.words,
                )
                EditorMode.Split -> Column(modifier = Modifier.fillMaxSize()) {
                    EditPane(
                        title = state.title,
                        onTitleChange = onTitleChange,
                        contentField = contentField,
                        onContentFieldChange = onFieldChange,
                        words = state.words,
                        modifier = Modifier.weight(1f),
                    )
                    HorizontalDivider()
                    PreviewPane(
                        content = state.content,
                        modifier = Modifier.weight(1f),
                    )
                }
                EditorMode.Preview -> PreviewPane(content = state.content)
            }
        }
    }

    if (showFolderDialog) {
        var folderText by remember { mutableStateOf(state.folder) }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("移动到文件夹") },
            text = {
                OutlinedTextField(
                    value = folderText,
                    onValueChange = { folderText = it },
                    label = { Text("文件夹路径（留空为根目录）") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetFolder(folderText.trim())
                        showFolderDialog = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("取消") }
            },
        )
    }

    if (showTagsDialog) {
        var tagsText by remember { mutableStateOf(state.tags.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { showTagsDialog = false },
            title = { Text("编辑标签") },
            text = {
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("用逗号分隔多个标签") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetTags(tagsText)
                        showTagsDialog = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTagsDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun EditPane(
    title: String,
    onTitleChange: (String) -> Unit,
    contentField: TextFieldValue,
    onContentFieldChange: (TextFieldValue) -> Unit,
    words: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                decorationBox = { inner ->
                    Box {
                        if (title.isEmpty()) {
                            Text(
                                text = "标题",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        inner()
                    }
                },
            )
            BasicTextField(
                value = contentField,
                onValueChange = onContentFieldChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 26.sp,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 120.dp),
                decorationBox = { inner ->
                    Box {
                        if (contentField.text.isEmpty()) {
                            Text(
                                text = "开始记录…（支持 Markdown）",
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        inner()
                    }
                },
            )
        }
        FormatToolbar(
            words = words,
            onAction = { transform -> onContentFieldChange(transform(contentField)) },
        )
    }
}

@Composable
private fun FormatToolbar(
    words: Int,
    onAction: ((TextFieldValue) -> TextFieldValue) -> Unit,
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onAction { MarkdownEditing.wrap(it, "**", "**", "加粗文字") } }) {
                Icon(imageVector = Icons.Filled.FormatBold, contentDescription = "加粗")
            }
            IconButton(onClick = { onAction { MarkdownEditing.wrap(it, "*", "*", "斜体文字") } }) {
                Icon(imageVector = Icons.Filled.FormatItalic, contentDescription = "斜体")
            }
            IconButton(onClick = { onAction { MarkdownEditing.toggleLinePrefix(it, "## ") } }) {
                Text(text = "H", fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { onAction { MarkdownEditing.toggleLinePrefix(it, "- ") } }) {
                Icon(imageVector = Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "列表")
            }
            IconButton(onClick = { onAction { MarkdownEditing.toggleLinePrefix(it, "- [ ] ") } }) {
                Icon(imageVector = Icons.Filled.Checklist, contentDescription = "待办")
            }
            IconButton(onClick = { onAction { MarkdownEditing.wrap(it, "`", "`", "code") } }) {
                Icon(imageVector = Icons.Filled.Code, contentDescription = "代码")
            }
            IconButton(onClick = { onAction { MarkdownEditing.toggleLinePrefix(it, "> ") } }) {
                Icon(imageVector = Icons.Filled.FormatQuote, contentDescription = "引用")
            }
            IconButton(onClick = { onAction { MarkdownEditing.wrap(it, "[", "]()", "链接文字") } }) {
                Icon(imageVector = Icons.Filled.Link, contentDescription = "链接")
            }
            Text(
                text = "$words 字",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun PreviewPane(content: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (content.isBlank()) {
            Text(
                text = "暂无内容",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            MarkdownView(
                markdown = content,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
        }
        Spacer(Modifier.padding(bottom = 64.dp))
    }
}
