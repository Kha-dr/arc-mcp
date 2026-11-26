package com.danielealbano.androidremotecontrolmcp.services.accessibility

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("CompactDiffFormatter")
class CompactDiffFormatterTest {
    private lateinit var cache: CompactScreenDiffCacheImpl
    private lateinit var formatter: CompactDiffFormatter

    private val portraitScreen =
        ScreenInfo(
            width = 1080,
            height = 2400,
            densityDpi = 420,
            orientation = ScreenInfo.ORIENTATION_PORTRAIT,
        )

    @BeforeEach
    fun setUp() {
        cache = CompactScreenDiffCacheImpl()
        formatter = CompactDiffFormatter(CompactTreeFormatter(), cache)
    }

    private fun node(
        id: String,
        className: String? = "android.widget.TextView",
        text: String? = null,
        contentDescription: String? = null,
        resourceId: String? = null,
        clickable: Boolean = false,
        longClickable: Boolean = false,
        scrollable: Boolean = false,
        editable: Boolean = false,
        enabled: Boolean = true,
        visible: Boolean = true,
        webRole: String? = null,
        children: List<AccessibilityNodeData> = emptyList(),
    ): AccessibilityNodeData =
        AccessibilityNodeData(
            id = id,
            className = className,
            text = text,
            contentDescription = contentDescription,
            resourceId = resourceId,
            bounds = BoundsData(0, 0, 100, 50),
            clickable = clickable,
            longClickable = longClickable,
            focusable = false,
            scrollable = scrollable,
            editable = editable,
            isPassword = false,
            hintText = null,
            labeledByText = null,
            enabled = enabled,
            visible = visible,
            webRole = webRole,
            targetUrl = null,
            actions = emptyList(),
            children = children,
        )

    private fun singleWindow(
        packageName: String,
        children: List<AccessibilityNodeData>,
    ): MultiWindowResult =
        MultiWindowResult(
            windows =
                listOf(
                    WindowData(
                        windowId = 0,
                        windowType = "APPLICATION",
                        packageName = packageName,
                        title = "App",
                        activityName = ".MainActivity",
                        layer = 0,
                        focused = true,
                        tree = node(id = "root", className = "android.widget.FrameLayout", children = children),
                    ),
                ),
            degraded = false,
        )

    @Test
    fun `first call returns full numbered list with roles, labels, and state suffixes`() {
        val result =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", className = "android.widget.Switch", text = "Wi-Fi", clickable = true),
                    node(id = "n2", className = "android.widget.EditText", text = "Search", editable = true),
                    node(id = "n3", className = "android.widget.Button", text = "Submit", clickable = true),
                    node(
                        id = "n4",
                        className = "androidx.recyclerview.widget.RecyclerView",
                        resourceId = "com.example:id/items_list",
                        scrollable = true,
                    ),
                    node(
                        id = "n5",
                        className = "android.widget.ImageView",
                        contentDescription = "Avatar\n\"pic\"",
                    ),
                    node(
                        id = "n6",
                        className = "android.widget.TextView",
                        text = "Disabled",
                        enabled = false,
                        visible = false,
                    ),
                    node(id = "n7", className = "android.widget.FrameLayout"),
                ),
            )

        val output = formatter.format(result, portraitScreen)

        assertEquals(
            "com.example.app | portrait | 6 items\n" +
                "[0] toggle \"Wi-Fi\" (n1)\n" +
                "[1] input \"Search\" (n2)\n" +
                "[2] button \"Submit\" (n3)\n" +
                "[3] list \"items_list\" (n4)\n" +
                "[4] image \"Avatar \\\"pic\\\"\" (n5)\n" +
                "[5] text \"Disabled\" (disabled) (offscreen) (n6)",
            output,
        )
    }

    @Test
    fun `identical screen on second call returns no change`() {
        val result =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "Hello"),
                    node(id = "n2", text = "World", clickable = true),
                ),
            )

        formatter.format(result, portraitScreen)
        val second = formatter.format(result, portraitScreen)

        assertEquals("com.example.app | portrait | no change", second)
    }

    @Test
    fun `less than 60 percent changed returns incremental diff and updates cache`() {
        val initial =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "One"),
                    node(id = "n2", text = "Two"),
                    node(id = "n3", text = "Three"),
                    node(id = "n4", text = "Four"),
                    node(id = "n5", text = "Five"),
                ),
            )
        val updated =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "One"),
                    node(id = "n2", text = "Two"),
                    node(id = "n3", text = "Three updated"),
                    node(id = "n4", text = "Four"),
                    node(id = "n5", text = "Five"),
                ),
            )

        formatter.format(initial, portraitScreen)
        val diff = formatter.format(updated, portraitScreen)

        assertEquals(
            "com.example.app | portrait | 5 items | 1 changed:\n" +
                "[2] text \"Three updated\" (n3)",
            diff,
        )

        val third = formatter.format(updated, portraitScreen)
        assertEquals("com.example.app | portrait | no change", third)
    }

    @Test
    fun `60 percent or more changed falls back to full list`() {
        val initial =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "One"),
                    node(id = "n2", text = "Two"),
                    node(id = "n3", text = "Three"),
                    node(id = "n4", text = "Four"),
                    node(id = "n5", text = "Five"),
                ),
            )
        val updated =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "One"),
                    node(id = "n2", text = "Two"),
                    node(id = "n3", text = "New Three"),
                    node(id = "n4", text = "New Four"),
                    node(id = "n5", text = "New Five"),
                ),
            )

        formatter.format(initial, portraitScreen)
        val output = formatter.format(updated, portraitScreen)

        assertEquals(
            "com.example.app | portrait | 5 items\n" +
                "[0] text \"One\" (n1)\n" +
                "[1] text \"Two\" (n2)\n" +
                "[2] text \"New Three\" (n3)\n" +
                "[3] text \"New Four\" (n4)\n" +
                "[4] text \"New Five\" (n5)",
            output,
        )
    }

    @Test
    fun `package change resets cache and returns full list`() {
        val appA = singleWindow("com.example.a", listOf(node(id = "n1", text = "Same")))
        val appB = singleWindow("com.example.b", listOf(node(id = "n1", text = "Same")))

        formatter.format(appA, portraitScreen)
        val output = formatter.format(appB, portraitScreen)

        assertEquals(
            "com.example.b | portrait | 1 items\n[0] text \"Same\" (n1)",
            output,
        )
    }

    @Test
    fun `full true forces full list even when screen is unchanged`() {
        val result = singleWindow("com.example.app", listOf(node(id = "n1", text = "Item")))

        formatter.format(result, portraitScreen)
        val forcedFull = formatter.format(result, portraitScreen, full = true)

        assertEquals(
            "com.example.app | portrait | 1 items\n[0] text \"Item\" (n1)",
            forcedFull,
        )
    }

    @Test
    fun `respects includeOffscreen false option`() {
        val result =
            singleWindow(
                "com.example.app",
                listOf(
                    node(id = "n1", text = "Visible", visible = true),
                    node(id = "n2", text = "Hidden", visible = false),
                ),
            )

        val output =
            formatter.format(
                result,
                portraitScreen,
                options = ScreenStateFormatOptions(includeOffscreen = false),
            )

        assertEquals(
            "com.example.app | portrait | 1 items\n[0] text \"Visible\" (n1)",
            output,
        )
    }
}
