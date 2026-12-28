package com.navytv.player.ui

import com.navytv.player.data.Channel
import com.navytv.player.data.Programme

enum class ListMode { All, Favourites }

/**
 * What the right pane shows for the channel under the focus. It is kept outside MainUi on
 * purpose: moving the focus must not rebuild the channel list, only the pane that reads it.
 */
data class FocusInfo(
    val channel: Channel? = null,
    val now: Programme? = null,
    val next: Programme? = null
)

/** Real values read from the stream, never faked signal numbers. */
data class PlayerStats(
    val resolution: String = "—",
    val fps: String = "—",
    val video: String = "—",
    val audio: String = "—",
    val bitrateKbps: Long = 0,
    val bufferMs: Long = 0,
    val audioDetail: String = "",
    val uptimeMs: Long = 0,
    val state: String = "Idle",
    val tempC: Float? = null,
    val ip: String = ""
)

data class MainUi(
    val channels: List<Channel> = emptyList(),
    val groups: List<String> = emptyList(),
    val favourites: Set<String> = emptySet(),
    val current: Channel? = null,
    val now: Programme? = null,
    val next: List<Programme> = emptyList(),
    val nowByChannel: Map<String, Programme> = emptyMap(),
    val guideReady: Boolean = false,
    val guideChannels: List<Pair<String, String>> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val stats: PlayerStats = PlayerStats(),
    val clock: String = "",
    val dateLine: String = "",
    val remaining: String = "",
    val progress: Float = 0f,
    val canLinkGuide: Boolean = false,
    val epgOn: Boolean = true,
    val city: String = "",
    val weatherTemp: Int? = null,
    val weatherCode: Int = -1,
    val infoTitle: String? = null,
    val infoExtract: String? = null,
    val infoImage: String? = null,
    /** movies from the panel, fetched only when the Movies tab is opened */
    val vod: List<Channel> = emptyList(),
    val vodLoading: Boolean = false,
    val vodError: String? = null,
    /** the panel's series list, fetched when the Series tab opens */
    val series: List<Channel> = emptyList(),
    val seriesLoading: Boolean = false,
    val seriesError: String? = null,
    /** one series opened: its seasons and episodes */
    val seriesDetail: com.navytv.player.data.SeriesDetail? = null,
    val seriesDetailLoading: Boolean = false,
    val seriesDetailError: String? = null,
    /** one movie opened: the panel's own details */
    val vodDetail: com.navytv.player.data.VodDetail? = null,
    val vodDetailLoading: Boolean = false,
    val vodDetailError: String? = null,
    /** what the focused movie is, for the preview under its row: from the playlist, cached */
    val vodPeek: com.navytv.player.data.VodDetail? = null,
    val vodPeekKey: String? = null,
    /** the channel's own line from Wikipedia, and which channel it belongs to */
    val channelInfoName: String? = null,
    val channelDesc: String? = null,
    /** the playlist is being re-read behind the list, or the last re-read failed */
    val refreshing: Boolean = false,
    val refreshFailed: Boolean = false,
    val guideError: String? = null,
    /** the guide list: one channel open, its day of programmes from the cached guide */
    val guideChannel: Channel? = null,
    val guideProgrammes: List<com.navytv.player.data.Programme> = emptyList(),
    /** the selected channel's programmes for today, from the cached guide */
    val currentDay: List<com.navytv.player.data.Programme> = emptyList()
)

data class PickerState(
    val channel: Channel,
    val options: List<Pair<String, String>>
)
