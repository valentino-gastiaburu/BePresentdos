package com.chiddinos.enfoca.di

import android.content.Context
import androidx.room.Room
import com.chiddinos.enfoca.data.db.EnfocaDatabase
import com.chiddinos.enfoca.data.db.EmergencyLogDao
import com.chiddinos.enfoca.data.db.IntentionDao
import com.chiddinos.enfoca.data.db.MIGRATION_1_2
import com.chiddinos.enfoca.data.db.ManualBlockDao
import com.chiddinos.enfoca.data.db.OpenEventDao
import com.chiddinos.enfoca.data.db.SessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): EnfocaDatabase =
        Room.databaseBuilder(context, EnfocaDatabase::class.java, "enfoca.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun intentionDao(db: EnfocaDatabase): IntentionDao = db.intentionDao()

    @Provides
    fun openEventDao(db: EnfocaDatabase): OpenEventDao = db.openEventDao()

    @Provides
    fun manualBlockDao(db: EnfocaDatabase): ManualBlockDao = db.manualBlockDao()

    @Provides
    fun emergencyLogDao(db: EnfocaDatabase): EmergencyLogDao = db.emergencyLogDao()

    @Provides
    fun sessionDao(db: EnfocaDatabase): SessionDao = db.sessionDao()
}
