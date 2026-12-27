/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */
package org.mozilla.fenix.splashscreen

import androidx.core.splashscreen.SplashScreen
import kotlin.test.assertIs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SplashScreenManagerTest {

    @Test
    fun `GIVEN splash screen already shown WHEN showSplashScreen is called THEN do not present splash screen`() =
        runTest {
            var result: SplashScreenManagerResult? = null
            val splashScreenManager =
                buildSplashScreen(
                    isFirstSplashScreenShown = true,
                    onSplashScreenFinished = { result = it },
                )

            assertNull(result)
            splashScreenManager.showSplashScreen()

            assertEquals(SplashScreenManagerResult.DidNotPresentSplashScreen, result)
        }

    @Test
    fun `GIVEN splash screen not yet shown WHEN showSplashScreen is called THEN present the splash screen`() = runTest {
        var splashScreenShown = false
        val splashScreenManager = buildSplashScreen(showSplashScreen = { _ -> splashScreenShown = true })

        splashScreenManager.showSplashScreen()

        assertTrue(splashScreenShown)
    }

    @Test
    fun `GIVEN splash screen not yet shown WHEN showSplashScreen is called THEN present splash screen and update storage`() =
        runTest {
            var splashScreenShown = false
            val storage =
                object : SplashScreenStorage {
                    override var isFirstSplashScreenShown = false
                }
            val splashScreenManager =
                buildSplashScreen(
                    storage = storage,
                    showSplashScreen = { _ -> splashScreenShown = true },
                )

            assertFalse(splashScreenShown)
            assertFalse(storage.isFirstSplashScreenShown)

            splashScreenManager.showSplashScreen()

            assertTrue(splashScreenShown)
            assertTrue(storage.isFirstSplashScreenShown)
        }

    @Test
    fun `GIVEN operation finishes before timeout WHEN showSplashScreen is called THEN return OperationFinished and dispose operation`() =
        runTest {
            val operationTime = 100L
            val splashScreenTimeout = 200L
            val operation = MockedSplashScreenOperation(operationTime)
            var result: SplashScreenManagerResult? = null
            val splashScreenManager =
                buildSplashScreen(
                    splashScreenOperation = operation,
                    splashScreenTimeout = splashScreenTimeout,
                    onSplashScreenFinished = { result = it },
                )

            splashScreenManager.showSplashScreen()

            assertNull(result)
            testScheduler.advanceUntilIdle()
            assertTrue(operation.disposed)
            assertIs<SplashScreenManagerResult.OperationFinished>(result)
        }

    @Test
    fun `WHEN operation completes THEN operation is disposed`() = runTest {
        val operationTime = 100L
        val splashScreenTimeout = 200L
        val operation = MockedSplashScreenOperation(operationTime)
        var result: SplashScreenManagerResult? = null
        val splashScreenManager =
            buildSplashScreen(
                splashScreenOperation = operation,
                splashScreenTimeout = splashScreenTimeout,
                onSplashScreenFinished = { result = it },
            )

        splashScreenManager.showSplashScreen()

        assertNull(result)
        testScheduler.advanceUntilIdle()
        assertIs<SplashScreenManagerResult.OperationFinished>(result)
        assertTrue(operation.disposed)
    }

    @Test
    fun `completion cancels the losing timeout instead of retaining a child job`() = runTest {
        val owner = Job(coroutineContext[Job])
        val scope = CoroutineScope(coroutineContext + owner)
        val operation = MockedSplashScreenOperation(100L)
        val results = mutableListOf<SplashScreenManagerResult>()
        val manager = buildSplashScreen(
            splashScreenOperation = operation,
            splashScreenTimeout = 2000L,
            onSplashScreenFinished = { results += it },
            scope = scope,
        )

        try {
            manager.showSplashScreen()
            testScheduler.advanceTimeBy(100L)
            testScheduler.runCurrent()

            assertEquals(listOf(SplashScreenManagerResult.OperationFinished("mock", false)), results)
            assertTrue(operation.disposed)
            assertFalse(manager.shouldKeepOnScreen())
            assertTrue(owner.children.none())
        } finally {
            owner.cancel()
            testScheduler.runCurrent()
        }
    }

    @Test
    fun `first launch timeout cancels the actual fetch observer and ends its child job`() = runTest {
        val owner = Job(coroutineContext[Job])
        val scope = CoroutineScope(coroutineContext + owner)
        val nimbus = SplashScreenOperationTest.TestNimbusApi(this)
        val operation = FetchExperimentsOperation(
            storage = object : ExperimentsOperationStorage {
                override val nimbusExperimentsFetched = false
            },
            nimbus = nimbus,
        )
        val results = mutableListOf<SplashScreenManagerResult>()
        val manager = buildSplashScreen(
            splashScreenOperation = operation,
            splashScreenTimeout = 200L,
            onSplashScreenFinished = { results += it },
            scope = scope,
        )

        try {
            manager.showSplashScreen()
            testScheduler.runCurrent()
            assertTrue(nimbus.observers.contains(operation.fetchNimbusObserver))

            testScheduler.advanceTimeBy(200L)
            testScheduler.runCurrent()

            assertEquals(listOf(SplashScreenManagerResult.TimeoutExceeded("fetch", false)), results)
            assertTrue(nimbus.observers.isEmpty())
            assertNull(operation.fetchNimbusObserver)
            assertFalse(manager.shouldKeepOnScreen())
            assertTrue(owner.children.none())
        } finally {
            owner.cancel()
            testScheduler.runCurrent()
        }
    }

    @Test
    fun `apply timeout preserves fetched status while cancelling only the splash observer`() = runTest {
        val owner = Job(coroutineContext[Job])
        val scope = CoroutineScope(coroutineContext + owner)
        val nimbus = SplashScreenOperationTest.TestNimbusApi(this, applyDelay = 1000L)
        val operation = ApplyExperimentsOperation(
            storage = object : ExperimentsOperationStorage {
                override val nimbusExperimentsFetched = true
            },
            nimbus = nimbus,
        )
        val results = mutableListOf<SplashScreenManagerResult>()
        val manager = buildSplashScreen(
            splashScreenOperation = operation,
            splashScreenTimeout = 200L,
            onSplashScreenFinished = { results += it },
            scope = scope,
        )

        try {
            manager.showSplashScreen()
            testScheduler.runCurrent()
            assertTrue(nimbus.observers.contains(operation.applyNimbusObserver))

            testScheduler.advanceTimeBy(200L)
            testScheduler.runCurrent()

            assertEquals(listOf(SplashScreenManagerResult.TimeoutExceeded("apply", true)), results)
            assertTrue(nimbus.observers.isEmpty())
            assertNull(operation.applyNimbusObserver)
            assertFalse(manager.shouldKeepOnScreen())
            assertTrue(owner.children.none())
        } finally {
            owner.cancel()
            testScheduler.runCurrent()
        }
    }

    @Test
    fun `destroying the Activity scope disposes a pending operation without invoking its UI callback`() = runTest {
        val owner = Job(coroutineContext[Job])
        val scope = CoroutineScope(coroutineContext + owner)
        val operation = object : SplashScreenOperation {
            override val type = "pending"
            override val dataFetched = false
            var started = false
            var disposed = false
            var cancelled = false

            override suspend fun run() {
                started = true
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            }

            override fun dispose() {
                disposed = true
            }
        }
        val results = mutableListOf<SplashScreenManagerResult>()
        val manager = buildSplashScreen(
            splashScreenOperation = operation,
            onSplashScreenFinished = { results += it },
            scope = scope,
        )

        try {
            manager.showSplashScreen()
            testScheduler.runCurrent()
            assertTrue(operation.started)
            owner.cancel()
            testScheduler.runCurrent()

            assertTrue(operation.cancelled)
            assertTrue(operation.disposed)
            assertTrue(results.isEmpty())
            assertTrue(owner.children.none())
        } finally {
            owner.cancel()
            testScheduler.runCurrent()
        }
    }

    internal class MockedSplashScreenOperation(val operationTimeMillis: Long) : SplashScreenOperation {
        var disposed: Boolean = false
        override val type: String
            get() = "mock"

        override val dataFetched: Boolean
            get() = false

        override suspend fun run() = delay(operationTimeMillis)

        override fun dispose() {
            disposed = true
        }
    }

    private fun TestScope.buildSplashScreen(
        splashScreenOperation: SplashScreenOperation = MockedSplashScreenOperation(100),
        splashScreenTimeout: Long = 200,
        isFirstSplashScreenShown: Boolean = false,
        showSplashScreen: (SplashScreen.KeepOnScreenCondition) -> Unit = { _ -> },
        onSplashScreenFinished: (SplashScreenManagerResult) -> Unit = { _ -> },
        storage: SplashScreenStorage =
            object : SplashScreenStorage {
                override var isFirstSplashScreenShown = isFirstSplashScreenShown
            },
        scope: CoroutineScope = this,
    ): SplashScreenManager {
        return SplashScreenManager(
            splashScreenOperation = splashScreenOperation,
            splashScreenTimeout = splashScreenTimeout,
            storage = storage,
            scope = scope,
            coroutineContext = this.coroutineContext,
            showSplashScreen = showSplashScreen,
            onSplashScreenFinished = onSplashScreenFinished,
        )
    }
}
