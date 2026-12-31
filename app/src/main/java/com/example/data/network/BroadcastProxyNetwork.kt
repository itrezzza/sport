package com.example.data.network

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.example.data.model.ProxyConnectionTestState
import com.example.data.model.ProxyProtocol
import com.example.data.model.SubscriptionProxyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.Authenticator
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Parses and validates user-entered proxy endpoints and builds HTTP / SOCKS5 proxied
 * OkHttpClient and Media3 DataSource.Factory instances for Live Broadcast traffic.
 */
object BroadcastProxyNetwork {

    const val PLAYER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.0.0 Mobile Safari/537.36"

    private data class SocksAuthTarget(
        val host: String,
        val port: Int,
        val username: String,
        val password: String
    )

    private val activeSocksAuth = AtomicReference<SocksAuthTarget?>(null)

    @Volatile
    private var authenticatorInstalled = false

    @Volatile
    private var cachedPlayerClientKey: String? = null

    @Volatile
    private var cachedPlayerClient: OkHttpClient? = null

    data class ParsedProxyInput(
        val protocol: ProxyProtocol?,
        val host: String,
        val port: Int,
        val username: String = "",
        val password: String = ""
    )

    /**
     * Parses common proxy formats:
     * - http://user:pass@host:port
     * - socks5://user:pass@host:port
     * - socks://host:port
     * - host:port
     * - host:port:user:pass
     */
    fun parseProxyString(raw: String): ParsedProxyInput? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        val hasScheme = trimmed.contains("://")
        if (hasScheme) {
            return runCatching {
                val lower = trimmed.lowercase()
                val detectedProtocol = when {
                    lower.startsWith("socks") -> ProxyProtocol.SOCKS
                    lower.startsWith("http") -> ProxyProtocol.HTTP
                    else -> return@runCatching null
                }
                val uri = URI(trimmed)
                val host = sanitizeHost(uri.host.orEmpty())
                val port = uri.port
                if (host.isBlank() || port !in 1..65535) return@runCatching null
                val userInfo = uri.userInfo.orEmpty()
                val user = if (userInfo.contains(':')) userInfo.substringBefore(':') else userInfo
                val pass = if (userInfo.contains(':')) userInfo.substringAfter(':') else ""
                ParsedProxyInput(
                    protocol = detectedProtocol,
                    host = host,
                    port = port,
                    username = user.trim(),
                    password = pass
                )
            }.getOrNull()
        }

        // Check host:port:user:pass format
        val colonParts = trimmed.split(':')
        if (colonParts.size == 4) {
            val host = sanitizeHost(colonParts[0])
            val port = colonParts[1].trim().toIntOrNull()
            if (host.isNotBlank() && port != null && port in 1..65535) {
                return ParsedProxyInput(
                    protocol = null,
                    host = host,
                    port = port,
                    username = colonParts[2].trim(),
                    password = colonParts[3]
                )
            }
        }

        // Check user:pass@host:port without scheme
        if (trimmed.contains('@')) {
            val creds = trimmed.substringBefore('@')
            val endpoint = trimmed.substringAfter('@')
            val host = sanitizeHost(endpoint.substringBeforeLast(':'))
            val port = endpoint.substringAfterLast(':', "").trim().toIntOrNull()
            if (host.isNotBlank() && port != null && port in 1..65535) {
                val user = if (creds.contains(':')) creds.substringBefore(':') else creds
                val pass = if (creds.contains(':')) creds.substringAfter(':') else ""
                return ParsedProxyInput(
                    protocol = null,
                    host = host,
                    port = port,
                    username = user.trim(),
                    password = pass
                )
            }
        }

        // Check host:port
        if (colonParts.size == 2) {
            val host = sanitizeHost(colonParts[0])
            val port = colonParts[1].trim().toIntOrNull()
            if (host.isNotBlank() && port != null && port in 1..65535) {
                return ParsedProxyInput(
                    protocol = null,
                    host = host,
                    port = port
                )
            }
        }

