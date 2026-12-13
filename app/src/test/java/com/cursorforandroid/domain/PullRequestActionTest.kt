package com.cursorforandroid.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PullRequestActionTest {
    @Test
    fun `a draft is marked ready, whatever GitHub says of its mergeability`() {
        assertThat(PullRequestAction.of(PullRequestState.Draft, "blocked", checksPending = true)).isEqualTo(PullRequestAction.MarkReady)
    }

    @Test
    fun `an open pull request that can go in now merges`() {
        assertThat(PullRequestAction.of(PullRequestState.Open, "clean", checksPending = false)).isEqualTo(PullRequestAction.Merge)
        assertThat(PullRequestAction.of(PullRequestState.Open, null, checksPending = false)).isEqualTo(PullRequestAction.Merge)
    }

    @Test
    fun `one still waiting on checks or reviews merges when ready`() {
        assertThat(PullRequestAction.of(PullRequestState.Open, "blocked", checksPending = false)).isEqualTo(PullRequestAction.MergeWhenReady)
        assertThat(PullRequestAction.of(PullRequestState.Open, "UNSTABLE", checksPending = false)).isEqualTo(PullRequestAction.MergeWhenReady)
        assertThat(PullRequestAction.of(PullRequestState.Open, "clean", checksPending = true)).isEqualTo(PullRequestAction.MergeWhenReady)
    }

    @Test
    fun `conflicts ask the agent to fix them`() {
        assertThat(PullRequestAction.of(PullRequestState.Open, "dirty", checksPending = false))
            .isEqualTo(PullRequestAction.FixConflicts)
        assertThat(PullRequestAction.FixConflicts.merges).isFalse()
    }

    @Test
    fun `a merge and a close leave only the browser`() {
        assertThat(PullRequestAction.of(PullRequestState.Merged, null, checksPending = false)).isNull()
        assertThat(PullRequestAction.of(PullRequestState.Closed, null, checksPending = false)).isNull()
    }

    @Test
    fun `the merge method defaults to squash, as the desktop's first option, and reads back what was stored`() {
        assertThat(MergeMethod.of(null)).isEqualTo(MergeMethod.Squash)
        assertThat(MergeMethod.of("rebase")).isEqualTo(MergeMethod.Rebase)
        assertThat(MergeMethod.of("octopus")).isEqualTo(MergeMethod.Squash)
        assertThat(MergeMethod.entries.map { it.wire }).containsExactly("squash", "merge", "rebase").inOrder()
    }
}
