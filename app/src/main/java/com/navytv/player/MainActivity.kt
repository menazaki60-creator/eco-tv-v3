package com.navytv.player

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navytv.player.ui.Label
import kotlinx.coroutines.delay
import com.navytv.player.player.PlaybackEngine
import com.navytv.player.ui.ChannelListScreen
import com.navytv.player.ui.Navy
import com.navytv.player.ui.FullscreenPlayer
import com.navytv.player.ui.GuidePickerDialog
import com.navytv.player.ui.ProfileDialog
import com.navytv.player.ui.SearchChannelsDialog
import com.navytv.player.ui.SetupScreen
import com.navytv.player.ui.TvScale
import com.navytv.player.ui.navyBackground

class MainActivity : ComponentActivity() {

    private var controller: AppController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val created = AppController(applicationContext)
        controller = created
        setContent { NavyApp(created) }
    }

    override fun onResume() {
        super.onResume()
        controller?.onResume()
    }

    override fun onStop() {
        super.onStop()
        controller?.onBackground()
    }

    override fun onDestroy() {
        if (isFinishing) PlaybackEngine.release()
        super.onDestroy()
    }
}

@Composable
fun NavyApp(controller: AppController) {
    val accent = Navy.accent
    val context = LocalContext.current

    // Back goes one level at a time. Only the root screen leaves the app, and there it takes
    // a second press within two seconds, with a hint after the first.
    var exitArmed by remember { mutableStateOf(false) }
    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(2000)
            exitArmed = false
        }
    }
    BackHandler(enabled = true) {
        when {
            controller.showSearch -> controller.closeSearch()
            controller.showProfile -> controller.closeProfile()
            controller.picker != null -> controller.closePicker()
            controller.fullscreen -> controller.enterFullscreen(false)
            controller.showGuideScreen -> controller.closeGuideScreen()
            controller.showGroups -> controller.closeGroups()
            controller.showFeatures && !controller.firstRun -> controller.closeFeatures()
            controller.showCrashLog -> controller.closeCrashLog()
            controller.showPlaylists -> controller.closePlaylists()
            controller.showSetup && !controller.firstRun -> controller.closeSetup()
            exitArmed -> (context as? Activity)?.finish()
            else -> exitArmed = true
        }
    }

    TvScale {
    // the home list keeps its place and its focus while playback or another screen is on top
    val homeList = androidx.compose.foundation.lazy.rememberLazyListState()
    var homeSig by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(navyBackground())) {
        when {
            !controller.bootReady && !controller.firstRun -> com.navytv.player.ui.StartupSplash(accent)

            controller.showFeatures -> com.navytv.player.ui.FeaturesScreen(
                accent = accent,
                version = runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                }.getOrDefault(""),
                onStart = { controller.startFromFeatures() },
                onClose = if (controller.firstRun) null else ({ controller.closeFeatures() })
            )

            controller.showGuideScreen -> {
                LaunchedEffect(Unit) { controller.ensureGuideLoaded() }
                val stepMs = 30L * 60_000L
                val from = remember { (System.currentTimeMillis() / stepMs) * stepMs - stepMs }
                val guideChannels = remember(controller.ui.channels) {
                    controller.guideChannelsForGrid(120)
                }
                val guideVersion = controller.guideVersion
                val initialDay = remember(guideChannels, from, guideVersion) {
                    controller.guideDayFast(guideChannels, from, from + 4L * 3600_000L)
                }
                val day by androidx.compose.runtime.produceState(
                    initialValue = initialDay,
                    guideVersion,
                    controller.ui.guideReady,
                    guideChannels,
                    from
                ) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        controller.guideDay(guideChannels, from, from + 4L * 3600_000L)
                    }
                }
                val shownDay = if (day.isNotEmpty() || initialDay.isEmpty()) day else initialDay
                com.navytv.player.ui.GuideScreen(
                    ui = controller.ui,
                    accent = accent,
                    day = shownDay,
                    onSection = { id ->
                        controller.closeGuideScreen()
                        when (id) {
                            "movies" -> controller.openSection("movies")
                            "series" -> controller.openSection("shows")
                            "live" -> controller.openSection("tv")
                        }
                    },
                    onPlay = { ch -> controller.play(ch); controller.enterFullscreen(true) },
                    onSettings = {
                        controller.closeGuideScreen()
                        controller.openSetup()
                    },
                    onSearch = { controller.openSearch() },
                    onProfile = { controller.openProfile() },
                    windowStartMs = from
                )
            }

            controller.showGroups -> com.navytv.player.ui.GroupsScreen(
                channels = controller.allForManage(),
                isHidden = { pl, g -> controller.isGroupHidden(pl, g) },
                onToggle = { pl, g -> controller.toggleGroup(pl, g) },
                isChannelHidden = { controller.isChannelHidden(it) },
                onToggleChannel = { controller.toggleChannel(it) },
                onClose = { controller.closeGroups() }
            )

            controller.showPlaylists -> com.navytv.player.ui.PlaylistsScreen(
                playlists = controller.playlists,
                activeId = controller.activePlaylistId,
                busyId = controller.playlistBusy,
                message = controller.playlistMessage,
                onTest = { controller.testPlaylist(it) },
                onActivate = { controller.activatePlaylist(it) },
                onToggle = { entry, on -> controller.setPlaylistEnabled(entry.id, on) },
                onDelete = { controller.deletePlaylist(it.id) },
                onSave = { controller.savePlaylist(it) },
                onClose = { controller.closePlaylists() }
            )

            controller.showSetup -> SetupScreen(
                mode = controller.sourceMode,
                xtHost = controller.xtHostDraft,
                xtUser = controller.xtUserDraft,
                xtPass = controller.xtPassDraft,
                playlistUrl = controller.playlistUrlDraft,
                guideUrl = controller.guideUrlDraft,
                themeId = controller.themeId,
                epgEnabled = controller.epgOn,
                city = controller.city,
                busy = controller.ui.loading,
                error = controller.ui.error,
                guideBusy = controller.guideRefreshing,
                canCancel = !controller.firstRun,
                onSave = { input -> controller.saveAndLoad(input) },
                onPlaylists = { controller.openPlaylists() },
                onRefreshList = { controller.retryRefresh() },
                onCrashLog = { controller.openCrashLog() },
                onSendReport = { controller.sendReport() },
                onFeatures = { controller.openFeatures() },
                onGroups = { controller.openGroups() },
                cleanNames = controller.cleanNames,
                autoLogos = controller.autoLogos,
                onCleanNames = { controller.setCleanNames(it) },
                onAutoLogos = { controller.setAutoLogos(it) },
                updateVersion = controller.updateVersion,
                updateBusy = controller.updateBusy,
                updateLine = controller.updateLine,
                updateProgress = controller.updateProgress,
                onCheckUpdate = { controller.checkForUpdate(manual = true) },
                onInstallUpdate = { controller.installUpdate() },
                version = controller.versionName(),
                versionCode = controller.versionCode(),
                onGuideRefresh = { controller.refreshGuide() },
                guideState = controller.guideDiagnostics(),
                hideDead = controller.hideDead,
                onHideDead = { controller.toggleHideDead(it) },
                deadCount = controller.deadCount,
                onClearDead = { controller.clearDeadChannels() },
                onSearch = { controller.openSearch() },
                onProfile = { controller.openProfile() },
                onSection = { id ->
                    controller.closeSetup()
                    when (id) {
                        "guide" -> controller.openGuideScreen()
                        "movies" -> controller.openSection("movies")
                        "series" -> controller.openSection("shows")
                        "live" -> controller.openSection("tv")
                    }
                },
                onTheme = { controller.setTheme(it) },
                onEpg = { controller.setEpgEnabled(it) },
                onCity = { controller.setCity(it) },
                onCancel = { controller.closeSetup() }
            )

            controller.fullscreen && controller.ui.current != null -> FullscreenPlayer(
                ui = controller.ui,
                accent = accent,
                player = PlaybackEngine.peek(),
                onExit = { controller.enterFullscreen(false) },
                onStep = { controller.stepChannel(it) },
                onPick = { controller.play(it) },
                onSection = { controller.openSection(it) }
            )

            else -> ChannelListScreen(
                ui = controller.ui,
                accent = accent,
                player = PlaybackEngine.peek(),
                focusState = controller.focusInfo,
                onChannel = { channel ->
                    controller.play(channel)
                    controller.enterFullscreen(true)
                },
                onSettings = { controller.openSetup() },
                onGuideScreen = { controller.openGuideScreen() },
                onLinkGuide = {
                    controller.ui.current?.let { channel -> controller.openGuidePicker(channel) }
                },
                onNeedVod = { controller.ensureVod() },
                onNeedSeries = { controller.ensureSeries() },
                onSeries = { controller.openSeries(it) },
                onCloseSeries = { controller.closeSeries() },
                onVod = { controller.openVod(it) },
                onPeekVod = { controller.peekVod(it) },
                onCloseVod = { controller.closeVod() },
                onPlayVod = { movie ->
                    controller.play(movie)
                    controller.enterFullscreen(true)
                },
                onEpisode = { episode, seriesName, cover -> controller.playEpisode(episode, seriesName, cover) },
                onGuideChannel = { controller.openGuideFor(it) },
                onCloseGuide = { controller.closeGuide() },
                onFocusChannel = { controller.focusChannel(it) },
                initialSection = controller.pendingSection,
                onSectionConsumed = { controller.sectionConsumed() },
                listState = homeList,
                listSig = homeSig,
                onListSig = { homeSig = it },
                onSearch = { controller.openSearch() },
                onProfile = { controller.openProfile() }
            )
        }
        if (exitArmed) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Label("اضغط رجوع مرة أخرى للخروج", 11.sp, Color.White)
            }
        }
        if (controller.showCrashLog) {
            com.navytv.player.ui.CrashLogDialog(
                text = controller.crashLogText(),
                accent = accent,
                onClear = { controller.clearCrashLog() },
                onDismiss = { controller.closeCrashLog() }
            )
        }
        if (controller.showSearch) {
            SearchChannelsDialog(
                channels = controller.ui.channels,
                accent = accent,
                onPick = { ch ->
                    controller.closeSearch()
                    controller.closeGuideScreen()
                    controller.closeSetup()
                    controller.play(ch)
                    controller.enterFullscreen(true)
                },
                onDismiss = { controller.closeSearch() }
            )
        }
        if (controller.showProfile) {
            ProfileDialog(
                version = controller.versionName(),
                versionCode = controller.versionCode(),
                playlists = controller.playlists,
                channelCount = controller.ui.channels.size,
                groupCount = controller.ui.groups.size,
                deadCount = controller.deadCount,
                accent = accent,
                onOpenPlaylists = {
                    controller.closeProfile()
                    controller.openPlaylists()
                },
                onOpenSettings = {
                    controller.closeProfile()
                    controller.closeGuideScreen()
                    controller.openSetup()
                },
                onDismiss = { controller.closeProfile() }
            )
        }
        controller.picker?.let { state ->
            GuidePickerDialog(
                channelName = state.channel.name,
                options = state.options,
                accent = accent,
                onPick = { controller.assignGuide(it) },
                onDismiss = { controller.closePicker() }
            )
        }
    }
    }
}