        return null
    }

    fun sanitizeHost(raw: String): String {
        val cleaned = raw
            .trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("socks5h://")
            .removePrefix("socks5://")
            .removePrefix("socks4://")
            .removePrefix("socks://")
            .substringBefore('/')
            .trim()
        if (cleaned.isEmpty() || cleaned.length > 253) return ""
        val hasInvalidChars = cleaned.any { ch ->
            ch.isWhitespace() || ch.code < 0x20 || ch == '@' || ch == '?' || ch == '#'
        }
        return if (hasInvalidChars) "" else cleaned
    }

    fun isValidPort(port: Int?): Boolean = port != null && port in 1..65535

    private fun ensureSocksAuthenticatorInstalled() {
        if (authenticatorInstalled) return
        synchronized(this) {
            if (authenticatorInstalled) return
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication? {
                    val target = activeSocksAuth.get() ?: return null
                    val matchesEndpoint = requestingPort == target.port &&
                        (requestingHost.equals(target.host, ignoreCase = true) ||
                         requestingSite?.hostAddress.equals(target.host, ignoreCase = true))
                    if (!matchesEndpoint || (requestorType != RequestorType.PROXY &&
                            !requestingProtocol.orEmpty().contains("SOCKS", ignoreCase = true))) return null
                    return PasswordAuthentication(target.username, target.password.toCharArray())
                }
            })
            authenticatorInstalled = true
        }
    }

    @Synchronized
    fun syncSocksAuthenticator(config: SubscriptionProxyConfig) {
        if (config.routingKey != cachedPlayerClientKey) {
            cachedPlayerClient = null
            cachedPlayerClientKey = null
        }
        val cleanHost = sanitizeHost(config.host)
        if (config.isSubscriptionActive &&
            config.protocol == ProxyProtocol.SOCKS &&
            cleanHost.isNotBlank() &&
            isValidPort(config.port) &&
            config.username.isNotBlank()
        ) {
            ensureSocksAuthenticatorInstalled()
            activeSocksAuth.set(
                SocksAuthTarget(
                    host = cleanHost,
                    port = config.port,
                    username = config.username.trim(),
                    password = config.password
                )
            )
        } else {
            activeSocksAuth.set(null)
        }
    }

    fun buildProxiedOkHttpClient(
        protocol: ProxyProtocol,
        host: String,
        port: Int,
        username: String = "",
        password: String = "",
        connectTimeoutSec: Long = 12L,
        readTimeoutSec: Long = 18L
    ): OkHttpClient {
        val cleanHost = sanitizeHost(host)
        require(cleanHost.isNotBlank() && isValidPort(port)) {
            "آدرس یا پورت پروکسی نامعتبر است."
        }
        val proxyType = when (protocol) {
            ProxyProtocol.HTTP -> Proxy.Type.HTTP
            ProxyProtocol.SOCKS -> Proxy.Type.SOCKS
        }
        // createUnresolved avoids DNS lookup on the caller thread; OkHttp resolves on IO threads.
        val proxy = Proxy(proxyType, InetSocketAddress.createUnresolved(cleanHost, port))

        val builder = OkHttpClient.Builder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 12
                }
            )
            .proxy(proxy)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)

        val cleanUser = username.trim()
        if (protocol == ProxyProtocol.HTTP && cleanUser.isNotBlank()) {
            builder.proxyAuthenticator { _, response ->
                if (response.request.header("Proxy-Authorization") != null) {
                    return@proxyAuthenticator null
                }
                val credential = Credentials.basic(cleanUser, password)
                response.request.newBuilder()
                    .header("Proxy-Authorization", credential)
                    .build()
            }
        } else if (protocol == ProxyProtocol.SOCKS && cleanUser.isNotBlank()) {
            ensureSocksAuthenticatorInstalled()
            activeSocksAuth.set(
                SocksAuthTarget(
                    host = cleanHost,
                    port = port,
                    username = cleanUser,
                    password = password
                )
            )
        }

        return builder.build()
    }

    @OptIn(UnstableApi::class)
    fun createMediaDataSourceFactory(
        config: SubscriptionProxyConfig,
        applyProxy: Boolean = true
    ): DataSource.Factory {
        if (!applyProxy || !config.isBroadcastProxyActive) {
            return DefaultHttpDataSource.Factory()
                .setUserAgent(PLAYER_USER_AGENT)
                .setConnectTimeoutMs(12_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(true)
        }

        val key = config.routingKey
        val client = synchronized(this) {
            if (cachedPlayerClientKey == key && cachedPlayerClient != null) {
                cachedPlayerClient!!
            } else {
                syncSocksAuthenticator(config)
                val built = buildProxiedOkHttpClient(
                    protocol = config.protocol,
                    host = config.host,
                    port = config.port,
                    username = config.username,
                    password = config.password,
                    connectTimeoutSec = 14L,
                    readTimeoutSec = 20L
                )
                cachedPlayerClientKey = key
                cachedPlayerClient = built
                built
            }
        }

        return OkHttpDataSource.Factory(client)
            .setUserAgent(PLAYER_USER_AGENT)
    }

    suspend fun testProxyConnection(
        protocol: ProxyProtocol,
        host: String,
        port: Int,
        username: String,
        password: String,
        restoreConfigAfterTest: SubscriptionProxyConfig
    ): ProxyConnectionTestState = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(host)
        if (cleanHost.isBlank()) {
            return@withContext ProxyConnectionTestState(
                isTesting = false,
                isSuccess = false,
                message = "آدرس سرور پروکسی معتبر نیست."
            )
        }
        if (!isValidPort(port)) {
            return@withContext ProxyConnectionTestState(
                isTesting = false,
                isSuccess = false,
                message = "شماره پورت باید بین ۱ تا ۶۵۵۳۵ باشد."
            )
        }

        val probeUrls = listOf(
            "https://clients3.google.com/generate_204",
            "https://www.aparatsport.ir/favicon.ico"
        )
        val startNs = System.nanoTime()

        try {
            val testClient = buildProxiedOkHttpClient(
                protocol = protocol,
                host = cleanHost,
                port = port,
                username = username,
                password = password,
                connectTimeoutSec = 8L,
                readTimeoutSec = 10L
            )

            var lastFailure: Throwable? = null
            for (url in probeUrls) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", PLAYER_USER_AGENT)
                        .get()
                        .build()
                    testClient.newCall(req).execute().use { response ->
                        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        if (response.code == 407) {
                            return@withContext ProxyConnectionTestState(
                                isTesting = false,
                                isSuccess = false,
                                message = "احراز هویت پروکسی ناموفق بود؛ نام کاربری یا رمز عبور را بررسی کن."
                            )
                        }
                        if (response.isSuccessful || response.code in 200..399) {
                            val latencyFa = SportsRepository.toPersianDigits(elapsedMs.toInt())
                            return@withContext ProxyConnectionTestState(
                                isTesting = false,
                                isSuccess = true,
                                latencyMs = elapsedMs,
                                message = "اتصال از طریق ${protocol.shortLabel} برقرار شد · پینگ $latencyFa میلی‌ثانیه"
                            )
                        }
                        lastFailure = IOException("HTTP ${response.code}")
                    }
                } catch (e: Throwable) {
                    lastFailure = e
                }
            }

            val err = lastFailure
            val readableError = when {
                err is SocketTimeoutException -> "پاسخی از پروکسی دریافت نشد (اتمام زمان اتصال)."
                err is UnknownHostException -> "آدرس سرور پروکسی پیدا نشد."
                err is ConnectException -> "اتصال به $cleanHost:$port رد شد؛ آدرس و پورت را بررسی کن."
                err?.message?.contains("SOCKS", ignoreCase = true) == true ->
                    "خطا در برقراری تونل SOCKS5؛ پروتکل یا اطلاعات ورود را بررسی کن."
                err?.message?.contains("407") == true ->
                    "احراز هویت پروکسی ناموفق بود (خطای ۴۰۷)."
                else -> "اتصال از طریق پروکسی برقرار نشد: ${err?.localizedMessage ?: "خطای شبکه"}"
            }
            ProxyConnectionTestState(
                isTesting = false,
                isSuccess = false,
                message = readableError
            )
        } finally {
            syncSocksAuthenticator(restoreConfigAfterTest)
        }
    }
}
