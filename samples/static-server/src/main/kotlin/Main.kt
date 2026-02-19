import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

fun main() {
  val server = MockWebServer()
  server.start()
  // First response, will return a 200 and immediately expire
  server.enqueue(
    MockResponse
      .Builder()
      .addHeader("Last-Modified: " + formatDate(0, TimeUnit.SECONDS))
      .addHeader("Cache-Control: max-age=0")
      .body("A")
      .build(),
  )
  // Second response, will return a 304 and set a new longer age
  server.enqueue(
    MockResponse
      .Builder()
      .addHeader("Cache-Control: max-age=30")
      .addHeader("Allow: GET, HEAD")
      .code(HttpURLConnection.HTTP_NOT_MODIFIED)
      .build(),
  )
  // Third response, should never be requested
  server.enqueue(
    MockResponse
      .Builder()
      .body("B")
      .build(),
  )

  val cacheDirectory = File("cache-test")
  cacheDirectory.deleteRecursively()
  val client = OkHttpClient.Builder()
    .cache(Cache(File("cache-test"), 50 * 1024 * 1024))
    .build()

  // Test
  repeat(3) {
    val request = Request.Builder()
      .url(server.url("/a"))
      .build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) throw IOException("Unexpected code $response")
      if (response.body.string() != "A") throw IOException("Cache wasn't used correctly")
      println("Success")
    }
  }

  server.close()
}

private fun formatDate(
  delta: Long,
  timeUnit: TimeUnit,
): String = formatDate(Date(System.currentTimeMillis() + timeUnit.toMillis(delta)))

private fun formatDate(date: Date): String {
  val rfc1123: DateFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
  rfc1123.timeZone = TimeZone.getTimeZone("GMT")
  return rfc1123.format(date)
}
