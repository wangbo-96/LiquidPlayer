package com.github.wangbo96.liquidplayer.vault

import com.github.wangbo96.liquidplayer.data.db.VaultFolderEntity
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 私密保险箱虚拟文件夹树核心逻辑单元测试。
 */
class VaultFolderTreeHelperTest {

    private fun folder(
        id: String,
        name: String,
        parentId: String? = null,
        createdAtMs: Long = 1000L,
    ) = VaultFolderEntity(
        folderId = id,
        name = name,
        parentFolderId = parentId,
        createdAtMs = createdAtMs,
        updatedAtMs = createdAtMs,
    )

    private fun video(
        id: String,
        folderId: String? = null,
        sizeBytes: Long = 1024L,
        importedAtMs: Long = 1000L,
        thumb: String? = null,
    ) = VaultVideoEntity(
        vaultId = id,
        displayName = "$id.mp4",
        encryptedFileName = "$id.lvault",
        thumbnailFileName = thumb,
        originalSizeBytes = sizeBytes,
        importedAtMs = importedAtMs,
        folderId = folderId,
    )

    @Test
    fun `validateFolderName 正确拦截非法名称并允许正常名称`() {
        assertNull(VaultFolderTreeHelper.validateFolderName("旅行记录"))
        assertNull(VaultFolderTreeHelper.validateFolderName("  Work 2026  "))
        assertNotNull(VaultFolderTreeHelper.validateFolderName(""))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("   "))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("."))
        assertNotNull(VaultFolderTreeHelper.validateFolderName(".."))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("a/b"))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("a\\b"))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("line1\nline2"))
        assertNotNull(VaultFolderTreeHelper.validateFolderName("a".repeat(61)))
        assertNull(VaultFolderTreeHelper.validateFolderName("a".repeat(60)))
    }

    @Test
    fun `buildBreadcrumbs 构造正确层级链且能抵御异常环路`() {
        val f1 = folder("f1", "家庭", parentId = null)
        val f2 = folder("f2", "2026", parentId = "f1")
        val f3 = folder("f3", "旅行", parentId = "f2")

        assertTrue(VaultFolderTreeHelper.buildBreadcrumbs(listOf(f1, f2, f3), null).isEmpty())
        val chain = VaultFolderTreeHelper.buildBreadcrumbs(listOf(f1, f2, f3), "f3")
        assertEquals(listOf("f1", "f2", "f3"), chain.map { it.folderId })

        // 构造意外循环引用，验证不会死循环
        val loopA = folder("a", "A", parentId = "b")
        val loopB = folder("b", "B", parentId = "a")
        val loopChain = VaultFolderTreeHelper.buildBreadcrumbs(listOf(loopA, loopB), "a")
        assertEquals(2, loopChain.size)
    }

    @Test
    fun `canMoveFolder 拦截自身与子孙目录并放行合法目标`() {
        val f1 = folder("f1", "一级", parentId = null)
        val f2 = folder("f2", "二级", parentId = "f1")
        val f3 = folder("f3", "三级", parentId = "f2")
        val other = folder("other", "其他", parentId = null)
        val all = listOf(f1, f2, f3, other)

        assertFalse(VaultFolderTreeHelper.canMoveFolder(all, "f1", "f1"))
        assertFalse(VaultFolderTreeHelper.canMoveFolder(all, "f1", "f2"))
        assertFalse(VaultFolderTreeHelper.canMoveFolder(all, "f1", "f3"))
        assertFalse(VaultFolderTreeHelper.canMoveFolder(all, "f1", "not_exist"))
        assertTrue(VaultFolderTreeHelper.canMoveFolder(all, "f1", "other"))
        assertTrue(VaultFolderTreeHelper.canMoveFolder(all, "f3", null))
        assertTrue(VaultFolderTreeHelper.canMoveFolder(all, "f3", "other"))
    }

    @Test
    fun `listDirectVideos 自动将指向失效目录的孤儿视频兜底显示在根目录`() {
        val f1 = folder("f1", "收藏", parentId = null)
        val vRoot = video("v1", folderId = null)
        val vInFolder = video("v2", folderId = "f1")
        val vOrphan = video("v3", folderId = "deleted_folder")

        val rootVideos = VaultFolderTreeHelper.listDirectVideos(
            folders = listOf(f1),
            videos = listOf(vRoot, vInFolder, vOrphan),
            currentFolderId = null,
        )
        assertEquals(listOf("v1", "v3"), rootVideos.map { it.vaultId })

        val folderVideos = VaultFolderTreeHelper.listDirectVideos(
            folders = listOf(f1),
            videos = listOf(vRoot, vInFolder, vOrphan),
            currentFolderId = "f1",
        )
        assertEquals(listOf("v2"), folderVideos.map { it.vaultId })
    }

    @Test
    fun `buildFolderMetrics 递归汇总视频数量体积并优先选择当前目录最新封面`() {
        val parent = folder("p", "影集", parentId = null)
        val child = folder("c", "精选", parentId = "p")
        val emptyFolder = folder("e", "空目录", parentId = null)

        val vChildOld = video("vc1", folderId = "c", sizeBytes = 300L, importedAtMs = 100L, thumb = "vc1.jpg")
        val vChildNew = video("vc2", folderId = "c", sizeBytes = 500L, importedAtMs = 500L, thumb = "vc2.jpg")
        val vParent = video("vp1", folderId = "p", sizeBytes = 200L, importedAtMs = 200L, thumb = "vp1.jpg")

        val metrics = VaultFolderTreeHelper.buildFolderMetrics(
            folders = listOf(parent, child, emptyFolder),
            videos = listOf(vChildOld, vChildNew, vParent),
        )

        val parentMetric = metrics["p"]!!
        assertEquals(1, parentMetric.directSubFolderCount)
        assertEquals(3, parentMetric.totalVideoCount)
        assertEquals(1000L, parentMetric.totalSizeBytes)
        // 当前目录自身有封面时优先使用当前目录封面
        assertEquals("vp1", parentMetric.coverVideo?.vaultId)

        val childMetric = metrics["c"]!!
        assertEquals(0, childMetric.directSubFolderCount)
        assertEquals(2, childMetric.totalVideoCount)
        assertEquals(800L, childMetric.totalSizeBytes)
        assertEquals("vc2", childMetric.coverVideo?.vaultId)

        // 当父目录自身无直接视频但子目录有视频时，封面自动回落到子目录最新视频
        val metricsFallback = VaultFolderTreeHelper.buildFolderMetrics(
            folders = listOf(parent, child),
            videos = listOf(vChildOld, vChildNew),
        )
        assertEquals("vc2", metricsFallback["p"]?.coverVideo?.vaultId)

        val emptyMetric = metrics["e"]!!
        assertEquals(0, emptyMetric.totalVideoCount)
        assertNull(emptyMetric.coverVideo)
    }

    @Test
    fun `buildIndentedFolderOptions 生成正确树状缩进顺序并支持排除子树`() {
        val b = folder("b", "Beta", parentId = null)
        val a = folder("a", "Alpha", parentId = null)
        val aChild = folder("a1", "SubA", parentId = "a")
        val aGrandChild = folder("a2", "GrandA", parentId = "a1")

        val allOptions = VaultFolderTreeHelper.buildIndentedFolderOptions(listOf(b, a, aChild, aGrandChild))
        assertEquals(
            listOf("a" to 0, "a1" to 1, "a2" to 2, "b" to 0),
            allOptions.map { it.folder.folderId to it.depth },
        )

        val excluded = VaultFolderTreeHelper.collectSubtreeFolderIds(listOf(b, a, aChild, aGrandChild), "a1")
        val filtered = VaultFolderTreeHelper.buildIndentedFolderOptions(
            folders = listOf(b, a, aChild, aGrandChild),
            excludedFolderIds = excluded,
        )
        assertEquals(
            listOf("a" to 0, "b" to 0),
            filtered.map { it.folder.folderId to it.depth },
        )
    }

    @Test
    fun `resolveUniqueSiblingName 自动避开同级大小写冲突并遵守最大长度限制`() {
        val existing = setOf("旅行", "旅行 (2)", "Work")
        assertEquals("学习", VaultFolderTreeHelper.resolveUniqueSiblingName("学习", existing))
        assertEquals("旅行 (3)", VaultFolderTreeHelper.resolveUniqueSiblingName("旅行", existing))
        assertEquals("work (2)", VaultFolderTreeHelper.resolveUniqueSiblingName("work", existing))

        val maxLenName = "x".repeat(VaultFolderTreeHelper.MAX_FOLDER_NAME_LENGTH)
        val resolvedLong = VaultFolderTreeHelper.resolveUniqueSiblingName(maxLenName, setOf(maxLenName))
        assertTrue(resolvedLong.length <= VaultFolderTreeHelper.MAX_FOLDER_NAME_LENGTH)
        assertTrue(resolvedLong.endsWith(" (2)"))
    }
}
