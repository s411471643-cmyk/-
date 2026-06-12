package com.example.data.repository

import com.example.data.dao.BaseballDao
import com.example.data.model.Game
import com.example.data.model.PlayRecord
import kotlinx.coroutines.flow.Flow

class BaseballRepository(private val baseballDao: BaseballDao) {

    val allGames: Flow<List<Game>> = baseballDao.getAllGames()
    val activeGame: Flow<Game?> = baseballDao.getActiveGame()

    fun getPlayRecords(gameId: Int): Flow<List<PlayRecord>> {
        return baseballDao.getPlayRecordsForGame(gameId)
    }

    suspend fun getGameById(id: Int): Game? {
        return baseballDao.getGameById(id)
    }

    suspend fun insertGame(game: Game): Long {
        return baseballDao.insertGame(game)
    }

    suspend fun updateGame(game: Game) {
        baseballDao.updateGame(game)
    }

    suspend fun deleteGame(id: Int) {
        baseballDao.deletePlayRecordsForGame(id)
        baseballDao.deleteGame(id)
    }

    suspend fun insertPlayRecord(record: PlayRecord) {
        baseballDao.insertPlayRecord(record)
    }
}
