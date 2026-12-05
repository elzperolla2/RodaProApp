package com.example.core.security

data class AttemptLimitState(
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS
) {
    fun isLocked(nowMillis: Long): Boolean = lockoutUntilMillis > nowMillis

    fun remainingLockoutSeconds(nowMillis: Long): Long {
        val diff = lockoutUntilMillis - nowMillis
        return if (diff > 0L) ((diff + 999L) / 1000L) else 0L
    }

    fun remainingAttempts(): Int = (maxAttempts - failedAttempts).coerceAtLeast(0)

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 5
    }
}

class AuthAttemptLimiter(
    private val maxAttempts: Int = AttemptLimitState.DEFAULT_MAX_ATTEMPTS,
    private val baseLockoutMillis: Long = 60_000L
) {
    fun recordFailure(current: AttemptLimitState, nowMillis: Long): AttemptLimitState {
        val nextCount = current.failedAttempts + 1
        return if (nextCount >= maxAttempts) {
            val multiplier = ((nextCount - maxAttempts) + 1).coerceAtMost(5)
            AttemptLimitState(
                failedAttempts = nextCount,
                lockoutUntilMillis = nowMillis + (baseLockoutMillis * multiplier),
                maxAttempts = maxAttempts
            )
        } else {
            current.copy(failedAttempts = nextCount, maxAttempts = maxAttempts)
        }
    }

    fun reset(): AttemptLimitState = AttemptLimitState(
        failedAttempts = 0,
        lockoutUntilMillis = 0L,
        maxAttempts = maxAttempts
    )
}
