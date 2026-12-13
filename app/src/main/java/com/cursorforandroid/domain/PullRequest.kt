package com.cursorforandroid.domain

import kotlinx.serialization.Serializable

/**
 * Where a pull request stands, as the Cursor account reports it. The Cloud Agents API only ever names a PR (`prUrl`),
 * so this is read from the account service and remembered on the device; it drives the Git filter and the
 * pull-request pills in the list.
 */
@Serializable
enum class PullRequestState(val label: String) {
    Open("Open"),
    Draft("Draft"),
    Merged("Merged"),
    Closed("Closed"),
}

/**
 * What the pull request's primary button does, as the Agents Window picks it: a draft is marked ready, an open one
 * that can go in now is merged, one still waiting on checks or reviews merges when they pass (auto-merge), and one
 * that conflicts with its base asks the agent to fix the conflicts.
 */
enum class PullRequestAction(val label: String) {
    MarkReady("Mark as ready"),
    Merge("Merge"),
    MergeWhenReady("Merge when ready"),
    FixConflicts("Fix merge conflicts"),
    ;

    /** The merge actions, the ones a [MergeMethod] applies to. */
    val merges: Boolean get() = this == Merge || this == MergeWhenReady

    companion object {
        /** The words the agent is sent for [FixConflicts]: the desktop's own description of its action. */
        const val FIX_CONFLICTS_PROMPT = "Fix merge conflicts with the base branch."

        /** None for a merged or closed one. */
        fun of(state: PullRequestState, mergeableState: String?, checksPending: Boolean): PullRequestAction? = when (state) {
            PullRequestState.Draft -> MarkReady
            PullRequestState.Open -> when (mergeableState?.lowercase()) {
                "dirty" -> FixConflicts
                "blocked", "unstable", "behind" -> MergeWhenReady
                else -> if (checksPending) MergeWhenReady else Merge
            }
            PullRequestState.Merged, PullRequestState.Closed -> null
        }
    }
}

/**
 * How a GitHub pull request is merged, as the desktop's split button offers it (`github-header-action.js`): Squash &
 * Merge first and the default, then Merge and Rebase Merge. [label] names the merge button, [autoLabel] the method in
 * the auto-merge menu, and [wire] is `merge_method` on `MergePullRequest` and `EnablePullRequestAutoMerge`.
 */
enum class MergeMethod(val wire: String, val label: String, val autoLabel: String) {
    Squash("squash", "Squash & merge", "Squash"),
    Merge("merge", "Merge", "Merge"),
    Rebase("rebase", "Rebase merge", "Rebase"),
    ;

    companion object {
        val Default = Squash
        fun of(wire: String?): MergeMethod = entries.firstOrNull { it.wire == wire } ?: Default
    }
}

/**
 * What the device last learned about one pull request. [state] is null when the account would not say — a PR it has
 * no record of, or one that is gone — which is remembered too, so the same doomed request is not repeated on every
 * refresh. [live] tells a state the account read from the SCM for this one PR when asked (`GetPullRequestMergeStatus`)
 * from one lifted off the account's agent list, whose stored status can lag the SCM; a fresh live answer outranks the
 * list until it is due to be re-read.
 */
@Serializable
data class PullRequestStatus(
    val state: PullRequestState?,
    val checkedAtMillis: Long,
    val live: Boolean = false,
)
