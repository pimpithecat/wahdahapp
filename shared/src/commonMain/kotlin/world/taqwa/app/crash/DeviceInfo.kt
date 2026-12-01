package world.taqwa.app.crash

/**
 * The five facts a crash report carries about where it happened (crash spec §2). Nothing in
 * here identifies a person: the language is the phone's language tag, the device its model name.
 */
data class DeviceInfo(
    val appVersion: String,
    val build: String,
    val platform: String,
    val device: String,
    val language: String,
)

/** Read from the platform: the bundle or package for the version, the OS for the rest. */
expect fun deviceInfo(): DeviceInfo

/** What a report says when even reading the version fails; the trace is still worth having. */
fun unknownDevice(): DeviceInfo = DeviceInfo("?", "?", "?", "?", "?")

/**
 * The version a tester should quote: "1.3.1 (40)". The marketing name alone cannot tell two
 * builds of the same release apart, and the build number is what Play stores the AAB under.
 */
fun versionLabel(info: DeviceInfo = deviceInfoOrUnknown()): String = "${info.appVersion} (${info.build})"
