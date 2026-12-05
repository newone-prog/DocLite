package com.doclite.app.parser

import com.doclite.app.model.ChartModel
import com.doclite.app.model.PptAlignment
import com.doclite.app.model.PptVerticalAlignment
import com.doclite.app.model.PresentationModel
import com.doclite.app.model.SlideBounds
import com.doclite.app.model.SlideItem
import com.doclite.app.model.SlideModel
import com.doclite.app.model.SlideTableCell
import com.doclite.app.model.SlideTableRow
import com.doclite.app.model.TextRun
import com.doclite.app.model.TextSpacing
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * High-fidelity streaming PPTX presentation parser.
 * Extracts:
 * - Slide dimensions (aspect ratio) from presentation.xml
 * - Theme color scheme from theme1.xml
 * - SlideMaster & SlideLayout backgrounds (solid, gradient, image) and placeholder bounds
 * - Slide backgrounds (solid, gradient, background image)
 * - Exact positioned shapes (bounds, fill, border, insets, vertical anchor, paragraph spacing, alignment, bullets, runs)
 * - Positioned images, tables, and charts
 */
object PptxStreamingParser {

    private const val EMU_PER_POINT = 12700f
    private const val DEFAULT_SLIDE_W_EMU = 12192000f // 16:9 (960pt)
    private const val DEFAULT_SLIDE_H_EMU = 6858000f  // 16:9 (540pt)

    private data class SlideRels(
        val images: Map<String, String> = emptyMap(),
        val charts: Map<String, String> = emptyMap(),
        val layoutTarget: String? = null,
        val masterTarget: String? = null,
        val diagrams: Map<String, String> = emptyMap()
    )

    private data class BackgroundStyle(
        val colorHex: String? = null,
        val gradientColors: List<String> = emptyList(),
        val imageFile: File? = null
    ) {
        val isEmpty: Boolean
            get() = colorHex == null && gradientColors.isEmpty() && imageFile == null
    }

    private data class TemplateInfo(
        val background: BackgroundStyle = BackgroundStyle(),
        val placeholderBounds: Map<String, SlideBounds> = emptyMap()
    )

