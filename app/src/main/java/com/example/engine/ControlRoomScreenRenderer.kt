package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.AppLanguage
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.ControlRoomMonitorMount
import com.example.world.ControlRoomScreenKind
import com.example.world.ScreenDocument
import com.example.world.ScreenStatusTone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phase 07 Dynamic 3D Control Room Information Screen Renderer.
 *
 * Renders all 6 distinct Control Room screens onto crisp, high-contrast Android Bitmaps
 * using bundled Rajdhani/JetBrainsMono (English LTR) and Cairo (Arabic RTL, zero letter-spacing
 * for properly connected cursive glyphs) and uploads them directly onto the ACTUAL physical 3D
 * wall and console monitor meshes inside the Control Rooms.
 *
 * Performance optimized for Android:
 *  - Only 6 shared GL_TEXTURE_2D objects (reused across all wall & desk monitors)
 *  - Dirty-revision tracking: only redraws & calls GLUtils.texSubImage2D when content changes
 *  - All monitors showing the same screen kind are batched into 1 single GPU draw call (6 draw calls total)
 */
class ControlRoomScreenRenderer {

    private val texWidth = 640
    private val texHeight = 384

    private val textureIds = IntArray(ControlRoomScreenKind.entries.size)
    private val lastRevisions = arrayOfNulls<String>(ControlRoomScreenKind.entries.size)
    private val screenMeshes = HashMap<ControlRoomScreenKind, GpuMesh>()

    private var scratchBitmap: Bitmap? = null
    private var scratchCanvas: Canvas? = null
    private var fontEnBold: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private var fontEnMono: Typeface = Typeface.MONOSPACE
    private var fontAr: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private var initialized = false
    private var roomCenters = ArrayList<Pair<Float, Float>>()

