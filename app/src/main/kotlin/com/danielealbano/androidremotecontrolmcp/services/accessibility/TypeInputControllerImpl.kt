package com.danielealbano.androidremotecontrolmcp.services.accessibility

import android.accessibilityservice.AccessibilityInputConnection
import android.os.Build
import android.text.InputType
import android.view.KeyEvent
import androidx.annotation.RequiresApi
import javax.inject.Inject

/**
 * Implementation of [TypeInputController] that delegates to the
 * [AccessibilityInputConnection] obtained from the [McpAccessibilityService]'s
 * [InputMethod] instance.
 *
 * All methods access the singleton [McpAccessibilityService.inputMethodInstance]
 * to get the current [AccessibilityInputConnection].
 *
 * **Threading**: The AccessibilityInputConnection is an IPC proxy managed by
 * the accessibility framework — NOT a View-bound InputConnection. Methods can
 * be called safely from any thread. If runtime testing reveals thread-safety
 * issues, the [TypeInputController] interface methods would need to be changed
 * to `suspend` to enable `withContext(Dispatchers.Main)`.
 *
 * **Concurrency**: This class is stateless and safe to call from any thread.
 * Callers must use the file-level `typeOperationMutex` in the typing tools
 * to serialize operations and prevent interleaved character commits.
 *
 * **Return values**: The underlying AccessibilityInputConnection methods return
 * `void`. The Boolean return here indicates IC availability only — NOT whether
 * the target field accepted the operation.
 */
class TypeInputControllerImpl
    @Inject
    constructor() : TypeInputController {
        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        private fun getInputConnection() = McpAccessibilityService.inputMethodInstance?.getCurrentInputConnection()

        private inline fun withInputConnection(block: (AccessibilityInputConnection) -> Unit): Boolean {
            val ic =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    getInputConnection()
                } else {
                    null
                }
            return if (ic != null) {
                block(ic)
                true
            } else {
                false
            }
        }

        override fun isReady(): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                McpAccessibilityService.inputMethodInstance?.getCurrentInputStarted() == true &&
                    getInputConnection() != null
            } else {
                false
            }

        override fun commitText(
            text: CharSequence,
            newCursorPosition: Int,
        ): Boolean = withInputConnection { it.commitText(text, newCursorPosition, null) }

        override fun setSelection(
            start: Int,
            end: Int,
        ): Boolean = withInputConnection { it.setSelection(start, end) }

        override fun getSurroundingText(
            beforeLength: Int,
            afterLength: Int,
            flags: Int,
        ): SurroundingTextData? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
            return getInputConnection()
                ?.getSurroundingText(beforeLength, afterLength, flags)
                ?.let { surrounding ->
                    SurroundingTextData(
                        text = surrounding.text,
                        selectionStart = surrounding.selectionStart,
                        selectionEnd = surrounding.selectionEnd,
                        offset = surrounding.offset,
                    )
                }
        }

        override fun performContextMenuAction(id: Int): Boolean =
            withInputConnection {
                it.performContextMenuAction(id)
            }

        override fun sendKeyEvent(event: KeyEvent): Boolean = withInputConnection { it.sendKeyEvent(event) }

        override fun deleteSurroundingText(
            beforeLength: Int,
            afterLength: Int,
        ): Boolean = withInputConnection { it.deleteSurroundingText(beforeLength, afterLength) }

        override fun isPasswordInput(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
            return McpAccessibilityService.inputMethodInstance
                ?.currentInputEditorInfo
                ?.let { isPasswordInputType(it.inputType) } == true
        }
    }

/** Whether [inputType] (an `EditorInfo.inputType`) is a text or number password input. */
internal fun isPasswordInputType(inputType: Int): Boolean {
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_TEXT -> variation in TEXT_PASSWORD_VARIATIONS
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}

private val TEXT_PASSWORD_VARIATIONS =
    setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
    )
