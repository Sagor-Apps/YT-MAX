package com.example.domain.model

sealed class AppError(val message: String, val cause: Throwable? = null) {
    class Network(message: String = "Network unavailable", cause: Throwable? = null) : AppError(message, cause)
    class AgeRestricted(message: String = "Video is age-restricted", cause: Throwable? = null) : AppError(message, cause)
    class RegionBlocked(message: String = "Content is region-blocked", cause: Throwable? = null) : AppError(message, cause)
    class ContentUnavailable(message: String = "Content unavailable", cause: Throwable? = null) : AppError(message, cause)
    class ReCaptchaRequired(message: String = "YouTube requested verification", cause: Throwable? = null) : AppError(message, cause)
    class ExtractionFailed(message: String = "Extraction failed", cause: Throwable? = null) : AppError(message, cause)
    class LowStorage(message: String = "Low storage space", cause: Throwable? = null) : AppError(message, cause)
    class Unknown(message: String = "Unexpected error", cause: Throwable? = null) : AppError(message, cause)
}

sealed interface UiResult<out T> {
    data object Loading : UiResult<Nothing>
    data class Success<T>(val data: T) : UiResult<T>
    data class Error(val error: AppError) : UiResult<Nothing>
}
