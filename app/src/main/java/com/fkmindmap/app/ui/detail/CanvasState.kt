package com.fkmindmap.app.ui.detail

import com.fkmindmap.app.data.model.BraceGroup
import com.fkmindmap.app.data.model.Connection
import com.fkmindmap.app.data.model.Node

data class CanvasState(
    val nodes: List<Node> = emptyList(),
    val connections: List<Connection> = emptyList(),
    val selectedNodeId: Int? = null,
    val selectedNodeIds: List<Int> = emptyList(),
    val selectedConnectionId: Int? = null,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val isConnectMode: Boolean = false,
    val connectSourceId: Int? = null,
    val clipboard: Node? = null,
    val history: List<CanvasSnapshot> = emptyList(),
    val historyIndex: Int = -1,
    val maxHistory: Int = 20,
    val isSelecting: Boolean = false,
    val selectionStartX: Float = 0f,
    val selectionStartY: Float = 0f,
    val selectionEndX: Float = 0f,
    val selectionEndY: Float = 0f,
    val braceGroups: List<BraceGroup> = emptyList()
)

data class CanvasSnapshot(
    val nodes: List<Node>,
    val connections: List<Connection>,
    val braceGroups: List<BraceGroup> = emptyList()
)

val CanvasState.canUndo: Boolean
    get() = historyIndex > 0

val CanvasState.canRedo: Boolean
    get() = historyIndex < history.size - 1
