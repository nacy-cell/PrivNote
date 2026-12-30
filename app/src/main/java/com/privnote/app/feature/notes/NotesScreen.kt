package com.privnote.app.feature.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privnote.app.core.data.ImportConflictStrategy
import com.privnote.app.core.data.NoteEntity
import com.privnote.app.core.data.NoteTemplate
import com.privnote.app.core.data.NoteTemplates
import com.privnote.app.ui.components.CreateFolderDialog
import com.privnote.app.ui.components.FolderPickerDialog
import com.privnote.app.ui.components.RenameFolderDialog
import com.privnote.app.ui.util.formatTimestamp
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun NotesRoute(
    onOpenNote: (String) -> Unit,
    onCreateNote: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val current = message
        if (current != null) {
            snackbarHostState.showSnackbar(current)
            viewModel.consumeMessage()
        }
    }
    var pendingImportStrategy by remember { mutableStateOf(ImportConflictStrategy.KeepBoth) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importFrom(uri, pendingImportStrategy)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    NotesScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onFilterChange = viewModel::setFilter,
        onCreateNote = { viewModel.createNote(onCreateNote) },
        onCreateFromTemplate = { template -> viewModel.createFromTemplate(template, onCreateNote) },
        onOpenDailyNote = { viewModel.openDailyNote(onCreateNote) },
        onOpenNote = onOpenNote,
        onTogglePinned = { note -> viewModel.togglePinned(note.id, note.pinned) },
        onMoveNote = viewModel::moveNote,
        onDeleteNote = viewModel::deleteNote,
        onCreateFolder = { path, onResult -> viewModel.createFolder(path, onResult) },
        onRenameFolder = viewModel::renameFolder,
        onDeleteFolder = viewModel::deleteFolder,
        onOpenSearch = onOpenSearch,
        onOpenTrash = onOpenTrash,
        onOpenSettings = onOpenSettings,
        onImport = { strategy ->
            pendingImportStrategy = strategy
            importLauncher.launch(arrayOf("text/*", "application/zip", "application/octet-stream"))
        },
        onExport = {
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
            exportLauncher.launch("privnote-backup-$stamp.zip")
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesUiState,
    snackbarHostState: SnackbarHostState,
    onFilterChange: (NoteFilter) -> Unit,
    onCreateNote: () -> Unit,
    onCreateFromTemplate: (NoteTemplate) -> Unit,
    onOpenDailyNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onTogglePinned: (NoteEntity) -> Unit,
    onMoveNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onCreateFolder: (String, (String?) -> Unit) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onImport: (ImportConflictStrategy) -> Unit,
    onExport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importStrategy by remember { mutableStateOf(ImportConflictStrategy.KeepBoth) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var createFolderParent by remember { mutableStateOf("") }
    var renameFolderTarget by remember { mutableStateOf<String?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<String?>(null) }
    var moveNoteTarget by remember { mutableStateOf<NoteEntity?>(null) }
    var deleteNoteTarget by remember { mutableStateOf<NoteEntity?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    state = state,
                    onSelectFilter = { filter ->
                        onFilterChange(filter)
                        closeDrawer()
                    },
                    onOpenTrash = {
                        closeDrawer()
                        onOpenTrash()
                    },
                    onOpenSettings = {
                        closeDrawer()
                        onOpenSettings()
                    },
                    onCreateRootFolder = {
                        createFolderParent = ""
                        showCreateFolder = true
                        closeDrawer()
                    },
                    onCreateChildFolder = { path ->
                        createFolderParent = path
                        showCreateFolder = true
                        closeDrawer()
                    },
                    onRenameFolder = { path ->
                        renameFolderTarget = path
                        closeDrawer()
                    },
                    onDeleteFolder = { path ->
                        deleteFolderTarget = path
                        closeDrawer()
                    },
                )
            }
        },
    ) {
        val currentFolder = (state.filter as? NoteFilter.Folder)?.path
        val titleText = when (val filter = state.filter) {
            NoteFilter.All -> "PrivNote"
            NoteFilter.Pinned -> "收藏"
            is NoteFilter.Folder -> filter.path.substringAfterLast('/')
            is NoteFilter.Tag -> "#${filter.name}"
        }
        val parentPath = currentFolder?.substringBeforeLast('/', "")?.takeIf { it.isNotBlank() }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(text = titleText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (parentPath != null) {
                                Text(
                                    text = parentPath,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(imageVector = Icons.Filled.Menu, contentDescription = "打开文件夹菜单")
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSearch) {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = "搜索")
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "更多")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("从模板新建") },
                                    leadingIcon = { Icon(imageVector = Icons.Outlined.Description, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        showTemplateDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("打开今日笔记") },
                                    leadingIcon = { Icon(imageVector = Icons.Filled.DateRange, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onOpenDailyNote()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("导入笔记（.md / .zip）") },
                                    leadingIcon = { Icon(imageVector = Icons.Filled.FileDownload, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        showImportDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("导出全部为 Zip") },
                                    leadingIcon = { Icon(imageVector = Icons.Filled.FileUpload, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onExport()
                                    },
                                )
                            }
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onCreateNote,
                    icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                    text = { Text("新建笔记") },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                FilterRow(state = state, onFilterChange = onFilterChange)
                val subfolders = if (currentFolder != null) {
                    val prefix = "$currentFolder/"
                    state.folders.filter { folder ->
                        folder.startsWith(prefix) && !folder.removePrefix(prefix).contains('/')
                    }
                } else {
                    emptyList()
                }
                if (!state.loading && state.notes.isEmpty() && subfolders.isEmpty()) {
                    EmptyNotes(inFolder = currentFolder != null)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (subfolders.isNotEmpty()) {
                            items(subfolders, key = { "folder:$it" }) { folder ->
                                FolderCard(
                                    name = folder.substringAfterLast('/'),
                                    count = state.folderCounts[folder] ?: 0,
                                    onClick = { onFilterChange(NoteFilter.Folder(folder)) },
                                )
                            }
                        }
                        items(state.notes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onOpen = { onOpenNote(note.id) },
                                onTogglePinned = { onTogglePinned(note) },
                                onMove = { moveNoteTarget = note },
                                onDelete = { deleteNoteTarget = note },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text("从模板新建") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    NoteTemplates.builtIn.forEach { template ->
                        TextButton(
                            onClick = {
                                showTemplateDialog = false
                                onCreateFromTemplate(template)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(text = template.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = template.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplateDialog = false }) { Text("取消") }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("导入笔记") },
            text = {
                Column {
                    Text(
                        text = "遇到同名笔记时：",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ImportConflictStrategy.entries.forEach { strategy ->
                        val label = when (strategy) {
                            ImportConflictStrategy.Skip -> "跳过"
                            ImportConflictStrategy.Overwrite -> "覆盖"
                            ImportConflictStrategy.KeepBoth -> "保留两份"
                        }
                        val description = when (strategy) {
                            ImportConflictStrategy.Skip -> "保留现有笔记，不导入重复项"
                            ImportConflictStrategy.Overwrite -> "用导入内容替换同名笔记"
                            ImportConflictStrategy.KeepBoth -> "将导入内容另存为新笔记"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { importStrategy = strategy }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = importStrategy == strategy,
                                onClick = { importStrategy = strategy },
                            )
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(text = label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        onImport(importStrategy)
                    },
                ) { Text("选择文件") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("取消") }
            },
        )
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            parentPath = createFolderParent,
            onConfirm = { path ->
                onCreateFolder(path) { }
                showCreateFolder = false
            },
            onDismiss = { showCreateFolder = false },
        )
    }

    renameFolderTarget?.let { target ->
        RenameFolderDialog(
            folderPath = target,
            onConfirm = { newName ->
                onRenameFolder(target, newName)
                renameFolderTarget = null
            },
            onDismiss = { renameFolderTarget = null },
        )
    }

    deleteFolderTarget?.let { target ->
        val count = state.folderCounts[target] ?: 0
        val name = target.substringAfterLast('/')
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text("删除文件夹") },
            text = {
                Text(
                    if (count > 0) {
                        "确定删除文件夹「$name」？其中的 $count 篇笔记将移入回收站。"
                    } else {
                        "确定删除空文件夹「$name」？"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(target)
                        deleteFolderTarget = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) { Text("取消") }
            },
        )
    }

    moveNoteTarget?.let { note ->
        FolderPickerDialog(
            title = "移动「${note.title}」到",
            folders = state.folders,
            currentFolder = note.folder,
            onConfirm = { folder ->
                if (folder != note.folder) onMoveNote(note.id, folder)
                moveNoteTarget = null
            },
            onCreateFolder = { path -> onCreateFolder(path) { } },
            onDismiss = { moveNoteTarget = null },
        )
    }

    deleteNoteTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { deleteNoteTarget = null },
            title = { Text("删除笔记") },
            text = { Text("确定将「${note.title}」移入回收站？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteNote(note.id)
                        deleteNoteTarget = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteNoteTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DrawerContent(
    state: NotesUiState,
    onSelectFilter: (NoteFilter) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateRootFolder: () -> Unit,
    onCreateChildFolder: (String) -> Unit,
    onRenameFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = "PrivNote",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text("全部笔记") },
            icon = { Icon(imageVector = Icons.Outlined.Description, contentDescription = null) },
            selected = state.filter is NoteFilter.All,
            onClick = { onSelectFilter(NoteFilter.All) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text("收藏") },
            icon = { Icon(imageVector = Icons.Outlined.PushPin, contentDescription = null) },
            selected = state.filter is NoteFilter.Pinned,
            onClick = { onSelectFilter(NoteFilter.Pinned) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text("回收站") },
            icon = { Icon(imageVector = Icons.Outlined.Delete, contentDescription = null) },
            selected = false,
            onClick = onOpenTrash,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text("设置") },
            icon = { Icon(imageVector = Icons.Outlined.Settings, contentDescription = null) },
            selected = false,
            onClick = onOpenSettings,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 24.dp, end = 12.dp),
        ) {
            Text(
                text = "文件夹",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCreateRootFolder) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "新建文件夹")
            }
        }
        if (state.folders.isEmpty()) {
            Text(
                text = "还没有文件夹，点击 + 创建",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        } else {
            state.folders.forEach { path ->
                FolderDrawerRow(
                    path = path,
                    count = state.folderCounts[path] ?: 0,
                    selected = (state.filter as? NoteFilter.Folder)?.path == path,
                    onSelect = { onSelectFilter(NoteFilter.Folder(path)) },
                    onCreateChild = { onCreateChildFolder(path) },
                    onRename = { onRenameFolder(path) },
                    onDelete = { onDeleteFolder(path) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FolderDrawerRow(
    path: String,
    count: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onCreateChild: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val depth = path.count { it == '/' }
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(container)
            .clickable(onClick = onSelect)
            .heightIn(min = 44.dp)
            .padding(start = 14.dp + (depth * 14).dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = path.substringAfterLast('/'),
            style = MaterialTheme.typography.bodyMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "文件夹操作",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("新建子文件夹") },
                    onClick = {
                        menuOpen = false
                        onCreateChild()
                    },
                )
                DropdownMenuItem(
                    text = { Text("重命名") },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("删除文件夹") },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun FilterRow(state: NotesUiState, onFilterChange: (NoteFilter) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.filter is NoteFilter.All,
                onClick = { onFilterChange(NoteFilter.All) },
                label = { Text("全部") },
            )
        }
        item {
            FilterChip(
                selected = state.filter is NoteFilter.Pinned,
                onClick = { onFilterChange(NoteFilter.Pinned) },
                label = { Text("收藏") },
            )
        }
        val folder = state.filter as? NoteFilter.Folder
        if (folder != null) {
            item(key = "folder:${folder.path}") {
                FilterChip(
                    selected = true,
                    onClick = {},
                    label = { Text(folder.path, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
        items(state.tags) { tag ->
            FilterChip(
                selected = state.filter == NoteFilter.Tag(tag),
                onClick = { onFilterChange(NoteFilter.Tag(tag)) },
                label = { Text("#$tag") },
            )
        }
    }
}

@Composable
private fun FolderCard(name: String, count: Int, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$count 篇",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteCard(
    note: NoteEntity,
    onOpen: () -> Unit,
    onTogglePinned: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    ElevatedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onTogglePinned, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.pinned) "取消收藏" else "收藏",
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "笔记操作",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("移动到文件夹") },
                            leadingIcon = { Icon(imageVector = Icons.Outlined.Folder, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onMove()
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
            }
            if (note.excerpt.isNotBlank()) {
                Text(
                    text = note.excerpt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp, top = 2.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp, end = 8.dp),
            ) {
                if (note.folder.isNotBlank()) {
                    Text(
                        text = note.folder,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                note.tags.take(3).forEach { tag ->
                    Text(
                        text = "#$tag",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatTimestamp(note.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyNotes(inFolder: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (inFolder) Icons.Outlined.Folder else Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(text = if (inFolder) "此文件夹为空" else "还没有笔记", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (inFolder) {
                    "点击右下角「新建笔记」在此文件夹中记录"
                } else {
                    "点击右下角「新建笔记」开始记录，或从左上角菜单管理文件夹与导入 Markdown"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
    }
}
