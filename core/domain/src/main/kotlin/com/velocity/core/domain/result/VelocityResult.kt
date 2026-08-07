package com.velocity.core.domain.result

sealed interface VelocityResult<out T> {
    data class Success<T>(val value: T) : VelocityResult<T>
    data class Failure(val error: VelocityError) : VelocityResult<Nothing>
}

sealed interface VelocityError {
    data class InvalidRequest(val reason: String) : VelocityError
    data object Unauthorized : VelocityError
    data object RateLimited : VelocityError
    data object Offline : VelocityError
    data class Upstream(val statusCode: Int?, val message: String?) : VelocityError
    data object NoSearchResults : VelocityError
    data object NoExactSearchMatch : VelocityError
    data class AmbiguousSearchMatch(val matchingSubjectIds: List<String>) : VelocityError
    data object NoPlayableSource : VelocityError
    data class Unexpected(val cause: Throwable? = null) : VelocityError
}

inline fun <T, R> VelocityResult<T>.map(transform: (T) -> R): VelocityResult<R> =
    when (this) {
        is VelocityResult.Success -> VelocityResult.Success(transform(value))
        is VelocityResult.Failure -> this
    }
