package com.example.data.extractor

import com.example.domain.model.AppError
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object ExtractorErrorMapper {

    fun map(throwable: Throwable): AppError {
        return when (throwable) {
            is ReCaptchaException -> AppError.ReCaptchaRequired(
                "YouTube asked for verification. Please try again shortly.",
                throwable
            )
            is AgeRestrictedContentException -> AppError.AgeRestricted(
                "This video is age-restricted and cannot be extracted without an account.",
                throwable
            )
            is GeographicRestrictionException -> AppError.RegionBlocked(
                "This video is blocked in your selected content region.",
                throwable
            )
            is ContentNotAvailableException -> AppError.ContentUnavailable(
                throwable.message ?: "This content is unavailable or was deleted.",
                throwable
            )
            is ParsingException -> {
                val detail = throwable.message
                val causeDetail = throwable.cause?.message
                val reason = listOfNotNull(detail, causeDetail.takeIf { it != detail })
                  .joinToString(" — ")
                  .ifBlank { "no further detail was given" }
               AppError.ExtractionFailed(
                  "Could not parse YouTube page ($reason). Updating NewPipeExtractor may be needed.",
               throwable
            )
       }
            is UnknownHostException, is SocketTimeoutException, is IOException -> AppError.Network(
                "Network error while contacting YouTube. Check your connection.",
                throwable
            )
            else -> AppError.Unknown(
                throwable.message ?: "An unexpected error occurred.",
                throwable
            )
        }
    }
}
