package com.danielealbano.androidremotecontrolmcp.manifest

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Guards that `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is declared in `src/main/AndroidManifest.xml`.
 *
 * This self-distributed fork requests direct Doze battery-optimization exemption so the app
 * appears on OEM battery optimization lists and can keep the MCP server running reliably.
 */
@DisplayName("Battery-optimization permission")
class BatteryPermissionManifestTest {
    @Test
    fun `main manifest declares battery optimization exemption`() {
        assertTrue(BATTERY_PERMISSION in usesPermissionsIn(MAIN_MANIFEST)) {
            "$BATTERY_PERMISSION must be declared in $MAIN_MANIFEST."
        }
    }

    /** Returns the `android:name` of every `<uses-permission>` in the manifest, or empty if absent. */
    private fun usesPermissionsIn(relativePath: String): Set<String> {
        val manifest = resolveManifest(relativePath) ?: return emptySet()
        val document =
            DocumentBuilderFactory
                .newInstance()
                .apply { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                .newDocumentBuilder()
                .parse(manifest)

        val nodes = document.getElementsByTagName("uses-permission")
        return (0 until nodes.length)
            .map { index -> (nodes.item(index) as Element).getAttribute("android:name") }
            .toSet()
    }

    /** Unit tests run with the module directory as CWD; fall back to the repository root. Null when absent. */
    private fun resolveManifest(relativePath: String): File? =
        listOf(File(relativePath), File("app", relativePath)).firstOrNull { it.isFile }

    private companion object {
        const val MAIN_MANIFEST = "src/main/AndroidManifest.xml"
        const val BATTERY_PERMISSION = "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"
    }
}
