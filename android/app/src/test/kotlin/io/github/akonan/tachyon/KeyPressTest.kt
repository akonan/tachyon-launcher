package io.github.akonan.tachyon

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.config.VolumeKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyPressTest {
    private val ran = ArrayList<Action>()
    private val press = KeyPress { ran += it }
    private val next = Action.Builtin(BuiltinCommand.SELECT_NEXT)
    private val long = Action.Builtin(BuiltinCommand.OPEN_ACTIONS)

    private fun down(code: Int, rep: Int = 0, t: Long = 0, pass: Boolean = false, longAction: Action? = null) =
        press.on(code, true, rep, t, false, pass, next, longAction, repeats = true)
    private fun up(code: Int, t: Long = 0, longAction: Action? = null) =
        press.on(code, false, 0, t, false, false, next, longAction, repeats = true)

    @Test fun passedPressStaysWithTheSystemThroughRepeatsAndUp() {
        assertFalse(down(VOL_DOWN, pass = true))
        assertFalse(down(VOL_DOWN, rep = 1))
        assertFalse(down(VOL_DOWN, rep = 2))
        assertFalse(up(VOL_DOWN))
        assertTrue(ran.isEmpty())
    }

    @Test fun takenPressMovesAndRepeats() {
        assertTrue(down(VOL_DOWN))
        assertTrue(down(VOL_DOWN, rep = 1))
        assertTrue(up(VOL_DOWN))
        assertEquals(listOf(next, next), ran)
    }

    @Test fun decisionIsPerPress() {
        assertFalse(down(VOL_DOWN, pass = true)); assertFalse(up(VOL_DOWN))
        assertTrue(down(VOL_DOWN)); assertTrue(up(VOL_DOWN))
        assertFalse(down(VOL_DOWN, pass = true)); assertFalse(up(VOL_DOWN))
        assertEquals(listOf(next), ran)
    }

    @Test fun anotherKeyDuringAPassedPressDoesNotSplitIt() {
        assertFalse(down(VOL_UP, pass = true))
        assertTrue(down(VOL_DOWN)); assertTrue(up(VOL_DOWN))
        assertFalse(up(VOL_UP))
        assertEquals(listOf(next), ran)
    }

    @Test fun longPressStillRunsShortOnReleaseAndLongOnHold() {
        assertTrue(down(ENTER, longAction = long))
        assertTrue(up(ENTER, t = 100, longAction = long))
        assertEquals(listOf<Action>(next), ran)
        ran.clear()
        assertTrue(down(ENTER, longAction = long))
        assertTrue(down(ENTER, rep = 1, t = KeyRouter.LONG_PRESS_MS, longAction = long))
        assertTrue(up(ENTER, t = KeyRouter.LONG_PRESS_MS + 10, longAction = long))
        assertEquals(listOf<Action>(long), ran)
    }

    @Test fun onlyAnIdleOrAudibleSelectionMoveGoesToTheSystem() {
        val yes = { true }; val no = { false }
        val boom = { error("audio must not be queried") }
        val prev = Action.Builtin(BuiltinCommand.SELECT_PREVIOUS)
        assertTrue(KeyRouter.passesToSystem(next, volumeKey = true, mode = VolumeKeys.AUTO, canMove = no, audioActive = boom))
        assertTrue(KeyRouter.passesToSystem(prev, volumeKey = false, mode = VolumeKeys.AUTO, canMove = no, audioActive = boom)) // D-pad, empty list
        assertFalse(KeyRouter.passesToSystem(next, volumeKey = true, mode = VolumeKeys.AUTO, canMove = yes, audioActive = no)) // Palma: pins, silence
        assertTrue(KeyRouter.passesToSystem(next, volumeKey = true, mode = VolumeKeys.AUTO, canMove = yes, audioActive = yes))
        assertFalse(KeyRouter.passesToSystem(next, volumeKey = false, mode = VolumeKeys.AUTO, canMove = yes, audioActive = boom))
        // Explicit bindings to anything else keep the key, whatever the state.
        assertFalse(KeyRouter.passesToSystem(Action.Builtin(BuiltinCommand.OPEN_DASHBOARD), true, VolumeKeys.AUTO, no, yes))
        assertFalse(KeyRouter.passesToSystem(long, true, VolumeKeys.AUTO, no, yes))
    }

    @Test fun selectModeKeepsVolumeKeysOnTheSelectionWhileAudioPlays() {
        val yes = { true }; val no = { false }
        val boom = { error("audio must not be queried") }
        val m = VolumeKeys.SELECT
        assertFalse(KeyRouter.passesToSystem(next, volumeKey = true, mode = m, canMove = yes, audioActive = boom))
        assertTrue(KeyRouter.passesToSystem(next, volumeKey = true, mode = m, canMove = no, audioActive = boom)) // empty Home: volume
        assertFalse(KeyRouter.passesToSystem(next, volumeKey = false, mode = m, canMove = yes, audioActive = boom))
        assertFalse(KeyRouter.passesToSystem(long, true, m, no, yes))
    }

    @Test fun volumeModeAlwaysLeavesVolumeKeysToTheSystem() {
        val yes = { true }; val no = { false }
        val boom = { error("must not be queried") }
        val m = VolumeKeys.VOLUME
        assertTrue(KeyRouter.passesToSystem(next, volumeKey = true, mode = m, canMove = boom, audioActive = boom))
        assertTrue(KeyRouter.passesToSystem(Action.Builtin(BuiltinCommand.SELECT_PREVIOUS), true, m, boom, boom))
        // D-pad still moves; other bindings still keep the key.
        assertFalse(KeyRouter.passesToSystem(next, volumeKey = false, mode = m, canMove = yes, audioActive = boom))
        assertTrue(KeyRouter.passesToSystem(next, volumeKey = false, mode = m, canMove = no, audioActive = boom))
        assertFalse(KeyRouter.passesToSystem(long, true, m, yes, yes))
    }

    private companion object {
        const val VOL_UP = 24
        const val VOL_DOWN = 25
        const val ENTER = 66
    }
}
