package com.fkmindmap.app.data.repository

import com.fkmindmap.app.data.local.JsonFileManager
import com.fkmindmap.app.data.model.Folder
import com.fkmindmap.app.data.model.MindMap
import com.fkmindmap.app.domain.repository.MindMapRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MindMapRepositoryImpl(
    private val jsonFileManager: JsonFileManager
) : MindMapRepository {

    private val _mindMaps = MutableStateFlow<List<MindMap>>(emptyList())
    private val _folders = MutableStateFlow<List<Folder>>(emptyList())

    override fun getMindMaps(): Flow<List<MindMap>> = _mindMaps

    override fun getMindMap(id: String): Flow<MindMap?> = _mindMaps.map { list ->
        list.find { it.id == id }
    }

    override suspend fun saveMindMap(mindMap: MindMap) {
        jsonFileManager.saveMindMap(mindMap)
        _mindMaps.value = _mindMaps.value.filter { it.id != mindMap.id } + mindMap
    }

    override suspend fun deleteMindMap(id: String) {
        jsonFileManager.deleteMindMap(id)
        _mindMaps.value = _mindMaps.value.filter { it.id != id }
    }

    override fun getFolders(): Flow<List<Folder>> = _folders

    override suspend fun createFolder(name: String, parentId: String?): Folder {
        val folder = Folder(
            id = UUID.randomUUID().toString(),
            name = name,
            parentId = parentId
        )
        _folders.value = _folders.value + folder
        jsonFileManager.saveFolders(_folders.value)
        return folder
    }

    override suspend fun deleteFolder(id: String) {
        _folders.value = _folders.value.filter { it.id != id }
        jsonFileManager.saveFolders(_folders.value)
    }

    override suspend fun renameFolder(id: String, newName: String) {
        _folders.value = _folders.value.map {
            if (it.id == id) it.copy(name = newName) else it
        }
        jsonFileManager.saveFolders(_folders.value)
    }

    override suspend fun moveMindMapToFolder(mindMapId: String, folderId: String?) {
        // Implementation for moving mind map to folder - placeholder
    }

    override suspend fun exportToPng(mindMap: MindMap, path: String): Boolean {
        // TODO: Implement canvas rendering to PNG
        return true
    }

    override suspend fun exportToJpg(mindMap: MindMap, path: String): Boolean {
        // TODO: Implement canvas rendering to JPG
        return true
    }

    override suspend fun exportToPdf(mindMap: MindMap, path: String): Boolean {
        // TODO: Implement PDF export
        return true
    }

    suspend fun loadAll() {
        val mindMaps = jsonFileManager.loadMindMaps()
        val folders = jsonFileManager.loadFolders()
        _mindMaps.value = mindMaps
        _folders.value = folders
    }
}