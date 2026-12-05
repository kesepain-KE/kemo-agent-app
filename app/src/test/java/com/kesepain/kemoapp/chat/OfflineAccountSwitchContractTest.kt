package com.kesepain.kemoapp.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Source-level contracts for the account hand-off path.
 *
 * The running bridge task belongs to its original account.  Switching accounts
 * must therefore detach the local subscription instead of cancelling the
 * remote run or waiting for the old bridge to become reachable again.  These
 * tests deliberately avoid constructing Android's MainViewModel; they keep
 * the safety invariants executable in the JVM unit-test task.
 */
class OfflineAccountSwitchContractTest {
    private fun projectFile(path: String): File {
        var directory = File(System.getProperty("user.dir") ?: ".")
        repeat(8) {
            val candidate = File(directory, path)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return@repeat
        }
        error("project file not found: $path")
    }

    private fun mainViewModelSource(): String = projectFile(
        "app/src/main/java/com/kesepain/kemoapp/MainViewModel.kt",
    ).readText()

    private fun repositorySource(): String = projectFile(
        "app/src/main/java/com/kesepain/kemoapp/data/repo/KemoRepository.kt",
    ).readText()

    private fun navigationSource(): String = projectFile(
        "app/src/main/java/com/kesepain/kemoapp/ui/navigation/KemoNav.kt",
    ).readText()

    private fun stringsSource(path: String): String = projectFile(path).readText()

    private fun switchBody(source: String): String {
        val start = source.indexOf("fun switchAccount(")
        require(start >= 0) { "switchAccount() not found" }
        val end = source.indexOf("\n    fun setTheme(", start).takeIf { it >= 0 } ?: source.length
        return source.substring(start, end)
    }

    private fun functionBody(source: String, declaration: String, nextDeclaration: String): String {
        val start = source.indexOf(declaration)
        require(start >= 0) { "$declaration not found" }
        val end = source.indexOf(nextDeclaration, start).takeIf { it >= 0 } ?: source.length
        return source.substring(start, end)
    }

    @Test
    fun streamingAloneDoesNotLockAccountSwitch() {
        val body = switchBody(mainViewModelSource())
        val busyReference = body.indexOf("snapshot.busy")
        require(busyReference >= 0) { "switch guard does not reference busy state" }
        val firstGuard = body.lastIndexOf("if (", busyReference)
        val guardEnd = body.indexOf("return false", firstGuard).takeIf { it >= 0 } ?: error("switch guard not found")
        val guard = body.substring(firstGuard, guardEnd)

        assertTrue("busy work must still block an unsafe switch", guard.contains("snapshot.busy"))
        assertTrue("attachment uploads must still block an unsafe switch", guard.contains("snapshot.chatAttachmentUploading"))
        assertTrue("guidance submission must still block an unsafe switch", guard.contains("snapshot.guidanceSubmitting"))
        assertFalse(
            "a disconnected managed run is detachable and must not lock account switching",
            guard.contains("snapshot.streaming"),
        )
    }

    @Test
    fun switchDetachesLocalJobsWithoutCancellingTheRemoteRun() {
        val source = mainViewModelSource()
        val body = switchBody(source)
        val helper = functionBody(
            source,
            "private fun detachLocalAccountRuntime(",
            "\n    private fun launchBusy(",
        )

        assertTrue("switch must use the local-runtime detach path", body.contains("detachLocalAccountRuntime()"))
        assertTrue("the old local stream must be cancelled", helper.contains("chatJob?.cancel()"))
        val socket = functionBody(source, "private fun stopEventSocket(", "\n    private suspend fun markBindingRejected(")
        assertTrue("the old account socket must be stopped", helper.contains("stopEventSocket()") && socket.contains("eventSocket?.stop()"))
        assertFalse(
            "account switching must never issue the remote cancel-run operation",
            body.contains("repo.cancelRun("),
        )
    }

