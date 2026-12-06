package com.nathargo.suivi.di

import android.content.Context
import androidx.room.Room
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
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDailyStatsDao(database: SuiviDatabase): DailyStatsDao = database.dailyStatsDao()

    @Provides
    fun provideActivitySessionDao(database: SuiviDatabase): ActivitySessionDao = database.activitySessionDao()

    @Provides
    fun provideSyncRecordDao(database: SuiviDatabase): SyncRecordDao = database.syncRecordDao()
}
