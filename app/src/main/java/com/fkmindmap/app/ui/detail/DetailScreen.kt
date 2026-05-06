package com.fkmindmap.app.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fkmindmap.app.data.model.BraceGroup
import com.fkmindmap.app.data.model.Connection
import com.fkmindmap.app.data.model.Node
import com.fkmindmap.app.ui.theme.BranchColors
import com.fkmindmap.app.ui.theme.CenterNodeColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    mindMapId: String,
    onBack: () -> Unit,
    viewModel: DetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    var showBraceTextDialog by remember { mutableStateOf(false) }
    var editingBraceGroupId by remember { mutableIntStateOf(0) }
    var editingBraceText by remember { mutableStateOf("") }
    var showNodeTextDialog by remember { mutableStateOf(false) }
    var editingNodeId by remember { mutableIntStateOf(0) }
    var editingNodeText by remember { mutableStateOf("") }
    var showConnectionTextDialog by remember { mutableStateOf(false) }
    var editingConnectionId by remember { mutableIntStateOf(0) }
    var editingConnectionText by remember { mutableStateOf("") }

    LaunchedEffect(mindMapId) {
        viewModel.loadMindMap(mindMapId)
    }

    // Auto-save on lifecycle stop (app goes to background) and on dispose
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.saveOnExit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.saveOnExit()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        uiState.mindMapName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveMindMap()
                        onBack()
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = uiState.canvasState.canUndo
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = "撤销")
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = uiState.canvasState.canRedo
                    ) {
                        Icon(Icons.Default.Redo, contentDescription = "重做")
                    }
                    IconButton(onClick = { viewModel.saveMindMap() }) {
                        Icon(Icons.Default.Check, contentDescription = "保存")
                    }
                    IconButton(onClick = { viewModel.showExportDialog() }) {
                        Icon(Icons.Default.Share, contentDescription = "导出")
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = remember { SnackbarHostState() }.also { host ->
                LaunchedEffect(uiState.toastMessage) {
                    uiState.toastMessage?.let {
                        host.showSnackbar(it)
                        viewModel.clearToast()
                    }
                }
            })
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        val selectedId = uiState.canvasState.selectedNodeId
                        android.util.Log.d("DetailScreen", "SmallFAB clicked, selectedNodeId=$selectedId, allNodes=${uiState.canvasState.nodes.map { it.id to it.parentId }}}")
                        if (selectedId == null) {
                            viewModel.showToast("请先选择一个节点")
                        } else {
                            viewModel.addSiblingNode(selectedId)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondary
                ) {
                    Text("⊕", style = MaterialTheme.typography.titleLarge)
                }
                FloatingActionButton(
                    onClick = {
                        uiState.canvasState.selectedNodeId?.let { viewModel.addChildNode(it) }
                    },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            MindMapCanvas(
                nodes = uiState.canvasState.nodes,
                connections = uiState.canvasState.connections,
                braceGroups = uiState.canvasState.braceGroups,
                selectedNodeId = uiState.canvasState.selectedNodeId,
                selectedNodeIds = uiState.canvasState.selectedNodeIds,
                selectedConnectionId = uiState.canvasState.selectedConnectionId,
                scale = uiState.canvasState.scale,
                offsetX = uiState.canvasState.offsetX,
                offsetY = uiState.canvasState.offsetY,
                isConnectMode = uiState.canvasState.isConnectMode,
                connectSourceId = uiState.canvasState.connectSourceId,
                isSelecting = uiState.canvasState.isSelecting,
                selectionStartX = uiState.canvasState.selectionStartX,
                selectionStartY = uiState.canvasState.selectionStartY,
                selectionEndX = uiState.canvasState.selectionEndX,
                selectionEndY = uiState.canvasState.selectionEndY,
                onNodeClick = { nodeId ->
                    if (uiState.canvasState.isConnectMode) {
                        viewModel.completeConnection(nodeId)
                    } else {
                        viewModel.selectNode(nodeId)
                    }
                },
                onNodeDoubleClick = { nodeId ->
                    viewModel.findBraceGroupByNodeId(nodeId)?.let { bg ->
                        showBraceTextDialog = true
                        editingBraceGroupId = bg.id
                        editingBraceText = bg.text
                    } ?: run {
                        val node = uiState.canvasState.nodes.find { it.id == nodeId }
                        if (node != null) {
                            editingNodeId = nodeId
                            editingNodeText = node.text
                            showNodeTextDialog = true
                        }
                    }
                },
                onConnectionClick = { connId ->
                    viewModel.selectConnection(connId)
                },
                onConnectionDoubleClick = { connId ->
                    val conn = uiState.canvasState.connections.find { it.id == connId }
                    if (conn != null) {
                        editingConnectionId = connId
                        editingConnectionText = conn.text ?: ""
                        showConnectionTextDialog = true
                    }
                },
                onCanvasClick = {
                    viewModel.selectNode(null)
                    viewModel.selectConnection(null)
                    viewModel.exitConnectMode()
                },
                onTransform = { scale, offsetX, offsetY ->
                    viewModel.updateTransform(scale, offsetX, offsetY)
                },
                onNodeMove = { nodeId, dx, dy ->
                    viewModel.moveSubtree(nodeId, dx, dy)
                },
                onSelectionStart = { x, y -> viewModel.startSelection(x, y) },
                onSelectionUpdate = { x, y -> viewModel.updateSelection(x, y) },
                onSelectionEnd = { scale, ox, oy -> viewModel.endSelection(scale, ox, oy) }
            )

            // Node action bubble
            if (uiState.canvasState.selectedNodeId != null && !uiState.canvasState.isConnectMode) {
                NodeBubbleMenu(
                    onConnect = { viewModel.startConnectMode(uiState.canvasState.selectedNodeId!!) },
                    onSummarize = {
                        val selectedIds = uiState.canvasState.selectedNodeIds
                        if (selectedIds.size >= 2) {
                            viewModel.createBraceGroup(selectedIds)
                        } else {
                            viewModel.applySummarize(uiState.canvasState.selectedNodeId!!)
                        }
                    },
                    onCopy = { viewModel.copyNode(uiState.canvasState.selectedNodeId!!) },
                    onPaste = { viewModel.pasteNode() },
                    onCut = { viewModel.cutNode(uiState.canvasState.selectedNodeId!!) },
                    onDelete = {
                        val ids = uiState.canvasState.selectedNodeIds
                            .ifEmpty { listOf(uiState.canvasState.selectedNodeId!!) }
                        viewModel.deleteNodes(ids)
                    },
                    hasClipboard = uiState.canvasState.clipboard != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                )
            }

            // Connect mode hint
            if (uiState.canvasState.isConnectMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.inverseSurface
                ) {
                    Text(
                        "点击目标节点完成连线",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }

    // Export Dialog
    if (uiState.showExportDialog) {
        ExportDialog(
            onDismiss = { viewModel.dismissExportDialog() },
            onExportPng = { viewModel.exportToPng() },
            onExportJpg = { viewModel.exportToJpg() },
            onExportPdf = { viewModel.exportToPdf() }
        )
    }

    // Depth Alert
    if (uiState.showDepthAlert) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDepthAlert() },
            title = { Text("层级已达上限") },
            text = { Text("已达到最大层级限制（50层），无法继续添加子节点。") },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissDepthAlert() }) {
                    Text("知道了")
                }
            }
        )
    }

    // Brace summary text edit dialog
    if (showBraceTextDialog) {
        AlertDialog(
            onDismissRequest = { showBraceTextDialog = false },
            title = { Text("编辑概括文本") },
            text = {
                OutlinedTextField(
                    value = editingBraceText,
                    onValueChange = { editingBraceText = it },
                    singleLine = true,
                    label = { Text("概括文本") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateBraceSummaryText(editingBraceGroupId, editingBraceText)
                    showBraceTextDialog = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBraceTextDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // Node text edit dialog
    if (showNodeTextDialog) {
        AlertDialog(
            onDismissRequest = { showNodeTextDialog = false },
            title = { Text("编辑节点文本") },
            text = {
                OutlinedTextField(
                    value = editingNodeText,
                    onValueChange = { editingNodeText = it },
                    singleLine = true,
                    label = { Text("节点文本") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateNodeText(editingNodeId, editingNodeText)
                    showNodeTextDialog = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNodeTextDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // Connection text edit dialog
    if (showConnectionTextDialog) {
        AlertDialog(
            onDismissRequest = { showConnectionTextDialog = false },
            title = { Text("编辑连线文本") },
            text = {
                OutlinedTextField(
                    value = editingConnectionText,
                    onValueChange = { editingConnectionText = it },
                    singleLine = true,
                    label = { Text("连线文本") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateConnectionText(editingConnectionId, editingConnectionText)
                    showConnectionTextDialog = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectionTextDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun MindMapCanvas(
    nodes: List<Node>,
    connections: List<Connection>,
    braceGroups: List<BraceGroup>,
    selectedNodeId: Int?,
    selectedNodeIds: List<Int>,
    selectedConnectionId: Int?,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    isConnectMode: Boolean,
    connectSourceId: Int?,
    isSelecting: Boolean,
    selectionStartX: Float,
    selectionStartY: Float,
    selectionEndX: Float,
    selectionEndY: Float,
    onNodeClick: (Int) -> Unit,
    onNodeDoubleClick: (Int) -> Unit,
    onConnectionClick: (Int) -> Unit,
    onConnectionDoubleClick: (Int) -> Unit,
    onCanvasClick: () -> Unit,
    onTransform: (Float, Float, Float) -> Unit,
    onNodeMove: (Int, Float, Float) -> Unit,
    onSelectionStart: (Float, Float) -> Unit,
    onSelectionUpdate: (Float, Float) -> Unit,
    onSelectionEnd: (Float, Float, Float) -> Unit
) {
    // Local state for smooth dragging - initialized from ViewModel only once
    var localScale by remember { mutableFloatStateOf(scale) }
    var localOffsetX by remember { mutableFloatStateOf(offsetX) }
    var localOffsetY by remember { mutableFloatStateOf(offsetY) }

    // Sync from ViewModel values when they change
    LaunchedEffect(scale, offsetX, offsetY) {
        localScale = scale
        localOffsetX = offsetX
        localOffsetY = offsetY
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFA))
            .pointerInput(nodes) {
                awaitPointerEventScope {
                    // Phase: 0=IDLE, 1=AWAITING_SECOND_TAP, 2=DRAGGING
                    var phase = 0
                    var isBoxSelecting = false
                    var pressStartPos = Offset.Zero
                    var pointerIds = mutableMapOf<androidx.compose.ui.input.pointer.PointerId, Offset>()
                    var lastTapTime = 0L
                    var lastTapNodeId: Int? = null
                    var lastTapConnId: Int? = null
                    var lastTapConnTime = 0L

                    fun findTappedNode(screenPos: Offset): Node? {
                        return nodes.find { node ->
                            val nx = node.x * localScale + localOffsetX
                            val ny = node.y * localScale + localOffsetY
                            screenPos.x >= nx && screenPos.x <= nx + 160f * localScale &&
                            screenPos.y >= ny && screenPos.y <= ny + 60f * localScale
                        }
                    }

                    fun findTappedConnection(screenPos: Offset): Connection? {
                        val nodeById = nodes.associateBy { it.id }
                        val threshold = 15f / localScale.coerceIn(0.3f, 3f)

                        for (conn in connections) {
                            val fromNode = nodeById[conn.from] ?: continue
                            val toNode = nodeById[conn.to] ?: continue

                            val startX = fromNode.x * localScale + localOffsetX + 160f * localScale
                            val startY = fromNode.y * localScale + localOffsetY + 30f * localScale
                            val endX = toNode.x * localScale + localOffsetX
                            val endY = toNode.y * localScale + localOffsetY + 30f * localScale
                            val controlX = (startX + endX) / 2f

                            // Sample points along the quadratic bezier curve
                            for (s in 0..20) {
                                val t = s / 20f
                                val omt = 1f - t
                                val bx = omt * omt * startX + 2f * omt * t * controlX + t * t * endX
                                val by = omt * omt * startY + 2f * omt * t * startY + t * t * endY
                                val dx = screenPos.x - bx
                                val dy = screenPos.y - by
                                if (dx * dx + dy * dy < threshold * threshold) return conn
                            }
                        }
                        return null
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        if (changes.isEmpty()) continue

                        val pointers = changes.associate { it.id to it.position }
                        val count = pointers.size

                        when {
                            count >= 2 -> {
                                val first = changes[0]
                                val second = changes[1]
                                val prev0 = pointerIds[first.id]
                                val prev1 = pointerIds[second.id]
                                val curr0 = pointers[first.id]
                                val curr1 = pointers[second.id]
                                if (prev0 != null && prev1 != null && curr0 != null && curr1 != null) {
                                    val prevMid = Offset((prev0.x + prev1.x) / 2f, (prev0.y + prev1.y) / 2f)
                                    val currMid = Offset((curr0.x + curr1.x) / 2f, (curr0.y + curr1.y) / 2f)
                                    val prevDist = kotlin.math.sqrt((prev1.x - prev0.x) * (prev1.x - prev0.x) + (prev1.y - prev0.y) * (prev1.y - prev0.y))
                                    val currDist = kotlin.math.sqrt((curr1.x - curr0.x) * (curr1.x - curr0.x) + (curr1.y - curr0.y) * (curr1.y - curr0.y))
                                    if (prevDist > 0f && currDist > 0f) {
                                        localScale = (localScale * (currDist / prevDist)).coerceIn(0.2f, 3f)
                                    }
                                    localOffsetX += currMid.x - prevMid.x
                                    localOffsetY += currMid.y - prevMid.y
                                }
                                phase = 0
                                isBoxSelecting = false
                                pointerIds.clear()
                                changes.forEach { it.consume() }
                            }

                            count == 1 -> {
                                val change = changes.first()
                                val pos = change.position
                                val prevPos = pointerIds[change.id]

                                if (change.pressed) {
                                    // MOVE / DRAG
                                    if (prevPos != null) {
                                        val dx = pos.x - prevPos.x
                                        val dy = pos.y - prevPos.y

                                        if (isBoxSelecting) {
                                            onSelectionUpdate(pos.x, pos.y)
                                            change.consume()
                                        } else {
                                            // IDLE, AWAITING_SECOND_TAP, or DRAGGING → pan canvas
                                            if (phase == 1) phase = 0  // Cancel tap-await, user is dragging
                                            phase = 2
                                            localOffsetX += dx
                                            localOffsetY += dy
                                            change.consume()
                                        }
                                        pointerIds[change.id] = pos
                                        continue
                                    }

                                    // FIRST PRESS
                                    val tappedNode = findTappedNode(pos)

                                    if (phase == 1) {
                                        // AWAITING_SECOND_TAP: second press starts selection immediately
                                        if (tappedNode == null) {
                                            // Check if tapping on a connection
                                            val tappedConn = findTappedConnection(pos)
                                            if (tappedConn != null) {
                                                onConnectionClick(tappedConn.id)
                                                phase = 0
                                                isBoxSelecting = false
                                                pointerIds.clear()
                                                change.consume()
                                                continue
                                            }
                                            onSelectionStart(pos.x, pos.y)
                                            isBoxSelecting = true
                                            phase = 2
                                            change.consume()
                                            pointerIds[change.id] = pos
                                            continue
                                        } else {
                                            onNodeClick(tappedNode.id)
                                            phase = 0
                                            isBoxSelecting = false
                                            pointerIds.clear()
                                            change.consume()
                                            continue
                                        }
                                    }

                                    // phase == 0 (IDLE)
                                    if (tappedNode != null) {
                                        val now = System.currentTimeMillis()
                                        if (tappedNode.id == lastTapNodeId && now - lastTapTime < 300L) {
                                            // Double-tap detected
                                            onNodeDoubleClick(tappedNode.id)
                                            lastTapTime = 0L
                                            lastTapNodeId = null
                                        } else {
                                            onNodeClick(tappedNode.id)
                                            lastTapTime = now
                                            lastTapNodeId = tappedNode.id
                                        }
                                        phase = 0
                                        isBoxSelecting = false
                                        pointerIds.clear()
                                        change.consume()
                                        continue
                                    }

                                    // Check if tapping on a connection
                                    val tappedConn = findTappedConnection(pos)
                                    if (tappedConn != null) {
                                        val now = System.currentTimeMillis()
                                        if (tappedConn.id == lastTapConnId && now - lastTapConnTime < 300L) {
                                            onConnectionDoubleClick(tappedConn.id)
                                            lastTapConnId = null
                                            lastTapConnTime = 0L
                                        } else {
                                            onConnectionClick(tappedConn.id)
                                            lastTapConnId = tappedConn.id
                                            lastTapConnTime = now
                                        }
                                        phase = 0
                                        isBoxSelecting = false
                                        pointerIds.clear()
                                        change.consume()
                                        continue
                                    }

                                    // Blank press in IDLE → record position, stay IDLE until release
                                    pressStartPos = pos
                                    onCanvasClick()
                                    pointerIds[change.id] = pos
                                } else {
                                    // RELEASE
                                    if (phase == 2) {
                                        if (isBoxSelecting) {
                                            onSelectionEnd(localScale, localOffsetX, localOffsetY)
                                            isBoxSelecting = false
                                        }
                                        phase = 0
                                    } else if (phase == 0) {
                                        // Check if this was a quick tap on blank (small movement)
                                        val dist = (pos - pressStartPos).getDistance()
                                        if (dist < 20f) {
                                            // Blank tap → enter AWAITING_SECOND_TAP
                                            phase = 1
                                        }
                                    } else if (phase == 1) {
                                        // Stray release while awaiting → reset
                                        phase = 0
                                    }
                                    change.consume()
                                    pointerIds.remove(change.id)
                                }
                            }

                            count == 0 -> {
                                phase = 0
                                isBoxSelecting = false
                                pointerIds.clear()
                            }
                        }

                        changes.forEach { change ->
                            if (change.pressed) {
                                pointerIds[change.id] = change.position
                            } else {
                                pointerIds.remove(change.id)
                            }
                        }
                    }
                }
            }
    ) {
        // Draw selected node highlights (box selection)
        nodes.forEach { node ->
            if (selectedNodeIds.contains(node.id)) {
                val nodeScreenX = node.x * localScale + localOffsetX
                val nodeScreenY = node.y * localScale + localOffsetY
                val nodeScreenW = 160f * localScale
                val nodeScreenH = 60f * localScale
                drawRoundRect(
                    color = Color(0xFF0080FF).copy(alpha = 0.2f),
                    topLeft = Offset(nodeScreenX - 4f, nodeScreenY - 4f),
                    size = Size(nodeScreenW + 8f, nodeScreenH + 8f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f),
                    style = Stroke(width = 2.5f * localScale)
                )
            }
        }
        // Draw connections first (with scale and offset applied)
        nodes.forEach { node ->
            if (node.parentId != null) {
                val parent = nodes.find { it.id == node.parentId }
                if (parent != null) {
                    val path = Path().apply {
                        val startX = parent.x * localScale + localOffsetX + 160f * localScale
                        val startY = parent.y * localScale + localOffsetY + 30f * localScale
                        val endX = node.x * localScale + localOffsetX
                        val endY = node.y * localScale + localOffsetY + 30f * localScale
                        moveTo(startX, startY)
                        // Control point for smooth curve
                        val controlX = (startX + endX) / 2
                        quadraticBezierTo(controlX, startY, endX, endY)
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF94A3B8),
                        style = Stroke(width = 2.5f * localScale)
                    )
                }
            }
        }

        // Draw custom connections (dashed lines)
        connections.forEach { conn ->
            val fromNode = nodes.find { it.id == conn.from }
            val toNode = nodes.find { it.id == conn.to }
            if (fromNode != null && toNode != null) {
                val fx = fromNode.x * localScale + localOffsetX + 160f * localScale
                val fy = fromNode.y * localScale + localOffsetY + 30f * localScale
                val tx = toNode.x * localScale + localOffsetX
                val ty = toNode.y * localScale + localOffsetY + 30f * localScale
                val controlX = (fx + tx) / 2

                val isSelected = conn.id == selectedConnectionId
                val connColor = if (isSelected) Color(0xFF0080FF) else Color(0xFF1A1A1A)
                val connWidth = if (isSelected) 3.5f * localScale else 2f * localScale

                val path = Path().apply {
                    moveTo(fx, fy)
                    quadraticBezierTo(controlX, fy, tx, ty)
                }
                drawPath(
                    path = path,
                    color = connColor,
                    style = Stroke(width = connWidth)
                )

                // Draw connection text at midpoint
                val connText = conn.text ?: ""
                if (connText.isNotEmpty()) {
                    val midX = (fx + tx) / 2f
                    val midY = (fy + ty) / 2f - 8f * localScale
                    drawContext.canvas.nativeCanvas.apply {
                        val textPaint = android.graphics.Paint().apply {
                            color = android.graphics.Color.parseColor("#64748B")
                            textSize = 11f * localScale
                            isAntiAlias = true
                        }
                        val textWidth = textPaint.measureText(connText)
                        // Semi-transparent background for readability
                        val bgLeft = midX - textWidth / 2f - 4f
                        val bgTop = midY - 10f * localScale
                        val bgRight = midX + textWidth / 2f + 4f
                        val bgBottom = midY + 4f * localScale
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.85f),
                            topLeft = Offset(bgLeft, bgTop),
                            size = Size(bgRight - bgLeft, bgBottom - bgTop),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f)
                        )
                        drawText(connText, midX - textWidth / 2f, midY, textPaint)
                    }
                }
            }
        }

        // Draw brace groups (curly braces)
        braceGroups.forEach { bg ->
            val selectedNodes = nodes.filter { it.id in bg.nodeIds }
            if (selectedNodes.isEmpty()) return@forEach
            val summaryNode = nodes.find { it.id == bg.summaryNodeId } ?: return@forEach

            val maxX = selectedNodes.maxOf { it.x + 160f }
            val minY = selectedNodes.minOf { it.y }
            val maxY = selectedNodes.maxOf { it.y + 60f }

            val braceX = (maxX + 5f) * localScale + localOffsetX
            val braceTopY = minY * localScale + localOffsetY
            val braceBottomY = (maxY) * localScale + localOffsetY
            val braceMidY = (braceTopY + braceBottomY) / 2f
            val hookSize = 8f * localScale

            // Summary node left edge center
            val tipEndX = summaryNode.x * localScale + localOffsetX
            val tipEndY = summaryNode.y * localScale + localOffsetY + 30f * localScale

            val bracePath = Path().apply {
                // Top hook (horizontal line going left from top)
                moveTo(braceX - hookSize, braceTopY + hookSize)
                // Vertical line on the right side (top to bottom)
                lineTo(braceX, braceTopY + hookSize)
                lineTo(braceX, braceBottomY - hookSize)
                // Bottom hook (horizontal line going left from bottom)
                lineTo(braceX - hookSize, braceBottomY - hookSize)
                // Tip: from mid right to summary node left edge center
                moveTo(braceX, braceMidY)
                lineTo(tipEndX, tipEndY)
            }

            drawPath(
                path = bracePath,
                color = Color.Black,
                style = Stroke(width = 2.5f * localScale)
            )
        }

        // Draw nodes
        nodes.forEach { node ->
            val isBraceSummary = node.isBraceSummary
            val nodeColor = if (isBraceSummary) {
                Color.White
            } else if (node.isCenter) {
                CenterNodeColor
            } else {
                getBranchColor(nodes, node)
            }

            val isSelected = selectedNodeId == node.id
            val isConnectTarget = isConnectMode && connectSourceId != node.id

            val x = node.x * localScale + localOffsetX
            val y = node.y * localScale + localOffsetY
            val w = 160f * localScale
            val h = 60f * localScale

            // Node background
            drawRoundRect(
                color = nodeColor,
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f * localScale)
            )

            // Black border for brace summary nodes
            if (isBraceSummary) {
                drawRoundRect(
                    color = Color.Black,
                    topLeft = Offset(x, y),
                    size = Size(w, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f * localScale),
                    style = Stroke(width = 2.5f * localScale)
                )
            }

            // Selection highlight
            if (isSelected) {
                drawRoundRect(
                    color = Color.Blue.copy(alpha = 0.3f),
                    topLeft = Offset(x - 3f, y - 3f),
                    size = Size(w + 6f, h + 6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(17f * localScale),
                    style = Stroke(width = 3f * localScale)
                )
            }

            // Connect target highlight
            if (isConnectTarget) {
                drawRoundRect(
                    color = Color(0xFF10B981),
                    topLeft = Offset(x - 3f, y - 3f),
                    size = Size(w + 6f, h + 6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(17f * localScale),
                    style = Stroke(width = 3f * localScale)
                )
            }

            // Node text
            val nodeText = node.text ?: ""
            drawContext.canvas.nativeCanvas.apply {
                val textPaint = android.graphics.Paint().apply {
                    color = if (isBraceSummary) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                    textSize = 13f * localScale
                    isAntiAlias = true
                }
                val displayText = if (nodeText.length > 15) {
                    nodeText.take(15) + "..."
                } else {
                    nodeText
                }
                drawText(displayText, x + 16f * localScale, y + 35f * localScale, textPaint)
            }
        }

        // Draw selection rectangle on top
        if (isSelecting) {
            val left = minOf(selectionStartX, selectionEndX)
            val top = minOf(selectionStartY, selectionEndY)
            val right = maxOf(selectionStartX, selectionEndX)
            val bottom = maxOf(selectionStartY, selectionEndY)
            drawRect(
                color = Color(0x33003FFF),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top)
            )
            drawRect(
                color = Color(0xFF0080FF),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 2f)
            )
        }
    }
}

private fun getBranchColor(nodes: List<Node>, node: Node): Color {
    if (node.isCenter) return CenterNodeColor
    if (node.parentId == null) return CenterNodeColor

    val nodeById = nodes.associateBy { it.id }

    var rootBranch = node
    while (true) {
        val parentId = rootBranch.parentId ?: break
        val parent = nodeById[parentId] ?: break
        if (parent.isCenter) break
        rootBranch = parent
    }

    if (rootBranch.isCenter) return CenterNodeColor

    val centerNode = nodeById.values.firstOrNull { it.isCenter } ?: return CenterNodeColor
    val centerChildren = nodeById.values
        .filter { it.parentId == centerNode.id }
        .sortedBy { it.id }
    val branchIndex = centerChildren.indexOfFirst { it.id == rootBranch.id }
    if (branchIndex < 0) return CenterNodeColor
    return BranchColors[branchIndex % BranchColors.size].first
}

@Composable
private fun NodeBubbleMenu(
    onConnect: () -> Unit,
    onSummarize: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    hasClipboard: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BubbleAction(
                icon = Icons.Default.AccountTree,
                label = "连接",
                onClick = onConnect
            )
            BubbleAction(
                icon = Icons.Default.AutoAwesome,
                label = "概括",
                onClick = onSummarize
            )
            BubbleAction(
                icon = Icons.Default.ContentCopy,
                label = "复制",
                onClick = onCopy
            )
            BubbleAction(
                icon = Icons.Default.ContentPaste,
                label = "粘贴",
                onClick = onPaste,
                enabled = hasClipboard
            )
            BubbleAction(
                icon = Icons.Default.ContentCut,
                label = "剪切",
                onClick = onCut
            )
            BubbleAction(
                icon = Icons.Default.Delete,
                label = "删除",
                tint = MaterialTheme.colorScheme.error,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun BubbleAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun ExportDialog(
    onDismiss: () -> Unit,
    onExportPng: () -> Unit,
    onExportJpg: () -> Unit,
    onExportPdf: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出思维导图") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportOption(
                    icon = "🖼️",
                    title = "PNG 图片",
                    subtitle = "无损图片格式",
                    onClick = {
                        onDismiss()
                        onExportPng()
                    }
                )
                ExportOption(
                    icon = "🖼️",
                    title = "JPG 图片",
                    subtitle = "压缩图片格式",
                    onClick = {
                        onDismiss()
                        onExportJpg()
                    }
                )
                ExportOption(
                    icon = "📄",
                    title = "PDF 文档",
                    subtitle = "适合打印和分享",
                    onClick = {
                        onDismiss()
                        onExportPdf()
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun ExportOption(
    icon: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
