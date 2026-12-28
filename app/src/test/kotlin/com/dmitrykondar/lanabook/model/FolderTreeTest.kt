package com.dmitrykondar.lanabook.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderTreeTest {
  private val home = Folder(1, "Home", null, Yarn.SAGE, 0)
  private val gifts = Folder(2, "Gifts", 1, Yarn.SAFFRON, 0)
  private val garden = Folder(3, "Garden", 1, null, 1)
  private val seeds = Folder(4, "Seeds", 3, null, 0)
  private val work = Folder(5, "Work", null, null, 1)
  private val tree = FolderTree(listOf(seeds, work, garden, gifts, home))

  @Test
  fun flattenIsDepthFirstInSortOrder() {
    assertEquals(listOf("Home", "Gifts", "Garden", "Seeds", "Work"), tree.flatten().map { it.folder.name })
    assertEquals(listOf(0, 1, 1, 2, 0), tree.flatten().map { it.depth })
  }

  @Test
  fun pathsAndInheritedYarn() {
    assertEquals("Home › Garden › Seeds", tree.pathOf(4))
    assertEquals(Yarn.SAGE, tree.yarnOf(4))
    assertEquals(Yarn.SAFFRON, tree.yarnOf(2))
    assertEquals(FolderTree.DEFAULT_YARN, tree.yarnOf(5))
    assertNull(tree.pathOf(null))
  }

  @Test
  fun descendantsIncludeEveryLevel() {
    assertEquals(setOf(1L, 2L, 3L, 4L), tree.descendantsAndSelf(1))
    assertEquals(setOf(5L), tree.descendantsAndSelf(5))
  }

  @Test
  fun aFolderCannotMoveIntoItself() {
    assertFalse(tree.canMove(1, 4))
    assertFalse(tree.canMove(3, 3))
    assertTrue(tree.canMove(3, 5))
    assertTrue(tree.canMove(4, null))
  }

  @Test
  fun visibleHidesCollapsedBranches() {
    assertEquals(listOf("Home", "Work"), tree.visible(emptySet()).map { it.folder.name })
    assertEquals(listOf("Home", "Gifts", "Garden", "Work"), tree.visible(setOf(1)).map { it.folder.name })
    // Seeds stays hidden while Home is collapsed, even though Garden is expanded.
    assertEquals(listOf("Home", "Work"), tree.visible(setOf(3)).map { it.folder.name })
  }

  @Test
  fun findByPath() {
    assertEquals(4L, tree.findByPath("home/garden/SEEDS")?.id)
    assertEquals(2L, tree.findByPath("gifts")?.id)
    assertNull(tree.findByPath("Work/Gifts"))
  }
}
