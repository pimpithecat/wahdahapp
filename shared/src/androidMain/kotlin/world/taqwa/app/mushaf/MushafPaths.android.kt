package world.taqwa.app.mushaf

import okio.Path
import okio.Path.Companion.toPath
import java.io.File
import world.taqwa.app.settings.appContext

actual fun mushafFilesDirectory(): Path {
    val directory = File(appContext.filesDir, "mushaf")
    directory.mkdirs()
    return directory.path.toPath()
}
