package io.github.akonan.tachyon

/**
 * Build switches for changes that are measured one at a time (perf/report.md, "Goal run").
 * A switch is `const`, so a disabled change is compiled out by R8. Kept changes stay `true`;
 * a reverted change is deleted together with its switch.
 */
internal object Exp {
    /** LCD panels: show the keyboard at rest at once instead of sliding it in (LauncherActivity.setInstantKeyboard). */
    const val INSTANT_IME = true
    /** LCD panels with system animations on: FLAG_SHOW_WALLPAPER for the short HOME transition. */
    const val WALLPAPER_TRANSITION = true
    /** Ask for the next display vsync at the first lifecycle callback of a start (LauncherActivity.requestEarlyVsync). */
    const val EARLY_VSYNC = true
    /** LCD, animations on, Tachyon is the assistant: HOME without the system transition (LauncherActivity.adoptJumpCut). */
    const val JUMP_CUT = true
    /** The editor description carries the query text, so the keyboard need not fetch it before its first frame (LauncherView.onCreateInputConnection). */
    const val EDITOR_INITIAL_TEXT = true
}
