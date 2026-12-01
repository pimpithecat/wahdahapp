package world.taqwa.app.mushaf

import okio.Path

/** App-private storage for downloaded Mushaf pages and their coordinate database. */
expect fun mushafFilesDirectory(): Path
