package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.BaseballDatabase
import com.example.data.model.Game
import com.example.data.model.PlayRecord
import com.example.data.repository.BaseballRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BaseballViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BaseballRepository

    val allGames: StateFlow<List<Game>>
    val activeGame: StateFlow<Game?>
    
    // 當前選取以查看詳細記錄的歷史遊戲 ID
    private val _selectedGameId = MutableStateFlow<Int?>(null)
    val selectedGameId: StateFlow<Int?> = _selectedGameId.asStateFlow()

    init {
        val database = BaseballDatabase.getDatabase(application)
        repository = BaseballRepository(database.baseballDao())
        
        allGames = repository.allGames.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        activeGame = repository.activeGame.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )
    }

    // 當前選中歷史遊戲的詳細 PlayRecord 串流
    val selectedGamePlayRecords: StateFlow<List<PlayRecord>> = _selectedGameId
        .flatMapLatest { gameId ->
            if (gameId != null) {
                repository.getPlayRecords(gameId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // 當前進行中遊戲的 PlayRecord 串流
    val activePlayRecords: StateFlow<List<PlayRecord>> = activeGame
        .flatMapLatest { game ->
            if (game != null) {
                repository.getPlayRecords(game.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun selectHistoryGame(gameId: Int?) {
        _selectedGameId.value = gameId
    }

    // --- 創建與結束遊戲 ---
    fun startNewGame(
        awayTeam: String,
        homeTeam: String,
        awayList: List<String> = emptyList(),
        homeList: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val aLineup = if (awayList.size == 9) awayList.joinToString(",") else "一棒,二棒,三棒,四棒,五棒,六棒,七棒,八棒,九棒"
            val hLineup = if (homeList.size == 9) homeList.joinToString(",") else "一棒,二棒,三棒,四棒,五棒,六棒,七棒,八棒,九棒"
            val emptyGame = Game(
                awayTeam = awayTeam.ifBlank { "客隊" },
                homeTeam = homeTeam.ifBlank { "主隊" },
                awayInningScores = "0",
                homeInningScores = "0",
                awayLineup = aLineup,
                homeLineup = hLineup
            )
            val id = repository.insertGame(emptyGame)
            
            // 寫入初始日誌
            val initLog = PlayRecord(
                gameId = id.toInt(),
                inning = 1,
                isTopInning = true,
                description = "比賽開始！由 ${emptyGame.awayTeam} 對決 ${emptyGame.homeTeam}",
                scoreText = "客 0 - 0 主"
            )
            repository.insertPlayRecord(initLog)
        }
    }

    fun updateLineups(awayList: List<String>, homeList: List<String>) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = game.copy(
                awayLineup = awayList.joinToString(","),
                homeLineup = homeList.joinToString(",")
            )
            repository.updateGame(updated)
        }
    }

    fun finishCurrentGame() {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = game.copy(
                isFinished = true,
                strikes = 0,
                balls = 0,
                outs = 0,
                runnerFirst = false,
                runnerSecond = false,
                runnerThird = false
            )
            repository.updateGame(updated)
            
            // 寫入結束日誌
            val endLog = PlayRecord(
                gameId = game.id,
                inning = game.currentInning,
                isTopInning = game.isTopInning,
                description = "比賽結束！終場比分 ${game.awayTeam} ${updated.awayScore} : ${updated.homeScore} ${game.homeTeam}",
                scoreText = "客 ${updated.awayScore} - ${updated.homeScore} 主"
            )
            repository.insertPlayRecord(endLog)
        }
    }

    fun deleteGame(gameId: Int) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
            if (_selectedGameId.value == gameId) {
                _selectedGameId.value = null
            }
        }
    }

    // --- 實時記分核心邏輯 ---
    
    // 滿球數重置
    private fun clearPitchCount(game: Game): Game {
        return game.copy(strikes = 0, balls = 0)
    }

    // 換局 (Change Side)
    suspend fun switchSide() {
        val game = activeGame.value ?: return
        
        val nextIsTop = !game.isTopInning
        val nextInning = if (game.isTopInning) game.currentInning else game.currentInning + 1
        
        // 確保下半局或下一局的分數槽備妥
        var updated = game.copy(
            currentInning = nextInning,
            isTopInning = nextIsTop,
            strikes = 0,
            balls = 0,
            outs = 0,
            runnerFirst = false,
            runnerSecond = false,
            runnerThird = false
        )
        
        // 擴充 init score
        updated = updated.updateInningScore(nextInning, nextIsTop, 0)
        
        repository.updateGame(updated)
        
        val desc = "攻守交換，進入 ${nextInning} 局" + (if (nextIsTop) "上 (輪由 ${game.awayTeam} 進攻)" else "下 (輪由 ${game.homeTeam} 進攻)")
        logAction(updated.id, nextInning, nextIsTop, desc, updated)
    }

    // 檢查並設定再見分強制結束
    private fun checkAndSetWalkOff(g: Game): Game {
        if (!g.isFinished && !g.isTopInning && g.currentInning >= 9 && g.homeScore > g.awayScore) {
            return g.copy(
                isFinished = true,
                strikes = 0,
                balls = 0,
                outs = 0,
                runnerFirst = false,
                runnerSecond = false,
                runnerThird = false
            )
        }
        return g
    }

    private suspend fun writeEndLogMessage(g: Game) {
        val endLog = PlayRecord(
            gameId = g.id,
            inning = g.currentInning,
            isTopInning = g.isTopInning,
            description = "比賽結束！終場比分 ${g.awayTeam} ${g.awayScore} : ${g.homeScore} ${g.homeTeam}",
            scoreText = "客 ${g.awayScore} - ${g.homeScore} 主"
        )
        repository.insertPlayRecord(endLog)
    }

    // 當前好球 (Strike)
    fun addStrike() {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val nextStrikes = game.strikes + 1
            if (nextStrikes >= 3) {
                // 三振出局
                val updatedWithOut = addOutInternal(game.copy(strikes = 0, balls = 0), "奪下三振！擊球員遭到三振出局")
                repository.updateGame(updatedWithOut)
            } else {
                repository.updateGame(game.copy(strikes = nextStrikes))
            }
        }
    }

    // 當前壞球 (Ball)
    fun addBall() {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val nextBalls = game.balls + 1
            if (nextBalls >= 4) {
                // 四壞球保送
                val baseUpdated = advanceRunnersOnWalk(game)
                val finalUpdated = clearPitchCount(baseUpdated)
                val finalChecked = checkAndSetWalkOff(finalUpdated)
                repository.updateGame(finalChecked)
                if (finalChecked.isFinished) {
                    logAction(finalChecked.id, finalChecked.currentInning, finalChecked.isTopInning, "四壞球保送，擠回再見分！主隊獲勝，比賽結束！", finalChecked)
                    writeEndLogMessage(finalChecked)
                } else {
                    logAction(finalChecked.id, finalChecked.currentInning, finalChecked.isTopInning, "四壞球保送，擊球員安全上到一壘", finalChecked)
                }
            } else {
                repository.updateGame(game.copy(balls = nextBalls))
            }
        }
    }

    // 手動或自動增加出局數 (Out)
    fun addOut(customMessage: String? = null) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val msg = customMessage ?: "擊球員出局"
            val updated = addOutInternal(game, msg)
            repository.updateGame(updated)
        }
    }

    private suspend fun addOutInternal(game: Game, description: String): Game {
        val nextOuts = game.outs + 1
        var g = game.copy(strikes = 0, balls = 0)
        
        if (nextOuts >= 3) {
            g = g.copy(outs = 3)
            
            // 檢查是否九局(或以上)結束且分出勝負
            if (g.currentInning >= 9) {
                if (g.isTopInning && g.homeScore > g.awayScore) {
                    // Case B: 九局上完成，主隊領先，免打下半局，比賽直接結束！
                    val finished = g.copy(
                        isFinished = true,
                        strikes = 0,
                        balls = 0,
                        outs = 0,
                        runnerFirst = false,
                        runnerSecond = false,
                        runnerThird = false
                    )
                    logAction(finished.id, g.currentInning, g.isTopInning, "$description (三人出局，九局上半結束，主隊 ${finished.homeTeam} 勝利！)", finished)
                    writeEndLogMessage(finished)
                    return finished
                } else if (!g.isTopInning && g.homeScore != g.awayScore) {
                    // Case C: 下半局九局(或更晚)結束，且不是平手，比賽結束！
                    val finished = g.copy(
                        isFinished = true,
                        strikes = 0,
                        balls = 0,
                        outs = 0,
                        runnerFirst = false,
                        runnerSecond = false,
                        runnerThird = false
                    )
                    logAction(finished.id, g.currentInning, g.isTopInning, "$description (三人出局，攻守交換前確定比賽勝負分曉，比賽結束！)", finished)
                    writeEndLogMessage(finished)
                    return finished
                }
            }
            
            // 正常三人出局，寫入日誌
            logAction(g.id, g.currentInning, g.isTopInning, "$description (三人出局，攻守交換)", g)
            
            // 回傳換局後的 game 狀態
            val nextIsTop = !g.isTopInning
            val nextInning = if (g.isTopInning) g.currentInning else g.currentInning + 1
            
            var transitioned = g.copy(
                currentInning = nextInning,
                isTopInning = nextIsTop,
                strikes = 0,
                balls = 0,
                outs = 0,
                runnerFirst = false,
                runnerSecond = false,
                runnerThird = false
            )
            transitioned = transitioned.updateInningScore(nextInning, nextIsTop, 0)
            
            // 加一條攻守交換日誌
            val swapMsg = "=== 攻守交換，輪由 ${if (nextIsTop) transitioned.awayTeam else transitioned.homeTeam} 進攻 ==="
            val record = PlayRecord(
                gameId = transitioned.id,
                inning = nextInning,
                isTopInning = nextIsTop,
                description = swapMsg,
                scoreText = "客 ${transitioned.awayScore} - ${transitioned.homeScore} 主"
            )
            repository.insertPlayRecord(record)
            
            return transitioned
        } else {
            g = g.copy(outs = nextOuts)
            logAction(g.id, g.currentInning, g.isTopInning, description, g)
            return g
        }
    }

    // 保送擠壘邏輯
    private fun advanceRunnersOnWalk(game: Game): Game {
        var g = game
        val currentIsTop = g.isTopInning
        val inning = g.currentInning
        
        if (!g.runnerFirst) {
            g = g.copy(runnerFirst = true)
        } else if (!g.runnerSecond) {
            g = g.copy(runnerSecond = true)
        } else if (!g.runnerThird) {
            g = g.copy(runnerThird = true)
        } else {
            // 滿壘保送擠回一分！
            g = g.updateInningScore(inning, currentIsTop, 1)
        }
        return g
    }

    // 安打 (擊球員安全上壘) - Hit
    // hitType: 1=一壘安打, 2=二壘安打, 3=三壘安打, 4=全壘打
    fun recordHit(hitType: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val currentIsTop = game.isTopInning
            val inning = game.currentInning
            var homeHits = game.homeHits
            var awayHits = game.awayHits
            
            if (currentIsTop) awayHits++ else homeHits++
            
            var runScored = 0
            var r1 = game.runnerFirst
            var r2 = game.runnerSecond
            var r3 = game.runnerThird
            
            val logMessage: String
            
            when (hitType) {
                1 -> { // 1B
                    logMessage = "擊出一壘安打！"
                    if (r3) { runScored++; r3 = false }
                    if (r2) { r3 = true; r2 = false }
                    if (r1) { r2 = true }
                    r1 = true
                }
                2 -> { // 2B
                    logMessage = "擊出二壘安打！"
                    if (r3) { runScored++; r3 = false }
                    if (r2) { runScored++; r2 = false }
                    if (r1) { r3 = true; r1 = false }
                    r2 = true
                }
                3 -> { // 3B
                    logMessage = "擊出三壘安打！敲出深遠長打！"
                    if (r3) { runScored++ }
                    if (r2) { runScored++ }
                    if (r1) { runScored++ }
                    r1 = false
                    r2 = false
                    r3 = true
                }
                4 -> { // HR
                    var runnersCount = 1 // 打者自己
                    if (r1) runnersCount++
                    if (r2) runnersCount++
                    if (r3) runnersCount++
                    runScored = runnersCount
                    r1 = false
                    r2 = false
                    r3 = false
                    logMessage = "全壘打！敲出一發轟入看台的 ${runnersCount} 分全壘打 (Home Run)！"
                }
                else -> return@launch
            }
            
            // 套用分數更新與基礎狀態更新
            var updated = game.copy(
                homeHits = homeHits,
                awayHits = awayHits,
                strikes = 0,
                balls = 0,
                runnerFirst = r1,
                runnerSecond = r2,
                runnerThird = r3
            )
            if (runScored > 0) {
                updated = updated.updateInningScore(inning, currentIsTop, runScored)
            }
            
            val finalChecked = checkAndSetWalkOff(updated)
            repository.updateGame(finalChecked)
            if (finalChecked.isFinished) {
                logAction(finalChecked.id, inning, currentIsTop, "$logMessage 出現再見得分！主隊獲勝，比賽結束！", finalChecked)
                writeEndLogMessage(finalChecked)
            } else {
                logAction(finalChecked.id, inning, currentIsTop, logMessage, finalChecked)
            }
        }
    }
    
    // 記錄高飛犧牲打 (Sacrifice Fly)
    fun recordSacrificeFly() {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val currentIsTop = game.isTopInning
            val inning = game.currentInning
            var runScored = 0
            var r3 = game.runnerThird
            
            // 如果三壘有跑壘員，則自動護送回本壘得一分，並且三壘清空
            if (r3) {
                runScored = 1
                r3 = false
            }
            
            val updated = game.copy(
                strikes = 0,
                balls = 0,
                runnerThird = r3
            )
            
            val baseUpdated = if (runScored > 0) {
                updated.updateInningScore(inning, currentIsTop, runScored)
            } else {
                updated
            }
            
            val baseMsg = if (runScored > 0) {
                "擊出高飛犧牲打！送回三壘跑者，成功奪得 1 分！"
            } else {
                "擊出深遠高飛球被接殺 (出局，無三壘跑者無法形成犧牲打點)"
            }
            
            val finalChecked = checkAndSetWalkOff(baseUpdated)
            if (finalChecked.isFinished) {
                repository.updateGame(finalChecked)
                logAction(finalChecked.id, inning, currentIsTop, "擊出再見高飛犧牲打！送回三壘跑者奪得勝利！比賽結束！", finalChecked)
                writeEndLogMessage(finalChecked)
            } else {
                val updatedWithOut = addOutInternal(baseUpdated, baseMsg)
                repository.updateGame(updatedWithOut)
            }
        }
    }

    // 其它自訂戰況與紀錄按鈕
    fun recordCustomAction(actionText: String, isError: Boolean = false, isOut: Boolean = false) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val currentIsTop = game.isTopInning
            val inning = game.currentInning
            
            var updated = game.copy(strikes = 0, balls = 0)
            if (isError) {
                if (currentIsTop) {
                    // 主隊失誤 (打擊方是客隊，所以主隊守備失誤)
                    updated = updated.copy(homeErrors = game.homeErrors + 1)
                } else {
                    // 客隊失誤
                    updated = updated.copy(awayErrors = game.awayErrors + 1)
                }
            }
            
            if (isOut) {
                val updatedWithOut = addOutInternal(updated, actionText)
                repository.updateGame(updatedWithOut)
            } else {
                repository.updateGame(updated)
                logAction(updated.id, inning, currentIsTop, actionText, updated)
            }
        }
    }

    // 手動修改失誤數 (Errors +1)
    fun addError(isHomeTeam: Boolean) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = if (isHomeTeam) {
                game.copy(homeErrors = game.homeErrors + 1)
            } else {
                game.copy(awayErrors = game.awayErrors + 1)
            }
            repository.updateGame(updated)
            val teamName = if (isHomeTeam) game.homeTeam else game.awayTeam
            logAction(updated.id, game.currentInning, game.isTopInning, "${teamName} 發生一次守備失誤", updated)
        }
    }

    // 手動重置好壞出局數 (Count Reset)
    fun resetCurrentCounts() {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            repository.updateGame(game.copy(strikes = 0, balls = 0))
        }
    }

    // 手動配置跑壘員狀態 (Toggle Runners)
    fun toggleBaseRunner(base: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = when (base) {
                1 -> game.copy(runnerFirst = !game.runnerFirst)
                2 -> game.copy(runnerSecond = !game.runnerSecond)
                3 -> game.copy(runnerThird = !game.runnerThird)
                else -> game
            }
            repository.updateGame(updated)
        }
    }

    // 手動修正好球、壞球、出局數與分數
    fun updateBalls(value: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = game.copy(balls = value.coerceIn(0, 3))
            repository.updateGame(updated)
            logAction(updated.id, updated.currentInning, updated.isTopInning, "手動修正壞球數為 ${updated.balls}", updated)
        }
    }

    fun updateStrikes(value: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = game.copy(strikes = value.coerceIn(0, 2))
            repository.updateGame(updated)
            logAction(updated.id, updated.currentInning, updated.isTopInning, "手動修正好球數為 ${updated.strikes}", updated)
        }
    }

    fun updateOuts(value: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val updated = game.copy(outs = value.coerceIn(0, 3))
            val checked = checkAndSetWalkOff(updated)
            repository.updateGame(checked)
            logAction(checked.id, checked.currentInning, checked.isTopInning, "手動修正出局數為 ${checked.outs}", checked)
            if (checked.isFinished) {
                writeEndLogMessage(checked)
            }
        }
    }

    fun updateInningScoreManually(inning: Int, isTop: Boolean, newScore: Int) {
        val game = activeGame.value ?: return
        viewModelScope.launch {
            val list = if (isTop) game.getAwayInnings().toMutableList() else game.getHomeInnings().toMutableList()
            
            val index = inning - 1
            while (list.size <= index) {
                list.add("0")
            }
            
            val oldVal = list[index].toIntOrNull() ?: 0
            list[index] = newScore.coerceAtLeast(0).toString()
            
            val newScoresString = list.joinToString(",")
            
            var calculatedAwayScore = game.awayScore
            var calculatedHomeScore = game.homeScore
            if (isTop) {
                calculatedAwayScore = list.sumOf { it.toIntOrNull() ?: 0 }
            } else {
                calculatedHomeScore = list.sumOf { it.toIntOrNull() ?: 0 }
            }

            val updated = if (isTop) {
                game.copy(
                    awayInningScores = newScoresString,
                    awayScore = calculatedAwayScore
                )
            } else {
                game.copy(
                    homeInningScores = newScoresString,
                    homeScore = calculatedHomeScore
                )
            }
            
            val checked = checkAndSetWalkOff(updated)
            repository.updateGame(checked)
            val teamName = if (isTop) game.awayTeam else game.homeTeam
            logAction(
                checked.id, 
                checked.currentInning, 
                checked.isTopInning, 
                "手動修正第 ${inning} 局 ${teamName} 得分為 ${newScore} 分 (原分數: ${oldVal})", 
                checked
            )
            if (checked.isFinished) {
                writeEndLogMessage(checked)
            }
        }
    }

    // 寫入 Action 日誌
    private suspend fun logAction(gameId: Int, inning: Int, isTopInning: Boolean, message: String, game: Game) {
        val record = PlayRecord(
            gameId = gameId,
            inning = inning,
            isTopInning = isTopInning,
            description = message,
            scoreText = "客 ${game.awayScore} - ${game.homeScore} 主"
        )
        repository.insertPlayRecord(record)
    }
}
