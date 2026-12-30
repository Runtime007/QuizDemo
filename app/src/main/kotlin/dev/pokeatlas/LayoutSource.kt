package dev.pokeatlas

import dev.pokeatlas.sdui.LayoutCatalog
import java.io.File
import java.io.IOException

/** Only the debug composition root supplies a private file. Production uses the packaged template. */
internal class LayoutSource(private val override: File?) {
    fun load(): LayoutCatalog {
        if (override == null || !override.isFile || override.length() > LayoutCatalog.MAX_BYTES) {
            return LayoutCatalog.bundled
        }
        return try {
            LayoutCatalog.parse(override.readText())
        } catch (_: IOException) {
            LayoutCatalog.bundled
        }
    }
}
