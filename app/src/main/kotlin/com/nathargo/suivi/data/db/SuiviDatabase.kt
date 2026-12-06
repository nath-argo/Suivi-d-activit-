package com.nathargo.suivi.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey val date: String,
    val steps: Int,
    val distanceKm: Double,
    val grossKcal: Double,
    val netKcal: Double,
    val bmrKcal: Double,
    val provenance: String,
    val updatedAtMillis: Long,
)

@Dao
interface DailyStatsDao {

    @Upsert
    suspend fun upsert(item: DailyStatsEntity)

    @Upsert
    suspend fun upsertAll(items: List<DailyStatsEntity>)

    @Query("SELECT * FROM daily_stats WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun between(from: String, to: String): List<DailyStatsEntity>

    @Query("SELECT * FROM daily_stats WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeBetween(from: String, to: String): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    suspend fun byDate(date: String): DailyStatsEntity?
}

@Database(entities = [DailyStatsEntity::class], version = 1, exportSchema = false)
abstract class SuiviDatabase : RoomDatabase() {
    abstract fun dailyStatsDao(): DailyStatsDao
}
