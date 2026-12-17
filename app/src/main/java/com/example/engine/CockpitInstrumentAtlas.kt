package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phase 07 Physical 3D Vehicle Cockpit Instrument Face Textures & UV-Mapped Quad Geometry.
 *
 * Generates crisp, authentic dark military instrument dial textures rendered directly onto
 * physical 3D gauge faces recessed inside every drivable vehicle's dashboard (zero floating UI):
 *  - Speedometer (0–120 km/h with major/minor ticks & readable numerals)
 *  - RPM Tachometer (0–6 x1000 RPM with crimson 5–6 redline zone)
 *  - Fuel Level (E – 1/2 – F with low-fuel reserve arc)
 *  - Engine Temperature (C – 90° – H with overheat zone)
 *  - Battery Voltage (10V – 12V – 14V – 16V with optimal charge band)
 *  - Center Warning & Gear Cluster Faceplate (Turn icons, Headlight, Brake, Warning, R / N / D)
 *  - Center Console Ruggedized Military Radio & Switch Legend Panel
 */
class CockpitInstrumentAtlas {

    enum class DialTexture {
        SPEEDO,
        RPM,
        FUEL,
        TEMP,
        BATTERY,
        CENTER_BEZEL,
        RADIO_PANEL
    }

    private val textureIds = IntArray(DialTexture.entries.size)
    private var unitQuadMesh: GpuMesh? = null
    private var initialized = false

    fun init(context: Context?) {
        release()
        val fontBold = loadFont(context, R.font.rajdhani) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val fontMono = loadFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        GLES30.glGenTextures(textureIds.size, textureIds, 0)
        uploadBitmap(DialTexture.SPEEDO, renderSpeedometerDial(fontBold, fontMono))
        uploadBitmap(DialTexture.RPM, renderRpmDial(fontBold, fontMono))
        uploadBitmap(DialTexture.FUEL, renderFuelDial(fontBold, fontMono))
        uploadBitmap(DialTexture.TEMP, renderTempDial(fontBold, fontMono))
        uploadBitmap(DialTexture.BATTERY, renderBatteryDial(fontBold, fontMono))
        uploadBitmap(DialTexture.CENTER_BEZEL, renderCenterBezelFaceplate(fontBold, fontMono))
        uploadBitmap(DialTexture.RADIO_PANEL, renderMilitaryRadioPanel(fontBold, fontMono))

        unitQuadMesh = buildDriverFacingUnitQuad()
        initialized = true
    }

    fun getTextureId(dial: DialTexture): Int = textureIds[dial.ordinal]

    fun getQuadMesh(): GpuMesh? = unitQuadMesh

    fun isInitialized(): Boolean = initialized