    @Test
    fun outgoingRunIdentityIsPersistedBeforeSwitch() {
        val body = switchBody(mainViewModelSource())
        val save = Regex(
            "prefs\\.saveChatState\\(\\s*(?:outgoingAccountId|saved\\.accountId)\\s*,\\s*" +
                "(?:outgoingHistory|saved\\.historyJson)\\s*,\\s*" +
                "(?:outgoingSessionId|saved\\.sessionId)\\s*,\\s*" +
                "(?:outgoingActiveRunId|saved\\.activeRunId)",
            RegexOption.DOT_MATCHES_ALL,
        )
        assertTrue(
            "switching must preserve the detached account's activeRunId",
            save.containsMatchIn(body) ||
                body.contains("activeRunId = outgoingPersistence?.activeRunId.orEmpty()"),
        )
    }

    @Test
    fun targetAccountIsPublishedLocallyBeforeNetworkReconnect() {
        val source = mainViewModelSource()
        val body = switchBody(source)
        val localSwitch = listOf(
            body.indexOf("prefs.setCurrentAccount("),
            body.indexOf("prefs.switchCurrentAccount("),
        ).filter { it >= 0 }.minOrNull() ?: -1
        val reconnect = body.indexOf("repo.verifySavedBinding(")

        assertTrue("switch path must publish the target account", localSwitch >= 0)
        if (reconnect >= 0) {
            assertTrue(
                "target account must become current before the best-effort reconnect",
                localSwitch < reconnect,
            )
        } else {
            // A prefs-flow collector may schedule reconnect outside switchAccount.
            // In that design local publication is intentionally the only synchronous
            // operation, so an unreachable bridge cannot block the switch call.
            assertTrue(
                "account changes must schedule a best-effort reconnect asynchronously",
                Regex("accountChanged.*scheduleAccountReconnect", RegexOption.DOT_MATCHES_ALL)
                    .containsMatchIn(source),
            )
        }
        assertTrue(
            "only a persistence failure may restore the captured outgoing snapshot",
            body.contains("_state.value = snapshot.copy") && body.contains("feedback_account_switch_failed"),
        )
    }

    @Test
    fun detachedRunHasAReadableBilingualFeedbackMessage() {
        val body = switchBody(mainViewModelSource())
        assertTrue("switch should explain that the old run was detached", body.contains("feedback_account_run_detached"))
        assertTrue(
            "Chinese detached-run copy must be present",
            stringsSource("app/src/main/res/values/strings.xml").contains("name=\"feedback_account_run_detached\""),
        )
        assertTrue(
            "English detached-run copy must be present",
            stringsSource("app/src/main/res/values-en/strings.xml").contains("name=\"feedback_account_run_detached\""),
        )
    }

    @Test
    fun detachedRunRequiresConfirmationAndHasAnExplicitForcePath() {
        val source = mainViewModelSource()
        val body = switchBody(source)
        assertTrue("the ViewModel must expose detached-run confirmation state", source.contains("fun accountSwitchRequiresConfirmation("))
        assertTrue("switchAccount must accept an explicit force flag", body.contains("force: Boolean = false"))
        assertTrue("a live detached run must require confirmation before switching", body.contains("if (activeRun && !force)"))
        assertTrue("the non-forced path must explain why confirmation is needed", body.contains("feedback_account_switch_confirm_required"))
        assertTrue("the warning copy must be present in Chinese", stringsSource("app/src/main/res/values/strings.xml").contains("feedback_account_switch_force_message"))
        assertTrue("the warning copy must be present in English", stringsSource("app/src/main/res/values-en/strings.xml").contains("feedback_account_switch_force_message"))
    }

    @Test
    fun queuedGuidanceIsAccountScopedAndDoesNotBecomeAGlobalSwitchLock() {
        val source = mainViewModelSource()
        val body = switchBody(source)
        assertTrue(
            "queued guidance must be retained per account while the user switches away",
            source.contains("mutableMapOf<String, PendingNextTurnGuidance>()"),
        )
        assertFalse(
            "a queued prompt belonging to an unreachable account must not block switching",
            body.contains("pendingNextTurnGuidance != null"),
        )
        assertTrue(
            "completion must consume guidance from the originating account only",
            source.contains("pendingNextTurnGuidance[requestContext.accountId]"),
        )
    }

