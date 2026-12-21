package com.as_tech.crocotv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text

class MainActivity : ComponentActivity() {
    private lateinit var model: ChannelViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this, ChannelViewModel.Factory(ChannelRepository.get(this)))
            .get(ChannelViewModel::class.java)
        setContent {
            MainScreen(model) { id ->
                startActivity(Intent(this, DetailsActivity::class.java).putExtra(CHANNEL_ID, id))
            }
        }
    }
}

const val CHANNEL_ID = "channel_id"

private data class GuideCategory(val label: String, val icon: UiIcon)

private val guideCategories = listOf(
    GuideCategory("Entertainment", UiIcon.Tv),
    GuideCategory("News", UiIcon.News),
    GuideCategory("Sports", UiIcon.Sports),
    GuideCategory("Movies", UiIcon.Movies),
    GuideCategory("Kids", UiIcon.Kids),
    GuideCategory("Music", UiIcon.Music),
    GuideCategory("Regional", UiIcon.Globe),
    GuideCategory("Lifestyle", UiIcon.Leaf),
    GuideCategory("Others", UiIcon.More)
)

@Composable
private fun MainScreen(model: ChannelViewModel, openChannel: (String) -> Unit) {
    val catalog by model.catalog.collectAsStateWithLifecycle()
    val favorites by model.favorites.collectAsStateWithLifecycle(initialValue = emptySet())
    val recents by model.recents.collectAsStateWithLifecycle(initialValue = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    val byId = remember(catalog.channels) { catalog.channels.associateBy { it.id } }
    val visible = when (tab) {
        0 -> recents.mapNotNull(byId::get)
        1 -> catalog.channels.filter { it.id in favorites }
        else -> catalog.channels.filter { channel ->
            (category == null || inCategory(channel, category!!)) &&
                (search.isBlank() || channel.name.contains(search, ignoreCase = true) ||
                    channel.group.orEmpty().contains(search, ignoreCase = true))
        }
    }
    val title = when (tab) {
        0 -> "Recently Watched"
        1 -> "Favorites"
        else -> category ?: "All Channels"
    }
    val subtitle = when (tab) {
        0 -> "Pick up where you left off"
        1 -> "Channels you saved for quick access"
        else -> "${visible.size} live channels from India"
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Background)) {
        val compact = maxWidth < 850.dp
        Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(if (compact) 188.dp else 218.dp).fillMaxHeight()
                .background(Sidebar)
                .border(1.dp, Outline)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TvIcon(UiIcon.Tv, Brand, Modifier.size(33.dp))
                Spacer(Modifier.width(12.dp))
                Text("Croco TV", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            GuideNavItem("All Channels", UiIcon.Grid, tab == 2 && category == null,
                onClick = { tab = 2; category = null; search = "" })
            GuideNavItem("Favorites", UiIcon.Heart, tab == 1,
                onClick = { tab = 1; category = null })
            GuideNavItem("Recently Watched", UiIcon.History, tab == 0,
                modifier = Modifier.focusRequester(firstFocus),
                onClick = { tab = 0; category = null })
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Outline))
            Spacer(Modifier.height(14.dp))
            guideCategories.forEach { item ->
                GuideNavItem(item.label, item.icon, tab == 2 && category == item.label,
                    onClick = { tab = 2; category = item.label; search = "" })
            }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight()
                .padding(start = if (compact) 18.dp else 26.dp,
                    end = if (compact) 18.dp else 26.dp, top = 24.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Ink, fontSize = if (compact) 25.sp else 30.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = Muted, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                if (tab == 2) {
                    Spacer(Modifier.width(18.dp))
                    SearchBox(search, { search = it },
                        Modifier.width(if (compact) 205.dp else 270.dp))
                }
            }
            if (catalog.error != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(catalog.error.orEmpty(), color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.width(12.dp))
                    TvAction("Retry", model::refresh)
                }
            }
            Spacer(Modifier.height(22.dp))
            if (visible.isEmpty()) {
                when {
                    catalog.loading -> EmptyMessage("Loading channels", "Fetching the Indian channel list…")
                    tab == 0 -> EmptyMessage("No recently watched channels",
                        "Channels you watch will appear here.") { tab = 2; category = null }
                    tab == 1 -> EmptyMessage("No favorites yet",
                        "Add channels from their details page.") { tab = 2; category = null }
                    search.isNotBlank() -> EmptyMessage("No matching channels", "Try another search.")
                    catalog.channels.isEmpty() -> EmptyMessage("Channels unavailable",
                        "Check your connection and retry.")
                    else -> EmptyMessage("No channels in $title", "Choose another category.")
                }
            } else {
                key(tab, category, search) {
                    val gridState = rememberLazyGridState()
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(if (compact) 180.dp else 205.dp),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 26.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visible, key = { it.id }) { channel ->
                            ChannelCard(channel, { openChannel(channel.id) }, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun GuideNavItem(
    label: String, icon: UiIcon, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier.fillMaxWidth().height(43.dp)
            .clip(shape)
            .background(if (selected || focused) AccentSoft else Color.Transparent)
            .border(if (focused) 2.dp else 1.dp,
                if (focused) Accent else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvIcon(icon, if (selected || focused) Accent else Muted, Modifier.size(21.dp))
        Spacer(Modifier.width(15.dp))
        Text(label, color = if (selected || focused) Ink else Color(0xFF4E5C70),
            fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1)
    }
}

private fun inCategory(channel: Channel, category: String): Boolean {
    val group = channel.group.orEmpty().lowercase()
    return when (category) {
        "Entertainment" -> "entertainment" in group || "general" in group
        "News" -> "news" in group
        "Sports" -> "sport" in group
        "Movies" -> "movie" in group || "cinema" in group
        "Kids" -> "kids" in group || "children" in group
        "Music" -> "music" in group
        "Regional" -> listOf("regional", "tamil", "telugu", "malayalam", "kannada",
            "bengali", "marathi", "bhojpuri", "punjabi", "gujarati", "odia", "assamese")
            .any { it in group }
        "Lifestyle" -> listOf("lifestyle", "travel", "food", "cooking", "fashion")
            .any { it in group }
        "Others" -> guideCategories.dropLast(1).none { inCategory(channel, it.label) }
        else -> true
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        textStyle = TextStyle(color = Ink, fontSize = 16.sp),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(Color(0xFFEDF2F7))
            .border(if (focused) 2.dp else 1.dp,
                if (focused) Accent else Color.Transparent, shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvIcon(UiIcon.Search, Muted, Modifier.size(20.dp))
                Spacer(Modifier.width(11.dp))
                Box {
                    if (value.isEmpty()) Text("Search channels...", color = Muted, fontSize = 16.sp)
                    inner()
                }
            }
        }
    )
}
