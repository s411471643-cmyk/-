package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScoreboardScreen
import com.example.ui.screens.TeamStatsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.BaseballViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BaseballViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                var currentTab by remember { mutableStateOf(0) }

                // Observe ViewModel reactive flows
                val activeGame by viewModel.activeGame.collectAsState()
                val activePlayRecords by viewModel.activePlayRecords.collectAsState()
                val allGames by viewModel.allGames.collectAsState()
                val selectedGameId by viewModel.selectedGameId.collectAsState()
                val selectedGamePlayRecords by viewModel.selectedGamePlayRecords.collectAsState()

                // Auto-switch tab to Scoreboard inside game if a new game is created
                LaunchedEffect(activeGame) {
                    if (activeGame != null) {
                        currentTab = 0
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = { Icon(Icons.Default.SportsBaseball, contentDescription = "記分板") },
                                label = { Text("實時記分") },
                                modifier = Modifier.testTag("nav_tab_scoreboard")
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = { Icon(Icons.Default.History, contentDescription = "賽事歷史") },
                                label = { Text("賽事歷史") },
                                modifier = Modifier.testTag("nav_tab_history")
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.Leaderboard, contentDescription = "隊伍數據") },
                                label = { Text("隊伍數據") },
                                modifier = Modifier.testTag("nav_tab_stats")
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            0 -> ScoreboardScreen(
                                viewModel = viewModel,
                                activeGame = activeGame,
                                activePlayRecords = activePlayRecords
                            )
                            1 -> HistoryScreen(
                                allGames = allGames,
                                selectedGameId = selectedGameId,
                                selectedGamePlayRecords = selectedGamePlayRecords,
                                onSelectGame = { viewModel.selectHistoryGame(it) },
                                onDeleteGame = { viewModel.deleteGame(it) }
                            )
                            2 -> TeamStatsScreen(
                                allGames = allGames
                            )
                        }
                    }
                }
            }
        }
    }
}
