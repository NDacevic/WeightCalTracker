package dev.nebojsadacevic.weightcaltracker.ui

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

/**
 * Text for the screen, looked up in the string resources (res/values/strings.xml) only when
 * it is shown. View models and [Formats] hand these out, as they have no Context.
 */
sealed interface UiText {
    /** A string resource; [args] fill its placeholders and may themselves be [UiText]. */
    data class Res(@StringRes val id: Int, val args: List<Any>) : UiText

    /** A plural resource, chosen by [count]. */
    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any>) : UiText

    /** Text that does not come from the app, such as an error from the system. */
    data class Raw(val text: String) : UiText
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

/** A plural resource for [count]; without [args], the count is its only argument. */
fun uiPlural(@PluralsRes id: Int, count: Int, vararg args: Any): UiText =
    UiText.Plural(id, count, if (args.isEmpty()) listOf(count) else args.toList())

/** Where the texts come from: the app's resources, or in unit tests strings.xml itself. */
interface StringSource {
    /** The text of string [id], with its placeholders still in it. */
    fun string(@StringRes id: Int): String

    /** The text of plural [id] for [count], with its placeholders still in it. */
    fun plural(@PluralsRes id: Int, count: Int): String
}

fun UiText.resolve(source: StringSource): String = when (this) {
    is UiText.Raw -> text
    is UiText.Res -> source.string(id).fill(args, source)
    is UiText.Plural -> source.plural(id, count).fill(args, source)
}

private fun String.fill(args: List<Any>, source: StringSource): String {
    if (args.isEmpty()) return this
    val values = args.map { if (it is UiText) it.resolve(source) else it }
    // Plain digits whatever the language, as the app writes numbers everywhere.
    return String.format(Locale.ROOT, this, *values.toTypedArray())
}

/** The texts from the app's resources, in the language the phone asks for. */
class ResourceStrings(private val resources: Resources) : StringSource {
    override fun string(id: Int): String = resources.getString(id)

    override fun plural(id: Int, count: Int): String = resources.getQuantityString(id, count)
}

/** The text in the app's language. */
@Composable
@ReadOnlyComposable
fun UiText.resolve(): String = resolve(ResourceStrings(LocalResources.current))
