package com.okbk.duallive

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

const val DEMO_STREAM_PICTURE = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_ts/master.m3u8"
const val DEMO_STREAM_COMMENTARY = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
const val BASE_LIVE_OFFSET_MS = 6000L

enum class Slot(val title: String, val subtitle: String) {
    PICTURE("画面", "官方 / 主画面直播流"),
    COMMENTARY("解说", "主播解说直播流")
}

enum class Screen { HOME, PLAYER, SETTINGS }

enum class DanmakuDisplayMode { PRIMARY_ONLY, ACROSS, INDEPENDENT, SHARED }

data class AppSettings(
    val danmakuDefaultOn: Boolean = true,
    val preferredQuality: String = "AUTO",
    val tapToHideOverlays: Boolean = true,
    /** 弹幕字号（sp），12–30，默认沿用原来的 17sp。 */
    val danmakuSizeSp: Float = 17f,
    /** 弹幕不透明度，0.20–1.00。 */
    val danmakuOpacity: Float = 1f,
    /** 弹幕可出现的画面高度占比，0.10–1.00；从画面上方开始计算。 */
    val danmakuAreaFraction: Float = 1f,
    /** 弹幕滚动速度倍率，0.5×–2.0×（0.25 步进），默认 1.0×（中）。 */
    val danmakuSpeed: Float = 1f,
    /** 弹幕显示密度，0.10–1.00（5% 步进），按消息稳定抽样；默认 100% 全部显示。 */
    val danmakuDensity: Float = 1f,
    /** 最大弹幕行数；0 表示不限（按可用高度自动排满），1–8 为轨道上限。 */
    val danmakuMaxLines: Int = 0,
    /** 屏蔽关键词原文，空格/逗号/顿号分隔；空字符串表示不屏蔽。 */
    val danmakuBlockKeywords: String = "",
    val danmakuDisplayMode: DanmakuDisplayMode = DanmakuDisplayMode.PRIMARY_ONLY
)

data class PaneState(
    val input: String = "",
    val resolvedTitle: String? = null,
    val sourceLabel: String? = null,
    val isPreparing: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val error: String? = null,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val delaySec: Float = 0f,
    val isHls: Boolean = false,
    val qualities: List<StreamQuality> = emptyList(),
    val selectedQualityId: String? = null,
    val selectedQualityLabel: String? = null,
    val requestedQualityId: String? = null
)

data class AppUiState(
    val screen: Screen = Screen.HOME,
    val picture: PaneState = PaneState(),
    val commentary: PaneState = PaneState(),
    /** 解说间只有在用户主动添加/切换后才会载入并占用分屏。 */
    val commentaryActive: Boolean = false,
    /** 当前弹幕来自哪个直播间；与画面由哪一路显示无关。 */
    val danmakuSource: Slot = Slot.PICTURE,
    val homeError: String? = null,
    val danmakuEnabled: Boolean = true,
    val danmakuStatus: String = "",
    val danmakuCount: Int = 0,
    val alignmentBusy: Boolean = false,
    val alignmentStatus: String = "",
    val alignmentProgress: Int = 0,
    val pictureKind: String = "",
    val commentaryKind: String = "",
    val favorites: List<FavoriteRoom> = emptyList(),
    val favoriteMetadataRefreshing: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val pipMode: Boolean = false,
    val pipSlot: Slot = Slot.PICTURE,
    val overlaysHidden: Boolean = false,
    val accounts: Map<AccountPlatform, AccountUiState> = emptyMap(),
    val accountLogin: AccountLoginUi? = null
)

class LiveViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("duallive_prefs", Context.MODE_PRIVATE)
    private val accountStore = AccountStore(app)
    private val accountSessions = LinkedHashMap<AccountPlatform, StoredAccount>()
    @Volatile private var mediaAccountCookies: Map<AccountPlatform, String> = emptyMap()
    private var accountLoginPreparing = false
    private val _ui = MutableStateFlow(AppUiState())
    val ui: StateFlow<AppUiState> = _ui.asStateFlow()

    private val players: Map<Slot, ExoPlayer>
    private val resolveJobs = mutableMapOf<Slot, Job>()
    private val resolvedStreams = mutableMapOf<Slot, ResolvedStream>()
    private val favoriteMetadataCache = LinkedHashMap<String, RoomMetadata>(64, 0.75f, true)
    private val pendingFavoriteMetadata = linkedSetOf<String>()
    private var favoriteMetadataJob: Job? = null
    private val slotDanmaku = Slot.entries.associateWith { MutableStateFlow<List<DanmakuMessage>>(emptyList()) }
    val pictureDanmakuMessages: StateFlow<List<DanmakuMessage>> = slotDanmaku.getValue(Slot.PICTURE).asStateFlow()
    val commentaryDanmakuMessages: StateFlow<List<DanmakuMessage>> = slotDanmaku.getValue(Slot.COMMENTARY).asStateFlow()
    private val _danmaku = MutableStateFlow<List<DanmakuMessage>>(emptyList())
    val danmakuMessages: StateFlow<List<DanmakuMessage>> = _danmaku.asStateFlow()
    // Room clients invoke callbacks off-main; all feed state is read and written on main.
    private var nextFeedId = 0L
    private class DanmakuFeed(val deliveryJob: Job, val id: Long) {
        var client: DanmakuClient? = null
        var status: String = ""
        var count: Int = 0
    }

    private val danmakuFeeds = mutableMapOf<Slot, DanmakuFeed>()
    private var nextDanmakuMessageId = 0L
    private val playerViews = mutableMapOf<Slot, WeakReference<PlayerView>>()
    private var alignmentJob: Job? = null
    private var speedRestoreJob: Job? = null

    private val mediaHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request()
            val builder = request.newBuilder().header("User-Agent", DESKTOP_UA)
            val host = request.url.host.lowercase()
            when {
                host.contains("bilibili") || host.contains("hdslb") || host.contains("bilivideo") || host.contains("biliapi") -> {
                    builder.header("Referer", "https://live.bilibili.com/").header("Origin", "https://live.bilibili.com")
                    mediaAccountCookies[AccountPlatform.BILIBILI]?.let { builder.header("Cookie", it) }
                }
                host.contains("huya") || host.contains("huyacdn") || host.contains("smtcdns") || host.contains("msstatic") -> {
                    builder.header("Referer", "https://www.huya.com/")
                    mediaAccountCookies[AccountPlatform.HUYA]?.let { builder.header("Cookie", it) }
                }
                host.contains("douyin") || host.contains("douyincdn") || host.contains("douyinliving") || host.contains("livehwc") || host.contains("bytedance") -> {
                    builder.header("Referer", "https://live.douyin.com/")
                }
                host.contains("douyu") || host.contains("douyucdn") || host.contains("edgesrv") -> {
                    builder.header("Referer", "https://www.douyu.com/")
                    mediaAccountCookies[AccountPlatform.DOUYU]?.let { builder.header("Cookie", it) }
                }
            }
            chain.proceed(builder.build())
        }
        .build()

    init {
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(mediaHttpClient)
        players = Slot.entries.associateWith { slot ->
            ExoPlayer.Builder(app)
                .setMediaSourceFactory(DefaultMediaSourceFactory(app).setDataSourceFactory(dataSourceFactory))
                .build()
                .apply {
                    // false: both players may output audio at the same time.
                    setAudioAttributes(audioAttrs, false)
                    setHandleAudioBecomingNoisy(true)
                    volume = prefs.getFloat("volume_" + slot.name, 1f)
                    addListener(playerListener(slot))
                }
        }

        accountStore.loadAll().forEach { (platform, account) -> accountSessions[platform] = account }
        syncMediaAccountCookies()
        // Drop any plaintext WebView cookies that a previous process may have left mid-login.
        AccountWeb.clearAllCookies()
        _ui.value = AppUiState(
            picture = loadPaneState(Slot.PICTURE),
            commentary = loadPaneState(Slot.COMMENTARY),
            favorites = loadFavorites(),
            settings = loadSettings(),
            accounts = buildAccountUi()
        )
        refreshFavoriteMetadata()
    }

    private fun syncMediaAccountCookies() {
        mediaAccountCookies = accountSessions.mapValues { it.value.cookies }
    }

    private fun buildAccountUi(): Map<AccountPlatform, AccountUiState> =
        AccountPlatform.entries.associateWith { platform ->
            val stored = accountSessions[platform]
            AccountUiState(
                platform = platform,
                loggedIn = stored != null,
                displayName = stored?.displayName,
                savedAt = stored?.savedAt ?: 0L
            )
        }

    private fun resolverAccountCookies(): Map<Platform, String> =
        accountSessions.mapKeys { it.key.toPlatform() }.mapValues { it.value.cookies }

    private fun loadPaneState(slot: Slot): PaneState = PaneState(
        input = prefs.getString("input_" + slot.name, "") ?: "",
        volume = prefs.getFloat("volume_" + slot.name, 1f).coerceIn(0f, 1f),
        muted = prefs.getBoolean("muted_" + slot.name, false),
        delaySec = prefs.getFloat("delay_" + slot.name, 0f).coerceIn(0f, 60f)
    )

    fun playerFor(slot: Slot): ExoPlayer = players.getValue(slot)

    private fun paneOf(slot: Slot): PaneState =
        if (slot == Slot.PICTURE) _ui.value.picture else _ui.value.commentary

    private fun updatePane(slot: Slot, transform: (PaneState) -> PaneState) {
        _ui.update { state ->
            if (slot == Slot.PICTURE) state.copy(picture = transform(state.picture))
            else state.copy(commentary = transform(state.commentary))
        }
    }

    private fun playerListener(slot: Slot): Player.Listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePane(slot) { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updatePane(slot) { p ->
                val settled = playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE
                p.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isPreparing = if (settled) false else p.isPreparing
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            updatePane(slot) { p ->
                p.copy(
                    isPreparing = false,
                    isBuffering = false,
                    isPlaying = false,
                    error = friendlyPlaybackError(error)
                )
            }
        }
    }

    private fun friendlyPlaybackError(error: PlaybackException): String {
        val raw = (error.cause?.message ?: error.message ?: error.errorCodeName)
            .replace("\n", " ")
            .replace("\r", " ")
            .trim()
        val short = if (raw.length > 140) raw.take(140) + "…" else raw
        return "播放失败：" + short
    }

    fun setInput(slot: Slot, text: String) {
        updatePane(slot) { it.copy(input = text, requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        if (_ui.value.homeError != null) _ui.update { it.copy(homeError = null) }
    }

    fun clearInputs() {
        updatePane(Slot.PICTURE) { it.copy(input = "", requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        updatePane(Slot.COMMENTARY) { it.copy(input = "", requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        prefs.edit().remove("input_PICTURE").remove("input_COMMENTARY").apply()
        _ui.update { it.copy(homeError = null, pictureKind = "BILIBILI", commentaryKind = "BILIBILI") }
    }

    /** Remembers the platform chip selected in the UI, so it survives clearing inputs and configuration changes. */
    fun setSourceKind(slot: Slot, kind: String) {
        _ui.update { if (slot == Slot.PICTURE) it.copy(pictureKind = kind) else it.copy(commentaryKind = kind) }
    }

    // ---------------- Favorites ----------------

    private data class FavoriteDraft(val id: String, val platform: String, val room: String, val label: String)

    private fun loadFavorites(): List<FavoriteRoom> = FavoriteJson.decode(prefs.getString("favorites_json", "").orEmpty())

    private fun saveFavorites(list: List<FavoriteRoom>) {
        prefs.edit().putString("favorites_json", FavoriteJson.encode(list)).apply()
    }

    private fun kindOf(slot: Slot): String = if (slot == Slot.PICTURE) _ui.value.pictureKind else _ui.value.commentaryKind

    private fun platformLabel(platform: String): String = when (platform) {
        "BILIBILI" -> "B站"
        "DOUYU" -> "斗鱼"
        "HUYA" -> "虎牙"
        "DOUYIN" -> "抖音"
        else -> "直链"
    }

    private fun draftFrom(input: String, kind: String): FavoriteDraft? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        var room = raw
        val platform: String = when {
            lower.startsWith("douyu:") -> { room = raw.substringAfter(":"); "DOUYU" }
            lower.startsWith("huya:") -> { room = raw.substringAfter(":"); "HUYA" }
            lower.startsWith("douyin:") -> { room = raw.substringAfter(":"); "DOUYIN" }
            lower.startsWith("bilibili:") -> { room = raw.substringAfter(":"); "BILIBILI" }
            lower.contains("douyu.com") || lower.contains("douyu.tv") -> "DOUYU"
            lower.contains("huya.com") -> "HUYA"
            lower.contains("douyin.com") || lower.contains("iesdouyin.com") -> "DOUYIN"
            lower.contains("live.bilibili.com") || lower.contains("b23.tv") || lower.contains("bili2233.cn") -> "BILIBILI"
            lower.startsWith("http://") || lower.startsWith("https://") -> "DIRECT"
            raw.all { it.isDigit() } -> "BILIBILI"
            else -> kind.ifBlank { "BILIBILI" }
        }
        room = room.trim()
        if (room.isEmpty()) return null
        return FavoriteDraft(platform + ":" + room, platform, room, favoriteFallbackLabel(room))
    }

    private fun draftForSlot(slot: Slot): FavoriteDraft? = draftFrom(paneOf(slot).input, kindOf(slot))

    /** Returns the favorite id of the source currently entered in this slot, if any. */
    fun favoriteIdFor(slot: Slot): String? = draftForSlot(slot)?.id

    fun toggleFavorite(slot: Slot) {
        val pane = paneOf(slot)
        toggleFavoriteDraft(pane.input, kindOf(slot))
    }

    fun isFavoriteDraft(input: String, kind: String): Boolean {
        val draft = draftFrom(input, kind) ?: return false
        return _ui.value.favorites.any { it.id == draft.id }
    }

    /** 收藏/取消收藏一个尚未载入的地址草稿（用于“添加解说直播间”对话框）。 */
    fun toggleFavoriteDraft(input: String, kind: String) {
        val draft = draftFrom(input, kind) ?: return
        val current = _ui.value.favorites
        if (current.any { it.id == draft.id }) {
            removeFavorite(draft.id)
            return
        }
        val favorite = FavoriteRoom(draft.id, draft.platform, draft.room, draft.label).let { room ->
            favoriteMetadataCache[room.id]?.let(room::withMetadata) ?: room
        }
        val next = current + favorite
        saveFavorites(next)
        _ui.update { it.copy(favorites = next) }
        queueFavoriteMetadata(listOf(favorite))
    }

    fun removeFavorite(id: String) {
        pendingFavoriteMetadata.remove(id)
        val next = _ui.value.favorites.filter { it.id != id }
        saveFavorites(next)
        _ui.update { it.copy(favorites = next) }
    }

    fun applyFavorite(favorite: FavoriteRoom, slot: Slot) {
        val prefix = when (favorite.platform) {
            "DOUYU" -> "douyu:"
            "HUYA" -> "huya:"
            "DOUYIN" -> "douyin:"
            else -> ""
        }
        val canonical = if (prefix.isEmpty() || favorite.room.startsWith("http", true) || favorite.room.startsWith(prefix)) favorite.room else prefix + favorite.room
        updatePane(slot) { it.copy(input = canonical, requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        _ui.update {
            if (slot == Slot.PICTURE) it.copy(pictureKind = favorite.platform, homeError = null)
            else it.copy(commentaryKind = favorite.platform, homeError = null)
        }
    }

    private fun updateFavoriteMetadata(id: String, metadata: RoomMetadata) {
        if (metadata.streamerName == null && metadata.streamTitle == null) return
        val previous = favoriteMetadataCache[id]
        favoriteMetadataCache[id] = RoomMetadata(metadata.streamerName ?: previous?.streamerName,
            metadata.streamTitle ?: previous?.streamTitle)
        if (favoriteMetadataCache.size > 64) favoriteMetadataCache.remove(favoriteMetadataCache.entries.first().key)
        val current = _ui.value.favorites
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = current[idx]
        val updated = old.withMetadata(metadata)
        if (old == updated) return
        val next = current.toMutableList()
        next[idx] = updated
        saveFavorites(next)
        _ui.update { it.copy(favorites = next) }
    }

    /** Retry name lookup without starting playback; previously cached names remain usable offline. */
    fun refreshFavoriteMetadata() = queueFavoriteMetadata(_ui.value.favorites)

    private fun queueFavoriteMetadata(favorites: List<FavoriteRoom>) {
        for (favorite in favorites) {
            if (favorite.streamerName == null && Platform.entries.any { it != Platform.DIRECT && it.name == favorite.platform }) {
                pendingFavoriteMetadata.add(favorite.id)
            }
        }
        if (pendingFavoriteMetadata.isEmpty() || favoriteMetadataJob?.isActive == true) return
        favoriteMetadataJob = viewModelScope.launch {
            _ui.update { it.copy(favoriteMetadataRefreshing = true) }
            try {
                while (pendingFavoriteMetadata.isNotEmpty()) {
                    val id = pendingFavoriteMetadata.first()
                    pendingFavoriteMetadata.remove(id)
                    val favorite = _ui.value.favorites.firstOrNull { it.id == id && it.streamerName == null } ?: continue
                    val metadata = try {
                        StreamResolver.resolveRoomMetadata(favorite, resolverAccountCookies())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        continue // Keep the saved room and any old metadata on failure.
                    }
                    val latest = _ui.value.favorites.firstOrNull { it.id == id } ?: continue
                    // A playback resolve may have arrived while the background request was in flight.
                    updateFavoriteMetadata(id, RoomMetadata(
                        metadata.streamerName.takeIf { latest.streamerName == favorite.streamerName },
                        metadata.streamTitle.takeIf { latest.streamTitle == favorite.streamTitle }
                    ))
                }
            } finally {
                _ui.update { it.copy(favoriteMetadataRefreshing = false) }
            }
        }
    }

    fun startWatching() {
        val state = _ui.value
        val primary = when {
            state.picture.input.isNotBlank() -> Slot.PICTURE
            state.commentary.input.isNotBlank() -> Slot.COMMENTARY
            else -> null
        }
        if (primary == null) {
            _ui.update { it.copy(homeError = "先填一个直播间：m3u8 / flv 直链，或 B站 / 斗鱼 / 虎牙 / 抖音直播间链接。") }
            return
        }
        prefs.edit()
            .putString("input_PICTURE", state.picture.input.trim())
            .putString("input_COMMENTARY", state.commentary.input.trim())
            .apply()
        cancelAlignment()
        stopDanmaku()
        stopSlot(Slot.PICTURE)
        stopSlot(Slot.COMMENTARY)
        updatePane(Slot.PICTURE) { it.copy(requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        updatePane(Slot.COMMENTARY) { it.copy(requestedQualityId = null, qualities = emptyList(), selectedQualityId = null, selectedQualityLabel = null) }
        _ui.update {
            it.copy(
                screen = Screen.PLAYER,
                homeError = null,
                overlaysHidden = false,
                danmakuEnabled = it.settings.danmakuDefaultOn,
                commentaryActive = primary == Slot.COMMENTARY,
                danmakuSource = primary
            )
        }
        // 先只载入主直播间；解说间要等用户点击“添加解说”后才载入。
        loadPane(primary)
    }

    /**
     * 在播放页按需添加或切换解说直播间。主画面继续播放，不被重新载入。
     * 首次添加时默认把弹幕切到解说间，于是主画面会飘解说间的弹幕。
     */
    fun addCommentary(rawInput: String, kind: String) {
        val canonical = rawInput.trim()
        if (canonical.isBlank()) return
        cancelAlignment()
        prefs.edit().putString("input_COMMENTARY", canonical).apply()
        updatePane(Slot.COMMENTARY) {
            it.copy(
                input = canonical,
                requestedQualityId = null,
                qualities = emptyList(),
                selectedQualityId = null,
                selectedQualityLabel = null
            )
        }
        val wasActive = _ui.value.commentaryActive
        _ui.update {
            it.copy(
                commentaryKind = kind,
                commentaryActive = true,
                danmakuSource = if (wasActive) it.danmakuSource else Slot.COMMENTARY,
                overlaysHidden = false
            )
        }
        loadPane(Slot.COMMENTARY)
    }

    /** 关闭解说分屏，保留已填写的解说地址，方便以后一键再添加。 */
    fun removeCommentary() {
        cancelAlignment()
        _ui.update { it.copy(commentaryActive = false, danmakuSource = Slot.PICTURE) }
        stopSlot(Slot.COMMENTARY)
        syncDanmakuFeeds()
    }

    /** 切换共用弹幕来自哪个直播间；不改动独立弹幕的两路，也不动播放器。 */
    fun selectDanmakuSource(slot: Slot) {
        val state = _ui.value
        if (slot == state.danmakuSource) return
        if (slot == Slot.COMMENTARY && !state.commentaryActive) return
        _ui.update { it.copy(danmakuSource = slot) }
        syncDanmakuFeeds()
    }

    // ---------------- Settings & per-room quality ----------------

    private fun loadSettings(): AppSettings = AppSettings(
        danmakuDefaultOn = prefs.getBoolean("setting_danmaku_default", true),
        preferredQuality = prefs.getString("setting_preferred_quality", "AUTO") ?: "AUTO",
        tapToHideOverlays = prefs.getBoolean("setting_tap_hide", true),
        danmakuSizeSp = prefs.getFloat("setting_danmaku_size_sp", 17f).coerceIn(12f, 30f),
        danmakuOpacity = prefs.getFloat("setting_danmaku_opacity", 1f).coerceIn(0.20f, 1f),
        danmakuAreaFraction = prefs.getFloat("setting_danmaku_area", 1f).coerceIn(0.10f, 1f),
        danmakuSpeed = snapDanmakuSpeed(prefs.getFloat("setting_danmaku_speed", 1f)),
        danmakuDensity = (prefs.getFloat("setting_danmaku_density", 1f).coerceIn(0.10f, 1f) * 100f).roundToInt() / 100f,
        danmakuMaxLines = prefs.getInt("setting_danmaku_max_lines", 0).coerceIn(0, 8),
        danmakuBlockKeywords = (prefs.getString("setting_danmaku_block_keywords", "") ?: "").take(200),
        danmakuDisplayMode = prefs.getString("setting_danmaku_display_mode", null).let { stored ->
            DanmakuDisplayMode.entries.firstOrNull { it.name == stored } ?: DanmakuDisplayMode.PRIMARY_ONLY
        }
    )

    private fun snapDanmakuSpeed(value: Float): Float = (value.coerceIn(0.5f, 2f) * 4f).roundToInt() / 4f

    // ---------------- Platform accounts ----------------

    /**
     * Opens the official web login for a platform. A previously stored session stays intact until
     * the new login succeeds, so cancelling a switch ("切换") keeps the old account signed in.
     */
    fun startAccountLogin(platform: AccountPlatform) {
        if (_ui.value.accountLogin != null || accountLoginPreparing) return
        accountLoginPreparing = true
        // Only show the WebView after its plaintext cookie jar is empty, so a previous session
        // cannot silently auto-login while the user intended to switch accounts.
        AccountWeb.clearAllCookies {
            accountLoginPreparing = false
            _ui.update { state ->
                if (state.accountLogin != null) state
                else state.copy(accountLogin = AccountLoginUi(platform = platform))
            }
        }
    }

    /** Polled by the login overlay; cookies stay inside the WebView/Keystore path and never enter UI state. */
    fun pollAccountLogin() {
        val login = _ui.value.accountLogin ?: return
        if (login.loggedIn || login.saving || login.failed) return
        val cookies = AccountWeb.collectCookies(login.platform)
        if (!AccountCookies.isLoggedIn(login.platform, cookies)) return
        _ui.update { state ->
            val current = state.accountLogin
            if (current == null || current.platform != login.platform) state
            else state.copy(accountLogin = current.copy(saving = true, statusText = "检测到登录成功，正在加密保存会话…"))
        }
        val displayName = AccountCookies.displayName(login.platform, cookies)
        val saved = accountStore.save(login.platform, cookies, displayName)
        if (saved) {
            accountSessions[login.platform] = StoredAccount(login.platform, cookies, displayName, System.currentTimeMillis())
            syncMediaAccountCookies()
            // Do not leave a plaintext second copy in WebView's cookie jar.
            AccountWeb.clearAllCookies()
        }
        _ui.update { state ->
            val current = state.accountLogin
            if (current == null || current.platform != login.platform) state
            else state.copy(
                accounts = buildAccountUi(),
                accountLogin = if (saved) current.copy(
                    loggedIn = true,
                    saving = false,
                    failed = false,
                    statusText = "登录成功，高清画质已解锁。点击右上角“完成”返回设置。"
                ) else current.copy(
                    saving = false,
                    failed = true,
                    statusText = "登录成功，但本机加密保存失败。请关闭后重试。"
                )
            )
        }
    }

    fun closeAccountLogin() {
        val login = _ui.value.accountLogin ?: return
        if (!login.loggedIn && !login.failed) pollAccountLogin()
        AccountWeb.clearAllCookies()
        _ui.update { it.copy(accountLogin = null) }
    }

    fun logoutAccount(platform: AccountPlatform) {
        accountSessions.remove(platform)
        accountStore.clear(platform)
        syncMediaAccountCookies()
        AccountWeb.clearAllCookies()
        _ui.update { state ->
            state.copy(
                accounts = buildAccountUi(),
                accountLogin = if (state.accountLogin?.platform == platform) null else state.accountLogin
            )
        }
    }

    fun goSettings() {
        cancelAlignment()
        pauseAll()
        cancelPaneLoads()
        stopDanmaku()
        _ui.update { it.copy(screen = Screen.SETTINGS, overlaysHidden = false) }
    }

    /** Remembers which pane the PiP window should show (called just before entering PiP). */
    fun preparePip(slot: Slot) {
        _ui.update { it.copy(pipSlot = slot) }
    }

    fun setPipMode(enabled: Boolean) {
        _ui.update { it.copy(pipMode = enabled) }
    }

    fun setPreferredQuality(key: String) {
        if (key != "AUTO" && key != "MEDIUM" && key != "LOW") return
        prefs.edit().putString("setting_preferred_quality", key).apply()
        _ui.update { it.copy(settings = it.settings.copy(preferredQuality = key)) }
    }

    fun setDanmakuDefault(enabled: Boolean) {
        prefs.edit().putBoolean("setting_danmaku_default", enabled).apply()
        _ui.update {
            it.copy(
                danmakuEnabled = enabled,
                settings = it.settings.copy(danmakuDefaultOn = enabled)
            )
        }
    }

    fun setDanmakuDisplayMode(mode: DanmakuDisplayMode) {
        if (_ui.value.settings.danmakuDisplayMode == mode) return
        prefs.edit().putString("setting_danmaku_display_mode", mode.name).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuDisplayMode = mode)) }
        syncDanmakuFeeds()
    }

    fun setTapToHideOverlays(enabled: Boolean) {
        prefs.edit().putBoolean("setting_tap_hide", enabled).apply()
        _ui.update { it.copy(settings = it.settings.copy(tapToHideOverlays = enabled), overlaysHidden = if (enabled) it.overlaysHidden else false) }
    }

    fun setDanmakuSize(sizeSp: Float) {
        val value = sizeSp.coerceIn(12f, 30f).roundToInt().toFloat()
        prefs.edit().putFloat("setting_danmaku_size_sp", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuSizeSp = value)) }
    }

    fun setDanmakuOpacity(opacity: Float) {
        val value = (opacity.coerceIn(0.20f, 1f) * 100f).roundToInt() / 100f
        prefs.edit().putFloat("setting_danmaku_opacity", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuOpacity = value)) }
    }

    fun setDanmakuAreaFraction(fraction: Float) {
        val value = (fraction.coerceIn(0.10f, 1f) * 100f).roundToInt() / 100f
        prefs.edit().putFloat("setting_danmaku_area", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuAreaFraction = value)) }
    }

    fun setDanmakuSpeed(speed: Float) {
        val value = snapDanmakuSpeed(speed)
        prefs.edit().putFloat("setting_danmaku_speed", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuSpeed = value)) }
    }

    fun setDanmakuDensity(density: Float) {
        val value = (density.coerceIn(0.10f, 1f) * 100f).roundToInt() / 100f
        prefs.edit().putFloat("setting_danmaku_density", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuDensity = value)) }
    }

    fun setDanmakuMaxLines(lines: Int) {
        val value = lines.coerceIn(0, 8)
        prefs.edit().putInt("setting_danmaku_max_lines", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuMaxLines = value)) }
    }

    fun setDanmakuBlockKeywords(raw: String) {
        val value = raw.take(200)
        prefs.edit().putString("setting_danmaku_block_keywords", value).apply()
        _ui.update { it.copy(settings = it.settings.copy(danmakuBlockKeywords = value)) }
    }

    /** Single tap on a playing video hides the floating controls and system bars; danmaku stays visible. */
    fun toggleOverlays() {
        if (!_ui.value.settings.tapToHideOverlays) return
        _ui.update { it.copy(overlaysHidden = !it.overlaysHidden) }
    }

    fun clearFavorites() {
        pendingFavoriteMetadata.clear()
        favoriteMetadataCache.clear()
        saveFavorites(emptyList())
        _ui.update { it.copy(favorites = emptyList()) }
    }

    /** Switches one pane to a quality returned by the current room link, then reloads that pane. */
    fun changeQuality(slot: Slot, qualityId: String) {
        val pane = paneOf(slot)
        val target = pane.qualities.firstOrNull { it.id == qualityId && it.enabled } ?: return
        if (pane.selectedQualityId == target.id && pane.requestedQualityId == target.id) return
        cancelAlignment()
        updatePane(slot) { it.copy(requestedQualityId = target.id) }
        loadPane(slot)
    }

    fun goHome() {
        cancelAlignment()
        pauseAll()
        cancelPaneLoads()
        stopDanmaku()
        _ui.update { it.copy(screen = Screen.HOME, overlaysHidden = false, commentaryActive = false) }
    }

    /** Registers the on-screen PlayerView so Auto-Align can sample its video surface. */
    fun attachPlayerView(slot: Slot, view: PlayerView) {
        playerViews[slot] = WeakReference(view)
    }

    private fun cancelAlignment() {
        alignmentJob?.cancel(); alignmentJob = null
        speedRestoreJob?.cancel(); speedRestoreJob = null
        players.values.forEach { if (it.playbackParameters.speed != 1f) it.setPlaybackSpeed(1f) }
        _ui.update { it.copy(alignmentBusy = false, alignmentStatus = "", alignmentProgress = 0) }
    }

    // Snapshot the unmodified video surface, not the screen, controls or danmaku.
    suspend fun commentaryFrame(): Bitmap? {
        val output = playerViews[Slot.COMMENTARY]?.get()?.videoSurfaceView ?: return null
        if (output.width <= 0 || output.height <= 0) return null
        val video = playerFor(Slot.COMMENTARY).videoSize
        val ratio = if (video.width > 0 && video.height > 0) video.width * video.pixelWidthHeightRatio / video.height
            else output.width.toFloat() / output.height
        val width = minOf(1600f, 1200f * ratio).roundToInt().coerceAtLeast(1)
        val height = (width / ratio).roundToInt().coerceIn(1, 1200)
        if (output is TextureView) return if (output.isAvailable) runCatching { output.getBitmap(width, height) }.getOrNull() else null
        if (output !is SurfaceView || !output.holder.surface.isValid) return null
        return suspendCancellableCoroutine { cont ->
            val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                PixelCopy.request(output, frame, { result ->
                    if (cont.isActive && result == PixelCopy.SUCCESS) cont.resume(frame)
                    else {
                        frame.recycle()
                        if (cont.isActive) cont.resume(null)
                    }
                }, Handler(Looper.getMainLooper()))
            } catch (_: IllegalArgumentException) {
                frame.recycle()
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun captureHash(slot: Slot): Long? = suspendCancellableCoroutine { cont ->
        val output = playerViews[slot]?.get()?.videoSurfaceView
        if (output is TextureView) {
            val frame = if (output.isAvailable) runCatching { output.getBitmap(64, 64) }.getOrNull() else null
            val hash = frame?.let { try { AutoAligner.dHash(it) } finally { it.recycle() } }
            if (cont.isActive) cont.resume(hash)
            return@suspendCancellableCoroutine
        }
        val surface = output as? SurfaceView
        if (surface == null || surface.width <= 0 || surface.height <= 0) {
            if (cont.isActive) cont.resume(null)
            return@suspendCancellableCoroutine
        }
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(surface, bitmap, { result ->
                val hash = if (result == PixelCopy.SUCCESS) AutoAligner.dHash(bitmap) else null
                bitmap.recycle()
                if (cont.isActive) cont.resume(hash)
            }, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
            bitmap.recycle()
            if (cont.isActive) cont.resume(null)
        }
    }

    fun startAutoAlign() {
        if (_ui.value.alignmentBusy) return
        val state = _ui.value
        val pic = playerFor(Slot.PICTURE)
        val com = playerFor(Slot.COMMENTARY)
        fun fail(msg: String) = _ui.update { it.copy(alignmentBusy = false, alignmentStatus = msg, alignmentProgress = 0) }
        if (!state.commentaryActive || state.picture.input.isBlank() || state.commentary.input.isBlank()) { fail("请先添加解说直播间，再使用自动对齐"); return }
        if (pic.currentMediaItem == null || com.currentMediaItem == null) { fail("两路尚未就绪，请等待播放开始后再试"); return }
        if (!pic.isPlaying || !com.isPlaying) { fail("请先让两路都处于播放状态"); return }
        alignmentJob?.cancel(); speedRestoreJob?.cancel()
        alignmentJob = viewModelScope.launch {
            try {
                _ui.update { it.copy(alignmentBusy = true, alignmentStatus = "正在采样两路画面…", alignmentProgress = 0) }
                val picSamples = ArrayList<AutoAligner.Sample>()
                val comSamples = ArrayList<AutoAligner.Sample>()
                val total = 20
                for (i in 0 until total) {
                    val now = SystemClock.elapsedRealtime()
                    captureHash(Slot.PICTURE)?.let { picSamples.add(AutoAligner.Sample(now, it)) }
                    captureHash(Slot.COMMENTARY)?.let { comSamples.add(AutoAligner.Sample(now, it)) }
                    _ui.update { it.copy(alignmentProgress = ((i + 1) * 100) / total) }
                    if (i < total - 1) delay(500L)
                }
                if (!pic.isPlaying || !com.isPlaying) { fail("播放已暂停，对齐已取消"); return@launch }
                if (picSamples.size < 8 || comSamples.size < 8) { fail("无法读取足够画面，请确认两路正在播放后重试"); return@launch }
                val est = AutoAligner.estimate(picSamples, comSamples, 500L, 10_000L)
                if (est == null) { fail("两路画面差异过大或匹配不可靠，请手动微调延迟"); return@launch }
                applyAlignment(est)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("对齐失败：" + (e.message ?: "未知错误"))
            }
        }
    }

    private suspend fun applyAlignment(est: AutoAligner.Estimate) {
        val absMs = abs(est.pictureAheadMs)
        if (absMs <= 250L) {
            _ui.update { it.copy(alignmentBusy = false, alignmentStatus = "两路已基本对齐（偏差约 0.0 秒）", alignmentProgress = 100) }
            return
        }
        val sec = absMs / 1000f
        val aheadSlot = if (est.pictureAheadMs > 0) Slot.PICTURE else Slot.COMMENTARY
        val aheadPane = paneOf(aheadSlot)
        val aheadName = aheadSlot.title
        if (aheadPane.isHls) {
            val newDelay = (aheadPane.delaySec + sec).coerceAtMost(60f)
            if (newDelay <= aheadPane.delaySec + 0.05f) {
                _ui.update { it.copy(alignmentBusy = false, alignmentStatus = "已达到最大延迟 60 秒，无法继续自动延后", alignmentProgress = 100) }
                return
            }
            val added = newDelay - aheadPane.delaySec
            updatePane(aheadSlot) { it.copy(delaySec = newDelay) }
            prefs.edit().putFloat("delay_" + aheadSlot.name, newDelay).apply()
            _ui.update {
                it.copy(
                    alignmentBusy = false, alignmentProgress = 100,
                    alignmentStatus = String.format(Locale.US, "%s快约 %.1f 秒，已延后%s %.1f 秒并重新缓冲", aheadName, sec, aheadName, added)
                )
            }
            loadPane(aheadSlot)
        } else {
            val player = playerFor(aheadSlot)
            val speed = when {
                absMs <= 2000L -> 0.88f
                absMs <= 4000L -> 0.82f
                else -> 0.75f
            }
            val durationMs = (absMs / (1f - speed)).toLong().coerceAtMost(25000L)
            player.setPlaybackSpeed(speed)
            _ui.update {
                it.copy(
                    alignmentBusy = false, alignmentProgress = 100,
                    alignmentStatus = String.format(Locale.US, "%s快约 %.1f 秒，正在临时减速追齐…", aheadName, sec)
                )
            }
            speedRestoreJob?.cancel()
            speedRestoreJob = viewModelScope.launch {
                delay(durationMs)
                if (player.playbackParameters.speed != 1f) player.setPlaybackSpeed(1f)
                _ui.update { it.copy(alignmentStatus = String.format(Locale.US, "已对齐：%s延后约 %.1f 秒", aheadName, sec)) }
            }
        }
    }

    /**
     * 顶栏、底部浮动栏与弹幕抽屉共用的“显示弹幕”开关：
     * 立即生效，同时记为本机偏好（setting_danmaku_default），下次进入直播间沿用上次的选择。
     */
    fun toggleDanmaku() {
        val next = !_ui.value.danmakuEnabled
        prefs.edit().putBoolean("setting_danmaku_default", next).apply()
        _ui.update {
            it.copy(
                danmakuEnabled = next,
                settings = it.settings.copy(danmakuDefaultOn = next)
            )
        }
    }

    private fun stopDanmaku() {
        Slot.entries.forEach(::stopDanmakuFeed)
        publishDanmakuState()
    }

    private fun stopDanmakuFeed(slot: Slot) {
        val feed = danmakuFeeds.remove(slot)
        feed?.deliveryJob?.cancel()
        feed?.client?.disconnect()
        slotDanmaku.getValue(slot).value = emptyList()
    }

    private fun independentDanmaku(state: AppUiState): Boolean =
        state.settings.danmakuDisplayMode == DanmakuDisplayMode.INDEPENDENT &&
            state.commentaryActive && state.picture.input.isNotBlank() && state.commentary.input.isNotBlank()

    private fun syncDanmakuFeeds() {
        val state = _ui.value
        val independent = independentDanmaku(state)
        for (slot in Slot.entries) {
            val active = state.screen == Screen.PLAYER && (slot != Slot.COMMENTARY || state.commentaryActive)
            val stream = resolvedStreams[slot]?.takeIf { active && (independent || slot == state.danmakuSource) }
            if (stream == null) stopDanmakuFeed(slot)
            else if (slot !in danmakuFeeds) startDanmakuFeed(slot, stream)
        }
        publishDanmakuState()
    }

    private fun startDanmakuFeed(slot: Slot, stream: ResolvedStream) {
        // Deliberately keep independent slot lifetimes/delays, even for two copies of the same room.
        val feed = DanmakuFeed(SupervisorJob(viewModelScope.coroutineContext[Job]), ++nextFeedId)
        val deliveryScope = CoroutineScope(viewModelScope.coroutineContext + feed.deliveryJob)
        danmakuFeeds[slot] = feed
        val onMsg: (DanmakuMessage) -> Unit = { msg ->
            deliveryScope.launch {
                val delayMs = (paneOf(slot).delaySec * 1000f).toLong()
                if (delayMs > 0L) delay(delayMs)
                if (danmakuFeeds[slot] === feed) {
                    // Clients number messages per socket; avoid reusing UI ids across room switches.
                    val displayed = msg.copy(id = ++nextDanmakuMessageId, feedId = feed.id, timestampMs = System.currentTimeMillis())
                    val messages = slotDanmaku.getValue(slot)
                    messages.value = (messages.value + displayed).takeLast(100)
                    feed.count++
                    publishDanmakuState()
                }
            }
        }
        val onStat: (String) -> Unit = { status ->
            deliveryScope.launch {
                if (danmakuFeeds[slot] === feed && feed.status != status) {
                    feed.status = status
                    publishDanmakuState()
                }
            }
        }
        feed.client = when (stream.platform) {
            Platform.BILIBILI -> stream.danmakuRoomId?.let { BilibiliDanmakuClient(it, onMessage = onMsg, onStatus = onStat) }
            Platform.DOUYU -> stream.danmakuRoomId?.let { DouyuDanmakuClient(it, onMessage = onMsg, onStatus = onStat) }
            Platform.HUYA -> {
                val presenter = stream.huyaPresenterUid
                val room = stream.danmakuRoomId
                if (presenter != null && presenter > 0L && room != null) HuyaDanmakuClient(room, presenter, onMessage = onMsg, onStatus = onStat) else null
            }
            Platform.DOUYIN -> stream.douyinWebRid?.let { DouyinDanmakuClient(it, onMessage = onMsg, onStatus = onStat) }
            Platform.DIRECT -> null
        }
        feed.status = when {
            feed.client != null -> "弹幕连接中…"
            stream.platform == Platform.DIRECT -> ""
            else -> "该平台弹幕暂未接入"
        }
        feed.client?.connect()
    }

    private fun publishDanmakuState() {
        val state = _ui.value
        val selected = danmakuFeeds[state.danmakuSource]
        _danmaku.value = slotDanmaku.getValue(state.danmakuSource).value
        val independent = independentDanmaku(state)
        val status = if (independent) Slot.entries.mapNotNull { slot ->
            val feed = danmakuFeeds[slot] ?: return@mapNotNull null
            "${slot.title}：${feed.status.ifBlank { "无弹幕" }}"
        }.joinToString(" / ") else selected?.status.orEmpty()
        val count = if (independent) danmakuFeeds.values.sumOf { it.count } else selected?.count ?: 0
        _ui.update { it.copy(danmakuStatus = status, danmakuCount = count) }
    }

    fun pauseAll() {
        speedRestoreJob?.cancel(); speedRestoreJob = null
        players.values.forEach {
            if (it.playbackParameters.speed != 1f) it.setPlaybackSpeed(1f)
            if (it.isPlaying) it.pause()
        }
    }

    private fun stopSlot(slot: Slot) {
        resolvedStreams.remove(slot)
        stopDanmakuFeed(slot)
        resolveJobs.remove(slot)?.cancel()
        val player = playerFor(slot)
        player.stop()
        player.clearMediaItems()
        updatePane(slot) {
            it.copy(
                resolvedTitle = null, sourceLabel = null, isPreparing = false,
                isBuffering = false, isPlaying = false, error = null
            )
        }
    }

    private fun cancelPaneLoads() {
        resolveJobs.values.forEach { it.cancel() }
        resolveJobs.clear()
    }

    fun reloadAll() {
        cancelAlignment()
        val state = _ui.value
        if (state.picture.input.isNotBlank()) loadPane(Slot.PICTURE)
        if (state.commentaryActive && state.commentary.input.isNotBlank()) loadPane(Slot.COMMENTARY)
    }

    fun loadPane(slot: Slot) {
        val raw = paneOf(slot).input.trim()
        resolvedStreams.remove(slot)
        syncDanmakuFeeds()
        resolveJobs.remove(slot)?.cancel()
        val player = playerFor(slot)
        speedRestoreJob?.cancel(); speedRestoreJob = null
        player.setPlaybackSpeed(1f)
        player.stop()
        player.clearMediaItems()
        if (raw.isEmpty()) {
            updatePane(slot) {
                it.copy(
                    isPreparing = false, isBuffering = false, isPlaying = false,
                    error = "请先返回上一页填写直播源地址", resolvedTitle = null, sourceLabel = null
                )
            }
            return
        }
        updatePane(slot) {
            it.copy(
                isPreparing = true, isBuffering = false, isPlaying = false,
                error = null, resolvedTitle = null, sourceLabel = null
            )
        }
        val requestedQuality = paneOf(slot).requestedQualityId
        val accountCookies = resolverAccountCookies()
        resolveJobs[slot] = viewModelScope.launch {
            try {
                val stream = StreamResolver.resolve(raw, _ui.value.settings.preferredQuality, requestedQuality, accountCookies)
                ensureActive()
                if (paneOf(slot).input.trim() != raw) return@launch
                val favoriteDraft = draftFrom(raw, kindOf(slot))?.takeIf { it.platform == stream.platform.name }
                favoriteDraft?.let { updateFavoriteMetadata(it.id, RoomMetadata(stream.streamerName, stream.streamTitle)) }
                val delaySec = paneOf(slot).delaySec
                val builder = MediaItem.Builder()
                    .setUri(stream.url)
                    .setMediaId(slot.name + "-" + System.currentTimeMillis())
                val isHlsStream = stream.url.contains(".m3u8", true) || stream.sourceLabel.contains("HLS", true)
                if (isHlsStream) {
                    // Always set an explicit target offset with a fixed baseline so 0.0s is a real reference point:
                    // adding 0.5s of manual delay (or auto-align) then moves playback exactly 0.5s further behind live.
                    builder.setLiveConfiguration(
                        MediaItem.LiveConfiguration.Builder()
                            .setTargetOffsetMs(BASE_LIVE_OFFSET_MS + (delaySec * 1000f).toLong())
                            .setMinOffsetMs(0L)
                            .setMaxOffsetMs(70_000L)
                            .build()
                    )
                }
                updatePane(slot) {
                    it.copy(
                        isPreparing = false, isBuffering = true, error = null,
                        resolvedTitle = stream.title, sourceLabel = stream.sourceLabel,
                        isHls = isHlsStream,
                        qualities = stream.qualities,
                        selectedQualityId = stream.selectedQualityId,
                        selectedQualityLabel = stream.selectedQualityLabel,
                        requestedQualityId = stream.selectedQualityId ?: requestedQuality
                    )
                }
                resolvedStreams[slot] = stream
                syncDanmakuFeeds()
                player.setMediaItem(builder.build())
                player.prepare()
                player.playWhenReady = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                val msg = e.message ?: "解析直播源失败"
                resolvedStreams.remove(slot)
                syncDanmakuFeeds()
                updatePane(slot) {
                    if (it.input.trim() == raw) it.copy(
                        isPreparing = false, isBuffering = false, isPlaying = false,
                        error = msg, resolvedTitle = null, sourceLabel = null
                    ) else it
                }
            }
        }
    }

    fun togglePlay(slot: Slot) {
        val player = playerFor(slot)
        val pane = paneOf(slot)
        if (pane.input.isBlank()) return
        if (pane.error != null || player.currentMediaItem == null) {
            loadPane(slot)
            return
        }
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        if (player.isPlaying) player.pause() else player.play()
    }

    fun toggleMute(slot: Slot) {
        val nextMuted = !paneOf(slot).muted
        updatePane(slot) { it.copy(muted = nextMuted) }
        prefs.edit().putBoolean("muted_" + slot.name, nextMuted).apply()
        applyVolume(slot)
    }

    fun setVolume(slot: Slot, value: Float) {
        val v = value.coerceIn(0f, 1f)
        updatePane(slot) { it.copy(volume = v, muted = false) }
        prefs.edit().putFloat("volume_" + slot.name, v).putBoolean("muted_" + slot.name, false).apply()
        applyVolume(slot)
    }

    private fun applyVolume(slot: Slot) {
        val pane = paneOf(slot)
        playerFor(slot).volume = if (pane.muted) 0f else pane.volume
    }

    fun changeDelay(slot: Slot, deltaSec: Float) {
        cancelAlignment()
        val pane = paneOf(slot)
        val next = ((pane.delaySec + deltaSec).coerceIn(0f, 60f) * 2f).roundToInt() / 2f
        if (next == pane.delaySec) return
        updatePane(slot) { it.copy(delaySec = next) }
        prefs.edit().putFloat("delay_" + slot.name, next).apply()
        if (pane.input.isNotBlank()) loadPane(slot)
    }

    override fun onCleared() {
        super.onCleared()
        alignmentJob?.cancel(); speedRestoreJob?.cancel()
        stopDanmaku()
        players.values.forEach { it.release() }
    }
}
