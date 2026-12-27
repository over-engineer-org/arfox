/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.benchmark.utils.measureRepeatedDefault
import org.mozilla.fenix.benchmark.utils.startupOnlyJourney

/**
 * Measures ARFOX's settled launch experience with system startup metrics and Perfetto traces.
 * Run the same benchmark build configuration on the same dedicated physical device before
 * and after the redesign. Does not clear any app data nor change production startup.
 */
@RunWith(AndroidJUnit4::class)
class ArfoxStartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldLaunch() = measureLaunch(StartupMode.COLD)

    @Test
    fun warmLaunch() = measureLaunch(StartupMode.WARM)

    @Test
    fun hotLaunch() = measureLaunch(StartupMode.HOT)

    private fun measureLaunch(mode: StartupMode) =
        benchmarkRule.measureRepeatedDefault(
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(
                baselineProfileMode = BaselineProfileMode.Require,
            ),
            startupMode = mode,
            iterations = 10,
            setupBlock = { pressHome() },
        ) {
            startupOnlyJourney()
        }
}
