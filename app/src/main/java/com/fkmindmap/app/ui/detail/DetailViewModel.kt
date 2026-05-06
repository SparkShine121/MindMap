package com.fkmindmap.app.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fkmindmap.app.data.local.JsonFileManager
import com.fkmindmap.app.data.model.BraceGroup
import com.fkmindmap.app.data.model.Connection
import com.fkmindmap.app.data.model.MindMap
import com.fkmindmap.app.data.model.Node
import com.fkmindmap.app.data.repository.MindMapRepositoryImpl
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DetailUiState(
    val mindMapId: String = "",
    val mindMapName: String = "",
    val canvasState: CanvasState = CanvasState(),
    val showExportDialog: Boolean = false,
    val showNodeRemarkDialog: Boolean = false,
    val showDepthAlert: Boolean = false,
    val toastMessage: String? = null
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class DetailViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MindMapRepositoryImpl(JsonFileManager(application))

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var nextNodeId = 2
    private var nextConnId = 1
    private var nextBraceGroupId = 1

    // Auto-save: emits on each editing action, debounce 10s
    private val _editEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        viewModelScope.launch {
            _editEvent.debounce(10000).collect {
                performSave()
            }
        }
    }

    private suspend fun performSave() {
        val state = _uiState.value
        if (state.mindMapId.isEmpty()) return
        val mindMap = MindMap(
            id = state.mindMapId,
            name = state.mindMapName,
            nodes = state.canvasState.nodes,
            connections = state.canvasState.connections,
            braceGroups = state.canvasState.braceGroups,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        repository.saveMindMap(mindMap)
    }

    private fun markDirty() {
        _editEvent.tryEmit(Unit)
    }

    fun saveOnExit() {
        viewModelScope.launch {
            performSave()
        }
    }

    companion object {
        const val NODE_WIDTH = 160f
        const val NODE_HEIGHT = 60f
        const val LEVEL_GAP_X = 40f
        const val NODE_GAP_Y = 55f
        const val MAX_DEPTH = 50
        const val MAX_TEXT_LENGTH = 300
    }

    fun loadMindMap(mindMapId: String) {
        viewModelScope.launch {
            repository.loadAll()
            val mindMap = repository.getMindMaps().first().find { it.id == mindMapId }
            if (mindMap != null) {
                val maxNodeId = mindMap.nodes.maxOfOrNull { it.id } ?: 1
                val maxConnId = mindMap.connections.maxOfOrNull { it.id } ?: 0
                val maxBraceId = mindMap.braceGroups.orEmpty().maxOfOrNull { it.id } ?: 0
                nextNodeId = maxNodeId + 1
                nextConnId = maxConnId + 1
                nextBraceGroupId = maxBraceId + 1

                _uiState.update {
                    // Center the view on the center node
                    val centerNode = mindMap.nodes.find { it.isCenter }
                    val centerX = centerNode?.x ?: 400f
                    val centerY = centerNode?.y ?: 800f
                    // Calculate offset to center the node on screen
                    val offsetX = 200f - centerX
                    val offsetY = 900f - centerY
                    it.copy(
                        mindMapId = mindMap.id,
                        mindMapName = mindMap.name,
                        canvasState = CanvasState(
                            nodes = mindMap.nodes,
                            connections = mindMap.connections,
                            braceGroups = mindMap.braceGroups.orEmpty(),
                            offsetX = offsetX,
                            offsetY = offsetY
                        )
                    )
                }
            }
        }
    }

    fun selectNode(nodeId: Int?) {
        android.util.Log.d("DetailViewModel", "selectNode called with nodeId=$nodeId")
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    selectedNodeId = nodeId,
                    selectedConnectionId = null
                )
            )
        }
    }

    fun selectConnection(connectionId: Int?) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    selectedConnectionId = connectionId,
                    selectedNodeId = null
                )
            )
        }
    }

    fun updateConnectionText(connectionId: Int, text: String) {
        val truncatedText = if (text.length > MAX_TEXT_LENGTH) {
            text.take(MAX_TEXT_LENGTH)
        } else {
            text
        }
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    connections = it.canvasState.connections.map { c ->
                        if (c.id == connectionId) c.copy(text = truncatedText) else c
                    }
                )
            )
        }
        markDirty()
    }

    fun addChildNode(parentId: Int) {
        val state = _uiState.value.canvasState
        val parent = state.nodes.find { it.id == parentId } ?: run {
            showToast("添加失败：未找到父节点")
            return
        }

        if (parent.depth >= MAX_DEPTH - 1) {
            _uiState.update { it.copy(showDepthAlert = true) }
            return
        }

        val siblings = state.nodes.filter { it.parentId == parentId }
        val newY = parent.y + siblings.size * (NODE_HEIGHT + NODE_GAP_Y)
        val newId = nextNodeId++

        val newNode = Node(
            id = newId,
            text = "新节点",
            x = parent.x + LEVEL_GAP_X + NODE_WIDTH,
            y = newY,
            parentId = parentId,
            children = emptyList(),
            depth = parent.depth + 1
        )

        val updatedParent = parent.copy(children = parent.children + newId)

        val currentState = _uiState.value
        val updatedCanvasState = currentState.canvasState.copy(
            nodes = currentState.canvasState.nodes.map { n ->
                if (n.id == parentId) updatedParent else n
            } + newNode,
            selectedNodeId = newId
        )

        _uiState.update {
            it.copy(canvasState = updatedCanvasState)
        }
        saveToHistory()
        markDirty()
    }

    fun addSiblingNode(nodeId: Int, text: String = "新节点") {
        android.util.Log.d("DetailViewModel", "addSiblingNode called with nodeId=$nodeId")
        val state = _uiState.value.canvasState
        android.util.Log.d("DetailViewModel", "addSiblingNode state: nodes=${state.nodes.map { it.id to it.parentId }}, selectedId=${state.selectedNodeId}")
        val node = state.nodes.find { it.id == nodeId } ?: run {
            android.util.Log.d("DetailViewModel", "addSiblingNode: node not found")
            showToast("添加失败：未找到节点")
            return
        }
        android.util.Log.d("DetailViewModel", "addSiblingNode: found node=${node.id}, parentId=${node.parentId}")
        if (node.parentId == null) {
            android.util.Log.d("DetailViewModel", "addSiblingNode: parentId is null")
            showToast("中心节点无法添加同级节点")
            return
        }

        val parent = state.nodes.find { it.id == node.parentId } ?: run {
            android.util.Log.d("DetailViewModel", "addSiblingNode: parent not found")
            showToast("添加失败：未找到父节点")
            return
        }
        android.util.Log.d("DetailViewModel", "addSiblingNode: proceeding with add")
        val newId = nextNodeId++

        val idx = parent.children.indexOf(nodeId)
        android.util.Log.d("DetailViewModel", "addSiblingNode: parent.children before=${parent.children}, idx=$idx")

        val boundaryGap = 20f
        val step = NODE_HEIGHT + boundaryGap
        val updatedChildren = parent.children.toMutableList().apply { add(idx + 1, newId) }
        val updatedParent = parent.copy(children = updatedChildren)

        val siblingCount = updatedChildren.size
        val startY = parent.y - ((siblingCount - 1).toFloat() / 2f * step)
        val siblingNewYMap = updatedChildren.mapIndexed { index, siblingId ->
            siblingId to (startY + index * step)
        }.toMap()

        val parentSubtreeNodes = mutableSetOf<Int>()
        collectSubtreeNodes(parent.id, parentSubtreeNodes)
        val parentSubtreeBefore = state.nodes.filter { it.id in parentSubtreeNodes }
        val oldParentTop = parentSubtreeBefore.minOfOrNull { it.y } ?: parent.y
        val oldParentBottom = parentSubtreeBefore.maxOfOrNull { it.y + NODE_HEIGHT } ?: (parent.y + NODE_HEIGHT)

        val allDeltas = mutableMapOf<Int, Float>()
        updatedChildren.forEach { siblingId ->
            val newY = siblingNewYMap.getValue(siblingId)
            val oldNode = state.nodes.find { it.id == siblingId }
            val oldY = oldNode?.y ?: newY
            val delta = newY - oldY
            if (delta != 0f) {
                applyDeltaToSubtree(siblingId, delta, state.nodes, allDeltas)
            }
        }

        val newNode = Node(
            id = newId,
            text = text,
            x = node.x,
            y = siblingNewYMap.getValue(newId),
            parentId = node.parentId,
            children = emptyList(),
            depth = node.depth
        )

        val movedParentSubtree = parentSubtreeBefore.map { n ->
            val delta = allDeltas[n.id] ?: 0f
            if (delta != 0f) n.copy(y = n.y + delta) else n
        }
        val parentSubtreeAfter = movedParentSubtree + newNode
        val newParentTop = parentSubtreeAfter.minOfOrNull { it.y } ?: oldParentTop
        val newParentBottom = parentSubtreeAfter.maxOfOrNull { it.y + NODE_HEIGHT } ?: oldParentBottom

        val grandparent = state.nodes.find { it.id == parent.parentId }
        if (grandparent != null) {
            val parentIdx = grandparent.children.indexOf(parent.id)
            val moveUpAmount = oldParentTop - newParentTop
            if (moveUpAmount > 0f) {
                grandparent.children.take(parentIdx).forEach { siblingId ->
                    applyDeltaToSubtree(siblingId, -moveUpAmount, state.nodes, allDeltas)
                }
            }

            val moveDownAmount = newParentBottom - oldParentBottom
            if (moveDownAmount > 0f) {
                grandparent.children.drop(parentIdx + 1).forEach { siblingId ->
                    applyDeltaToSubtree(siblingId, moveDownAmount, state.nodes, allDeltas)
                }
            }
        }

        val updatedNodes = state.nodes.map { n ->
            val delta = allDeltas[n.id] ?: 0f
            if (delta != 0f) {
                android.util.Log.d("DetailViewModel", "MOVE: id=${n.id}, oldY=${n.y}, newY=${n.y + delta}, delta=$delta")
                n.copy(y = n.y + delta)
            } else {
                n
            }
        }.let { it + newNode }
            .map { n ->
                when (n.id) {
                    parent.id -> updatedParent
                    else -> n
                }
            }

        android.util.Log.d("DetailViewModel", "addSiblingNode: updatedNodes=${updatedNodes.map { it.id to it.y }}")

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = updatedNodes,
                    selectedNodeId = newId
                )
            )
        }
        android.util.Log.d("DetailViewModel", "addSiblingNode: state updated, new selectedNodeId=$newId")
        saveToHistory()
        markDirty()
        showToast("已添加同级节点")
    }


    fun updateNodeText(nodeId: Int, text: String) {
        val truncatedText = if (text.length > MAX_TEXT_LENGTH) {
            text.take(MAX_TEXT_LENGTH)
        } else {
            text
        }

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes.map { n ->
                        if (n.id == nodeId) n.copy(text = truncatedText) else n
                    }
                )
            )
        }
        markDirty()
    }

    fun deleteNode(nodeId: Int) = deleteNodes(listOf(nodeId))

    fun deleteNodes(nodeIds: List<Int>) {
        val state = _uiState.value.canvasState
        val ids = if (nodeIds.isEmpty()) listOf(state.selectedNodeId ?: return) else nodeIds
        val toDelete = ids.flatMap { collectChildren(it) }.distinct()

        val updatedNodes = state.nodes
            .filter { it.id !in toDelete }
            .map { n ->
                if (n.children.any { it in toDelete }) {
                    n.copy(children = n.children.filter { it !in toDelete })
                } else {
                    n
                }
            }

        val updatedConnections = state.connections.filter {
            it.from !in toDelete && it.to !in toDelete
        }

        // Remove brace groups whose nodes are being deleted, and their summary nodes
        val braceGroupsToRemove = state.braceGroups.filter { bg ->
            bg.nodeIds.any { it in toDelete } || bg.summaryNodeId in toDelete
        }
        val braceSummaryIdsToRemove = braceGroupsToRemove.map { it.summaryNodeId }
        val updatedBraceGroups = state.braceGroups.filter { it !in braceGroupsToRemove }

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = updatedNodes.filter { it.id !in braceSummaryIdsToRemove },
                    connections = updatedConnections,
                    braceGroups = updatedBraceGroups,
                    selectedNodeId = null,
                    selectedNodeIds = emptyList()
                )
            )
        }
        saveToHistory()
        markDirty()
    }

    fun copyNode(nodeId: Int) {
        val node = _uiState.value.canvasState.nodes.find { it.id == nodeId } ?: return
        _uiState.update {
            it.copy(canvasState = it.canvasState.copy(clipboard = node))
        }
        showToast("已复制")
    }

    fun cutNode(nodeId: Int) {
        copyNode(nodeId)
        deleteNode(nodeId)
        showToast("已剪切")
    }

    fun pasteNode() {
        val clipboard = _uiState.value.canvasState.clipboard ?: return
        val selectedId = _uiState.value.canvasState.selectedNodeId ?: return
        addSiblingNode(selectedId, text = clipboard.text)
        showToast("已粘贴")
    }

    fun startConnectMode(nodeId: Int) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    isConnectMode = true,
                    connectSourceId = nodeId
                )
            )
        }
    }

    fun completeConnection(targetId: Int) {
        val sourceId = _uiState.value.canvasState.connectSourceId ?: return
        if (sourceId == targetId) {
            exitConnectMode()
            return
        }

        val newConnection = Connection(
            id = nextConnId++,
            from = sourceId,
            to = targetId
        )

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    connections = it.canvasState.connections + newConnection,
                    isConnectMode = false,
                    connectSourceId = null
                )
            )
        }
        saveToHistory()
        markDirty()
        showToast("连线已创建")
    }

    fun exitConnectMode() {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    isConnectMode = false,
                    connectSourceId = null
                )
            )
        }
    }

    fun deleteConnection(connId: Int) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    connections = it.canvasState.connections.filter { c -> c.id != connId },
                    selectedConnectionId = null
                )
            )
        }
        saveToHistory()
        markDirty()
    }

    fun applySummarize(nodeId: Int) {
        val state = _uiState.value.canvasState
        val node = state.nodes.find { it.id == nodeId } ?: return

        val newId = nextNodeId++
        val newNode = Node(
            id = newId,
            text = "概括节点",
            x = node.x + NODE_WIDTH + 40f,
            y = node.y + NODE_HEIGHT / 2 - 30f,
            parentId = nodeId,
            children = emptyList(),
            depth = node.depth + 1,
            isSummarized = true
        )

        val updatedNode = node.copy(isSummarized = true)

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes.map { n ->
                        if (n.id == nodeId) updatedNode else n
                    } + newNode
                )
            )
        }
        saveToHistory()
        markDirty()
        showToast("已添加概括节点")
    }

    fun createBraceGroup(nodeIds: List<Int>) {
        if (nodeIds.size < 2) {
            showToast("请框选至少两个节点")
            return
        }

        val state = _uiState.value.canvasState

        // Compute bounding box of selected nodes
        val selectedNodes = state.nodes.filter { it.id in nodeIds }
        if (selectedNodes.isEmpty()) return

        val minX = selectedNodes.minOf { it.x }
        val maxX = selectedNodes.maxOf { it.x + 160f }
        val minY = selectedNodes.minOf { it.y }
        val maxY = selectedNodes.maxOf { it.y + 60f }

        // Summary node positioned to the right of the brace tip
        val braceTipX = maxX + 30f
        val braceTipY = (minY + maxY) / 2f
        val summaryId = nextNodeId++
        val braceGroupId = nextBraceGroupId++

        val summaryNode = Node(
            id = summaryId,
            text = "概括节点",
            x = braceTipX + 20f,
            y = braceTipY - 30f,
            parentId = null,
            children = emptyList(),
            depth = 0,
            isBraceSummary = true
        )

        val braceGroup = BraceGroup(
            id = braceGroupId,
            nodeIds = nodeIds,
            summaryNodeId = summaryId,
            text = "概括节点"
        )

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes + summaryNode,
                    braceGroups = it.canvasState.braceGroups + braceGroup,
                    selectedNodeIds = emptyList(),
                    selectedNodeId = summaryId
                )
            )
        }
        saveToHistory()
        markDirty()
        showToast("已创建花括号概括")
    }

    fun updateBraceSummaryText(braceGroupId: Int, text: String) {
        val state = _uiState.value.canvasState
        val braceGroup = state.braceGroups.find { it.id == braceGroupId } ?: return

        val truncatedText = if (text.length > MAX_TEXT_LENGTH) {
            text.take(MAX_TEXT_LENGTH)
        } else {
            text
        }

        // Update BraceGroup text
        val updatedBraceGroups = state.braceGroups.map { bg ->
            if (bg.id == braceGroupId) bg.copy(text = truncatedText) else bg
        }

        // Update summary node text
        val updatedNodes = state.nodes.map { n ->
            if (n.id == braceGroup.summaryNodeId) n.copy(text = truncatedText) else n
        }

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = updatedNodes,
                    braceGroups = updatedBraceGroups
                )
            )
        }
        markDirty()
    }

    fun findBraceGroupByNodeId(nodeId: Int): BraceGroup? {
        return _uiState.value.canvasState.braceGroups.find { it.summaryNodeId == nodeId }
    }

    fun updateNodeRemark(nodeId: Int, remark: String) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes.map { n ->
                        if (n.id == nodeId) n.copy(remark = remark) else n
                    }
                )
            )
        }
    }

    fun moveNode(nodeId: Int, deltaX: Float, deltaY: Float) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes.map { n ->
                        if (n.id == nodeId) {
                            n.copy(x = n.x + deltaX, y = n.y + deltaY)
                        } else {
                            n
                        }
                    }
                )
            )
        }
    }

    fun moveSubtree(nodeId: Int, deltaX: Float, deltaY: Float) {
        val toMove = collectChildren(nodeId)
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    nodes = it.canvasState.nodes.map { n ->
                        if (n.id in toMove) {
                            n.copy(x = n.x + deltaX, y = n.y + deltaY)
                        } else {
                            n
                        }
                    }
                )
            )
        }
        markDirty()
    }

    fun updateTransform(scale: Float, offsetX: Float, offsetY: Float) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    scale = scale.coerceIn(0.2f, 3f),
                    offsetX = offsetX,
                    offsetY = offsetY
                )
            )
        }
    }

    fun undo() {
        val state = _uiState.value.canvasState
        if (!state.canUndo) {
            showToast("已无可撤销步骤")
            return
        }
        val newIndex = state.historyIndex - 1
        val snapshot = state.history[newIndex]
        _uiState.update {
            it.copy(
                canvasState = state.copy(
                    nodes = snapshot.nodes,
                    connections = snapshot.connections,
                    braceGroups = snapshot.braceGroups,
                    historyIndex = newIndex
                )
            )
        }
        markDirty()
    }

    fun redo() {
        val state = _uiState.value.canvasState
        if (!state.canRedo) {
            showToast("已无可重做步骤")
            return
        }
        val newIndex = state.historyIndex + 1
        val snapshot = state.history[newIndex]
        _uiState.update {
            it.copy(
                canvasState = state.copy(
                    nodes = snapshot.nodes,
                    connections = snapshot.connections,
                    braceGroups = snapshot.braceGroups,
                    historyIndex = newIndex
                )
            )
        }
        markDirty()
    }

    fun saveMindMap() {
        viewModelScope.launch {
            performSave()
            showToast("已保存")
        }
    }

    fun showExportDialog() {
        _uiState.update { it.copy(showExportDialog = true) }
    }

    fun dismissExportDialog() {
        _uiState.update { it.copy(showExportDialog = false) }
    }

    fun exportToPng() = viewModelScope.launch {
        exportToImage(Bitmap.CompressFormat.PNG, "PNG")
    }

    fun exportToJpg() = viewModelScope.launch {
        exportToImage(Bitmap.CompressFormat.JPEG, "JPG")
    }

    private suspend fun exportToImage(format: Bitmap.CompressFormat, extension: String) {
        val state = _uiState.value.canvasState
        if (state.nodes.isEmpty()) {
            showToast("没有可导出的内容")
            return
        }

        withContext(Dispatchers.IO) {
            try {
                val bitmap = renderMindMapToBitmap(state)
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "FKMindMap_${timeStamp}.${extension.lowercase()}"

                val context = getApplication<android.app.Application>()
                val saved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveToMediaStore(context, bitmap, format, fileName, "image/${extension.lowercase()}")
                } else {
                    saveToPublicDirectory(context, bitmap, format, fileName)
                }

                if (saved != null) {
                    showToast("已导出: $fileName")
                } else {
                    showToast("导出失败")
                }
            } catch (e: Exception) {
                android.util.Log.e("DetailViewModel", "Export failed", e)
                showToast("导出失败: ${e.message}")
            }
        }
    }

    fun exportToPdf() = viewModelScope.launch {
        val state = _uiState.value.canvasState
        if (state.nodes.isEmpty()) {
            showToast("没有可导出的内容")
            return@launch
        }

        withContext(Dispatchers.IO) {
            try {
                val bitmap = renderMindMapToBitmap(state)
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "FKMindMap_${timeStamp}.pdf"

                val document = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
                val page = document.startPage(pageInfo)
                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                document.finishPage(page)

                val context = getApplication<android.app.Application>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            document.writeTo(stream)
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        context.contentResolver.update(uri, values, null, null)
                        showToast("已导出: $fileName")
                    }
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dir.mkdirs()
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { stream ->
                        document.writeTo(stream)
                    }
                    showToast("已导出: $fileName")
                }
                document.close()
            } catch (e: Exception) {
                android.util.Log.e("DetailViewModel", "PDF export failed", e)
                showToast("导出失败: ${e.message}")
            }
        }
    }

    private fun renderMindMapToBitmap(state: CanvasState): Bitmap {
        val padding = 40f
        val nodeW = 160f
        val nodeH = 60f
        val cornerRadius = 14f

        // Calculate bounds
        val minX = (state.nodes.minOfOrNull { it.x } ?: 0f) - padding
        val minY = (state.nodes.minOfOrNull { it.y } ?: 0f) - padding
        val maxX = (state.nodes.maxOfOrNull { it.x + nodeW } ?: 800f) + padding
        val maxY = (state.nodes.maxOfOrNull { it.y + nodeH } ?: 600f) + padding

        val width = (maxX - minX).toInt().coerceAtLeast(400)
        val height = (maxY - minY).toInt().coerceAtLeast(400)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background
        canvas.drawColor(android.graphics.Color.parseColor("#FAFAFA"))

        val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true; textSize = 13f }
        val connPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = android.graphics.Color.parseColor("#94A3B8") }
        val customConnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = android.graphics.Color.parseColor("#1A1A1A") }
        val bracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = android.graphics.Color.BLACK }

        // Build node lookup
        val nodeById = state.nodes.associateBy { it.id }

        // Draw connections (parent-child)
        state.nodes.forEach { node ->
            if (node.parentId != null) {
                val parent = nodeById[node.parentId]
                if (parent != null) {
                    val path = Path().apply {
                        val sx = parent.x - minX + nodeW
                        val sy = parent.y - minY + nodeH / 2
                        val ex = node.x - minX
                        val ey = node.y - minY + nodeH / 2
                        moveTo(sx, sy)
                        quadTo((sx + ex) / 2, sy, ex, ey)
                    }
                    canvas.drawPath(path, connPaint)
                }
            }
        }

        // Draw custom connections
        state.connections.forEach { conn ->
            val from = nodeById[conn.from]
            val to = nodeById[conn.to]
            if (from != null && to != null) {
                val path = Path().apply {
                    val sx = from.x - minX + nodeW
                    val sy = from.y - minY + nodeH / 2
                    val ex = to.x - minX
                    val ey = to.y - minY + nodeH / 2
                    moveTo(sx, sy)
                    quadTo((sx + ex) / 2, sy, ex, ey)
                }
                canvas.drawPath(path, customConnPaint)
            }
        }

        // Draw brace groups
        state.braceGroups.forEach { bg ->
            val selNodes = state.nodes.filter { it.id in bg.nodeIds }
            if (selNodes.isEmpty()) return@forEach
            val summaryNode = nodeById[bg.summaryNodeId] ?: return@forEach

            val bx = selNodes.maxOf { it.x + nodeW }
            val bTop = selNodes.minOf { it.y }
            val bBottom = selNodes.maxOf { it.y + nodeH }
            val bMid = (bTop + bBottom) / 2f
            val hookSize = 8f

            val tipEndX = summaryNode.x - minX
            val tipEndY = summaryNode.y - minY + nodeH / 2

            val bracePath = Path().apply {
                val rx = bx - minX
                val ry1 = bTop - minY
                val ry2 = bBottom - minY
                val rm = bMid - minY

                moveTo(rx - hookSize, ry1 + hookSize)
                lineTo(rx, ry1 + hookSize)
                lineTo(rx, ry2 - hookSize)
                lineTo(rx - hookSize, ry2 - hookSize)
                moveTo(rx, rm)
                lineTo(tipEndX, tipEndY)
            }
            canvas.drawPath(bracePath, bracePaint)

            // Draw brace group label
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.BLACK
                textSize = 12f
                isAntiAlias = true
            }
            val midCanvasY = (bTop - minY + (bBottom - minY)) / 2f
            canvas.drawText(bg.text, bx - minX + 4f, midCanvasY - 4f, labelPaint)
        }

        // Draw nodes
        state.nodes.forEach { node ->
            val isBraceSummary = node.isBraceSummary
            val nx = node.x - minX
            val ny = node.y - minY

            val fillColor = if (isBraceSummary) android.graphics.Color.WHITE
            else if (node.isCenter) Color(0xFF3B82F6).toArgb()
            else getExportBranchColor(state.nodes, node)

            nodePaint.color = fillColor
            canvas.drawRoundRect(nx, ny, nx + nodeW, ny + nodeH, cornerRadius, cornerRadius, nodePaint)

            if (isBraceSummary) {
                borderPaint.color = android.graphics.Color.BLACK
                canvas.drawRoundRect(nx, ny, nx + nodeW, ny + nodeH, cornerRadius, cornerRadius, borderPaint)
            }

            // Node text
            val textColor = if (isBraceSummary) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            textPaint.color = textColor
            val displayText = if (node.text.length > 15) node.text.take(15) + "..." else node.text
            canvas.drawText(displayText, nx + 16f, ny + 35f, textPaint)
        }

        return bitmap
    }

    private fun getExportBranchColor(allNodes: List<Node>, node: Node): Int {
        if (node.isCenter || node.parentId == null) return Color(0xFF3B82F6).toArgb()

        val nodeById = allNodes.associateBy { it.id }

        var rootBranch = node
        while (true) {
            val parentId = rootBranch.parentId ?: break
            val parent = nodeById[parentId] ?: break
            if (parent.isCenter) break
            rootBranch = parent
        }

        if (rootBranch.isCenter) return Color(0xFF3B82F6).toArgb()

        val centerNode = nodeById.values.firstOrNull { it.isCenter } ?: return Color(0xFF3B82F6).toArgb()
        val centerChildren = nodeById.values
            .filter { it.parentId == centerNode.id }
            .sortedBy { it.id }
        val branchIndex = centerChildren.indexOfFirst { it.id == rootBranch.id }
        if (branchIndex < 0) return Color(0xFF3B82F6).toArgb()

        val exportColors = listOf(
            android.graphics.Color.parseColor("#3B82F6"),
            android.graphics.Color.parseColor("#8B5CF6"),
            android.graphics.Color.parseColor("#10B981"),
            android.graphics.Color.parseColor("#F59E0B"),
            android.graphics.Color.parseColor("#EF4444"),
            android.graphics.Color.parseColor("#06B6D4"),
            android.graphics.Color.parseColor("#EC4899"),
            android.graphics.Color.parseColor("#84CC16"),
        )
        return exportColors[branchIndex % exportColors.size]
    }

    private fun saveToMediaStore(context: android.app.Application, bitmap: Bitmap, format: Bitmap.CompressFormat, fileName: String, mimeType: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(format, 100, stream)
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        return uri
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicDirectory(context: android.app.Application, bitmap: Bitmap, format: Bitmap.CompressFormat, fileName: String): Uri? {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { stream ->
            bitmap.compress(format, 100, stream)
        }
        return Uri.fromFile(file)
    }

    fun dismissDepthAlert() {
        _uiState.update { it.copy(showDepthAlert = false) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun saveToHistory() {
        val state = _uiState.value.canvasState
        val snapshot = CanvasSnapshot(state.nodes, state.connections, state.braceGroups)

        val newHistory = if (state.historyIndex < state.history.size - 1) {
            state.history.take(state.historyIndex + 1) + snapshot
        } else {
            state.history + snapshot
        }.takeLast(state.maxHistory)

        _uiState.update {
            it.copy(
                canvasState = state.copy(
                    history = newHistory,
                    historyIndex = newHistory.size - 1
                )
            )
        }
    }

    private fun collectChildren(nodeId: Int): List<Int> {
        val node = _uiState.value.canvasState.nodes.find { it.id == nodeId } ?: return emptyList()
        val result = mutableListOf(nodeId)
        node.children.forEach { childId ->
            result.addAll(collectChildren(childId))
        }
        return result
    }

    private fun collectSubtreeNodes(nodeId: Int, result: MutableSet<Int>) {
        result.add(nodeId)
        val node = _uiState.value.canvasState.nodes.find { it.id == nodeId } ?: return
        node.children.forEach { childId ->
            collectSubtreeNodes(childId, result)
        }
    }

    private fun applyDeltaToSubtree(nodeId: Int, delta: Float, allNodes: List<Node>, allDeltas: MutableMap<Int, Float>) {
        allDeltas[nodeId] = (allDeltas[nodeId] ?: 0f) + delta
        val node = allNodes.find { it.id == nodeId } ?: return
        node.children.forEach { childId ->
            applyDeltaToSubtree(childId, delta, allNodes, allDeltas)
        }
    }

    fun startSelection(screenX: Float, screenY: Float) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    isSelecting = true,
                    selectionStartX = screenX,
                    selectionStartY = screenY,
                    selectionEndX = screenX,
                    selectionEndY = screenY
                )
            )
        }
    }

    fun updateSelection(screenX: Float, screenY: Float) {
        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    selectionEndX = screenX,
                    selectionEndY = screenY
                )
            )
        }
    }

    fun endSelection(currentScale: Float, currentOffsetX: Float, currentOffsetY: Float) {
        val state = _uiState.value.canvasState
        if (!state.isSelecting) return

        val left = minOf(state.selectionStartX, state.selectionEndX)
        val top = minOf(state.selectionStartY, state.selectionEndY)
        val right = maxOf(state.selectionStartX, state.selectionEndX)
        val bottom = maxOf(state.selectionStartY, state.selectionEndY)

        val selectedIds = state.nodes
            .filter { node ->
                val nodeScreenX = node.x * currentScale + currentOffsetX
                val nodeScreenY = node.y * currentScale + currentOffsetY
                val nodeScreenW = 160f * currentScale
                val nodeScreenH = 60f * currentScale
                // Use intersection check: node rectangle overlaps with selection rectangle
                nodeScreenX < right && nodeScreenX + nodeScreenW > left &&
                nodeScreenY < bottom && nodeScreenY + nodeScreenH > top
            }
            .map { it.id }

        _uiState.update {
            it.copy(
                canvasState = it.canvasState.copy(
                    isSelecting = false,
                    selectedNodeIds = selectedIds,
                    selectedNodeId = selectedIds.firstOrNull()
                )
            )
        }
    }
}
