package net.hordeslop.studio.domain

import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and wraps non-cancellation failures in [Result.failure], always
 * rethrowing [CancellationException] to preserve structured concurrency.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }
