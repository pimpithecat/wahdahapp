package world.taqwa.app.schedule

actual object SchedulePdfExporter {
    actual val isSupported: Boolean = false

    actual suspend fun export(request: SchedulePdfRequest): Boolean = false
}
