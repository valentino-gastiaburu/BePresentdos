package com.enfoca.app.di

import android.content.Context
import androidx.room.Room
import com.enfoca.app.data.db.EnfocaDatabase
import com.enfoca.app.data.db.IntentionDao
import com.enfoca.app.data.db.OpenEventDao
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
        Room.databaseBuilder(context, EnfocaDatabase::class.java, "enfoca.db").build()

    @Provides
    fun intentionDao(db: EnfocaDatabase): IntentionDao = db.intentionDao()

    @Provides
    fun openEventDao(db: EnfocaDatabase): OpenEventDao = db.openEventDao()
}
