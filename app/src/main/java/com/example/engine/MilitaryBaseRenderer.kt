package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import com.example.ui.AppLanguage
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BuildingInteriorsBuilder
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LunchRoutinePhase
import com.example.world.NaturalSurroundingsBuilder
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full OpenGL ES 3.0 Physically Based Rendering (PBR) Renderer for the 3D Military Base Environment.
 * Preserves 100% of Phase 01 + Phase 02 base zones, 44 original soldiers, 7 interiors & surroundings,
 * and integrates Phase 03 systems:
 * - 6 Drivable Military Vehicles with animated steering/rotating wheels, suspension tilt, headlights & brake lights
 * - 2 Enterable Control Rooms (Radar Ops & Ballistic Missile Control Room) = 9 enterable buildings total
 * - Active Motor Pool Maintenance Bays & 64 Total Living Base Personnel (with carried toolboxes & console ops)
 * - Fictional Personal Weapon Muzzle Flash & Raycast Impact Sparks
 * - Fictional Visual Launch Rocket & Smoke Plume Showcase
 */
class MilitaryBaseRenderer(
    val controller: TpsController,
    val audioEngine: BaseAudioEngine,
    private val onTelemetryUpdate: (SimulationSnapshot) -> Unit,
    val worldTimeController: WorldTimeController = WorldTimeController(),
    private val appContext: Context? = null
) : GLSurfaceView.Renderer {

    @Volatile var graphicsQuality = GraphicsQuality.HIGH
    @Volatile var timeOfDay = TimeOfDay.MORNING
    @Volatile var appLanguage = AppLanguage.ENGLISH
    @Volatile private var currentNightFactor = 0f

    private val shaders = ShaderLibrary()
    private val textures = ProceduralTextures()
    private val cockpitAtlas = CockpitInstrumentAtlas()
    private val controlRoomScreens = ControlRoomScreenRenderer()
    private val frustum = Frustum()
    private var lastControlScreenCheckSec = -10f
    private var lastControlScreenLang = AppLanguage.ENGLISH

    private val staticChunks = ArrayList<SectorRenderChunk>()
    private val worldColliders = ArrayList<AABB>()
    private val interactiveDoors = ArrayList<InteractiveDoor>()
    private val enterableFloorZones = ArrayList<EnterableFloorZone>()
    private val interactiveStations = ArrayList<InteractiveStation>()
    private val vehicleManager = DrivableVehicleManager()
    private val npcManager = NpcSoldierManager()
    private var dynamicProps: DynamicPropMeshes? = null
    private var phase3Meshes: Phase3DynamicMeshes? = null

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
    private val torsoMatrix = FloatArray(16)
    private val vehicleMatrix = FloatArray(16)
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
        cockpitAtlas.init(appContext)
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
        interactiveDoors.clear()
        enterableFloorZones.clear()
        interactiveStations.clear()
        BuildingInteriorsBuilder.clearMonitorRegistry()
        dynamicProps?.release()
        phase3Meshes?.release()

        // 1. All 10 locked military base zones (now with 9 enterable buildings including Radar & Missile Control Rooms)
        staticChunks.add(BaseCoreZonesBuilder.buildTerrainAndRoadsChunk())
        staticChunks.add(BaseCoreZonesBuilder.buildMainEntranceChunk(worldColliders))
        staticChunks.add(BaseCoreZonesBuilder.buildPerimeterChunk(worldColliders))
        staticChunks.add(BaseCoreZonesBuilder.buildHqAndParadeChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseSpecializedZonesBuilder.buildBarracksChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseSpecializedZonesBuilder.buildVehicleGarageChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildAirDefenseChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildMissileUnitChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildTrainingAreaChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(worldColliders, interactiveDoors, enterableFloorZones))

        // 2. Natural Desert Mountain, Mesa, Rock & Arid Vegetation Surroundings outside perimeter
        staticChunks.addAll(NaturalSurroundingsBuilder.buildAllQuadrants())

        // 3. Dynamic Soldier Rigs, Fictional Weapon Prop, Door Leaves, Radar, Flags & Phase 03 Vehicle/FX Meshes
        dynamicProps = DynamicPropsBuilder.buildAll()
        phase3Meshes = VehicleMeshesBuilder.buildAll()

        // 3B. Phase 07 Dynamic 3D Control Room Information Screens bound to exact registered monitor mounts
        controlRoomScreens.init(appContext, BuildingInteriorsBuilder.controlRoomMonitors)

        // 4. Populate all 6 Drivable Military Vehicles + 64 Animated Living Base Personnel
        vehicleManager.populateFleet()
        npcManager.populateBaseSoldiers()

        Log.i(
            TAG,
            "Built ${staticChunks.size} chunks, ${worldColliders.size} colliders, " +
                "${interactiveDoors.size} enterable doors, ${interactiveStations.size} interactive stations, " +
                "${BuildingInteriorsBuilder.controlRoomMonitors.size} dynamic 3D control room monitors, " +
                "${vehicleManager.vehicles.size} drivable vehicles, ${npcManager.soldiers.size} personnel."
        )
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
        // Phase 06 Continuous 24h Day-Night Cycle update & smooth lighting sample
        worldTimeController.update(dt)
        val lighting = worldTimeController.sampleLighting()
        timeOfDay = worldTimeController.nearestPreset()
        currentNightFactor = lighting.nightFactor
        val isNightRoutine = lighting.isNightRoutineWindow
        val isLunchRoutine = lighting.isLunchRoutineWindow

        if (quality.shadowsEnabled && quality.shadowMapSize != currentShadowSize) {
            rebuildShadowMap(quality.shadowMapSize)
        }

        // 1. Update Animated Doors, Player/Vehicle Controller, Unoccupied Vehicles, NPC Soldiers & Audio Context
        for (door in interactiveDoors) {
            door.update(dt)
        }
        controller.update(
            dt = dt,
            worldTime = elapsedSeconds,
            staticColliders = worldColliders,
            doors = interactiveDoors,
            floorZones = enterableFloorZones,
            stations = interactiveStations,
            vehicleManager = vehicleManager,
            npcManager = npcManager,
            audioEngine = audioEngine,
            isNightTime = isNightRoutine
        )
        val isMenuMode = controller.isMainMenuActive

        // Ambient nighttime vehicle lighting: illuminate key parked security/patrol vehicles at night without overriding occupied vehicles
        for (veh in vehicleManager.vehicles) {
            if (!veh.isOccupied && abs(veh.speedMps) > 0.01f) {
                veh.updatePhysics(dt, 0f, 0.65f, 0f, 0f, worldColliders, interactiveDoors, vehicleManager.vehicles)
            }
            if (!veh.isOccupied && (veh.id == "veh_utility_4x4" || veh.id == "veh_apc_8" || veh.id == "veh_support_van")) {
                if (lighting.nightFactor > 0.36f) {
                    veh.headlightsOn = true
                } else if (lighting.nightFactor < 0.18f && isMenuMode) {
                    veh.headlightsOn = false
                }
            }
        }
        npcManager.updateAll(
            dt = dt,
            worldTime = elapsedSeconds,
            playerX = controller.playerX,
            playerY = controller.playerY,
            playerZ = controller.playerZ,
            colliders = worldColliders,
            vehicles = vehicleManager.vehicles,
            doors = interactiveDoors,
            isNightTime = isNightRoutine,
            isLunchWindow = isLunchRoutine,
            isMainMenuMode = isMenuMode,
            focusCamX = controller.camTargetX,
            focusCamZ = controller.camTargetZ,
            onSaluteSound = { audioEngine.playSaluteSnap() }
        )

        // Positional ambient audio factors: calm outdoor base breeze/crickets in Main Menu; full positional audio in Gameplay
        val inCockpit = !isMenuMode && (controller.activeVehicle != null && controller.vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR)
        if (isMenuMode) {
            audioEngine.setEnvironmentState(
                trainingFactor = 0.18f,
                isIndoors = false,
                workshopFactor = 0f,
                controlRoomAmbience = 0f
            )
            audioEngine.setPhase06Atmosphere(
                nightFactor = lighting.nightFactor,
                kitchenFactor = 0f,
                diningFactor = 0f,
                hospitalFactor = 0f,
                cockpitFactor = 0f
            )
        } else {
            val distToTraining = hypot(controller.playerX + 84f, controller.playerZ - 81f)
            val trainingFactor = (1f - (distToTraining / 68f)).coerceIn(0f, 1f)
            val distToWorkshop = hypot(controller.playerX - 88f, controller.playerZ + 6f)
            val workshopFactor = (1f - (distToWorkshop / 42f)).coerceIn(0f, 1f)
            val inControlRoom = controller.insideBuildingName?.let {
                it.contains("RADAR", ignoreCase = true) || it.contains("MISSILE", ignoreCase = true)
            } == true
            val inCanteen = controller.insideBuildingName?.contains("CANTEEN", ignoreCase = true) == true
            val inHospital = controller.insideBuildingName?.contains("MEDICAL", ignoreCase = true) == true
            val distToKitchen = hypot(controller.playerX - 105f, controller.playerZ - 71.5f)
            val kitchenAudioFactor = if (inCanteen) (1f - (distToKitchen / 18f)).coerceIn(0.28f, 1f) else (1f - (distToKitchen / 14f)).coerceIn(0f, 0.25f)
            val diningAudioFactor = if (inCanteen) {
                if (npcManager.lunchRoutine.diningSoldierCount > 0) 1f else 0.35f
            } else 0f
            val hospitalAudioFactor = if (inHospital) 1f else 0f

            audioEngine.setEnvironmentState(
                trainingFactor = trainingFactor,
                isIndoors = controller.insideBuildingName != null,
                workshopFactor = workshopFactor,
                controlRoomAmbience = if (inControlRoom) 1f else 0f
            )
            audioEngine.setPhase06Atmosphere(
                nightFactor = lighting.nightFactor,
                kitchenFactor = kitchenAudioFactor,
                diningFactor = diningAudioFactor,
                hospitalFactor = hospitalAudioFactor,
                cockpitFactor = if (inCockpit) 1f else 0f
            )
        }

        // 2. Setup Projection, View & Frustum (tighter near plane 0.10m in cockpit view so dashboard & steering wheel never clip!)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val farPlane = max(quality.maxDrawDistance + 240f, 680f)
        val fov = when {
            isMenuMode -> 52f
            inCockpit -> 64f
            controller.isAiming -> 46f
            else -> 56f
        }
        val nearPlane = if (inCockpit) 0.10f else 0.30f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, nearPlane, farPlane)
        Matrix.setLookAtM(
            viewMatrix, 0,
            controller.camPosX, controller.camPosY, controller.camPosZ,
            controller.camTargetX, controller.camTargetY, controller.camTargetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invViewProjMatrix, 0, viewProjMatrix, 0)
        frustum.extractFromVP(viewProjMatrix)

        // 3. Directional Sun/Moon Light Ortho Shadow Matrix (centers on base panorama during Main Menu, player during Gameplay)
        val shadowRadius = when {
            isMenuMode -> 122f
            controller.cameraMode == CameraMode.AERIAL_RECON -> 135f
            else -> 84f
        }
        val snapStep = (shadowRadius * 2f) / currentShadowSize.coerceAtLeast(256)
        val rawFocusX = if (isMenuMode) controller.camTargetX else controller.playerX
        val rawFocusZ = if (isMenuMode) controller.camTargetZ else controller.playerZ
        val focusX = floor(rawFocusX / snapStep) * snapStep
        val focusZ = floor(rawFocusZ / snapStep) * snapStep
        val sunEyeX = focusX + lighting.sunDir[0] * 160f
        val sunEyeY = lighting.sunDir[1] * 160f
        val sunEyeZ = focusZ + lighting.sunDir[2] * 160f

        Matrix.setLookAtM(lightViewMatrix, 0, sunEyeX, sunEyeY, sunEyeZ, focusX, 0f, focusZ, 0f, 1f, 0f)
        Matrix.orthoM(lightProjMatrix, 0, -shadowRadius, shadowRadius, -shadowRadius, shadowRadius, 15f, 340f)
        Matrix.multiplyMM(lightVPMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        var drawCalls = 0
        var visibleTris = 0
        var culledChunks = 0
        var visibleNpcs = 0

        // 4. Shadow Map Pass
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
                if (chunk.name.startsWith("surroundings_")) continue
                if (chunk.bounds.distanceSqToPoint(focusX, 0f, focusZ) > shadowMaxDistSq) continue
                for (mesh in chunk.meshes) {
                    if (!mesh.material.castsShadow) continue
                    if (mesh.lodTier == LodTier.DETAIL && !quality.pcfShadows) continue
                    mesh.draw()
                    drawCalls++
                }
            }
            drawDynamicEntities(shadowPass = true, quality = quality)

            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }

        // 5. Main Screen Viewport & Continuous 24h Sky Dome Pass
        GLES30.glViewport(0, 0, viewportW, viewportH)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(shaders.skyProgram)
        GLES30.glUniformMatrix4fv(shaders.uSkyInvViewProj, 1, false, invViewProjMatrix, 0)
        GLES30.glUniform3f(shaders.uSkySunDir, lighting.sunDir[0], lighting.sunDir[1], lighting.sunDir[2])
        GLES30.glUniform3f(shaders.uSkySunColor, lighting.sunColor[0], lighting.sunColor[1], lighting.sunColor[2])
        GLES30.glUniform3f(shaders.uSkyZenith, lighting.skyZenith[0], lighting.skyZenith[1], lighting.skyZenith[2])
        GLES30.glUniform3f(shaders.uSkyHorizon, lighting.skyHorizon[0], lighting.skyHorizon[1], lighting.skyHorizon[2])
        GLES30.glUniform1f(shaders.uSkyTime, elapsedSeconds)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        // 6. PBR World Geometry Pass (Continuous 24h Atmosphere, Shadows & Night Lighting)
        GLES30.glUseProgram(shaders.pbrProgram)
        GLES30.glUniformMatrix4fv(shaders.uPbrLightVP, 1, false, lightVPMatrix, 0)
        GLES30.glUniform3f(shaders.uPbrCameraPos, controller.camPosX, controller.camPosY, controller.camPosZ)
        GLES30.glUniform3f(shaders.uPbrSunDir, lighting.sunDir[0], lighting.sunDir[1], lighting.sunDir[2])
        GLES30.glUniform3f(shaders.uPbrSunColor, lighting.sunColor[0], lighting.sunColor[1], lighting.sunColor[2])
        GLES30.glUniform1f(shaders.uPbrSunIntensity, lighting.sunIntensity)
        GLES30.glUniform3f(shaders.uPbrSkyZenith, lighting.skyZenith[0], lighting.skyZenith[1], lighting.skyZenith[2])
        GLES30.glUniform3f(shaders.uPbrSkyHorizon, lighting.skyHorizon[0], lighting.skyHorizon[1], lighting.skyHorizon[2])
        GLES30.glUniform3f(shaders.uPbrGroundAmbient, lighting.groundAmbient[0], lighting.groundAmbient[1], lighting.groundAmbient[2])
        GLES30.glUniform3f(shaders.uPbrFogColor, lighting.fogColor[0], lighting.fogColor[1], lighting.fogColor[2])
        GLES30.glUniform1f(shaders.uPbrFogDensity, lighting.fogDensity)
        GLES30.glUniform1f(shaders.uPbrNightFactor, lighting.nightFactor)
        GLES30.glUniform1i(shaders.uPbrShadowsEnabled, if (useShadows) 1 else 0)
        GLES30.glUniform1i(shaders.uPbrPcfEnabled, if (quality.pcfShadows) 1 else 0)
        GLES30.glUniform1f(shaders.uPbrShadowTexelSize, 1f / currentShadowSize.coerceAtLeast(256))
        GLES30.glUniform1f(shaders.uPbrAlpha, 1.0f)

        // Phase 05 + 06 Real-Time Vehicle Headlight Spotlight Illumination (bright at dusk/night, wider range in panoramic menu view)
        val headlightRange = if (isMenuMode) 165f else 75f
        val activeLitVeh = controller.activeVehicle?.takeIf { it.headlightsOn }
            ?: vehicleManager.vehicles
                .filter { it.headlightsOn }
                .minByOrNull { (it.x - controller.camTargetX) * (it.x - controller.camTargetX) + (it.z - controller.camTargetZ) * (it.z - controller.camTargetZ) }
                ?.takeIf { hypot(it.x - controller.camPosX, it.z - controller.camPosZ) < headlightRange }
        if (activeLitVeh != null) {
            val hl = activeLitVeh.headlightWorldPosAndDir()
            val hlIntensity = 0.45f + lighting.nightFactor * 2.35f
            GLES30.glUniform1i(shaders.uPbrHeadlightActive, 1)
            GLES30.glUniform3f(shaders.uPbrHeadlightPosL, hl[0], hl[1], hl[2])
            GLES30.glUniform3f(shaders.uPbrHeadlightPosR, hl[3], hl[4], hl[5])
            GLES30.glUniform3f(shaders.uPbrHeadlightDir, hl[6], hl[7], hl[8])
            GLES30.glUniform1f(shaders.uPbrHeadlightIntensity, hlIntensity)
        } else {
            GLES30.glUniform1i(shaders.uPbrHeadlightActive, 0)
            GLES30.glUniform1f(shaders.uPbrHeadlightIntensity, 0f)
        }

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(shaders.uPbrShadowMap, 1)
        GLES30.glUniform1i(shaders.uPbrAlbedoTex, 0)

        GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, identityMatrix, 0)
        GLES30.glUniformMatrix4fv(shaders.uPbrMvp, 1, false, viewProjMatrix, 0)

        val maxDistSq = quality.maxDrawDistance * quality.maxDrawDistance
        val detailDistSq = quality.detailLodDistance * quality.detailLodDistance
        var boundMaterial: MaterialType? = null

        for (chunk in staticChunks) {
            val isTerrain = (chunk.name == "terrain_and_roads")
            val isSurroundings = chunk.name.startsWith("surroundings_")
            val distSq = chunk.bounds.distanceSqToPoint(controller.camPosX, controller.camPosY, controller.camPosZ)
            if (!isTerrain) {
                if (!frustum.intersectsAABB(chunk.bounds)) {
                    culledChunks++
                    continue
                }
                if (!isSurroundings && distSq > maxDistSq) {
                    culledChunks++
                    continue
                }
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

        // 7. Dynamic Entities Pass (Player, 64 NPCs, 6 Drivable Vehicles, Doors, Radar, Flags, FX & Launch Sim)
        val dynStats = drawDynamicEntities(shadowPass = false, quality = quality)
        drawCalls += dynStats.draws
        visibleTris += dynStats.tris
        visibleNpcs = dynStats.visibleNpcs

        // 8. Telemetry publish every 160ms
        fpsAccumTime += dt
        fpsFrameCount++
        if (fpsAccumTime >= 0.16f) {
            currentFps = (fpsFrameCount / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsAccumTime = 0f
            fpsFrameCount = 0
            val sector = BaseSectorsMetadata.detectSectorForPosition(controller.playerX, controller.playerZ)
            val saluteBanner = if (elapsedSeconds - npcManager.lastSaluteTimestamp in 0f..4.2f) {
                npcManager.lastSaluteEventText
            } else {
                null
            }
            val actVeh = controller.activeVehicle
            val actSt = controller.activeStation
            val blinkOn = ((elapsedSeconds * 2.1f).toInt() % 2 == 0)
            val fleetTelemetry = vehicleManager.vehicles.map { v ->
                VehicleFleetTelemetry(
                    shortCode = v.category.shortCode,
                    displayName = v.category.displayName,
                    fuelPercent = v.fuelPercent.roundToInt(),
                    conditionPercent = v.conditionPercent.roundToInt(),
                    headlightsOn = v.headlightsOn,
                    isOccupied = v.isOccupied,
                    speedKmh = v.speedKmh()
                )
            }
            onTelemetryUpdate(
                SimulationSnapshot(
                    playerX = controller.playerX,
                    playerZ = controller.playerZ,
                    playerYawDeg = controller.playerYawDeg,
                    cameraYawDeg = controller.cameraYawDeg,
                    currentSector = sector,
                    insideBuildingName = controller.insideBuildingName,
                    posture = controller.posture,
                    animState = controller.animState,
                    isWeaponEquipped = controller.isWeaponEquipped,
                    isAiming = controller.isAiming,
                    isReloading = controller.isReloading,
                    ammoInMag = controller.ammoInMag,
                    ammoReserve = controller.ammoReserve,
                    isGrounded = controller.isGrounded,
                    interactionPrompt = controller.currentInteractionPrompt,
                    saluteBannerText = saluteBanner,
                    isDrivingVehicle = actVeh != null,
                    activeVehicleName = actVeh?.category?.displayName,
                    activeVehicleSpeedKmh = actVeh?.speedKmh() ?: 0,
                    activeVehicleGear = when {
                        actVeh == null -> "N"
                        actVeh.isReversing -> "R"
                        abs(actVeh.speedMps) > 0.25f -> "D"
                        else -> "N"
                    },
                    activeVehicleHeadlightsOn = actVeh?.headlightsOn ?: false,
                    drivableVehicleCount = vehicleManager.vehicles.size,
                    activeStationId = actSt?.id,
                    activeStationType = actSt?.stationType,
                    activeStationLabel = actSt?.label,
                    launchPhase = controller.launchPhase,
                    launchCountdownSec = kotlin.math.ceil(controller.launchCountdownTimer.toDouble()).toInt().coerceAtLeast(0),
                    launchAltitudeMeters = controller.launchRocketY.roundToInt(),
                    launchCradleElevDeg = controller.launchCradleElevDeg.roundToInt(),
                    launchCoverOpenDeg = controller.launchCoverOpenDeg.roundToInt(),
                    maintRepairActive = controller.maintRepairActive,
                    maintRepairProgress = controller.maintRepairProgress,
                    maintConditionPercent = controller.currentMaintenanceCondition(),
                    activeNpcCount = npcManager.soldiers.size,
                    visibleNpcCount = visibleNpcs,
                    interactiveDoorCount = interactiveDoors.size,
                    fps = currentFps,
                    drawCalls = drawCalls,
                    visibleTriangles = visibleTris,
                    culledChunks = culledChunks,
                    vehicleCameraMode = controller.vehicleCameraMode,
                    activeVehicleRpmNorm = actVeh?.rpmNorm ?: 0f,
                    activeVehicleFuelPercent = actVeh?.fuelPercent?.roundToInt() ?: 100,
                    activeVehicleTempC = actVeh?.engineTempC?.roundToInt() ?: 80,
                    activeVehicleBatteryVolts = actVeh?.batteryVolts ?: 13.8f,
                    activeVehicleConditionPercent = actVeh?.conditionPercent?.roundToInt() ?: 100,
                    activeVehicleBraking = actVeh?.isBraking ?: false,
                    activeVehicleLeftTurnOn = actVeh?.leftTurnSignalOn ?: false,
                    activeVehicleRightTurnOn = actVeh?.rightTurnSignalOn ?: false,
                    turnSignalBlinkOn = blinkOn,
                    nightRoutinePhase = npcManager.nightlyRoutine.phase,
                    nightStoredWeaponCount = npcManager.nightlyRoutine.storedWeaponCount,
                    nightSleepingCount = npcManager.nightlyRoutine.sleepingSoldierCount,
                    nightGuardCount = npcManager.nightlyRoutine.onDutyGuardCount,
                    fleetStatusSummary = fleetTelemetry,
                    worldTimeHours = worldTimeController.worldTimeHours,
                    worldClockFormatted = worldTimeController.formattedClock24(),
                    worldDateFormatted = worldTimeController.formattedWorldDate(),
                    worldTimePeriod = worldTimeController.currentPeriod(),
                    lunchRoutineActive = npcManager.lunchRoutine.phase != LunchRoutinePhase.INACTIVE,
                    lunchDiningCount = npcManager.lunchRoutine.diningSoldierCount,
                    lunchQueueCount = npcManager.lunchRoutine.queuingSoldierCount + npcManager.lunchRoutine.headingToCanteenCount,
                    kitchenStaffCount = npcManager.soldiers.count {
                        it.role == NpcRole.KITCHEN_HEAD_CHEF ||
                            it.role == NpcRole.KITCHEN_ASSISTANT_CHEF ||
                            it.role == NpcRole.KITCHEN_PREP_STAFF ||
                            it.role == NpcRole.KITCHEN_SERVING_STAFF ||
                            it.role == NpcRole.KITCHEN_CLEANING_STAFF
                    },
                    hospitalStaffCount = npcManager.soldiers.count {
                        it.role == NpcRole.HOSPITAL_DOCTOR ||
                            it.role == NpcRole.HOSPITAL_NURSE ||
                            it.role == NpcRole.HOSPITAL_RECEPTIONIST
                    },
                    hospitalPatientCount = npcManager.soldiers.count {
                        it.role == NpcRole.HOSPITAL_PATIENT_BED ||
                            it.role == NpcRole.HOSPITAL_PATIENT_WAITING
                    },
                    commandRoomPersonnelCount = npcManager.soldiers.count {
                        it.role == NpcRole.MISSILE_OPERATOR ||
                            it.role == NpcRole.MISSILE_COMMANDER ||
                            it.role == NpcRole.MISSILE_DISPLAY_ANALYST ||
                            it.id == "missile_support_officer" ||
                            it.id == "missile_desk_runner"
                    }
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

    private fun drawDynamicChunk(chunk: SectorRenderChunk, matM: FloatArray, shadowPass: Boolean): Pair<Int, Int> {
        var draws = 0
        var tris = 0
        if (shadowPass) {
            Matrix.multiplyMM(lightMvpMatrix, 0, lightVPMatrix, 0, matM, 0)
            GLES30.glUniformMatrix4fv(shaders.uShadowLightMvp, 1, false, lightMvpMatrix, 0)
            for (mesh in chunk.meshes) {
                mesh.draw()
                draws++
            }
        } else {
            Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, matM, 0)
            GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, matM, 0)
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

    /**
     * Draws a UV-mapped 3D quad bound to a custom dynamic/atlas GL_TEXTURE_2D (physical cockpit dials
     * or live 3D control room monitors) with balanced daytime/nighttime emissive readability.
     */
    private fun drawCustomTexturedMesh(
        textureId: Int,
        mesh: GpuMesh,
        matM: FloatArray,
        emissiveFactor: Float
    ): Pair<Int, Int> {
        Matrix.multiplyMM(mvpMatrix, 0, viewProjMatrix, 0, matM, 0)
        GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, matM, 0)
        GLES30.glUniformMatrix4fv(shaders.uPbrMvp, 1, false, mvpMatrix, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glUniform1f(shaders.uPbrRoughness, 0.28f)
        GLES30.glUniform1f(shaders.uPbrMetallic, 0.0f)
        GLES30.glUniform1f(shaders.uPbrBumpStrength, 0.0f)
        GLES30.glUniform1f(shaders.uPbrEmissiveFactor, emissiveFactor)
        GLES30.glUniform1f(shaders.uPbrNightWindowGlow, 0.0f)
        mesh.draw()
        return 1 to mesh.triangleCount
    }

    private data class DynamicStats(val draws: Int, val tris: Int, val visibleNpcs: Int)

    private fun drawDynamicEntities(shadowPass: Boolean, quality: GraphicsQuality): DynamicStats {
        val props = dynamicProps ?: return DynamicStats(0, 0, 0)
        val p3 = phase3Meshes
        var draws = 0
        var tris = 0
        var visibleNpcs = 0

        // A. Articulated Third-Person Player (hidden in first-person cockpit view AND during live Main Menu panorama)
        val isMenuMode = controller.isMainMenuActive
        val inCockpit = !isMenuMode && (controller.activeVehicle != null && controller.vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR)
        if (!isMenuMode && (!inCockpit || shadowPass)) {
            val playerHoldingWeapon = controller.isWeaponEquipped && controller.activeVehicle == null && controller.activeStation == null
            val playerStowedWeapon = !controller.isWeaponEquipped && controller.activeVehicle == null && controller.activeStation == null
            drawHumanoid(
                rig = props.playerRig,
                rifleProp = props.fictionalRifleProp,
                toolboxProp = p3?.mechanicToolbox,
                muzzleFlashProp = if (controller.muzzleFlashTimer > 0f && playerHoldingWeapon) p3?.muzzleFlash else null,
                x = controller.playerX,
                y = controller.playerY,
                z = controller.playerZ,
                yawDeg = controller.playerYawDeg,
                pose = controller.playerPose,
                holdingWeapon = playerHoldingWeapon,
                stowedOnBack = playerStowedWeapon,
                carryingToolbox = false,
                shadowPass = shadowPass,
                useLod = false
            ).let { draws += it.first; tris += it.second }
        }

        // B. 66 Animated Living Base Personnel with Frustum Culling + Distance LOD + Menu Optimization
        val npcMaxDist = when (quality) {
            GraphicsQuality.LOW -> 135f
            GraphicsQuality.MEDIUM -> 185f
            GraphicsQuality.HIGH -> 240f
        }
        val baseLodDist = when (quality) {
            GraphicsQuality.LOW -> 44f
            GraphicsQuality.MEDIUM -> 62f
            GraphicsQuality.HIGH -> 78f
        }
        val npcLodDist = if (isMenuMode) baseLodDist * 0.85f else baseLodDist
        val npcMaxDistSq = npcMaxDist * npcMaxDist
        val npcLodDistSq = npcLodDist * npcLodDist
        val npcShadowMaxDistSq = if (isMenuMode) 82f * 82f else 48f * 48f
        val shadowRefX = if (isMenuMode) controller.camTargetX else controller.playerX
        val shadowRefZ = if (isMenuMode) controller.camTargetZ else controller.playerZ

        for (npc in npcManager.soldiers) {
            val dx = npc.x - controller.camPosX
            val dy = npc.y - controller.camPosY
            val dz = npc.z - controller.camPosZ
            val distSq = dx * dx + dy * dy + dz * dz
            if (shadowPass) {
                val pdx = npc.x - shadowRefX
                val pdz = npc.z - shadowRefZ
                if (pdx * pdx + pdz * pdz > npcShadowMaxDistSq) continue
            } else {
                if (distSq > npcMaxDistSq) continue
                val npcBounds = AABB(npc.x - 1.1f, npc.y - 0.2f, npc.z - 1.1f, npc.x + 1.1f, npc.y + 2.1f, npc.z + 1.1f)
                if (!frustum.intersectsAABB(npcBounds)) continue
                visibleNpcs++
            }

            val rig = props.soldierRigs[npc.appearance] ?: props.playerRig
            val isLying = abs(npc.pose.bodyLayPitchDeg) > 5f
            val useLod = !shadowPass && !isLying && distSq > npcLodDistSq
            val activeWeapon = npc.hasActiveWeapon
            drawHumanoid(
                rig = rig,
                rifleProp = props.fictionalRifleProp,
                toolboxProp = p3?.mechanicToolbox,
                muzzleFlashProp = null,
                x = npc.x,
                y = npc.y,
                z = npc.z,
                yawDeg = npc.yawDeg,
                pose = npc.pose,
                holdingWeapon = activeWeapon && npc.state != com.example.world.NpcState.SALUTING,
                stowedOnBack = activeWeapon && npc.state == com.example.world.NpcState.SALUTING,
                carryingToolbox = npc.carriesToolbox && npc.state != com.example.world.NpcState.SALUTING && !isLying,
                shadowPass = shadowPass,
                useLod = useLod
            ).let { draws += it.first; tris += it.second }
        }

        // B2. Phase 05 Armory Stored Weapons visually racked inside the Barracks Armory Storage Racks during Night Routine
        val storedCount = npcManager.nightlyRoutine.storedWeaponCount.coerceAtMost(18)
        if (!shadowPass && storedCount > 0) {
            val armX = com.example.world.NightlyBaseRoutineCoordinator.ARMORY_CENTER_X
            val armZ = com.example.world.NightlyBaseRoutineCoordinator.ARMORY_CENTER_Z - 1.32f
            for (k in 0 until storedCount) {
                val rackIdx = k / 6 // 3 racks: -2.2, 0.0, +2.2
                val slotInRack = k % 6
                val rx = armX + (rackIdx - 1) * 2.2f + (-0.62f + slotInRack * 0.248f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, rx, 0.92f, armZ)
                Matrix.rotateM(modelMatrix, 0, -90f, 1f, 0f, 0f)
                drawDynamicChunk(props.fictionalRifleProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }
        }

        // C. 6 Drivable Military Vehicles (TPS Exterior OR 3D Cockpit Interior + Rotating Steering Wheel + Full Night Lights & Signals)
        val blinkOn = ((elapsedSeconds * 2.1f).toInt() % 2 == 0)
        if (p3 != null) {
            val vehMaxDistSq = (quality.maxDrawDistance + 40f) * (quality.maxDrawDistance + 40f)
            for (veh in vehicleManager.vehicles) {
                val meshSet = p3.vehicles[veh.category] ?: continue
                val isCockpitVeh = (veh === controller.activeVehicle && inCockpit)
                val dx = veh.x - controller.camPosX
                val dz = veh.z - controller.camPosZ
                if (!shadowPass) {
                    if (!isCockpitVeh && dx * dx + dz * dz > vehMaxDistSq) continue
                    if (!isCockpitVeh && !frustum.intersectsAABB(veh.worldColliderAabb())) continue
                } else {
                    val pdx = veh.x - controller.playerX
                    val pdz = veh.z - controller.playerZ
                    if (pdx * pdx + pdz * pdz > 88f * 88f) continue
                }

                // Vehicle transform with smooth suspension pitch (accel/brake) and body roll (turning)
                Matrix.setIdentityM(vehicleMatrix, 0)
                Matrix.translateM(vehicleMatrix, 0, veh.x, 0f, veh.z)
                Matrix.rotateM(vehicleMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(vehicleMatrix, 0, veh.suspensionPitchDeg, 1f, 0f, 0f)
                Matrix.rotateM(vehicleMatrix, 0, veh.suspensionRollDeg, 0f, 0f, 1f)

                if (isCockpitVeh && !shadowPass) {
                    // Render detailed 3D interior cabin (recessed physical dashboard, mirrors, A-pillars, hood)
                    drawDynamicChunk(meshSet.cockpitInterior, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }

                    // Animated 3D steering wheel responding smoothly to live steering angle (lowered slightly for full gauge clarity)
                    System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                    Matrix.translateM(
                        modelMatrix, 0,
                        veh.category.seatLocalX,
                        veh.category.seatLocalY + CockpitDashboardLayout.STEER_Y_OFFSET,
                        veh.category.seatLocalZ + CockpitDashboardLayout.STEER_Z_OFFSET
                    )
                    Matrix.rotateM(modelMatrix, 0, -22f, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, -veh.steerAngleDeg * 5.2f, 0f, 0f, 1f)
                    drawDynamicChunk(meshSet.steeringWheel, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }

                    // Phase 07: High-Resolution Physical 3D Dashboard Dial Faces + Smoothly Damped Needles + Millimeter Indicator Lamps
                    val dxBase = veh.category.seatLocalX
                    val dyBase = veh.category.seatLocalY + CockpitDashboardLayout.BINNACLE_Y_OFFSET
                    val dzDial = veh.category.seatLocalZ + CockpitDashboardLayout.BINNACLE_Z_OFFSET + CockpitDashboardLayout.DIAL_FACE_Z_FRONT
                    val dzNeedle = veh.category.seatLocalZ + CockpitDashboardLayout.BINNACLE_Z_OFFSET + CockpitDashboardLayout.NEEDLE_Z_FRONT
                    val dzLed = veh.category.seatLocalZ + CockpitDashboardLayout.BINNACLE_Z_OFFSET + CockpitDashboardLayout.LED_Z_FRONT

                    // Balanced daytime readability + subtle, non-blinding nighttime cockpit instrument backlighting
                    val nightF = currentNightFactor.coerceIn(0f, 1f)
                    val dialEmissive = 0.44f * (1f - nightF) + 0.36f * nightF
                    val radioEmissive = 0.34f * (1f - nightF) + 0.28f * nightF

                    val dialQuad = cockpitAtlas.getQuadMesh()
                    if (dialQuad != null && cockpitAtlas.isInitialized()) {
                        fun drawPhysicalDialFace(
                            localXOff: Float,
                            localYOff: Float,
                            widthM: Float,
                            heightM: Float,
                            dial: CockpitInstrumentAtlas.DialTexture,
                            zPos: Float = dzDial,
                            emissive: Float = dialEmissive
                        ) {
                            System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                            Matrix.translateM(modelMatrix, 0, dxBase + localXOff, dyBase + localYOff, zPos)
                            Matrix.scaleM(modelMatrix, 0, widthM, heightM, 1f)
                            drawCustomTexturedMesh(cockpitAtlas.getTextureId(dial), dialQuad, modelMatrix, emissive)
                                .let { draws += it.first; tris += it.second }
                        }

                        // 5 Circular Physical Instrument Dial Faces (crisp numerals, tick marks & redlines)
                        drawPhysicalDialFace(CockpitDashboardLayout.SPEEDO_DX, CockpitDashboardLayout.SPEEDO_DY, CockpitDashboardLayout.SPEEDO_RADIUS * 1.92f, CockpitDashboardLayout.SPEEDO_RADIUS * 1.92f, CockpitInstrumentAtlas.DialTexture.SPEEDO)
                        drawPhysicalDialFace(CockpitDashboardLayout.RPM_DX, CockpitDashboardLayout.RPM_DY, CockpitDashboardLayout.RPM_RADIUS * 1.92f, CockpitDashboardLayout.RPM_RADIUS * 1.92f, CockpitInstrumentAtlas.DialTexture.RPM)
                        drawPhysicalDialFace(CockpitDashboardLayout.FUEL_DX, CockpitDashboardLayout.FUEL_DY, CockpitDashboardLayout.FUEL_RADIUS * 1.92f, CockpitDashboardLayout.FUEL_RADIUS * 1.92f, CockpitInstrumentAtlas.DialTexture.FUEL)
                        drawPhysicalDialFace(CockpitDashboardLayout.TEMP_DX, CockpitDashboardLayout.TEMP_DY, CockpitDashboardLayout.TEMP_RADIUS * 1.92f, CockpitDashboardLayout.TEMP_RADIUS * 1.92f, CockpitInstrumentAtlas.DialTexture.TEMP)
                        drawPhysicalDialFace(CockpitDashboardLayout.BATT_DX, CockpitDashboardLayout.BATT_DY, CockpitDashboardLayout.BATT_RADIUS * 1.92f, CockpitDashboardLayout.BATT_RADIUS * 1.92f, CockpitInstrumentAtlas.DialTexture.BATTERY)

                        // Center Signals & Gear Selector Legend Faceplate
                        drawPhysicalDialFace(
                            localXOff = 0f,
                            localYOff = CockpitDashboardLayout.CENTER_BEZEL_DY,
                            widthM = CockpitDashboardLayout.CENTER_BEZEL_W,
                            heightM = CockpitDashboardLayout.CENTER_BEZEL_H,
                            dial = CockpitInstrumentAtlas.DialTexture.CENTER_BEZEL
                        )

                        // Center Console Ruggedized Military Radio Panel (replaces old solid cyan rectangle!)
                        val dashZ = veh.category.seatLocalZ + 0.72f
                        System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(
                            modelMatrix, 0,
                            CockpitDashboardLayout.RADIO_X,
                            veh.category.seatLocalY + CockpitDashboardLayout.RADIO_Y_OFFSET,
                            dashZ - 0.251f
                        )
                        Matrix.scaleM(modelMatrix, 0, CockpitDashboardLayout.RADIO_W, CockpitDashboardLayout.RADIO_H, 1f)
                        drawCustomTexturedMesh(
                            cockpitAtlas.getTextureId(CockpitInstrumentAtlas.DialTexture.RADIO_PANEL),
                            dialQuad,
                            modelMatrix,
                            radioEmissive
                        ).let { draws += it.first; tris += it.second }
                    }

                    fun drawPhysicalDialNeedle(localXOff: Float, localYOff: Float, normFrac: Float, needleScale: Float) {
                        val f = normFrac.coerceIn(0f, 1f)
                        // Clockwise sweep from bottom-left (-130°) through 12 o'clock (0°) to bottom-right (+130°)
                        val sweepDeg = -130f + f * 260f
                        System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, dxBase + localXOff, dyBase + localYOff, dzNeedle)
                        Matrix.rotateM(modelMatrix, 0, sweepDeg, 0f, 0f, 1f)
                        Matrix.scaleM(modelMatrix, 0, needleScale, needleScale, 1f)
                        drawDynamicChunk(p3.gaugeNeedle, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }

                    fun drawPhysicalLed(
                        localXOff: Float,
                        localYOff: Float,
                        ledChunk: SectorRenderChunk,
                        scaleX: Float = 1.0f,
                        scaleY: Float = 1.0f
                    ) {
                        System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, dxBase + localXOff, dyBase + localYOff, dzLed)
                        Matrix.scaleM(modelMatrix, 0, scaleX, scaleY, 1.0f)
                        drawDynamicChunk(ledChunk, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }

                    // 5 Smoothly Damped Real Rotating 3D Needles (Speedo 0..120, RPM 0..6, Fuel E..F, Temp C..H, Battery 10..16V)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.SPEEDO_DX, CockpitDashboardLayout.SPEEDO_DY, veh.smoothSpeedFrac, CockpitDashboardLayout.SPEEDO_RADIUS * 0.80f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.RPM_DX, CockpitDashboardLayout.RPM_DY, veh.smoothRpmFrac, CockpitDashboardLayout.RPM_RADIUS * 0.80f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.FUEL_DX, CockpitDashboardLayout.FUEL_DY, veh.smoothFuelFrac, CockpitDashboardLayout.FUEL_RADIUS * 0.78f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.TEMP_DX, CockpitDashboardLayout.TEMP_DY, veh.smoothTempFrac, CockpitDashboardLayout.TEMP_RADIUS * 0.78f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.BATT_DX, CockpitDashboardLayout.BATT_DY, veh.smoothBattFrac, CockpitDashboardLayout.BATT_RADIUS * 0.78f)

                    // Top Physical Indicator Row (Turn Signals, Headlights, Brake, System Warning — millimeter-scale!)
                    if (veh.leftTurnSignalOn && blinkOn) {
                        drawPhysicalLed(CockpitDashboardLayout.LED_LEFT_TURN_DX, CockpitDashboardLayout.LED_TOP_ROW_DY, p3.dashLedAmber, 0.95f, 0.95f)
                    }
                    if (veh.headlightsOn) {
                        drawPhysicalLed(CockpitDashboardLayout.LED_HEADLIGHT_DX, CockpitDashboardLayout.LED_TOP_ROW_DY, p3.dashLedCyan, 0.95f, 0.95f)
                    }
                    if (veh.isBraking) {
                        drawPhysicalLed(CockpitDashboardLayout.LED_BRAKE_DX, CockpitDashboardLayout.LED_TOP_ROW_DY, p3.dashLedRed, 0.95f, 0.95f)
                    }
                    if (veh.rightTurnSignalOn && blinkOn) {
                        drawPhysicalLed(CockpitDashboardLayout.LED_RIGHT_TURN_DX, CockpitDashboardLayout.LED_TOP_ROW_DY, p3.dashLedAmber, 0.95f, 0.95f)
                    }
                    if (veh.fuelPercent < 20f || veh.conditionPercent < 55f) {
                        drawPhysicalLed(CockpitDashboardLayout.LED_WARN_DX, CockpitDashboardLayout.LED_WARN_DY, p3.dashLedRed, 1.05f, 0.85f)
                    }

                    // Active Gear Illuminated Physical Indicator Pip (R = Amber, N = Cyan, D = Green)
                    when {
                        veh.isReversing -> drawPhysicalLed(CockpitDashboardLayout.GEAR_R_DX, CockpitDashboardLayout.GEAR_ROW_DY, p3.dashLedAmber, 1.35f, 0.80f)
                        abs(veh.speedMps) > 0.25f -> drawPhysicalLed(CockpitDashboardLayout.GEAR_D_DX, CockpitDashboardLayout.GEAR_ROW_DY, p3.dashLedGreen, 1.35f, 0.80f)
                        else -> drawPhysicalLed(CockpitDashboardLayout.GEAR_N_DX, CockpitDashboardLayout.GEAR_ROW_DY, p3.dashLedCyan, 1.35f, 0.80f)
                    }
                } else {
                    drawDynamicChunk(meshSet.chassis, vehicleMatrix, shadowPass).let { draws += it.first; tris += it.second }
                }

                if (!shadowPass) {
                    val hlMesh = if (veh.headlightsOn) meshSet.headlightsOn else meshSet.headlightsOff
                    val rearMesh = when {
                        veh.isBraking -> meshSet.brakeLightsOn
                        veh.headlightsOn -> meshSet.tailLightsOn
                        else -> meshSet.brakeLightsOff
                    }
                    drawDynamicChunk(hlMesh, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    if (!isCockpitVeh) {
                        drawDynamicChunk(rearMesh, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                    if (veh.leftTurnSignalOn && blinkOn) {
                        drawDynamicChunk(meshSet.turnLeftOn, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                    if (veh.rightTurnSignalOn && blinkOn) {
                        drawDynamicChunk(meshSet.turnRightOn, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }

                // Render each individually mounted wheel with steering (front axles) and forward spin
                if (!isCockpitVeh || shadowPass) {
                    for (wm in veh.wheelMounts) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, veh.x, 0f, veh.z)
                        Matrix.rotateM(modelMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                        Matrix.translateM(modelMatrix, 0, wm.localX, wm.localY, wm.localZ)
                        if (wm.isSteerable) {
                            Matrix.rotateM(modelMatrix, 0, veh.steerAngleDeg, 0f, 1f, 0f)
                        }
                        Matrix.rotateM(modelMatrix, 0, veh.wheelSpinDeg, 1f, 0f, 0f)
                        drawDynamicChunk(meshSet.wheel, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                    }
                }
            }
        }

        // D. Interactive Swinging Double Doors on all 9 Enterable Buildings
        val doorMaxDistSq = (quality.detailLodDistance + 45f) * (quality.detailLodDistance + 45f)
        for (door in interactiveDoors) {
            val dx = door.centerX - controller.camPosX
            val dz = door.centerZ - controller.camPosZ
            if (!shadowPass && dx * dx + dz * dz > doorMaxDistSq) continue
            if (shadowPass && (door.centerX - controller.playerX) * (door.centerX - controller.playerX) +
                (door.centerZ - controller.playerZ) * (door.centerZ - controller.playerZ) > 70f * 70f
            ) continue

            val swingDeg = door.openFraction * 92f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.leftHingeX, door.centerY, door.leftHingeZ)
            Matrix.rotateM(modelMatrix, 0, door.yawDeg - swingDeg, 0f, 1f, 0f)
            drawDynamicChunk(props.doorLeafLeft, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, door.rightHingeX, door.centerY, door.rightHingeZ)
            Matrix.rotateM(modelMatrix, 0, door.yawDeg + swingDeg, 0f, 1f, 0f)
            drawDynamicChunk(props.doorLeafRight, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
        }

        // E. Rotating Surveillance Radar Dish in Air Defense Unit Area
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(
            modelMatrix, 0,
            BaseSectorsMetadata.RADAR_TOWER_X,
            BaseSectorsMetadata.RADAR_TOWER_Y,
            BaseSectorsMetadata.RADAR_TOWER_Z
        )
        Matrix.rotateM(modelMatrix, 0, (elapsedSeconds * 20f) % 360f, 0f, 1f, 0f)
        drawDynamicChunk(props.radarDish, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        // F. Ceremonial Waving Flags atop Parade Ground Flagpoles
        if (!shadowPass) {
            for ((idx, triple) in BaseSectorsMetadata.FLAGPOLE_POSITIONS.withIndex()) {
                val (fx, fh, fz) = triple
                val windYaw = 18f + sin(elapsedSeconds * 2.2f + idx * 1.1f) * 14f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx, 0.66f + fh - 0.15f, fz)
                Matrix.rotateM(modelMatrix, 0, windYaw, 0f, 1f, 0f)
                drawDynamicChunk(props.ceremonialFlag, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }
        }

        // G. Phase 06 Cinematic Missile Visuals on Pad 01 Carrier:
        // 1. Large Dark-Olive Cylindrical Canister ALWAYS STAYS ATTACHED TO THE VEHICLE (elevates 0°->90°, NEVER flies away!)
        // 2. Hinged Upper Cover opens cleanly (0°->108°) once vertical
        // 3. Separate Fictional Missile emerges smoothly out of the open tube, ignites propulsion flame & ascends skyward!
        if (p3 != null) {
            val hingeX = TpsController.LAUNCH_HINGE_X
            val hingeY = TpsController.LAUNCH_HINGE_Y
            val hingeZ = TpsController.LAUNCH_HINGE_Z
            val elevDeg = controller.launchCradleElevDeg
            val pitchFromVertical = 90f - elevDeg

            // 1. Stationary/Elevating Main Launch Tube Cylinder (permanently attached at rear carrier hinge!)
            Matrix.setIdentityM(torsoMatrix, 0)
            Matrix.translateM(torsoMatrix, 0, hingeX, hingeY, hingeZ)
            Matrix.rotateM(torsoMatrix, 0, pitchFromVertical, 1f, 0f, 0f)
            drawDynamicChunk(p3.simMainCylinder, torsoMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // 2. Hinged Cylindrical Top Cover (mounted on cylinder's top rear hinge at (0, 12.90, -1.05))
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, 12.90f, -1.05f)
            Matrix.rotateM(modelMatrix, 0, -controller.launchCoverOpenDeg, 1f, 0f, 0f)
            drawDynamicChunk(p3.simCylinderCap, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // 3. Separate Fictional Missile emerging from open tube & ascending skyward
            if (controller.isMissileVisibleInCanister) {
                val nozzleY = controller.currentMissileNozzleWorldY()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, hingeX, nozzleY, hingeZ)
                drawDynamicChunk(p3.simMissile, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

                // Glowing propulsion flame strictly below the missile's rear exhaust nozzle during launch
                if (!shadowPass && (controller.launchPhase == LaunchSimPhase.ASCENT || controller.launchPhase == LaunchSimPhase.SEPARATE_PAUSE)) {
                    val isFullBurn = controller.launchPhase == LaunchSimPhase.ASCENT
                    val pulse = 0.88f + 0.22f * abs(sin(elapsedSeconds * 34f))
                    val flameScaleY = if (isFullBurn) (0.95f + pulse * 0.42f) else 0.36f
                    val flameScaleXZ = if (isFullBurn) pulse else 0.58f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, hingeX, nozzleY, hingeZ)
                    Matrix.scaleM(modelMatrix, 0, flameScaleXZ, flameScaleY, flameScaleXZ)
                    drawDynamicChunk(p3.simFlame, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                }
            }
        }

        // G2. Phase 07 Dynamic 3D Control Room Information Screens (6 Distinct Live Bilingual Screens!)
        // Distance-culled when far outdoors; only re-uploads dirty textures when content/clock/language changes.
        if (!shadowPass && controlRoomScreens.isNearAnyControlRoom(controller.camPosX, controller.camPosZ)) {
            val lang = appLanguage
            if (elapsedSeconds - lastControlScreenCheckSec >= 0.45f || lang != lastControlScreenLang) {
                lastControlScreenCheckSec = elapsedSeconds
                lastControlScreenLang = lang
                val liveFleet = vehicleManager.vehicles.map { v ->
                    VehicleFleetTelemetry(
                        shortCode = v.category.shortCode,
                        displayName = v.category.displayName,
                        fuelPercent = v.fuelPercent.roundToInt(),
                        conditionPercent = v.conditionPercent.roundToInt(),
                        headlightsOn = v.headlightsOn,
                        isOccupied = v.isOccupied,
                        speedKmh = v.speedKmh()
                    )
                }
                val liveState = ControlRoomLiveState(
                    worldClockFormatted = worldTimeController.formattedClock24(),
                    worldDateFormatted = worldTimeController.formattedWorldDate(),
                    worldTimeHours = worldTimeController.worldTimeHours,
                    worldTimePeriod = worldTimeController.currentPeriod(),
                    commandRoomPersonnelCount = npcManager.soldiers.count {
                        it.role == NpcRole.MISSILE_OPERATOR ||
                            it.role == NpcRole.MISSILE_COMMANDER ||
                            it.role == NpcRole.MISSILE_DISPLAY_ANALYST ||
                            it.id == "missile_support_officer" ||
                            it.id == "missile_desk_runner"
                    },
                    totalPersonnelCount = npcManager.soldiers.size,
                    kitchenStaffCount = npcManager.soldiers.count {
                        it.role == NpcRole.KITCHEN_HEAD_CHEF ||
                            it.role == NpcRole.KITCHEN_ASSISTANT_CHEF ||
                            it.role == NpcRole.KITCHEN_PREP_STAFF ||
                            it.role == NpcRole.KITCHEN_SERVING_STAFF ||
                            it.role == NpcRole.KITCHEN_CLEANING_STAFF
                    },
                    hospitalStaffCount = npcManager.soldiers.count {
                        it.role == NpcRole.HOSPITAL_DOCTOR ||
                            it.role == NpcRole.HOSPITAL_NURSE ||
                            it.role == NpcRole.HOSPITAL_RECEPTIONIST
                    },
                    hospitalPatientCount = npcManager.soldiers.count {
                        it.role == NpcRole.HOSPITAL_PATIENT_BED ||
                            it.role == NpcRole.HOSPITAL_PATIENT_WAITING
                    },
                    lunchRoutineActive = npcManager.lunchRoutine.phase != LunchRoutinePhase.INACTIVE,
                    lunchDiningCount = npcManager.lunchRoutine.diningSoldierCount,
                    lunchQueueCount = npcManager.lunchRoutine.queuingSoldierCount + npcManager.lunchRoutine.headingToCanteenCount,
                    nightRoutinePhase = npcManager.nightlyRoutine.phase,
                    nightSleepingCount = npcManager.nightlyRoutine.sleepingSoldierCount,
                    nightGuardCount = npcManager.nightlyRoutine.onDutyGuardCount,
                    maintRepairActive = controller.maintRepairActive,
                    maintConditionPercent = controller.currentMaintenanceCondition(),
                    fleetStatus = liveFleet,
                    launchPhase = controller.launchPhase,
                    rotationTick = ControlRoomDynamicFeed.rotationTickForElapsed(elapsedSeconds)
                )
                controlRoomScreens.updateIfDirty(liveState, lang)
            }
            val nightF = currentNightFactor.coerceIn(0f, 1f)
            val monitorEmissive = 1.15f * (1f - nightF) + 0.44f * nightF
            for ((_, pair) in controlRoomScreens.getScreenBatches()) {
                val (texId, screenMesh) = pair
                drawCustomTexturedMesh(texId, screenMesh, identityMatrix, monitorEmissive)
                    .let { draws += it.first; tris += it.second }
            }
        }

        // H. Phase 06 Translucent Visual Pass: Impact Sparks, Volumetric Headlight Cones, Trailing Smoke & Kitchen Steam
        if (!shadowPass && p3 != null) {
            // 1. Opaque weapon impact sparks first
            for (fx in controller.visualEffects) {
                if (!fx.isAlive || fx.isSmoke) continue
                val lifeFrac = (fx.life / fx.maxLife).coerceIn(0f, 1f)
                val s = fx.scale * lifeFrac
                if (s < 0.03f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx.x, fx.y, fx.z)
                Matrix.scaleM(modelMatrix, 0, s, s, s)
                drawDynamicChunk(p3.sparkEffect, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }

            // 2. Smooth alpha-blended pass (depth write off so translucent plumes, steam & headlight beams blend cleanly)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)

            // 2a. Subtle volumetric vehicle headlight light cones at dusk/night (extended visibility in Main Menu panorama)
            if (currentNightFactor > 0.20f) {
                val beamAlpha = (0.045f + 0.115f * currentNightFactor).coerceIn(0.04f, 0.17f)
                val beamMaxDistSq = if (isMenuMode) 185f * 185f else 110f * 110f
                GLES30.glUniform1f(shaders.uPbrAlpha, beamAlpha)
                for (veh in vehicleManager.vehicles) {
                    if (!veh.headlightsOn) continue
                    val meshSet = p3.vehicles[veh.category] ?: continue
                    val dx = veh.x - controller.camPosX
                    val dz = veh.z - controller.camPosZ
                    if (dx * dx + dz * dz > beamMaxDistSq) continue
                    Matrix.setIdentityM(vehicleMatrix, 0)
                    Matrix.translateM(vehicleMatrix, 0, veh.x, 0f, veh.z)
                    Matrix.rotateM(vehicleMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(vehicleMatrix, 0, veh.suspensionPitchDeg, 1f, 0f, 0f)
                    drawDynamicChunk(meshSet.headlightBeams, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                }
            }

            // 2b. Smoothly expanding & fading trailing missile exhaust smoke puffs (strictly rear-trailing!)
            for (fx in controller.visualEffects) {
                if (!fx.isAlive || !fx.isSmoke) continue
                val lifeFrac = (fx.life / fx.maxLife).coerceIn(0f, 1f)
                val ageFrac = 1f - lifeFrac
                val fadeIn = (ageFrac * 5.5f).coerceIn(0f, 1f)
                val alpha = (fadeIn * lifeFrac * lifeFrac * 0.68f).coerceIn(0.02f, 0.70f)
                val s = fx.scale * (0.72f + ageFrac * 1.15f)
                if (s < 0.05f) continue
                GLES30.glUniform1f(shaders.uPbrAlpha, alpha)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx.x, fx.y, fx.z)
                Matrix.scaleM(modelMatrix, 0, s, s * 0.88f, s)
                drawDynamicChunk(p3.smokePuff, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }

            // 2c. Phase 06 Subtle Rising 3D Kitchen Cooking Steam above Simmering Stove Stockpots
            val kitCamDist = hypot(controller.camPosX - 106f, controller.camPosZ - 72f)
            if (kitCamDist < 34f) {
                for ((potIdx, potPos) in BuildingInteriorsBuilder.KITCHEN_STOVE_STEAM_POINTS.withIndex()) {
                    for (wisp in 0..2) {
                        val cycle = ((elapsedSeconds * 0.42f + potIdx * 0.27f + wisp * 0.333f) % 1f)
                        val riseY = potPos[1] + cycle * 1.02f
                        val driftX = potPos[0] + sin(elapsedSeconds * 1.6f + potIdx + wisp * 2.1f) * 0.08f * cycle
                        val driftZ = potPos[2] + cos(elapsedSeconds * 1.4f + potIdx + wisp * 1.7f) * 0.06f * cycle
                        val steamAlpha = (sin(cycle * PI.toFloat()) * 0.22f).coerceIn(0.02f, 0.24f)
                        val steamScale = 0.12f + cycle * 0.18f
                        GLES30.glUniform1f(shaders.uPbrAlpha, steamAlpha)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, driftX, riseY, driftZ)
                        Matrix.scaleM(modelMatrix, 0, steamScale, steamScale * 1.15f, steamScale)
                        drawDynamicChunk(p3.smokePuff, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }
            }

            // Restore default opaque GL state
            GLES30.glUniform1f(shaders.uPbrAlpha, 1.0f)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        return DynamicStats(draws, tris, visibleNpcs)
    }

    /**
     * Renders a hierarchical articulated 3D soldier (torso -> head, shoulder-pivoted arms, optional fictional prop,
     * optional muzzle flash, optional mechanic toolbox, and hip-pivoted legs), or a 1-draw-call LOD stand-in.
     */
    private fun drawHumanoid(
        rig: HumanoidMeshSet,
        rifleProp: SectorRenderChunk,
        toolboxProp: SectorRenderChunk?,
        muzzleFlashProp: SectorRenderChunk?,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        pose: HumanoidPose,
        holdingWeapon: Boolean,
        stowedOnBack: Boolean,
        carryingToolbox: Boolean,
        shadowPass: Boolean,
        useLod: Boolean
    ): Pair<Int, Int> {
        var draws = 0
        var tris = 0

        if (useLod) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            return drawDynamicChunk(rig.lowDetailStandin, modelMatrix, shadowPass)
        }

        // Phase 05: Support natural supine lying/sleeping pose on barracks mattresses
        val isLying = abs(pose.bodyLayPitchDeg) > 0.5f
        val hipLocalY = 0.88f
        val pelvisLocalY = 0.90f

        // 1. Torso root transform
        Matrix.setIdentityM(torsoMatrix, 0)
        if (isLying) {
            // Pivot entire body horizontally right on top of the mattress (head toward pillow -Z, feet toward +Z)
            Matrix.translateM(torsoMatrix, 0, x, y + 0.14f + pose.pelvisOffsetY, z)
            Matrix.rotateM(torsoMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(torsoMatrix, 0, pose.bodyLayPitchDeg, 1f, 0f, 0f)
            Matrix.translateM(torsoMatrix, 0, 0f, 0.02f, 0f)
        } else {
            val pelvisY = y + pelvisLocalY + pose.pelvisOffsetY
            Matrix.translateM(torsoMatrix, 0, x, pelvisY, z)
            Matrix.rotateM(torsoMatrix, 0, yawDeg, 0f, 1f, 0f)
        }
        Matrix.rotateM(torsoMatrix, 0, pose.torsoPitchDeg, 1f, 0f, 0f)
        drawDynamicChunk(rig.torso, torsoMatrix, shadowPass).let { draws += it.first; tris += it.second }

        // 2. Head (child of torso at neck Y = +0.58m)
        System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
        Matrix.translateM(modelMatrix, 0, 0f, 0.58f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.headYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.headPitchDeg, 1f, 0f, 0f)
        drawDynamicChunk(rig.head, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        // 3. Left Arm (shoulder ball joint at X = -0.29, Y = +0.50)
        System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
        Matrix.translateM(modelMatrix, 0, -0.29f, 0.50f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.leftArmPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.leftArmRollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, 0.29f, 0f, 0f)
        drawDynamicChunk(rig.leftArm, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        // 4. Right Arm (shoulder ball joint at X = +0.29, Y = +0.50)
        System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
        Matrix.translateM(modelMatrix, 0, 0.29f, 0.50f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.rightArmPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, pose.rightArmRollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, -0.29f, 0f, 0f)
        drawDynamicChunk(rig.rightArm, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        // 4B. Optional Carried Red Mechanic Toolbox attached to Right Hand
        if (!shadowPass && carryingToolbox && toolboxProp != null) {
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0.38f, -0.02f, 0.08f)
            drawDynamicChunk(toolboxProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
        }

        // 5. Optional Fictional Visual Rifle Prop + Muzzle Flash
        if (!shadowPass && (holdingWeapon || stowedOnBack)) {
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            if (holdingWeapon) {
                Matrix.translateM(modelMatrix, 0, 0.14f, 0.28f, 0.38f)
                Matrix.rotateM(modelMatrix, 0, (pose.rightArmPitchDeg + 56f) * 0.45f, 1f, 0f, 0f)
                Matrix.rotateM(modelMatrix, 0, -10f, 0f, 1f, 0f)
                drawDynamicChunk(rifleProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                if (muzzleFlashProp != null) {
                    Matrix.translateM(modelMatrix, 0, 0f, 0.03f, 0.62f)
                    Matrix.rotateM(modelMatrix, 0, (elapsedSeconds * 780f) % 360f, 0f, 0f, 1f)
                    drawDynamicChunk(muzzleFlashProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                }
            } else {
                Matrix.translateM(modelMatrix, 0, 0.02f, 0.34f, -0.32f)
                Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, 48f, 0f, 0f, 1f)
                drawDynamicChunk(rifleProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }
        }

        // 6. Left & Right Legs (pivoting at hip; follows bodyLayPitchDeg when sleeping horizontally)
        Matrix.setIdentityM(modelMatrix, 0)
        if (isLying) {
            Matrix.translateM(modelMatrix, 0, x, y + 0.14f + pose.pelvisOffsetY, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pose.bodyLayPitchDeg, 1f, 0f, 0f)
        } else {
            val hipY = y + hipLocalY + pose.pelvisOffsetY
            Matrix.translateM(modelMatrix, 0, x, hipY, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        }
        Matrix.rotateM(modelMatrix, 0, pose.leftLegPitchDeg, 1f, 0f, 0f)
        drawDynamicChunk(rig.leftLeg, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        Matrix.setIdentityM(modelMatrix, 0)
        if (isLying) {
            Matrix.translateM(modelMatrix, 0, x, y + 0.14f + pose.pelvisOffsetY, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pose.bodyLayPitchDeg, 1f, 0f, 0f)
        } else {
            val hipY = y + hipLocalY + pose.pelvisOffsetY
            Matrix.translateM(modelMatrix, 0, x, hipY, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        }
        Matrix.rotateM(modelMatrix, 0, pose.rightLegPitchDeg, 1f, 0f, 0f)
        drawDynamicChunk(rig.rightLeg, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

        return draws to tris
    }

    companion object {
        private const val TAG = "MilitaryBaseRenderer"
    }
}
