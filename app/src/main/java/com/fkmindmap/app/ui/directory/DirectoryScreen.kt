package com.fkmindmap.app.ui.directory

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fkmindmap.app.data.model.Folder
import com.fkmindmap.app.data.model.MindMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryScreen(
    windowSizeClass: WindowSizeClass,
    onMindMapClick: (String) -> Unit = {},
    viewModel: DirectoryViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCompact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("FKMindMap") },
                actions = {
                    if (!isCompact) {
                        IconButton(onClick = { viewModel.showNewFolderDialog() }) {
                            Icon(Icons.Default.Folder, contentDescription = "新建文件夹")
                        }
                    }
                    IconButton(onClick = { viewModel.showNewMindMapDialog() }) {
                        Icon(Icons.Default.Add, contentDescription = "新建思维导图")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "加载中...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            if (isCompact) {
                // Phone layout - single column
                DirectoryList(
                    mindMaps = uiState.mindMaps,
                    folders = uiState.folders,
                    onMindMapClick = onMindMapClick,
                    onItemRename = { viewModel.showRenameDialog(it) },
                    onItemDelete = { viewModel.showDeleteDialog(it) },
                    modifier = Modifier.padding(paddingValues)
                )
            } else {
                // Tablet layout - two column
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    // Left: Folder tree
                    FolderTree(
                        folders = uiState.folders,
                        onFolderClick = { /* TODO: Navigate into folder */ },
                        modifier = Modifier
                            .weight(0.3f)
                            .fillMaxHeight()
                    )
                    Divider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                    )
                    // Right: Mind map list
                    DirectoryList(
                        mindMaps = uiState.mindMaps,
                        folders = uiState.folders,
                        onMindMapClick = onMindMapClick,
                        onItemRename = { viewModel.showRenameDialog(it) },
                        onItemDelete = { viewModel.showDeleteDialog(it) },
                        modifier = Modifier
                            .weight(0.7f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }

    // Dialogs
    if (uiState.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteDialog() },
            title = { Text("确认删除") },
            text = { Text("确定要删除这个内容吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDelete() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDeleteDialog() }) {
                    Text("取消")
                }
            }
        )
    }

    if (uiState.showNewFolderDialog) {
        NewFolderDialog(
            onDismiss = { viewModel.dismissNewFolderDialog() },
            onConfirm = { name -> viewModel.createFolder(name) }
        )
    }

    if (uiState.showRenameDialog) {
        RenameDialog(
            currentName = (uiState.selectedItem as? MindMap)?.name ?: "",
            onDismiss = { viewModel.dismissRenameDialog() },
            onConfirm = { name -> viewModel.confirmRename(name) }
        )
    }

    if (uiState.showNewMindMapDialog) {
        NewMindMapDialog(
            onDismiss = { viewModel.dismissNewMindMapDialog() },
            onConfirm = { name -> viewModel.createMindMap(name, onMindMapClick) }
        )
    }

    // Toast
    uiState.toastMessage?.let { message ->
        LaunchedEffect(message) {
            kotlinx.coroutines.delay(2000)
            viewModel.clearToast()
        }
    }
}

@Composable
private fun DirectoryList(
    mindMaps: List<MindMap>,
    folders: List<Folder>,
    onMindMapClick: (String) -> Unit,
    onItemRename: (Any) -> Unit,
    onItemDelete: (Any) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = folders + mindMaps

    if (items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🧠", style = MaterialTheme.typography.displayLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "还没有思维导图",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize()
        ) {
            items(items, key = {
                when (it) {
                    is MindMap -> "mindmap:${it.id}"
                    is Folder -> "folder:${it.id}"
                    else -> "unknown:${it.hashCode()}"
                }
            }) { item ->
                when (item) {
                    is MindMap -> MindMapItem(
                        mindMap = item,
                        onClick = { onMindMapClick(item.id) },
                        onRename = { onItemRename(item) },
                        onDelete = { onItemDelete(item) }
                    )
                    is Folder -> FolderItem(
                        folder = item,
                        onClick = { /* TODO */ },
                        onLongClick = { onItemDelete(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MindMapItem(
    mindMap: MindMap,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = {
            Text(
                mindMap.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Text(
                "更新于 ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(mindMap.updatedAt))}",
                style = MaterialTheme.typography.bodySmall
            )
        },
        leadingContent = {
            Text("🧠", style = MaterialTheme.typography.headlineMedium)
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名") },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderItem(
    folder: Folder,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(
                folder.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Text("文件夹", style = MaterialTheme.typography.bodySmall)
        },
        leadingContent = {
            Text("📁", style = MaterialTheme.typography.headlineMedium)
        },
        trailingContent = {
            Text("›", style = MaterialTheme.typography.bodyLarge)
        },
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    )
}

@Composable
private fun FolderTree(
    folders: List<Folder>,
    onFolderClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier) {
        items(folders, key = { "folder:${it.id}" }) { folder ->
            ListItem(
                headlineContent = { Text(folder.name) },
                leadingContent = { Text("📁") },
                modifier = Modifier.clickable(onClick = { onFolderClick(folder.id) })
            )
        }
    }
}

@Composable
private fun NewFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建文件夹") },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                placeholder = { Text("请输入文件夹名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(folderName) },
                enabled = folderName.isNotBlank()
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newName by remember { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名") },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = { Text("请输入新名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(newName) },
                enabled = newName.isNotBlank()
            ) {
                Text("确认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun NewMindMapDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建思维导图") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("请输入思维导图名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
