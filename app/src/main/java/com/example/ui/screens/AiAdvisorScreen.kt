package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CachedStoreThumbnail
import com.example.model.Laptop
import com.example.ui.components.LaptopProductImage
import com.example.ui.components.StatusPill
import com.example.ui.components.TrustedBuyerSafetyBanner
import com.example.ui.components.formatInr
import com.example.ui.components.formatReviewCount
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.AdvisorBudgetChoice
import com.example.viewmodel.AdvisorExtraChoice
import com.example.viewmodel.AdvisorPortabilityChoice
import com.example.viewmodel.AdvisorUseChoice
import com.example.viewmodel.AiAdvisorUiState
import com.example.viewmodel.AiAdvisorViewModel
import com.example.viewmodel.AiLaptopMatch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAdvisorScreen(
    totalCatalogCount: Int,
    storeThumbnails: Map<String, CachedStoreThumbnail>,
    fetchingThumbnailIds: Set<String>,
    onRequestThumbnail: (Laptop) -> Unit,
    onOpenLaptopDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    advisorViewModel: AiAdvisorViewModel = viewModel()
) {
    val prefs by advisorViewModel.preferences.collectAsStateWithLifecycle()
    val uiState by advisorViewModel.uiState.collectAsStateWithLifecycle()
    var followUpInput by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Banner
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "AI Laptop Advisor",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Laptop Advisor",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Confused by model codes? Answer 4 quick questions and Gemini will search all $totalCatalogCount Indian laptops for your top 3.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Guided 4-Question Form
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Q1: Budget
                        AdvisorQuestionSection(
                            stepNumber = "1",
                            question = "What is your budget in ₹?"
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdvisorBudgetChoice.entries.forEach { choice ->
                                    val selected = prefs.budget == choice
                                    FilterChip(
                                        selected = selected,
                                        onClick = { advisorViewModel.selectBudget(choice) },
                                        label = { Text(choice.label) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("advisor_budget_${choice.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Q2: Main Use
                        AdvisorQuestionSection(
                            stepNumber = "2",
                            question = "What will you use this laptop for mostly?"
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdvisorUseChoice.entries.forEach { choice ->
                                    val selected = prefs.useCase == choice
                                    FilterChip(
                                        selected = selected,
                                        onClick = { advisorViewModel.selectUseCase(choice) },
                                        label = { Text(choice.label) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("advisor_use_${choice.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Q3: Battery & Weight
                        AdvisorQuestionSection(
                            stepNumber = "3",
                            question = "How important are battery life & weight?"
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdvisorPortabilityChoice.entries.forEach { choice ->
                                    val selected = prefs.portability == choice
                                    FilterChip(
                                        selected = selected,
                                        onClick = { advisorViewModel.selectPortability(choice) },
                                        label = { Text(choice.label) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("advisor_portability_${choice.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Q4: Extra preference
                        AdvisorQuestionSection(
                            stepNumber = "4",
                            question = "Any extra preference? (optional)"
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdvisorExtraChoice.entries.forEach { choice ->
                                    val selected = prefs.extra == choice
                                    FilterChip(
                                        selected = selected,
                                        onClick = { advisorViewModel.selectExtra(choice) },
                                        label = { Text(choice.label) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = prefs.customNote,
                            onValueChange = advisorViewModel::updateCustomNote,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_custom_note_input"),
                            label = { Text("Anything else? (e.g. 'need numpad', 'no OLED flicker', 'Ubuntu')") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )

                        Button(
                            onClick = advisorViewModel::findTop3Laptops,
                            enabled = uiState !is AiAdvisorUiState.Loading && uiState !is AiAdvisorUiState.Streaming,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("advisor_find_top3_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find My Top 3 Laptops")
                        }
                    }
                }
            }

            // Loading / Streaming / Error / Results States
            when (val state = uiState) {
                is AiAdvisorUiState.Idle -> {
                    item {
                        TrustedBuyerSafetyBanner()
                    }
                }
                is AiAdvisorUiState.Loading, is AiAdvisorUiState.Streaming -> {
                    item {
                        val statusMsg = (state as? AiAdvisorUiState.Streaming)?.statusText
                            ?: "Asking Gemini AI to compare Indian laptops & trusted stores..."
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                is AiAdvisorUiState.Error -> {
                    item {
                        Card(
                            modifier = Modifier.testTag("advisor_error_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = "AI Advisor error",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Could not load AI Advisor response",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                OutlinedButton(
                                    onClick = advisorViewModel::findTop3Laptops,
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry AI Advisor")
                                }
                            }
                        }
                    }
                }
                is AiAdvisorUiState.Success -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Gemini Top 3 Matches (from ${state.candidatePoolCount} laptops)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = state.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    itemsIndexed(state.matches, key = { _, match -> match.laptop.id }) { index, match ->
                        AiRecommendationMatchCard(
                            rank = index + 1,
                            match = match,
                            cachedThumbnail = storeThumbnails[match.laptop.id],
                            isFetchingThumbnail = match.laptop.id in fetchingThumbnailIds,
                            onRequestThumbnail = { onRequestThumbnail(match.laptop) },
                            onOpenLaptopDetail = { onOpenLaptopDetail(match.laptop.id) }
                        )
                    }

                    // Follow-up Questions Conversation Thread
                    if (state.followUps.isNotEmpty()) {
                        itemsIndexed(state.followUps) { _, msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (!msg.isUser) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (msg.isUser) "You" else "Gemini Advisor",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = followUpInput,
                                    onValueChange = { followUpInput = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("advisor_followup_input"),
                                    placeholder = { Text("Ask follow-up (e.g. Which has better screen?)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                IconButton(
                                    onClick = {
                                        val q = followUpInput
                                        followUpInput = ""
                                        advisorViewModel.askFollowUpQuestion(q)
                                    },
                                    enabled = followUpInput.isNotBlank() && !state.isSendingFollowUp,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    if (state.isSendingFollowUp) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Ask follow-up",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AdvisorQuestionSection(
    stepNumber: String,
    question: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                text = question,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiRecommendationMatchCard(
    rank: Int,
    match: AiLaptopMatch,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    onRequestThumbnail: () -> Unit,
    onOpenLaptopDetail: () -> Unit
) {
    val laptop = match.laptop
    val bestOffer = laptop.bestInStockOffer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advisor_match_card_${laptop.id}")
            .clickable(onClick = onOpenLaptopDetail),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (rank == 1) 2.dp else 1.dp,
            color = if (rank == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = "#$rank AI PICK",
                    icon = Icons.Filled.AutoAwesome,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                if (bestOffer != null && bestOffer.isRecommendedTrusted) {
                    val semanticColors = LocalLaptopScoutColors.current
                    StatusPill(
                        text = "${bestOffer.storeName} · ${bestOffer.storeRating}★ Trusted",
                        icon = Icons.Filled.Verified,
                        containerColor = semanticColors.trustedContainer,
                        contentColor = semanticColors.onTrustedContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LaptopProductImage(
                    laptop = laptop,
                    cachedThumbnail = cachedThumbnail,
                    isFetchingThumbnail = isFetchingThumbnail,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier
                        .size(width = 100.dp, height = 76.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = laptop.fullDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "${laptop.userRating} (${formatReviewCount(laptop.reviewCount)}) · ${laptop.ramGb} GB · ${laptop.formattedStorage}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatInr(laptop.lowestPriceOverall),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Text(
                text = match.simpleExplanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            val semanticColors = LocalLaptopScoutColors.current
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semanticColors.trustedContainer.copy(alpha = 0.75f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = semanticColors.trustedGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = match.trustedStoreTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onTrustedContainer
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenLaptopDetail,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("View Full Price Chart & Trusted Stores")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}
