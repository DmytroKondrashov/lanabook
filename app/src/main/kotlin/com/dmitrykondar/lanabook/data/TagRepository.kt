package com.dmitrykondar.lanabook.data

import androidx.room.withTransaction
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.data.local.TagDao
import com.dmitrykondar.lanabook.data.local.TagEntity
import com.dmitrykondar.lanabook.data.local.TaskTagEntity
import com.dmitrykondar.lanabook.data.local.toModel
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.Yarn
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class TagUsage(val tag: Tag, val count: Int)

/** One shared tag list for tasks and subtasks. Names are stored lower-case, without the '#'. */
@Singleton
class TagRepository @Inject constructor(private val db: LanabookDatabase, private val tagDao: TagDao) {
  val all: Flow<List<Tag>> = tagDao.observeAll().map { list -> list.map { it.toModel() } }

  val usage: Flow<List<TagUsage>> =
    combine(all, tagDao.observeUsage()) { tags, uses ->
      val counts = uses.groupingBy { it }.eachCount()
      tags.map { TagUsage(it, counts[it.id] ?: 0) }
    }

  fun search(query: String): Flow<List<Tag>> =
    tagDao.search(likePattern(normalize(query))).map { list -> list.map { it.toModel() } }

  /** Finds or creates the tag and puts it on the task. */
  suspend fun attach(taskId: Long, name: String) {
    val id = findOrCreate(name) ?: return
    tagDao.link(TaskTagEntity(taskId, id))
  }

  suspend fun detach(taskId: Long, tagId: Long) = tagDao.unlink(taskId, tagId)

  suspend fun setYarn(tagId: Long, yarn: Yarn?) {
    val tag = tagDao.get(tagId) ?: return
    tagDao.update(tag.copy(yarn = yarn))
  }

  /** Renames a tag. If another tag already has that name, the two are merged. */
  suspend fun rename(tagId: Long, newName: String) =
    db.withTransaction {
      val name = normalize(newName)
      if (name.isEmpty()) return@withTransaction
      val tag = tagDao.get(tagId) ?: return@withTransaction
      val existing = tagDao.findByName(name)
      if (existing != null && existing.id != tagId) {
        tagDao.relink(from = tagId, into = existing.id)
        tagDao.delete(tagId)
      } else {
        tagDao.update(tag.copy(name = name))
      }
    }

  suspend fun delete(tagId: Long) = tagDao.delete(tagId)

  private suspend fun findOrCreate(raw: String): Long? {
    val name = normalize(raw)
    if (name.isEmpty()) return null
    tagDao.findByName(name)?.let { return it.id }
    val id = tagDao.insert(TagEntity(name = name))
    return if (id > 0) id else tagDao.findByName(name)?.id
  }

  companion object {
    /** "#Deep Work" → "deep-work" */
    fun normalize(raw: String): String =
      raw.trim().removePrefix("#").lowercase().replace(Regex("\\s+"), "-").filter { it.isLetterOrDigit() || it == '-' || it == '_' }
  }
}
