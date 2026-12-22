package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.InflaterInputStream

/**
 * Dual-engine PDF editor:
 * 1. Primary: Pure-Kotlin lossless PDF incremental updater that masks the old Center Name &
 *    Address lines on Page 1 and writes crisp Type1 Helvetica-Bold replacements while preserving
 *    100% of original vector text, logos, tables, signatures, and subsequent pages.
 * 2. Fallback: High-DPI PdfRenderer -> PdfDocument rebuild for encrypted or XRef-stream PDFs.
 */
object PdfCenterEditor {

    private data class DetectedLayout(
        val xLeft: Float,
        val centerBaselineY: Float,
        val addressBaselineY: Float,
        val fontSize: Float,
        val maskTop: Float,
        val maskBottom: Float,
        val found: Boolean
    )

    private data class ObjEntry(val offset: Int)

    suspend fun applyPatch(
        context: Context,
        originalBytes: ByteArray,
        config: PdfPatchConfig
    ): PdfPatchResult = withContext(Dispatchers.IO) {
        val pageInfo = inspectWithRenderer(context, originalBytes)

        // Try lossless vector incremental update first
        val vectorAttempt = runCatching {
            patchVectorIncremental(originalBytes, config, pageInfo.first, pageInfo.second, pageInfo.third)
        }.getOrNull()

        if (vectorAttempt != null) {
            // Quick sanity check that Android PdfRenderer can still open the patched PDF
            val valid = runCatching {
                val verified = inspectWithRenderer(context, vectorAttempt.bytes)
                verified.first > 0
            }.getOrDefault(false)
            if (valid) return@withContext vectorAttempt
        }

        // Fallback: high-DPI raster rebuild via PdfRenderer + PdfDocument
        patchHighDpiFallback(context, originalBytes, config)
    }