    @Test
    fun navigationConfirmsBeforeDetachingAStreamingAccount() {
        val source = navigationSource()
        assertTrue("profile switching must query the ViewModel confirmation requirement", source.contains("accountSwitchRequiresConfirmation(accountId)"))
        assertTrue("the dialog confirm action must use the explicit force path", source.contains("switchAccount(accountId, force = true)"))
        assertTrue("the UI must expose a force-switch action", source.contains("feedback_account_switch_force_confirm"))
    }

    @Test
    fun persistenceFailureRestoresTheOutgoingAccountInsteadOfLeavingAnUnsavedTarget() {
        val source = mainViewModelSource()
        val body = switchBody(source)
        assertTrue("switch persistence must handle storage failure", body.contains("feedback_account_switch_failed"))
        assertTrue("storage failure must restore the captured outgoing snapshot", body.contains("_state.value = snapshot.copy"))
        assertTrue("storage failure must reattach the outgoing account", body.contains("scheduleAccountReconnect(snapshot.preferences.currentAccountId"))
        assertTrue("expected cancellation must not be reported as a switch error", body.contains("catch (cancelled: CancellationException)"))
    }

    @Test
    fun runRequestsArePinnedToTheOriginatingAccount() {
        val source = repositorySource()
        val stream = functionBody(
            source,
            "suspend fun streamChat(",
            "\n    suspend fun resumeRun(",
        )
        val resume = functionBody(
            source,
            "suspend fun resumeRun(",
            "\n    /**",
        )

        assertTrue("streamChat must accept an explicit account id", stream.contains("accountId: String? = null"))
        assertTrue("streamChat must pin its bundle to that account", stream.contains("bundle(accountId)"))
        assertTrue("stream reconnect snapshots must retain the origin account", stream.contains("runSnapshot(runId, sessionId, after, account.id)"))
        assertTrue("stream reconnects must retain the origin account", stream.contains("resumeRun(runId, sessionId, cursor.after, account.id"))
        assertTrue("resumeRun must accept an explicit account id", resume.contains("accountId: String"))
        assertTrue("resumeRun must pin its bundle to that account", resume.contains("bundle(accountId)"))
    }

    @Test
    fun cancelledSseCallCancelsOkHttpCallWhileTheBodyIsBeingRead() {
        val source = repositorySource()
        val helper = functionBody(
            source,
            "private suspend fun <T> executeCancellable(",
            "\n    private fun consumeSse(",
        )

        assertTrue("SSE cancellation must be tied to the coroutine", helper.contains("suspendCancellableCoroutine"))
        assertTrue("cancellation must call OkHttp Call.cancel()", helper.contains("call.cancel()"))
        assertTrue(
            "the cancellation scope must cover response-body consumption",
            helper.contains("call.execute().use(consume)"),
        )
    }

    @Test
    fun resumedRunUsesAccountAndEpochGuardsAndCannotClearANewJob() {
        val source = mainViewModelSource()
        val resume = functionBody(
            source,
            "private fun resumePersistedRun(",
            "\n    private suspend fun restoreCompletedRunFromHistory(",
        )

        assertTrue("resume must carry the account id", resume.contains("accountId: String"))
        assertTrue("resume must carry the account epoch", resume.contains("expectedEpoch: Long"))
        assertTrue("resume must reject stale account callbacks", resume.contains("accountEpoch == expectedEpoch"))
        assertTrue("resume snapshot calls must be account-pinned", resume.contains("repo.runSnapshot(runId, sessionId, after, accountId)"))
        assertTrue("resume stream calls must be account-pinned", resume.contains("repo.resumeRun(runId, sessionId, cursor.after, accountId)"))
        assertTrue(
            "an old account job must not clear a newer account job",
            resume.contains("chatJob === currentCoroutineContext()[Job]") ||
                (resume.contains("chatJobAccountId") && source.contains("chatJobAccountId")),
        )
    }