    fun parse(
        inputStream: InputStream,
        title: String = "Presentation",
        cacheDir: File? = null
    ): PresentationModel {
        var slideWidthEmu = DEFAULT_SLIDE_W_EMU
        var slideHeightEmu = DEFAULT_SLIDE_H_EMU
        val themeColors = mutableMapOf<String, String>()

        val slideXmlMap = sortedMapOf<Int, ByteArray>()
        val slideRelsMap = mutableMapOf<Int, ByteArray>()
        val layoutXmlMap = mutableMapOf<String, ByteArray>()
        val layoutRelsMap = mutableMapOf<String, ByteArray>()
        val masterXmlMap = mutableMapOf<String, ByteArray>()
        val masterRelsMap = mutableMapOf<String, ByteArray>()
        val mediaFiles = mutableMapOf<String, File>()
        val chartModels = mutableMapOf<String, ChartModel>()
        val claimedCharts = mutableSetOf<String>()
        val diagramXmlMap = mutableMapOf<String, ByteArray>()

        val sessionMediaDir = cacheDir?.let { dir ->
            dir.listFiles { file -> file.isDirectory && file.name.startsWith("pptx_media_") }
                ?.forEach { it.deleteRecursively() }
            File(dir, "pptx_media_${System.currentTimeMillis()}").apply { mkdirs() }
        }

        ZipInputStream(inputStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "ppt/presentation.xml" -> {
                        val dims = parsePresentationSize(zip.readBytes())
                        slideWidthEmu = dims.first
                        slideHeightEmu = dims.second
                    }
                    name == "ppt/theme/theme1.xml" -> {
                        themeColors.putAll(parseThemeColors(zip.readBytes()))
                    }
                    name.startsWith("ppt/slides/slide") && name.endsWith(".xml") && !name.contains("_rels") -> {
                        val slideNum = name.substringAfterLast("slide").substringBefore(".xml").toIntOrNull() ?: 999
                        slideXmlMap[slideNum] = zip.readBytes()
                    }
                    name.startsWith("ppt/slides/_rels/slide") && name.endsWith(".xml.rels") -> {
                        val slideNum = name.substringAfterLast("slide").substringBefore(".xml.rels").toIntOrNull() ?: 999
                        slideRelsMap[slideNum] = zip.readBytes()
                    }
                    name.startsWith("ppt/slideLayouts/slideLayout") && name.endsWith(".xml") && !name.contains("_rels") -> {
                        layoutXmlMap[name.substringAfterLast("/")] = zip.readBytes()
                    }
                    name.startsWith("ppt/slideLayouts/_rels/slideLayout") && name.endsWith(".xml.rels") -> {
                        val key = name.substringAfterLast("/").removeSuffix(".rels")
                        layoutRelsMap[key] = zip.readBytes()
                    }
                    name.startsWith("ppt/slideMasters/slideMaster") && name.endsWith(".xml") && !name.contains("_rels") -> {
                        masterXmlMap[name.substringAfterLast("/")] = zip.readBytes()
                    }
                    name.startsWith("ppt/slideMasters/_rels/slideMaster") && name.endsWith(".xml.rels") -> {
                        val key = name.substringAfterLast("/").removeSuffix(".rels")
                        masterRelsMap[key] = zip.readBytes()
                    }
                    name.startsWith("ppt/media/") && sessionMediaDir != null -> {
                        val fileName = name.substringAfterLast("/")
                        if (fileName.isNotEmpty()) {
                            val targetFile = File(sessionMediaDir, fileName)
                            FileOutputStream(targetFile).use { out ->
                                zip.copyTo(out)
                            }
                            mediaFiles[fileName] = targetFile
                        }
                    }
                    name.startsWith("ppt/charts/chart") && name.endsWith(".xml") -> {
                        val chartFileName = name.substringAfterLast("/")
                        OpenXmlChartParser.parse(zip)?.let { chartModel ->
                            chartModels[chartFileName] = chartModel
                        }
                    }
                    name.startsWith("ppt/diagrams/") && name.endsWith(".xml") && !name.contains("_rels") -> {
                        val diagFileName = name.substringAfterLast("/")
                        if (diagFileName.startsWith("drawing") || diagFileName.startsWith("data")) {
                            diagramXmlMap[diagFileName] = zip.readBytes()
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        // Parse masters
        val parsedMasters = mutableMapOf<String, TemplateInfo>()
        for ((masterName, xmlBytes) in masterXmlMap) {
            val rels = masterRelsMap[masterName]?.let { parseRelationships(it.inputStream()) } ?: SlideRels()
            parsedMasters[masterName] = parseTemplateInfo(
                xmlBytes = xmlBytes,
                rels = rels,
                mediaFiles = mediaFiles,
                themeColors = themeColors,
                slideW = slideWidthEmu,
                slideH = slideHeightEmu
            )
        }

        // Parse layouts and inherit master background if layout has none
        val parsedLayouts = mutableMapOf<String, TemplateInfo>()
        val layoutToMaster = mutableMapOf<String, String>()
        for ((layoutName, xmlBytes) in layoutXmlMap) {
            val rels = layoutRelsMap[layoutName]?.let { parseRelationships(it.inputStream()) } ?: SlideRels()
            rels.masterTarget?.let { layoutToMaster[layoutName] = it }
            val info = parseTemplateInfo(
                xmlBytes = xmlBytes,
                rels = rels,
                mediaFiles = mediaFiles,
                themeColors = themeColors,
                slideW = slideWidthEmu,
                slideH = slideHeightEmu
            )
            parsedLayouts[layoutName] = info
        }

        val slides = mutableListOf<SlideModel>()
        var sequentialIndex = 1

        for ((slideNum, xmlBytes) in slideXmlMap) {
            val rels = slideRelsMap[slideNum]?.let { parseRelationships(it.inputStream()) } ?: SlideRels()
            val layoutName = rels.layoutTarget
            val layoutInfo = layoutName?.let { parsedLayouts[it] }
            val masterName = layoutName?.let { layoutToMaster[it] }
            val masterInfo = masterName?.let { parsedMasters[it] } ?: parsedMasters.values.firstOrNull()

            val inheritedBg = when {
                layoutInfo != null && !layoutInfo.background.isEmpty -> layoutInfo.background
                masterInfo != null && !masterInfo.background.isEmpty -> masterInfo.background
                else -> BackgroundStyle()
            }

            val mergedPlaceholders = buildMap {
                masterInfo?.placeholderBounds?.let { putAll(it) }
                layoutInfo?.placeholderBounds?.let { putAll(it) }
            }

            val slide = parseSlide(
                stream = xmlBytes.inputStream(),
                slideNumber = sequentialIndex,
                imageRelMap = rels.images,
                chartRelMap = rels.charts,
                diagramRelMap = rels.diagrams,
                mediaFiles = mediaFiles,
                chartModels = chartModels,
                claimedCharts = claimedCharts,
                diagramXmlMap = diagramXmlMap,
                themeColors = themeColors,
                slideW = slideWidthEmu,
                slideH = slideHeightEmu,
                inheritedBg = inheritedBg,
                placeholderBounds = mergedPlaceholders
            )
            slides.add(slide)
            sequentialIndex++
        }

        // Attach any unassigned charts to the first slide
        val unclaimed = chartModels.filterKeys { it !in claimedCharts }.values
        if (unclaimed.isNotEmpty() && slides.isNotEmpty()) {
            val firstSlide = slides[0]
            val updatedItems = firstSlide.items.toMutableList()
            for (chart in unclaimed) {
                updatedItems.add(SlideItem.ChartBlock(chart))
            }
            slides[0] = firstSlide.copy(items = updatedItems)
        }

        if (slides.isEmpty()) {
            slides.add(
                SlideModel(
                    slideNumber = 1,
                    title = "Empty Slide",
                    items = listOf(SlideItem.TextBlock("No slide content available"))
                )
            )
        }

        return PresentationModel(
            title = title,
            slides = slides,
            slideWidthPt = slideWidthEmu / EMU_PER_POINT,
            slideHeightPt = slideHeightEmu / EMU_PER_POINT
        )
    }

    private fun parsePresentationSize(bytes: ByteArray): Pair<Float, Float> {
        return try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "sldSz") {
                    val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull()
                    val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull()
                    if (cx != null && cy != null && cx > 0f && cy > 0f) {
                        return Pair(cx, cy)
                    }
                }
                eventType = parser.next()
            }
            Pair(DEFAULT_SLIDE_W_EMU, DEFAULT_SLIDE_H_EMU)
        } catch (_: Throwable) {
            Pair(DEFAULT_SLIDE_W_EMU, DEFAULT_SLIDE_H_EMU)
        }
    }

