/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.state.content.DownloadState
import mozilla.components.lib.state.Action
import mozilla.components.lib.state.State
import mozilla.components.lib.state.Store
import mozilla.components.support.base.log.logger.Logger
import org.junit.Test
import org.mozilla.fenix.components.appstate.AppAction

class LogMiddlewareTest {

    data object SState : State

    data class AAction(val arg: String = "") : Action

    @Test
    fun `WHEN including detailed data THEN middleware logs actions and their properties that are dispatched to store`() =
        runTest {
            val logger = mockk<Logger>(relaxed = true)
            val store =
                Store<SState, AAction>(
                    initialState = SState,
                    reducer = { state, _ -> state },
                    middleware = listOf(LogMiddleware(logger = logger, shouldIncludeDetailedData = { true })),
                )

            val actionMessages = listOf("one!", "two!", "buckle my shoe!")
            actionMessages.forEach { message ->
                val action = AAction(message)
                store.dispatch(action)
                verify { logger.info(action.toString()) }
            }
        }

    @Test
    fun `WHEN excluding detailed data THEN middleware only logs actions that are dispatched to store`() = runTest {
        val logger = mockk<Logger>(relaxed = true)
        val store =
            Store<SState, AAction>(
                initialState = SState,
                reducer = { state, _ -> state },
                middleware = listOf(LogMiddleware(logger = logger, shouldIncludeDetailedData = { false })),
            )

        val actionMessages = listOf("one!", "two!", "buckle my shoe!")
        actionMessages.forEach { message ->
            store.dispatch(AAction(message))
        }

        verify(exactly = 3) { logger.info(AAction::class.java.name) }
    }

    @Test
    fun `default browser store logger excludes URL and header payloads`() = runTest {
        val logger = mockk<Logger>(relaxed = true)
        val store =
            Store<SState, BrowserAction>(
                initialState = SState,
                reducer = { state, _ -> state },
                middleware = listOf(LogMiddleware(tag = "BrowserStore", logger = logger)),
            )
        val actions: List<BrowserAction> =
            listOf(
                ContentAction.UpdateUrlAction("private-fixture", "https://fixture.example.invalid/private"),
                EngineAction.LoadUrlAction(
                    tabId = "private-fixture",
                    url = "https://fixture.example.invalid/private",
                    additionalHeaders = mapOf("Authorization" to "synthetic-header-value"),
                ),
            )

        actions.forEach { action ->
            store.dispatch(action)
            verify(exactly = 1) { logger.info(action::class.java.name) }
            verify(exactly = 0) { logger.info(action.toString()) }
        }
    }

    @Test
    fun `default app store logger excludes private download payloads`() = runTest {
        val logger = mockk<Logger>(relaxed = true)
        val store =
            Store<SState, AppAction>(
                initialState = SState,
                reducer = { state, _ -> state },
                middleware = listOf(LogMiddleware(tag = "AppStore", logger = logger)),
            )
        val action =
            AppAction.DownloadAction.DownloadCompleted(
                DownloadState(
                    url = "https://fixture.example.invalid/download",
                    fileName = "synthetic-private-download.pdf",
                    directoryPath = "/fixture-not-used",
                    referrerUrl = "https://fixture.example.invalid/private",
                    private = true,
                ),
            )

        store.dispatch(action)

        verify(exactly = 1) { logger.info(action::class.java.name) }
        verify(exactly = 0) { logger.info(action.toString()) }
    }
}
