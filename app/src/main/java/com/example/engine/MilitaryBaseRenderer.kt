package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseSpecializedZonesBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Full OpenGL ES 3.0 Physically Based Rendering (PBR) Renderer for the 3D Military Base Environment.
 * Features:
 * - Directional Sun Shadow Mapping with 3x3 PCF soft shadows (texel-snapped to eliminate shimmer)
 * - Atmospheric Rayleigh/Mie Sky Dome + Exponential Distance Perspective Fog
 * - Frustum Culling + Dual-Tier LOD Distance Culling per Military Base Sector
 * - Articulated Third-Person Operator + Animated Radar Dish + Waving Parade Flags
 * - Scalable Mobile Graphics Quality Presets & Real-Time Telemetry Reporting
 */
class MilitaryBaseRenderer(
    val controller: TpsController,
    private val onTelemetryUpdate: (SimulationSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var graphicsQuality = GraphicsQuality.HIGH
    @Volatile var timeOfDay = TimeOfDay.MORNING

    private val shaders = ShaderLibrary()
    private val textures = ProceduralTextures()
    private val frustum = Frustum()

    private val staticChunks = ArrayList<SectorRenderChunk>()
    private val worldColliders = ArrayList<AABB>()
    private var dynamicProps: DynamicPropMeshes? = null

    // Sky fullscreen triangle VAO
    private var skyVao = 0
    private var skyVbo = 0

    // Shadow map FBO & depth texture
    private var shadowFbo = 0
    private var shadowDepthTex = 0
    private var currentShadowSize = 0
    private var shadowFboValid = false

    private var viewportW = 1280
    private var viewportH = 720

    // Matrices (reused every frame to keep GC zero)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val invViewProjMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightVPMatrix = FloatArray(16)
    private val lightMvpMatrix = FloatArray(16)

    // Timing & FPS telemetry
    private var lastFrameNanos = 0L
    private var elapsedSeconds = 0f
    private var fpsAccumTime = 0f
    private var fpsFrameCount = 0
    private var currentFps = 60

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glFrontFace(GLES30.GL_CCW)

        shaders.init()
        textures.initAll()
        initSkyQuad()
        rebuildWorldGeometry()
        rebuildShadowMap(graphicsQuality.shadowMapSize)
        lastFrameNanos = SystemClock.elapsedRealtimeNanos()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
    }

    private fun rebuildWorldGeometry() {
        staticChunks.forEach { it.release() }
        staticChunks.clear()
        worldColliders.clear()
        dynamicProps?.release()

        // Build all 10 required military base zones into frustum-cullable spatial chunks
        staticChunks.add(BaseCoreZonesBuilder.buildTerrainAndRoadsChunk())
        staticChunks.add(BaseCoreZonesBuilder.buildMainEntranceChunk(worldColliders))
        staticChunks.add(BaseCoreZonesBuilder.buildPerimeterChunk(worldColliders))
        staticChunks.add(BaseCoreZonesBuilder.buildHqAndParadeChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildBarracksChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildVehicleGarageChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildAirDefenseChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildMissileUnitChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildTrainingAreaChunk(worldColliders))
        staticChunks.add(BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(worldColliders))

        dynamicProps = DynamicPropsBuilder.buildAll()
        Log.i(TAG, "Built ${staticChunks.size} military base sector chunks and ${worldColliders.size} AABB colliders.")
    }

    private fun initSkyQuad() {
        val verts = floatArrayOf(
            -1f, -1f,
             3f, -1f,
            -1f,  3f
        )
        val buf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(verts).position(0)

        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        skyVao = vao[0]
        skyVbo = vbo[0]

        GLES30.glBindVertexArray(skyVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun rebuildShadowMap(size: Int) {
        if (shadowFbo != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
            shadowFbo = 0
        }
        if (shadowDepthTex != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(shadowDepthTex), 0)
            shadowDepthTex = 0
        }
        currentShadowSize = size
        shadowFboValid = false

        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        shadowDepthTex = tex[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            size, size, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_NONE)

        val fbo = IntArray(1)
        GLES30.glGenFramebuffers(1, fbo, 0)
        shadowFbo = fbo[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)

        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status == GLES30.GL_FRAMEBUFFER_COMPLETE) {
            shadowFboValid = true
        } else {
            Log.w(TAG, "Shadow FBO incomplete (status=$status), falling back to non-shadow PBR")
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtimeNanos()
        val dt = ((now - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedSeconds += dt

        val quality = graphicsQuality
        val tod = timeOfDay

        if (quality.shadowsEnabled && quality.shadowMapSize != currentShadowSize) {
            rebuildShadowMap(quality.shadowMapSize)
        }

        // 1. Update TPS character & camera
        controller.update(dt, worldColliders)

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.35f, quality.maxDrawDistance + 120f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            controller.camPosX, controller.camPosY, controller.camPosZ,
            controller.camTargetX, controller.camTargetY, controller.camTargetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invViewProjMatrix, 0, viewProjMatrix, 0)
        frustum.extractFromVP(viewProjMatrix)

        // 2. Compute directional sun light ortho shadow matrix centered around player
        val shadowRadius = if (controller.cameraMode == CameraMode.AERIAL_RECON) 135f else 82f
        val snapStep = (shadowRadius * 2f) / currentShadowSize.coerceAtLeast(256)
        val focusX = floor(controller.playerX / snapStep) * snapStep
        val focusZ = floor(controller.playerZ / snapStep) * snapStep
        val sunEyeX = focusX + tod.sunDir.x * 160f
        val sunEyeY = tod.sunDir.y * 160f
        val sunEyeZ = focusZ + tod.sunDir.z * 160f

        Matrix.setLookAtM(lightViewMatrix, 0, sunEyeX, sunEyeY, sunEyeZ, focusX, 0f, focusZ, 0f, 1f, 0f)
        Matrix.orthoM(lightProjMatrix, 0, -shadowRadius, shadowRadius, -shadowRadius, shadowRadius, 15f, 340f)
        Matrix.multiplyMM(lightVPMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        var drawCalls = 0
        var visibleTris = 0
        var culledChunks = 0

        // 3. Shadow Map Pass
        val useShadows = quality.shadowsEnabled && shadowFboValid
        if (useShadows) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, currentShadowSize, currentShadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(1.8f, 3.0f)

            GLES30.glUseProgram(shaders.shadowProgram)
            GLES30.glUniformMatrix4fv(shaders.uShadowLightMvp, 1, false, lightVPMatrix, 0)

            val shadowMaxDistSq = (shadowRadius + 65f) * (shadowRadius + 65f)
            for (chunk in staticChunks) {
                if (chunk.bounds.distanceSqToPoint(focusX, 0f, focusZ) > shadowMaxDistSq) continue
                for (mesh in chunk.meshes) {
                    if (!mesh.material.castsShadow) continue
                    if (mesh.lodTier == LodTier.DETAIL && !quality.pcfShadows) continue
                    mesh.draw()
                    drawCalls++
                }
            }
            // Cast player shadow
            drawDynamicEntities(shadowPass = true)

            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }

        // 4. Main Screen Viewport & Sky Dome Pass
        GLES30.glViewport(0, 0, viewportW, viewportH)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(shaders.skyProgram)
        GLES30.glUniformMatrix4fv(shaders.uSkyInvViewProj, 1, false, invViewProjMatrix, 0)
        GLES30.glUniform3f(shaders.uSkySunDir, tod.sunDir.x, tod.sunDir.y, tod.sunDir.z)
        GLES30.glUniform3f(shaders.uSkySunColor, tod.sunColor.x, tod.sunColor.y, tod.sunColor.z)
        GLES30.glUniform3f(shaders.uSkyZenith, tod.skyZenith.x, tod.skyZenith.y, tod.skyZenith.z)
        GLES30.glUniform3f(shaders.uSkyHorizon, tod.skyHorizon.x, tod.skyHorizon.y, tod.skyHorizon.z)
        GLES30.glUniform1f(shaders.uSkyTime, elapsedSeconds)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        // 5. PBR World Geometry Pass (Frustum + LOD Distance Culled)
        GLES30.glUseProgram(shaders.pbrProgram)
        GLES30.glUniformMatrix4fv(shaders.uPbrLightVP, 1, false, lightVPMatrix, 0)
        GLES30.glUniform3f(shaders.uPbrCameraPos, controller.camPosX, controller.camPosY, controller.camPosZ)
        GLES30.glUniform3f(shaders.uPbrSunDir, tod.sunDir.x, tod.sunDir.y, tod.sunDir.z)
        GLES30.glUniform3f(shaders.uPbrSunColor, tod.sunColor.x, tod.sunColor.y, tod.sunColor.z)
        GLES30.glUniform1f(shaders.uPbrSunIntensity, tod.sunIntensity)
        GLES30.glUniform3f(shaders.uPbrSkyZenith, tod.skyZenith.x, tod.skyZenith.y, tod.skyZenith.z)
        GLES30.glUniform3f(shaders.uPbrSkyHorizon, tod.skyHorizon.x, tod.skyHorizon.y, tod.skyHorizon.z)
        GLES30.glUniform3f(shaders.uPbrGroundAmbient, tod.groundAmbient.x, tod.groundAmbient.y, tod.groundAmbient.z)
        GLES30.glUniform3f(shaders.uPbrFogColor, tod.fogColor.x, tod.fogColor.y, tod.fogColor.z)
        GLES30.glUniform1f(shaders.uPbrFogDensity, tod.fogDensity)
        GLES30.glUniform1f(shaders.uPbrNightFactor, tod.nightFactor)
        GLES30.glUniform1i(shaders.uPbrShadowsEnabled, if (useShadows) 1 else 0)
        GLES30.glUniform1i(shaders.uPbrPcfEnabled, if (quality.pcfShadows) 1 else 0)
        GLES30.glUniform1f(shaders.uPbrShadowTexelSize, 1f / currentShadowSize.coerceAtLeast(256))

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(shaders.uPbrShadowMap, 1)
        GLES30.glUniform1i(shaders.uPbrAlbedoTex, 0)

        // World static chunks share identity model transform
        GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, identityMatrix, 0)
        GLES30.glUniformMatrix4fv(shaders.uPbrMvp, 1, false, viewProjMatrix, 0)

        val maxDistSq = quality.maxDrawDistance * quality.maxDrawDistance
        val detailDistSq = quality.detailLodDistance * quality.detailLodDistance
        var boundMaterial: MaterialType? = null

        for (chunk in staticChunks) {
            val isTerrain = (chunk.name == "terrain_and_roads")
            val distSq = chunk.bounds.distanceSqToPoint(controller.camPosX, controller.camPosY, controller.camPosZ)
            if (!isTerrain && (distSq > maxDistSq || !frustum.intersectsAABB(chunk.bounds))) {
                culledChunks++
                continue
            }
            for (mesh in chunk.meshes) {
                if (mesh.lodTier == LodTier.DETAIL && distSq > detailDistSq && !isTerrain) {
                    continue
                }
                if (mesh.material != boundMaterial) {
                    bindPbrMaterial(mesh.material)
                    boundMaterial = mesh.material
                }
                mesh.draw()
                drawCalls++
                visibleTris += mesh.triangleCount
            }
        }

        // 6. Dynamic Animated Entities Pass (TPS Operator, Rotating Air Defense Radar, Waving Flags)
        val dynStats = drawDynamicEntities(shadowPass = false)
        drawCalls += dynStats.first
        visibleTris += dynStats.second

        // 7. Telemetry publish every 250ms
        fpsAccumTime += dt
        fpsFrameCount++
        if (fpsAccumTime >= 0.25f) {
            currentFps = (fpsFrameCount / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsAccumTime = 0f
            fpsFrameCount = 0
            val sector = BaseSectorsMetadata.detectSectorForPosition(controller.playerX, controller.playerZ)
            onTelemetryUpdate(
                SimulationSnapshot(
                    playerX = controller.playerX,
                    playerZ = controller.playerZ,
                    playerYawDeg = controller.playerYawDeg,
                    cameraYawDeg = controller.cameraYawDeg,
                    currentSector = sector,
                    fps = currentFps,
                    drawCalls = drawCalls,
                    visibleTriangles = visibleTris,
                    culledChunks = culledChunks
                )
            )
        }
    }

    private fun bindPbrMaterial(mat: MaterialType) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.getTextureId(mat))
        GLES30.glUniform1f(shaders.uPbrRoughness, mat.roughness)
        GLES30.glUniform1f(shaders.uPbrMetallic, mat.metallic)
        GLES30.glUniform1f(shaders.uPbrBumpStrength, mat.bumpStrength)
        GLES30.glUniform1f(shaders.uPbrEmissiveFactor, mat.emissiveFactor)
        GLES30.glUniform1f(shaders.uPbrNightWindowGlow, mat.nightWindowGlow)
    }

    private fun drawDynamicChunk(chunk: SectorRenderChunk, shadowPass: Boolean): Pair<Int, Int> {
        var draws = 0
        var tris = 0
        if (shadowPass) {
            Matrix.multiplyMM(lightMvpMatrix, 0, lightVPMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shaders.uShadowLightMvp, 1, false, lightMvpMatrix, 0)
            for (mesh in chunk.meshes) {
                mesh.draw()
                draws++
            }
        } else {
            Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shaders.uPbrMvp, 1, false, mvpMatrix, 0)
            for (mesh in chunk.meshes) {
                bindPbrMaterial(mesh.material)
                mesh.draw()
                draws++
                tris += mesh.triangleCount
            }
        }
        return draws to tris
    }

    private fun drawDynamicEntities(shadowPass: Boolean): Pair<Int, Int> {
        val props = dynamicProps ?: return 0 to 0
        var draws = 0
        var tris = 0

        // A. Articulated Third-Person Operator (with procedural walk/sprint leg & arm swing)
        val swingDeg = sin(controller.walkCyclePhase) * 34f * controller.currentSpeedNorm
        val bobY = kotlin.math.abs(sin(controller.walkCyclePhase)) * 0.055f * controller.currentSpeedNorm

        // Torso & Head
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, controller.playerX, controller.playerY + bobY, controller.playerZ)
        Matrix.rotateM(modelMatrix, 0, controller.playerYawDeg, 0f, 1f, 0f)
        drawDynamicChunk(props.playerTorsoAndHead, shadowPass).let { draws += it.first; tris += it.second }

        // Left & Right Legs (pivoting around hip Y = 0.88m)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, controller.playerX, controller.playerY + 0.88f + bobY, controller.playerZ)
        Matrix.rotateM(modelMatrix, 0, controller.playerYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, swingDeg, 1f, 0f, 0f)
        drawDynamicChunk(props.playerLeftLeg, shadowPass).let { draws += it.first; tris += it.second }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, controller.playerX, controller.playerY + 0.88f + bobY, controller.playerZ)
        Matrix.rotateM(modelMatrix, 0, controller.playerYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -swingDeg, 1f, 0f, 0f)
        drawDynamicChunk(props.playerRightLeg, shadowPass).let { draws += it.first; tris += it.second }

        // Left & Right Arms (counter-swinging around shoulder Y = 1.40m)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, controller.playerX, controller.playerY + 1.40f + bobY, controller.playerZ)
        Matrix.rotateM(modelMatrix, 0, controller.playerYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -swingDeg * 0.72f, 1f, 0f, 0f)
        drawDynamicChunk(props.playerLeftArm, shadowPass).let { draws += it.first; tris += it.second }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, controller.playerX, controller.playerY + 1.40f + bobY, controller.playerZ)
        Matrix.rotateM(modelMatrix, 0, controller.playerYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, swingDeg * 0.72f, 1f, 0f, 0f)
        drawDynamicChunk(props.playerRightArm, shadowPass).let { draws += it.first; tris += it.second }

        // B. Rotating Surveillance Radar Dish in Air Defense Unit Area
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(
            modelMatrix, 0,
            BaseSectorsMetadata.RADAR_TOWER_X,
            BaseSectorsMetadata.RADAR_TOWER_Y,
            BaseSectorsMetadata.RADAR_TOWER_Z
        )
        Matrix.rotateM(modelMatrix, 0, (elapsedSeconds * 20f) % 360f, 0f, 1f, 0f)
        drawDynamicChunk(props.radarDish, shadowPass).let { draws += it.first; tris += it.second }

        // C. Ceremonial Waving Flags atop Parade Ground Flagpoles
        if (!shadowPass) {
            for ((idx, triple) in BaseSectorsMetadata.FLAGPOLE_POSITIONS.withIndex()) {
                val (fx, fh, fz) = triple
                val windYaw = 18f + sin(elapsedSeconds * 2.2f + idx * 1.1f) * 14f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx, 0.66f + fh - 0.15f, fz)
                Matrix.rotateM(modelMatrix, 0, windYaw, 0f, 1f, 0f)
                drawDynamicChunk(props.ceremonialFlag, shadowPass = false).let { draws += it.first; tris += it.second }
            }
        }

        return draws to tris
    }

    companion object {
        private const val TAG = "MilitaryBaseRenderer"
    }
}
