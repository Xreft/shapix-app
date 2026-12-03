package com.xreft.shapix

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class History(private val limit: Int = 30) {
    private val undoStack = ArrayDeque<EditorState>()
    private val redoStack = ArrayDeque<EditorState>()

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private fun sync() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun record(before: EditorState) {
        undoStack.addLast(before)
        if (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
        sync()
    }

    fun undo(current: EditorState): EditorState? {
        val p = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        sync()
        return p
    }

    fun redo(current: EditorState): EditorState? {
        val n = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        sync()
        return n
    }
}
