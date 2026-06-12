package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Game
import com.example.ui.theme.ScoreboardGreen
import com.example.ui.theme.ScoreboardYellow

// Data model representing team analytics summary values
data class TeamStatsSummary(
    val teamName: String,
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val totalRunsScored: Int = 0,
    val totalRunsConceded: Int = 0,
    val totalHits: Int = 0,
    val totalErrors: Int = 0
) {
    val winRate: Float
        get() = if (gamesPlayed > 0) wins.toFloat() / gamesPlayed else 0f

    val avgRunsScored: Float
        get() = if (gamesPlayed > 0) totalRunsScored.toFloat() / gamesPlayed else 0f

    val avgHits: Float
        get() = if (gamesPlayed > 0) totalHits.toFloat() / gamesPlayed else 0f
}

@Composable
fun TeamStatsScreen(
    allGames: List<Game>,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    // Map-reduce all stats in Kotlin
    val computedStatsList = remember(allGames) {
        val finished = allGames.filter { it.isFinished }
        val statsMap = mutableMapOf<String, TeamStatsSummary>()

        finished.forEach { game ->
            // 1. Process Away Team
            val away = statsMap.getOrDefault(game.awayTeam, TeamStatsSummary(teamName = game.awayTeam))
            val isAwayWin = game.awayScore > game.homeScore
            val isAwayLoss = game.awayScore < game.homeScore
            
            statsMap[game.awayTeam] = away.copy(
                gamesPlayed = away.gamesPlayed + 1,
                wins = away.wins + (if (isAwayWin) 1 else 0),
                losses = away.losses + (if (isAwayLoss) 1 else 0),
                totalRunsScored = away.totalRunsScored + game.awayScore,
                totalRunsConceded = away.totalRunsConceded + game.homeScore,
                totalHits = away.totalHits + game.awayHits,
                totalErrors = away.totalErrors + game.awayErrors
            )

            // 2. Process Home Team
            val home = statsMap.getOrDefault(game.homeTeam, TeamStatsSummary(teamName = game.homeTeam))
            val isHomeWin = game.homeScore > game.awayScore
            val isHomeLoss = game.homeScore < game.awayScore

            statsMap[game.homeTeam] = home.copy(
                gamesPlayed = home.gamesPlayed + 1,
                wins = home.wins + (if (isHomeWin) 1 else 0),
                losses = home.losses + (if (isHomeLoss) 1 else 0),
                totalRunsScored = home.totalRunsScored + game.homeScore,
                totalRunsConceded = home.totalRunsConceded + game.awayScore,
                totalHits = home.totalHits + game.homeHits,
                totalErrors = home.totalErrors + game.homeErrors
            )
        }

        // Sort by Wins desc, then WinRate desc
        statsMap.values.sortedWith(
            compareByDescending<TeamStatsSummary> { it.wins }
                .thenByDescending { it.winRate }
        )
    }

    // Filter by search query
    val filteredStats = remember(computedStatsList, searchQuery) {
        if (searchQuery.isBlank()) {
            computedStatsList
        } else {
            computedStatsList.filter {
                it.teamName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (computedStatsList.isEmpty()) {
            StatsEmptyState()
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("stats_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with icon
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Leaderboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "球隊數據分析榜",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Search text field filter
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("搜尋隊伍統計資料...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stats_search_input")
                    )
                }

                // List items or empty filter result
                if (filteredStats.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("找不到符合 『$searchQuery』 的隊伍資訊", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(filteredStats, key = { it.teamName }) { stat ->
                        TeamStatsCard(stat = stat)
                    }
                }
            }
        }
    }
}

@Composable
fun TeamStatsCard(stat: TeamStatsSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("team_stats_card_${stat.teamName}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Team primary header: Name + Wins count rank representation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stat.teamName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // WinRate focus badge
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = ScoreboardYellow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "勝率 %.3f".format(stat.winRate),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Main analytic records list row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatColumn(label = "出賽", value = stat.gamesPlayed.toString(), modifier = Modifier.weight(1f))
                StatColumn(label = "勝場", value = stat.wins.toString(), highlightColor = ScoreboardGreen, modifier = Modifier.weight(1f))
                StatColumn(label = "敗場", value = stat.losses.toString(), modifier = Modifier.weight(1f))
                StatColumn(label = "場均得分", value = "%.1f".format(stat.avgRunsScored), modifier = Modifier.weight(1.2f))
                StatColumn(label = "場均安打", value = "%.1f".format(stat.avgHits), modifier = Modifier.weight(1.2f))
            }

            // Secondary footer details: Total metrics
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Text(
                        text = "累積得分: ${stat.totalRunsScored}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "累積失分: ${stat.totalRunsConceded}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "累積失誤: ${stat.totalErrors}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun StatColumn(
    label: String,
    value: String,
    highlightColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

// --- 數據清單為空時的溫馨提示 ---
@Composable
fun StatsEmptyState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .testTag("stats_empty_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ShowChart,
                    contentDescription = "Empty Stats",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(64.dp)
                )

                Text(
                    text = "尚未有統計數據",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "當有比賽完成並結束存檔後，我們的智能數據分析儀將會自動彙整各隊伍的戰局情報與排名榜！",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )
            }
        }
    }
}
