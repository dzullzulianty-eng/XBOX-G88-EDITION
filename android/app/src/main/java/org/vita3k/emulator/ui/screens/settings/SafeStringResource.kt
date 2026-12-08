package org.vita3k.emulator.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import org.vita3k.emulator.AndroidDiagnostics
import java.util.IllegalFormatException

/**
 * Keeps a malformed localized format string from crashing the complete settings screen.
 * The report records the resource name and runtime argument types for diagnosis.
 */
@Composable
internal fun formattedStringResource(
    @StringRes id: Int,
    vararg formatArgs: Any
): String {
    val context = LocalContext.current
    return try {
        context.getString(id, *formatArgs)
    } catch (error: IllegalFormatException) {
        val resourceName = runCatching { context.resources.getResourceEntryName(id) }
            .getOrDefault(id.toString())
        AndroidDiagnostics.recordError(
            "STRING_FORMAT_MISMATCH resource=" + resourceName +
                " argTypes=" + formatArgs.joinToString { it::class.java.simpleName },
            error
        )
        runCatching { context.resources.getText(id).toString() }
            .getOrDefault("Text unavailable")
            .replace(
                Regex("""%(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?[a-zA-Z%]"""),
                "<?>"
            )
    }
}
