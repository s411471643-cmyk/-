package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Game
import com.example.data.model.PlayRecord
import com.example.ui.theme.ScoreboardGreen
import com.example.ui.theme.ScoreboardRed
import com.example.ui.theme.ScoreboardYellow
import com.example.ui.viewmodel.BaseballViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreboardScreen(
    viewModel: BaseballViewModel,
    activeGame: Game?,
    activePlayRecords: List<PlayRecord>,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (activeGame == null) {
            GameSetupView(
                onStartGame = { away, home, awayList, homeList ->
                    viewModel.startNewGame(away, home, awayList, homeList)
                }
            )
        } else {
            var showFinishConfirmDialog by remember { mutableStateOf(false) }

            if (showFinishConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showFinishConfirmDialog = false },
                    title = { Text("結束當前比賽") },
                    text = { Text("您確定要提早或正常結束這場比賽，將當前比分存入歷史紀錄嗎？結束後將無法再修改記分。") },
                    confirmButton = {
                        Button(
                            onClick = {
                                showFinishConfirmDialog = false
                                viewModel.finishCurrentGame()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("確認結束")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showFinishConfirmDialog = false }) {
                            Text("取消")
                        }
                    }
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Always-visible Header Bar with prominent "結束比賽" action
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SportsBaseball,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "當前賽事：實時記分中",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Button(
                            onClick = { showFinishConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("top_finish_game_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "結束比賽", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("結束比賽", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("active_scoreboard_scroll"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. LED Info-Scoreboard Card
                    item {
                        ScoreboardLedCard(game = activeGame)
                    }

                    // 2. Line Scores Grid (Inning by Inning Detail)
                    item {
                        InningLineScoresCard(game = activeGame)
                    }

                    // 先發九人名單 (Lineups card)
                    item {
                        LineupsCard(
                            game = activeGame,
                            onSaveLineups = { awayLines, homeLines ->
                                viewModel.updateLineups(awayLines, homeLines)
                            }
                        )
                    }

                    // 3. Diamond & Pitch Counter Panel
                    item {
                        DiamondAndCountersPanel(
                            game = activeGame,
                            onStrikeClick = { viewModel.addStrike() },
                            onBallClick = { viewModel.addBall() },
                            onOutClick = { viewModel.addOut() },
                            onBaseClick = { base -> viewModel.toggleBaseRunner(base) },
                            onResetCountClick = { viewModel.resetCurrentCounts() },
                            onSwitchSideClick = {
                                coroutineScope.launch { viewModel.switchSide() }
                            }
                        )
                    }

                    // 4. Quick Record Operations Toolbar
                    item {
                        PlayOperationsPanel(
                            viewModel = viewModel,
                            game = activeGame
                        )
                    }

                    // 手動數據修正面板 (Manual Correction Card)
                    item {
                        ManualAdjustmentCard(
                            game = activeGame,
                            onAdjustBalls = { viewModel.updateBalls(it) },
                            onAdjustStrikes = { viewModel.updateStrikes(it) },
                            onAdjustOuts = { viewModel.updateOuts(it) },
                            onAdjustInningScore = { inning, isTop, newScore ->
                                viewModel.updateInningScoreManually(inning, isTop, newScore)
                            }
                        )
                    }

                    // 5. Play logs and timeline title
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "本場賽事日誌",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Button(
                                onClick = { showFinishConfirmDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("finish_game_button")
                            ) {
                                Icon(Icons.Default.SportsBaseball, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("結算此場比賽")
                            }
                        }
                    }

                    // 6. Recent log entries
                    if (activePlayRecords.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("等待進攻 play 紀錄...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        items(activePlayRecords) { record ->
                            PlayRecordItem(record = record)
                        }
                    }
                }
            }
        }
    }
}

