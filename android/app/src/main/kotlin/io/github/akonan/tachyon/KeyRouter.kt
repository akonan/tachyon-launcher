package io.github.akonan.tachyon

import android.view.KeyEvent
import io.github.akonan.tachyon.core.LauncherEngine
import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.HardwareKey
import io.github.akonan.tachyon.core.config.VolumeKeys
import java.util.Locale

/**
 * All hardware-key handling in one place (the activity forwards every [KeyEvent] here first).
 *
 * - Named keys map to [HardwareKey] bindings from config: volume up/down (default: move the
 *   selection; held keys repeat), Enter / D-pad center (run the selection), Menu, and the smart
 *   key once its keycode is known (`keys.smartKeyCodes`). D-pad up/down follow the volume keys.
 * - Long press (500 ms) of Enter or the smart key runs `smartKeyLong` (default: Actions); long
 *   press of a volume key runs `volumeUpLong`/`volumeDownLong` only when bound, otherwise the
 *   key auto-repeats.
 * - A key bound to `selectNext`/`selectPrevious` is left to the system when there is nothing to
 *   move (Home without visible pins, an empty list, the dashboard), and a real volume key also
 *   while audio plays or a call is on: the volume keys then change the volume as usual.
 *   `home.volumeKeys` changes the volume-key part: `select` keeps them on the selection while
 *   audio plays, `volume` never uses them for the selection ([VolumeKeys]).
 * - Raw keycodes can be bound with `keys."code:<n>"`.
 * - Every key the launcher does not handle is recorded in [log] so the Key tester (`> keys`)
 *   can show it later: that is how to discover the Palma smart key's code.
 */
