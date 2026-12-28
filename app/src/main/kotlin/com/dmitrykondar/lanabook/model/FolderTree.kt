package com.dmitrykondar.lanabook.model

/**
 * The folder hierarchy, built once from the flat folder list.
 *
 * Folders nest to any depth. A folder without its own yarn takes its parent's; top-level folders
 * without one fall back to [DEFAULT_YARN].
 */
class FolderTree(folders: List<Folder>) {
  private val byId = folders.associateBy { it.id }
  private val children: Map<Long?, List<Folder>> =
    folders.groupBy { it.parentId?.takeIf { p -> p in byId } }.mapValues { (_, list) -> list.sortedWith(ORDER) }

  operator fun get(id: Long): Folder? = byId[id]

  val isEmpty: Boolean
    get() = byId.isEmpty()

  fun childrenOf(id: Long?): List<Folder> = children[id].orEmpty()

  /** Depth-first list of every folder, parents before children. */
  fun flatten(): List<FolderNode> {
    val out = mutableListOf<FolderNode>()
    fun walk(parent: Long?, depth: Int) {
      for (f in childrenOf(parent)) {
        out += node(f, depth)
        walk(f.id, depth + 1)
      }
    }
    walk(null, 0)
    return out
  }

  /** Like [flatten], but skips the contents of folders that are not in [expanded]. */
  fun visible(expanded: Set<Long>): List<FolderNode> =
    flatten().let { all ->
      val hidden = mutableSetOf<Long>()
      all.filter { n ->
        val parent = n.folder.parentId
        val show = parent == null || (parent in expanded && parent !in hidden)
        if (!show) hidden += n.folder.id
        show
      }
    }

  fun node(f: Folder, depth: Int = depthOf(f.id)) =
    FolderNode(folder = f, depth = depth, path = pathOf(f.id).orEmpty(), yarn = yarnOf(f.id), hasChildren = childrenOf(f.id).isNotEmpty())

  fun depthOf(id: Long): Int = ancestors(id).size

  /** Ancestors of [id], nearest first. */
  fun ancestors(id: Long): List<Folder> {
    val out = mutableListOf<Folder>()
    var cur = byId[id]?.parentId
    val seen = mutableSetOf(id)
    while (cur != null && seen.add(cur)) {
      val f = byId[cur] ?: break
      out += f
      cur = f.parentId
    }
    return out
  }

  /** "Home › Gifts" */
  fun pathOf(id: Long?): String? {
    val f = id?.let { byId[it] } ?: return null
    return (ancestors(f.id).reversed() + f).joinToString(" › ") { it.name }
  }

  fun yarnOf(id: Long?): Yarn {
    val f = id?.let { byId[it] } ?: return DEFAULT_YARN
    return f.yarn ?: ancestors(f.id).firstNotNullOfOrNull { it.yarn } ?: DEFAULT_YARN
  }

  /** [id] and every folder inside it, at any depth. */
  fun descendantsAndSelf(id: Long): Set<Long> {
    val out = mutableSetOf<Long>()
    fun walk(cur: Long) {
      if (!out.add(cur)) return
      childrenOf(cur).forEach { walk(it.id) }
    }
    if (id in byId) walk(id)
    return out
  }

  /** A folder can't move into itself or one of its own subfolders. */
  fun canMove(folderId: Long, newParentId: Long?): Boolean =
    newParentId == null || newParentId !in descendantsAndSelf(folderId)

  /**
   * Finds a folder by a typed path such as "Home/Gifts" (case-insensitive). A single name matches
   * the shallowest folder with that name.
   */
  fun findByPath(path: String): Folder? {
    val parts = path.split('/').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    if (parts.size == 1) {
      return flatten().firstOrNull { it.folder.name.equals(parts[0], ignoreCase = true) }?.folder
    }
    var parent: Long? = null
    var found: Folder? = null
    for (p in parts) {
      found = childrenOf(parent).firstOrNull { it.name.equals(p, ignoreCase = true) } ?: return null
      parent = found.id
    }
    return found
  }

  companion object {
    val DEFAULT_YARN = Yarn.SKY
    private val ORDER = compareBy<Folder>({ it.sortOrder }, { it.name.lowercase() })
  }
}
