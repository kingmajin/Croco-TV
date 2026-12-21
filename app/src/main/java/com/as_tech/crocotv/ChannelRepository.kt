package com.as_tech.crocotv

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class Channel(
    val id: String,
    val name: String,
    val logo: String?,
    val group: String?,
    val streams: List<StreamSource>
)

data class StreamSource(
    val url: String,
    val userAgent: String? = null,
    val referrer: String? = null
)

data class CatalogState(
    val channels: List<Channel> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null
)

private val Context.channelPreferences by preferencesDataStore(name = "channel_library")

class ChannelRepository private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val favoritesKey = stringSetPreferencesKey("favorites")
    private val recentsKey = stringPreferencesKey("recents")
    private val cacheFile = context.filesDir.resolve("india.m3u")
    private val rawCacheFile = context.filesDir.resolve("india-raw.m3u")
    private val playlistUrl = "https://iptv-org.github.io/iptv/countries/in.m3u"
    private val rawPlaylistUrl = "https://iptv-org.github.io/iptv/raw/in.m3u"

    private val mutableCatalog = MutableStateFlow(CatalogState())
    val catalog: StateFlow<CatalogState> = mutableCatalog
    val favorites = context.channelPreferences.data.map { it[favoritesKey] ?: emptySet() }
    val recents = context.channelPreferences.data.map {
        it[recentsKey].orEmpty().split('\n').filter(String::isNotBlank)
    }

    init {
        scope.launch {
            val cached = withContext(Dispatchers.IO) {
                val primary = if (cacheFile.exists()) parsePlaylist(cacheFile.readText()) else emptyList()
                val alternatives = if (rawCacheFile.exists()) parsePlaylist(rawCacheFile.readText()) else emptyList()
                mergeChannels(primary, alternatives)
            }
            if (cached.isNotEmpty()) mutableCatalog.value = CatalogState(cached, loading = false)
            refresh()
        }
    }

    fun channel(id: String): Channel? = catalog.value.channels.firstOrNull { it.id == id }

    fun refresh() {
        scope.launch {
            try {
                val body = withContext(Dispatchers.IO) { downloadPlaylist(playlistUrl) }
                val parsed = withContext(Dispatchers.Default) { parsePlaylist(body) }
                require(parsed.isNotEmpty()) { "The channel list was empty" }
                val rawBody = try {
                    withContext(Dispatchers.IO) { downloadPlaylist(rawPlaylistUrl) }
                } catch (_: Exception) { null }
                val alternatives = withContext(Dispatchers.IO) {
                    when {
                        rawBody != null -> parsePlaylist(rawBody)
                        rawCacheFile.exists() -> parsePlaylist(rawCacheFile.readText())
                        else -> emptyList()
                    }
                }
                withContext(Dispatchers.IO) {
                    cacheFile.writeText(body)
                    if (rawBody != null) rawCacheFile.writeText(rawBody)
                }
                mutableCatalog.value = CatalogState(
                    mergeChannels(parsed, alternatives), loading = false
                )
            } catch (e: Exception) {
                mutableCatalog.value = mutableCatalog.value.copy(
                    loading = false,
                    error = if (mutableCatalog.value.channels.isEmpty())
                        "Couldn't load channels. Check your connection and retry."
                    else "Couldn't refresh channels. Showing the saved list."
                )
            }
        }
    }

    private fun downloadPlaylist(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "CrocoTV/1.0")
        }
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        scope.launch {
            context.channelPreferences.edit { prefs ->
                val next = (prefs[favoritesKey] ?: emptySet()).toMutableSet()
                if (favorite) next.add(id) else next.remove(id)
                prefs[favoritesKey] = next
            }
        }
    }

    fun markWatched(id: String) {
        scope.launch {
            context.channelPreferences.edit { prefs ->
                val existing = prefs[recentsKey].orEmpty().split('\n').filter(String::isNotBlank)
                prefs[recentsKey] = (listOf(id) + existing.filterNot { it == id })
                    .take(30).joinToString("\n")
            }
        }
    }

    companion object {
        @Volatile private var instance: ChannelRepository? = null

        fun get(context: Context): ChannelRepository = instance ?: synchronized(this) {
            instance ?: ChannelRepository(context.applicationContext).also { instance = it }
        }

        private fun mergeChannels(primary: List<Channel>, alternatives: List<Channel>): List<Channel> {
            val byId = alternatives.associateBy { it.id }
            return primary.map { channel ->
                val extraStreams = byId[channel.id]?.streams.orEmpty()
                channel.copy(streams = (channel.streams + extraStreams).distinctBy { it.url })
            }
        }

        internal fun parsePlaylist(source: String): List<Channel> {
            val attributes = Regex("([\\w-]+)=\"([^\"]*)\"")
            val channels = linkedMapOf<String, Channel>()
            var info: String? = null
            var userAgent: String? = null
            var referrer: String? = null
            source.lineSequence().forEach { raw ->
                val line = raw.trim()
                when {
                    line.startsWith("#EXTINF:") -> {
                        info = line
                        userAgent = null
                        referrer = null
                    }
                    line.startsWith("#EXTVLCOPT:http-user-agent=") ->
                        userAgent = line.substringAfter('=')
                    line.startsWith("#EXTVLCOPT:http-referrer=") ->
                        referrer = line.substringAfter('=')
                    line.startsWith("http://") || line.startsWith("https://") -> {
                        val meta = info ?: return@forEach
                        info = null
                        val stream = StreamSource(line, userAgent, referrer)
                        val values = attributes.findAll(meta).associate { it.groupValues[1] to it.groupValues[2] }
                        val name = meta.substringAfterLast(',', "").trim()
                            .ifBlank { values["tvg-id"].orEmpty() }
                        if (name.isBlank()) return@forEach
                        val id = values["tvg-id"]?.takeIf(String::isNotBlank)
                            ?: "${name.lowercase()}-${line.hashCode()}"
                        val previous = channels[id]
                        channels[id] = if (previous == null) {
                            Channel(id, name, values["tvg-logo"].orEmpty().ifBlank { null },
                                values["group-title"].orEmpty().ifBlank { null }, listOf(stream))
                        } else {
                            previous.copy(streams = (previous.streams + stream).distinctBy { it.url })
                        }
                    }
                }
            }
            return channels.values.sortedBy { it.name.lowercase() }
        }
    }
}
