package com.velocity.launcher

import com.velocity.launcher.data.WidgetPerfRecord
import com.velocity.launcher.data.WidgetPerfRecordCodec
import com.velocity.launcher.ui.widget.WidgetPerfVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hog rule is a threshold on three measured numbers, so its edges are worth pinning: a widget
 * must be condemned only when it keeps waking the window on its own *and* keeps missing the budget.
 */
class WidgetPerfVerdictTest {

    private val refreshPeriodMs = REFRESH_PERIOD_MS

    @Test
    fun sustainedOverBudgetRedrawIsAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = WidgetPerfVerdict.MIN_SAMPLES,
            redrawRateHz = WidgetPerfVerdict.MIN_REDRAW_RATE_HZ,
            overBudgetRatio = WidgetPerfVerdict.MIN_OVER_BUDGET_RATIO,
            refreshPeriodMs = refreshPeriodMs
        )
        assertTrue(verdict.isHog)
        assertEquals(WidgetPerfVerdict.MIN_REDRAW_RATE_HZ, verdict.redrawRateHz, RATE_TOLERANCE)
        assertEquals(WidgetPerfVerdict.MIN_OVER_BUDGET_RATIO, verdict.overBudgetRatio, RATE_TOLERANCE)
    }

    @Test
    fun redrawRateBelowThresholdIsNotAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = SAMPLE_COUNT,
            redrawRateHz = WidgetPerfVerdict.MIN_REDRAW_RATE_HZ - RATE_STEP,
            overBudgetRatio = OVER_BUDGET_RATIO,
            refreshPeriodMs = refreshPeriodMs
        )
        assertFalse(verdict.isHog)
    }

    @Test
    fun redrawRateAboveThresholdIsAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = SAMPLE_COUNT,
            redrawRateHz = WidgetPerfVerdict.MIN_REDRAW_RATE_HZ + RATE_STEP,
            overBudgetRatio = OVER_BUDGET_RATIO,
            refreshPeriodMs = refreshPeriodMs
        )
        assertTrue(verdict.isHog)
    }

    @Test
    fun overBudgetRatioBelowThresholdIsNotAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = SAMPLE_COUNT,
            redrawRateHz = REDRAW_RATE_HZ,
            overBudgetRatio = WidgetPerfVerdict.MIN_OVER_BUDGET_RATIO - RATE_STEP,
            refreshPeriodMs = refreshPeriodMs
        )
        assertFalse(verdict.isHog)
    }

    @Test
    fun overBudgetRatioAboveThresholdIsAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = SAMPLE_COUNT,
            redrawRateHz = REDRAW_RATE_HZ,
            overBudgetRatio = WidgetPerfVerdict.MIN_OVER_BUDGET_RATIO + RATE_STEP,
            refreshPeriodMs = refreshPeriodMs
        )
        assertTrue(verdict.isHog)
    }

    @Test
    fun tooFewSamplesIsNeverAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = WidgetPerfVerdict.MIN_SAMPLES - 1,
            redrawRateHz = REDRAW_RATE_HZ,
            overBudgetRatio = OVER_BUDGET_RATIO,
            refreshPeriodMs = refreshPeriodMs
        )
        assertFalse(verdict.isHog)
        assertEquals(WidgetPerfVerdict.MIN_SAMPLES - 1, verdict.sampleCount)
    }

    @Test
    fun noSamplesIsNotAHog() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = 0,
            redrawRateHz = 0f,
            overBudgetRatio = 0f,
            refreshPeriodMs = refreshPeriodMs
        )
        assertFalse(verdict.isHog)
    }

    @Test
    fun metricsAreCarriedIntoTheVerdict() {
        val verdict = WidgetPerfVerdict.evaluate(
            sampleCount = SAMPLE_COUNT,
            redrawRateHz = REDRAW_RATE_HZ,
            overBudgetRatio = OVER_BUDGET_RATIO,
            refreshPeriodMs = refreshPeriodMs,
            avgCostMs = AVG_COST_MS,
            appWidgetId = APP_WIDGET_ID,
            providerPackage = PROVIDER_PACKAGE,
            probedAtMs = PROBED_AT_MS
        )
        assertEquals(APP_WIDGET_ID, verdict.appWidgetId)
        assertEquals(PROVIDER_PACKAGE, verdict.providerPackage)
        assertEquals(AVG_COST_MS, verdict.avgCostMs, RATE_TOLERANCE)
        assertEquals(SAMPLE_COUNT, verdict.sampleCount)
        assertEquals(refreshPeriodMs, verdict.refreshPeriodMs, RATE_TOLERANCE)
        assertEquals(PROBED_AT_MS, verdict.probedAtMs)
    }

    private companion object {
        const val SAMPLE_COUNT = WidgetPerfVerdict.MIN_SAMPLES
        const val REDRAW_RATE_HZ = 1.4f
        const val OVER_BUDGET_RATIO = 0.8f
        const val AVG_COST_MS = 28f
        const val REFRESH_PERIOD_MS = 16.667f
        const val RATE_STEP = 0.05f
        const val RATE_TOLERANCE = 0.0001f
        const val APP_WIDGET_ID = 39
        const val PROVIDER_PACKAGE = "com.reworewo.prayertimes"
        const val PROBED_AT_MS = 1_700_000_000_000L
    }
}