class KeyRouter(
    private val engine: LauncherEngine,
    run: (Action) -> Unit,
    /** Field reads only: false when a selection move has nothing to move. */
    private val canMoveSelection: () -> Boolean,
    /** Music or a call is playing; asked once per press, only when a move would happen. */
    private val audioActive: () -> Boolean,
) {

    /** Newest first; shown by the Key tester. */
    val log = ArrayDeque<String>()

    /** True while the Key tester is open: everything except Back is logged, nothing runs. */
    var testerOpen = false
    var onLogged: (() -> Unit)? = null

    private val press = KeyPress(run)

    fun dispatch(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (testerOpen) {
            if (code == KeyEvent.KEYCODE_BACK) return false
            record(event, "tester")
            return true
        }
        val raw = engine.keyCodeAction(code)
        val hk: HardwareKey? = when {
            raw != null -> null
            engine.isSmartKeyCode(code) -> HardwareKey.SMART_KEY
            else -> when (code) {
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_DPAD_UP -> HardwareKey.VOLUME_UP
                KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> HardwareKey.VOLUME_DOWN
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> HardwareKey.ENTER
                KeyEvent.KEYCODE_MENU -> HardwareKey.MENU
                else -> null
            }
        }
        if (raw == null && hk == null) {
            if (isUnknown(code)) record(event, "unbound")
            return false
        }
        val action: Action? = raw ?: when (hk) {
            HardwareKey.ENTER -> engine.keyAction(HardwareKey.ENTER) ?: engine.keyAction(HardwareKey.SMART_KEY) ?: RUN_SELECTED
            HardwareKey.SMART_KEY -> engine.keyAction(HardwareKey.SMART_KEY) ?: RUN_SELECTED
            else -> engine.keyAction(hk!!)
        }
        if (action == null || action == Action.None) {
            record(event, "unbound")
            return false
        }
        val longAction = when (hk) {
            HardwareKey.VOLUME_UP -> engine.keyAction(HardwareKey.VOLUME_UP_LONG)
            HardwareKey.VOLUME_DOWN -> engine.keyAction(HardwareKey.VOLUME_DOWN_LONG)
            HardwareKey.ENTER, HardwareKey.SMART_KEY -> engine.keyAction(HardwareKey.SMART_KEY_LONG) ?: OPEN_ACTIONS
            else -> null
        }?.takeIf { it != Action.None }
        val repeats = hk == HardwareKey.VOLUME_UP || hk == HardwareKey.VOLUME_DOWN
        val down = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return true
        }
        // Decided once per press, on its first DOWN; its repeats and UP follow that decision.
        val pass = down && event.repeatCount == 0 && longAction == null && passesToSystem(code, action)
        return press.on(code, down, event.repeatCount, event.eventTime, event.isCanceled, pass, action, longAction, repeats)
    }

    /**
     * A selection move that cannot do anything (empty Home, empty list, the dashboard) leaves the
     * key to the system, so the volume keys still change the volume there. Real volume keys also
     * go to the system while audio plays or a call is on, unless `home.volumeKeys` says
     * otherwise (a field read of the parsed config). Any other bound action keeps the key.
     */
    private fun passesToSystem(code: Int, action: Action): Boolean = passesToSystem(
        action, code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN,
        engine.config.home.volumeKeys, canMoveSelection, audioActive,
    )

    /** Keys the system or text input needs are not "unknown" (letters, Back, Home, ...). */
    private fun isUnknown(code: Int): Boolean = when {
        code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_HOME || code == KeyEvent.KEYCODE_DEL -> false
        code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 || code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> false
        code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_SHIFT_LEFT || code == KeyEvent.KEYCODE_SHIFT_RIGHT -> false
        else -> true
    }

    private fun record(e: KeyEvent, why: String) {
        // "<name> <code>" TAB "<action> scan <n> [rep <n>]": title and value of a Key tester row.
        val line = String.format(
            Locale.ROOT, "%s %d\t%s scan %d%s %s",
            KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_"), e.keyCode,
            when (e.action) { KeyEvent.ACTION_DOWN -> "down"; KeyEvent.ACTION_UP -> "up"; else -> "multi" },
            e.scanCode, if (e.repeatCount > 0) " rep ${e.repeatCount}" else "", why,
        )
        log.addFirst(line)
        while (log.size > MAX_LOG) log.removeLast()
        onLogged?.invoke()
    }

    companion object {
        const val LONG_PRESS_MS = 500L

        internal fun passesToSystem(
            action: Action, volumeKey: Boolean, mode: VolumeKeys, canMove: () -> Boolean, audioActive: () -> Boolean,
        ): Boolean {
            if (action !is Action.Builtin) return false
            if (action.command != BuiltinCommand.SELECT_NEXT && action.command != BuiltinCommand.SELECT_PREVIOUS) return false
            if (volumeKey && mode == VolumeKeys.VOLUME) return true
            if (!canMove()) return true
            // Last, and only for real volume keys in auto mode: the audio query costs binder calls.
            return volumeKey && mode == VolumeKeys.AUTO && audioActive()
        }
        private const val MAX_LOG = 24
        private val RUN_SELECTED = Action.Builtin(BuiltinCommand.RUN_SELECTED)
        private val OPEN_ACTIONS = Action.Builtin(BuiltinCommand.OPEN_ACTIONS)
    }
}

/**
 * The press state of [KeyRouter]: one press is a DOWN, its auto-repeats and an UP of the same
 * key. Whether the launcher takes the press is fixed on the first DOWN ([passOnDown]); the
 * repeats and the UP return the same answer, so the system never sees half a press.
 */
internal class KeyPress(private val run: (Action) -> Unit) {
    private var downCode = 0
    private var downTime = 0L
    private var longFired = false
    /** The key whose press was left to the system; 0 when none. */
    private var passedCode = 0

    /** Returns true when the launcher consumed the event. */
    fun on(
        code: Int, down: Boolean, repeatCount: Int, eventTime: Long, canceled: Boolean,
        passOnDown: Boolean, action: Action, longAction: Action?, repeats: Boolean,
    ): Boolean {
        if (down && repeatCount == 0) {
            if (passOnDown) { passedCode = code; return false }
            if (code == passedCode) passedCode = 0
        } else if (code == passedCode) {
            if (!down) passedCode = 0
            return false
        }
        if (down) {
            if (repeatCount == 0) {
                downCode = code
                downTime = eventTime
                longFired = false
                if (longAction == null) run(action)
            } else if (longAction != null) {
                if (!longFired && code == downCode && eventTime - downTime >= KeyRouter.LONG_PRESS_MS) {
                    longFired = true
                    run(longAction)
                }
            } else if (repeats) {
                run(action) // a held volume key keeps moving the selection
            }
        } else if (longAction != null && code == downCode && !longFired && !canceled) {
            run(action)
        }
        return true
    }
}
