package com.github.wangbo96.liquidplayer.player

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * 当前生效的字幕来源模式。
 */
enum class SubtitleSourceMode {
    /** 关闭字幕显示 */
    OFF,
    /** 使用视频内封字幕轨道 */
    EMBEDDED,
    /** 使用本地导入的外挂字幕文件 */
    EXTERNAL,
}

/**
 * 解析后的单条字幕时间片段。
 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/**
 * 持久化存储在应用沙盒 `filesDir/fonts/` 中的自定义字体条目。
 */
data class CustomSubtitleFont(
    val fileName: String,
    val displayName: String,
    val filePath: String,
)

/**
 * 字幕实时渲染状态，直接提供给播放页 DraggableSubtitleOverlay 展示。
 */
data class SubtitleDisplayState(
    val sourceMode: SubtitleSourceMode = SubtitleSourceMode.OFF,
    val externalFileName: String? = null,
    val externalFilePath: String? = null,
    val offsetMs: Long = 0L,
    val activeLines: List<String> = emptyList(),
    val displayText: String = "",
    val isVisible: Boolean = false,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val availableFonts: List<CustomSubtitleFont> = emptyList(),
    val totalExternalCueCount: Int = 0,
)

/**
 * 字幕管理器：统一管理外挂字幕解析（SRT/VTT/ASS/SSA）、内封字幕同步、
 * 毫秒级时间轴同步偏移以及自定义字体（.ttf/.otf）持久化导入。
 */
class SubtitleManager(context: Context) {

    private val appContext = context.applicationContext
    private val fontsDir = File(appContext.filesDir, FONTS_DIR_NAME)

    private val _state = MutableStateFlow(SubtitleDisplayState())
    val state: StateFlow<SubtitleDisplayState> = _state.asStateFlow()

    private var externalCues: List<SubtitleCue> = emptyList()
    private var maxExternalCueDurationMs: Long = 0L
    private var embeddedLines: List<String> = emptyList()
    private var lastVideoPositionMs: Long = 0L

    private var cachedFontPath: String? = null
    private var cachedTypeface: Typeface? = null

    init {
        refreshAvailableFonts()
    }