/**
 * A stored verdict is only meaningful if it was produced by the measurement that is in use now, so
 * the codec's whole job is round-tripping the current layout and refusing everything else.
 */
class WidgetPerfRecordCodecTest {

    @Test
    fun encodedRecordSurvivesARoundTrip() {
        val decoded = WidgetPerfRecordCodec.decode(APP_WIDGET_ID, WidgetPerfRecordCodec.encode(record()))
        assertEquals(record(), decoded)
    }

    @Test
    fun unversionedRecordIsTreatedAsAbsent() {
        // The layout that shipped before the cost was measured inside the host view. It reads the
        // verdict as affordable and would otherwise be trusted forever.
        val legacy = "0|$REDRAW_RATE_HZ|0.075|0.0|$SAMPLE_COUNT|$REFRESH_PERIOD_MS|$PROBED_AT_MS|$PROVIDER_PACKAGE"
        assertNull(WidgetPerfRecordCodec.decode(APP_WIDGET_ID, legacy))
    }

    @Test
    fun recordFromAnotherSchemaVersionIsTreatedAsAbsent() {
        val future = WidgetPerfRecordCodec.encode(record()).replaceFirst(
            WidgetPerfRecordCodec.SCHEMA_VERSION.toString(),
            (WidgetPerfRecordCodec.SCHEMA_VERSION + 1).toString()
        )
        assertNull(WidgetPerfRecordCodec.decode(APP_WIDGET_ID, future))
    }

    @Test
    fun truncatedRecordIsTreatedAsAbsent() {
        val encoded = WidgetPerfRecordCodec.encode(record())
        assertNull(WidgetPerfRecordCodec.decode(APP_WIDGET_ID, encoded.substringBeforeLast('|')))
    }

    @Test
    fun unreadableFieldsFallBackToZeroRatherThanThrowing() {
        val encoded = WidgetPerfRecordCodec.encode(record())
            .replace(REDRAW_RATE_HZ.toString(), "nonsense")
            .replace(AVG_COST_MS.toString(), "nonsense")
        val decoded = WidgetPerfRecordCodec.decode(APP_WIDGET_ID, encoded)
        assertEquals(0f, decoded?.redrawRateHz ?: -1f, RATE_TOLERANCE)
        assertEquals(0f, decoded?.avgCostMs ?: -1f, RATE_TOLERANCE)
        assertTrue(decoded?.isHog == true)
    }

    private fun record() = WidgetPerfRecord(
        appWidgetId = APP_WIDGET_ID,
        providerPackage = PROVIDER_PACKAGE,
        isHog = true,
        redrawRateHz = REDRAW_RATE_HZ,
        avgCostMs = AVG_COST_MS,
        overBudgetRatio = OVER_BUDGET_RATIO,
        sampleCount = SAMPLE_COUNT,
        refreshPeriodMs = REFRESH_PERIOD_MS,
        probedAtMs = PROBED_AT_MS
    )

    private companion object {
        const val SAMPLE_COUNT = WidgetPerfVerdict.MIN_SAMPLES
        const val REDRAW_RATE_HZ = 1.4f
        const val OVER_BUDGET_RATIO = 0.8f
        const val AVG_COST_MS = 28f
        const val REFRESH_PERIOD_MS = 16.667f
        const val RATE_TOLERANCE = 0.0001f
        const val APP_WIDGET_ID = 39
        const val PROVIDER_PACKAGE = "com.reworewo.prayertimes"
        const val PROBED_AT_MS = 1_700_000_000_000L
    }
}