package com.chaijunction.app.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 9 / T1-3 — error handling helper.
 *
 * Centralises the "log + optional snackbar" pattern so every ViewModel can wrap a repository call
 * with a single line. A failure is:
 *   1. Logged via Timber.e (always).
 *   2. Forwarded to the supplied [onError] lambda so the caller can post a UI message
 *      (typically into a `MutableStateFlow<String?>` consumed by a Snackbar).
 *
 * Why a CoroutineExceptionHandler and not try/catch around every repo call:
 *   - Many VMs chain several suspend calls inside a single launch; one handler catches the lot.
 *   - It also catches errors thrown from Flow operators downstream of `.launchIn(scope)` etc.
 */
fun ViewModel.launchSafely(
    tag: String,
    onError: ((Throwable) -> Unit)? = null,
    block: suspend () -> Unit
): Job {
    val handler = CoroutineExceptionHandler { _, throwable ->
        Timber.e(throwable, "Unhandled error in %s", tag)
        onError?.invoke(throwable)
    }
    return viewModelScope.launch(handler) { block() }
}