    @Test
    fun accountScopedRestoreAndStatusReadsDoNotFallBackToTheGlobalCurrentAccount() {
        val source = mainViewModelSource()
        val restore = functionBody(
            source,
            "private suspend fun restoreAccountChat(",
            "\n    private fun activeManagedRun(",
        )
        val recoveredHistory = functionBody(
            source,
            "private suspend fun restoreCompletedRunFromHistory(",
            "\n    private suspend fun finishRecoveredRun(",
        )
        val status = functionBody(
            source,
            "private suspend fun loadStatusForAccount(",
            "\n    private suspend fun applyAuthoritativeStatus(",
        )
        val authoritative = functionBody(
            source,
            "private suspend fun applyAuthoritativeStatus(",
            "\n    private suspend fun loadConversationsForAccount(",
        )
        val conversations = functionBody(
            source,
            "private suspend fun loadConversationsForAccount(",
            "\n    private suspend fun loadAgentConfigForAccount(",
        )

        assertTrue("active run discovery must use the selected account", callMentionsAccount(restore, "activeRuns"))
        assertTrue("active conversation discovery must use the selected account", callMentionsAccount(restore, "activeConversation"))
        assertTrue("conversation list discovery must use the selected account", callMentionsAccount(restore, "conversations"))
        assertTrue("run history recovery must use the selected account", callMentionsAccount(recoveredHistory, "conversationMessages"))
        assertTrue("status refresh must use the selected account", callMentionsAccount(status, "status"))
        assertTrue("authoritative status history must use the selected account", callMentionsAccount(authoritative, "conversationMessages"))
        assertTrue("conversation refresh passes its verified account context", conversations.contains("loadConversationsInternal(request = request)"))
        val historyLoader = functionBody(
            source,
            "private suspend fun loadConversationsInternal(",
            "\n    private suspend fun loadModulesInternal(",
        )
        assertTrue("the history loader must use the selected account", callMentionsAccount(historyLoader, "conversations"))
    }

    private fun callMentionsAccount(body: String, method: String): Boolean {
        val start = body.indexOf("repo.$method(")
        if (start < 0) return false
        // Arguments can contain nested calls (for example conversationClientId()),
        // so a simple `[^)]*` regex would stop too early.  The account argument is
        // expected in the nearby call expression, before the next statement.
        return body.substring(start, (start + 400).coerceAtMost(body.length)).contains("accountId")
    }

    @Test
    fun startChatCapturesAccountContextAndPersistsByAccount() {
        val source = mainViewModelSource()
        val start = functionBody(
            source,
            "private fun startChat(",
            "\n    fun retryLastResponse(",
        )

        assertTrue("new streams must capture the originating account", start.contains("accountRequestContext()"))
        assertTrue("new streams must pass the originating account to the repository", start.contains("accountId = requestContext.accountId"))
        assertTrue("new stream callbacks must reject stale account epochs", start.contains("isCurrentAccountRequest(requestContext)"))
        assertTrue("new stream persistence must name its account", start.contains("persistChatNow(requestContext.accountId)"))
    }

    @Test
    fun eventSocketCallbacksAreBoundToAccountAndEpoch() {
        val source = mainViewModelSource()
        val socket = functionBody(
            source,
            "private suspend fun startSocket(",
            "\n    private fun onEvent(",
        )

        assertTrue("socket creation must use the selected account bundle", socket.contains("repo.bundle(account.id)"))
        assertTrue("socket callbacks must capture the account epoch", socket.contains("socketEpoch = accountEpoch"))
        assertTrue(
            "late events from an old account socket must be ignored",
            socket.contains("_state.value.preferences.currentAccountId == account.id") &&
                socket.contains("accountEpoch == socketEpoch"),
        )
    }
}
