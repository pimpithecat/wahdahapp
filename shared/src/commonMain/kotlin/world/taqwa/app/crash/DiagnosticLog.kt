package world.taqwa.app.crash

import kotlin.time.Clock
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import world.taqwa.app.settings.dataStoreDirectory

/**
 * A small, append-only record of failures the app deliberately survives: the coroutine handlers
 * that swallow an exception so the screen behind them keeps working, and the startup paths that
 * must not take the process down. Nothing here is a crash report; it is the context a tester
 * cannot type out by hand.
 *
 * Every method swallows I/O failure, for the same reason [CrashLogStore] does: this runs inside a
 * handler where a second exception would only hide the first.
 */
class DiagnosticLog(
    private val dir: Path = dataStoreDirectory().toPath(),
    private val fs: FileSystem = FileSystem.SYSTEM,
) {
    private val file = dir / FILE

    fun record(throwable: Throwable, source: String = "coroutine") {
        runCatching {
            fs.createDirectories(dir)
            val existing = if (fs.exists(file)) fs.read(file) { readUtf8() } else ""
            val entry = buildString {
                append(Clock.System.now().toString())
                append(" · ")
                append(source)
                append('\n')
                append(throwable.stackTraceToString())
                append("\n\n")
            }
            val combined = existing + entry
            // Bounded so a repeatedly failing coroutine cannot fill the phone: the newest text is
            // the part a report needs, and older entries go first.
            fs.write(file) {
                writeUtf8(if (combined.length > MAX_CHARS) combined.takeLast(MAX_CHARS) else combined)
            }
        }
    }

    /** Everything recorded, or null when nothing has failed. */
    fun read(): String? = runCatching {
        if (!fs.exists(file)) return null
        fs.read(file) { readUtf8() }.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clear() {
        runCatching { fs.delete(file, mustExist = false) }
    }

    companion object {
        const val FILE = "diagnostics.txt"

        /** About 32 KB: enough for a handful of stack traces on a mail body, small on disk. */
        const val MAX_CHARS = 32_000
    }
}

/** The process's log, beside the settings and the crash report. */
val diagnosticLog: DiagnosticLog by lazy { DiagnosticLog() }
