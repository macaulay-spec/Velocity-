package com.velocity.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velocity.core.domain.model.ContinueWatchingItem
import com.velocity.core.domain.model.Movie
import com.velocity.ui.common.PosterCard

@Composable
fun LibraryRoute(
    onDetails: (Movie) -> Unit,
    onPlay: (Movie, Int, Int) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Text(
            "My Velocity",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Black,
        )
        TabRow(selectedTabIndex = selectedTab) {
            listOf("Watchlist", "Continue", "Downloads").forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) },
                )
            }
        }
        when (selectedTab) {
            0 -> MovieGrid(
                movies = state.watchlist,
                emptyMessage = "Your watchlist is waiting.",
                onClick = onDetails,
            )
            1 -> ContinueGrid(
                items = state.continueWatching,
                emptyMessage = "Start watching something and it will appear here.",
                onClick = onPlay,
            )
            else -> {
                if (state.downloads.isEmpty()) {
                    EmptyLibrary("Offline downloads will appear here.")
                } else {
                    Column(Modifier.padding(20.dp)) {
                        state.downloads.forEach { download ->
                            Text(download.title, fontWeight = FontWeight.Bold)
                            Text(
                                "${download.status} • ${(download.progress * 100).toInt()}%",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieGrid(
    movies: List<Movie>,
    emptyMessage: String,
    onClick: (Movie) -> Unit,
) {
    if (movies.isEmpty()) {
        EmptyLibrary(emptyMessage)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(126.dp),
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(movies, key = Movie::subjectId) { movie ->
            PosterCard(movie, onClick = { onClick(movie) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ContinueGrid(
    items: List<ContinueWatchingItem>,
    emptyMessage: String,
    onClick: (Movie, Int, Int) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyLibrary(emptyMessage)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(126.dp),
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(items, key = { it.movie.subjectId }) { item ->
            PosterCard(
                movie = item.movie,
                onClick = { onClick(item.movie, item.season, item.episode) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmptyLibrary(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
