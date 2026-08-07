package com.velocity.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.velocity.core.domain.model.Movie
import com.velocity.ui.common.ContentShelf
import com.velocity.ui.common.ContinueWatchingShelf
import com.velocity.ui.common.InlineMessage
import com.velocity.ui.common.VelocityWordmark

@Composable
fun HomeRoute(
    onDetails: (Movie) -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onDetails = onDetails,
        onPlay = onPlay,
        onRefresh = viewModel::refresh,
    )
}

@Composable
private fun HomeScreen(
    state: HomeUiState,
    onDetails: (Movie) -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    onRefresh: () -> Unit,
) {
    val hero = state.catalog.trending.firstOrNull()
        ?: state.catalog.hotMovies.firstOrNull()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            item {
                Hero(
                    movie = hero,
                    refreshing = state.refreshing,
                    onDetails = onDetails,
                    onPlay = onPlay,
                    onRefresh = onRefresh,
                )
            }
            state.errorMessage?.let { message ->
                item { InlineMessage(message) }
            }
            item {
                ContinueWatchingShelf(state.continueWatching) { item ->
                    onPlay(item.movie, item.season, item.episode)
                }
            }
            item {
                ContentShelf("Trending Now", state.catalog.trending, onDetails)
            }
            item {
                ContentShelf("Hot Movies", state.catalog.hotMovies, onDetails)
            }
            item {
                ContentShelf("Series to Binge", state.catalog.hotSeries, onDetails)
            }
            item { Spacer(Modifier.height(104.dp)) }
        }
    }
}

@Composable
private fun Hero(
    movie: Movie?,
    refreshing: Boolean,
    onDetails: (Movie) -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    onRefresh: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(510.dp),
    ) {
        AsyncImage(
            model = movie?.backdropUrl ?: movie?.posterUrl,
            contentDescription = movie?.title,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x55080C12),
                        .45f to Color(0x22080C12),
                        1f to Color(0xFF080C12),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VelocityWordmark(Modifier.weight(1f))
            IconButton(onClick = onRefresh, enabled = !refreshing) {
                if (refreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(9.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh catalog")
                }
            }
        }
        if (movie == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Your cinematic universe is loading", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRefresh) { Text("Try again") }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = listOfNotNull(
                        movie.releaseDate?.take(4),
                        movie.rating?.let { "★ ${String.format("%.1f", it)}" },
                        movie.genres.firstOrNull(),
                    ).joinToString("  •  "),
                    color = Color(0xFFD9E7EC),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (movie.type == com.velocity.core.domain.model.SubjectType.SERIES) {
                                onDetails(movie)
                            } else {
                                onPlay(movie, 0, 0)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Play", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { onDetails(movie) },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null)
                        Text("Details")
                    }
                }
            }
        }
    }
}
