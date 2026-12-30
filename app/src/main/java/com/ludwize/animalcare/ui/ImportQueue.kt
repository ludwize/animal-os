package com.ludwize.animalcare.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ludwize.animalcare.data.MediaFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Files being copied for a form that is still open. It lives outside the screen because a rotation
 * recreates the screen while a copy is running: the file names wait here until the form, found by its
 * [key], takes them. Called on the main thread; only the copying runs on [io].
 */
class ImportQueue(private val scope: CoroutineScope, private val io: CoroutineDispatcher, private val discard: (String) -> Unit) {
    private class Batch {
        var running by mutableStateOf(0)
        val ready = mutableStateListOf<String>()
    }

    private val batches = mutableStateMapOf<String, Batch>()

    /** [copy] stores one source and returns its file name, or null if it could not. */
    fun <T> add(key: String, sources: List<T>, copy: (T) -> String?) {
        val batch = batches.getOrPut(key) { Batch() }
        batch.running++
        scope.launch {
            val names = withContext(io) { sources.mapNotNull { runCatching { copy(it) }.getOrNull() } }
            batch.running--
            // the form was closed in the meantime: nobody will ask for these files
            if (batches[key] === batch) batch.ready.addAll(names) else names.forEach(discard)
        }
    }

    fun busy(key: String): Boolean = (batches[key]?.running ?: 0) > 0

    /** How many copied files wait to be taken. */
    fun ready(key: String): Int = batches[key]?.ready?.size ?: 0

    fun take(key: String): List<String> {
        val batch = batches[key] ?: return emptyList()
        val names = batch.ready.toList()
        batch.ready.clear()
        return names
    }

    /** The form closes without what is waiting or still being copied. */
    fun drop(key: String) {
        batches.remove(key)?.ready?.forEach(discard)
    }
}

/** Attachments of health record entries. */
val attachmentImports by lazy { ImportQueue(MainScope(), Dispatchers.IO) { MediaFiles.attachment(it).delete() } }
