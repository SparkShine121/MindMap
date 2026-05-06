package com.fkmindmap.app.domain.repository

import com.fkmindmap.app.data.model.Folder
import com.fkmindmap.app.data.model.MindMap
import kotlinx.coroutines.flow.Flow

interface MindMapRepository {
    fun getMindMaps(): Flow<List<MindMap>>
    fun getMindMap(id: String): Flow<MindMap?>
    suspend fun saveMindMap(mindMap: MindMap)
    suspend fun deleteMindMap(id: String)

    fun getFolders(): Flow<List<Folder>>
    suspend fun createFolder(name: String, parentId: String?): Folder
    suspend fun deleteFolder(id: String)
    suspend fun renameFolder(id: String, newName: String)
    suspend fun moveMindMapToFolder(mindMapId: String, folderId: String?)

    suspend fun exportToPng(mindMap: MindMap, path: String): Boolean
    suspend fun exportToJpg(mindMap: MindMap, path: String): Boolean
    suspend fun exportToPdf(mindMap: MindMap, path: String): Boolean
}