package com.fkmindmap.app.data.local

import android.content.Context
import android.os.Environment
import com.fkmindmap.app.data.model.Folder
import com.fkmindmap.app.data.model.MindMap
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class JsonFileManager(private val context: Context) {

    private val gson = Gson()

    private val mindMapsDir: File
        get() {
            val dir = File(context.getExternalFilesDir(null), "mindmaps")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

    private val foldersFile: File
        get() = File(mindMapsDir, "folders.json")

    suspend fun loadMindMaps(): List<MindMap> = withContext(Dispatchers.IO) {
        val files = mindMapsDir.listFiles { _, name -> name.endsWith(".json") && name != "folders.json" }
        files?.mapNotNull { file ->
            try {
                gson.fromJson(file.readText(), MindMap::class.java)
            } catch (e: Exception) {
                null
            }
        } ?: emptyList()
    }

    suspend fun loadMindMap(id: String): MindMap? = withContext(Dispatchers.IO) {
        val file = File(mindMapsDir, "$id.json")
        if (!file.exists()) return@withContext null
        try {
            gson.fromJson(file.readText(), MindMap::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveMindMap(mindMap: MindMap) = withContext(Dispatchers.IO) {
        val file = File(mindMapsDir, "${mindMap.id}.json")
        file.writeText(gson.toJson(mindMap))
    }

    suspend fun deleteMindMap(id: String) = withContext(Dispatchers.IO) {
        val file = File(mindMapsDir, "$id.json")
        if (file.exists()) file.delete()
    }

    suspend fun loadFolders(): List<Folder> = withContext(Dispatchers.IO) {
        if (!foldersFile.exists()) return@withContext emptyList()
        try {
            val type = object : TypeToken<List<Folder>>() {}.type
            gson.fromJson(foldersFile.readText(), type)
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveFolders(folders: List<Folder>) = withContext(Dispatchers.IO) {
        foldersFile.writeText(gson.toJson(folders))
    }

    fun getExportDir(): File {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "FKMindMap"
        )
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}