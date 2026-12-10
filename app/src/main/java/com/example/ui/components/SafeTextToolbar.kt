package com.example.ui.components

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/**
 * Re-entrancy-safe [TextToolbar] implementation that prevents [ActionMode.finish] from
 * being invoked twice on the same [ActionMode.TYPE_FLOATING] instance (which causes
 * `DecorView: Destroying unexpected ActionMode instance of TYPE_FLOATING ... Expected null`).
 */
class SafeTextToolbar(private val view: View) : TextToolbar {

    override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        private set

    private var actionMode: ActionMode? = null
    private var isFinishing: Boolean = false
    private var contentRect: Rect = Rect.Zero

    private var onCopyRequested: (() -> Unit)? = null
    private var onPasteRequested: (() -> Unit)? = null
    private var onCutRequested: (() -> Unit)? = null
    private var onSelectAllRequested: (() -> Unit)? = null
    private var onAutofillRequested: (() -> Unit)? = null

    private val callback = object : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            if (mode == null || menu == null) return false
            updateMenu(menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            if (mode == null || menu == null) return false
            return updateMenu(menu)
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            val action = when (item?.itemId) {
                MENU_COPY -> onCopyRequested
                MENU_PASTE -> onPasteRequested
                MENU_CUT -> onCutRequested
                MENU_SELECT_ALL -> onSelectAllRequested
                MENU_AUTOFILL -> onAutofillRequested
                else -> return false
            }
            action?.invoke()
            // Only finish if the action callback itself did not already hide/destroy this ActionMode.
            if (mode != null && actionMode === mode) {
                hide()
            }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            if (actionMode === mode) {
                actionMode = null
                status = TextToolbarStatus.Hidden
            }
        }

        override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: android.graphics.Rect?) {
            outRect?.set(
                contentRect.left.toInt(),
                contentRect.top.toInt(),
                contentRect.right.toInt(),
                contentRect.bottom.toInt()
            )
        }
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        showMenu(
            rect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested,
            onAutofillRequested = null
        )
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?
    ) {
        if (!view.isAttachedToWindow) return

        this.contentRect = rect
        this.onCopyRequested = onCopyRequested
        this.onPasteRequested = onPasteRequested
        this.onCutRequested = onCutRequested
        this.onSelectAllRequested = onSelectAllRequested
        this.onAutofillRequested = onAutofillRequested

        val current = actionMode
        if (current == null) {
            status = TextToolbarStatus.Shown
            actionMode = runCatching {
                view.startActionMode(callback, ActionMode.TYPE_FLOATING)
            }.getOrNull()
            if (actionMode == null) {
                status = TextToolbarStatus.Hidden
            }
        } else {
            runCatching {
                current.invalidate()
                current.invalidateContentRect()
            }
        }
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        val current = actionMode
        actionMode = null
        if (current != null && !isFinishing) {
            isFinishing = true
            try {
                runCatching { current.finish() }
            } finally {
                isFinishing = false
            }
        }
    }

    private fun updateMenu(menu: Menu): Boolean {
        var changed = false
        changed = syncMenuItem(menu, MENU_COPY, ORDER_COPY, android.R.string.copy, onCopyRequested != null) || changed
        changed = syncMenuItem(menu, MENU_PASTE, ORDER_PASTE, android.R.string.paste, onPasteRequested != null) || changed
        changed = syncMenuItem(menu, MENU_CUT, ORDER_CUT, android.R.string.cut, onCutRequested != null) || changed
        changed = syncMenuItem(menu, MENU_SELECT_ALL, ORDER_SELECT_ALL, android.R.string.selectAll, onSelectAllRequested != null) || changed
        changed = syncMenuItem(menu, MENU_AUTOFILL, ORDER_AUTOFILL, android.R.string.autofill, onAutofillRequested != null) || changed
        return changed
    }

    private fun syncMenuItem(
        menu: Menu,
        itemId: Int,
        order: Int,
        titleRes: Int,
        visible: Boolean
    ): Boolean {
        val existing = menu.findItem(itemId)
        return if (visible && existing == null) {
            menu.add(0, itemId, order, titleRes).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            true
        } else if (!visible && existing != null) {
            menu.removeItem(itemId)
            true
        } else {
            false
        }
    }

    private companion object {
        const val MENU_COPY = 0
        const val MENU_PASTE = 1
        const val MENU_CUT = 2
        const val MENU_SELECT_ALL = 3
        const val MENU_AUTOFILL = 4

        const val ORDER_COPY = 0
        const val ORDER_PASTE = 1
        const val ORDER_CUT = 2
        const val ORDER_SELECT_ALL = 3
        const val ORDER_AUTOFILL = 4
    }
}

@Composable
fun ProvideSafeTextToolbar(content: @Composable () -> Unit) {
    val view = LocalView.current
    val safeTextToolbar = remember(view) { SafeTextToolbar(view) }

    DisposableEffect(view, safeTextToolbar) {
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                safeTextToolbar.hide()
            }
        }
        view.addOnAttachStateChangeListener(listener)
        onDispose {
            view.removeOnAttachStateChangeListener(listener)
            safeTextToolbar.hide()
        }
    }

    CompositionLocalProvider(LocalTextToolbar provides safeTextToolbar) {
        content()
    }
}
