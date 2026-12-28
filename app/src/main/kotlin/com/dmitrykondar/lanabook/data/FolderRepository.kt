package com.dmitrykondar.lanabook.data

import androidx.room.withTransaction
import com.dmitrykondar.lanabook.data.local.FolderDao
import com.dmitrykondar.lanabook.data.local.FolderEntity
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.data.local.NoteDao
import com.dmitrykondar.lanabook.data.local.TaskDao
import com.dmitrykondar.lanabook.data.local.toModel
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Yarn
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What happens to a folder's contents when it is deleted. */
enum class FolderDeleteMode {
  /** Subfolders, tasks and notes move up to the deleted folder's parent. */
  MOVE_CONTENTS_UP,

  /** Everything inside, at any depth, is deleted too. */
  DELETE_CONTENTS,
}

@Singleton
class FolderRepository
@Inject
constructor(
  private val db: LanabookDatabase,
  private val folderDao: FolderDao,
  private val taskDao: TaskDao,
  private val noteDao: NoteDao,
) {
  val tree: Flow<FolderTree> = folderDao.observeAll().map { list -> FolderTree(list.map { it.toModel() }) }

  /**
   * Creates a folder. A new top-level folder without a colour takes the next yarn in turn, so the
   * thread stays colourful; subfolders without one inherit their parent's.
   */
  suspend fun create(name: String, parentId: Long?, yarn: Yarn?): Long {
    val order = folderDao.nextSortOrder(parentId)
    val colour = yarn ?: if (parentId == null) Yarn.entries[order % Yarn.entries.size] else null
    return folderDao.insert(FolderEntity(name = name.trim(), parentId = parentId, yarn = colour, sortOrder = order))
  }

  /** Creates any missing folders along a typed path ("Home/Gifts") and returns the last one's id. */
  suspend fun ensurePath(path: String): Long? {
    val parts = path.split('/').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    val tree = FolderTree(folderDao.getAll().map { it.toModel() })
    tree.findByPath(path)?.let { return it.id }
    var parent: Long? = null
    for (name in parts) {
      parent = tree.childrenOf(parent).firstOrNull { it.name.equals(name, ignoreCase = true) }?.id ?: create(name, parent, null)
    }
    return parent
  }

  suspend fun rename(id: Long, name: String) = edit(id) { it.copy(name = name.trim()) }

  suspend fun setYarn(id: Long, yarn: Yarn?) = edit(id) { it.copy(yarn = yarn) }

  /** Moves a folder (with everything in it). Returns false if [newParentId] is inside the folder. */
  suspend fun move(id: Long, newParentId: Long?): Boolean {
    val tree = FolderTree(folderDao.getAll().map { it.toModel() })
    if (!tree.canMove(id, newParentId)) return false
    edit(id) { it.copy(parentId = newParentId) }
    return true
  }

  suspend fun delete(id: Long, mode: FolderDeleteMode) =
    db.withTransaction {
      val all = folderDao.getAll()
      val folder = all.firstOrNull { it.id == id } ?: return@withTransaction
      when (mode) {
        FolderDeleteMode.MOVE_CONTENTS_UP -> {
          folderDao.reparentChildren(id, folder.parentId)
          taskDao.moveFolderContents(id, folder.parentId)
          noteDao.moveFolderContents(id, folder.parentId)
        }
        FolderDeleteMode.DELETE_CONTENTS -> {
          val ids = FolderTree(all.map { it.toModel() }).descendantsAndSelf(id).toList()
          taskDao.deleteInFolders(ids)
          noteDao.deleteInFolders(ids)
        }
      }
      // Child folders that remain are removed by the parent_id cascade.
      folderDao.delete(id)
    }

  private suspend fun edit(id: Long, change: (FolderEntity) -> FolderEntity) {
    val current = folderDao.getAll().firstOrNull { it.id == id } ?: return
    folderDao.update(change(current))
  }
}