    fun release() {
        if (initialized) {
            GLES30.glDeleteTextures(textureIds.size, textureIds, 0)
            textureIds.fill(0)
            unitQuadMesh?.release()
            unitQuadMesh = null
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
     * Unit 1m x 1m quad centered at (0,0,0) in XY plane with normal pointing strictly toward -Z
     * (back toward the driver's eye looking forward toward +Z).
     * Because looking toward +Z puts driver's LEFT on +X and RIGHT on -X:
     *   p0 = (+0.5, -0.5, 0) -> bottom-left UV (0, 1)
     *   p1 = (-0.5, -0.5, 0) -> bottom-right UV (1, 1)
     *   p2 = (-0.5, +0.5, 0) -> top-right UV (1, 0)
     *   p3 = (+0.5, +0.5, 0) -> top-left UV (0, 0)
     * Cross (p1-p0)x(p2-p0) = (-1,0,0)x(-1,1,0) = (0,0,-1) => CCW facing driver, unmirrored, upright!
     */
    private fun buildDriverFacingUnitQuad(): GpuMesh? {
        val mb = MeshBuilder("cockpit_dial_quad")
        mb.addQuadPoints(
            p0 = Vec3(0.5f, -0.5f, 0f),
            p1 = Vec3(-0.5f, -0.5f, 0f),
            p2 = Vec3(-0.5f, 0.5f, 0f),
            p3 = Vec3(0.5f, 0.5f, 0f),
            mat = MaterialType.METAL_PAINTED,
            r = 1f, g = 1f, b = 1f,
            uScale = 1f, vScale = 1f,
            lod = LodTier.BASE
        )
        return mb.buildAndUpload().meshes.firstOrNull()
    }

    private fun uploadBitmap(dial: DialTexture, bitmap: Bitmap) {
        val texId = textureIds[dial.ordinal]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        bitmap.recycle()
    }

    private fun drawDialBackdrop(canvas: Canvas, size: Int) {
        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.485f

        // Matte dark instrument housing corners
        canvas.drawColor(Color.rgb(18, 21, 20))

        // Metallic outer recessed bevel ring
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy - r * 0.15f, r * 1.15f,
                intArrayOf(Color.rgb(86, 94, 90), Color.rgb(42, 46, 44), Color.rgb(22, 24, 23)),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, bezelPaint)

        // Deep charcoal recessed dial face with soft inner radial shading
        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 0.90f,
                intArrayOf(Color.rgb(26, 31, 29), Color.rgb(15, 18, 17), Color.rgb(9, 11, 10)),
                floatArrayOf(0f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r * 0.90f, facePaint)

        // Subtle machined inner hairline ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.012f
            color = Color.rgb(66, 76, 72)
        }
        canvas.drawCircle(cx, cy, r * 0.89f, ringPaint)
    }

    /**
     * Maps normalized gauge value [0..1] to Canvas 2D angle (in radians):
     *   0.0 -> bottom-left (-130 deg from 12 o'clock = 140 deg in standard Canvas coords where +X=0, +Y=90)
     *   0.5 -> 12 o'clock (0 deg from top = 270 deg in Canvas coords)
     *   1.0 -> bottom-right (+130 deg from top = 400 deg = 40 deg in Canvas coords)
     * Matches 3D needle rotation sweepDeg = -130f + f * 260f identically!
     */
    private fun gaugeAngleRad(normFrac: Float): Double {
        val degFromTop = -130.0 + normFrac.coerceIn(0f, 1f) * 260.0
        return (degFromTop - 90.0) * (PI / 180.0)
    }

    private fun renderSpeedometerDial(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val size = 320
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawDialBackdrop(canvas, size)

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.44f

        // Subtle outer scale track arc
        val arcRect = RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = Color.rgb(74, 96, 86)
        }
        canvas.drawArc(arcRect, 140f, 260f, false, trackPaint)

        // High-speed amber/orange accent arc (95..120 km/h)
        val highPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.rgb(225, 126, 38)
        }
        canvas.drawArc(arcRect, 140f + 260f * (95f / 120f), 260f * (25f / 120f), false, highPaint)