// --- 遊戲建立畫面 ---
@Composable
fun GameSetupView(
    onStartGame: (String, String, List<String>, List<String>) -> Unit
) {
    var awayTeam by remember { mutableStateOf("") }
    var homeTeam by remember { mutableStateOf("") }

    var showLineupSetup by remember { mutableStateOf(false) }
    var awayLineupList by remember { mutableStateOf(List(9) { "" }) }
    var homeLineupList by remember { mutableStateOf(List(9) { "" }) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .testTag("game_setup_card"),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SportsBaseball,
                    contentDescription = "Baseball Setup",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )

                Text(
                    text = "開始一場新比賽",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "請輸入參賽球隊名稱，展開您的棒球實時分數紀錄",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = awayTeam,
                    onValueChange = { awayTeam = it },
                    label = { Text("客隊名稱 (先攻)") },
                    placeholder = { Text("例如：兄弟象") },
                    leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("away_team_input")
                )

                OutlinedTextField(
                    value = homeTeam,
                    onValueChange = { homeTeam = it },
                    label = { Text("主隊名稱 (後攻)") },
                    placeholder = { Text("例如：味全龍") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_team_input")
                )

                // Lineup Setup Toggle Button
                TextButton(
                    onClick = { showLineupSetup = !showLineupSetup },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        imageVector = if (showLineupSetup) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showLineupSetup) "隱藏九人名單設定" else "設定先發九人名單 (選填)")
                }

                AnimatedVisibility(visible = showLineupSetup) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("棒次", modifier = Modifier.weight(0.5f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("客隊選手", modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("主隊選手", modifier = Modifier.weight(1.5f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            }
                            
                            for (i in 0..8) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(0.5f)
                                            .size(24.dp)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), shape = CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${i + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    
                                    OutlinedTextField(
                                        value = awayLineupList[i],
                                        onValueChange = { v ->
                                            awayLineupList = awayLineupList.toMutableList().apply { set(i, v) }
                                        },
                                        placeholder = { Text("第${i+1}棒", fontSize = 11.sp) },
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                                        modifier = Modifier.weight(1.5f).height(38.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        )
                                    )
                                    
                                    OutlinedTextField(
                                        value = homeLineupList[i],
                                        onValueChange = { v ->
                                            homeLineupList = homeLineupList.toMutableList().apply { set(i, v) }
                                        },
                                        placeholder = { Text("第${i+1}棒", fontSize = 11.sp) },
                                        singleLine = true,
                                        textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                                        modifier = Modifier.weight(1.5f).height(38.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        onStartGame(
                            awayTeam.trim().ifEmpty { "客隊" },
                            homeTeam.trim().ifEmpty { "主隊" },
                            awayLineupList.mapIndexed { idx, name -> name.trim().ifEmpty { "${idx + 1}棒" } },
                            homeLineupList.mapIndexed { idx, name -> name.trim().ifEmpty { "${idx + 1}棒" } }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_game_submit"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "開球！開始全紀錄",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

// --- LED 經典大螢幕效果 Card ---
@Composable
fun ScoreboardLedCard(game: Game) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Inning Indicator + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${game.currentInning}局" + (if (game.isTopInning) "上 (先攻)" else "下 (後攻)"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "正在進行比賽中的計分板",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Teams scores panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Away team score
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = game.awayTeam,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = game.awayScore.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (game.isTopInning) ScoreboardGreen else MaterialTheme.colorScheme.onSurface
                    )
                }

                // VS center badge
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Home team score
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = game.homeTeam,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = game.homeScore.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (!game.isTopInning) ScoreboardGreen else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Hits and Errors summary Info row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Text(
                    text = "客隊： ${game.awayHits} 安打 • ${game.awayErrors} 失誤",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "主隊： ${game.homeHits} 安打 • ${game.homeErrors} 失誤",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// --- 完整的棒球 Line Score Card ---
@Composable
fun InningLineScoresCard(game: Game) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = "局分明細計分板",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            val scrollState = rememberScrollState()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                // Table Columns list
                Column(
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text("球隊", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.awayTeam, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight(), maxLines = 1)
                    Text(game.homeTeam, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight(), maxLines = 1)
                }

                // Innings columns 1..9 (or more if extended)
                val totalInningsToShow = maxOf(9, game.currentInning)
                val awayInnings = game.getAwayInnings()
                val homeInnings = game.getHomeInnings()

                for (i in 1..totalInningsToShow) {
                    Column(
                        modifier = Modifier
                            .width(36.dp)
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = i.toString(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.height(28.dp).wrapContentHeight()
                        )

                        // Away Inning Score i
                        val awayScoreText = if (i <= awayInnings.size) awayInnings[i - 1] else " "
                        Text(
                            text = awayScoreText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .height(28.dp)
                                .fillMaxWidth()
                                .background(
                                    if (game.isTopInning && game.currentInning == i) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                                    RoundedCornerShape(4.dp)
                                )
                                .wrapContentHeight()
                        )

                        // Home Inning Score i
                        val homeScoreText = if (i <= homeInnings.size) homeInnings[i - 1] else " "
                        Text(
                            text = homeScoreText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .height(28.dp)
                                .fillMaxWidth()
                                .background(
                                    if (!game.isTopInning && game.currentInning == i) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                                    RoundedCornerShape(4.dp)
                                )
                                .wrapContentHeight()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Stats summaries columns (R, H, E)
                // R
                Column(
                    modifier = Modifier
                        .width(42.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("R", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.awayScore.toString(), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.homeScore.toString(), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                }
                Spacer(modifier = Modifier.width(4.dp))
                // H
                Column(
                    modifier = Modifier
                        .width(42.dp)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("H", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.awayHits.toString(), fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.homeHits.toString(), fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                }
                Spacer(modifier = Modifier.width(4.dp))
                // E
                Column(
                    modifier = Modifier
                        .width(42.dp)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("E", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.awayErrors.toString(), fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                    Text(game.homeErrors.toString(), fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(28.dp).wrapContentHeight())
                }
            }
        }
    }
}

// --- 跑壘圖+好壞出局計數二進一面板 ---
@Composable
fun DiamondAndCountersPanel(
    game: Game,
    onStrikeClick: () -> Unit,
    onBallClick: () -> Unit,
    onOutClick: () -> Unit,
    onBaseClick: (Int) -> Unit,
    onResetCountClick: () -> Unit,
    onSwitchSideClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Area: Animated Baseball Diamond Base runner Status (takes weight 1.2)
        Card(
            modifier = Modifier
                .weight(1.2f)
                .height(200.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "壘包狀態 (點擊可手動修正)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Classic diamond coordinate layout
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Line background drawing the inner field square
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .rotate(45f)
                            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    )

                    // 2nd Base (top center)
                    BaseDiamond(
                        isOccupied = game.runnerSecond,
                        label = "二",
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .clickable { onBaseClick(2) }
                    )

                    // 3rd Base (center left)
                    BaseDiamond(
                        isOccupied = game.runnerThird,
                        label = "三",
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clickable { onBaseClick(3) }
                    )

                    // 1st Base (center right)
                    BaseDiamond(
                        isOccupied = game.runnerFirst,
                        label = "一",
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clickable { onBaseClick(1) }
                    )

                    // Home Plate (bottom center)
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.BottomCenter)
                            .background(Color.White, RoundedCornerShape(2.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "本",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF333333)
                        )
                    }
                }
            }
        }

        // Right Area: LED Counts & Reset Side Buttons (takes weight 1)
        Card(
            modifier = Modifier
                .weight(1f)
                .height(200.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // S, B, O Counts Panel
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CountRow(
                        label = "B",
                        count = game.balls,
                        maxCount = 3,
                        dotColor = ScoreboardGreen
                    )
                    CountRow(
                        label = "S",
                        count = game.strikes,
                        maxCount = 2,
                        dotColor = ScoreboardYellow
                    )
                    CountRow(
                        label = "O",
                        count = game.outs,
                        maxCount = 2,
                        dotColor = ScoreboardRed
                    )
                }

                // Counter control mini utilities
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetCountClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    ) {
                        Text("重置OB", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onSwitchSideClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("換避", fontSize = 11.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

// --- 單個壘包元件 ---
@Composable
fun BaseDiamond(
    isOccupied: Boolean,
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .rotate(45f)
            .background(
                color = if (isOccupied) ScoreboardYellow else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(4.dp)
            )
            .border(
                1.5.dp,
                if (isOccupied) ScoreboardGreen else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(4.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Rotate back to make text flat
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isOccupied) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(-45f)
        )
    }
}

// --- 好壞球/出局數 單一列 LED 元件 ---
@Composable
fun CountRow(
    label: String,
    count: Int,
    maxCount: Int,
    dotColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Label (e.g. B, S, O)
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(16.dp)
        )

        // Bullets List
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 1..maxCount) {
                val isActive = i <= count
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) dotColor else Color.Black.copy(alpha = 0.25f)
                        )
                        .border(1.dp, if (isActive) Color.White.copy(alpha = 0.6f) else Color.Transparent, CircleShape)
                )
            }
        }
    }
}

// --- 工具操作按鍵區 (安打, 記錄, 自訂) ---
@Composable
fun PlayOperationsPanel(
    viewModel: BaseballViewModel,
    game: Game
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "實時比賽動作面板",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Primary Counts adding buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.addStrike() },
                    colors = ButtonDefaults.buttonColors(containerColor = ScoreboardYellow),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_strike"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("好球 (Strike)", fontWeight = FontWeight.Bold, color = Color.Black, fontSize = 13.sp)
                }

                Button(
                    onClick = { viewModel.addBall() },
                    colors = ButtonDefaults.buttonColors(containerColor = ScoreboardGreen),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_ball"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("壞球 (Ball)", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                }

                Button(
                    onClick = { viewModel.addOut() },
                    colors = ButtonDefaults.buttonColors(containerColor = ScoreboardRed),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_out"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("出局 (Out)", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Hits quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.recordHit(1) },
                    modifier = Modifier.weight(1f).height(40.dp).testTag("btn_hit_1b"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("1B 安打", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { viewModel.recordHit(2) },
                    modifier = Modifier.weight(1f).height(40.dp).testTag("btn_hit_2b"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("2B 安打", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { viewModel.recordHit(3) },
                    modifier = Modifier.weight(1f).height(40.dp).testTag("btn_hit_3b"),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("3B 安打", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { viewModel.recordHit(4) },
                    modifier = Modifier.weight(1f).height(40.dp).testTag("btn_hit_hr"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("HR 全壘打", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            // Tactical & Special Actions (featuring Sacrifice Fly)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.recordSacrificeFly() },
                    modifier = Modifier.weight(1.2f).height(38.dp).testTag("btn_sac_fly"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("高飛犧牲打", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { viewModel.recordCustomAction("擊球員擊出安全犧牲觸擊 (短打成功)", isOut = true) },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("犧牲短打", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.recordCustomAction("打者擊出雙殺打，攻勢受挫", isOut = true) },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("雙殺打", fontSize = 11.sp)
                }
            }

            // Secondary log actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.recordCustomAction("擊球員擊出滾地球出局", isOut = true) },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("滾地出局", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.recordCustomAction("擊球員敲出高飛球遭到接殺", isOut = true) },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("飛球接殺", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.recordCustomAction("觸身球 (HBP) 保送", isError = false) },
                    modifier = Modifier.weight(1.1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("觸身球保送", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { viewModel.addError(isHomeTeam = !game.isTopInning) },
                    modifier = Modifier.weight(0.9f).height(38.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("失誤 E+1", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- 單個 PlayRecord 清單 Item ---
@Composable
fun PlayRecordItem(record: PlayRecord) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("play_record_item_${record.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left icon representing state
            val inningText = "${record.inning}局" + if (record.isTopInning) "上" else "下"
            Column(
                modifier = Modifier.width(52.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = inningText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                val isSwap = record.description.contains("攻守交換") || record.description.contains("比賽開始")
                Icon(
                    imageVector = if (isSwap) Icons.Default.SwapCalls else Icons.Default.Adjust,
                    contentDescription = null,
                    tint = if (isSwap) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Text info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (record.description.contains("安打") || record.description.contains("全壘打")) FontWeight.Bold else FontWeight.Normal
                )
                
                // Timestamp and inline score text overlay
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(record.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = record.scoreText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun LineupsCard(
    game: Game,
    onSaveLineups: (List<String>, List<String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    
    // Lineup state holders for editing, react to DB updates
    var awayListState by remember(game.awayLineup) { mutableStateOf(game.getAwayLineupList()) }
    var homeListState by remember(game.homeLineup) { mutableStateOf(game.getHomeLineupList()) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FormatListNumbered,
                        contentDescription = "Starting Lineups",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "先發九人棒次名單",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (expanded) {
                        TextButton(
                            onClick = { 
                                if (isEditing) {
                                    onSaveLineups(awayListState, homeListState)
                                    isEditing = false
                                } else {
                                    isEditing = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(if (isEditing) "儲存名單" else "更換/編命名單", fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    
                    // Table Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "棒次",
                            modifier = Modifier.weight(0.5f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${game.awayTeam} (先攻)",
                            modifier = Modifier.weight(1.5f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${game.homeTeam} (後攻)",
                            modifier = Modifier.weight(1.5f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    
                    // 9 Rows of batters
                    for (i in 0..8) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .background(
                                    if (i % 2 == 0) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                    else Color.Transparent,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Row number
                            Box(
                                modifier = Modifier
                                    .weight(0.5f)
                                    .size(24.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), shape = CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${i + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            
                            // Away batter cell
                            if (isEditing) {
                                OutlinedTextField(
                                    value = awayListState[i],
                                    onValueChange = { newValue ->
                                        awayListState = awayListState.toMutableList().apply { set(i, newValue) }
                                    },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                                    modifier = Modifier.weight(1.5f).height(38.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    shape = RoundedCornerShape(6.dp)
                                )
                            } else {
                                Text(
                                    text = game.getAwayLineupList().getOrElse(i) { "${i+1}棒" },
                                    modifier = Modifier.weight(1.5f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            
                            // Home batter cell
                            if (isEditing) {
                                OutlinedTextField(
                                    value = homeListState[i],
                                    onValueChange = { newValue ->
                                        homeListState = homeListState.toMutableList().apply { set(i, newValue) }
                                    },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                                    modifier = Modifier.weight(1.5f).height(38.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    shape = RoundedCornerShape(6.dp)
                                )
                            } else {
                                Text(
                                    text = game.getHomeLineupList().getOrElse(i) { "${i+1}棒" },
                                    modifier = Modifier.weight(1.5f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManualAdjustmentCard(
    game: Game,
    onAdjustBalls: (Int) -> Unit,
    onAdjustStrikes: (Int) -> Unit,
    onAdjustOuts: (Int) -> Unit,
    onAdjustInningScore: (Int, Boolean, Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header clickable to expand/collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Manual Adjustments",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "手動數據修正 (好壞、出局、分數)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // 1. Balls, Strikes, Outs Incrementor
                    Text(
                        text = "好壞球與出局數修正",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Balls Adjuster
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("壞球 (Ball)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledIconButton(
                                    onClick = { onAdjustBalls(game.balls - 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "減少壞球", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = game.balls.toString(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                FilledIconButton(
                                    onClick = { onAdjustBalls(game.balls + 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "增加壞球", modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Strikes Adjuster
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("好球 (Strike)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledIconButton(
                                    onClick = { onAdjustStrikes(game.strikes - 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "減少好球", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = game.strikes.toString(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                FilledIconButton(
                                    onClick = { onAdjustStrikes(game.strikes + 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "增加好球", modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Outs Adjuster
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("出局 (Out)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledIconButton(
                                    onClick = { onAdjustOuts(game.outs - 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "減少出局", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = game.outs.toString(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                FilledIconButton(
                                    onClick = { onAdjustOuts(game.outs + 1) },
                                    modifier = Modifier.size(32.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "增加出局", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    // 2. Inning Scores Adjuster
                    Text(
                        text = "每局得分修正",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    var selectedInningToEdit by remember { mutableStateOf(1) }
                    val totalInningsAvailable = maxOf(9, game.currentInning)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("選擇局數:", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(2.5f)
                        ) {
                            FilledIconButton(
                                onClick = { if (selectedInningToEdit > 1) selectedInningToEdit-- },
                                modifier = Modifier.size(32.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "上一局")
                            }
                            Text(
                                text = "第 $selectedInningToEdit 局",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(60.dp),
                                textAlign = TextAlign.Center
                            )
                            FilledIconButton(
                                onClick = { if (selectedInningToEdit < totalInningsAvailable) selectedInningToEdit++ },
                                modifier = Modifier.size(32.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "下一局")
                            }
                        }
                    }

                    val awayInnings = game.getAwayInnings()
                    val homeInnings = game.getHomeInnings()

                    val awayInningVal = if (selectedInningToEdit <= awayInnings.size) {
                        awayInnings[selectedInningToEdit - 1].toIntOrNull() ?: 0
                    } else 0

                    val homeInningVal = if (selectedInningToEdit <= homeInnings.size) {
                        homeInnings[selectedInningToEdit - 1].toIntOrNull() ?: 0
                    } else 0

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${game.awayTeam} (客隊)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1.5f)
                            ) {
                                FilledIconButton(
                                    onClick = { onAdjustInningScore(selectedInningToEdit, true, (awayInningVal - 1).coerceAtLeast(0)) },
                                    modifier = Modifier.size(28.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "減少得分", modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = awayInningVal.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(28.dp),
                                    textAlign = TextAlign.Center
                                )
                                FilledIconButton(
                                    onClick = { onAdjustInningScore(selectedInningToEdit, true, awayInningVal + 1) },
                                    modifier = Modifier.size(28.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "增加得分", modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${game.homeTeam} (主隊)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1.5f)
                            ) {
                                FilledIconButton(
                                    onClick = { onAdjustInningScore(selectedInningToEdit, false, (homeInningVal - 1).coerceAtLeast(0)) },
                                    modifier = Modifier.size(28.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "減少得分", modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = homeInningVal.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(28.dp),
                                    textAlign = TextAlign.Center
                                )
                                FilledIconButton(
                                    onClick = { onAdjustInningScore(selectedInningToEdit, false, homeInningVal + 1) },
                                    modifier = Modifier.size(28.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "增加得分", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