    private fun inspectWithRenderer(
        context: Context,
        pdfBytes: ByteArray
    ): Triple<Int, Float, Float> {
        val tmp = File.createTempFile("inspect_", ".pdf", context.cacheDir)
        return try {
            tmp.writeBytes(pdfBytes)
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) {
                        Triple(0, 595f, 842f)
                    } else {
                        renderer.openPage(0).use { page ->
                            Triple(renderer.pageCount, page.width.toFloat(), page.height.toFloat())
                        }
                    }
                }
            }
        } finally {
            tmp.delete()
        }
    }

    private fun patchVectorIncremental(
        original: ByteArray,
        config: PdfPatchConfig,
        pageCount: Int,
        fallbackWidth: Float,
        fallbackHeight: Float
    ): PdfPatchResult? {
        val latin = String(original, StandardCharsets.ISO_8859_1)

        // Skip encrypted PDFs or XRef-stream-only PDFs for incremental classic xref update
        if (latin.contains("/Encrypt ") || latin.contains("/Type /XRef") || latin.contains("/Type/XRef")) {
            return null
        }

        // Find last startxref offset
        val startXrefMatches = Regex("""startxref\s+(\d+)""").findAll(latin).toList()
        if (startXrefMatches.isEmpty()) return null
        val oldStartXref = startXrefMatches.last().groupValues[1].toIntOrNull() ?: return null

        // Verify classic xref table at oldStartXref
        if (oldStartXref < 0 || oldStartXref >= original.size) return null
        val xrefSnippet = latin.substring(oldStartXref, minOf(original.size, oldStartXref + 20))
        if (!xrefSnippet.trimStart().startsWith("xref")) return null

        // Parse last trailer dictionary
        val trailerIdx = latin.lastIndexOf("trailer")
        if (trailerIdx < 0) return null
        val trailerDict = extractDictAfter(latin, trailerIdx + "trailer".length) ?: return null

        val oldSize = Regex("""/Size\s+(\d+)""").find(trailerDict)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        val rootRef = Regex("""/Root\s+(\d+\s+\d+\s+R)""").find(trailerDict)?.groupValues?.get(1)
            ?: return null
        val infoRef = Regex("""/Info\s+(\d+\s+\d+\s+R)""").find(trailerDict)?.groupValues?.get(1)
        val rootNum = rootRef.split(Regex("""\s+"""))[0].toInt()

        val objects = parseObjectOffsets(latin)
        val rootDict = getObjectDict(latin, objects, rootNum) ?: return null
        val pagesNum = Regex("""/Pages\s+(\d+)\s+\d+\s+R""").find(rootDict)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null

        val page1Num = findFirstPageObject(latin, objects, pagesNum) ?: return null
        val page1DictRaw = getObjectDict(latin, objects, page1Num) ?: return null

        // Resolve MediaBox (may be inherited from parent /Pages)
        val mediaBox = findMediaBox(latin, objects, page1Num)
            ?: floatArrayOf(0f, 0f, fallbackWidth, fallbackHeight)
        val pageHeight = (mediaBox[3] - mediaBox[1]).let { if (it > 0f) it else 842f }

        // Resolve /Contents reference(s)
        val existingContentsRefs = extractContentsRefs(page1DictRaw)
        if (existingContentsRefs.isEmpty()) return null

        // Attempt smart auto-detection of Center Name & Address coordinates in Page 1 stream
        val detected = detectEonbtCenterLayout(original, latin, objects, existingContentsRefs, page1DictRaw, config)

        val effectiveX = detected.xLeft
        val effectiveCenterY = detected.centerBaselineY + config.yOffsetPt
        val effectiveAddressY = detected.addressBaselineY + config.yOffsetPt
        val effectiveFontSize = if (config.fontSize != 7.0f) config.fontSize else detected.fontSize
        val effectiveMaskTop = (detected.maskTop + config.yOffsetPt).coerceAtLeast(0f)
        val effectiveMaskBottom = (detected.maskBottom + config.yOffsetPt).coerceAtMost(pageHeight)

        // Build overlay PDF stream (standard bottom-up coordinates)
        val rectBottomPdf = pageHeight - effectiveMaskBottom
        val rectHeight = (effectiveMaskBottom - effectiveMaskTop).coerceAtLeast(10f)
        val rectWidth = (config.maskRight - config.maskLeft).coerceAtLeast(100f)
        val centerYPdf = pageHeight - effectiveCenterY
        val addressYPdf = pageHeight - effectiveAddressY

        val centerLineText = "${config.centerLabel} ${config.centerName.trim()}".trim()
        val addressLineText = "${config.addressLabel} ${config.address.trim()}".trim()

        val sbOverlay = StringBuilder()
        sbOverlay.append("Q\n")
        sbOverlay.append("q\n")
        // Crisp pure-white mask over previous center name and address
        sbOverlay.append("1 1 1 rg\n")
        sbOverlay.append(
            String.format(
                Locale.US,
                "%.2f %.2f %.2f %.2f re f\n",
                config.maskLeft,
                rectBottomPdf,
                rectWidth,
                rectHeight
            )
        )
        if (config.highlightChanges) {
            sbOverlay.append("0.88 0.98 0.96 rg\n")
            sbOverlay.append(
                String.format(
                    Locale.US,
                    "%.2f %.2f %.2f %.2f re f\n",
                    config.maskLeft,
                    rectBottomPdf,
                    rectWidth,
                    rectHeight
                )
            )
            sbOverlay.append("0.05 0.43 0.43 RG 0.6 w\n")
            sbOverlay.append(
                String.format(
                    Locale.US,
                    "%.2f %.2f %.2f %.2f re S\n",
                    config.maskLeft,
                    rectBottomPdf,
                    rectWidth,
                    rectHeight
                )
            )
        }
        // Pure black Helvetica-Bold replacement lines
        sbOverlay.append("0 0 0 rg\n")
        sbOverlay.append("BT\n")
        sbOverlay.append(String.format(Locale.US, "/FClinicB %.2f Tf\n", effectiveFontSize))
        sbOverlay.append(String.format(Locale.US, "1 0 0 1 %.2f %.2f Tm\n", effectiveX, centerYPdf))
        sbOverlay.append("(${escapePdfText(centerLineText)}) Tj\n")
        sbOverlay.append("ET\n")

        sbOverlay.append("BT\n")
        sbOverlay.append(String.format(Locale.US, "/FClinicB %.2f Tf\n", effectiveFontSize))
        sbOverlay.append(String.format(Locale.US, "1 0 0 1 %.2f %.2f Tm\n", effectiveX, addressYPdf))
        sbOverlay.append("(${escapePdfText(addressLineText)}) Tj\n")
        sbOverlay.append("ET\n")
        sbOverlay.append("Q\n")

        val prefixBytes = "q\n".toByteArray(StandardCharsets.ISO_8859_1)
        val overlayBytes = sbOverlay.toString().toByteArray(StandardCharsets.ISO_8859_1)

        // Allocate new PDF object numbers
        val prefixObjNum = oldSize
        val fontObjNum = oldSize + 1
        val overlayObjNum = oldSize + 2
        val newResourcesObjNum = oldSize + 3
        val newSize = oldSize + 4

        // Clone Page 1 /Resources dict and inject /FClinicB
        val existingResourcesDict = resolveResourcesDict(latin, objects, page1DictRaw) ?: "<< >>"
        val updatedResourcesDict = injectFontIntoResources(existingResourcesDict, "FClinicB", fontObjNum)

        // Rewrite Page 1 dict with updated /Contents array and /Resources ref
        val contentsArrayStr = buildString {
            append("[ ")
            append("$prefixObjNum 0 R ")
            existingContentsRefs.forEach { append("$it ") }
            append("$overlayObjNum 0 R ]")
        }
        val updatedPage1Dict = rewritePageDict(page1DictRaw, contentsArrayStr, "$newResourcesObjNum 0 R")

        // Serialize incremental update
        val out = ByteArrayOutputStream(original.size + 4096)
        out.write(original)
        if (original.isEmpty() || (original.last() != '\n'.code.toByte() && original.last() != '\r'.code.toByte())) {
            out.write("\n".toByteArray(StandardCharsets.ISO_8859_1))
        }

        val updatedOffsets = LinkedHashMap<Int, Int>()

        fun writeObj(objNum: Int, body: String) {
            updatedOffsets[objNum] = out.size()
            out.write("$objNum 0 obj\n$body\nendobj\n".toByteArray(StandardCharsets.ISO_8859_1))
        }

        fun writeStreamObj(objNum: Int, streamBytes: ByteArray) {
            updatedOffsets[objNum] = out.size()
            out.write(
                "$objNum 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n"
                    .toByteArray(StandardCharsets.ISO_8859_1)
            )
            out.write(streamBytes)
            out.write("\nendstream\nendobj\n".toByteArray(StandardCharsets.ISO_8859_1))
        }

        writeStreamObj(prefixObjNum, prefixBytes)
        writeObj(
            fontObjNum,
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"
        )
        writeStreamObj(overlayObjNum, overlayBytes)
        writeObj(newResourcesObjNum, updatedResourcesDict)
        writeObj(page1Num, updatedPage1Dict)

        val newXrefOffset = out.size()
        val xrefBuilder = StringBuilder()
        xrefBuilder.append("xref\n")
        xrefBuilder.append("$page1Num 1\n")
        xrefBuilder.append(formatXrefEntry(updatedOffsets[page1Num]!!))
        xrefBuilder.append("$prefixObjNum 4\n")
        for (n in prefixObjNum..newResourcesObjNum) {
            xrefBuilder.append(formatXrefEntry(updatedOffsets[n]!!))
        }
        xrefBuilder.append("trailer\n<<\n")
        xrefBuilder.append("/Size $newSize\n")
        xrefBuilder.append("/Root $rootRef\n")
        if (infoRef != null) {
            xrefBuilder.append("/Info $infoRef\n")
        }
        xrefBuilder.append("/Prev $oldStartXref\n")
        xrefBuilder.append(">>\n")
        xrefBuilder.append("startxref\n$newXrefOffset\n%%EOF\n")

        out.write(xrefBuilder.toString().toByteArray(StandardCharsets.ISO_8859_1))

        return PdfPatchResult(
            bytes = out.toByteArray(),
            engineMode = PatchEngineMode.VECTOR_LOSSLESS,
            pageCount = pageCount,
            pageWidthPt = mediaBox[2] - mediaBox[0],
            pageHeightPt = pageHeight,
            autoDetectedCoords = detected.found
        )
    }

    private fun patchHighDpiFallback(
        context: Context,
        originalBytes: ByteArray,
        config: PdfPatchConfig
    ): PdfPatchResult {
        val tmp = File.createTempFile("fallback_in_", ".pdf", context.cacheDir)
        val out = ByteArrayOutputStream()
        var totalPages = 0
        var pageW = 595f
        var pageH = 842f

        try {
            tmp.writeBytes(originalBytes)
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    totalPages = renderer.pageCount
                    val doc = PdfDocument()
                    val scale = 2.5f

                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            if (i == 0) {
                                pageW = page.width.toFloat()
                                pageH = page.height.toFloat()
                            }
                            val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                            val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                            val docPage = doc.startPage(pageInfo)
                            val canvas: Canvas = docPage.canvas
                            canvas.drawBitmap(bitmap, null, Rect(0, 0, page.width, page.height), null)
                            bitmap.recycle()

                            if (i == 0) {
                                val maskTop = (config.maskTop + config.yOffsetPt).coerceAtLeast(0f)
                                val maskBottom = (config.maskBottom + config.yOffsetPt).coerceAtMost(page.height.toFloat())
                                val rect = RectF(config.maskLeft, maskTop, config.maskRight.coerceAtMost(page.width - 10f), maskBottom)

                                val bgPaint = Paint().apply {
                                    color = if (config.highlightChanges) Color.rgb(224, 250, 245) else Color.WHITE
                                    style = Paint.Style.FILL
                                }
                                canvas.drawRect(rect, bgPaint)

                                if (config.highlightChanges) {
                                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.rgb(13, 110, 110)
                                        style = Paint.Style.STROKE
                                        strokeWidth = 0.6f
                                    }
                                    canvas.drawRect(rect, borderPaint)
                                }

                                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = Color.BLACK
                                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                                    textSize = config.fontSize
                                }
                                val centerLine = "${config.centerLabel} ${config.centerName.trim()}".trim()
                                val addrLine = "${config.addressLabel} ${config.address.trim()}".trim()
                                canvas.drawText(centerLine, config.xLeft, config.centerBaselineY + config.yOffsetPt, textPaint)
                                canvas.drawText(addrLine, config.xLeft, config.addressBaselineY + config.yOffsetPt, textPaint)
                            }
                            doc.finishPage(docPage)
                        }
                    }
                    doc.writeTo(out)
                    doc.close()
                }
            }
        } finally {
            tmp.delete()
        }

        return PdfPatchResult(
            bytes = out.toByteArray(),
            engineMode = PatchEngineMode.HIGH_DPI_FALLBACK,
            pageCount = totalPages,
            pageWidthPt = pageW,
            pageHeightPt = pageH,
            autoDetectedCoords = false
        )
    }

    /**
     * Renders a crisp preview bitmap for the specified page (0-indexed).
     * When [headerZoom] is true, crops & magnifies the top 23% of the page containing
     * the EONbt logo, Center Name, Address, and divider line.
     */
    suspend fun renderPreviewBitmap(
        context: Context,
        pdfBytes: ByteArray,
        pageIndex: Int,
        headerZoom: Boolean = false,
        targetWidthPx: Int = 1190
    ): Bitmap? = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("preview_", ".pdf", context.cacheDir)
        try {
            tmp.writeBytes(pdfBytes)
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@withContext null
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val renderW = if (headerZoom) maxOf(targetWidthPx, 1785) else targetWidthPx
                        val renderH = (renderW * aspect).toInt().coerceAtLeast(1)
                        val full = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                        full.eraseColor(Color.WHITE)
                        page.render(full, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        if (headerZoom && safeIdx == 0) {
                            val cropTop = (renderH * 0.01f).toInt()
                            val cropHeight = (renderH * 0.165f).toInt().coerceIn(1, renderH - cropTop)
                            val cropped = Bitmap.createBitmap(full, 0, cropTop, renderW, cropHeight)
                            full.recycle()
                            cropped
                        } else {
                            full
                        }
                    }
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            tmp.delete()
        }
    }

    /**
     * Auto-detects the exact "Center Name:" and "Address:" baseline Y positions in
     * Qt/wkhtmltopdf PDFs (the exact format of the user's attached EONbt prescription).
     */
    private fun detectEonbtCenterLayout(
        rawBytes: ByteArray,
        latin: String,
        objects: Map<Int, ObjEntry>,
        contentRefs: List<String>,
        page1Dict: String,
        defaults: PdfPatchConfig
    ): DetectedLayout {
        val fallback = DetectedLayout(
            xLeft = defaults.xLeft,
            centerBaselineY = defaults.centerBaselineY,
            addressBaselineY = defaults.addressBaselineY,
            fontSize = defaults.fontSize,
            maskTop = defaults.maskTop,
            maskBottom = defaults.maskBottom,
            found = false
        )

        return runCatching {
            val firstContentNum = contentRefs.first().split(Regex("""\s+"""))[0].toInt()
            val streamBytes = readObjectStream(rawBytes, latin, objects, firstContentNum) ?: return fallback
            val streamText = String(streamBytes, StandardCharsets.ISO_8859_1)

            // Match Qt top-down coordinate system: 1 0 0 -1 0 <pageHeight> cm
            if (!streamText.contains("1 0 0 -1")) return fallback

            // Parse ToUnicode CMaps of page fonts to decode "Center" / "Address"
            val resourcesDict = resolveResourcesDict(latin, objects, page1Dict) ?: return fallback
            val fontMap = extractFontObjectMap(resourcesDict)
            val cmaps = HashMap<String, Map<Int, Char>>()
            for ((fName, fObjNum) in fontMap) {
                val fDict = getObjectDict(latin, objects, fObjNum) ?: continue
                val toUniNum = Regex("""/ToUnicode\s+(\d+)\s+\d+\s+R""").find(fDict)?.groupValues?.get(1)?.toIntOrNull()
                    ?: continue
                val cmapBytes = readObjectStream(rawBytes, latin, objects, toUniNum) ?: continue
                cmaps[fName] = parseToUnicodeCMap(String(cmapBytes, StandardCharsets.ISO_8859_1))
            }

            // Scan BT..ET blocks for Center Name & Address lines
            var centerY: Float? = null
            var addressY: Float? = null
            var foundX: Float? = null
            var foundFontSize: Float? = null

            val btRegex = Regex("""BT(.*?)ET""", RegexOption.DOT_MATCHES_ALL)
            val tfRegex = Regex("""/(F\w+)\s+([\d.]+)\s+Tf""")
            val tdRegex = Regex("""([\d.\-]+)\s+([\d.\-]+)\s+Td""")
            val tjRegex = Regex("""<([0-9A-Fa-f]{4})>\s*Tj""")

            for (m in btRegex.findAll(streamText)) {
                val block = m.groupValues[1]
                val tf = tfRegex.find(block) ?: continue
                val fontKey = tf.groupValues[1]
                val fontSize = tf.groupValues[2].toFloatOrNull() ?: continue
                val cmap = cmaps[fontKey] ?: continue
                val firstTd = tdRegex.find(block) ?: continue
                val x = firstTd.groupValues[1].toFloatOrNull() ?: continue
                val yNeg = firstTd.groupValues[2].toFloatOrNull() ?: continue
                val yTop = -yNeg

                val decoded = buildString {
                    for (hm in tjRegex.findAll(block)) {
                        val code = hm.groupValues[1].toInt(16)
                        append(cmap[code] ?: '?')
                    }
                }.lowercase(Locale.US)

                if (centerY == null && x < 100f && decoded.contains("center") && decoded.contains("name")) {
                    centerY = yTop
                    foundX = x
                    foundFontSize = fontSize
                } else if (addressY == null && x < 100f && decoded.contains("address")) {
                    addressY = yTop
                }
            }

            if (centerY != null && addressY != null && foundX != null && foundFontSize != null) {
                DetectedLayout(
                    xLeft = foundX,
                    centerBaselineY = centerY,
                    addressBaselineY = addressY,
                    fontSize = foundFontSize,
                    maskTop = centerY - foundFontSize - 1.5f,
                    maskBottom = addressY + 7.0f,
                    found = true
                )
            } else {
                fallback
            }
        }.getOrDefault(fallback)
    }

    private fun parseToUnicodeCMap(cmap: String): Map<Int, Char> {
        val map = HashMap<Int, Char>()
        // Support array form: <0001> <0023> [<0043> <0065> ...]
        val arrayRange = Regex("""<([0-9A-Fa-f]{4})>\s*<([0-9A-Fa-f]{4})>\s*\[([^\]]+)]""")
        for (m in arrayRange.findAll(cmap)) {
            val start = m.groupValues[1].toInt(16)
            val hexItems = Regex("""<([0-9A-Fa-f]+)>""").findAll(m.groupValues[3]).toList()
            hexItems.forEachIndexed { idx, item ->
                val hex = item.groupValues[1]
                if (hex.length >= 4) {
                    val codePoint = hex.substring(0, 4).toIntOrNull(16) ?: return@forEachIndexed
                    map[start + idx] = codePoint.toChar()
                }
            }
        }
        // Support simple bfchar form: <0001> <0043>
        val bfchar = Regex("""beginbfchar(.*?)endbfchar""", RegexOption.DOT_MATCHES_ALL)
        for (sec in bfchar.findAll(cmap)) {
            for (m in Regex("""<([0-9A-Fa-f]{4})>\s*<([0-9A-Fa-f]{4})>""").findAll(sec.groupValues[1])) {
                map[m.groupValues[1].toInt(16)] = m.groupValues[2].toInt(16).toChar()
            }
        }
        return map
    }

    private fun parseObjectOffsets(latin: String): Map<Int, ObjEntry> {
        val map = HashMap<Int, ObjEntry>()
        val objRegex = Regex("""(?m)(?:^|[\r\n])(\d+)\s+0\s+obj\b""")
        for (m in objRegex.findAll(latin)) {
            val num = m.groupValues[1].toIntOrNull() ?: continue
            // Keep the latest definition in case of previous incremental updates
            map[num] = ObjEntry(m.range.first)
        }
        return map
    }

    private fun getObjectBody(latin: String, objects: Map<Int, ObjEntry>, objNum: Int): String? {
        val entry = objects[objNum] ?: return null
        val start = entry.offset
        val endIdx = latin.indexOf("endobj", start)
        if (endIdx < 0) return null
        val headerMatch = Regex("""$objNum\s+0\s+obj""").find(latin, start) ?: return null
        return latin.substring(headerMatch.range.last + 1, endIdx)
    }

    private fun getObjectDict(latin: String, objects: Map<Int, ObjEntry>, objNum: Int): String? {
        val body = getObjectBody(latin, objects, objNum) ?: return null
        return extractDictAfter(body, 0)
    }

    private fun readObjectStream(
        rawBytes: ByteArray,
        latin: String,
        objects: Map<Int, ObjEntry>,
        objNum: Int
    ): ByteArray? {
        val entry = objects[objNum] ?: return null
        val start = entry.offset
        val endObj = latin.indexOf("endobj", start)
        if (endObj < 0) return null
        val header = latin.substring(start, endObj)
        val streamKeywordIdx = header.indexOf("stream")
        if (streamKeywordIdx < 0) return null
        val dictPart = header.substring(0, streamKeywordIdx)
        var dataStart = start + streamKeywordIdx + "stream".length
        if (dataStart + 1 < rawBytes.size && rawBytes[dataStart] == '\r'.code.toByte() && rawBytes[dataStart + 1] == '\n'.code.toByte()) {
            dataStart += 2
        } else if (dataStart < rawBytes.size && (rawBytes[dataStart] == '\n'.code.toByte() || rawBytes[dataStart] == '\r'.code.toByte())) {
            dataStart += 1
        }
        val endStreamIdx = latin.indexOf("endstream", dataStart)
        if (endStreamIdx < 0 || endStreamIdx > endObj) return null
        var dataEnd = endStreamIdx
        while (dataEnd > dataStart && (rawBytes[dataEnd - 1] == '\n'.code.toByte() || rawBytes[dataEnd - 1] == '\r'.code.toByte())) {
            dataEnd--
        }
        val rawSlice = rawBytes.copyOfRange(dataStart, dataEnd)
        return if (dictPart.contains("/FlateDecode")) {
            runCatching {
                InflaterInputStream(rawSlice.inputStream()).use { it.readBytes() }
            }.getOrNull()
        } else {
            rawSlice
        }
    }

    private fun findFirstPageObject(latin: String, objects: Map<Int, ObjEntry>, nodeNum: Int, depth: Int = 0): Int? {
        if (depth > 8) return null
        val dict = getObjectDict(latin, objects, nodeNum) ?: return null
        if (Regex("""/Type\s*/Page\b""").containsMatchIn(dict)) return nodeNum
        val kidsMatch = Regex("""/Kids\s*\[([^\]]+)]""").find(dict) ?: return null
        val firstKid = Regex("""(\d+)\s+\d+\s+R""").find(kidsMatch.groupValues[1])?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        return findFirstPageObject(latin, objects, firstKid, depth + 1)
    }

    private fun findMediaBox(latin: String, objects: Map<Int, ObjEntry>, nodeNum: Int, depth: Int = 0): FloatArray? {
        if (depth > 8) return null
        val dict = getObjectDict(latin, objects, nodeNum) ?: return null
        val mb = Regex("""/MediaBox\s*\[\s*([\d.\-]+)\s+([\d.\-]+)\s+([\d.\-]+)\s+([\d.\-]+)\s*]""").find(dict)
        if (mb != null) {
            return floatArrayOf(
                mb.groupValues[1].toFloat(),
                mb.groupValues[2].toFloat(),
                mb.groupValues[3].toFloat(),
                mb.groupValues[4].toFloat()
            )
        }
        val parentNum = Regex("""/Parent\s+(\d+)\s+\d+\s+R""").find(dict)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        return findMediaBox(latin, objects, parentNum, depth + 1)
    }

    private fun extractContentsRefs(pageDict: String): List<String> {
        val singleRef = Regex("""/Contents\s+(\d+\s+\d+\s+R)""").find(pageDict)
        if (singleRef != null) return listOf(singleRef.groupValues[1])
        val arrayRef = Regex("""/Contents\s*\[([^\]]+)]""").find(pageDict) ?: return emptyList()
        return Regex("""(\d+\s+\d+\s+R)""").findAll(arrayRef.groupValues[1]).map { it.groupValues[1] }.toList()
    }

    private fun resolveResourcesDict(latin: String, objects: Map<Int, ObjEntry>, pageDict: String): String? {
        val refMatch = Regex("""/Resources\s+(\d+)\s+\d+\s+R""").find(pageDict)
        if (refMatch != null) {
            val resNum = refMatch.groupValues[1].toIntOrNull() ?: return null
            return getObjectDict(latin, objects, resNum)
        }
        val resIdx = pageDict.indexOf("/Resources")
        if (resIdx < 0) return null
        return extractDictAfter(pageDict, resIdx + "/Resources".length)
    }

    private fun extractFontObjectMap(resourcesDict: String): Map<String, Int> {
        val fontKeyIdx = resourcesDict.indexOf("/Font")
        if (fontKeyIdx < 0) return emptyMap()
        val fontDict = extractDictAfter(resourcesDict, fontKeyIdx + "/Font".length) ?: return emptyMap()
        val out = LinkedHashMap<String, Int>()
        for (m in Regex("""/(\w+)\s+(\d+)\s+\d+\s+R""").findAll(fontDict)) {
            out[m.groupValues[1]] = m.groupValues[2].toInt()
        }
        return out
    }

    private fun injectFontIntoResources(resourcesDict: String, fontName: String, fontObjNum: Int): String {
        val fontKeyIdx = resourcesDict.indexOf("/Font")
        if (fontKeyIdx >= 0) {
            val dictStart = resourcesDict.indexOf("<<", fontKeyIdx)
            if (dictStart >= 0) {
                val afterStart = dictStart + 2
                // Remove existing entry with same name if present
                val cleaned = resourcesDict.replace(Regex("""/$fontName\s+\d+\s+\d+\s+R"""), "")
                val newStart = cleaned.indexOf("<<", fontKeyIdx) + 2
                return cleaned.substring(0, newStart) +
                    " /$fontName $fontObjNum 0 R" +
                    cleaned.substring(newStart)
            }
        }
        val lastClose = resourcesDict.lastIndexOf(">>")
        return if (lastClose >= 0) {
            resourcesDict.substring(0, lastClose) +
                " /Font << /$fontName $fontObjNum 0 R >> " +
                resourcesDict.substring(lastClose)
        } else {
            "<< /Font << /$fontName $fontObjNum 0 R >> >>"
        }
    }

    private fun rewritePageDict(pageDict: String, newContentsValue: String, newResourcesRef: String): String {
        var result = pageDict
        result = if (Regex("""/Contents\s*\[[^\]]*]""").containsMatchIn(result)) {
            result.replaceFirst(Regex("""/Contents\s*\[[^\]]*]"""), "/Contents $newContentsValue")
        } else {
            result.replaceFirst(Regex("""/Contents\s+\d+\s+\d+\s+R"""), "/Contents $newContentsValue")
        }

        val resRefPattern = Regex("""/Resources\s+\d+\s+\d+\s+R""")
        if (resRefPattern.containsMatchIn(result)) {
            result = result.replaceFirst(resRefPattern, "/Resources $newResourcesRef")
        } else {
            val resIdx = result.indexOf("/Resources")
            if (resIdx >= 0) {
                val inlineDict = extractDictAfter(result, resIdx + "/Resources".length)
                if (inlineDict != null) {
                    val startOfInline = result.indexOf(inlineDict, resIdx)
                    result = result.substring(0, resIdx) +
                        "/Resources $newResourcesRef" +
                        result.substring(startOfInline + inlineDict.length)
                }
            } else {
                val close = result.lastIndexOf(">>")
                result = result.substring(0, close) + " /Resources $newResourcesRef >>"
            }
        }
        return result
    }

    private fun extractDictAfter(text: String, fromIndex: Int): String? {
        val start = text.indexOf("<<", fromIndex)
        if (start < 0) return null
        var depth = 0
        var i = start
        while (i < text.length - 1) {
            val two = text.substring(i, i + 2)
            if (two == "<<") {
                depth++
                i += 2
                continue
            } else if (two == ">>") {
                depth--
                i += 2
                if (depth == 0) {
                    return text.substring(start, i)
                }
                continue
            }
            i++
        }
        return null
    }

    private fun formatXrefEntry(offset: Int): String =
        String.format(Locale.US, "%010d 00000 n \n", offset)

    private fun escapePdfText(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (ch in input) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '(' -> sb.append("\\(")
                ')' -> sb.append("\\)")
                '\n', '\r', '\t' -> sb.append(' ')
                else -> {
                    if (ch.code in 32..126 || ch.code in 160..255) {
                        sb.append(ch)
                    } else {
                        sb.append(' ')
                    }
                }
            }
        }
        return sb.toString()
    }
}
