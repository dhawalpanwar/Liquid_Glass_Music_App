package com.dhawal.liquidmusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

private val Accent = Color(0xFFFA2D48)
private val Muted = Color(0xFF9A9AA2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent)) { App() }
        }
    }
}

/** Liquid glass: blurred backdrop, soft tint and a bright top edge. */
private fun Modifier.glass(haze: HazeState, shape: Shape) = clip(shape)
    .hazeEffect(
        state = haze,
        style = HazeStyle(
            backgroundColor = Color(0xFF101014),
            tints = listOf(HazeTint(Color.White.copy(alpha = 0.08f))),
            blurRadius = 30.dp,
            noiseFactor = 0.05f
        )
    )
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(0.4f), Color.White.copy(0.05f))), shape)

@Composable
fun App(vm: MusicViewModel = viewModel()) {
    var tab by remember { mutableStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Track?>(null) }
    val haze = remember { HazeState() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize().hazeSource(haze)
                .background(Brush.verticalGradient(listOf(Color(0xFF2A0E18), Color(0xFF0B0B10))))
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                when (tab) {
                    0 -> SearchScreen(vm) { adding = it }
                    1 -> FavouritesScreen(vm) { adding = it }
                    else -> PlaylistsScreen(vm) { adding = it }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            vm.current?.let { MiniPlayer(vm, it, haze) { expanded = true } }
            Row(Modifier.fillMaxWidth().glass(haze, RoundedCornerShape(32.dp)).padding(8.dp)) {
                Tab(Icons.Rounded.Search, "Search", tab == 0) { tab = 0 }
                Tab(Icons.Rounded.Favorite, "Favourites", tab == 1) { tab = 1 }
                Tab(Icons.AutoMirrored.Rounded.QueueMusic, "Playlists", tab == 2) { tab = 2 }
            }
        }

        val track = vm.current
        if (expanded && track != null) {
            BackHandler { expanded = false }
            NowPlaying(vm, track, { expanded = false }) { adding = track }
        }
    }

    adding?.let { AddDialog(vm, it) { adding = null } }
}

@Composable
private fun RowScope.Tab(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
            .background(if (selected) Color.White.copy(0.12f) else Color.Transparent)
            .clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val color = if (selected) Accent else Color.White
        Icon(icon, null, tint = color)
        Text(label, color = color, fontSize = 11.sp)
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.padding(16.dp), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Art(url: String, modifier: Modifier) =
    AsyncImage(url, null, modifier.background(Color(0xFF2C2C34)), contentScale = ContentScale.Crop)

@Composable
private fun Songs(
    vm: MusicViewModel,
    list: List<Track>,
    onAdd: (Track) -> Unit,
    onRemove: ((Track) -> Unit)? = null
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 220.dp)) {
        itemsIndexed(list) { index, t ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.play(list, index) }.padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Art(t.art, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.title, color = if (vm.current?.id == t.id) Accent else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.artist, color = Muted, fontSize = 13.sp, maxLines = 1)
                }
                IconButton({ vm.toggleFavourite(t) }) {
                    val fav = vm.favourites.any { it.id == t.id }
                    Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favourite", tint = if (fav) Accent else Muted)
                }
                IconButton({ if (onRemove != null) onRemove(t) else onAdd(t) }) {
                    Icon(if (onRemove != null) Icons.Rounded.Close else Icons.Rounded.Add, if (onRemove != null) "Remove" else "Add to playlist", tint = Muted)
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(vm: MusicViewModel, onAdd: (Track) -> Unit) {
    var query by remember { mutableStateOf("") }
    Title(if (query.isBlank()) "Trending" else "Search")
    OutlinedTextField(
        query, { query = it; vm.search(it) },
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text("Songs, artists") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp)
    )
    if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
    vm.error?.let {
        Text(it, Modifier.clickable { vm.search(query) }.padding(16.dp), color = Accent)
    }
    Songs(vm, vm.results, onAdd)
}

@Composable
private fun FavouritesScreen(vm: MusicViewModel, onAdd: (Track) -> Unit) {
    Title("Favourites")
    if (vm.favourites.isEmpty()) Text("Heart dabao, gaane yahan aayenge.", Modifier.padding(16.dp), color = Muted)
    Songs(vm, vm.favourites, onAdd)
}

