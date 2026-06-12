package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class Game(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val homeHits: Int = 0,
    val awayHits: Int = 0,
    val homeErrors: Int = 0,
    val awayErrors: Int = 0,
    val currentInning: Int = 1,
    val isTopInning: Boolean = true, // true: 上半局 (Away), false: 下半局 (Home)
    val strikes: Int = 0,
    val balls: Int = 0,
    val outs: Int = 0,
    val runnerFirst: Boolean = false,
    val runnerSecond: Boolean = false,
    val runnerThird: Boolean = false,
    val homeInningScores: String = "", // 逗號分隔每局得分, 例如 "1,0,2"
    val awayInningScores: String = "", // 逗號分隔每局得分, 例如 "0,1,0"
    val awayLineup: String = "一棒,二棒,三棒,四棒,五棒,六棒,七棒,八棒,九棒",
    val homeLineup: String = "一棒,二棒,三棒,四棒,五棒,六棒,七棒,八棒,九棒",
    val isFinished: Boolean = false,
    val dateMillis: Long = System.currentTimeMillis()
) {
    fun getAwayLineupList(): List<String> {
        val list = awayLineup.split(",")
        if (list.size == 9) return list
        // Fallback or pad to 9 elements if malformed
        return (list + List(9) { "${it + 1}棒" }).take(9)
    }

    fun getHomeLineupList(): List<String> {
        val list = homeLineup.split(",")
        if (list.size == 9) return list
        // Fallback or pad to 9 elements if malformed
        return (list + List(9) { "${it + 1}棒" }).take(9)
    }

    // 獲取局數分數清單
    fun getHomeInnings(): List<String> {
        if (homeInningScores.isEmpty()) return emptyList()
        return homeInningScores.split(",")
    }

    fun getAwayInnings(): List<String> {
        if (awayInningScores.isEmpty()) return emptyList()
        return awayInningScores.split(",")
    }

    // 更新某局的分數
    fun updateInningScore(inning: Int, isTop: Boolean, delta: Int): Game {
        val list = if (isTop) getAwayInnings().toMutableList() else getHomeInnings().toMutableList()
        
        // 擴充長度到足夠表示當前局數
        val index = inning - 1
        while (list.size <= index) {
            list.add("0")
        }
        
        val currentVal = list[index].toIntOrNull() ?: 0
        val newVal = (currentVal + delta).coerceAtLeast(0)
        list[index] = newVal.toString()
        
        val newScoresString = list.joinToString(",")
        
        return if (isTop) {
            this.copy(
                awayInningScores = newScoresString,
                awayScore = (this.awayScore + delta).coerceAtLeast(0)
            )
        } else {
            this.copy(
                homeInningScores = newScoresString,
                homeScore = (this.homeScore + delta).coerceAtLeast(0)
            )
        }
    }
}

@Entity(tableName = "play_records")
data class PlayRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val gameId: Int,
    val inning: Int,
    val isTopInning: Boolean,
    val description: String,
    val scoreText: String = "0 - 0", // 例如 "客 2 - 0 主"
    val timestamp: Long = System.currentTimeMillis()
)
