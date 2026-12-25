package com.github.wangbo96.liquidplayer.vault

import com.github.wangbo96.liquidplayer.data.db.VaultFolderEntity
import com.github.wangbo96.liquidplayer.data.db.VaultVideoEntity

/**
 * 单个保险箱文件夹的聚合展示指标（包含全部子目录的递归统计）。
 */
data class VaultFolderMetrics(
    val directSubFolderCount: Int = 0,
    val totalVideoCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val coverVideo: VaultVideoEntity? = null,
)

/**
 * 供「移动到文件夹」选择器展示的层级目录项。
 */
data class VaultFolderTreeOption(
    val folder: VaultFolderEntity,
    val depth: Int,
)

/**
 * 私密保险箱虚拟文件夹树计算工具（纯 JVM 逻辑，便于直接单元测试）：
 * - 校验文件夹名称合法性；
 * - 生成面包屑路径、收集子树目录 ID、防止文件夹循环移动；
 * - 汇总每个文件夹的视频总数、占用体积与代表封面，并对异常失效 `folderId` 做根目录兜底。
 */
object VaultFolderTreeHelper {
    const val MAX_FOLDER_NAME_LENGTH = 60

    /**
     * 规范化文件夹名称（去除首尾空白）。
     */
    fun normalizeFolderName(rawName: String): String {
        return rawName.trim()
    }

    /**
     * 校验文件夹名称是否合法；合法返回 `null`，非法返回面向用户的中文错误说明。
     */
    fun validateFolderName(rawName: String): String? {
        val name = normalizeFolderName(rawName)
        if (name.isEmpty()) {
            return "文件夹名称不能为空"
        }
        if (name.length > MAX_FOLDER_NAME_LENGTH) {
            return "文件夹名称不能超过 $MAX_FOLDER_NAME_LENGTH 个字符"
        }
        if (name == "." || name == "..") {
            return "文件夹名称不能为 . 或 .."
        }
        if (name.any { ch -> ch == '/' || ch == '\\' || ch == '\n' || ch == '\r' || ch == '\u0000' }) {
            return "文件夹名称不能包含斜杠或换行符"
        }
        return null
    }

    /**
     * 规范化某个实体引用的目录 ID：若对应文件夹已不存在，回落到根目录（`null`），确保私密视频永不失联。
     */
    fun resolveEffectiveFolderId(
        folders: List<VaultFolderEntity>,
        folderId: String?,
    ): String? {
        if (folderId.isNullOrBlank()) {
            return null
        }
        val exists = folders.any { it.folderId == folderId }
        return if (exists) folderId else null
    }

    /**
     * 从当前所在文件夹向上回溯构造面包屑链（顺序：顶层目录 -> ... -> 当前目录）。
     * 内置 visited 集合，即使历史数据出现意外环路也不会死循环。
     */
    fun buildBreadcrumbs(
        folders: List<VaultFolderEntity>,
        currentFolderId: String?,
    ): List<VaultFolderEntity> {
        if (currentFolderId.isNullOrBlank()) {
            return emptyList()
        }
        val folderById = folders.associateBy { it.folderId }
        val chain = mutableListOf<VaultFolderEntity>()
        val visited = HashSet<String>()
        var cursorId: String? = currentFolderId

        while (cursorId != null && visited.add(cursorId)) {
            val folder = folderById[cursorId] ?: break
            chain.add(folder)
            cursorId = folder.parentFolderId
        }
        chain.reverse()
        return chain
    }

    /**
     * 收集指定文件夹自身及其所有子孙文件夹的 ID 集合（广度优先，带防环保护）。
     */
    fun collectSubtreeFolderIds(
        folders: List<VaultFolderEntity>,
        rootFolderId: String,
    ): Set<String> {
        val childrenByParent = folders.groupBy { it.parentFolderId }
        val collected = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        collected.add(rootFolderId)
        queue.addLast(rootFolderId)

        while (queue.isNotEmpty()) {
            val currentId = queue.removeFirst()
            val children = childrenByParent[currentId].orEmpty()
            for (child in children) {
                if (collected.add(child.folderId)) {
                    queue.addLast(child.folderId)
                }
            }
        }
        return collected
    }

    /**
     * 校验是否可以将 [folderId] 移动到 [targetParentId] 下：
     * - 禁止移动到自身或自身任意子孙目录下（防止循环树）；
     * - 目标父目录不为根目录时，必须真实存在。
     */
    fun canMoveFolder(
        folders: List<VaultFolderEntity>,
        folderId: String,
        targetParentId: String?,
    ): Boolean {
        val folderById = folders.associateBy { it.folderId }
        if (folderId !in folderById) {
            return false
        }
        if (targetParentId == null) {
            return true
        }
        if (targetParentId !in folderById) {
            return false
        }
        val forbiddenTargets = collectSubtreeFolderIds(folders, folderId)
        return targetParentId !in forbiddenTargets
    }

    /**
     * 筛选当前目录 [currentFolderId] 下应展示的直接子文件夹列表（名称不区分大小写升序）。
     */
    fun listDirectChildFolders(
        folders: List<VaultFolderEntity>,
        currentFolderId: String?,
    ): List<VaultFolderEntity> {
        val validIds = folders.map { it.folderId }.toHashSet()
        return folders
            .filter { folder ->
                val effectiveParent = folder.parentFolderId?.takeIf { it in validIds && it != folder.folderId }
                effectiveParent == currentFolderId
            }
            .sortedWith(
                compareBy<VaultFolderEntity>({ it.name.lowercase() }, { it.createdAtMs })
            )
    }

