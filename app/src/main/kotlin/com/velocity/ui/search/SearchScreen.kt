package com.velocity.ui.search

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.SubjectType
import com.velocity.ui.common.PosterCard
import kotlinx.coroutines.launch

@Composable
fun SearchRoute(
    onDetails: (Movie) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val selectedType by viewModel.type.collectAsStateWithLifecycle()
    val results = viewModel.results.collectAsLazyPagingItems()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(top = 12.dp),
    ) {
        Text(
            text = "Discover",
            modifier = Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Black,
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::updateQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            placeholder = { Text("Search movies and series") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
        )
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TypeChip("All", selectedType == null) { viewModel.updateType(null) }
            TypeChip("Movies", selectedType == SubjectType.MOVIE) {
                viewModel.updateType(SubjectType.MOVIE)
            }
            TypeChip("Series", selectedType == SubjectType.SERIES) {
                viewModel.updateType(SubjectType.SERIES)
            }
        }

        when {
            query.trim().length < 2 -> SearchPrompt()
            results.loadState.refresh is LoadState.Loading -> LoadingGrid()
            results.loadState.refresh is LoadState.Error && results.itemCount == 0 -> {
                val error = results.loadState.refresh as LoadState.Error
                SearchError(error.error.message ?: "Search failed") { results.retry() }
            }
            results.itemCount == 0 -> SearchError("No playable matches found.") { results.refresh() }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(126.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(
                        count = results.itemCount,
                        key = { index -> results.peek(index)?.subjectId ?: "placeholder-$index" },
                    ) { index ->
                        results[index]?.let { movie ->
                            PosterCard(
                                movie = movie,
                                onClick = {
                                    scope.launch {
                                        viewModel.remember(movie)
                                        onDetails(movie)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (results.loadState.append is LoadState.Loading) {
                        item { CircularProgressIndicator(Modifier.padding(24.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun SearchPrompt() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            "Search the resolver-compatible catalog",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadingGrid() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun SearchError(message: String, retry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.TextButton(onClick = retry) { Text("Try again") }
        }
    }
}
