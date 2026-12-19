package com.olive.diary.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenTarget: (SearchTarget) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        OliveTopBar(
            title = "Search",
            subtitle = "Days, pages, expenses, habits & reminders",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search notebook…") },
                placeholder = { Text("Keyword, #tag, expense item, date…") },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        TextButton(onClick = { viewModel.setQuery("") }) {
                            Text("Clear", color = palette.primary)
                        }
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SearchScope.entries.forEach { scope ->
                    val selected = state.scope == scope
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.primary else palette.surfaceCard)
                            .border(
                                1.dp,
                                if (selected) palette.primary else palette.border,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { viewModel.setScope(scope) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = scope.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) palette.onPrimary else palette.ink,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.query.isBlank()) {
                if (state.tags.isNotEmpty()) {
                    item {
                        Text(
                            text = "Tags Found in Notebook",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.mutedInk,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.tags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.surfaceCard)
                                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                        .clickable { viewModel.setQuery(tag) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(text = tag, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                                }
                            }
                        }
                    }
                }
                item {
                    PaperCard {
                        Text(
                            text = "Type any word, #tag, expense item, habit, or reminder to search offline across your active profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedInk,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else if (state.results.isEmpty()) {
                item {
                    PaperCard {
                        Text(
                            text = "No matches for \"${state.query.trim()}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedInk,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "${state.results.size} result(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.mutedInk,
                    )
                }
                items(state.results, key = { it.id }) { hit ->
                    PaperCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTarget(hit.target) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = hit.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = hit.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            if (hit.snippet.isNotBlank()) {
                                Text(
                                    text = hit.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
