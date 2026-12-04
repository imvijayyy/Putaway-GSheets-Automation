
package com.vijay.putawayautomation
import android.os.Build
import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class PutawayAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile private var instance: PutawayAccessibilityService? = null
        @Volatile private var actions: List<PutawayStep> = emptyList()
        @Volatile private var delayMs: Long = 2000L
        @Volatile private var running = false
        @Volatile private var paused = false

        fun begin(steps: List<PutawayStep>, delay: Long) {
            actions = steps.toList(); delayMs = delay; running = true; paused = false
            instance?.startSequence()
        }
        fun togglePause() {
            paused = !paused
            if (!paused) instance?.schedule(0)
        }
        fun stopRun() { running = false; paused = false }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var position = 0

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stopRun() }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    private fun startSequence() { position = 0; schedule(1500) }

    fun schedule(wait: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (!running || paused) return@postDelayed
            if (position >= actions.size) { running = false; return@postDelayed }
            val step = actions[position]
            val root = rootInActiveWindow
            if (root == null) { stopWithError(); return@postDelayed }

            if (step.kind == StepKind.CLOSE) {
                val close = findTextNode(root, "CLOSE PUTAWAY")
                if (close == null || !clickNodeOrParent(close)) { stopWithError(); return@postDelayed }
                position++
                schedule(delayMs + 1200L)
            } else {
                val field = findEditable(root)
                if (field == null) { stopWithError(); return@postDelayed }
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, step.value)
                }
                val setOk = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                val enterOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    field.performAction(
        AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
    )
} else {
    false
}
                if (!setOk || !enterOk) { stopWithError(); return@postDelayed }
                position++
                schedule(delayMs)
            }
        }, wait)
    }

    private fun stopWithError() {
        running = false; paused = false
        // Deliberately stop rather than guessing a control or repeating a barcode.
    }

    private fun findEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isEnabled && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) {
            val found = findEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun findTextNode(node: AccessibilityNodeInfo?, target: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        if (text.contains(target, true) || description.contains(target, true)) return node
        for (i in 0 until node.childCount) {
            val found = findTextNode(node.getChild(i), target)
            if (found != null) return found
        }
        return null
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        var parent = node.parent
        repeat(4) {
            if (parent != null) {
                if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                parent = parent.parent
            }
        }
        return false
    }
}
