package com.privnote.app.feature.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privnote.app.core.markdown.MarkdownBlock
import com.privnote.app.core.markdown.MarkdownBlocks
import com.privnote.app.core.markdown.MarkdownView
import com.privnote.app.core.data.FileNames
import com.privnote.app.core.data.NoteExportFormat
import com.privnote.app.core.model.NoteHistoryEntry
import com.privnote.app.core.search.NoteFind
import com.privnote.app.ui.components.FolderPickerDialog
import com.privnote.app.ui.util.formatTimestamp
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun EditorRoute(
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit = {},
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var externalLink by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.flush()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flush()
        }
    }
    val markdownExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(NoteExportFormat.Markdown.mimeType),
    ) { uri ->
        if (uri != null) viewModel.exportNote(uri, NoteExportFormat.Markdown)
    }
    val zipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(NoteExportFormat.MarkdownZip.mimeType),
    ) { uri ->
        if (uri != null) viewModel.exportNote(uri, NoteExportFormat.MarkdownZip)
    }
    val htmlExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(NoteExportFormat.Html.mimeType),
    ) { uri ->
        if (uri != null) viewModel.exportNote(uri, NoteExportFormat.Html)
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
    LaunchedEffect(state.linkAction) {
        when (val action = state.linkAction ?: return@LaunchedEffect) {
            is LinkAction.OpenNote -> {
                viewModel.flush()
                viewModel.consumeLinkAction()
                onOpenNote(action.noteId)
            }
            is LinkAction.OpenExternal -> {
                externalLink = action.url
                viewModel.consumeLinkAction()
            }
            is LinkAction.Missing -> {
                val message = "未找到笔记：${action.destination}"
                viewModel.consumeLinkAction()
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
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
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onImportImage = viewModel::importImage,
        onConsumePendingImage = viewModel::consumePendingImage,
        onLinkClick = viewModel::onLinkClick,
        onSetMode = viewModel::setMode,
        onToggleTask = viewModel::toggleTask,
        onSetPinned = viewModel::setPinned,
        onSetFolder = viewModel::setFolder,
        onCreateFolder = viewModel::createFolder,
        onSetTags = viewModel::setTags,
        onDelete = viewModel::delete,
        onLoadHistory = viewModel::loadHistory,
        onPreviewHistory = viewModel::previewHistory,
        onDismissHistoryPreview = viewModel::dismissHistoryPreview,
        onRestoreHistory = viewModel::restoreHistory,
        onExport = { format ->
            val name = FileNames.sanitizeSegment(state.title.ifBlank { "未命名笔记" })
            val fileName = "$name.${format.extension}"
            when (format) {
                NoteExportFormat.Markdown -> markdownExportLauncher.launch(fileName)
                NoteExportFormat.MarkdownZip -> zipExportLauncher.launch(fileName)
                NoteExportFormat.Html -> htmlExportLauncher.launch(fileName)
            }
        },
    )

    externalLink?.let { url ->
        AlertDialog(
            onDismissRequest = { externalLink = null },
            title = { Text("外部链接") },
            text = { Text("应用不联网，无法直接打开外部链接：\n$url") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        manager.setPrimaryClip(ClipData.newPlainText("链接", url))
                        externalLink = null
                        scope.launch { snackbarHostState.showSnackbar("已复制链接") }
                    },
                ) { Text("复制链接") }
            },
            dismissButton = {
                TextButton(onClick = { externalLink = null }) { Text("关闭") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String, Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onImportImage: (Uri) -> Unit,
    onConsumePendingImage: () -> Unit,
    onLinkClick: (String) -> Unit,
    onSetMode: (EditorMode) -> Unit,
    onToggleTask: (Int) -> Unit,
    onSetPinned: (Boolean) -> Unit,
    onSetFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onSetTags: (String) -> Unit,
    onDelete: () -> Unit,
    onLoadHistory: () -> Unit,
    onPreviewHistory: (String) -> Unit,
    onDismissHistoryPreview: () -> Unit,
    onRestoreHistory: (String) -> Unit,
    onExport: (NoteExportFormat) -> Unit,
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
    var modeMenuOpen by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var imageSelection by remember { mutableStateOf<TextRange?>(null) }
    var liveBlocks by remember { mutableStateOf<List<MarkdownBlock>>(emptyList()) }
    var liveBase by remember { mutableStateOf("") }
    var activeBlock by remember { mutableStateOf<MarkdownBlock?>(null) }
    var activeField by remember { mutableStateOf(TextFieldValue("")) }
    var findVisible by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findIndex by remember { mutableStateOf(0) }
    val findHighlightBackground = MaterialTheme.colorScheme.tertiaryContainer
    val findMatches = remember(state.content, findQuery, findVisible) {
        if (findVisible) NoteFind.matches(state.content, findQuery) else emptyList()
    }
    val safeFindIndex = if (findMatches.isEmpty()) 0 else findIndex.coerceIn(0, findMatches.lastIndex)
    val previewHighlightTerms = if (findQuery.isNotBlank()) {
        listOf(findQuery.trim())
    } else {
        state.highlightTerms
    }
    val previewFocusLine = if (findVisible && findMatches.isNotEmpty()) {
        findMatches[safeFindIndex].line
    } else {
        state.focusLine
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImportImage(uri)
    }

    LaunchedEffect(findQuery) {
        findIndex = 0
    }

    LaunchedEffect(findVisible, findQuery, safeFindIndex, state.mode) {
        if (!findVisible || (state.mode != EditorMode.Edit && state.mode != EditorMode.Split)) {
            return@LaunchedEffect
        }
        val match = findMatches.getOrNull(safeFindIndex) ?: return@LaunchedEffect
        if (match.end <= contentField.text.length) {
            contentField = contentField.copy(selection = TextRange(match.start, match.end))
        }
    }

    fun commitLive() {
        val current = activeBlock ?: return
        val full = MarkdownBlocks.replaceBlock(liveBase, current, activeField.text)
        liveBase = full
        liveBlocks = MarkdownBlocks.split(full)
        activeBlock = null
        activeField = TextFieldValue("")
    }

    fun activateBlock(target: MarkdownBlock) {
        val old = activeBlock
        val full = if (old != null) MarkdownBlocks.replaceBlock(liveBase, old, activeField.text) else state.content
        val delta = if (old != null) full.length - liveBase.length else 0
        val adjustedStart = if (old != null && target.start >= old.end) target.start + delta else target.start
        val blocks = MarkdownBlocks.split(full)
        val found = blocks.firstOrNull { it.start == adjustedStart }
            ?: blocks.firstOrNull { it.start <= adjustedStart && adjustedStart <= it.end }
        liveBase = full
        liveBlocks = blocks
        activeBlock = found
        activeField = found?.let { TextFieldValue(it.raw, TextRange(it.raw.length)) } ?: TextFieldValue("")
    }

    val changeMode: (EditorMode) -> Unit = { newMode ->
        if (newMode != state.mode) {
            if (state.mode == EditorMode.Live) commitLive()
            if (newMode == EditorMode.Live) {
                activeBlock = null
                activeField = TextFieldValue("")
                liveBase = state.content
                liveBlocks = MarkdownBlocks.split(state.content)
            }
            onSetMode(newMode)
        }
    }

    LaunchedEffect(state.mode) {
        if (state.mode == EditorMode.Live) {
            activeBlock = null
            activeField = TextFieldValue("")
            liveBase = state.content
            liveBlocks = MarkdownBlocks.split(state.content)
        }
    }

    LaunchedEffect(state.content, state.mode, activeBlock) {
        if (state.mode == EditorMode.Live && activeBlock == null) {
            liveBase = state.content
            liveBlocks = MarkdownBlocks.split(state.content)
        }
    }

    LaunchedEffect(state.content) {
        if (state.content != contentField.text) {
            val start = contentField.selection.start.coerceIn(0, state.content.length)
            val end = contentField.selection.end.coerceIn(0, state.content.length)
            contentField = contentField.copy(
                text = state.content,
                selection = TextRange(start, end),
                composition = null,
            )
        }
    }

    LaunchedEffect(state.pendingImage) {
        val path = state.pendingImage ?: return@LaunchedEffect
        val alt = path.substringAfterLast('/').substringBeforeLast('.')
        val snippet = "![$alt]($path)"
        val liveTarget = if (state.mode == EditorMode.Live) activeBlock else null
        if (liveTarget != null) {
            var liveField = activeField
            imageSelection?.let { range ->
                val start = range.min.coerceIn(0, liveField.text.length)
                val end = range.max.coerceIn(0, liveField.text.length)
                liveField = liveField.copy(selection = TextRange(start, end))
            }
            liveField = MarkdownEditing.insertBlock(liveField, snippet)
            activeField = liveField
            val full = MarkdownBlocks.replaceBlock(liveBase, liveTarget, liveField.text)
            onContentChange(full, false)
            imageSelection = null
            onConsumePendingImage()
            return@LaunchedEffect
        }
        var field = contentField
        imageSelection?.let { range ->
            val start = range.min.coerceIn(0, field.text.length)
            val end = range.max.coerceIn(0, field.text.length)
            field = field.copy(selection = TextRange(start, end))
        }
        field = MarkdownEditing.insertBlock(field, snippet)
        contentField = field
        onContentChange(field.text, false)
        imageSelection = null
        onConsumePendingImage()
    }

    val filesDir = LocalContext.current.filesDir
    val imageResolver = remember(state.noteId, state.folder, filesDir) {
        val base = runCatching { filesDir.canonicalFile }.getOrDefault(filesDir)
        val prefix = base.path + File.separator
        val noteFolder = state.folder
        val noteId = state.noteId
        val resolver: (String) -> File? = { raw ->
            val path = raw.trim()
            if (path.isEmpty() || path.contains("://") || path.startsWith("data:")) {
                null
            } else {
                listOf(
                    File(base, path),
                    File(base, "notes/$noteFolder/$path"),
                    File(base, "notes/$path"),
                    File(base, "attachments/$noteId/$path"),
                ).mapNotNull { candidate ->
                    runCatching { candidate.canonicalFile }.getOrNull()
                }.firstOrNull { candidate ->
                    candidate.isFile && candidate.path.startsWith(prefix)
                }
            }
        }
        resolver
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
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
                        if (state.folder.isNotBlank()) {
                            Text(
                                text = state.folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                    IconButton(
                        onClick = {
                            if (findVisible) {
                                findVisible = false
                                findQuery = ""
                                findIndex = 0
                            } else {
                                findVisible = true
                            }
                        },
                    ) {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = "查找")
                    }
                    Box {
                        TextButton(onClick = { modeMenuOpen = true }) {
                            Text(text = modeLabel(state.mode))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "切换显示模式",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                            EditorMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = modeLabel(mode),
                                            fontWeight = if (mode == state.mode) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    trailingIcon = if (mode == state.mode) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "当前模式",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        modeMenuOpen = false
                                        changeMode(mode)
                                    },
                                )
                            }
                        }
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
                                text = { Text("版本历史") },
                                leadingIcon = { Icon(imageVector = Icons.Filled.History, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    commitLive()
                                    showHistoryDialog = true
                                    onLoadHistory()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("导出笔记") },
                                leadingIcon = { Icon(imageVector = Icons.Filled.FileUpload, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showExportDialog = true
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            if (findVisible) {
                FindBar(
                    query = findQuery,
                    onQueryChange = { findQuery = it },
                    matchCount = findMatches.size,
                    currentIndex = safeFindIndex,
                    onPrevious = {
                        if (findMatches.isNotEmpty()) {
                            findIndex = (safeFindIndex - 1 + findMatches.size) % findMatches.size
                        }
                    },
                    onNext = {
                        if (findMatches.isNotEmpty()) {
                            findIndex = (safeFindIndex + 1) % findMatches.size
                        }
                    },
                    onClose = {
                        findVisible = false
                        findQuery = ""
                        findIndex = 0
                    },
                )
            }
            val onFieldChange: (TextFieldValue) -> Unit = { updated ->
                contentField = updated
                onContentChange(updated.text, updated.composition != null)
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (state.mode) {
                    EditorMode.Live -> Column(modifier = Modifier.fillMaxSize()) {
                        val block = activeBlock
                        if (liveBlocks.isEmpty() && block == null) {
                            LiveEmptyPane(
                                title = state.title,
                                content = state.content,
                                onContentChange = { value ->
                                    onContentChange(value, false)
                                    val blocks = MarkdownBlocks.split(value)
                                    if (blocks.isNotEmpty()) {
                                        val first = blocks.first()
                                        liveBase = value
                                        liveBlocks = blocks
                                        activeBlock = first
                                        activeField = TextFieldValue(
                                            first.raw,
                                            TextRange(first.raw.length),
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            LivePane(
                                title = state.title.ifBlank { "未命名笔记" },
                                blocks = liveBlocks,
                                activeBlock = block,
                                activeField = activeField,
                                onActiveFieldChange = { sourceBlock, updated ->
                                    val currentBlock = activeBlock
                                    if (currentBlock != null && currentBlock == sourceBlock) {
                                        activeField = updated
                                        val full = MarkdownBlocks.replaceBlock(
                                            liveBase,
                                            currentBlock,
                                            updated.text,
                                        )
                                        onContentChange(full, updated.composition != null)
                                    }
                                },
                                onActivate = { target -> activateBlock(target) },
                                imageResolver = imageResolver,
                                onOpenLink = onLinkClick,
                                onToggleTask = onToggleTask,
                                focusLine = previewFocusLine,
                                highlightTerms = previewHighlightTerms,
                                modifier = Modifier.weight(1f),
                            )
                            if (block != null) {
                                FormatToolbar(
                                    words = state.words,
                                    canUndo = state.canUndo,
                                    canRedo = state.canRedo,
                                    onUndo = {
                                        commitLive()
                                        onUndo()
                                    },
                                    onRedo = {
                                        commitLive()
                                        onRedo()
                                    },
                                    onPickImage = {
                                        imageSelection = activeField.selection
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    onAction = { transform ->
                                        val updated = transform(activeField)
                                        activeField = updated
                                        val currentBlock = activeBlock
                                        if (currentBlock != null) {
                                            val full = MarkdownBlocks.replaceBlock(
                                                liveBase,
                                                currentBlock,
                                                updated.text,
                                            )
                                            onContentChange(full, updated.composition != null)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    EditorMode.Edit -> EditPane(
                        title = state.title,
                        onTitleChange = onTitleChange,
                        contentField = contentField,
                        onContentFieldChange = onFieldChange,
                        words = state.words,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onPickImage = {
                            imageSelection = contentField.selection
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        highlightQuery = if (findVisible) findQuery else "",
                        highlightBackground = findHighlightBackground,
                    )
                    EditorMode.Split -> Column(modifier = Modifier.fillMaxSize()) {
                        EditPane(
                            title = state.title,
                            onTitleChange = onTitleChange,
                            contentField = contentField,
                            onContentFieldChange = onFieldChange,
                            words = state.words,
                            canUndo = state.canUndo,
                            canRedo = state.canRedo,
                            onUndo = onUndo,
                            onRedo = onRedo,
                            onPickImage = {
                                imageSelection = contentField.selection
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            highlightQuery = if (findVisible) findQuery else "",
                            highlightBackground = findHighlightBackground,
                            modifier = Modifier.weight(1f),
                        )
                        HorizontalDivider()
                        PreviewPane(
                            title = "",
                            content = state.content,
                            imageResolver = imageResolver,
                            onToggleTask = onToggleTask,
                            onOpenLink = onLinkClick,
                            focusLine = previewFocusLine,
                            highlightTerms = previewHighlightTerms,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    EditorMode.Preview -> PreviewPane(
                        title = state.title.ifBlank { "未命名笔记" },
                        content = state.content,
                        imageResolver = imageResolver,
                        onToggleTask = onToggleTask,
                        onOpenLink = onLinkClick,
                        focusLine = previewFocusLine,
                        highlightTerms = previewHighlightTerms,
                    )
                }
            }
        }
    }

    if (showFolderDialog) {
        FolderPickerDialog(
            title = "移动到文件夹",
            folders = state.folders,
            currentFolder = state.folder,
            onConfirm = { folder ->
                onSetFolder(folder)
                showFolderDialog = false
            },
            onCreateFolder = onCreateFolder,
            onDismiss = { showFolderDialog = false },
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = {
                showHistoryDialog = false
                onDismissHistoryPreview()
            },
            title = { Text("版本历史") },
            text = {
                if (state.historyEntries.isEmpty()) {
                    Text(
                        text = "还没有历史版本。编辑并保存后会自动保留旧版本快照。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        state.historyEntries.forEach { entry ->
                            HistoryEntryRow(entry = entry, onClick = { onPreviewHistory(entry.fileName) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHistoryDialog = false
                        onDismissHistoryPreview()
                    },
                ) { Text("关闭") }
            },
        )
    }

    state.historyPreview?.let { preview ->
        val timestamp = preview.fileName.removeSuffix(".md").toLongOrNull()
        AlertDialog(
            onDismissRequest = onDismissHistoryPreview,
            title = {
                Text(
                    text = if (timestamp != null) "历史版本 · ${formatTimestamp(timestamp)}" else "历史版本预览",
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (preview.content.isBlank()) {
                        Text(
                            text = "（空内容）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        MarkdownView(
                            markdown = preview.content,
                            imageResolver = imageResolver,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHistoryDialog = false
                        onRestoreHistory(preview.fileName)
                    },
                ) { Text("恢复此版本") }
            },
            dismissButton = {
                TextButton(onClick = onDismissHistoryPreview) { Text("返回") }
            },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("导出笔记") },
            text = {
                Column {
                    ExportOption(
                        title = "Markdown（.md）",
                        description = "仅导出 Markdown 源文件",
                        onClick = {
                            showExportDialog = false
                            onExport(NoteExportFormat.Markdown)
                        },
                    )
                    ExportOption(
                        title = "Markdown + 附件（.zip）",
                        description = "包含笔记引用的本地图片",
                        onClick = {
                            showExportDialog = false
                            onExport(NoteExportFormat.MarkdownZip)
                        },
                    )
                    ExportOption(
                        title = "HTML（自包含）",
                        description = "内联样式，图片以 Base64 内嵌",
                        onClick = {
                            showExportDialog = false
                            onExport(NoteExportFormat.Html)
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("取消") }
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
private fun HistoryEntryRow(entry: NoteHistoryEntry, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = formatTimestamp(entry.timestamp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${entry.sizeBytes} 字节",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExportOption(title: String, description: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FindBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    currentIndex: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Surface(tonalElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = "在笔记中查找…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            if (query.isNotBlank()) {
                Text(
                    text = if (matchCount == 0) "无匹配" else "${currentIndex + 1}/$matchCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPrevious, enabled = matchCount > 0) {
                Icon(imageVector = Icons.Filled.KeyboardArrowUp, contentDescription = "上一个")
            }
            IconButton(onClick = onNext, enabled = matchCount > 0) {
                Icon(imageVector = Icons.Filled.KeyboardArrowDown, contentDescription = "下一个")
            }
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = "关闭查找")
            }
        }
    }
}

private class FindHighlightTransformation(
    private val query: String,
    private val background: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val matches = NoteFind.matches(text.text, query)
        if (matches.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val highlighted = buildAnnotatedString {
            append(text)
            for (match in matches) {
                addStyle(SpanStyle(background = background), match.start, match.end)
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

@Composable
private fun EditPane(
    title: String,
    onTitleChange: (String) -> Unit,
    contentField: TextFieldValue,
    onContentFieldChange: (TextFieldValue) -> Unit,
    words: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPickImage: () -> Unit,
    highlightQuery: String,
    highlightBackground: Color,
    modifier: Modifier = Modifier,
) {
    val visualTransformation = remember(highlightQuery, highlightBackground) {
        if (highlightQuery.isBlank()) {
            VisualTransformation.None
        } else {
            FindHighlightTransformation(highlightQuery, highlightBackground)
        }
    }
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
                visualTransformation = visualTransformation,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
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
                                style = MaterialTheme.typography.bodyLarge,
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
            canUndo = canUndo,
            canRedo = canRedo,
            onUndo = onUndo,
            onRedo = onRedo,
            onPickImage = onPickImage,
            onAction = { transform -> onContentFieldChange(transform(contentField)) },
        )
    }
}

@Composable
private fun FormatToolbar(
    words: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPickImage: () -> Unit,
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
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Redo, contentDescription = "重做")
            }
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
            IconButton(onClick = onPickImage) {
                Icon(imageVector = Icons.Outlined.Image, contentDescription = "插入图片")
            }
            IconButton(onClick = { onAction { MarkdownEditing.insertTable(it) } }) {
                Icon(imageVector = Icons.Filled.TableChart, contentDescription = "表格")
            }
            IconButton(onClick = { onAction { MarkdownEditing.insertCodeBlock(it) } }) {
                Icon(imageVector = Icons.Filled.DataObject, contentDescription = "代码块")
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

private fun modeLabel(mode: EditorMode): String = when (mode) {
    EditorMode.Live -> "实时"
    EditorMode.Preview -> "预览"
    EditorMode.Edit -> "编辑"
    EditorMode.Split -> "分栏"
}

@Composable
private fun LiveEmptyPane(
    title: String,
    content: String,
    onContentChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
        }
        BasicTextField(
            value = content,
            onValueChange = onContentChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 120.dp),
            decorationBox = { inner ->
                Box {
                    if (content.isEmpty()) {
                        Text(
                            text = "开始记录…（支持 Markdown）",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun LivePane(
    title: String,
    blocks: List<MarkdownBlock>,
    activeBlock: MarkdownBlock?,
    activeField: TextFieldValue,
    onActiveFieldChange: (MarkdownBlock, TextFieldValue) -> Unit,
    onActivate: (MarkdownBlock) -> Unit,
    imageResolver: ((String) -> File?)?,
    onOpenLink: ((String) -> Unit)?,
    onToggleTask: ((Int) -> Unit)?,
    focusLine: Int,
    highlightTerms: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
        }
        blocks.forEachIndexed { index, block ->
            key(index) {
                if (activeBlock == block) {
                    ActiveBlockEditor(
                        block = block,
                        field = activeField,
                        onChange = { updated -> onActiveFieldChange(block, updated) },
                    )
                } else {
                    val nextStart = blocks.getOrNull(index + 1)?.startLine ?: Int.MAX_VALUE
                    val localFocus = if (focusLine >= block.startLine && focusLine < nextStart) {
                        focusLine - block.startLine
                    } else {
                        -1
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onActivate(block) }
                            .padding(vertical = 2.dp),
                    ) {
                        MarkdownView(
                            markdown = block.raw,
                            imageResolver = imageResolver,
                            onToggleTask = onToggleTask,
                            onOpenLink = onOpenLink,
                            focusLine = localFocus,
                            highlightTerms = highlightTerms,
                            lineOffset = block.startLine,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.padding(bottom = 96.dp))
    }
}

@Composable
private fun ActiveBlockEditor(
    block: MarkdownBlock,
    field: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(block.start) {
        runCatching { focusRequester.requestFocus() }
    }
    Surface(
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        BasicTextField(
            value = field,
            onValueChange = onChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun PreviewPane(
    title: String,
    content: String,
    imageResolver: ((String) -> File?)?,
    onToggleTask: ((Int) -> Unit)?,
    onOpenLink: ((String) -> Unit)? = null,
    focusLine: Int = -1,
    highlightTerms: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
        }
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
                imageResolver = imageResolver,
                onToggleTask = onToggleTask,
                onOpenLink = onOpenLink,
                focusLine = focusLine,
                highlightTerms = highlightTerms,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
        }
        Spacer(Modifier.padding(bottom = 64.dp))
    }
}
