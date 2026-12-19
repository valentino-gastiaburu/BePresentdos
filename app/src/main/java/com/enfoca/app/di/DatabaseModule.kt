package com.enfoca.app.di

import android.content.Context
import androidx.room.Room
import com.enfoca.app.data.db.EnfocaDatabase
import com.enfoca.app.data.db.EmergencyLogDao
import com.enfoca.app.data.db.IntentionDao
import com.enfoca.app.data.db.MIGRATION_1_2
import com.enfoca.app.data.db.ManualBlockDao
import com.enfoca.app.data.db.OpenEventDao
import com.enfoca.app.data.db.SessionDao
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
