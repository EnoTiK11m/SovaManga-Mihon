package eu.kanade.tachiyomi.extension.ru.sovamanga

import eu.kanade.tachiyomi.multisrc.madara.MadaraNoAjax
import keiyoushi.annotation.Source
import keiyoushi.source.model.Page
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

@Source
abstract class SovaManga : MadaraNoAjax() {
    override val supportsPostId = false
    override val sendViewCount = false

    override val mangaDetailsSelectorStatus = ".post-content_item:contains(Статус) .summary-content"
    override val seriesTypeSelector = ".post-content_item:contains(Тип) .summary-content"
    override val altNameSelector = ".post-content_item:contains(Другие названия) .summary-content"

    override val chapterDateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    override fun parsePages(document: Document): List<Page> {
        if (document.selectFirst(".content-blocked.login-required, #chapter-protector-data") != null) {
            return emptyList()
        }
        return document.select("img[id^=image-]")
            .mapNotNull { imageFromElement(it)?.toHttpUrlOrNull()?.toString() }
            .mapIndexed { index, url -> Page(index, document.location(), imageUrl = url) }
    }
}
