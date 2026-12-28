package com.ofit.protocol

import kotlin.math.abs

/**
 * Puts right an FTMS treadmill that misreads the speeds it is sent (issue #7: asked for 2.5 mph, it
 * went 4.5). FTMS speeds are always in km/h, but some consoles set to miles take the number as mph,
 * so the belt runs 1.6 times too fast. OpenFit cannot see that by itself, because such a console
 * reports the same wrong number back, so the runner says once what the treadmill's own display shows.
 *
 * [command] is real speed ÷ the speed sent, and is never below 1: a correction can only make OpenFit
 * send a lower number than before, so a mistyped one can never make the belt faster than it was.
 * [report] is real speed ÷ the speed the treadmill reports, which some report rightly all the same.
 */
data class SpeedCorrection(val command: Double, val report: Double) {

    /** The number to send so the belt really runs at [realKph]. */
    fun toSend(realKph: Double): Double = realKph / command

    /** The belt's real speed when the treadmill reports [reportedKph]. */
    fun fromReport(reportedKph: Double): Double = reportedKph * report

    /**
     * The slowest real speed the treadmill takes when it says its slowest is [reportedMinKph]. Its
     * highest is not raised the same way: a limit that turns out too low is safe, one too high is not.
     */
    fun realMinimum(reportedMinKph: Double): Double = reportedMinKph * command

    val isNone: Boolean get() = this == NONE

    companion object {
        val NONE = SpeedCorrection(1.0, 1.0)

        private const val MILE = 1.609344
        private const val MAX = 2.0

        /** Near enough to km/h read as mph to be exactly that; displays show one decimal. */
        private const val MILE_TOLERANCE = 0.06

        /** Slower than this, one decimal on a display is too coarse to work a correction out from. */
        const val MIN_SENT_KPH = 1.5

        /**
         * Work the correction out from one moment on a steady belt: the number OpenFit last [sentKph],
         * the treadmill's own report [reportedKph] (null if it reports none), and the speed on its
         * display, [displayKph]. All three in km/h.
         */
        fun from(sentKph: Double, reportedKph: Double?, displayKph: Double): Outcome {
            if (!displayKph.isFinite() || displayKph <= 0.0) return Outcome.Refused("Enter the speed the treadmill's own display shows.")
            if (sentKph < MIN_SENT_KPH) return Outcome.Refused("Set a slightly faster speed first, so the difference can be measured.")
            val raw = displayKph / sentKph
            // 0.05 mph is what a display's one decimal can hide.
            if (abs(displayKph - sentKph) <= 0.05 * MILE + 1e-9) return Outcome.Corrected(NONE)
            if (raw < 1.0) return Outcome.Refused("The belt is slower than OpenFit asked for. OpenFit only corrects a belt that runs too fast.")
            if (raw > MAX) return Outcome.Refused("That is more than twice the speed OpenFit asked for. Check the number, and wait until the belt is steady.")
            val command = snap(raw)
            if (reportedKph == null || reportedKph <= 0.0) return Outcome.Corrected(SpeedCorrection(command, command))
            val report = displayKph / reportedKph
            return when {
                abs(reportedKph - sentKph) <= 0.1 * sentKph -> Outcome.Corrected(SpeedCorrection(command, command))
                abs(report - 1.0) <= 0.1 -> Outcome.Corrected(SpeedCorrection(command, 1.0))
                else -> Outcome.Refused("The belt is still changing speed. Wait until it is steady, then try again.")
            }
        }

        private fun snap(raw: Double) = if (abs(raw / MILE - 1.0) <= MILE_TOLERANCE) MILE else raw
    }

    sealed interface Outcome {
        data class Corrected(val correction: SpeedCorrection) : Outcome
        data class Refused(val reason: String) : Outcome
    }
}
