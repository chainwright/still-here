package live.automateai.stillhere.core

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rooms are the emulator's own, as its plane tracking reported them on 23 December 2026. */
class FindingTest {
    private fun room(name: String): List<Plane> =
        javaClass.getResource("/$name.txt")!!.readText().lines().filter { it.isNotBlank() }.mapNotNull { l ->
            val (what, corners) = l.split(" ")
            Plane.What.entries.find { it.name == what }?.let { w -> Plane(w, corners.split(";").map { c -> c.split(",").map { it.toFloat() }.let { (x, y, z) -> Spot(x, y, z) } }) }
        }

    private fun turned(planes: List<Plane>, deg: Int): List<Plane> = planes.map { p ->
        val a = Math.toRadians(deg.toDouble()); val c = Math.cos(a).toFloat(); val s = Math.sin(a).toFloat()
        Plane(p.what, p.corners.map { Spot(it.x * c + it.z * s, it.y, -it.x * s + it.z * c) })
    }

    @Test fun `the bedroom comes out as it was laid out by hand`() {
        val l = Finding.layout(room("bedroom"))!!
        assertEquals(-46f, Finding.degrees(l.window), 1f)
        assertEquals(4.2f, hypot(l.window.x, l.window.z), 0.05f)
        assertTrue(hypot(l.bed!!.x, l.bed!!.z + 2.9f) < 0.2f)
        assertEquals(90f, l.cloth.yaw, 0.5f)
        // By hand the light stood at -5.5, -3.06 and was 3.12 wide: seen from the person, the same cloth.
        assertEquals(3.12f / 5.5f, l.cloth.wide / abs(l.cloth.at.x), 0.01f)
        assertEquals(-3.06f / 5.5f, l.cloth.at.z / abs(l.cloth.at.x), 0.01f)
        assertTrue(l.shelf.x > 0)
    }

    @Test fun `the living room has a curtain and no bed`() {
        val l = Finding.layout(room("livingroom"))!!
        assertNull(l.bed)
        assertEquals(-4.54f, l.cloth.at.x, 0.01f)
        assertTrue("the light stays on the cloth", l.cloth.at.z - l.cloth.wide / 2 > -4.4f && l.cloth.at.z + l.cloth.wide / 2 < 1.2f)
        assertEquals("Look left,\nby the window.", Finding.look(l.window))
    }

    @Test fun `whichever way the person faces, the light looks at them and the paper is beside it`() {
        for (name in listOf("bedroom", "livingroom")) for (deg in 0 until 360 step 15) {
            val l = Finding.layout(turned(room(name), deg))!!
            val a = Math.toRadians(l.cloth.yaw.toDouble())
            assertTrue("$name $deg faces", Math.sin(a) * l.cloth.at.x + Math.cos(a) * l.cloth.at.z < 0)
            val gap = abs(Finding.degrees(l.window) - Finding.degrees(l.cloth.at)).let { minOf(it, 360 - it) }
            assertTrue("$name $deg beside: $gap", gap in 10f..60f)
            assertTrue("$name $deg shelf on the other side", l.shelf.x * l.window.x <= 0)
            assertTrue("$name $deg inside the dark", hypot(l.cloth.at.x, l.cloth.at.z) <= 5.61f && hypot(l.window.x, l.window.z) <= 4.21f)
        }
    }

    @Test fun `a window without a curtain will do, a room without either keeps its places`() {
        val bare = room("bedroom").filter { it.what == Plane.What.WINDOW }
        assertNotNull(Finding.layout(bare))
        assertEquals("Look right,\nby the window.", Finding.look(Finding.layout(bare)!!.window))
        assertNull(Finding.layout(room("bedroom").filter { it.what == Plane.What.BED }))
        assertNull(Finding.layout(emptyList()))
    }
}