        val majorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 4.2f
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(235, 242, 232)
        }
        val minorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.2f
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(154, 172, 160)
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 28f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(236, 244, 234)
        }

        // Ticks every 5 km/h (0..120), numerals every 20 km/h
        for (kmh in 0..120 step 5) {
            val frac = kmh / 120f
            val rad = gaugeAngleRad(frac)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val isMajor = kmh % 20 == 0
            val isMid = kmh % 10 == 0
            val rOut = r * 0.89f
            val rIn = when {
                isMajor -> r * 0.72f
                isMid -> r * 0.78f
                else -> r * 0.82f
            }
            val p = if (isMajor) majorTickPaint else minorTickPaint
            p.color = if (kmh >= 100) Color.rgb(245, 134, 46) else if (isMajor) Color.rgb(236, 244, 234) else Color.rgb(148, 168, 156)
            canvas.drawLine(cx + cosA * rIn, cy + sinA * rIn, cx + cosA * rOut, cy + sinA * rOut, p)

            if (isMajor) {
                val rNum = r * 0.56f
                val nx = cx + cosA * rNum
                val ny = cy + sinA * rNum + numPaint.textSize * 0.34f
                canvas.drawText(kmh.toString(), nx, ny, numPaint)
            }
        }

        // Unit legend & tactical odometer window at lower dial center
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 19f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(166, 206, 178)
        }
        canvas.drawText("KM/H", cx, cy + r * 0.38f, unitPaint)

        val odoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(8, 13, 11) }
        val odoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.rgb(74, 92, 84)
        }
        val odoRect = RectF(cx - 46f, cy + r * 0.46f, cx + 46f, cy + r * 0.68f)
        canvas.drawRoundRect(odoRect, 4f, 4f, odoBg)
        canvas.drawRoundRect(odoRect, 4f, 4f, odoBorder)
        val odoTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 15f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(188, 224, 192)
        }
        canvas.drawText("04286", cx, cy + r * 0.62f, odoTxt)

        return bmp
    }

    private fun renderRpmDial(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val size = 320
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawDialBackdrop(canvas, size)

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.44f
        val arcRect = RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f)

        val baseTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = Color.rgb(74, 96, 86)
        }
        canvas.drawArc(arcRect, 140f, 260f, false, baseTrack)

        // Authentic crimson RPM redline from 5.0 to 6.0 x1000 RPM
        val redArc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            color = Color.rgb(228, 48, 38)
        }
        canvas.drawArc(arcRect, 140f + 260f * (5f / 6f), 260f * (1f / 6f), false, redArc)

        val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 4.5f
            strokeCap = Paint.Cap.ROUND
        }
        val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.4f
            strokeCap = Paint.Cap.ROUND
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 32f
            textAlign = Paint.Align.CENTER
        }

        // Ticks every 0.25 x1000 RPM from 0 to 6
        for (step in 0..24) {
            val rpm = step * 0.25f
            val frac = rpm / 6f
            val rad = gaugeAngleRad(frac)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val isMajor = step % 4 == 0
            val isRed = rpm >= 5.0f
            val rOut = r * 0.89f
            val rIn = if (isMajor) r * 0.71f else r * 0.80f

            val p = if (isMajor) majorPaint else minorPaint
            p.color = if (isRed) Color.rgb(245, 62, 48) else if (isMajor) Color.rgb(236, 244, 234) else Color.rgb(154, 174, 162)
            canvas.drawLine(cx + cosA * rIn, cy + sinA * rIn, cx + cosA * rOut, cy + sinA * rOut, p)

            if (isMajor) {
                val rNum = r * 0.56f
                numPaint.color = if (isRed) Color.rgb(250, 74, 58) else Color.rgb(236, 244, 234)
                canvas.drawText((step / 4).toString(), cx + cosA * rNum, cy + sinA * rNum + numPaint.textSize * 0.34f, numPaint)
            }
        }

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 18f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(218, 190, 120)
        }
        canvas.drawText("RPM", cx, cy + r * 0.36f, unitPaint)
        unitPaint.textSize = 14f
        unitPaint.color = Color.rgb(156, 172, 164)
        canvas.drawText("x1000", cx, cy + r * 0.52f, unitPaint)

        return bmp
    }

    private fun renderFuelDial(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val size = 224
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawDialBackdrop(canvas, size)

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.44f
        val arcRect = RectF(cx - r * 0.86f, cy - r * 0.86f, cx + r * 0.86f, cy + r * 0.86f)

        // Low fuel reserve arc (0..22%) in red
        val lowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = Color.rgb(228, 52, 40)
        }
        canvas.drawArc(arcRect, 140f, 260f * 0.22f, false, lowPaint)

        // Normal range arc (22..100%) in tactical sage-green
        val okPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.rgb(104, 198, 128)
        }
        canvas.drawArc(arcRect, 140f + 260f * 0.22f, 260f * 0.78f, false, okPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0..8) {
            val frac = i / 8f
            val rad = gaugeAngleRad(frac)
            val isMajor = i % 2 == 0
            tickPaint.strokeWidth = if (isMajor) 4f else 2.2f
            tickPaint.color = if (frac <= 0.22f) Color.rgb(245, 68, 52) else Color.rgb(232, 240, 232)
            val rIn = if (isMajor) r * 0.68f else r * 0.76f
            canvas.drawLine(
                cx + cos(rad).toFloat() * rIn, cy + sin(rad).toFloat() * rIn,
                cx + cos(rad).toFloat() * r * 0.88f, cy + sin(rad).toFloat() * r * 0.88f,
                tickPaint
            )
        }

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val radE = gaugeAngleRad(0.03f)
        val radH = gaugeAngleRad(0.50f)
        val radF = gaugeAngleRad(0.97f)
        lblPaint.color = Color.rgb(248, 78, 60)
        canvas.drawText("E", cx + cos(radE).toFloat() * r * 0.50f, cy + sin(radE).toFloat() * r * 0.50f + 8f, lblPaint)
        lblPaint.color = Color.rgb(220, 234, 224)
        lblPaint.textSize = 20f
        canvas.drawText("1/2", cx + cos(radH).toFloat() * r * 0.52f, cy + sin(radH).toFloat() * r * 0.52f + 7f, lblPaint)
        lblPaint.textSize = 26f
        lblPaint.color = Color.rgb(122, 228, 148)
        canvas.drawText("F", cx + cos(radF).toFloat() * r * 0.50f, cy + sin(radF).toFloat() * r * 0.50f + 8f, lblPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 18f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(184, 214, 190)
        }
        canvas.drawText("FUEL", cx, cy + r * 0.54f, titlePaint)
        return bmp
    }

    private fun renderTempDial(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val size = 224
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawDialBackdrop(canvas, size)

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.44f
        val arcRect = RectF(cx - r * 0.86f, cy - r * 0.86f, cx + r * 0.86f, cy + r * 0.86f)

        val coldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.rgb(104, 182, 232)
        }
        val normPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.rgb(154, 186, 166)
        }
        val hotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 7f; color = Color.rgb(236, 56, 42)
        }
        canvas.drawArc(arcRect, 140f, 260f * 0.25f, false, coldPaint)
        canvas.drawArc(arcRect, 140f + 260f * 0.25f, 260f * 0.52f, false, normPaint)
        canvas.drawArc(arcRect, 140f + 260f * 0.77f, 260f * 0.23f, false, hotPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0..8) {
            val frac = i / 8f
            val rad = gaugeAngleRad(frac)
            val isMajor = i % 2 == 0
            tickPaint.strokeWidth = if (isMajor) 4f else 2.2f
            tickPaint.color = if (frac >= 0.75f) Color.rgb(245, 70, 52) else Color.rgb(232, 240, 232)
            val rIn = if (isMajor) r * 0.68f else r * 0.76f
            canvas.drawLine(
                cx + cos(rad).toFloat() * rIn, cy + sin(rad).toFloat() * rIn,
                cx + cos(rad).toFloat() * r * 0.88f, cy + sin(rad).toFloat() * r * 0.88f,
                tickPaint
            )
        }

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        val radC = gaugeAngleRad(0.03f)
        val radM = gaugeAngleRad(0.50f)
        val radH = gaugeAngleRad(0.97f)
        lblPaint.color = Color.rgb(122, 198, 242)
        canvas.drawText("C", cx + cos(radC).toFloat() * r * 0.50f, cy + sin(radC).toFloat() * r * 0.50f + 8f, lblPaint)
        lblPaint.textSize = 19f
        lblPaint.color = Color.rgb(224, 236, 226)
        canvas.drawText("90°", cx + cos(radM).toFloat() * r * 0.52f, cy + sin(radM).toFloat() * r * 0.52f + 7f, lblPaint)
        lblPaint.textSize = 26f
        lblPaint.color = Color.rgb(248, 78, 60)
        canvas.drawText("H", cx + cos(radH).toFloat() * r * 0.50f, cy + sin(radH).toFloat() * r * 0.50f + 8f, lblPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 17f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(228, 178, 118)
        }
        canvas.drawText("TEMP", cx, cy + r * 0.54f, titlePaint)
        return bmp
    }

    private fun renderBatteryDial(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val size = 224
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawDialBackdrop(canvas, size)

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.44f
        val arcRect = RectF(cx - r * 0.86f, cy - r * 0.86f, cx + r * 0.86f, cy + r * 0.86f)

        val lowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.rgb(224, 152, 42)
        }
        val okPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.rgb(92, 206, 134)
        }
        val highPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.rgb(228, 56, 42)
        }
        // 10..16V range: 10..12V amber, 12..14.8V green, 14.8..16V red
        canvas.drawArc(arcRect, 140f, 260f * 0.33f, false, lowPaint)
        canvas.drawArc(arcRect, 140f + 260f * 0.33f, 260f * 0.47f, false, okPaint)
        canvas.drawArc(arcRect, 140f + 260f * 0.80f, 260f * 0.20f, false, highPaint)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(232, 240, 232)
        }
        for (i in 0..6) {
            val frac = i / 6f
            val rad = gaugeAngleRad(frac)
            val isMajor = i % 2 == 0
            tickPaint.strokeWidth = if (isMajor) 4f else 2.2f
            val rIn = if (isMajor) r * 0.68f else r * 0.76f
            canvas.drawLine(
                cx + cos(rad).toFloat() * rIn, cy + sin(rad).toFloat() * rIn,
                cx + cos(rad).toFloat() * r * 0.88f, cy + sin(rad).toFloat() * r * 0.88f,
                tickPaint
            )
        }

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 21f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(226, 238, 228)
        }
        val labels = listOf(0.03f to "10", 0.33f to "12", 0.67f to "14", 0.97f to "16")
        for ((f, txt) in labels) {
            val rad = gaugeAngleRad(f)
            canvas.drawText(txt, cx + cos(rad).toFloat() * r * 0.50f, cy + sin(rad).toFloat() * r * 0.50f + 7f, lblPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 17f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(142, 204, 232)
        }
        canvas.drawText("VOLTS", cx, cy + r * 0.54f, titlePaint)
        return bmp
    }

    /**
     * Center instrument cluster faceplate mounted cleanly between Speedometer and RPM dials:
     * Etched legends for Left Turn (◀), Headlights, Brake (!), Right Turn (▶), Warning (⚠),
     * and Gear positions (R  N  D) right behind the physical millimeter-scale indicator lamps.
     */
    private fun renderCenterBezelFaceplate(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val w = 220
        val h = 340
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        canvas.drawColor(Color.rgb(14, 17, 16))
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.rgb(58, 66, 62)
        }
        canvas.drawRect(3f, 3f, w - 3f, h - 3f, borderPaint)

        // Subtle horizontal divider grooves
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f
            color = Color.rgb(44, 52, 48)
        }
        canvas.drawLine(14f, 118f, w - 14f, 118f, divPaint)
        canvas.drawLine(14f, 206f, w - 14f, 206f, divPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 16f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(138, 156, 146)
        }
        canvas.drawText("SIGNALS", w * 0.5f, 32f, headerPaint)

        // Top row legends: ◀   HL   BRK   ▶
        val symPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 22f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(184, 198, 188)
        }
        canvas.drawText("◀", w * 0.16f, 102f, symPaint)
        symPaint.textSize = 16f
        canvas.drawText("HL", w * 0.39f, 100f, symPaint)
        canvas.drawText("BRK", w * 0.61f, 100f, symPaint)
        symPaint.textSize = 22f
        canvas.drawText("▶", w * 0.84f, 102f, symPaint)

        // Middle Warning Legend
        headerPaint.textSize = 15f
        headerPaint.color = Color.rgb(196, 142, 92)
        canvas.drawText("ALERT / CHECK", w * 0.5f, 190f, headerPaint)

        // Bottom Gear Selector Legend: R   N   D
        headerPaint.color = Color.rgb(138, 156, 146)
        canvas.drawText("GEAR", w * 0.5f, 232f, headerPaint)

        val gearBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.rgb(66, 76, 72)
        }
        val gearTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 28f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(212, 224, 214)
        }
        val slots = listOf(0.22f to "R", 0.50f to "N", 0.78f to "D")
        for ((xf, lbl) in slots) {
            val sx = w * xf
            canvas.drawRoundRect(RectF(sx - 24f, 246f, sx + 24f, 308f), 6f, 6f, gearBoxPaint)
            canvas.drawText(lbl, sx, 302f, gearTxtPaint)
        }

        return bmp
    }

    /**
     * Replaces the flat cyan center-console rectangle with an authentic dark matte military
     * tactical transceiver faceplate, recessed frequency readout, rotary dial scales & speaker grille.
     */
    private fun renderMilitaryRadioPanel(fontBold: Typeface, fontMono: Typeface): Bitmap {
        val w = 320
        val h = 192
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        canvas.drawColor(Color.rgb(20, 24, 22))
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.rgb(64, 72, 68)
        }
        canvas.drawRect(3f, 3f, w - 3f, h - 3f, framePaint)

        // Top tactical unit nameplate
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 15f
            color = Color.rgb(164, 178, 168)
        }
        canvas.drawText("AN/VRC-74 TACTICAL COMMS", 16f, 26f, labelPaint)

        // Recessed muted green-amber LCD frequency readout (dark military LCD, never bright cyan!)
        val lcdRect = RectF(16f, 36f, 212f, 94f)
        val lcdBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 30, 22) }
        val lcdBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.rgb(68, 92, 76)
        }
        canvas.drawRoundRect(lcdRect, 5f, 5f, lcdBg)
        canvas.drawRoundRect(lcdRect, 5f, 5f, lcdBorder)

        val freqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 24f
            color = Color.rgb(148, 222, 164)
        }
        canvas.drawText("148.50 MHz", 26f, 66f, freqPaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontMono
            textSize = 13f
            color = Color.rgb(184, 172, 108)
        }
        canvas.drawText("CH-04  BASE NET  SQ-OK", 26f, 86f, subPaint)

        // Speaker grille slots on right side
        val grillePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 12, 11)
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        for (row in 0..4) {
            val gy = 44f + row * 12f
            canvas.drawLine(228f, gy, 302f, gy, grillePaint)
        }

        // Bottom rotary control legends & tactical switch labels
        val knobRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.rgb(92, 102, 96)
        }
        val knobFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 38, 36) }
        val smallCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fontBold
            textSize = 14f
            textAlign = Paint.Align.CENTER
            color = Color.rgb(176, 188, 178)
        }
        val knobs = listOf(48f to "VOL", 118f to "SQL", 188f to "FREQ", 268f to "MODE")
        for ((kx, lbl) in knobs) {
            canvas.drawCircle(kx, 134f, 18f, knobFill)
            canvas.drawCircle(kx, 134f, 18f, knobRing)
            // White pointer mark on rotary knob
            val ptr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(218, 224, 214)
                strokeWidth = 3f
            }
            canvas.drawLine(kx, 134f, kx - 6f, 121f, ptr)
            canvas.drawText(lbl, kx, 174f, smallCenter)
        }

        return bmp
    }
}
