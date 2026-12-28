package com.ofit.protocol

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "Automatic speed" off (issue #7): the program sets the incline, the runner sets every speed. */
class ManualSpeedTest {

    private val limits = SafetyLimits(maxSpeedKph = 16.0, maxInclinePercent = 10.0, machineMinSpeedKph = 0.8)
    private val sink = RecordingSink()
    private var auto = false
    private val program = WorkoutProgram(
        "Hills",
        listOf(WorkoutStep(6.0, 1.0, 60), WorkoutStep(9.0, 4.0, 60), WorkoutStep(12.0, 0.0, 60)),
    )

    private fun engine() = WorkoutEngine({ limits }, sink, coolDownFor = { CoolDown.build(it.speedKph, limits) }, autoSpeed = { auto })
    private fun WorkoutEngine.now() = snapshot.value

    /** Report a steady belt for [seconds], a reading every 200 ms, as the app does. */
    private fun WorkoutEngine.belt(kph: Double, seconds: Int, from: Long = 0) =
        (0..seconds * 5L).forEach { followBelt(kph, from + it * 200) }

    @Test
    fun `it starts at a slow walk, and steps and jumps send only the incline`() = runBlocking {
        val e = engine()
        e.start(program)
        e.overrideSpeed(5.0)
        e.tick(60_000)
        e.seekTo(125_000)
        assertEquals(
            listOf(SinkCall.Start(1.609344, 1.0), SinkCall.Apply(5.0, 1.0), SinkCall.Incline(4.0), SinkCall.Incline(0.0)),
            sink.calls,
        )
        assertEquals(5.0, e.now().speedKph)
        assertEquals(0.0, e.now().inclinePercent)
        assertTrue(e.now().speedOverride)
    }

    @Test
    fun `a program slower than the slow walk starts at its own speed`() = runBlocking {
        val e = engine()
        e.start(WorkoutProgram("Stroll", listOf(WorkoutStep(1.0, 0.0, 60))))
        assertEquals(SinkCall.Start(1.0, 0.0), sink.calls.first())
    }

    @Test
    fun `resume goes back to the runner's own speed`() = runBlocking {
        val e = engine()
        e.start(program)
        e.overrideSpeed(5.0)
        e.pause()
        e.resume()
        assertEquals(SinkCall.Apply(5.0, 1.0), sink.calls.last())
        assertEquals(5.0, e.now().speedKph)
        assertTrue(e.now().speedOverride)
    }

    @Test
    fun `a speed set on the treadmill is followed once steady, and nothing is sent for it`() = runBlocking {
        val e = engine()
        e.start(program)
        val sent = sink.calls.size
        // Speeding up: a different reading each second is not followed yet.
        listOf(2.0, 2.8, 3.6).forEachIndexed { i, kph -> e.belt(kph, 1, i * 1_000L) }
        assertEquals(1.609344, e.now().speedKph)
        e.belt(4.0, 5, 10_000)
        assertEquals(4.0, e.now().speedKph)
        // A stopped belt is not a speed the runner chose.
        e.belt(0.0, 10, 30_000)
        assertEquals(4.0, e.now().speedKph)
        assertEquals(sent, sink.calls.size)
    }

    @Test
    fun `with automatic speed on, the belt's readings change nothing`() = runBlocking {
        auto = true
        val e = engine()
        e.start(program)
        e.belt(4.0, 10)
        assertEquals(6.0, e.now().speedKph)
        assertFalse(e.now().speedOverride)
    }

    @Test
    fun `the cool-down levels the deck and leaves the speed, and its end stops the belt`() = runBlocking {
        val e = engine()
        e.start(program)
        e.overrideSpeed(8.0)
        e.end()
        assertTrue(e.now().isCoolingDown)
        assertEquals(SinkCall.Incline(0.0), sink.calls.last())
        assertEquals(8.0, e.now().speedKph)
        e.tick(CoolDown.MINUTES * 60_000L)
        assertEquals(SinkCall.Stop, sink.calls.last())
        assertFalse(sink.calls.filterIsInstance<SinkCall.Apply>().any { it.speedKph != 8.0 })
    }

    @Test
    fun `switching it off mid-run keeps the speed, and back on rejoins the program`() = runBlocking {
        auto = true
        val e = engine()
        e.start(program)
        auto = false
        e.keepCurrentSpeed()
        e.tick(60_000)
        assertEquals(6.0, e.now().speedKph)
        assertEquals(SinkCall.Incline(4.0), sink.calls.last())
        assertFalse(e.resetSpeedToProgram())
        auto = true
        assertTrue(e.resetSpeedToProgram())
        assertEquals(SinkCall.Apply(9.0, 4.0), sink.calls.last())
        assertFalse(e.now().speedOverride)
    }

    @Test
    fun `an incline set by hand is kept, and going back to the program sends only the incline`() = runBlocking {
        val e = engine()
        e.start(program)
        e.overrideIncline(3.0)
        assertEquals(SinkCall.Incline(3.0), sink.calls.last())
        assertTrue(e.resetToProgram())
        assertEquals(SinkCall.Incline(1.0), sink.calls.last())
        assertFalse(e.now().inclineOverride)
        assertTrue(e.now().speedOverride)
    }
}