    /**
     * 从系统文件选择器导入本地外挂字幕文件（支持 .srt / .vtt / .ass / .ssa）。
     * 自动识别 UTF-8 / UTF-16 / GB18030 编码，避免中文外挂字幕乱码。
     */
    suspend fun importExternalSubtitle(
        uri: Uri,
        fallbackFileName: String? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val resolvedName = queryDisplayName(uri)
                ?: fallbackFileName
                ?: uri.lastPathSegment
                ?: "external.srt"

            val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes()
            } ?: return@withContext Result.failure(IllegalStateException("无法读取所选字幕文件"))

            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("字幕文件内容为空"))
            }

            val decodedText = SubtitleParser.decodeSubtitleBytes(rawBytes)
            loadExternalSubtitleText(
                rawText = decodedText,
                fileName = resolvedName,
                filePath = uri.toString(),
            )
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    /**
     * 直接解析外挂字幕文本并切换为外挂字幕显示模式。
     */
    fun loadExternalSubtitleText(
        rawText: String,
        fileName: String,
        filePath: String? = null,
    ): Result<Int> {
        val parsed = SubtitleParser.parse(rawText, fileName)
        if (parsed.isEmpty()) {
            return Result.failure(IllegalArgumentException("未解析到有效字幕内容，请确认文件格式为 SRT/VTT/ASS/SSA"))
        }

        externalCues = parsed
        maxExternalCueDurationMs = parsed.maxOfOrNull { (it.endMs - it.startMs).coerceAtLeast(0L) } ?: 0L

        val current = _state.value
        _state.value = current.copy(
            sourceMode = SubtitleSourceMode.EXTERNAL,
            externalFileName = fileName,
            externalFilePath = filePath,
            totalExternalCueCount = parsed.size,
        )
        refreshVisibleLines()
        return Result.success(parsed.size)
    }

    /**
     * 播放器回调当前播放位置（毫秒），在外挂字幕模式下同步计算当前时刻应展示的字幕。
     */
    fun updatePlaybackPosition(positionMs: Long) {
        val safePosition = positionMs.coerceAtLeast(0L)
        lastVideoPositionMs = safePosition
        if (_state.value.sourceMode != SubtitleSourceMode.EXTERNAL) {
            return
        }
        refreshVisibleLines()
    }

    /**
     * 接收播放器回调的内封字幕文本行列表。
     */
    fun updateEmbeddedCues(lines: List<String>) {
        embeddedLines = lines
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (_state.value.sourceMode == SubtitleSourceMode.EMBEDDED) {
            refreshVisibleLines()
        }
    }

    /**
     * 切换为内封字幕模式。
     */
    fun switchToEmbeddedMode() {
        _state.value = _state.value.copy(sourceMode = SubtitleSourceMode.EMBEDDED)
        refreshVisibleLines()
    }

    /**
     * 切换为已加载的外挂字幕模式；若尚未加载外挂字幕则返回 false。
     */
    fun switchToExternalMode(): Boolean {
        if (externalCues.isEmpty()) {
            return false
        }
        _state.value = _state.value.copy(sourceMode = SubtitleSourceMode.EXTERNAL)
        refreshVisibleLines()
        return true
    }

    /**
     * 关闭字幕显示，但不清空已导入的外挂字幕缓存，方便用户随时重新开启。
     */
    fun disableSubtitles() {
        _state.value = _state.value.copy(
            sourceMode = SubtitleSourceMode.OFF,
            activeLines = emptyList(),
            displayText = "",
            isVisible = false,
        )
    }

    /**
     * 清空已导入的外挂字幕，用于切换新视频时重置状态。
     */
    fun clearExternalSubtitle() {
        externalCues = emptyList()
        maxExternalCueDurationMs = 0L
        val current = _state.value
        val nextMode = if (current.sourceMode == SubtitleSourceMode.EXTERNAL) {
            SubtitleSourceMode.OFF
        } else {
            current.sourceMode
        }
        _state.value = current.copy(
            sourceMode = nextMode,
            externalFileName = null,
            externalFilePath = null,
            totalExternalCueCount = 0,
        )
        refreshVisibleLines()
    }

    /**
     * 设置字幕时间轴同步偏移（毫秒）。
     * 约定：正数表示字幕延后出现（例如 +500ms），负数表示字幕提前出现（例如 -500ms）。
     */
    fun setOffsetMs(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
        if (_state.value.offsetMs == clamped) {
            return
        }
        _state.value = _state.value.copy(offsetMs = clamped)
        refreshVisibleLines()
    }

    /**
     * 以相对增量微调字幕时间轴同步偏移（例如 +100ms / -100ms）。
     */
    fun adjustOffsetMs(deltaMs: Long) {
        setOffsetMs(_state.value.offsetMs + deltaMs)
    }

    /**
     * 重置字幕同步偏移为 0 毫秒。
     */
    fun resetOffset() {
        setOffsetMs(0L)
    }

    /**
     * 导入自定义字体文件（.ttf / .otf），持久化拷贝至 `filesDir/fonts/` 目录并校验可读性。
     */
    suspend fun importFont(uri: Uri): Result<CustomSubtitleFont> = withContext(Dispatchers.IO) {
        try {
            val rawName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "custom_font.ttf"
            val extension = rawName.substringAfterLast('.', "").lowercase()
            if (extension != "ttf" && extension != "otf") {
                return@withContext Result.failure(IllegalArgumentException("仅支持导入 .ttf 或 .otf 字体文件"))
            }

            if (!fontsDir.exists()) {
                fontsDir.mkdirs()
            }

            val safeName = sanitizeFontFileName(rawName)
            val targetFile = File(fontsDir, safeName)

            val copied = appContext.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false

            if (!copied || !targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException("拷贝字体文件失败"))
            }

            // 导入后立即尝试加载，确保损坏的字体不会留存到沙盒目录导致后续渲染异常
            val loadedTypeface = runCatching { Typeface.createFromFile(targetFile) }.getOrNull()
            if (loadedTypeface == null) {
                targetFile.delete()
                return@withContext Result.failure(IllegalArgumentException("字体文件损坏或格式不受支持"))
            }

            val fontItem = CustomSubtitleFont(
                fileName = targetFile.name,
                displayName = targetFile.nameWithoutExtension,
                filePath = targetFile.absolutePath,
            )

            cachedFontPath = fontItem.filePath
            cachedTypeface = loadedTypeface
            refreshAvailableFonts()
            selectCustomFont(fontItem.filePath)
            Result.success(fontItem)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    /**
     * 刷新已导入到 `filesDir/fonts/` 的自定义字体列表。
     */
    fun refreshAvailableFonts() {
        val list = if (fontsDir.exists() && fontsDir.isDirectory) {
            fontsDir.listFiles()
                ?.filter { file ->
                    file.isFile && (file.extension.equals("ttf", ignoreCase = true) ||
                        file.extension.equals("otf", ignoreCase = true))
                }
                ?.sortedBy { it.name.lowercase() }
                ?.map { file ->
                    CustomSubtitleFont(
                        fileName = file.name,
                        displayName = file.nameWithoutExtension,
                        filePath = file.absolutePath,
                    )
                }
                ?: emptyList()
        } else {
            emptyList()
        }

        val currentPath = _state.value.customFontPath
        val stillExists = currentPath != null && list.any { it.filePath == currentPath }
        _state.value = _state.value.copy(
            availableFonts = list,
            customFontPath = if (stillExists) currentPath else null,
            customFontName = if (stillExists) _state.value.customFontName else null,
        )
    }

    /**
     * 选中指定路径的自定义字体；传入 null 或空白字符串恢复系统默认字体。
     */
    fun selectCustomFont(filePath: String?) {
        if (filePath.isNullOrBlank()) {
            cachedFontPath = null
            cachedTypeface = null
            _state.value = _state.value.copy(
                customFontPath = null,
                customFontName = null,
            )
            return
        }

        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            selectCustomFont(null)
            return
        }

        _state.value = _state.value.copy(
            customFontPath = file.absolutePath,
            customFontName = file.nameWithoutExtension,
        )
    }

    /**
     * 删除指定已导入的自定义字体文件。
     */
    fun deleteCustomFont(filePath: String): Boolean {
        val target = File(filePath)
        val deleted = target.exists() && target.delete()
        if (cachedFontPath == filePath) {
            cachedFontPath = null
            cachedTypeface = null
        }
        refreshAvailableFonts()
        return deleted
    }

    /**
     * 加载当前选中的自定义字体 Typeface（带内存缓存，避免 Compose 重组反复读盘）。
     * 未设置或文件不可用时返回 null，由界面回退系统默认字体。
     */
    fun loadCurrentTypeface(): Typeface? {
        val path = _state.value.customFontPath ?: return null
        if (path == cachedFontPath && cachedTypeface != null) {
            return cachedTypeface
        }

        val file = File(path)
        if (!file.exists() || !file.isFile) {
            return null
        }

        val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
        cachedFontPath = path
        cachedTypeface = loaded
        return loaded
    }

    private fun refreshVisibleLines() {
        val current = _state.value
        val nextLines = when (current.sourceMode) {
            SubtitleSourceMode.OFF -> emptyList()
            SubtitleSourceMode.EMBEDDED -> embeddedLines
            SubtitleSourceMode.EXTERNAL -> {
                // 正偏移表示延后显示，因此用当前视频时刻减去偏移量去检索字幕原时间轴
                val effectiveTimeMs = lastVideoPositionMs - current.offsetMs
                SubtitleParser.findActiveCues(
                    sortedCues = externalCues,
                    effectiveTimeMs = effectiveTimeMs,
                    maxCueDurationMs = maxExternalCueDurationMs,
                ).map { it.text }
            }
        }

        val nextDisplayText = nextLines.joinToString("\n")
        val nextVisible = current.sourceMode != SubtitleSourceMode.OFF && nextDisplayText.isNotBlank()

        if (current.activeLines == nextLines && current.isVisible == nextVisible) {
            return
        }

        _state.value = current.copy(
            activeLines = nextLines,
            displayText = nextDisplayText,
            isVisible = nextVisible,
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun sanitizeFontFileName(rawName: String): String {
        val cleaned = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifEmpty { "custom_font.ttf" }
    }

    companion object {
        private const val FONTS_DIR_NAME = "fonts"
        private const val MAX_OFFSET_MS = 600_000L // 最大支持 +/-10 分钟时间轴偏移
    }
}

/**
 * 纯 Kotlin 字幕解析与时间检索工具，不依赖 Android 环境，便于单元测试直接验证。
 */
object SubtitleParser {

    private val srtVttTimeRangeRegex = Regex(
        """(\d{1,2}:)?\d{1,2}:\d{2}[,.]\d{1,3}\s*-->\s*(\d{1,2}:)?\d{1,2}:\d{2}[,.]\d{1,3}.*"""
    )
    private val assOverrideTagRegex = Regex("""\{[^}]*\}""")
    private val htmlTagRegex = Regex("""<[^>]+>""")

    /**
     * 自动识别字幕字节流编码：优先检查 BOM，其次严格校验 UTF-8，
     * 若含非法 UTF-8 序列则回退 GB18030（完整覆盖国内常见 GBK/GB2312 中文外挂字幕）。
     */
    fun decodeSubtitleBytes(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }

        // 先尝试严格 UTF-8 解码，合法即直接返回
        try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            // 非合法 UTF-8，继续回退中文编码
        }

        return try {
            String(bytes, Charset.forName("GB18030"))
        } catch (_: Exception) {
            String(bytes, StandardCharsets.UTF_8)
        }
    }

    /**
     * 按文件名扩展名或内容特征自动分发解析器（SRT / VTT / ASS / SSA）。
     */
    fun parse(content: String, fileName: String? = null): List<SubtitleCue> {
        val normalized = normalizeLineEndings(content)
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()

        return when {
            ext == "ass" || ext == "ssa" -> parseAss(normalized)
            ext == "vtt" -> parseVtt(normalized)
            ext == "srt" -> parseSrt(normalized)
            normalized.trimStart().startsWith("WEBVTT", ignoreCase = true) -> parseVtt(normalized)
            normalized.contains("[Events]", ignoreCase = true) &&
                normalized.contains("Dialogue:", ignoreCase = true) -> parseAss(normalized)
            else -> parseSrt(normalized)
        }
    }

    /**
     * 解析 SubRip (.srt) 字幕。
     */
    fun parseSrt(content: String): List<SubtitleCue> {
        val lines = normalizeLineEndings(content).split('\n')
        val cues = mutableListOf<SubtitleCue>()
        var index = 0

        while (index < lines.size) {
            val line = lines[index].trim()
            if (!line.contains("-->") || !srtVttTimeRangeRegex.matches(line)) {
                index++
                continue
            }

            val timePair = parseArrowTimeRange(line)
            index++
            if (timePair == null) {
                continue
            }

            val textLines = mutableListOf<String>()
            while (index < lines.size && lines[index].isNotBlank()) {
                val cleaned = cleanMarkupText(lines[index])
                if (cleaned.isNotEmpty()) {
                    textLines.add(cleaned)
                }
                index++
            }

            if (textLines.isNotEmpty() && timePair.second > timePair.first) {
                cues.add(
                    SubtitleCue(
                        startMs = timePair.first,
                        endMs = timePair.second,
                        text = textLines.joinToString("\n"),
                    )
                )
            }
        }

        return cues.sortedBy { it.startMs }
    }

    /**
     * 解析 WebVTT (.vtt) 字幕，自动跳过头部、NOTE 注释块与 STYLE 样式块。
     */
    fun parseVtt(content: String): List<SubtitleCue> {
        val lines = normalizeLineEndings(content).split('\n')
        val cues = mutableListOf<SubtitleCue>()
        var index = 0

        while (index < lines.size) {
            val trimmed = lines[index].trim()

            if (trimmed.startsWith("NOTE") || trimmed.startsWith("STYLE") || trimmed.startsWith("REGION")) {
                // 跳过整个注释/样式段落直到空行
                while (index < lines.size && lines[index].isNotBlank()) {
                    index++
                }
                index++
                continue
            }

            if (!trimmed.contains("-->") || !srtVttTimeRangeRegex.matches(trimmed)) {
                index++
                continue
            }

            val timePair = parseArrowTimeRange(trimmed)
            index++
            if (timePair == null) {
                continue
            }

            val textLines = mutableListOf<String>()
            while (index < lines.size && lines[index].isNotBlank()) {
                val cleaned = cleanMarkupText(lines[index])
                if (cleaned.isNotEmpty()) {
                    textLines.add(cleaned)
                }
                index++
            }

            if (textLines.isNotEmpty() && timePair.second > timePair.first) {
                cues.add(
                    SubtitleCue(
                        startMs = timePair.first,
                        endMs = timePair.second,
                        text = textLines.joinToString("\n"),
                    )
                )
            }
        }

        return cues.sortedBy { it.startMs }
    }

    /**
     * 解析 ASS / SSA 特效字幕，清洗 `{...}` 特效标签、过滤矢量绘图指令，提取纯文本对白。
     */
    fun parseAss(content: String): List<SubtitleCue> {
        val lines = normalizeLineEndings(content).split('\n')
        val cues = mutableListOf<SubtitleCue>()

        var inEventsSection = false
        var startCol = 1
        var endCol = 2
        var textCol = 9
        var columnCount = 10

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith(";")) {
                continue
            }

            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                inEventsSection = trimmed.equals("[Events]", ignoreCase = true)
                continue
            }

            if (!inEventsSection) {
                continue
            }

            if (trimmed.startsWith("Format:", ignoreCase = true)) {
                val headers = trimmed.substringAfter(':').split(',').map { it.trim().lowercase() }
                columnCount = headers.size
                startCol = headers.indexOf("start").takeIf { it >= 0 } ?: startCol
                endCol = headers.indexOf("end").takeIf { it >= 0 } ?: endCol
                textCol = headers.indexOf("text").takeIf { it >= 0 } ?: textCol
                continue
            }

            if (!trimmed.startsWith("Dialogue:", ignoreCase = true)) {
                continue
            }

            // Text 字段本身可能包含逗号，必须按 Format 定义的列数上限分割
            val payload = trimmed.substringAfter(':').trimStart()
            val parts = payload.split(',', limit = columnCount)
            if (parts.size <= maxOf(startCol, endCol, textCol)) {
                continue
            }

            val startMs = parseAssTimestampMs(parts[startCol].trim()) ?: continue
            val endMs = parseAssTimestampMs(parts[endCol].trim()) ?: continue
            if (endMs <= startMs) {
                continue
            }

            val cleanedText = cleanAssDialogueText(parts[textCol])
            if (cleanedText.isNotEmpty()) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleanedText))
            }
        }

        return cues.sortedBy { it.startMs }
    }

    /**
     * 在按 startMs 升序排列的字幕列表中检索指定有效时间点的全部生效字幕（支持双语重叠条目）。
     */
    fun findActiveCues(
        sortedCues: List<SubtitleCue>,
        effectiveTimeMs: Long,
        maxCueDurationMs: Long = Long.MAX_VALUE,
    ): List<SubtitleCue> {
        if (sortedCues.isEmpty() || effectiveTimeMs < 0L) {
            return emptyList()
        }

        // 二分查找最后一个 startMs <= effectiveTimeMs 的位置
        var low = 0
        var high = sortedCues.lastIndex
        var upperBound = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (sortedCues[mid].startMs <= effectiveTimeMs) {
                upperBound = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        if (upperBound < 0) {
            return emptyList()
        }

        val earliestPossibleStart = if (maxCueDurationMs == Long.MAX_VALUE) {
            Long.MIN_VALUE
        } else {
            effectiveTimeMs - maxCueDurationMs
        }

        val matched = mutableListOf<SubtitleCue>()
        for (i in upperBound downTo 0) {
            val cue = sortedCues[i]
            if (cue.startMs < earliestPossibleStart) {
                break
            }
            if (effectiveTimeMs >= cue.startMs && effectiveTimeMs < cue.endMs) {
                matched.add(cue)
            }
        }

        matched.reverse()
        return matched
    }

    private fun normalizeLineEndings(raw: String): String {
        return raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
    }

    private fun parseArrowTimeRange(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) {
            return null
        }
        val startToken = parts[0].trim()
        // VTT 结束时间后可能紧跟排版属性（例如 align:middle），仅取首段时间戳
        val endToken = parts[1].trim().substringBefore(' ').substringBefore('\t')

        val startMs = parseFlexibleTimestampMs(startToken) ?: return null
        val endMs = parseFlexibleTimestampMs(endToken) ?: return null
        return startMs to endMs
    }

    private fun parseFlexibleTimestampMs(token: String): Long? {
        val normalized = token.replace(',', '.')
        val mainAndFrac = normalized.split('.')
        val hmsParts = mainAndFrac[0].split(':')
        if (hmsParts.size !in 2..3) {
            return null
        }

        val hours: Long
        val minutes: Long
        val seconds: Long
        if (hmsParts.size == 3) {
            hours = hmsParts[0].toLongOrNull() ?: return null
            minutes = hmsParts[1].toLongOrNull() ?: return null
            seconds = hmsParts[2].toLongOrNull() ?: return null
        } else {
            hours = 0L
            minutes = hmsParts[0].toLongOrNull() ?: return null
            seconds = hmsParts[1].toLongOrNull() ?: return null
        }

        val millis = if (mainAndFrac.size >= 2) {
            val fracDigits = mainAndFrac[1].take(3).padEnd(3, '0')
            fracDigits.toLongOrNull() ?: return null
        } else {
            0L
        }

        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun parseAssTimestampMs(token: String): Long? {
        val mainAndFrac = token.replace(',', '.').split('.')
        val hmsParts = mainAndFrac[0].split(':')
        if (hmsParts.size != 3) {
            return null
        }

        val hours = hmsParts[0].toLongOrNull() ?: return null
        val minutes = hmsParts[1].toLongOrNull() ?: return null
        val seconds = hmsParts[2].toLongOrNull() ?: return null

        // ASS 标准小数位为厘秒（1/100 秒），兼容 1-3 位写法
        val millis = if (mainAndFrac.size >= 2) {
            val frac = mainAndFrac[1]
            when (frac.length) {
                1 -> (frac.toLongOrNull() ?: return null) * 100L
                2 -> (frac.toLongOrNull() ?: return null) * 10L
                else -> frac.take(3).toLongOrNull() ?: return null
            }
        } else {
            0L
        }

        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun cleanMarkupText(rawLine: String): String {
        val withoutAssTags = assOverrideTagRegex.replace(rawLine, "")
        val withoutHtml = htmlTagRegex.replace(withoutAssTags, "")
        return decodeHtmlEntities(withoutHtml).trim()
    }

    private fun cleanAssDialogueText(rawText: String): String {
        // 含有 \p1-\p9 矢量绘图指令的条目不是可读字幕文本，直接跳过
        if (rawText.contains(Regex("""\\p[1-9]"""))) {
            return ""
        }

        val withoutTags = assOverrideTagRegex.replace(rawText, "")
        val withNewlines = withoutTags
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")

        return withNewlines
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
    }
}
