package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.Undo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** A message at the foot of the screen. With [undo], it offers to reverse the change it reports. */
class AppMessage(val text: UiText, val undo: Undo? = null)

/** The messages shown at the foot of the screen, from wherever in the app they come. */
class AppMessages(private val scope: CoroutineScope) {
    private val channel = Channel<AppMessage>(Channel.BUFFERED)

    /** Shown one at a time; a newer message replaces the one before it. */
    val messages: Flow<AppMessage> = channel.receiveAsFlow()

    suspend fun send(message: AppMessage) = channel.send(message)

    /**
     * Runs [change], which writes to the phone's storage. If it fails, for example because the
     * storage is full, it shows [problem] instead of letting the app crash, and returns null.
     */
    suspend fun <T> attempt(problem: UiText, change: suspend () -> T): T? = try {
        change()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        send(AppMessage(problem))
        null
    }

    /** Runs in the app's scope, so that it finishes even if the screen that made the change has closed. */
    fun undo(message: AppMessage) {
        val undo = message.undo ?: return
        scope.launch { attempt(uiText(R.string.undo_failed)) { undo() } }
    }
}
