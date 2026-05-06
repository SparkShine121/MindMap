package com.fkmindmap.app.ui.directory

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fkmindmap.app.data.local.JsonFileManager
import com.fkmindmap.app.data.model.Folder
import com.fkmindmap.app.data.model.MindMap
import com.fkmindmap.app.data.repository.MindMapRepositoryImpl
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class DirectoryUiState(
    val mindMaps: List<MindMap> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val currentFolderId: String? = null,
    val isLoading: Boolean = true,
    val selectedItem: Any? = null,
    val showDeleteDialog: Boolean = false,
    val showRenameDialog: Boolean = false,
    val showNewFolderDialog: Boolean = false,
    val showMoveDialog: Boolean = false,
    val showNewMindMapDialog: Boolean = false,
    val toastMessage: String? = null
)

class DirectoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MindMapRepositoryImpl(JsonFileManager(application))

    private val _uiState = MutableStateFlow(DirectoryUiState())
    val uiState: StateFlow<DirectoryUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            repository.loadAll()
            _uiState.update { it.copy(isLoading = false) }
        }
        viewModelScope.launch {
            repository.getMindMaps().collect { mindMaps ->
                _uiState.update { it.copy(mindMaps = mindMaps) }
            }
        }
        viewModelScope.launch {
            repository.getFolders().collect { folders ->
                _uiState.update { it.copy(folders = folders) }
            }
        }
    }

    fun showNewMindMapDialog() {
        _uiState.update { it.copy(showNewMindMapDialog = true) }
    }

    fun dismissNewMindMapDialog() {
        _uiState.update { it.copy(showNewMindMapDialog = false) }
    }

    fun createMindMap(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val newMindMap = MindMap(
                id = id,
                name = name.ifBlank { "新思维导图" },
                nodes = listOf(
                    com.fkmindmap.app.data.model.Node(
                        id = 1,
                        text = "中心主题",
                        x = 400f,
                        y = 800f,
                        parentId = null,
                        children = emptyList(),
                        depth = 0,
                        isCenter = true
                    )
                ),
                connections = emptyList(),
                createdAt = now,
                updatedAt = now
            )
            repository.saveMindMap(newMindMap)
            _uiState.update { it.copy(showNewMindMapDialog = false) }
            onCreated(id)
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            repository.createFolder(name, _uiState.value.currentFolderId)
            _uiState.update { it.copy(showNewFolderDialog = false) }
        }
    }

    fun showDeleteDialog(item: Any) {
        _uiState.update { it.copy(selectedItem = item, showDeleteDialog = true) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(selectedItem = null, showDeleteDialog = false) }
    }

    fun confirmDelete() {
        viewModelScope.launch {
            when (val item = _uiState.value.selectedItem) {
                is MindMap -> repository.deleteMindMap(item.id)
                is Folder -> repository.deleteFolder(item.id)
            }
            _uiState.update { it.copy(showDeleteDialog = false, selectedItem = null) }
        }
    }

    fun showRenameDialog(item: Any) {
        _uiState.update { it.copy(selectedItem = item, showRenameDialog = true) }
    }

    fun dismissRenameDialog() {
        _uiState.update { it.copy(selectedItem = null, showRenameDialog = false) }
    }

    fun confirmRename(newName: String) {
        viewModelScope.launch {
            when (val item = _uiState.value.selectedItem) {
                is MindMap -> {
                    val updated = item.copy(name = newName, updatedAt = System.currentTimeMillis(), braceGroups = item.braceGroups.orEmpty())
                    repository.saveMindMap(updated)
                }
                is Folder -> {
                    repository.renameFolder(item.id, newName)
                }
            }
            _uiState.update { it.copy(showRenameDialog = false, selectedItem = null) }
        }
    }

    fun showNewFolderDialog() {
        _uiState.update { it.copy(showNewFolderDialog = true) }
    }

    fun dismissNewFolderDialog() {
        _uiState.update { it.copy(showNewFolderDialog = false) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}