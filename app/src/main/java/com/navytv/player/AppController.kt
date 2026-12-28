package com.navytv.player

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.navytv.player.data.Channel
import com.navytv.player.data.Guide
import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.Prefs
import com.navytv.player.data.Programme
import com.navytv.player.data.Repository
import com.navytv.player.player.PlaybackEngine
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.PickerState
import com.navytv.player.ui.PlayerStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppController(private val context: Context) {

    private val prefs = Prefs(context)
    private val repo = Repository(context, prefs)
    private val crashGuard = kotlinx.coroutines.CoroutineExceptionHandler { _, t ->
        // nothing here may take the app down: keep the last good screen and say what failed
        com.navytv.player.data.CrashLog.note("CAUGHT ${t.javaClass.simpleName}: ${t.message}")
        runCatching { ui = ui.copy(loading = false, error = t.message ?: "something failed") }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + crashGuard)

    var ui by mutableStateOf(MainUi())
        private set
    var themeId by mutableStateOf(prefs.theme)
        private set
    var epgOn by mutableStateOf(prefs.epgEnabled)
        private set
    var showSetup by mutableStateOf(false)
        private set
    var fullscreen by mutableStateOf(false)
        private set
    var picker by mutableStateOf<PickerState?>(null)
        private set
    var playlistUrlDraft by mutableStateOf(prefs.playlistUrl)
        private set
    var sourceMode by mutableStateOf(prefs.sourceMode)
        private set
    var xtHostDraft by mutableStateOf(prefs.xtHost)
        private set
    var xtUserDraft by mutableStateOf(prefs.xtUser)
        private set
    var xtPassDraft by mutableStateOf(prefs.xtPass)
        private set
    var guideUrlDraft by mutableStateOf(prefs.guideUrl)
        private set
    var firstRun by mutableStateOf(false)
        private set

    /** the light splash stays up only while the first init runs, and never longer than 3s */
    var bootReady by mutableStateOf(false)
        private set

    @Volatile private var guide: Guide? = null
    @Volatile private var usingSampleGuide = false
    @Volatile private var guideIds: Map<String, String?> = emptyMap()
    var guideVersion by mutableStateOf(0)
        private set
    private var loadJob: kotlinx.coroutines.Job? = null
    private var guideEnsureJob: kotlinx.coroutines.Job? = null

    /** how many channels this zap has skipped already, so a bad group cannot spin */
    private var failedHops = 0
    private var hopJob: Job? = null

    @Volatile private var cachedIp: String = ""
    @Volatile private var cachedTempC: Float? = null

    var deadCount by mutableStateOf(prefs.deadChannels.size)
        private set

    var showSearch by mutableStateOf(false)
        private set
    var showProfile by mutableStateOf(false)
        private set

    fun openSearch() { showSearch = true }
    fun closeSearch() { showSearch = false }
    fun openProfile() { showProfile = true }
    fun closeProfile() { showProfile = false }

    /**
     * Channels ordered exactly the way the list displays them: groups sorted by GroupOrder,
     * keeping each group's internal order intact.
     */
    private fun orderedChannels(source: List<Channel> = ui.channels): List<Channel> {
        if (source.isEmpty()) return emptyList()
        val grouped = source.groupBy { it.group }.toList()
        val sorted = com.navytv.player.data.GroupOrder.sort(grouped) { it.first }
        return sorted.flatMap { it.second }
    }

    fun guideChannelsForGrid(limit: Int = 120): List<Channel> = orderedChannels().take(limit)

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            ui = ui.copy(stats = ui.stats.copy(state = "Error " + error.errorCodeName))
            val channel = ui.current ?: return
            // a dead stream says so on screen, is remembered, and the zap moves on by itself
            ui = ui.copy(error = "القناة لا تعمل")
            val updated = prefs.deadChannels + channel.key
            prefs.deadChannels = updated
            deadCount = updated.size
            if (failedHops < 3) {
                failedHops++
                hopJob?.cancel()
                hopJob = scope.launch {
                    delay(1500)
                    if (ui.current?.key == channel.key) hopToNextWorking(channel)
                }
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) {
                failedHops = 0
                if (ui.error == "القناة لا تعمل") ui = ui.copy(error = null)
            }
        }
    }

    /**
     * The next channel that is not already known to be dead, in the exact order the list shows.
     * The engine closes the failing stream before opening the next one, so there is never a
     * second connection open.
     */
    private fun hopToNextWorking(failed: Channel) {
        val list = orderedChannels()
        val start = list.indexOfFirst { it.key == failed.key }
        if (start < 0) return
        val dead = prefs.deadChannels
        for (i in 1 until list.size) {
            val next = list[(start + i) % list.size]
            if (next.key == failed.key) break
            if (next.key in dead) continue
            play(next)
            return
        }
    }

    fun clearDeadChannels() {
        prefs.deadChannels = emptySet()
        deadCount = 0
        val vis = visible(allChannels)
        val sortedGroups = com.navytv.player.data.GroupOrder.sort(vis.map { it.group }.distinct()) { it }
        ui = ui.copy(channels = vis, groups = sortedGroups)
        scope.launch { rematchAsync(); refresh() }
    }

    init {
        // the free playlist ships with the app: on a fresh install it is there, switched on
        if (prefs.playlists.isEmpty()) {
            val free = com.navytv.player.data.SavedPlaylist(
                id = "free",
                name = "القنوات المجانية",
                kind = "asset",
                url = "asset://free.m3u",
                enabled = true
            )
            prefs.playlists = listOf(free)
            prefs.activePlaylistId = "free"
            prefs.sourceMode = "m3u"
        }
        // the very first frame is a loading frame: an empty list is never the opening state
        ui = ui.copy(loading = true)
        com.navytv.player.ui.Navy.apply(com.navytv.player.ui.Themes.of(prefs.theme))
        com.navytv.player.data.DisplayOptions.cleanNames.value = prefs.cleanNames
        com.navytv.player.data.DisplayOptions.autoLogos.value = prefs.autoLogos
        scope.launch {
            // nothing ticks behind the list until the list is actually there
            while (isActive && !bootReady) delay(200)
            while (isActive) {
                runCatching { refresh() }
                delay(5000)
            }
        }
        scope.launch {
            while (isActive) {
                withContext(Dispatchers.IO) {
                    cachedIp = localIp()
                    cachedTempC = com.navytv.player.player.DeviceTemp.celsius()
                }
                delay(15000)
            }
        }
        scope.launch {
            delay(2000)
            bootReady = true
        }
        scope.launch {
            runCatching { boot() }.onFailure { t ->
                com.navytv.player.data.CrashLog.note("BOOT ${t.javaClass.simpleName}: ${t.message}")
                ui = ui.copy(loading = false, error = t.message ?: "could not start")
                bootReady = true
            }
        }
        scope.launch {
            while (isActive) {
                runCatching { com.navytv.player.data.Weather.refresh(prefs) }
                refresh()
                delay(30L * 60_000L)
            }
        }
    }

    /**
     * A launch never waits on the network and never parses a file in front of the picture:
     * the parsed list on the device goes up first, the channel resumes, and the playlist is
     * refreshed behind it and swapped in when it lands. A slow or dead network changes nothing
     * on screen except a small line in the header.
     */
    /** how long each startup phase actually took on this device, for the Settings line */
    val bootTimings = linkedMapOf<String, Long>()
    private fun mark(phase: String, since: Long) {
        bootTimings[phase] = (bootTimings[phase] ?: 0L) + (System.currentTimeMillis() - since)
    }

    private suspend fun boot() {
        val tStart = System.currentTimeMillis()
        val mode = prefs.sourceMode
        val enabled = prefs.playlists.filter { it.enabled }
        val cached = withContext(Dispatchers.IO) {
            repo.cachedMerged(enabled)
                ?: if (mode == "xtream") repo.cachedXtream() else repo.cachedPlaylist()
        }
        mark("قراءة القائمة", tStart)
        if (cached != null) {
            val tApply = System.currentTimeMillis()
            applyPlaylist(cached)
            resumeLast()
            mark("عرض القائمة", tApply)
        } else if (enabled.isEmpty() && ((mode == "xtream" && prefs.xtHost.isBlank()) || (mode != "xtream" && prefs.playlistUrl.isBlank()))) {
            firstRun = true
            showFeatures = true
            showSetup = true
            ui = ui.copy(loading = false)
            bootReady = true
            return
        }
        bootReady = true
        mark("البداية", tStart)
        // the guide fills in behind the list: it never holds the first frame
        ensureGuideLoaded()
        // a fresh install has no guide on disk, so the first one is fetched here, off the first frame
        scope.launch {
            delay(2500)
            if (epgOn && (!ui.guideReady || usingSampleGuide) && !guideRefreshing) runCatching { refreshGuide() }
        }
        refreshSource(showLoader = cached == null)
        // the logo index is opened only after the first frame, never on the startup path
        scope.launch {
            delay(1200)
            runCatching { com.navytv.player.data.LogoResolver.warm(context) }
            delay(3000)
            runCatching {
                val countries = allChannels.mapNotNull { com.navytv.player.data.ChannelMeta.iso(it) }.toSet()
                com.navytv.player.data.LogoResolver.warmRemote(context, countries)
            }
        }
        // the update check waits until the list has been usable for a while
        scope.launch {
            delay(30000)
            runCatching { checkForUpdate() }
        }
    }

    /**
     * Re-reads the source and swaps it in. The stream is untouched: this only reads the playlist
     * or the panel's channel list, never a channel link.
     */
    private fun refreshSource(showLoader: Boolean) {
        if (ui.refreshing) return
        scope.launch {
            ui = ui.copy(refreshing = true, refreshFailed = false)
            if (showLoader) ui = ui.copy(loading = true, error = null)
            val enabled = prefs.playlists.filter { it.enabled }
            val result = runCatching {
                if (enabled.isNotEmpty()) {
                    repo.loadMerged(enabled)
                } else if (prefs.sourceMode == "xtream") {
                    repo.loadXtream(prefs.xtHost, prefs.xtUser, prefs.xtPass)
                } else {
                    repo.loadPlaylist(prefs.playlistUrl)
                }
            }
            result.onSuccess {
                applyPlaylist(it)
                ui = ui.copy(loading = false, error = null)
            }.onFailure { t ->
                // a failed refresh keeps the list he already has; only an empty app shows the error
                if (ui.channels.isEmpty()) {
                    ui = ui.copy(loading = false, error = t.message ?: "could not load the channel list")
                } else {
                    ui = ui.copy(refreshFailed = true)
                }
            }
            ui = ui.copy(refreshing = false)
        }
    }

    /* ---------------------------------------------------------------- in-app update */

    var updateVersion by mutableStateOf<String?>(null)
        private set
    var updateBusy by mutableStateOf(false)
        private set
    var updateProgress by mutableStateOf(0)
        private set
    var updateLine by mutableStateOf("")
        private set
    private var updateRelease: com.navytv.player.data.Updater.Release? = null
    private var pendingUpdateApk: java.io.File? = null
    private var waitingForInstallPermission = false

    fun versionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")

    fun versionCode(): Int = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
    }.getOrDefault(0)

    /** asks the manifest URL for the latest release; silent when there is nothing new or no network */
    fun checkForUpdate(manual: Boolean = false) {
        if (updateBusy) return
        // quiet checks run at most once a day; a manual check always runs
        if (!manual && System.currentTimeMillis() - prefs.updateCheckAt < 24L * 3600_000L) return
        prefs.updateCheckAt = System.currentTimeMillis()
        scope.launch {
            updateBusy = true
            if (manual) updateLine = "جاري الفحص..."
            val release = com.navytv.player.data.Updater.latest()
            val current = versionName()
            val currentCode = versionCode()
            // only a strictly newer versionCode speaks; automatic checks stay silent otherwise
            if (release != null && release.versionCode > currentCode) {
                updateRelease = release
                updateVersion = release.version
                updateLine = "يتوفر تحديث جديد $current ← ${release.version}"
            } else {
                updateRelease = null
                updateVersion = null
                if (manual) {
                    updateLine = if (release == null) "تعذر الوصول إلى خادم التحديثات" else "أنت تستخدم أحدث إصدار ($current)"
                } else {
                    updateLine = ""
                }
            }
            updateBusy = false
        }
    }

    /** true once this app is allowed to install packages on this device */
    private fun canInstallPackages(): Boolean = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
            context.packageManager.canRequestPackageInstalls() else true
    }.getOrDefault(true)

    /** continues a pending install automatically after the user grants unknown-sources permission */
    fun onResume() {
        val apk = pendingUpdateApk
        if (waitingForInstallPermission && apk != null && apk.exists() && canInstallPackages()) {
            waitingForInstallPermission = false
            updateLine = "جاري التثبيت..."
            com.navytv.player.data.Updater.install(context, apk)
        }
    }

    /** downloads the release apk in parts to cacheDir, verifies sha256, and hands it to the installer */
    fun installUpdate() {
        val existing = pendingUpdateApk
        if (existing != null && existing.exists()) {
            if (!canInstallPackages()) {
                waitingForInstallPermission = true
                updateLine = "اسمح للتطبيق بتثبيت التطبيقات ثم ارجع لإكمال التثبيت"
                openInstallPermissionSettings()
            } else {
                updateLine = "جاري التثبيت..."
                com.navytv.player.data.Updater.install(context, existing)
            }
            return
        }
        val release = updateRelease ?: return
        if (updateBusy) return
        scope.launch {
            updateBusy = true
            updateProgress = 0
            updateLine = "جاري تنزيل التحديث... 0%"
            val file = com.navytv.player.data.Updater.download(release, context.cacheDir) { pct ->
                scope.launch {
                    updateProgress = pct
                    updateLine = "جاري تنزيل التحديث... $pct%"
                }
            }
            if (file == null) {
                val step = com.navytv.player.data.Updater.lastStep ?: "?"
                val detail = com.navytv.player.data.Updater.lastDetail ?: "?"
                updateProgress = 0
                updateLine = "فشل التحديث ($step): $detail"
            } else if (!canInstallPackages()) {
                pendingUpdateApk = file
                waitingForInstallPermission = true
                updateProgress = 100
                updateLine = "اسمح للتطبيق بتثبيت التطبيقات من الإعدادات لإكمال التثبيت"
                openInstallPermissionSettings()
            } else {
                pendingUpdateApk = file
                updateProgress = 100
                updateLine = "جاري التثبيت..."
                com.navytv.player.data.Updater.install(context, file)
            }
            updateBusy = false
        }
    }

    private fun openInstallPermissionSettings() {
        runCatching {
            val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(android.net.Uri.parse("package:" + context.packageName))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun retryRefresh() {
        if (ui.refreshing) return
        refreshSource(showLoader = ui.channels.isEmpty())
    }

    /**
     * Opening the app shows the guide rows already on the device and nothing else: the 5 MB
     * merged guide is only fetched on an explicit refresh, never while the channel list opens.
     */
    private suspend fun applyCachedGuide() {
        if (prefs.guideUrl.isBlank()) {
            if (BuildConfig.DEBUG) {
                ensureDebugSample()
            } else {
                guide = null
                guideIds = emptyMap()
                ui = ui.copy(guideReady = false)
                guideVersion++
            }
            return
        }
        val cached = withContext(Dispatchers.IO) { repo.cachedGuide() }
            ?.takeIf { it.programmes.isNotEmpty() }
        if (cached != null) {
            usingSampleGuide = false
            applyGuide(cached)
        } else if (BuildConfig.DEBUG) {
            ensureDebugSample()
        } else {
            ui = ui.copy(guideReady = false)
        }
    }

    private fun ensureDebugSample() {
        if (!BuildConfig.DEBUG) return
        val current = guide
        if (current != null && usingSampleGuide && current.programmes.isNotEmpty()) {
            if (epgOn && !ui.guideReady) ui = ui.copy(guideReady = true)
            return
        }
        val sample = runCatching { com.navytv.player.data.SampleGuide.build() }.getOrNull() ?: return
        if (sample.programmes.isEmpty()) return
        usingSampleGuide = true
        applyGuide(sample)
    }

    /**
     * Called at startup and whenever the Guide screen is entered. Keeps any existing in-memory
     * guide visible immediately, checks the on-disk cache if missing or still on the debug sample,
     * and in debug builds ensures the in-memory sample is ready immediately when no guide exists.
     */
    fun ensureGuideLoaded() {
        val currentGuide = guide
        if (currentGuide != null && currentGuide.programmes.isNotEmpty()) {
            if (epgOn && !ui.guideReady) {
                ui = ui.copy(guideReady = true)
            }
            if (usingSampleGuide && guideEnsureJob?.isActive != true && prefs.guideUrl.isNotBlank()) {
                guideEnsureJob = scope.launch {
                    val cached = withContext(Dispatchers.IO) { repo.cachedGuide() }
                        ?.takeIf { it.programmes.isNotEmpty() }
                    if (cached != null) {
                        usingSampleGuide = false
                        applyGuide(cached)
                    }
                }
            }
            return
        }
        if (BuildConfig.DEBUG) {
            ensureDebugSample()
        }
        if (guideEnsureJob?.isActive == true) return
        guideEnsureJob = scope.launch {
            runCatching { applyCachedGuide() }
        }
    }

    var guideRefreshing by mutableStateOf(false)
        private set

    /** what the guide actually did on this device, for the Settings diagnostic line */
    var guideFetchAt by mutableStateOf(0L)
        private set
    var guideFetchError by mutableStateOf<String?>(null)
        private set
    var guideChannelCount by mutableStateOf(0)
        private set
    var guideMatchedCount by mutableStateOf(0)
        private set

    fun guideDiagnostics(): String {
        val (size, modified) = runCatching { repo.guideFileInfo() }.getOrDefault(0L to 0L)
        fun ago(ms: Long): String {
            if (ms <= 0) return "—"
            val min = (System.currentTimeMillis() - ms) / 60000
            return when {
                min < 1 -> "الآن"
                min < 60 -> "$min د"
                min < 1440 -> "${min / 60} س"
                else -> "${min / 1440} ي"
            }
        }
        val file = if (size > 0) "%.1f MB · قبل %s".format(size / 1048576f, ago(modified)) else "ما في ملف"
        val fetch = if (guideFetchAt > 0) "قبل ${ago(guideFetchAt)}" else "لم يتم بعد"
        val err = guideFetchError?.take(60) ?: "—"
        val timings = bootTimings.entries.joinToString(" · ") { "${it.key} ${it.value}ms" }
        val upd = com.navytv.player.data.Updater.lastStep?.let { st ->
            "تحديث: $st · " + (com.navytv.player.data.Updater.lastDetail ?: "—")
        } ?: "تحديث: —"
        return "الدليل: $file\nآخر تحميل: $fetch\nالبرامج: $guideChannelCount · القنوات المربوطة: $guideMatchedCount\nآخر خطأ: $err\n$upd\nالبداية: $timings"
    }

    /** The one path that downloads the guide. Runs from Settings, never from the list. */
    fun refreshGuide() {
        if (guideRefreshing || prefs.guideUrl.isBlank()) return
        scope.launch {
            guideRefreshing = true
            ui = ui.copy(guideError = null)
            guideFetchAt = System.currentTimeMillis()
            val primary = runCatching { repo.loadGuide(prefs.guideUrl, force = true) }
            val result = primary.recoverCatching {
                // the merged guide failed: fall back to the older one rather than leave him with nothing
                if (prefs.guideUrl != com.navytv.player.data.Prefs.FALLBACK_GUIDE_URL)
                    repo.loadGuide(com.navytv.player.data.Prefs.FALLBACK_GUIDE_URL, force = true)
                else throw it
            }
            result
                .onSuccess {
                    guideFetchError = null
                    usingSampleGuide = false
                    applyGuide(it)
                }
                .onFailure {
                    guideFetchError = (it.message ?: "could not load the guide").take(80)
                    ui = ui.copy(guideError = it.message ?: "could not load the guide")
                }
            guideRefreshing = false
        }
    }

    private suspend fun loadGuide(force: Boolean) {
        if (prefs.guideUrl.isBlank()) {
            if (!usingSampleGuide) ui = ui.copy(guideReady = false)
            return
        }
        val cached = withContext(Dispatchers.IO) { repo.cachedGuide() }
        if (cached != null) {
            usingSampleGuide = false
            applyGuide(cached)
        }
        runCatching { repo.loadGuide(prefs.guideUrl, force) }
            .onSuccess {
                usingSampleGuide = false
                applyGuide(it)
            }
            .onFailure { if (cached == null && !usingSampleGuide) ui = ui.copy(guideReady = false) }
    }

    /** every channel from the enabled playlists, hidden groups included */
    private var allChannels: List<Channel> = emptyList()

    fun hiddenGroups(): Set<String> = prefs.hiddenGroups

    private fun groupKey(channel: Channel): String = (channel.playlist ?: "") + "|" + channel.group

    private fun channelKey(channel: Channel): String = (channel.playlist ?: "") + "|" + channel.name

    /** hide the channels that failed to play, when the viewer turns that on in Settings */
    var hideDead by mutableStateOf(prefs.hideDead)
        private set

    fun toggleHideDead(on: Boolean) {
        hideDead = on
        prefs.hideDead = on
        ui = ui.copy(channels = visible(allChannels))
        refresh()
    }

    fun isDead(channel: Channel): Boolean = channel.key in prefs.deadChannels

    private fun visible(list: List<Channel>): List<Channel> {
        val hiddenGroups = prefs.hiddenGroups
        val hiddenChannels = prefs.hiddenChannels
        val dead = if (hideDead) prefs.deadChannels else emptySet()
        if (hiddenGroups.isEmpty() && hiddenChannels.isEmpty() && dead.isEmpty()) return list
        return list.filter {
            groupKey(it) !in hiddenGroups && channelKey(it) !in hiddenChannels && it.key !in dead
        }
    }

    /** hide or show one channel; it stays in the playlist and comes back on restore */
    fun toggleChannel(channel: Channel) {
        val key = channelKey(channel)
        val hidden = prefs.hiddenChannels.toMutableSet()
        if (!hidden.add(key)) hidden.remove(key)
        prefs.hiddenChannels = hidden
        ui = ui.copy(channels = visible(allChannels), groups = visible(allChannels).map { it.group }.distinct())
        rematch()
        refresh()
    }

    fun isChannelHidden(channel: Channel): Boolean = channelKey(channel) in prefs.hiddenChannels

    /** every channel of every enabled playlist, hidden ones included, for the manage list */
    fun allForManage(): List<Channel> = allChannels

    /** hide or show a whole group; the channels stay in the playlist and come back on restore */
    fun toggleGroup(playlist: String?, group: String) {
        val key = (playlist ?: "") + "|" + group
        val hidden = prefs.hiddenGroups.toMutableSet()
        if (!hidden.add(key)) hidden.remove(key)
        prefs.hiddenGroups = hidden
        ui = ui.copy(channels = visible(allChannels), groups = visible(allChannels).map { it.group }.distinct())
        rematch()
        refresh()
    }

    fun isGroupHidden(playlist: String?, group: String): Boolean =
        ((playlist ?: "") + "|" + group) in prefs.hiddenGroups

    /** every group of every enabled playlist, hidden ones included, for the tree and Settings */
    fun groupList(): List<Pair<String?, String>> =
        allChannels.map { it.playlist to it.group }.distinct()

    fun groupsOf(playlist: String?): List<String> =
        allChannels.filter { it.playlist == playlist }.map { it.group }.distinct()

    /** the TiviMate-style Guide screen: its own screen, reached from the rail */
    var showGuideScreen by mutableStateOf(false)
        private set

    fun openGuideScreen() {
        showGuideScreen = true
        ensureGuideLoaded()
    }

    fun closeGuideScreen() { showGuideScreen = false }

    var showGroups by mutableStateOf(false)
        private set

    fun openGroups() { showGroups = true }

    fun closeGroups() { showGroups = false }

    private fun applyPlaylist(playlist: com.navytv.player.data.Playlist) {
        val grouped = playlist.channels.map { it.copy(group = com.navytv.player.data.GroupRules.groupFor(it)) }
        allChannels = grouped
        val vis = visible(grouped)
        val sortedGroups = com.navytv.player.data.GroupOrder.sort(vis.map { it.group }.distinct()) { it }
        ui = ui.copy(
            channels = vis,
            groups = sortedGroups,
            favourites = prefs.favourites,
            loading = false,
            error = null
        )
        scope.launch(Dispatchers.IO) { runCatching { com.navytv.player.data.Memo.warm(grouped) } }
        scope.launch { rematchAsync(); refresh() }
    }

    private fun applyGuide(g: Guide) {
        guide = g
        val options = g.channelIds
            .map { id -> id to (g.displayNames[id] ?: id) }
            .sortedBy { it.second.lowercase() }
        guideChannelCount = g.programmes.values.sumOf { it.size }
        ui = ui.copy(guideReady = epgOn, guideChannels = options)
        guideVersion++
        scope.launch {
            rematchAsync()
            guideMatchedCount = guideIds.count { it.value != null }
            refresh()
        }
    }

    private suspend fun rematchAsync() {
        val g = guide ?: return
        val manual = prefs.manualMap
        val chans = ui.channels
        val mapped = withContext(Dispatchers.Default) {
            val out = HashMap<String, String?>(chans.size)
            for (channel in chans) out[channel.key] = GuideMatcher.match(channel, g, manual)
            out
        }
        if (guide !== g) return
        guideIds = mapped
        guideMatchedCount = mapped.count { it.value != null }
        guideVersion++
    }

    private fun rematch() {
        val g = guide ?: return
        val manual = prefs.manualMap
        val out = HashMap<String, String?>(ui.channels.size)
        for (channel in ui.channels) out[channel.key] = GuideMatcher.match(channel, g, manual)
        guideIds = out
        guideMatchedCount = out.count { it.value != null }
        guideVersion++
    }

    private fun refresh() {
        if (ui.city != prefs.city) ui = ui.copy(city = prefs.city)
        val nowMs = System.currentTimeMillis()
        val g = guide
        val current = ui.current
        val guideId = current?.let { guideIds[it.key] }
        val nowProgramme = g?.now(guideId, nowMs)
        val next = g?.next(guideId, nowMs, 3).orEmpty()
        val dayStart = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day = g?.day(guideId, dayStart, dayStart + 24L * 3600_000L).orEmpty()

        val progress = if (nowProgramme != null) {
            val span = (nowProgramme.endMs - nowProgramme.startMs).toFloat().coerceAtLeast(1f)
            ((nowMs - nowProgramme.startMs).toFloat() / span).coerceIn(0f, 1f)
        } else 0f

        val remaining = if (nowProgramme != null) {
            val mins = ((nowProgramme.endMs - nowMs) / 60000L).toInt().coerceAtLeast(0)
            if (mins >= 60) "${mins / 60}h ${mins % 60}min left" else "$mins min left"
        } else ""

        val showGuide = epgOn
        val resolved = if (showGuide) nowProgramme else null
        ui = ui.copy(
            now = resolved,
            next = if (showGuide) next else emptyList(),
            currentDay = if (showGuide) day else emptyList(),
            progress = progress,
            remaining = remaining,
            clock = timeNow(),
            dateLine = dateNow(),
            stats = readStats(),
            guideReady = g != null && epgOn,
            epgOn = epgOn,
            weatherTemp = com.navytv.player.data.Weather.cached(prefs)?.tempC,
            weatherCode = com.navytv.player.data.Weather.cached(prefs)?.code ?: -1,
            canLinkGuide = g != null && current != null && guideId == null
        )
        // the guide is the first source: when it carries the text, nothing is fetched
        lookupInfo(resolved?.takeIf { it.desc.isNullOrBlank() })
        lookupChannelInfo(focusInfo.value.channel ?: current)
        // the focused channel's own programme moves on with the clock too
        val focused = focusInfo.value.channel
        if (focused != null && focused.key != current?.key) {
            val pair = focusedProgramme(nowMs, focused)
            if (pair != null && (pair.first?.title != focusInfo.value.now?.title || pair.second?.title != focusInfo.value.next?.title)) {
                focusInfo.value = focusInfo.value.copy(now = pair.first, next = pair.second)
            }
        }
    }

    /**
     * The channel block's own line, from Wikipedia, Arabic first. It never blocks the screen: the
     * pane shows what the playlist has while this is in flight, and the line appears when it lands.
     */
    private var channelInfoJob: kotlinx.coroutines.Job? = null

    private fun lookupChannelInfo(channel: Channel?) {
        if (channel == null) return
        if (ui.channelInfoName == channel.name) return
        channelInfoJob?.cancel()
        channelInfoJob = scope.launch {
            delay(500)
            val info = runCatching { com.navytv.player.data.ProgrammeInfo.lookupChannel(channel.name) }.getOrNull()
            ui = ui.copy(channelInfoName = channel.name, channelDesc = info?.extract)
        }
    }

    /** the list tells the pane which channel is focused, so a channel that is not playing still reads */
    /** the pane's own state: a D-pad press writes here, and only the pane reads it */
    val focusInfo = mutableStateOf(com.navytv.player.ui.FocusInfo())

    fun focusChannel(channel: Channel) {
        if (focusInfo.value.channel?.key == channel.key) return
        val nowMs = System.currentTimeMillis()
        val pair = focusedProgramme(nowMs, channel)
        focusInfo.value = com.navytv.player.ui.FocusInfo(channel, pair?.first, pair?.second)
        lookupChannelInfo(channel)
    }

    /**
     * The focused channel's programme, from the guide, with two lookups. Only the channel under
     * the focus is worked out; the other 900 rows are never touched, which is what kept the main
     * thread busy every five seconds before.
     */
    private fun focusedProgramme(
        nowMs: Long,
        channel: Channel? = focusInfo.value.channel
    ): Pair<Programme?, Programme?>? {
        if (!epgOn) return null
        val g = guide ?: return null
        val ch = channel ?: return null
        val id = guideIds[ch.key] ?: return null
        return g.now(id, nowMs) to g.next(id, nowMs, 1).firstOrNull()
    }

    private var infoJob: kotlinx.coroutines.Job? = null

    private fun lookupInfo(programme: com.navytv.player.data.Programme?) {
        if (programme == null) {
            if (ui.infoTitle != null) ui = ui.copy(infoTitle = null, infoExtract = null, infoImage = null)
            return
        }
        if (ui.infoTitle == programme.title) return
        infoJob?.cancel()
        infoJob = scope.launch {
            // only after the focus or the channel settles, so a fast D-pad starts nothing
            delay(500)
            val info = runCatching { com.navytv.player.data.ProgrammeInfo.lookup(programme.title) }.getOrNull()
            ui = ui.copy(infoTitle = programme.title, infoExtract = info?.extract, infoImage = info?.image)
        }
    }

    fun play(channel: Channel) {
        hopJob?.cancel()
        hopJob = null
        ui = ui.copy(current = channel, error = null)
        prefs.lastChannelKey = channel.key
        val player = PlaybackEngine.get(context)
        player.removeListener(playerListener)
        player.addListener(playerListener)
        PlaybackEngine.play(context, channel)
        refresh()
    }

    private fun resumeLast() {
        val key = prefs.lastChannelKey ?: return
        val channel = ui.channels.firstOrNull { it.key == key } ?: return
        play(channel)
    }

    /**
     * Up/Down on the remote while watching: the next or previous channel in the exact order
     * shown in the list, through the same single player. Closes the previous stream before
     * opening the next.
     */
    fun stepChannel(delta: Int) {
        val current = ui.current ?: return
        val list = orderedChannels()
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.key == current.key }
        if (idx < 0) return
        val target = list[(idx + delta + list.size) % list.size]
        if (target.key != current.key) {
            hopJob?.cancel()
            hopJob = null
            failedHops = 0
            play(target)
        }
    }

    fun toggleFavourite(channel: Channel) {
        val favs = prefs.favourites.toMutableSet()
        if (!favs.add(channel.key)) favs.remove(channel.key)
        prefs.favourites = favs
        ui = ui.copy(favourites = favs)
    }

    fun setEpgEnabled(enabled: Boolean) {
        prefs.epgEnabled = enabled
        epgOn = enabled
        refresh()
    }

    fun setCity(city: String) {
        prefs.city = city
        prefs.lat = null
        prefs.lon = null
        scope.launch {
            runCatching { com.navytv.player.data.Weather.refresh(prefs, force = true) }
            refresh()
        }
    }

    val city: String get() = prefs.city

    /** the two display switches: written to the device and read by the screen on the same frame */
    val cleanNames: Boolean get() = com.navytv.player.data.DisplayOptions.cleanNames.value
    val autoLogos: Boolean get() = com.navytv.player.data.DisplayOptions.autoLogos.value

    fun setCleanNames(on: Boolean) {
        prefs.cleanNames = on
        com.navytv.player.data.Memo.clear()
        com.navytv.player.data.DisplayOptions.cleanNames.value = on
        scope.launch(Dispatchers.IO) { runCatching { com.navytv.player.data.Memo.warm(ui.channels) } }
    }

    fun setAutoLogos(on: Boolean) {
        prefs.autoLogos = on
        com.navytv.player.data.Memo.clear()
        com.navytv.player.data.DisplayOptions.autoLogos.value = on
        scope.launch(Dispatchers.IO) { runCatching { com.navytv.player.data.Memo.warm(ui.channels) } }
    }

    fun setTheme(id: String) {
        prefs.theme = id
        themeId = id
        com.navytv.player.ui.Navy.apply(com.navytv.player.ui.Themes.of(id))
    }

    /** the features screen: first run, and reachable again from Settings → About */
    var showFeatures by mutableStateOf(false)
        private set

    fun openFeatures() { showFeatures = true }

    fun closeFeatures() { showFeatures = false }

    fun startFromFeatures() {
        showFeatures = false
        openPlaylists()
    }

    /** a section chosen from the card menu while watching */
    var pendingSection by mutableStateOf<String?>(null)
        private set

    fun openSection(section: String) {
        enterFullscreen(false)
        if (section == "settings") {
            openSetup()
        } else {
            pendingSection = section
        }
    }

    fun sectionConsumed() {
        pendingSection = null
    }

    var showCrashLog by mutableStateOf(false)
        private set

    fun openCrashLog() {
        showCrashLog = true
    }

    fun closeCrashLog() {
        showCrashLog = false
    }

    fun crashLogText(): String = com.navytv.player.data.CrashLog.read()

    /** the one-press report: what went wrong, on which build, with a prefilled issue link */
    fun reportText(): String {
        val version = versionName()
        val head = "Eco TV $version  ·  Android ${android.os.Build.VERSION.RELEASE}  ·  ${android.os.Build.MODEL}"
        val log = com.navytv.player.data.CrashLog.read().takeLast(4000)
        return head + "\n\n" + log.ifBlank { "ما في أخطاء مسجلة على هذا الجهاز." }
    }

    fun reportUrl(): String {
        val body = java.net.URLEncoder.encode(reportText(), "UTF-8")
        val title = java.net.URLEncoder.encode("Eco TV ${versionName()} report", "UTF-8")
        return "https://github.com/${com.navytv.player.data.Updater.OWNER}/${com.navytv.player.data.Updater.REPO}/issues/new?title=$title&body=$body"
    }

    fun sendReport() {
        val text = reportText()
        scope.launch(Dispatchers.Main) {
            runCatching {
                val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clip.setPrimaryClip(android.content.ClipData.newPlainText("Eco TV report", text))
            }
            runCatching {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(reportUrl()))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            ui = ui.copy(refreshFailed = false)
        }
    }

    fun clearCrashLog() {
        com.navytv.player.data.CrashLog.clear()
    }

    fun openSetup() {
        playlistUrlDraft = prefs.playlistUrl
        guideUrlDraft = prefs.guideUrl
        sourceMode = prefs.sourceMode
        xtHostDraft = prefs.xtHost
        xtUserDraft = prefs.xtUser
        xtPassDraft = prefs.xtPass
        showSetup = true
    }

    fun closeSetup() {
        if (!firstRun) showSetup = false
    }

    /* ---------------------------------------------------------------- playlists */

    var showPlaylists by mutableStateOf(false)
        private set
    var playlists by mutableStateOf(prefs.playlists)
        private set
    var activePlaylistId by mutableStateOf(prefs.activePlaylistId)
        private set

    /** the entry being tested right now, and the line the test left behind */
    var playlistBusy by mutableStateOf<String?>(null)
        private set
    var playlistMessage by mutableStateOf<Pair<String, String>?>(null)
        private set

    fun openPlaylists() {
        playlists = prefs.playlists
        activePlaylistId = prefs.activePlaylistId
        playlistMessage = null
        showPlaylists = true
    }

    fun closePlaylists() {
        showPlaylists = false
        playlistBusy = null
        playlistMessage = null
    }

    fun savePlaylist(entry: com.navytv.player.data.SavedPlaylist) {
        val list = prefs.playlists.toMutableList()
        val i = list.indexOfFirst { it.id == entry.id }
        if (i >= 0) list[i] = entry else list.add(entry)
        prefs.playlists = list
        playlists = list
    }

    /** one playlist on or off; the merged tree reloads behind the list */
    fun setPlaylistEnabled(id: String, on: Boolean) {
        val list = prefs.playlists.map { if (it.id == id) it.copy(enabled = on) else it }
        prefs.playlists = list
        playlists = list
        refreshSource(showLoader = ui.channels.isEmpty())
    }

    fun deletePlaylist(id: String) {
        val list = prefs.playlists.filterNot { it.id == id }
        prefs.playlists = list
        playlists = list
        if (prefs.activePlaylistId == id) {
            prefs.activePlaylistId = null
            activePlaylistId = null
        }
        if (playlistMessage?.first == id) playlistMessage = null
    }

    /** makes a saved playlist the one the app runs on, then reloads through the same single path */
    fun activatePlaylist(entry: com.navytv.player.data.SavedPlaylist) {
        prefs.activePlaylistId = entry.id
        activePlaylistId = entry.id
        showPlaylists = false
        saveAndLoad(
            com.navytv.player.ui.SetupInput(
                mode = entry.kind,
                host = entry.host,
                user = entry.user,
                pass = entry.pass,
                playlistUrl = entry.url,
                guideUrl = prefs.guideUrl
            )
        )
    }

    /** reads the source once and says how many live channels it holds, without touching the stream */
    fun testPlaylist(entry: com.navytv.player.data.SavedPlaylist) {
        if (playlistBusy != null) return
        playlistBusy = entry.id
        playlistMessage = null
        scope.launch {
            val line = withContext(Dispatchers.IO) {
                runCatching {
                    if (entry.kind == "m3u") {
                        val text = com.navytv.player.data.Http.fetchText(entry.url)
                        if (!text.contains("#EXTM3U", true) && !text.contains("#EXTINF", true)) {
                            error("الرابط ما رجّع قائمة M3U")
                        }
                        val n = com.navytv.player.data.M3uParser.parse(text).channels.size
                        if (n == 0) error("القائمة فاضية") else "تمام  ·  $n قناة"
                    } else {
                        val xt = com.navytv.player.data.Xtream(entry.host, entry.user, entry.pass)
                        val login = com.navytv.player.data.Http.fetchText(xt.api())
                        if (!com.navytv.player.data.XtreamParser.accepted(login)) {
                            error("المستخدم أو كلمة السر مرفوضين")
                        }
                        val cats = runCatching {
                            com.navytv.player.data.XtreamParser.categories(
                                com.navytv.player.data.Http.fetchText(xt.api("get_live_categories"))
                            )
                        }.getOrDefault(emptyMap())
                        val n = com.navytv.player.data.Http.open(xt.api("get_live_streams")).use { stream ->
                            com.navytv.player.data.XtreamParser.liveChannelsFrom(stream, cats, xt).channels.size
                        }
                        if (n == 0) error("البانل ما رجّع ولا قناة") else "تمام  ·  $n قناة"
                    }
                }.getOrElse { "ما نجح  ·  ${it.message ?: "خطأ"}" }
            }
            playlistBusy = null
            playlistMessage = entry.id to line
        }
    }

    fun saveAndLoad(input: com.navytv.player.ui.SetupInput) {
        loadJob?.cancel()
        loadJob = scope.launch {
            ui = ui.copy(loading = true, error = null)
            prefs.guideUrl = input.guideUrl.ifBlank { Prefs.DEFAULT_GUIDE_URL }
            prefs.sourceMode = input.mode
            try {
                val playlist = if (input.mode == "xtream") {
                    repo.loadXtream(input.host, input.user, input.pass)
                } else {
                    prefs.playlistUrl = input.playlistUrl
                    repo.loadPlaylist(input.playlistUrl)
                }
                applyPlaylist(playlist)
                firstRun = false
                showSetup = false
                loadGuide(force = true)
                resumeLast()
            } catch (t: Throwable) {
                ui = ui.copy(loading = false, error = t.message ?: "could not load the playlist")
            }
        }
    }

    private var vodLoaded = false

    /** Movies are fetched the first time the Movies tab opens, then kept on the device. */
    fun ensureVod() {
        if (vodLoaded || ui.vodLoading) return
        val host = prefs.xtHost
        if (host.isBlank()) return
        scope.launch {
            val cached = withContext(Dispatchers.IO) { repo.cachedVod() }
            if (cached != null) {
                vodLoaded = true
                ui = ui.copy(vod = cached.channels, vodLoading = false, vodError = null)
                return@launch
            }
            ui = ui.copy(vodLoading = true, vodError = null)
            runCatching { repo.loadVod(host, prefs.xtUser, prefs.xtPass) }
                .onSuccess {
                    vodLoaded = true
                    ui = ui.copy(vod = it.channels, vodLoading = false)
                }
                .onFailure {
                    ui = ui.copy(vodLoading = false, vodError = it.message ?: "could not load the movies")
                }
        }
    }

    private var detailJob: Job? = null

    private var seriesLoaded = false

    /** The series list is fetched the first time the Series tab opens, then kept on the device. */
    fun ensureSeries() {
        if (seriesLoaded || ui.seriesLoading) return
        val host = prefs.xtHost
        if (host.isBlank()) return
        scope.launch {
            val cached = withContext(Dispatchers.IO) { repo.cachedSeries() }
            if (cached != null) {
                seriesLoaded = true
                ui = ui.copy(series = cached.channels, seriesLoading = false, seriesError = null)
                return@launch
            }
            ui = ui.copy(seriesLoading = true, seriesError = null)
            runCatching { repo.loadSeries(host, prefs.xtUser, prefs.xtPass) }
                .onSuccess {
                    seriesLoaded = true
                    ui = ui.copy(series = it.channels, seriesLoading = false)
                }
                .onFailure {
                    ui = ui.copy(seriesLoading = false, seriesError = it.message ?: "could not load the series")
                }
        }
    }

    /** Opening one series: one call for its seasons and episodes, held in memory. */
    fun openSeries(series: Channel) {
        val id = series.key.removePrefix("ser:").toIntOrNull() ?: return
        detailJob?.cancel()
        detailJob = scope.launch {
            ui = ui.copy(seriesDetail = null, seriesDetailLoading = true, seriesDetailError = null)
            runCatching { repo.loadSeriesInfo(prefs.xtHost, prefs.xtUser, prefs.xtPass, id) }
                .onSuccess { ui = ui.copy(seriesDetail = it, seriesDetailLoading = false) }
                .onFailure {
                    ui = ui.copy(
                        seriesDetailLoading = false,
                        seriesDetailError = it.message ?: "could not load this series"
                    )
                }
        }
    }

    private var vodDetailJob: kotlinx.coroutines.Job? = null
    private val vodInfoCache = HashMap<Int, com.navytv.player.data.VodDetail>()

    /**
     * What the focused movie is: the row preview needs year, rating, runtime and the short plot.
     * One small call per movie, kept in memory, and it never blocks the focus moving on.
     */
    fun peekVod(movie: Channel) {
        val id = movie.key.removePrefix("vod:").toIntOrNull() ?: return
        val hit = vodInfoCache[id]
        if (hit != null) {
            if (ui.vodPeekKey != movie.key) ui = ui.copy(vodPeek = hit, vodPeekKey = movie.key)
            return
        }
        scope.launch {
            runCatching { repo.loadVodInfo(prefs.xtHost, prefs.xtUser, prefs.xtPass, id) }
                .onSuccess {
                    vodInfoCache[id] = it
                    if (ui.vodPeekKey == movie.key) ui = ui.copy(vodPeek = it)
                }
        }
    }

    /** the preview follows the focus, so clear it when the focus leaves the movies */
    fun clearVodPeek() {
        if (ui.vodPeek != null) ui = ui.copy(vodPeek = null, vodPeekKey = null)
    }

    /** Opening one movie: one call for its details, held in memory. The panel comes first. */
    fun openVod(movie: Channel) {
        val id = movie.key.removePrefix("vod:").toIntOrNull() ?: return
        vodDetailJob?.cancel()
        ui = ui.copy(vodDetail = null, vodDetailLoading = true, vodDetailError = null)
        vodDetailJob = scope.launch {
            runCatching { repo.loadVodInfo(prefs.xtHost, prefs.xtUser, prefs.xtPass, id) }
                .onSuccess { ui = ui.copy(vodDetail = it, vodDetailLoading = false) }
                .onFailure {
                    ui = ui.copy(
                        vodDetailLoading = false,
                        vodDetailError = it.message ?: "could not load this movie"
                    )
                }
        }
    }

    fun closeVod() {
        vodDetailJob?.cancel()
        ui = ui.copy(vodDetail = null, vodDetailLoading = false, vodDetailError = null)
    }

    fun closeSeries() {
        detailJob?.cancel()
        ui = ui.copy(seriesDetail = null, seriesDetailLoading = false, seriesDetailError = null)
    }

    /** One player, one connection: playing an episode goes through the same path as a channel. */
    fun playEpisode(episode: com.navytv.player.data.Episode, seriesName: String, cover: String?) {
        val xt = com.navytv.player.data.Xtream(prefs.xtHost, prefs.xtUser, prefs.xtPass)
        val channel = Channel(
            key = "ep:${episode.id}",
            name = episode.title,
            url = xt.seriesUrl(episode.id, episode.ext),
            logo = cover,
            group = seriesName,
            number = episode.number,
            tvgId = null,
            tvgName = episode.title
        )
        play(channel)
        enterFullscreen(true)
    }

    /** Instant in-memory read using precomputed matches (plus O(1) exact tvg-id) so Guide paints on frame 0. */
    fun guideDayFast(channels: List<Channel>, fromMs: Long, toMs: Long): Map<String, List<com.navytv.player.data.Programme>> {
        val g = guide ?: return emptyMap()
        val ids = guideIds
        val out = HashMap<String, List<com.navytv.player.data.Programme>>(channels.size)
        for (c in channels) {
            val id = ids[c.key] ?: c.tvgId?.takeIf { g.programmes.containsKey(it) } ?: continue
            val list = g.day(id, fromMs, toMs)
            if (list.isNotEmpty()) out[c.key] = list
        }
        return out
    }

    /** a window of programmes for the channels on screen, keyed by channel key, for the grid */
    fun guideDay(channels: List<Channel>, fromMs: Long, toMs: Long): Map<String, List<com.navytv.player.data.Programme>> {
        val g = guide ?: return emptyMap()
        val ids = guideIds
        val manual = prefs.manualMap
        val out = HashMap<String, List<com.navytv.player.data.Programme>>(channels.size)
        for (c in channels) {
            val id = ids[c.key] ?: com.navytv.player.data.GuideMatcher.match(c, g, manual)
            out[c.key] = runCatching { g.day(id, fromMs, toMs) }.getOrDefault(emptyList())
        }
        return out
    }

    /** The guide list reads the cached guide on the device; it never touches the network. */
    fun openGuideFor(channel: Channel) {
        val g = guide
        if (g == null) {
            ui = ui.copy(guideChannel = channel, guideProgrammes = emptyList())
            return
        }
        val id = guideIds[channel.key] ?: com.navytv.player.data.GuideMatcher.match(channel, g, prefs.manualMap)
        val nowMs = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        ui = ui.copy(
            guideChannel = channel,
            guideProgrammes = g.day(id, dayStart, dayStart + 24L * 3600_000L)
        )
    }

    fun closeGuide() {
        ui = ui.copy(guideChannel = null, guideProgrammes = emptyList())
    }

    fun openGuidePicker(channel: Channel) {
        picker = PickerState(channel, ui.guideChannels)
    }

    fun closePicker() {
        picker = null
    }

    fun assignGuide(xmltvId: String) {
        val target = picker?.channel ?: return
        val manual = prefs.manualMap.toMutableMap()
        if (xmltvId.isBlank()) manual.remove(target.key) else manual[target.key] = xmltvId
        prefs.manualMap = manual
        picker = null
        rematch()
        refresh()
    }

    fun enterFullscreen(value: Boolean) {
        fullscreen = value
    }

    fun onBackground() {
        hopJob?.cancel()
        hopJob = null
        PlaybackEngine.stop()
    }

    private fun timeNow(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

    private fun dateNow(): String = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date())

    private var uptimeItem = ""
    private var uptimeStart = 0L

    private fun readStats(): PlayerStats {
        val player = PlaybackEngine.peek() ?: return PlayerStats()
        val video = player.videoFormat
        val audio = player.audioFormat
        val state = when (player.playbackState) {
            Player.STATE_BUFFERING -> "Buffering"
            Player.STATE_READY -> if (player.playWhenReady) "Playing" else "Paused"
            Player.STATE_ENDED -> "Ended"
            else -> "Idle"
        }
        var bitrate = 0L
        val tracks = player.currentTracks
        for (group in tracks.groups) {
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val declared = group.mediaTrackGroup.getFormat(i).bitrate
                if (declared > 0) bitrate += declared.toLong()
            }
        }
        if (bitrate == 0L) bitrate = (video?.bitrate ?: 0).toLong().coerceAtLeast(0L)
        val buffer = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
        val audioDetail = audio?.let { f ->
            val ch = when (f.channelCount) {
                1 -> "1.0"; 2 -> "2.0"; 6 -> "5.1"; 8 -> "7.1"; else -> null
            }
            val sr = if (f.sampleRate > 0) "${f.sampleRate / 1000} kHz" else null
            listOfNotNull(ch, sr).joinToString("  \u00b7  ")
        } ?: ""
        // uptime of the current stream: resets when the playing item changes, survives pause
        val itemId = player.currentMediaItem?.mediaId ?: ""
        if (itemId != uptimeItem) {
            uptimeItem = itemId
            uptimeStart = android.os.SystemClock.elapsedRealtime()
        }
        val uptime = if (itemId.isEmpty()) 0L else android.os.SystemClock.elapsedRealtime() - uptimeStart
        return PlayerStats(
            resolution = video?.let { if (it.width > 0 && it.height > 0) "${it.width}x${it.height}" else "—" } ?: "—",
            fps = video?.let { if (it.frameRate > 0f) "%.0f fps".format(it.frameRate) else "—" } ?: "—",
            video = codec(video?.sampleMimeType, video?.codecs),
            audio = codec(audio?.sampleMimeType, audio?.codecs),
            bitrateKbps = bitrate / 1024L,
            bufferMs = buffer,
            audioDetail = audioDetail,
            uptimeMs = uptime,
            state = state,
            tempC = cachedTempC,
            ip = cachedIp
        )
    }

    private fun localIp(): String = try {
        java.net.NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is java.net.Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress ?: ""
    } catch (t: Throwable) {
        ""
    }

    private fun codec(mime: String?, codecs: String?): String {
        val m = mime.orEmpty()
        return when {
            m.contains("avc") -> "H.264"
            m.contains("hevc") -> "H.265"
            m.contains("av01") -> "AV1"
            m.contains("vp9") -> "VP9"
            m.contains("vp8") -> "VP8"
            m.contains("mpeg2") -> "MPEG-2"
            m.contains("mp4a") -> "AAC"
            m.contains("eac3") -> "E-AC-3"
            m.contains("ac3") -> "AC-3"
            m.contains("mp3") || m.contains("mpeg.audio") -> "MP3"
            m.contains("opus") -> "Opus"
            codecs != null -> codecs
            m.isBlank() -> "—"
            else -> m.substringAfter('/').uppercase(Locale.US)
        }
    }
}