    private fun parseThemeColors(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            var inClrScheme = false
            var currentKey: String? = null
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "clrScheme" -> inClrScheme = true
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6" -> {
                                if (inClrScheme) currentKey = parser.name
                            }
                            "srgbClr" -> {
                                val v = parser.getAttributeValue(null, "val")
                                if (inClrScheme && currentKey != null && !v.isNullOrBlank()) {
                                    map[currentKey!!] = v
                                }
                            }
                            "sysClr" -> {
                                val v = parser.getAttributeValue(null, "lastClr")
                                if (inClrScheme && currentKey != null && !v.isNullOrBlank() && !map.containsKey(currentKey!!)) {
                                    map[currentKey!!] = v
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "clrScheme" -> inClrScheme = false
                            "dk1", "lt1", "dk2", "lt2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6" -> {
                                currentKey = null
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {
            // Best effort
        }
        return map
    }

    private fun parseRelationships(stream: InputStream): SlideRels {
        val imageMap = mutableMapOf<String, String>()
        val chartMap = mutableMapOf<String, String>()
        val diagramMap = mutableMapOf<String, String>()
        var layoutTarget: String? = null
        var masterTarget: String? = null
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(stream, "UTF-8")

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val type = parser.getAttributeValue(null, "Type") ?: ""
                    val target = parser.getAttributeValue(null, "Target") ?: ""

                    when {
                        type.endsWith("/image", ignoreCase = true) || target.contains("media/") -> {
                            val fileName = target.substringAfterLast("/")
                            if (id != null && fileName.isNotEmpty()) imageMap[id] = fileName
                        }
                        type.endsWith("/chart", ignoreCase = true) || target.contains("charts/") -> {
                            val fileName = target.substringAfterLast("/")
                            if (id != null && fileName.isNotEmpty()) chartMap[id] = fileName
                        }
                        type.endsWith("/slideLayout", ignoreCase = true) || target.contains("slideLayout") -> {
                            layoutTarget = target.substringAfterLast("/")
                        }
                        type.endsWith("/slideMaster", ignoreCase = true) || target.contains("slideMaster") -> {
                            masterTarget = target.substringAfterLast("/")
                        }
                        target.contains("diagrams/") -> {
                            val fileName = target.substringAfterLast("/")
                            if (id != null && fileName.isNotEmpty()) diagramMap[id] = fileName
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {
            // Best effort
        }
        return SlideRels(imageMap, chartMap, layoutTarget, masterTarget, diagramMap)
    }

    private fun parseTemplateInfo(
        xmlBytes: ByteArray,
        rels: SlideRels,
        mediaFiles: Map<String, File>,
        themeColors: Map<String, String>,
        slideW: Float,
        slideH: Float
    ): TemplateInfo {
        var bg = BackgroundStyle()
        val placeholders = mutableMapOf<String, SlideBounds>()
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(xmlBytes.inputStream(), "UTF-8")
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "bg" -> {
                            bg = parseBackground(parser, rels.images, mediaFiles, themeColors)
                        }
                        "sp" -> {
                            val info = parsePlaceholderBoundsFromShape(parser, slideW, slideH)
                            if (info != null) {
                                val (key, bounds) = info
                                placeholders[key] = bounds
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {
            // Best effort
        }
        return TemplateInfo(bg, placeholders)
    }

    private fun parsePlaceholderBoundsFromShape(
        parser: XmlPullParser,
        slideW: Float,
        slideH: Float
    ): Pair<String, SlideBounds>? {
        var depth = 1
        var phType: String? = null
        var phIdx: String? = null
        var bounds: SlideBounds? = null

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "ph" -> {
                            phType = parser.getAttributeValue(null, "type")
                            phIdx = parser.getAttributeValue(null, "idx")
                        }
                        "xfrm" -> {
                            bounds = parseXfrm(parser, slideW, slideH)
                            depth-- // parseXfrm consumes xfrm END_TAG
                        }
                    }
                }
                XmlPullParser.END_TAG -> depth--
            }
        }
        val b = bounds ?: return null
        val key = placeholderKey(phType, phIdx) ?: return null
        return Pair(key, b)
    }

    private fun placeholderKey(phType: String?, phIdx: String?): String? {
        return when {
            phType != null && phIdx != null -> "$phType:$phIdx"
            phType != null -> phType
            phIdx != null -> "idx:$phIdx"
            else -> null
        }
    }

    private fun parseBackground(
        parser: XmlPullParser,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>,
        themeColors: Map<String, String>
    ): BackgroundStyle {
        var depth = 1
        var bgColorHex: String? = null
        val gradientColors = mutableListOf<String>()
        var bgImageFile: File? = null
        var inGradFill = false

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "gradFill" -> inGradFill = true
                        "blip" -> {
                            val embedId = findEmbedAttr(parser)
                            val file = embedId?.let { imageRelMap[it] }?.let { mediaFiles[it] }
                            if (file != null && file.exists()) {
                                bgImageFile = file
                            }
                        }
                        "srgbClr" -> {
                            val valAttr = parser.getAttributeValue(null, "val")
                            if (!valAttr.isNullOrBlank()) {
                                if (inGradFill) gradientColors.add(valAttr)
                                else if (bgColorHex == null) bgColorHex = valAttr
                            }
                        }
                        "schemeClr" -> {
                            val resolved = resolveSchemeColor(parser.getAttributeValue(null, "val"), themeColors, isBackground = true)
                            if (resolved != null) {
                                if (inGradFill) gradientColors.add(resolved)
                                else if (bgColorHex == null) bgColorHex = resolved
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "gradFill") inGradFill = false
                    depth--
                }
            }
        }
        return BackgroundStyle(
            colorHex = bgColorHex ?: gradientColors.firstOrNull(),
            gradientColors = gradientColors,
            imageFile = bgImageFile
        )
    }

