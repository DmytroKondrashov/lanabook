package com.dmitrykondar.lanabook.di

import android.content.Context
import androidx.room.Room
import com.dmitrykondar.lanabook.data.local.BoardDao
import com.dmitrykondar.lanabook.data.local.CommentDao
import com.dmitrykondar.lanabook.data.local.FolderDao
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.data.local.NoteDao
import com.dmitrykondar.lanabook.data.local.TagDao
import com.dmitrykondar.lanabook.data.local.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** A scope that outlives screens, for work like finishing a delete after its Undo window. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
  @Provides
  @Singleton
  fun provideDatabase(@ApplicationContext context: Context): LanabookDatabase =
    Room.databaseBuilder(context, LanabookDatabase::class.java, "lanabook.db").build()

  @Provides fun folderDao(db: LanabookDatabase): FolderDao = db.folderDao()

  @Provides fun taskDao(db: LanabookDatabase): TaskDao = db.taskDao()

  @Provides fun tagDao(db: LanabookDatabase): TagDao = db.tagDao()

  @Provides fun commentDao(db: LanabookDatabase): CommentDao = db.commentDao()

  @Provides fun noteDao(db: LanabookDatabase): NoteDao = db.noteDao()

  @Provides fun boardDao(db: LanabookDatabase): BoardDao = db.boardDao()

  /** Injected so tests can pin "today". */
  @Provides fun clock(): Clock = Clock.systemDefaultZone()

  @Provides @Singleton @ApplicationScope fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob())
}
