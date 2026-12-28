package io.github.kichikuou.xsystem4

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import org.libsdl.app.SDLActivity
import java.io.File

// A small bar with the keyboard keys and mouse buttons that a game expects but
// that can't be entered on a touch screen. Every button acts like the real key:
// it is down for as long as it is touched.
@SuppressLint("ViewConstructor")
class KeySidebar(context: Context) : LinearLayout(context) {
    companion object {
        private const val WIDTH_DP = 54
        private const val MARGIN_DP = 6
        private const val MAX_BUTTON_HEIGHT_DP = 44

        // Games poll the key state once per frame, so a shorter tap could be missed.
        private const val MIN_PRESS_MS = 100L

        private const val BAR_COLOR = 0xB0121216.toInt()
        private const val PRESSED_COLOR = 0xFF4A4A58.toInt()
        private const val TEXT_COLOR = 0xFFB4B4BE.toInt()

        fun isSupported(gameRoot: File): Boolean =
            gameRoot.list()?.any { it.equals("Rance03.ain", ignoreCase = true) } ?: false
    }

    private val density = resources.displayMetrics.density
    private val uiHandler = Handler(Looper.getMainLooper())

    init {
        orientation = VERTICAL
        background = GradientDrawable().apply {
            setColor(BAR_COLOR)
            cornerRadius = dp(8).toFloat()
        }

        addKey(R.string.key_skip, KeyEvent.KEYCODE_CTRL_LEFT)
        addKey(R.string.key_auto, KeyEvent.KEYCODE_A)
        addKey(R.string.key_skip_read, KeyEvent.KEYCODE_S)
        addKey(R.string.key_backlog, KeyEvent.KEYCODE_PAGE_UP)
        addKey(R.string.key_rewind, KeyEvent.KEYCODE_MOVE_HOME)
        addKey(R.string.key_voice, KeyEvent.KEYCODE_SPACE)
        addButton(R.string.key_right_click) { down ->
            // A relative motion of zero leaves the cursor where it is.
            SDLActivity.onNativeMouse(
                if (down) MotionEvent.BUTTON_SECONDARY else 0,
                if (down) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP,
                0f, 0f, true)
        }
        addKey(R.string.key_config, KeyEvent.KEYCODE_ESCAPE)
    }

    val barWidth = dp(WIDTH_DP)
    val barMargin = dp(MARGIN_DP)

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private fun addKey(label: Int, keyCode: Int) = addButton(label) { down ->
        if (down) SDLActivity.onNativeKeyDown(keyCode) else SDLActivity.onNativeKeyUp(keyCode)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addButton(label: Int, send: (Boolean) -> Unit) {
        val normal = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
        val pressed = GradientDrawable().apply {
            setColor(PRESSED_COLOR)
            cornerRadius = dp(8).toFloat()
        }
        val view = TextView(context).apply {
            setText(label)
            setTextColor(TEXT_COLOR)
            textSize = 11f
            gravity = Gravity.CENTER
            background = normal
            // The keyboard focus must stay on the game.
            isFocusable = false
        }
        var pressedAt = 0L
        var isDown = false
        val release = Runnable {
            isDown = false
            send(false)
        }
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (isDown) {
                        // Tapped again before the delayed release.
                        uiHandler.removeCallbacks(release)
                        release.run()
                    }
                    pressedAt = event.eventTime
                    view.background = pressed
                    isDown = true
                    send(true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.background = normal
                    val delay = pressedAt + MIN_PRESS_MS - event.eventTime
                    if (delay > 0) uiHandler.postDelayed(release, delay) else release.run()
                }
            }
            true
        }
        val maxHeight = (resources.displayMetrics.run { minOf(widthPixels, heightPixels) } - 2 * dp(MARGIN_DP)) / 8
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, minOf(dp(MAX_BUTTON_HEIGHT_DP), maxHeight)))
    }
}