    private fun parseXfrm(parser: XmlPullParser, slideW: Float, slideH: Float): SlideBounds? {
        var depth = 1
        var x = 0f
        var y = 0f
        var cx = 0f
        var cy = 0f
        var hasOff = false
        var hasExt = false

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "off" -> {
                            x = parser.getAttributeValue(null, "x")?.toFloatOrNull() ?: 0f
                            y = parser.getAttributeValue(null, "y")?.toFloatOrNull() ?: 0f
                            hasOff = true
                        }
                        "ext" -> {
                            cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: 0f
                            cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: 0f
                            hasExt = true
                        }
                    }
                }
                XmlPullParser.END_TAG -> depth--
            }
        }
        if (!hasOff || !hasExt || cx <= 0f || cy <= 0f || slideW <= 0f || slideH <= 0f) return null
        return SlideBounds(
            xFraction = (x / slideW).coerceIn(0f, 1f),
            yFraction = (y / slideH).coerceIn(0f, 1f),
            wFraction = (cx / slideW).coerceIn(0.01f, 1f),
            hFraction = (cy / slideH).coerceIn(0.01f, 1f)
        )
    }

    private fun findEmbedAttr(parser: XmlPullParser): String? {
        return parser.getAttributeValue(null, "embed")
            ?: (0 until parser.attributeCount).firstNotNullOfOrNull { i ->
                if (parser.getAttributeName(i).contains("embed")) parser.getAttributeValue(i) else null
            }
    }

    private fun resolveSchemeColor(valAttr: String?, themeColors: Map<String, String>, isBackground: Boolean = false): String? {
        if (valAttr.isNullOrBlank()) return null
        val mappedKey = when (valAttr) {
            "bg1" -> "lt1"
            "bg2" -> "lt2"
            "tx1" -> "dk1"
            "tx2" -> "dk2"
            else -> valAttr
        }
        themeColors[mappedKey]?.let { return it }
        return if (isBackground) {
            when (valAttr) {
                "bg1", "lt1" -> "FFFFFF"
                "bg2", "lt2" -> "F8FAFC"
                "dk1", "tx1" -> "0F172A"
                "dk2", "tx2" -> "1E293B"
                else -> null
            }
        } else {
            when (valAttr) {
                "tx1", "dk1" -> "0F172A"
                "tx2", "dk2" -> "334155"
                "bg1", "lt1" -> "FFFFFF"
                "bg2", "lt2" -> "F8FAFC"
                "accent1" -> "2563EB"
                "accent2" -> "EA580C"
                "accent3" -> "0D9488"
                "accent4" -> "D97706"
                "accent5" -> "7C3AED"
                "accent6" -> "0284C7"
                else -> null
            }
        }
    }

    private fun parseSlide(
        stream: InputStream,
        slideNumber: Int,
        imageRelMap: Map<String, String>,
        chartRelMap: Map<String, String>,
        diagramRelMap: Map<String, String>,
        mediaFiles: Map<String, File>,
        chartModels: Map<String, ChartModel>,
        claimedCharts: MutableSet<String>,
        diagramXmlMap: Map<String, ByteArray>,
        themeColors: Map<String, String>,
        slideW: Float,
        slideH: Float,
        inheritedBg: BackgroundStyle,
        placeholderBounds: Map<String, SlideBounds>
    ): SlideModel {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        var title: String? = null
        val items = mutableListOf<SlideItem>()
        var slideBg = BackgroundStyle()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "bg" -> {
                        slideBg = parseBackground(parser, imageRelMap, mediaFiles, themeColors)
                    }
                    "sp" -> {
                        val parsed = parseShape(
                            parser = parser,
                            imageRelMap = imageRelMap,
                            mediaFiles = mediaFiles,
                            themeColors = themeColors,
                            slideW = slideW,
                            slideH = slideH,
                            placeholderBounds = placeholderBounds
                        )
                        if (parsed != null) {
                            if (parsed is SlideItem.ShapeBlock && parsed.isTitle && title == null) {
                                val firstText = parsed.paragraphs.joinToString(" ") { it.fullText }.trim()
                                if (firstText.isNotEmpty()) title = firstText
                            }
                            items.add(parsed)
                        }
                    }
                    "pic" -> {
                        val pic = parsePicture(
                            parser = parser,
                            imageRelMap = imageRelMap,
                            mediaFiles = mediaFiles,
                            slideW = slideW,
                            slideH = slideH
                        )
                        if (pic != null) items.add(pic)
                    }
                    "graphicFrame" -> {
                        val frameItem = parseGraphicFrame(
                            parser = parser,
                            chartRelMap = chartRelMap,
                            diagramRelMap = diagramRelMap,
                            chartModels = chartModels,
                            claimedCharts = claimedCharts,
                            diagramXmlMap = diagramXmlMap,
                            slideW = slideW,
                            slideH = slideH
                        )
                        if (frameItem != null) items.add(frameItem)
                    }
                }
            }
            eventType = parser.next()
        }

        val finalBg = if (!slideBg.isEmpty) slideBg else inheritedBg
        if (title == null) {
            val firstShape = items.filterIsInstance<SlideItem.ShapeBlock>().firstOrNull()
            val candidate = firstShape?.paragraphs?.firstOrNull()?.fullText?.trim()
            if (!candidate.isNullOrEmpty() && candidate.length <= 120) {
                title = candidate
            }
        }

        return SlideModel(
            slideNumber = slideNumber,
            title = title ?: "Slide $slideNumber",
            items = items,
            backgroundColorHex = finalBg.colorHex,
            backgroundImageFile = finalBg.imageFile,
            backgroundGradientColors = finalBg.gradientColors
        )
    }

    private fun parseShape(
        parser: XmlPullParser,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>,
        themeColors: Map<String, String>,
        slideW: Float,
        slideH: Float,
        placeholderBounds: Map<String, SlideBounds>
    ): SlideItem? {
        var depth = 1
        var isTitle = false
        var phType: String? = null
        var phIdx: String? = null
        var descr: String? = null

        var bounds: SlideBounds? = null
        var fillColorHex: String? = null
        var borderColorHex: String? = null
        var shapeImageFile: File? = null

        var verticalAlign = PptVerticalAlignment.TOP
        var insetLeftPt = 7.2f
        var insetTopPt = 3.6f
        var insetRightPt = 7.2f
        var insetBottomPt = 3.6f

        val paragraphs = mutableListOf<SlideItem.TextBlock>()

        var inSpPr = false
        var inLn = false
        var inTxBody = false
        var inP = false
        var inR = false
        var inT = false
        var inSpcBef = false
        var inSpcAft = false
        var inLnSpc = false

        var pAlgn = PptAlignment.LEFT
        var pLevel = 0
        var hasBuNone = false
        var buChar: String? = null
        var isAutoNum = false
        var marLPt = 0f
        var indentPt = 0f
        var spcBefPt = 0f
        var spcAftPt = 0f
        var lnSpcMult = 1.15f

        val currentRuns = mutableListOf<TextRun>()
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runStrike = false
        var runColor: String? = null
        var runFontSizeSp: Float? = null
        val currentRunText = StringBuilder()

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "cNvPr" -> {
                            val d = parser.getAttributeValue(null, "descr")
                            if (!d.isNullOrBlank()) descr = d
                        }
                        "ph" -> {
                            phType = parser.getAttributeValue(null, "type")
                            phIdx = parser.getAttributeValue(null, "idx")
                            if (phType == "title" || phType == "ctrTitle" || phType == "subTitle") {
                                isTitle = true
                            }
                        }
                        "spPr" -> inSpPr = true
                        "ln" -> if (inSpPr) inLn = true
                        "xfrm" -> {
                            if (inSpPr) {
                                bounds = parseXfrm(parser, slideW, slideH)
                                depth--
                            }
                        }
                        "blip" -> {
                            if (inSpPr) {
                                val embedId = findEmbedAttr(parser)
                                val file = embedId?.let { imageRelMap[it] }?.let { mediaFiles[it] }
                                if (file != null && file.exists()) {
                                    shapeImageFile = file
                                }
                            }
                        }
                        "txBody" -> inTxBody = true
                        "bodyPr" -> {
                            if (inTxBody) {
                                verticalAlign = when (parser.getAttributeValue(null, "anchor")) {
                                    "ctr" -> PptVerticalAlignment.MIDDLE
                                    "b" -> PptVerticalAlignment.BOTTOM
                                    else -> PptVerticalAlignment.TOP
                                }
                                parser.getAttributeValue(null, "lIns")?.toFloatOrNull()?.let { insetLeftPt = it / EMU_PER_POINT }
                                parser.getAttributeValue(null, "tIns")?.toFloatOrNull()?.let { insetTopPt = it / EMU_PER_POINT }
                                parser.getAttributeValue(null, "rIns")?.toFloatOrNull()?.let { insetRightPt = it / EMU_PER_POINT }
                                parser.getAttributeValue(null, "bIns")?.toFloatOrNull()?.let { insetBottomPt = it / EMU_PER_POINT }
                            }
                        }
                        "p" -> {
                            if (inTxBody) {
                                inP = true
                                pAlgn = PptAlignment.LEFT
                                pLevel = 0
                                hasBuNone = false
                                buChar = null
                                isAutoNum = false
                                marLPt = 0f
                                indentPt = 0f
                                spcBefPt = 0f
                                spcAftPt = 0f
                                lnSpcMult = 1.15f
                                currentRuns.clear()
                            }
                        }
                        "pPr" -> {
                            if (inP) {
                                pAlgn = when (parser.getAttributeValue(null, "algn")) {
                                    "ctr" -> PptAlignment.CENTER
                                    "r" -> PptAlignment.RIGHT
                                    "just" -> PptAlignment.JUSTIFY
                                    else -> PptAlignment.LEFT
                                }
                                pLevel = parser.getAttributeValue(null, "lvl")?.toIntOrNull() ?: 0
                                parser.getAttributeValue(null, "marL")?.toFloatOrNull()?.let { marLPt = it / EMU_PER_POINT }
                                parser.getAttributeValue(null, "indent")?.toFloatOrNull()?.let { indentPt = it / EMU_PER_POINT }
                            }
                        }
                        "spcBef" -> if (inP) inSpcBef = true
                        "spcAft" -> if (inP) inSpcAft = true
                        "lnSpc" -> if (inP) inLnSpc = true
                        "spcPts" -> {
                            val pts = parser.getAttributeValue(null, "val")?.toFloatOrNull()?.div(100f)
                            if (pts != null) {
                                if (inSpcBef) spcBefPt = pts
                                else if (inSpcAft) spcAftPt = pts
                            }
                        }
                        "spcPct" -> {
                            val pct = parser.getAttributeValue(null, "val")?.toFloatOrNull()?.div(100000f)
                            if (pct != null && inLnSpc) {
                                lnSpcMult = pct.coerceIn(0.8f, 3.0f)
                            }
                        }
                        "buNone" -> if (inP) hasBuNone = true
                        "buChar" -> if (inP) buChar = parser.getAttributeValue(null, "char") ?: "•"
                        "buAutoNum" -> if (inP) isAutoNum = true
                        "r" -> {
                            if (inP) {
                                inR = true
                                runBold = false
                                runItalic = false
                                runUnderline = false
                                runStrike = false
                                runColor = null
                                runFontSizeSp = null
                                currentRunText.setLength(0)
                            }
                        }
                        "rPr" -> {
                            if (inR) {
                                val bAttr = parser.getAttributeValue(null, "b")
                                if (bAttr == "1" || bAttr == "true") runBold = true
                                val iAttr = parser.getAttributeValue(null, "i")
                                if (iAttr == "1" || iAttr == "true") runItalic = true
                                val uAttr = parser.getAttributeValue(null, "u")
                                if (!uAttr.isNullOrBlank() && uAttr != "none") runUnderline = true
                                val strikeAttr = parser.getAttributeValue(null, "strike")
                                if (!strikeAttr.isNullOrBlank() && strikeAttr != "noStrike") runStrike = true
                                parser.getAttributeValue(null, "sz")?.toFloatOrNull()?.let { runFontSizeSp = it / 100f }
                            }
                        }
                        "srgbClr" -> {
                            val v = parser.getAttributeValue(null, "val")
                            if (!v.isNullOrBlank()) {
                                when {
                                    inR -> runColor = v
                                    inLn && borderColorHex == null -> borderColorHex = v
                                    inSpPr && !inLn && fillColorHex == null -> fillColorHex = v
                                }
                            }
                        }
                        "schemeClr" -> {
                            val v = resolveSchemeColor(parser.getAttributeValue(null, "val"), themeColors)
                            if (v != null) {
                                when {
                                    inR && runColor == null -> runColor = v
                                    inLn && borderColorHex == null -> borderColorHex = v
                                    inSpPr && !inLn && fillColorHex == null -> fillColorHex = v
                                }
                            }
                        }
                        "t" -> if (inR) inT = true
                        "br" -> if (inP) currentRuns.add(TextRun(text = "\n"))
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inP && inT) {
                        currentRunText.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                    when (parser.name) {
                        "t" -> inT = false
                        "r" -> {
                            if (inR) {
                                inR = false
                                val rawText = currentRunText.toString()
                                val text = FormulaFormatter.formatInlineMath(rawText)
                                if (text.isNotEmpty()) {
                                    currentRuns.add(
                                        TextRun(
                                            text = text,
                                            isBold = runBold,
                                            isItalic = runItalic,
                                            isUnderline = runUnderline,
                                            isStrike = runStrike,
                                            colorHex = runColor,
                                            fontSizeSp = runFontSizeSp
                                        )
                                    )
                                }
                            }
                        }
                        "spcBef" -> inSpcBef = false
                        "spcAft" -> inSpcAft = false
                        "lnSpc" -> inLnSpc = false
                        "p" -> {
                            if (inP) {
                                inP = false
                                val fullText = currentRuns.joinToString("") { it.text }
                                if (fullText.isNotBlank()) {
                                    val isBullet = when {
                                        isTitle || hasBuNone -> false
                                        buChar != null || isAutoNum -> true
                                        pLevel > 0 -> true
                                        else -> false
                                    }
                                    paragraphs.add(
                                        SlideItem.TextBlock(
                                            runs = currentRuns.toList(),
                                            fullText = fullText.trim(),
                                            isTitle = isTitle,
                                            isBullet = isBullet,
                                            bulletChar = buChar,
                                            level = pLevel,
                                            alignment = pAlgn,
                                            spacing = TextSpacing(
                                                spaceBeforePt = spcBefPt,
                                                spaceAfterPt = spcAftPt,
                                                lineSpacingMultiplier = lnSpcMult,
                                                marginLeftPt = marLPt,
                                                indentPt = indentPt
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        "ln" -> inLn = false
                        "spPr" -> inSpPr = false
                        "txBody" -> inTxBody = false
                    }
                }
            }
        }

        val resolvedBounds = bounds ?: run {
            val k1 = placeholderKey(phType, phIdx)
            val k2 = phType?.let { placeholderKey(it, null) }
            val k3 = phIdx?.let { placeholderKey(null, it) }
            placeholderBounds[k1] ?: placeholderBounds[k2] ?: placeholderBounds[k3]
        }

        if (shapeImageFile != null) {
            return SlideItem.ImageBlock(
                imageFile = shapeImageFile!!,
                descr = descr,
                bounds = resolvedBounds
            )
        }

        if (paragraphs.isEmpty() && fillColorHex == null && borderColorHex == null) {
            return null
        }

        return SlideItem.ShapeBlock(
            paragraphs = paragraphs,
            bounds = resolvedBounds,
            fillColorHex = fillColorHex,
            borderColorHex = borderColorHex,
            verticalAlignment = verticalAlign,
            insetLeftPt = insetLeftPt,
            insetTopPt = insetTopPt,
            insetRightPt = insetRightPt,
            insetBottomPt = insetBottomPt,
            isTitle = isTitle
        )
    }

    private fun parsePicture(
        parser: XmlPullParser,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>,
        slideW: Float,
        slideH: Float
    ): SlideItem.ImageBlock? {
        var depth = 1
        var descr: String? = null
        var imageFile: File? = null
        var bounds: SlideBounds? = null

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "cNvPr" -> {
                            val d = parser.getAttributeValue(null, "descr")
                            if (!d.isNullOrBlank()) descr = d
                        }
                        "blip" -> {
                            val embedId = findEmbedAttr(parser)
                            val file = embedId?.let { imageRelMap[it] }?.let { mediaFiles[it] }
                            if (file != null && file.exists()) {
                                imageFile = file
                            }
                        }
                        "xfrm" -> {
                            bounds = parseXfrm(parser, slideW, slideH)
                            depth--
                        }
                    }
                }
                XmlPullParser.END_TAG -> depth--
            }
        }
        val f = imageFile ?: return null
        return SlideItem.ImageBlock(imageFile = f, descr = descr, bounds = bounds)
    }

    private fun parseGraphicFrame(
        parser: XmlPullParser,
        chartRelMap: Map<String, String>,
        diagramRelMap: Map<String, String>,
        chartModels: Map<String, ChartModel>,
        claimedCharts: MutableSet<String>,
        diagramXmlMap: Map<String, ByteArray>,
        slideW: Float,
        slideH: Float
    ): SlideItem? {
        var depth = 1
        var bounds: SlideBounds? = null
        var tableBlock: SlideItem.TableBlock? = null
        var chartBlock: SlideItem.ChartBlock? = null
        var diagramBlock: SlideItem.ShapeBlock? = null

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "xfrm" -> {
                            bounds = parseXfrm(parser, slideW, slideH)
                            depth--
                        }
                        "tbl" -> {
                            tableBlock = parsePptTable(parser)
                            depth-- // parsePptTable consumes tbl END_TAG
                        }
                        "chart" -> {
                            val chartId = parser.getAttributeValue(null, "id")
                                ?: (0 until parser.attributeCount).firstNotNullOfOrNull { i ->
                                    if (parser.getAttributeName(i).contains("id")) parser.getAttributeValue(i) else null
                                }
                            if (chartId != null) {
                                val chartFileName = chartRelMap[chartId]
                                val chart = chartFileName?.let { chartModels[it] }
                                if (chart != null) {
                                    chartBlock = SlideItem.ChartBlock(chart = chart)
                                    claimedCharts.add(chartFileName)
                                }
                            }
                        }
                        "relIds" -> {
                            val relIds = (0 until parser.attributeCount).mapNotNull { i ->
                                parser.getAttributeValue(i)
                            }
                            val diagFileName = relIds.firstNotNullOfOrNull { id -> diagramRelMap[id] }
                                ?: diagramRelMap.values.firstOrNull { it.startsWith("drawing") }
                                ?: diagramRelMap.values.firstOrNull()
                            val diagBytes = diagFileName?.let { diagramXmlMap[it] }
                            if (diagBytes != null) {
                                diagramBlock = parseDiagramFallback(diagBytes)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> depth--
            }
        }
        return when {
            tableBlock != null -> tableBlock!!.copy(bounds = bounds)
            chartBlock != null -> chartBlock!!.copy(bounds = bounds)
            diagramBlock != null -> diagramBlock!!.copy(bounds = bounds)
            else -> null
        }
    }

    private fun parseDiagramFallback(xmlBytes: ByteArray): SlideItem.ShapeBlock? {
        val paragraphs = mutableListOf<SlideItem.TextBlock>()
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(xmlBytes.inputStream(), "UTF-8")
            var inP = false
            var inT = false
            val currentText = StringBuilder()
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "p" -> {
                            inP = true
                            currentText.clear()
                        }
                        "t" -> if (inP) inT = true
                    }
                    XmlPullParser.TEXT -> if (inT) currentText.append(parser.text ?: "")
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "t" -> inT = false
                        "p" -> {
                            val txt = currentText.toString().trim()
                            if (txt.isNotEmpty()) {
                                paragraphs.add(
                                    SlideItem.TextBlock(
                                        runs = listOf(TextRun(text = txt, fontSizeSp = 13f)),
                                        fullText = txt,
                                        isBullet = true
                                    )
                                )
                            }
                            inP = false
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {}
        if (paragraphs.isEmpty()) return null
        return SlideItem.ShapeBlock(
            paragraphs = paragraphs,
            fillColorHex = "F8FAFC",
            borderColorHex = "CBD5E1",
            insetLeftPt = 12f,
            insetTopPt = 10f,
            insetRightPt = 12f,
            insetBottomPt = 10f
        )
    }

    private fun parsePptTable(parser: XmlPullParser): SlideItem.TableBlock? {
        val rows = mutableListOf<SlideTableRow>()
        var depth = 1

        var currentCells = mutableListOf<SlideTableCell>()
        val currentCellText = StringBuilder()
        val currentCellRuns = mutableListOf<TextRun>()
        val currentRunText = StringBuilder()
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runStrike = false
        var runColor: String? = null
        var cellAlgn = PptAlignment.LEFT
        var insideT = false
        var insideTc = false

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "tr" -> currentCells = mutableListOf()
                        "tc" -> {
                            insideTc = true
                            currentCellText.setLength(0)
                            currentCellRuns.clear()
                            cellAlgn = PptAlignment.LEFT
                        }
                        "pPr" -> {
                            cellAlgn = when (parser.getAttributeValue(null, "algn")) {
                                "ctr" -> PptAlignment.CENTER
                                "r" -> PptAlignment.RIGHT
                                "just" -> PptAlignment.JUSTIFY
                                else -> PptAlignment.LEFT
                            }
                        }
                        "r" -> {
                            runBold = false
                            runItalic = false
                            runUnderline = false
                            runStrike = false
                            runColor = null
                            currentRunText.setLength(0)
                        }
                        "rPr" -> {
                            val bAttr = parser.getAttributeValue(null, "b")
                            if (bAttr == "1" || bAttr == "true") runBold = true
                            val iAttr = parser.getAttributeValue(null, "i")
                            if (iAttr == "1" || iAttr == "true") runItalic = true
                            val uAttr = parser.getAttributeValue(null, "u")
                            if (!uAttr.isNullOrBlank() && uAttr != "none") runUnderline = true
                            val strikeAttr = parser.getAttributeValue(null, "strike")
                            if (!strikeAttr.isNullOrBlank() && strikeAttr != "noStrike") runStrike = true
                        }
                        "srgbClr" -> {
                            val valAttr = parser.getAttributeValue(null, "val")
                            if (!valAttr.isNullOrBlank()) runColor = valAttr
                        }
                        "t" -> insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideTc && insideT) currentRunText.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    depth--
                    when (parser.name) {
                        "t" -> insideT = false
                        "r" -> {
                            val t = currentRunText.toString()
                            if (t.isNotEmpty()) {
                                currentCellRuns.add(
                                    TextRun(
                                        text = t,
                                        isBold = runBold,
                                        isItalic = runItalic,
                                        isUnderline = runUnderline,
                                        isStrike = runStrike,
                                        colorHex = runColor
                                    )
                                )
                                currentCellText.append(t)
                            }
                        }
                        "p" -> if (currentCellText.isNotEmpty()) currentCellText.append("\n")
                        "tc" -> {
                            insideTc = false
                            val txt = currentCellText.toString().trim()
                            val isBold = rows.isEmpty() || currentCellRuns.any { it.isBold }
                            currentCells.add(
                                SlideTableCell(
                                    text = txt,
                                    runs = currentCellRuns.toList(),
                                    isBold = isBold,
                                    alignment = cellAlgn
                                )
                            )
                        }
                        "tr" -> {
                            if (currentCells.isNotEmpty()) {
                                val isHeader = rows.isEmpty()
                                rows.add(SlideTableRow(cells = currentCells.toList(), isHeader = isHeader))
                            }
                        }
                    }
                }
            }
        }
        return if (rows.isNotEmpty()) SlideItem.TableBlock(rows) else null
    }
}
