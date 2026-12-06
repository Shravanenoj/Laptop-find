package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CachedStoreThumbnail
import com.example.model.Laptop
import com.example.ui.components.LaptopDealCard

@Composable
fun SavedScreen(
    savedLaptops: List<Laptop>,
    compareIds: List<String>,
    storeThumbnails: Map<String, CachedStoreThumbnail>,
    fetchingThumbnailIds: Set<String>,
    onRequestThumbnail: (Laptop) -> Unit,
    isDurabilityPrioritized: Boolean,
    onOpenLaptopDetail: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onGoToExplore: () -> Unit,
    onPreOrder: (Laptop) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Saved Laptops",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Watch prices & availability across stores",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (savedLaptops.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "No saved laptops yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap the bookmark icon on any laptop to track its deals and stock status.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onGoToExplore,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("saved_browse_button")
                            ) {
                                Text("Find Laptops")
                            }
                        }
                    }
                }
            } else {
                items(savedLaptops, key = { it.id }) { laptop ->
                    LaptopDealCard(
                        laptop = laptop,
                        isSaved = true,
                        isInCompare = laptop.id in compareIds,
                        isDurabilityPrioritized = isDurabilityPrioritized,
                        cachedThumbnail = storeThumbnails[laptop.id],
                        isFetchingThumbnail = laptop.id in fetchingThumbnailIds,
                        onRequestThumbnail = { onRequestThumbnail(laptop) },
                        onCardClick = { onOpenLaptopDetail(laptop.id) },
                        onToggleSave = { onToggleSave(laptop.id) },
                        onToggleCompare = { onToggleCompare(laptop.id) },
                        onPreOrder = { onPreOrder(laptop) }
                    )
                }
            }
        }
    }
}
