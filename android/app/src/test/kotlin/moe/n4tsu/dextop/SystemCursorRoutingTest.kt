package moe.n4tsu.dextop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemCursorRoutingTest {
    // Shape of PointerChoreographer::dump() on Android 16.
    private fun dump(mouse: String) = """
Input Reader State (Nums of device: 4):
  Device 7: Dextop Touchpad
    AssociatedDisplayUniqueIdByDescriptor: overlay:1

PointerChoreographer:
  Show Touches Enabled: false
  Stylus PointerIcon Enabled: true
  Accessibility Pointer Motion Filter Enabled: false
  MousePointerControllers:
$mouse  TouchPointerControllers:
  StylusPointerControllers:
  DrawingTabletControllers:
  12 :     PointerController:
      Pointer Display ID: 12
  DisplayTopologyGraph:
    PrimaryDisplayId: 0
""".trimIndent()

    private fun controller(displayId: Int) = """
  $displayId :     PointerController:
      Presentation: POINTER
      Pointer Display ID: $displayId
      Viewports:
      Cursor Controller:
        Position: 100.0, 200.0

""".trimStart('\n')

    @Test fun cursorOnPhoneScreenIsReportedElsewhere() {
        val displays = SystemCursorRouting.mouseCursorDisplays(dump(controller(0)))
        assertEquals(setOf(0), displays)
        assertEquals(
            SystemCursorRouting.Verdict.Elsewhere(setOf(0)),
            SystemCursorRouting.verdict(displays, desktopDisplayId = 4)
        )
    }

    @Test fun cursorOnDesktopIsAccepted() {
        val displays = SystemCursorRouting.mouseCursorDisplays(dump(controller(0) + controller(4)))
        assertEquals(setOf(0, 4), displays)
        assertEquals(SystemCursorRouting.Verdict.OnDesktop, SystemCursorRouting.verdict(displays, 4))
    }

    @Test fun drawingTabletControllersAreNotMouseCursors() {
        // Display 12 appears only under DrawingTabletControllers.
        assertEquals(emptySet<Int>(), SystemCursorRouting.mouseCursorDisplays(dump("")))
        assertEquals(SystemCursorRouting.Verdict.Unknown, SystemCursorRouting.verdict(emptySet(), 4))
    }

    @Test fun unreadableDumpIsUnknown() {
        assertNull(SystemCursorRouting.mouseCursorDisplays("Can't find service: input"))
        assertEquals(SystemCursorRouting.Verdict.Unknown, SystemCursorRouting.verdict(null, 4))
    }
}
