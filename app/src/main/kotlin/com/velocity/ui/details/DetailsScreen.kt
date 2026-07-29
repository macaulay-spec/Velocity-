package com.velocity.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.velocity.core.domain.model.CastMember
import com.velocity.core.domain.model.ContentDetails
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.Season
import com.velocity.ui.common.InlineMessage

@Composable
fun DetailsRoute(
    onBack: () -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    viewModel: DetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DetailsScreen(
        state = state,
        onBack = onBack,
        onPlay = onPlay,
        onToggleWatchlist = viewModel::toggleWatchlist,
        onRetry = viewModel::refresh,
    )
}

@Composable
private fun DetailsScreen(
    state: DetailsUiState,
    onBack: () -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    onToggleWatchlist: () -> Unit,
    onRetry: () -> Unit,
) {
    val details = state.details
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (details == null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.loading) CircularProgressIndicator()
                state.errorMessage?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.TextButton(onClick = onRetry) { Text("Try again") }
                }
            }
        } else {
            DetailsContent(details, state.isWatchlisted, onPlay, onToggleWatchlist)
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .clip(CircleShape)
                .background(Color(0x99080C12)),
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
        }
    }
}

@Composable
private fun DetailsContent(
    details: ContentDetails,
    isWatchlisted: Boolean,
    onPlay: (Movie, Int, Int) -> Unit,
    onToggleWatchlist: () -> Unit,
) {
    val movie = details.movie
    var selectedSeason by remember(details.seasons) {
        mutableIntStateOf(details.seasons.firstOrNull()?.number ?: 0)
    }
    val season = details.seasons.firstOrNull { it.number == selectedSeason }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Box(Modifier.fillMaxWidth().height(430.dp)) {
                AsyncImage(
                    model = movie.backdropUrl ?: movie.posterUrl,
                    contentDescription = movie.title,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.background),
                        ),
                    ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        movie.title,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        listOfNotNull(
                            movie.releaseDate?.take(4),
                            movie.rating?.let { "★ ${String.format("%.1f", it)}" },
                            movie.country,
                        ).joinToString("  •  "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onPlay(movie, season?.number ?: 0, if (season == null) 0 else 1)
                    },
                    modifier = Modifier.weight(1f),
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
                    onClick = onToggleWatchlist,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        if (isWatchlisted) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                    )
                    Text(if (isWatchlisted) "Saved" else "My List")
                }
            }
        }
        movie.description?.let { synopsis ->
            item {
                Text(
                    synopsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (details.cast.isNotEmpty()) {
            item { CastShelf(details.cast) }
        }
        if (details.seasons.isNotEmpty()) {
            item {
                Text(
                    "Episodes",
                    modifier = Modifier.padding(start = 20.dp, top = 28.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(details.seasons, key = Season::number) { item ->
                        Surface(
                            modifier = Modifier.clickable { selectedSeason = item.number },
                            shape = RoundedCornerShape(12.dp),
                            color = if (item.number == selectedSeason) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ) {
                            Text(
                                "Season ${item.number}",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                color = if (item.number == selectedSeason) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
            season?.let { selected ->
                items(selected.episodeCount, key = { it }) { index ->
                    EpisodeRow(
                        number = index + 1,
                        resolutions = selected.availableResolutions,
                        onClick = { onPlay(movie, selected.number, index + 1) },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun CastShelf(cast: List<CastMember>) {
    Column {
        Text(
            "Cast",
            modifier = Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(cast, key = CastMember::staffId) { person ->
                Column(
                    modifier = Modifier.width(76.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = person.avatarUrl,
                        contentDescription = person.name,
                        modifier = Modifier.size(64.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        person.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(number: Int, resolutions: List<Int>, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(92.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
        }
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text("Episode $number", fontWeight = FontWeight.Bold)
            Text(
                resolutions.joinToString(" • ") { "${it}p" }.ifBlank { "Auto quality" },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
