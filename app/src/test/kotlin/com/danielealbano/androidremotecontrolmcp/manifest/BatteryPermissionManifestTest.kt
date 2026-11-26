package com.danielealbano.androidremotecontrolmcp.manifest

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Guards that `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is not declared in `src/main/AndroidManifest.xml`.
 *
 * F-Droid flags this permission, so it MUST NOT be declared in the manifest. This test parses the
 * checked-in manifest directly — no Robolectric, no device — so a misplaced declaration fails the build.
 */
@DisplayName("Battery-optimization permission")
class BatteryPermissionManifestTest {
    @Test
    fun `main manifest does not declare it`() {
        assertFalse(BATTERY_PERMISSION in usesPermissionsIn(MAIN_MANIFEST)) {
            "$BATTERY_PERMISSION must NOT be declared in $MAIN_MANIFEST — F-Droid flags it."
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