    /**
     * 筛选当前目录 [currentFolderId] 下直接存放的视频列表（已按最近导入降序保留原顺序）。
     * 当处于根目录（`currentFolderId == null`）时，自动接管指向已失效目录的孤儿视频，确保不丢片。
     */
    fun listDirectVideos(
        folders: List<VaultFolderEntity>,
        videos: List<VaultVideoEntity>,
        currentFolderId: String?,
    ): List<VaultVideoEntity> {
        val validIds = folders.map { it.folderId }.toHashSet()
        return videos.filter { video ->
            val effectiveFolderId = video.folderId?.takeIf { it in validIds }
            effectiveFolderId == currentFolderId
        }
    }

    /**
     * 计算所有文件夹的聚合指标（直接子目录数、整个子树总视频数、总大小与代表封面视频）。
     */
    fun buildFolderMetrics(
        folders: List<VaultFolderEntity>,
        videos: List<VaultVideoEntity>,
    ): Map<String, VaultFolderMetrics> {
        if (folders.isEmpty()) {
            return emptyMap()
        }
        val validIds = folders.map { it.folderId }.toHashSet()
        val childrenByParent = folders.groupBy { folder ->
            folder.parentFolderId?.takeIf { it in validIds && it != folder.folderId }
        }
        val videosByFolder = videos.groupBy { video ->
            video.folderId?.takeIf { it in validIds }
        }

        val metricsById = HashMap<String, VaultFolderMetrics>(folders.size)
        for (folder in folders) {
            val directSubCount = childrenByParent[folder.folderId]?.size ?: 0
            val subtreeIds = collectSubtreeFolderIds(folders, folder.folderId)

            var totalVideos = 0
            var totalBytes = 0L
            var directCoverCandidate: VaultVideoEntity? = null
            var subtreeCoverCandidate: VaultVideoEntity? = null

            for (subId in subtreeIds) {
                val subVideos = videosByFolder[subId].orEmpty()
                totalVideos += subVideos.size
                for (video in subVideos) {
                    totalBytes += video.originalSizeBytes.coerceAtLeast(0L)
                    if (!video.thumbnailFileName.isNullOrBlank()) {
                        if (subId == folder.folderId) {
                            if (directCoverCandidate == null || video.importedAtMs > directCoverCandidate.importedAtMs) {
                                directCoverCandidate = video
                            }
                        }
                        if (subtreeCoverCandidate == null || video.importedAtMs > subtreeCoverCandidate.importedAtMs) {
                            subtreeCoverCandidate = video
                        }
                    }
                }
            }

            metricsById[folder.folderId] = VaultFolderMetrics(
                directSubFolderCount = directSubCount,
                totalVideoCount = totalVideos,
                totalSizeBytes = totalBytes,
                coverVideo = directCoverCandidate ?: subtreeCoverCandidate,
            )
        }
        return metricsById
    }

    /**
     * 生成按树状层级深度前序排列的文件夹选项列表，便于「移动到文件夹」弹窗以缩进方式展示全部目录。
     */
    fun buildIndentedFolderOptions(
        folders: List<VaultFolderEntity>,
        excludedFolderIds: Set<String> = emptySet(),
    ): List<VaultFolderTreeOption> {
        if (folders.isEmpty()) {
            return emptyList()
        }
        val validIds = folders.map { it.folderId }.toHashSet()
        val childrenByParent = folders.groupBy { folder ->
            folder.parentFolderId?.takeIf { it in validIds && it != folder.folderId }
        }
        val result = mutableListOf<VaultFolderTreeOption>()
        val visited = HashSet<String>()

        fun traverse(parentId: String?, depth: Int) {
            val children = childrenByParent[parentId]
                .orEmpty()
                .sortedWith(compareBy<VaultFolderEntity>({ it.name.lowercase() }, { it.createdAtMs }))
            for (child in children) {
                if (child.folderId in excludedFolderIds) {
                    continue
                }
                if (!visited.add(child.folderId)) {
                    continue
                }
                result.add(VaultFolderTreeOption(folder = child, depth = depth))
                traverse(parentId = child.folderId, depth = depth + 1)
            }
        }

        traverse(parentId = null, depth = 0)
        return result
    }

    /**
     * 当子文件夹被上移到上级目录且遇到同名冲突时，生成不冲突的新名称（如 `旅行 (2)`）。
     */
    fun resolveUniqueSiblingName(
        baseName: String,
        existingSiblingNames: Set<String>,
    ): String {
        val normalizedExisting = existingSiblingNames.map { it.trim().lowercase() }.toHashSet()
        val trimmedBase = baseName.trim()
        if (trimmedBase.lowercase() !in normalizedExisting) {
            return trimmedBase
        }
        var suffix = 2
        while (true) {
            val suffixText = " ($suffix)"
            val maxBaseLen = (MAX_FOLDER_NAME_LENGTH - suffixText.length).coerceAtLeast(1)
            val truncatedBase = if (trimmedBase.length > maxBaseLen) {
                trimmedBase.substring(0, maxBaseLen)
            } else {
                trimmedBase
            }
            val candidate = "$truncatedBase$suffixText"
            if (candidate.lowercase() !in normalizedExisting) {
                return candidate
            }
            suffix++
        }
    }
}
