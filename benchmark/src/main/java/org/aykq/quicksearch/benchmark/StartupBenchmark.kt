package org.aykq.quicksearch.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStart() = startup(StartupMode.COLD)

    @Test
    fun warmStart() = startup(StartupMode.WARM)

    private fun startup(startupMode: StartupMode) = benchmarkRule.measureRepeated(
        packageName = "org.aykq.quicksearch",
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = startupMode,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
    }
}
