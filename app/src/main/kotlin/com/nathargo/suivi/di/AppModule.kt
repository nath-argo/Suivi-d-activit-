package com.nathargo.suivi.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nathargo.suivi.data.db.ActivitySessionDao
import com.nathargo.suivi.data.db.DailyStatsDao
import com.nathargo.suivi.data.db.SyncRecordDao
import com.nathargo.suivi.data.db.SuiviDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** V2 → V3 : table body_measurements (composition corporelle historisée). */
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS body_measurements (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "timestampMillis INTEGER NOT NULL, " +
                "weightKg REAL, heightCm REAL, bodyFatPercent REAL, " +
                "musclePercent REAL, boneMassKg REAL, waterPercent REAL, " +
                "writtenToHealthConnect INTEGER NOT NULL DEFAULT 0)",
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SuiviDatabase =
        Room.databaseBuilder(context, SuiviDatabase::class.java, "suivi.db")
            .addMigrations(MIGRATION_2_3)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDailyStatsDao(database: SuiviDatabase): DailyStatsDao = database.dailyStatsDao()

    @Provides
    fun provideBodyMeasurementDao(database: SuiviDatabase) = database.bodyMeasurementDao()

    @Provides
    fun provideActivitySessionDao(database: SuiviDatabase): ActivitySessionDao = database.activitySessionDao()

    @Provides
    fun provideSyncRecordDao(database: SuiviDatabase): SyncRecordDao = database.syncRecordDao()
}
