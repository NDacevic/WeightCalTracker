package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.Undo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** A confirmation shown after a change, with the means to reverse it. */
class UndoMessage(val text: String, val undo: Undo)

/** The messages offering to undo a change, from wherever in the app it was made. */
class UndoMessages(private val scope: CoroutineScope) {
    private val channel = Channel<UndoMessage>(Channel.BUFFERED)

    /** Shown one at a time; a newer message replaces the one before it. */
    val messages: Flow<UndoMessage> = channel.receiveAsFlow()

    suspend fun send(message: UndoMessage) = channel.send(message)

    /** Runs in the app's scope, so that it finishes even if the screen that made the change has closed. */
    fun undo(message: UndoMessage) {
        scope.launch { message.undo() }
    }
}
