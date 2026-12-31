package com.dmitrykondar.lanabook.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@Database(
  entities =
    [
      FolderEntity::class,
      TaskEntity::class,
      TagEntity::class,
      TaskTagEntity::class,
      CommentEntity::class,
      NoteEntity::class,
      BoardEntity::class,
      BoardColumnEntity::class,
      TaskNoteEntity::class,
    ],
  version = 3,
  // v2 added kanban boards, v3 links notes to tasks. Room generates the steps from the exported
  // schemas in app/schemas.
  autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Converters::class)
abstract class LanabookDatabase : RoomDatabase() {
  abstract fun folderDao(): FolderDao

  abstract fun taskDao(): TaskDao

  abstract fun tagDao(): TagDao

  abstract fun commentDao(): CommentDao

  abstract fun noteDao(): NoteDao

  abstract fun boardDao(): BoardDao
}

/**
 * Dates are stored as epoch days, times as minutes after midnight and instants as epoch millis, so
 * SQL comparisons and sorting work. Enums are stored by name (Room's default).
 */
class Converters {
  @TypeConverter fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

  @TypeConverter fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)

  @TypeConverter fun localTimeToMinutes(time: LocalTime?): Int? = time?.let { it.hour * 60 + it.minute }

  @TypeConverter fun minutesToLocalTime(minutes: Int?): LocalTime? = minutes?.let { LocalTime.of(it / 60, it % 60) }

  @TypeConverter fun instantToEpochMilli(instant: Instant?): Long? = instant?.toEpochMilli()

  @TypeConverter fun epochMilliToInstant(millis: Long?): Instant? = millis?.let(Instant::ofEpochMilli)
}
