package com.danielealbano.androidremotecontrolmcp.services.accessibility

import javax.inject.Inject

/**
 * Formats a post-merge, post-redaction [MultiWindowResult] into a concise numbered list
 * (`[idx] role "label" (node_id)`) with incremental screen diffing backed by [CompactScreenDiffCache].
 */
class CompactDiffFormatter
    @Inject
    constructor(
        private val compactTreeFormatter: CompactTreeFormatter,
        private val diffCache: CompactScreenDiffCache,
    ) {
        /**
         * Formats [result] as a compact numbered list or an incremental diff against the cached screen.
         *
         * When [full] is false, the active window's package name matches the cached snapshot, and
         * fewer than 60% of lines changed, only the changed lines are returned. If nothing changed,
         * a single-line `"$packageName | $orientation | no change"` summary is returned.
         */
        fun format(
            result: MultiWindowResult,
            screenInfo: ScreenInfo,
            options: ScreenStateFormatOptions = ScreenStateFormatOptions(),
            full: Boolean = false,
        ): String {
            val packageName = resolvePackageName(result)
            val orientation = screenInfo.orientation
            val keptNodes = collectKeptNodes(result, options)
            val lines = keptNodes.mapIndexed { idx, node -> formatLine(idx, node) }

            val cached = diffCache.get()
            if (!full && cached != null && cached.packageName == packageName) {
                val diffOutput = formatDiff(packageName, orientation, lines, cached.lines)
                if (diffOutput != null) {
                    return diffOutput
                }
            }

            diffCache.update(packageName, lines)
            return formatFull(packageName, orientation, lines)
        }

        private fun formatDiff(
            packageName: String,
            orientation: String,
            lines: List<String>,
            previousLines: List<String>,
        ): String? {
            if (lines.isEmpty() && previousLines.isNotEmpty()) {
                return null
            }
            val prevSet = previousLines.toHashSet()
            val changed = lines.filter { it !in prevSet }
            if (changed.isEmpty()) {
                return "$packageName | $orientation | no change"
            }
            if (changed.size < lines.size * DIFF_CHANGE_THRESHOLD) {
                diffCache.update(packageName, lines)
                return "$packageName | $orientation | ${lines.size} items | " +
                    "${changed.size} changed:\n${changed.joinToString("\n")}"
            }
            return null
        }

        private fun formatFull(
            packageName: String,
            orientation: String,
            lines: List<String>,
        ): String {
            val header = "$packageName | $orientation | ${lines.size} items"
            return if (lines.isEmpty()) {
                header
            } else {
                "$header\n${lines.joinToString("\n")}"
            }
        }

        private fun resolvePackageName(result: MultiWindowResult): String =
            result.windows.firstOrNull { it.focused }?.packageName
                ?: result.windows.firstOrNull()?.packageName
                ?: UNKNOWN_PACKAGE

        private fun collectKeptNodes(
            result: MultiWindowResult,
            options: ScreenStateFormatOptions,
        ): List<AccessibilityNodeData> {
            val collected = mutableListOf<AccessibilityNodeData>()
            for (window in result.windows) {
                walkNode(window.tree, options, collected)
            }
            return collected
        }

        private fun walkNode(
            node: AccessibilityNodeData,
            options: ScreenStateFormatOptions,
            collected: MutableList<AccessibilityNodeData>,
        ) {
            if (compactTreeFormatter.isListed(node, options)) {
                collected.add(node)
            }
            for (child in node.children) {
                walkNode(child, options, collected)
            }
        }

        internal fun formatLine(
            index: Int,
            node: AccessibilityNodeData,
        ): String {
            val role = resolveRole(node)
            val label = resolveLabel(node)
            val stateSuffix = resolveStateSuffix(node)
            return "[$index] $role \"$label\"$stateSuffix (${node.id})"
        }

        internal fun resolveRole(node: AccessibilityNodeData): String {
            val simpleClass = compactTreeFormatter.simplifyClassName(node.className)
            return when {
                isToggleNode(node, simpleClass) -> ROLE_TOGGLE
                node.editable -> ROLE_INPUT
                node.clickable || node.longClickable -> ROLE_BUTTON
                node.scrollable -> ROLE_LIST
                isImageNode(node, simpleClass) -> ROLE_IMAGE
                else -> ROLE_TEXT
            }
        }

        private fun isToggleNode(
            node: AccessibilityNodeData,
            simpleClass: String,
        ): Boolean =
            node.webRole in TOGGLE_WEB_ROLES ||
                simpleClass in TOGGLE_CLASS_NAMES

        private fun isImageNode(
            node: AccessibilityNodeData,
            simpleClass: String,
        ): Boolean =
            node.webRole == WEB_ROLE_IMAGE ||
                simpleClass.contains(IMAGE_CLASS_SUBSTRING)

        internal fun resolveLabel(node: AccessibilityNodeData): String {
            val simpleClass =
                compactTreeFormatter
                    .simplifyClassName(node.className)
                    .takeIf { it != CompactTreeFormatter.NULL_VALUE }
            val raw =
                node.text?.takeIf { it.isNotBlank() }
                    ?: node.contentDescription?.takeIf { it.isNotBlank() }
                    ?: shortResourceId(node.resourceId)
                    ?: simpleClass
                    ?: FALLBACK_LABEL
            return sanitizeLabel(raw, truncate = node.webRole == null)
        }

        private fun shortResourceId(resourceId: String?): String? {
            if (resourceId.isNullOrBlank()) return null
            val afterSlash = resourceId.substringAfterLast('/')
            val short = afterSlash.substringAfterLast(':').trim()
            return short.ifEmpty { null }
        }

        private fun sanitizeLabel(
            raw: String,
            truncate: Boolean,
        ): String {
            val cleaned =
                raw
                    .replace('\t', ' ')
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .replace("\"", "\\\"")
                    .trim()
                    .ifEmpty { FALLBACK_LABEL }
            return if (truncate && cleaned.length > MAX_LABEL_LENGTH) {
                cleaned.substring(0, MAX_LABEL_LENGTH) + TRUNCATION_SUFFIX
            } else {
                cleaned
            }
        }

        private fun resolveStateSuffix(node: AccessibilityNodeData): String {
            val states =
                buildList {
                    if (!node.enabled) add(STATE_DISABLED)
                    if (!node.visible) add(STATE_OFFSCREEN)
                }
            return if (states.isEmpty()) {
                ""
            } else {
                " " + states.joinToString(" ") { "($it)" }
            }
        }

        companion object {
            internal const val DIFF_CHANGE_THRESHOLD = 0.6
            internal const val MAX_LABEL_LENGTH = 100
            private const val TRUNCATION_SUFFIX = "..."
            private const val UNKNOWN_PACKAGE = "unknown"
            private const val FALLBACK_LABEL = "element"

            private const val ROLE_TOGGLE = "toggle"
            private const val ROLE_INPUT = "input"
            private const val ROLE_BUTTON = "button"
            private const val ROLE_LIST = "list"
            private const val ROLE_IMAGE = "image"
            private const val ROLE_TEXT = "text"

            private const val STATE_DISABLED = "disabled"
            private const val STATE_OFFSCREEN = "offscreen"

            private const val WEB_ROLE_IMAGE = "img"
            private const val IMAGE_CLASS_SUBSTRING = "Image"

            private val TOGGLE_WEB_ROLES = setOf("checkbox", "switch", "radio")
            private val TOGGLE_CLASS_NAMES =
                setOf(
                    "CheckBox",
                    "Switch",
                    "SwitchCompat",
                    "MaterialSwitch",
                    "ToggleButton",
                    "RadioButton",
                    "CompoundButton",
                    "AppCompatCheckBox",
                    "AppCompatRadioButton",
                    "MaterialCheckBox",
                    "MaterialRadioButton",
                )
        }
    }
