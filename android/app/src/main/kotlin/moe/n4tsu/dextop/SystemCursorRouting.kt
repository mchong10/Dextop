package moe.n4tsu.dextop

/**
 * Where Android actually draws the system mouse cursor.
 *
 * On Android 16 with the connected-displays cursor (on whenever the desktop
 * experience developer option is on), PointerChoreographer ignores a pointer
 * device's display association whenever that display is part of the display
 * topology, and overlay displays are. The cursor then stays on the topology's
 * current display, usually the phone's own screen, while Dextop's input goes
 * to the desktop. Dextop cannot see this from its side: the uinput device is
 * registered and associated, events are accepted, and no cursor appears on
 * the desktop.
 *
 * `dumpsys input` lists one MousePointerController per display that has a
 * cursor, which is enough to tell whether the desktop has one.
 */
internal object SystemCursorRouting {
    private val sectionHeader = Regex("^\\s*MousePointerControllers:\\s*$")
    private val nextSection = Regex(
        "^\\s*(TouchPointerControllers|StylusPointerControllers|DrawingTabletControllers|DisplayTopologyGraph):\\s*$"
    )
    // "  0 :     PointerController:" (LogicalDisplayId::toString() is the bare number)
    private val entry = Regex("^\\s*(-?\\d+)\\s*:\\s*PointerController:")
    private val pointerDisplay = Regex("^\\s*Pointer Display ID:\\s*(-?\\d+)\\s*$")

    /**
     * Display ids that have a system mouse cursor, or null when the dump has
     * no PointerChoreographer section this parser understands.
     */
    fun mouseCursorDisplays(dump: String): Set<Int>? {
        val lines = dump.lineSequence().iterator()
        var found = false
        val displays = linkedSetOf<Int>()
        while (lines.hasNext()) {
            val line = lines.next()
            if (!found) {
                if (sectionHeader.matches(line)) found = true
                continue
            }
            if (nextSection.matches(line)) break
            entry.find(line)?.let { displays += it.groupValues[1].toInt() }
            pointerDisplay.find(line)?.let { displays += it.groupValues[1].toInt() }
        }
        if (!found) return null
        return displays.filterTo(linkedSetOf()) { it >= 0 }
    }

    sealed class Verdict {
        /** The desktop has a cursor. */
        object OnDesktop : Verdict()
        /** No cursor exists yet, or the dump could not be read. */
        object Unknown : Verdict()
        /** Android drew the cursor somewhere else. */
        data class Elsewhere(val displays: Set<Int>) : Verdict()
    }

    fun verdict(cursorDisplays: Set<Int>?, desktopDisplayId: Int): Verdict = when {
        cursorDisplays == null || cursorDisplays.isEmpty() -> Verdict.Unknown
        desktopDisplayId in cursorDisplays -> Verdict.OnDesktop
        else -> Verdict.Elsewhere(cursorDisplays)
    }
}
