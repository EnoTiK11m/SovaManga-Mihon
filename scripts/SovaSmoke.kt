package fixture

import eu.kanade.tachiyomi.extension.ru.sovamanga.SovaManga
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton
import java.time.Instant

private const val SERIES = "/manga/test-owl/"

object Fixtures {
    fun client(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(UncaughtExceptionInterceptor())
        .addInterceptor(UserAgentInterceptor())
        .addInterceptor(CloudflareInterceptor())
        .addInterceptor { chain ->
            val request = chain.request()
            val (code, html) = response(request.url)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(code).message("Fixture")
                .body(html.toResponseBody("text/html; charset=utf-8".toMediaType()))
                .build()
        }.build()

    private fun response(url: HttpUrl): Pair<Int, String> {
        check(url.host == "sovamanga.com")
        val query = url.queryParameter("s")
        return when (url.encodedPath) {
            "/manga/" -> {
                check(url.queryParameter("m_orderby") in listOf(null, "views", "latest"))
                200 to (card(SERIES, "Тестовая сова") + nextPage("/manga/page/2/"))
            }
            "/manga/page/2/" -> {
                check(url.queryParameter("m_orderby") == "views")
                200 to card("/manga/test-sparrow/", "Тестовый воробей")
            }
            "/" -> {
                check(url.queryParameter("post_type") == "wp-manga")
                when (query) {
                    "сова" -> 200 to card(SERIES, "Тестовая сова")
                    "ошибка" -> 503 to ""
                    else -> 200 to "<main></main>"
                }
            }
            SERIES -> 200 to title("02.10.2026")
            "/manga/date-fixture/" -> 200 to title("31.02.2026")
            "${SERIES}valid/" -> 200 to """
                <img id="image-1" data-src="/synthetic/01.webp">
                <img id="image-2" src="data:image/gif;base64,AA==">
                <img id="image-3" src="//sovamanga.com/synthetic/03.webp">
                <img id="unrelated" src="/synthetic/04.webp">
            """
            "${SERIES}locked/" -> 200 to """
                <div class="content-blocked login-required"></div>
                <img id="image-1" src="/synthetic/01.webp">
            """
            "${SERIES}protected/" -> 200 to """<script id="chapter-protector-data"></script>"""
            "${SERIES}offline/" -> 503 to ""
            else -> error("Unexpected fixture request: $url")
        }
    }

    private fun card(path: String, title: String) = """
        <div class="page-item-detail"><div class="post-title"><a href="$path">$title</a></div></div>
    """

    private fun nextPage(path: String) = """<a id="navigation-ajax" href="$path">Дальше</a>"""

    private fun title(date: String) = """
        <div class="post-title"><h1>Тестовая сова</h1></div>
        <div class="post-content_item"><h5>Статус</h5><div class="summary-content">Продолжается</div></div>
        <div class="post-content_item"><h5>Другие названия</h5><div class="summary-content">Synthetic Owl</div></div>
        <ul><li class="wp-manga-chapter">
          <a href="${SERIES}glava-3-5/">Глава 3.5</a>
          <span class="chapter-release-date">$date</span>
        </li></ul>
    """
}

// KeiSource expects these host interceptors. The fixture server supplies every response in memory.
private class UncaughtExceptionInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain) = chain.proceed(chain.request())
}

private class UserAgentInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain) = chain.proceed(chain.request())
}

private class CloudflareInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain) = chain.proceed(chain.request())
}

private fun chapter(slug: String) = SChapter(url = slug, name = slug, memo = buildJsonObject { put("mangaPath", SERIES) })

fun main() = runBlocking {
    Injekt.addSingleton(Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    })
    val source = Class.forName("keiyoushi.source.Generated").getConstructor().newInstance() as SovaManga
    check(source.name == "SovaManga" && source.lang == "ru")
    val first = source.getPopularMangaList(1)
    val second = source.getPopularMangaList(2)
    check(first.hasNextPage && !second.hasNextPage)
    check(first.mangas.size == 1 && second.mangas.size == 1)
    check(first.mangas.map { it.url } != second.mangas.map { it.url })
    check(source.getLatestMangaList(1).mangas.isNotEmpty())
    check(source.getSearchMangaList(1, "", FilterList()).mangas.isNotEmpty())
    val results = source.getSearchMangaList(1, "сова", FilterList())
    check(!results.hasNextPage && results.mangas.single().title == "Тестовая сова")
    check(source.getSearchMangaList(1, "нет результата", FilterList()).mangas.isEmpty())
    check((runCatching { source.getSearchMangaList(1, "ошибка", FilterList()) }.exceptionOrNull() as? HttpException)?.code == 503)
    println("Search, empty search, latest, popular pages 1–2 and HTTP 503 passed.")

    val update = source.getMangaUpdate(SManga(url = SERIES, title = "Fixture"), emptyList(), true, true)
    val details = update.manga()
    val chapters = update.chapters()
    check(details.status == SManga.Status.ONGOING && details.altTitles.isNotEmpty())
    val fractional = chapters.single()
    check(fractional.url == "glava-3-5")
    check("3.5" in fractional.name)
    check(fractional.dateUpload == Instant.parse("2026-10-02T00:00:00Z").toEpochMilli())
    val invalidUpdate = source.getMangaUpdate(SManga(url = "/manga/date-fixture/", title = "Fixture"), emptyList(), false, true)
    check(invalidUpdate.chapters().single { it.url == "glava-3-5" }.dateUpload == 0L)
    println("Title status, alternate names, fractional chapter and valid and invalid dates passed.")

    val pages = source.getPageList(chapter("valid"))
    check(pages.map { it.index } == listOf(0, 1))
    check(pages.map { it.imageUrl } == listOf(
        "https://sovamanga.com/synthetic/01.webp", "https://sovamanga.com/synthetic/03.webp",
    ))
    check(source.getPageList(chapter("locked")).isEmpty())
    check(source.getPageList(chapter("protected")).isEmpty())
    check((runCatching { source.getPageList(chapter("offline")) }.exceptionOrNull() as? HttpException)?.code == 503)
    println("Reader image order, relative URLs, invalid image, restricted pages and HTTP 503 passed.")
    source.client.dispatcher.executorService.shutdown()
}
