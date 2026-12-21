package com.as_tech.crocotv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text

class DetailsActivity : ComponentActivity() {
    private lateinit var model: ChannelViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(CHANNEL_ID) ?: run { finish(); return }
        model = ViewModelProvider(this, ChannelViewModel.Factory(ChannelRepository.get(this)))
            .get(ChannelViewModel::class.java)
        setContent {
            val catalog by model.catalog.collectAsStateWithLifecycle()
            val favorites by model.favorites.collectAsStateWithLifecycle(initialValue = emptySet())
            val channel = catalog.channels.firstOrNull { it.id == id }
            DetailsScreen(
                channel = channel,
                loading = catalog.loading,
                favorite = id in favorites,
                onBack = ::finish,
                onFavorite = { model.setFavorite(id, id !in favorites) },
                onWatch = {
                    startActivity(Intent(this, PlayerActivity::class.java).putExtra(CHANNEL_ID, id))
                }
            )
        }
    }
}

@Composable
private fun DetailsScreen(
    channel: Channel?, loading: Boolean, favorite: Boolean,
    onBack: () -> Unit, onFavorite: () -> Unit, onWatch: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Background).padding(30.dp)) {
        TvAction("←  Back to channels", onBack)
        if (channel == null) {
            EmptyMessage(if (loading) "Loading channel" else "Channel unavailable",
                "Return to Explore and choose another channel.")
            return@Column
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1.3f).height(345.dp)
                    .shadow(4.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Surface)
                    .border(1.dp, Outline, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                ChannelArtwork(channel.logo, channel.name, Modifier.fillMaxSize(), iconSize = 95.dp)
            }
            Spacer(Modifier.width(42.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text("LIVE CHANNEL", color = Accent, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text(channel.name, color = Ink, fontSize = 38.sp,
                    fontWeight = FontWeight.Bold, maxLines = 3)
                Spacer(Modifier.height(14.dp))
                Text(channel.group ?: "Indian television", color = Muted, fontSize = 18.sp)
                Spacer(Modifier.height(34.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvAction("▶  Watch", onWatch, primary = true)
                    TvAction(if (favorite) "♥  Remove favorite" else "♡  Add to favorites", onFavorite)
                }
            }
        }
    }
}