    fun init(context: Context?, mounts: List<ControlRoomMonitorMount>) {
        release()
        fontEnBold = loadFont(context, R.font.rajdhani) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fontEnMono = loadFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
        fontAr = loadFont(context, R.font.cairo) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

        scratchBitmap = Bitmap.createBitmap(texWidth, texHeight, Bitmap.Config.ARGB_8888)
        scratchCanvas = Canvas(scratchBitmap!!)

        GLES30.glGenTextures(textureIds.size, textureIds, 0)
        val initialDocs = ControlRoomDynamicFeed.buildAllScreens(ControlRoomLiveState(), AppLanguage.ENGLISH)
        for (kind in ControlRoomScreenKind.entries) {
            val texId = textureIds[kind.ordinal]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            val doc = initialDocs[kind]!!
            drawDocumentToCanvas(doc)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, scratchBitmap, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            lastRevisions[kind.ordinal] = doc.revisionKey
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        // Batch all 3D monitor surface quads grouped by ControlRoomScreenKind (max 6 draw calls total)
        val byKind = mounts.groupBy { it.screenKind }
        for ((kind, list) in byKind) {
            val mb = MeshBuilder("ctrl_screen_${kind.name}")
            for (m in list) {
                addMonitorQuad(mb, m)
            }
            mb.buildAndUpload().meshes.firstOrNull()?.let { screenMeshes[kind] = it }
        }

        // Compute room centers for fast outdoor distance culling
        roomCenters.clear()
        val byRoom = mounts.groupBy { it.roomId }
        for ((_, list) in byRoom) {
            if (list.isNotEmpty()) {
                val avgX = list.sumOf { it.cx.toDouble() }.toFloat() / list.size
                val avgZ = list.sumOf { it.cz.toDouble() }.toFloat() / list.size
                roomCenters.add(avgX to avgZ)
            }
        }
        initialized = true
    }

    /**
     * Checks whether any of the 6 screen documents changed and updates ONLY dirty textures via texSubImage2D.
     */
    fun updateIfDirty(state: ControlRoomLiveState, language: AppLanguage) {
        if (!initialized) return
        val bmp = scratchBitmap ?: return
        for (kind in ControlRoomScreenKind.entries) {
            val doc = ControlRoomDynamicFeed.buildScreen(kind, state, language)
            if (lastRevisions[kind.ordinal] != doc.revisionKey) {
                drawDocumentToCanvas(doc)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureIds[kind.ordinal])
                GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, bmp)
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
                lastRevisions[kind.ordinal] = doc.revisionKey
            }
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    fun isNearAnyControlRoom(camX: Float, camZ: Float, maxDist: Float = 46f): Boolean {
        val maxSq = maxDist * maxDist
        for ((rx, rz) in roomCenters) {
            val dx = camX - rx
            val dz = camZ - rz
            if (dx * dx + dz * dz <= maxSq) return true
        }
        return false
    }

    fun getScreenBatches(): Map<ControlRoomScreenKind, Pair<Int, GpuMesh>> {
        if (!initialized) return emptyMap()
        val map = LinkedHashMap<ControlRoomScreenKind, Pair<Int, GpuMesh>>(screenMeshes.size)
        for ((kind, mesh) in screenMeshes) {
            map[kind] = textureIds[kind.ordinal] to mesh
        }
        return map
    }

    fun release() {
        if (initialized) {
            GLES30.glDeleteTextures(textureIds.size, textureIds, 0)
            textureIds.fill(0)
            screenMeshes.values.forEach { it.release() }
            screenMeshes.clear()
            lastRevisions.fill(null)
            scratchBitmap?.recycle()
            scratchBitmap = null
            scratchCanvas = null
            initialized = false
        }
    }

    private fun loadFont(context: Context?, resId: Int): Typeface? {
        if (context == null) return null
        return try {
            ResourcesCompat.getFont(context, resId)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Emits a single UV-mapped [0..1] 3D monitor quad facing along local +Z rotated by yawDeg.
     * Verified CCW winding so front face points into the room, right-side-up and unmirrored!
     */
    private fun addMonitorQuad(mb: MeshBuilder, m: ControlRoomMonitorMount) {
        val hw = m.width * 0.5f
        val y0 = m.bottomY
        val y1 = m.bottomY + m.height
        val rad = m.yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        // Slight +0.008m forward offset along facing normal prevents any z-fighting with dark backing frame
        val fOff = 0.008f
        val baseX = m.cx + sinA * fOff
        val baseZ = m.cz + cosA * fOff

        fun px(lx: Float) = baseX + lx * cosA
        fun pz(lx: Float) = baseZ - lx * sinA

        mb.addQuadPoints(
            p0 = Vec3(px(-hw), y0, pz(-hw)),
            p1 = Vec3(px(hw), y0, pz(hw)),
            p2 = Vec3(px(hw), y1, pz(hw)),
            p3 = Vec3(px(-hw), y1, pz(-hw)),
            mat = MaterialType.EMISSIVE_LIGHT,
            r = 1f, g = 1f, b = 1f,
            uScale = 1f, vScale = 1f,
            lod = LodTier.BASE
        )
    }

    /**
     * Draws a complete, crisp, high-legibility military operations screen onto the 640x384 Canvas.
     * Supports both English (LTR) and Arabic (RTL with connected Cairo script & mirrored layout).
     */
    private fun drawDocumentToCanvas(doc: ScreenDocument) {
        val canvas = scratchCanvas ?: return
        val w = texWidth.toFloat()
        val h = texHeight.toFloat()
        val isRtl = doc.isRtl

        val accentColor = Color.rgb(
            (doc.accentRgb shr 16) and 0xFF,
            (doc.accentRgb shr 8) and 0xFF,
            doc.accentRgb and 0xFF
        )

        // 1. Clean Dark Tactical Display Backing + Outer Bezel Border
        canvas.drawColor(Color.rgb(9, 15, 16))
        val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(14, 22, 24) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = accentColor
            alpha = 185
        }
        canvas.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 8f, 8f, panelFill)
        canvas.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 8f, 8f, borderPaint)

        // 2. Top Header Bar (Screen Title + Status Badge + Live Clock Timestamp)
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 30, 32) }
        canvas.drawRect(8f, 8f, w - 8f, 62f, headerBg)
        val accentStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        if (isRtl) {
            canvas.drawRect(w - 15f, 8f, w - 8f, 62f, accentStrip)
        } else {
            canvas.drawRect(8f, 8f, 15f, 62f, accentStrip)
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnBold
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = if (isRtl) 24f else 26f
            color = Color.rgb(240, 248, 244)
        }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = if (isRtl) 15f else 16f
            color = Color.rgb(12, 18, 16)
        }
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            letterSpacing = 0f
            textSize = if (isRtl) 16f else 17f
            color = accentColor
        }

        if (isRtl) {
            drawAlignedText(canvas, doc.headerTitle, titlePaint, 230f, 16f, w - 255f, Layout.Alignment.ALIGN_OPPOSITE)
            // Status badge pill on left
            val badgeRect = RectF(18f, 18f, 118f, 50f)
            canvas.drawRoundRect(badgeRect, 6f, 6f, accentStrip)
            drawAlignedText(canvas, doc.headerBadge, badgePaint, 20f, 22f, 96f, Layout.Alignment.ALIGN_CENTER)
            drawAlignedText(canvas, doc.timestamp, timePaint, 126f, 22f, 110f, Layout.Alignment.ALIGN_NORMAL)
        } else {
            drawAlignedText(canvas, doc.headerTitle, titlePaint, 24f, 18f, w - 255f, Layout.Alignment.ALIGN_NORMAL)
            drawAlignedText(canvas, doc.timestamp, timePaint, w - 240f, 23f, 120f, Layout.Alignment.ALIGN_OPPOSITE)
            val badgeRect = RectF(w - 114f, 18f, w - 18f, 50f)
            canvas.drawRoundRect(badgeRect, 6f, 6f, accentStrip)
            drawAlignedText(canvas, doc.headerBadge, badgePaint, w - 112f, 24f, 92f, Layout.Alignment.ALIGN_CENTER)
        }

        // Divider line under header
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(44, 68, 70)
            strokeWidth = 2f
        }
        canvas.drawLine(8f, 62f, w - 8f, 62f, divPaint)

        // 3. KPI Summary Strip (4 concise high-contrast cards)
        val kpiCount = doc.kpiPairs.size.coerceIn(1, 4)
        val kpiMargin = 14f
        val kpiGap = 8f
        val kpiW = (w - kpiMargin * 2f - kpiGap * (kpiCount - 1)) / kpiCount
        val kpiTop = 70f
        val kpiBottom = 122f

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(19, 31, 33) }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.rgb(50, 78, 82)
        }
        val kpiLblPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            letterSpacing = 0f
            textSize = if (isRtl) 12.5f else 12.5f
            color = Color.rgb(154, 182, 178)
        }
        val kpiValPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnBold
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = if (isRtl) 18f else 21f
            color = Color.rgb(236, 246, 238)
        }

        for (i in 0 until kpiCount) {
            val visualIdx = if (isRtl) (kpiCount - 1 - i) else i
            val (label, value) = doc.kpiPairs[i]
            val x0 = kpiMargin + visualIdx * (kpiW + kpiGap)
            val rect = RectF(x0, kpiTop, x0 + kpiW, kpiBottom)
            canvas.drawRoundRect(rect, 6f, 6f, cardBg)
            canvas.drawRoundRect(rect, 6f, 6f, cardStroke)
            val align = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            drawAlignedText(canvas, label, kpiLblPaint, x0 + 8f, kpiTop + 5f, kpiW - 16f, align)
            drawAlignedText(canvas, value, kpiValPaint, x0 + 8f, kpiTop + 23f, kpiW - 16f, align)
        }

        // 4. Structured Data Table Header & Rows (with live circular fictional Radar Scope for RADAR_TRACKING!)
        val isRadarScreen = (doc.kind == ControlRoomScreenKind.RADAR_TRACKING)
        if (isRadarScreen) {
            drawRadarScopeWidget(canvas, doc, accentColor, isRtl)
        }
        val tableLeft = if (isRadarScreen && !isRtl) 218f else 14f
        val tableRight = if (isRadarScreen && isRtl) (w - 218f) else (w - 14f)
        val tableW = tableRight - tableLeft
        val colCount = doc.columnHeaders.size.coerceAtLeast(1)
        val colWeights = computeColumnWeights(doc.kind, colCount)

        val colHeadBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 40, 44) }
        canvas.drawRect(tableLeft, 130f, tableRight, 156f, colHeadBg)

        val colHeadPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = if (isRtl) 13.5f else 13.5f
            color = accentColor
        }

        val colBounds = computeColumnBounds(tableLeft, tableW, colWeights, isRtl)
        for (c in 0 until colCount) {
            val (cx0, cw) = colBounds[c]
            val align = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            drawAlignedText(canvas, doc.columnHeaders[c], colHeadPaint, cx0 + 6f, 134f, cw - 12f, align)
        }

        val rowTopStart = 160f
        val maxRows = doc.rows.size.coerceAtMost(6)
        val availH = 336f - rowTopStart
        val rowH = (availH / maxRows.coerceAtLeast(1)).coerceIn(26f, 35f)

        val rowBgEven = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 25, 27) }
        val rowBgOdd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 32, 35) }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnBold
            letterSpacing = 0f
            textSize = if (isRtl) 14.5f else 15.5f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        for (r in 0 until maxRows) {
            val row = doc.rows[r]
            val ry0 = rowTopStart + r * rowH
            val ry1 = ry0 + rowH - 3f
            canvas.drawRoundRect(RectF(tableLeft, ry0, tableRight, ry1), 4f, 4f, if (r % 2 == 0) rowBgEven else rowBgOdd)

            val toneColor = when (row.tone) {
                ScreenStatusTone.OK -> Color.rgb(92, 224, 134)
                ScreenStatusTone.WARN -> Color.rgb(245, 174, 58)
                ScreenStatusTone.ACTIVE -> Color.rgb(66, 224, 214)
                ScreenStatusTone.INFO -> Color.rgb(174, 206, 232)
            }
            // Small status indicator bar at row edge
            dotPaint.color = toneColor
            if (isRtl) {
                canvas.drawRect(tableRight - 5f, ry0 + 3f, tableRight - 1f, ry1 - 3f, dotPaint)
            } else {
                canvas.drawRect(tableLeft + 1f, ry0 + 3f, tableLeft + 5f, ry1 - 3f, dotPaint)
            }

            val cells = row.cells
            for (c in 0 until colCount.coerceAtMost(cells.size)) {
                val (cx0, cw) = colBounds[c]
                val isStatusCol = (c == colCount - 1)
                cellPaint.color = when {
                    isStatusCol -> toneColor
                    c == 0 -> Color.rgb(236, 244, 238)
                    else -> Color.rgb(198, 214, 208)
                }
                cellPaint.isFakeBoldText = (c == 0 || isStatusCol)
                val align = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                val textY = ry0 + ((ry1 - ry0) - cellPaint.textSize) * 0.34f
                drawAlignedText(canvas, cells[c], cellPaint, cx0 + 8f, textY, cw - 14f, align)
            }
        }

        // 5. Bottom Live Auto-Updating Status Footer Bar
        val footerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 28, 30) }
        canvas.drawRect(8f, 342f, w - 8f, h - 8f, footerBg)
        canvas.drawLine(8f, 342f, w - 8f, 342f, divPaint)

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            letterSpacing = 0f
            textSize = if (isRtl) 13.5f else 13.5f
            color = Color.rgb(186, 222, 204)
        }
        val footerAlign = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        drawAlignedText(canvas, doc.footerTicker, footerPaint, 16f, 349f, w - 32f, footerAlign)
    }

    /**
     * Renders a crisp fictional circular radar scope with range rings, crosshairs,
     * sweeping beam wedge, and simulated base perimeter/airfield/convoy blips.
     */
    private fun drawRadarScopeWidget(canvas: Canvas, doc: ScreenDocument, accentColor: Int, isRtl: Boolean) {
        val cx = if (isRtl) (texWidth - 112f) else 112f
        val cy = 234f
        val radius = 88f

        val scopeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(7, 22, 16) }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = accentColor
            alpha = 135
        }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.2f
            color = accentColor
            alpha = 85
        }
        canvas.drawCircle(cx, cy, radius, scopeBg)
        canvas.drawCircle(cx, cy, radius, ringPaint)
        canvas.drawCircle(cx, cy, radius * 0.66f, ringPaint)
        canvas.drawCircle(cx, cy, radius * 0.33f, ringPaint)
        canvas.drawLine(cx - radius, cy, cx + radius, cy, gridPaint)
        canvas.drawLine(cx, cy - radius, cx, cy + radius, gridPaint)

        // Extract deterministic sweep azimuth from KPI or revision key
        val sweepDeg = doc.kpiPairs.getOrNull(1)?.second?.filter { it.isDigit() }?.toFloatOrNull() ?: 45f
        val sweepRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val wedgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentColor
            alpha = 68
        }
        canvas.drawArc(sweepRect, sweepDeg - 90f - 34f, 34f, true, wedgePaint)

        val beamRad = Math.toRadians((sweepDeg - 90f).toDouble())
        val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.6f
            color = Color.rgb(168, 255, 206)
        }
        canvas.drawLine(
            cx,
            cy,
            cx + cos(beamRad).toFloat() * radius,
            cy + sin(beamRad).toFloat() * radius,
            beamPaint
        )

        // Fictional base perimeter, mosque, airfield & logistics convoy tracking blips
        val blipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(110, 255, 168) }
        val blips = arrayOf(
            -0.42f to 0.08f,   // West Annex & Mosque
            0.52f to -0.14f,   // East Airfield
            0.44f to 0.36f,    // Dedicated Logistics Complex
            0.00f to 0.42f,    // Main Gate
            -0.22f to 0.68f,   // South Convoy
            0.28f to -0.58f    // North Ridge Outpost
        )
        for ((bx, bz) in blips) {
            canvas.drawCircle(cx + bx * radius, cy + bz * radius, 4.2f, blipPaint)
        }
        // Central HQ reference marker
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 226, 98) }
        canvas.drawCircle(cx, cy, 4.8f, centerPaint)
    }

    private fun computeColumnWeights(kind: ControlRoomScreenKind, colCount: Int): FloatArray {
        return when (kind) {
            ControlRoomScreenKind.OVERVIEW -> floatArrayOf(0.28f, 0.50f, 0.22f)
            ControlRoomScreenKind.PERSONNEL -> floatArrayOf(0.26f, 0.25f, 0.26f, 0.23f)
            ControlRoomScreenKind.EQUIPMENT -> floatArrayOf(0.35f, 0.13f, 0.16f, 0.20f, 0.16f)
            ControlRoomScreenKind.MAINTENANCE -> floatArrayOf(0.36f, 0.20f, 0.22f, 0.22f)
            ControlRoomScreenKind.BASE_ACTIVITY -> floatArrayOf(0.36f, 0.28f, 0.36f)
            ControlRoomScreenKind.COMMUNICATIONS -> floatArrayOf(0.14f, 0.23f, 0.63f)
            ControlRoomScreenKind.RADAR_TRACKING -> floatArrayOf(0.30f, 0.46f, 0.24f)
        }.let { weights ->
            if (weights.size == colCount) weights else FloatArray(colCount) { 1f / colCount }
        }
    }

    private fun computeColumnBounds(
        left: Float,
        totalW: Float,
        weights: FloatArray,
        isRtl: Boolean
    ): List<Pair<Float, Float>> {
        val result = ArrayList<Pair<Float, Float>>(weights.size)
        if (!isRtl) {
            var curX = left
            for (wt in weights) {
                val cw = totalW * wt
                result.add(curX to cw)
                curX += cw
            }
        } else {
            var curRight = left + totalW
            for (wt in weights) {
                val cw = totalW * wt
                val x0 = curRight - cw
                result.add(x0 to cw)
                curRight = x0
            }
        }
        return result
    }

    /**
     * Renders single-line clipped text with native Android Arabic BiDi shaping via StaticLayout.
     */
    private fun drawAlignedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Float,
        alignment: Layout.Alignment
    ) {
        val safeW = width.toInt().coerceAtLeast(16)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(alignment)
            .setMaxLines(1)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
