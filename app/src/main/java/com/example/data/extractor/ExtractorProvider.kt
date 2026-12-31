package com.example.data.extractor

import com.example.BuildConfig
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single central coordinator for NewPipeExtractor initialization, localization,
 * country selection, and service access. Updating NewPipeExtractor only requires
 * bumping `newpipeExtractor` in gradle/libs.versions.toml and updating mappers here if needed.
 */
@Singleton
class ExtractorProvider @Inject constructor(
    okHttpClient: OkHttpClient
) {
    private val downloader = OkHttpExtractorDownloader(okHttpClient)

    @Volatile
    private var currentLocalization = Localization("en", "US")

    @Volatile
    private var currentCountry = ContentCountry("US")

    init {
        synchronized(ExtractorProvider::class.java) {
            NewPipe.init(downloader, currentLocalization, currentCountry)
        }
    }

    val youtubeService: StreamingService
        get() = ServiceList.YouTube

    val extractorVersion: String
        get() = BuildConfig.NEWPIPE_EXTRACTOR_VERSION

    fun updateRegion(languageCode: String, countryCode: String) {
        val loc = Localization(languageCode.ifBlank { "en" }, countryCode.ifBlank { "US" })
        val country = ContentCountry(countryCode.ifBlank { "US" })
        currentLocalization = loc
        currentCountry = country
        NewPipe.setPreferredLocalization(loc)
        NewPipe.setPreferredContentCountry(country)
    }

    fun currentContentCountry(): ContentCountry = currentCountry
    fun currentLocalization(): Localization = currentLocalization
}
