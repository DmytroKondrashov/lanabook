package com.dmitrykondar.lanabook.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Existing installs must keep their data when the schema moves on. */
class MigrationTest {
  @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LanabookDatabase::class.java)

  @Test
  fun v1ToV2KeepsTasksAndAddsBoards() {
    helper.createDatabase(DB, 1).use { db ->
      db.execSQL("INSERT INTO tasks (id, title, description, is_done, sort_order, created_at) VALUES (1, 'Water the plants', '', 0, 0, 0)")
    }

    // Runs the auto-migration and checks the result matches the v2 schema exactly.
    helper.runMigrationsAndValidate(DB, 2, true).use { db ->
      db.query("SELECT title, board_column_id, board_position FROM tasks").use { c ->
        assertEquals(true, c.moveToFirst())
        assertEquals("Water the plants", c.getString(0))
        assertEquals(true, c.isNull(1))
        assertEquals(0L, c.getLong(2))
      }
      db.query("SELECT COUNT(*) FROM boards").use { c ->
        c.moveToFirst()
        assertEquals(0, c.getInt(0))
      }
    }
  }

  @Test
  fun v2ToV3KeepsTasksAndNotesAndAddsLinks() {
    helper.createDatabase(DB, 2).use { db ->
      db.execSQL("INSERT INTO tasks (id, title, description, is_done, sort_order, created_at, board_position) VALUES (1, 'Pack', '', 0, 0, 0, 0)")
      db.execSQL("INSERT INTO notes (id, title, body, kind, pinned, created_at, updated_at) VALUES (1, 'Ideas', '', 'NOTE', 0, 0, 0)")
    }
    helper.runMigrationsAndValidate(DB, 3, true).use { db ->
      db.execSQL("INSERT INTO task_notes (task_id, note_id) VALUES (1, 1)")
      db.query("SELECT COUNT(*) FROM task_notes").use { c ->
        c.moveToFirst()
        assertEquals(1, c.getInt(0))
      }
    }
  }

  private companion object {
    const val DB = "migration-test"
  }
}
