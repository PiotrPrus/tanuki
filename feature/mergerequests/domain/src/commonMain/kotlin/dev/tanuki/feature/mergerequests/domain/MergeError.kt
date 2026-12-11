package dev.tanuki.feature.mergerequests.domain

import dev.tanuki.core.domain.util.Error

/** Why GitLab refused a merge, in its own words where it gave any. */
data class MergeError(val reason: String) : Error
