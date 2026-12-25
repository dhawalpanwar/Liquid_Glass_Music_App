package com.dhawal.liquidmusic

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Keeps music playing in the background, with notification controls. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                    mediaItems.map { it.buildUpon().setUri(Api.streamUrl(it.mediaId)).build() }.toMutableList()
                )
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(app)

    var results by mutableStateOf(listOf<Track>())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var favourites by mutableStateOf(library.favourites())
    var playlists by mutableStateOf(library.playlists())

    var current by mutableStateOf<Track?>(null)
    var isPlaying by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(Player.REPEAT_MODE_OFF)
    var position by mutableStateOf(0L)
    var duration by mutableStateOf(0L)

    private var player: MediaController? = null
    private var searchJob: Job? = null
    private val future = MediaController.Builder(
        app, SessionToken(app, ComponentName(app, PlaybackService::class.java))
    ).buildAsync()

    init {
        future.addListener({
            if (future.isCancelled) return@addListener
            player = future.get().also {
                it.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = sync()
                    override fun onPlayerError(e: PlaybackException) {
                        error = "Ye gaana play nahi ho paya"
                    }
                })
            }
            sync()
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (true) {
                player?.let { position = it.currentPosition; duration = it.duration.coerceAtLeast(0) }
                delay(500)
            }
        }
        search("")
    }

    private fun sync() {
        val p = player ?: return
        current = p.currentMediaItem?.let {
            val m = it.mediaMetadata
            Track(it.mediaId, m.title?.toString().orEmpty(), m.artist?.toString().orEmpty(), m.artworkUri?.toString().orEmpty())
        }
        isPlaying = p.isPlaying
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
    }

    fun search(q: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            loading = true
            error = null
            try {
                results = if (q.isBlank()) Api.trending() else Api.search(q.trim())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Gaane load nahi hue. Internet check karo."
            }
            loading = false
        }
    }

    fun play(list: List<Track>, index: Int) {
        val p = player ?: return
        val items = list.map {
            MediaItem.Builder().setMediaId(it.id).setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(it.title)
                    .setArtist(it.artist)
                    .setArtworkUri(if (it.art.isBlank()) null else Uri.parse(it.art))
                    .build()
            ).build()
        }
        p.setMediaItems(items, index, 0L)
        p.prepare()
        p.play()
    }

    fun toggle() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else {
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
            p.play()
        }
    }

    fun next() { player?.seekToNextMediaItem() }
    fun previous() { player?.seekToPrevious() }
    fun seek(ms: Long) { player?.seekTo(ms) }
    fun toggleShuffle() { player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        player?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun toggleFavourite(t: Track) {
        favourites = if (favourites.any { it.id == t.id }) favourites.filterNot { it.id == t.id } else favourites + t
        library.saveFavourites(favourites)
    }

    private fun update(list: List<Playlist>) {
        playlists = list
        library.savePlaylists(list)
    }

    fun createPlaylist(name: String) {
        val n = name.trim()
        if (n.isNotEmpty() && playlists.none { it.name == n }) update(playlists + Playlist(n, emptyList()))
    }

    fun deletePlaylist(name: String) = update(playlists.filterNot { it.name == name })

    fun addToPlaylist(name: String, t: Track) = update(playlists.map {
        if (it.name == name && it.tracks.none { x -> x.id == t.id }) it.copy(tracks = it.tracks + t) else it
    })

    fun removeFromPlaylist(name: String, t: Track) = update(playlists.map {
        if (it.name == name) it.copy(tracks = it.tracks.filterNot { x -> x.id == t.id }) else it
    })

    override fun onCleared() {
        MediaController.releaseFuture(future)
    }
}
