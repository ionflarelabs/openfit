package com.ofit.protocol

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A treadmill that runs faster than it is told (issue #7). */
class SpeedCorrectionTest {

    private val mile = 1.609344

    private fun corrected(sent: Double, reported: Double?, display: Double): SpeedCorrection {
        val outcome = SpeedCorrection.from(sent, reported, display)
        assertTrue(outcome is SpeedCorrection.Outcome.Corrected) { "$outcome" }
        return (outcome as SpeedCorrection.Outcome.Corrected).correction
    }

    private fun refused(sent: Double, reported: Double?, display: Double) =
        assertTrue(SpeedCorrection.from(sent, reported, display) is SpeedCorrection.Outcome.Refused)

    @Test
    fun `a console that takes km per hour as mph is recognised, and 2,5 mph is then sent as 2,5`() {
        // Asked for 2.5 mph: 4.02 km/h goes out, the console shows 4.0 mph and reports 4.02 back.
        val c = corrected(sent = 4.02, reported = 4.02, display = 4.0 * mile)
        assertEquals(mile, c.command, 1e-9)
        assertEquals(mile, c.report, 1e-9)
        assertEquals(2.5, c.toSend(2.5 * mile), 1e-9)
        assertEquals(2.5 * mile, c.fromReport(2.5), 1e-9)
        assertEquals(listOf<Byte>(0x02, 0xFA.toByte(), 0x00), Ftms.setTargetSpeed(c.toSend(2.5 * mile)).toList())
    }

    @Test
    fun `the issue's own numbers, 2,5 asked and 4,5 run, are corrected as measured`() {
        val c = corrected(sent = 4.02, reported = 4.02, display = 4.5 * mile)
        assertEquals(4.5 * mile / 4.02, c.command, 1e-9)
        assertEquals(4.02 * 2.5 / 4.5, c.toSend(2.5 * mile), 1e-9)
    }

    @Test
    fun `a treadmill that reports its real speed keeps its report`() {
        val c = corrected(sent = 4.0, reported = 4.0 * mile, display = 4.0 * mile)
        assertEquals(mile, c.command, 1e-9)
        assertEquals(1.0, c.report, 1e-9)
    }

    @Test
    fun `a display that agrees needs no correction, and measuring again keeps one that works`() {
        assertTrue(corrected(4.02, 4.02, 2.5 * mile).isNone)
        assertEquals(mile, corrected(sent = 2.5, reported = 2.5, display = 2.5 * mile).command, 1e-9)
    }

    @Test
    fun `a correction can never make the belt faster, and nonsense is refused`() {
        refused(4.0, 4.0, 2.0) // slower than asked: would mean sending more
        refused(4.0, 4.0, 9.0) // more than twice
        refused(1.0, 1.0, 1.6) // too slow to measure
        refused(4.0, 5.2, 6.4) // still speeding up
        refused(4.0, 4.0, 0.0)
        refused(4.0, 4.0, Double.NaN)
    }

    @Test
    fun `a speed command says which speed it carries, and the slowest speed is scaled with it`() {
        assertEquals(4.02, Ftms.targetSpeedIn(Ftms.setTargetSpeed(4.02))!!, 1e-9)
        assertEquals(null, Ftms.targetSpeedIn(Ftms.setTargetInclination(4.0)))
        assertEquals(null, Ftms.targetSpeedIn(Ftms.start()))
        assertEquals(mile, SpeedCorrection(mile, mile).realMinimum(1.0), 1e-9)
    }

    @Test
    fun `the sink sends corrected numbers but checks the limits against the real speed`() = runBlocking {
        val sent = mutableListOf<ByteArray>()
        val limits = SafetyLimits(maxSpeedKph = 12.0, maxInclinePercent = 10.0)
        val sink = FtmsWorkoutSink(
            { payload -> sent += payload; Ftms.Response(payload[0].toInt(), Ftms.Response.Result.SUCCESS) },
            { limits }, { MachineReadiness.ARMED }, correction = { SpeedCorrection(mile, mile) },
        )
        assertTrue(sink.startWorkout(5.0 * mile, 1.0))
        assertEquals(Ftms.setTargetSpeed(5.0).toList(), sent[1].toList())
        val before = sent.size
        assertFalse(sink.applyStep(12.5, 0.0)) // over the ceiling, though 7.8 would go out
        assertEquals(before, sent.size)
    }

    @Test
    fun `an incline on its own sends no speed, and nothing at all once the console ended the run`() = runBlocking {
        val sent = mutableListOf<ByteArray>()
        val limits = SafetyLimits(maxSpeedKph = 12.0, maxInclinePercent = 10.0)
        val sink = FtmsWorkoutSink(
            { payload -> sent += payload; Ftms.Response(payload[0].toInt(), Ftms.Response.Result.SUCCESS) },
            { limits }, { MachineReadiness.ARMED },
        )
        assertFalse(sink.applyIncline(3.0)) // no run yet
        assertTrue(sent.isEmpty())
        assertTrue(sink.startWorkout(3.0, 0.0))
        sent.clear()
        assertTrue(sink.applyIncline(3.0))
        assertEquals(listOf(Ftms.setTargetInclination(3.0).toList()), sent.map { it.toList() })
        assertFalse(sink.applyIncline(10.5)) // above the ceiling
        sink.onMachineStatus(Ftms.MachineStatus(Ftms.MachineEvent.STOPPED_BY_USER))
        assertFalse(sink.applyIncline(1.0))
        assertEquals(1, sent.size)
    }
}