@Composable
private fun PlaylistsScreen(vm: MusicViewModel, onAdd: (Track) -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    val playlist = vm.playlists.find { it.name == open }

    if (playlist != null) {
        BackHandler { open = null }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ open = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Title(playlist.name)
        }
        Songs(vm, playlist.tracks, onAdd) { vm.removeFromPlaylist(playlist.name, it) }
        return
    }

    Title("Playlists")
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(name, { name = it }, Modifier.weight(1f), placeholder = { Text("New playlist") }, singleLine = true)
        IconButton({ vm.createPlaylist(name); name = "" }) { Icon(Icons.Rounded.Add, "Create", tint = Accent) }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 220.dp)) {
        items(vm.playlists) { p ->
            ListItem(
                headlineContent = { Text(p.name) },
                supportingContent = { Text("${p.tracks.size} songs") },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Accent) },
                trailingContent = {
                    IconButton({ vm.deletePlaylist(p.name) }) { Icon(Icons.Rounded.Delete, "Delete", tint = Muted) }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { open = p.name }
            )
        }
    }
}

@Composable
private fun MiniPlayer(vm: MusicViewModel, t: Track, haze: HazeState, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(haze, RoundedCornerShape(28.dp)).clickable(onClick = onOpen).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(t.art, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
        Text(t.title, Modifier.weight(1f).padding(horizontal = 12.dp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Control(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause") { vm.toggle() }
        Control(Icons.Rounded.SkipNext, "Next") { vm.next() }
    }
}

@Composable
private fun Control(icon: ImageVector, label: String, size: Int = 28, tint: Color = Color.White, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size((size + 20).dp)) { Icon(icon, label, Modifier.size(size.dp), tint = tint) }
}

@Composable
private fun NowPlaying(vm: MusicViewModel, t: Track, onClose: () -> Unit, onAdd: () -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = true, onClick = {})) {
        // Blurred artwork as the background (blur needs Android 12+)
        Art(t.art, Modifier.fillMaxSize().blur(80.dp))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(0.55f)))
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Control(Icons.Rounded.KeyboardArrowDown, "Close", onClick = onClose)
            Art(t.art, Modifier.weight(1f, fill = false).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.artist, color = Muted, fontSize = 17.sp, maxLines = 1)
                }
                val fav = vm.favourites.any { it.id == t.id }
                Control(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favourite", tint = if (fav) Accent else Color.White) { vm.toggleFavourite(t) }
                Control(Icons.Rounded.Add, "Add to playlist", onClick = onAdd)
            }
            Column {
                val total = vm.duration.toFloat().coerceAtLeast(1f)
                Slider(
                    value = (drag ?: vm.position.toFloat()).coerceIn(0f, total),
                    onValueChange = { drag = it },
                    onValueChangeFinished = { drag?.let { vm.seek(it.toLong()) }; drag = null },
                    valueRange = 0f..total,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(time(vm.position), color = Muted, fontSize = 12.sp)
                    Text(time(vm.duration), color = Muted, fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Control(Icons.Rounded.Shuffle, "Shuffle", tint = if (vm.shuffle) Accent else Color.White) { vm.toggleShuffle() }
                Control(Icons.Rounded.SkipPrevious, "Previous", 40) { vm.previous() }
                Control(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", 56) { vm.toggle() }
                Control(Icons.Rounded.SkipNext, "Next", 40) { vm.next() }
                // 0 = off, 1 = one, 2 = all
                Control(if (vm.repeat == 1) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = if (vm.repeat != 0) Accent else Color.White) { vm.cycleRepeat() }
            }
        }
    }
}

private fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
private fun AddDialog(vm: MusicViewModel, t: Track, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Add to playlist") },
        text = {
            Column {
                vm.playlists.forEach { p ->
                    Text(p.name, Modifier.fillMaxWidth().clickable { vm.addToPlaylist(p.name, t); onClose() }.padding(vertical = 12.dp))
                }
                OutlinedTextField(name, { name = it }, placeholder = { Text("New playlist") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({
                if (name.isNotBlank()) {
                    vm.createPlaylist(name)
                    vm.addToPlaylist(name.trim(), t)
                }
                onClose()
            }) { Text("Done") }
        }
    )
}
