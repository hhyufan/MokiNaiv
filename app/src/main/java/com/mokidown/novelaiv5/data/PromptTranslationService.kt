package com.mokidown.novelaiv5.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.LruCache
import com.mokidown.novelaiv5.parser.PromptBilingual
import com.mokidown.novelaiv5.parser.PromptLanguage
import com.mokidown.novelaiv5.parser.TranslationQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
internal enum class TranslationProvider(val label: String) {
    GOOGLE_FREE("Google 免费翻译"),
    GOOGLE_COMPATIBLE("Google v2 兼容"),
    CHAT_COMPATIBLE("OpenAI 兼容"),
}

@Serializable
internal data class TranslationSettings(
    val provider: TranslationProvider = TranslationProvider.GOOGLE_FREE,
    val endpoint: String = "",
    val model: String = "",
    val apiKey: String = "",
)

internal class PromptTranslationService(context: Context) {
    private val storage = AtomicFile(File(context.noBackupFilesDir, "translation-settings"))
    private val credentialLock = Mutex()
    private val googleWebLock = Mutex()
    private val cache = LruCache<TranslationQuery, String>(1200)
    private val _configuration = MutableStateFlow(TranslationSettings())
    val configuration = _configuration.asStateFlow()
    private var loaded = false
    private val offline = GoogleOfflineTranslation()
    val googleModel = offline.state
    private val connectivity = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
    private val _network = MutableStateFlow(
        connectivity.activeNetwork?.let { connection ->
            connectivity.getNetworkCapabilities(connection)?.let { networkState(connection, it) }
        },
    )
    val network = _network.asStateFlow()
    private var rateLimit: WebRateLimit? = null
    private var automaticDownloadNetwork: Network? = null

    init {
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                _network.value = networkState(network, capabilities)
            }

            override fun onLost(network: Network) {
                _network.value?.takeIf { it.connection == network }?.let { _network.compareAndSet(it, null) }
            }
        })
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        credentialLock.withLock {
            if (loaded) return@withLock
            loaded = true
            _configuration.value = runCatching {
                val bytes = storage.readFully()
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
                Json.decodeFromString<TranslationSettings>(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString())
            }.getOrDefault(TranslationSettings())
        }
    }

    suspend fun save(settings: TranslationSettings) = withContext(Dispatchers.IO) {
        credentialLock.withLock {
            if (settings.provider == TranslationProvider.GOOGLE_FREE) {
                storage.delete()
            } else {
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey())
                check(cipher.iv.size == IV_BYTES)
                val bytes = cipher.iv + cipher.doFinal(Json.encodeToString(settings).toByteArray())
                val output = storage.startWrite()
                try {
                    output.write(bytes)
                    storage.finishWrite(output)
                } catch (error: Exception) {
                    storage.failWrite(output)
                    throw error
                }
            }
            loaded = true
            cache.evictAll()
            _configuration.value = settings
        }
    }

    fun cached(queries: Collection<TranslationQuery>): Map<TranslationQuery, String> =
        queries.mapNotNull { query -> resolve(query)?.let { query to it } }.toMap()

    fun downloadGoogleModel() = offline.download(wifiOnly = false)

    suspend fun fill(queries: Collection<TranslationQuery>) = withContext(Dispatchers.IO) {
        val settings = configuration.value
        val missing = queries.distinct().filter { resolve(it) == null }
        if (missing.isEmpty()) return@withContext
        if (settings.provider == TranslationProvider.GOOGLE_FREE) {
            fillGoogle(settings, missing)
            return@withContext
        }
        fillBatches(settings, missing) { language, batch ->
            GoogleTranslationClient.translate(settings, language, batch)
        }
    }

    private suspend fun fillGoogle(settings: TranslationSettings, missing: List<TranslationQuery>) {
        var offlineFailure: Exception? = null
        if (googleModel.value == GoogleModelState.Ready) {
            try {
                fillBatches(settings, missing, translate = offline::translate)
                return
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                offlineFailure = error
            }
        }
        val connection = network.value ?: throw (offlineFailure ?: TranslationNetworkException())
        googleWebLock.withLock {
            val remaining = missing.filter { resolve(it) == null }
            if (remaining.isEmpty() || configuration.value != settings) return
            try {
                val limit = rateLimit
                if (limit?.network == connection.connection && SystemClock.elapsedRealtime() < limit.retryAt) {
                    throw limit.failure
                }
                fillBatches(settings, remaining, web = true) { language, batch ->
                    try {
                        translateWebWithRetry { GoogleTranslationClient.translate(settings, language, batch) }
                    } catch (error: GoogleTranslationException) {
                        if (error.status == 429) {
                            val retryAt = SystemClock.elapsedRealtime() + (error.retryAfterMillis ?: 60_000).coerceAtLeast(5_000)
                            rateLimit = WebRateLimit(connection.connection, retryAt, error)
                        }
                        throw error
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connection.wifi && automaticDownloadNetwork != connection.connection) {
                    automaticDownloadNetwork = connection.connection
                    offline.download(wifiOnly = true)
                }
                throw error
            }
        }
    }

    private suspend fun translateWebWithRetry(request: () -> List<String>): List<String> {
        try {
            return request()
        } catch (error: IOException) {
            val status = (error as? GoogleTranslationException)?.status
            if (error !is SocketTimeoutException && status?.let { it in 500..599 } != true) throw error
            delay(800)
            return request()
        }
    }

    private suspend fun fillBatches(
        settings: TranslationSettings,
        missing: List<TranslationQuery>,
        web: Boolean = false,
        translate: suspend (PromptLanguage, List<String>) -> List<String>,
    ) {
        for ((language, group) in missing.groupBy { it.target }) {
            for (batch in GoogleTranslationClient.batches(group.map { it.text }, web)) {
                currentCoroutineContext().ensureActive()
                val translated = translate(language, batch)
                currentCoroutineContext().ensureActive()
                if (configuration.value != settings) return
                batch.zip(translated).forEach { (text, result) ->
                    cache.put(TranslationQuery(text, language), result)
                }
            }
        }
    }

    private fun resolve(query: TranslationQuery): String? = PromptBilingual.lookup(query) ?: cache.get(query)

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val KEY_ALIAS = "mokinaiv-google-translation"

        fun networkState(network: Network, capabilities: NetworkCapabilities): TranslationNetwork? =
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                TranslationNetwork(network, capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
            } else null
    }

    private data class WebRateLimit(val network: Network, val retryAt: Long, val failure: GoogleTranslationException)
}

internal data class TranslationNetwork(val connection: Network, val wifi: Boolean)
internal class TranslationNetworkException : IOException()
