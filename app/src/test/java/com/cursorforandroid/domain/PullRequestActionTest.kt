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
    fun `conflicts, a merge and a close leave only the browser`() {
        assertThat(PullRequestAction.of(PullRequestState.Open, "dirty", checksPending = false)).isNull()
        assertThat(PullRequestAction.of(PullRequestState.Merged, null, checksPending = false)).isNull()
        assertThat(PullRequestAction.of(PullRequestState.Closed, null, checksPending = false)).isNull()
    }
}
