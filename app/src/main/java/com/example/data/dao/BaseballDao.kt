package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Game
import com.example.data.model.PlayRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface BaseballDao {

    // --- 遊戲相關查詢 ---
    @Query("SELECT * FROM games ORDER BY dateMillis DESC")
    fun getAllGames(): Flow<List<Game>>

    @Query("SELECT * FROM games WHERE isFinished = 0 ORDER BY dateMillis DESC LIMIT 1")
    fun getActiveGame(): Flow<Game?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGameById(id: Int): Game?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGame(game: Game): Long

    @Update
    suspend fun updateGame(game: Game)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGame(id: Int)

    // --- 播放紀錄相關查詢 ---
    @Query("SELECT * FROM play_records WHERE gameId = :gameId ORDER BY timestamp DESC")
    fun getPlayRecordsForGame(gameId: Int): Flow<List<PlayRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayRecord(record: PlayRecord)

    @Query("DELETE FROM play_records WHERE gameId = :gameId")
    suspend fun deletePlayRecordsForGame(gameId: Int)
}
