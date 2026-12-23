package com.example.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import com.example.ui.AppLanguage
import com.example.world.AirfieldActivityManager
import com.example.world.AirfieldMeshes
import com.example.world.AirfieldZoneBuilder
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BuildingInteriorsBuilder
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.GateBarrierMeshes
import com.example.world.GateTrafficAndInspectionSystem
import com.example.world.IndustrialAndAirfieldExpansionBuilder
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.LogisticsFleetType
import com.example.world.LogisticsTrafficManager
import com.example.world.LogisticsVehicleState
import com.example.world.LunchRoutinePhase
import com.example.world.BaseMaintenanceEventsSystem
import com.example.world.BreakdownEventType
import com.example.world.CommandHqOperationsSystem
import com.example.world.CommandMeetingTopic
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DoorMotionType
import com.example.world.MaintenanceEventFrequency
import com.example.world.MaintenanceEventStatus
import com.example.world.NaturalSurroundingsBuilder
import com.example.world.NightSecuritySystem
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.WorldExpansionTownsBuilder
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
    private val appContext: Context? = null,
    val weatherController: DynamicWeatherController = DynamicWeatherController()
) : GLSurfaceView.Renderer {

    @Volatile var graphicsQuality = GraphicsQuality.HIGH
    @Volatile var advancedGraphics = AdvancedGraphicsSettings()
    @Volatile var timeOfDay = TimeOfDay.MORNING
    @Volatile var appLanguage = AppLanguage.ENGLISH
    @Volatile private var currentNightFactor = 0f
    @Volatile private var currentWeatherSample = weatherController.sample()
    @Volatile private var dynamicResScaleCurrent = 1.0f

    private val shaders = ShaderLibrary()
    private val textures = ProceduralTextures()
    private val cockpitAtlas = CockpitInstrumentAtlas()
    private val controlRoomScreens = ControlRoomScreenRenderer()
    private val signageSystem = BaseSignageSystem()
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
    val airfieldActivity = AirfieldActivityManager()
    val gateTraffic = GateTrafficAndInspectionSystem()
    val logisticsManager = LogisticsTrafficManager()
    val nightSecurity = NightSecuritySystem()
    val dailyLife = DailySoldierLifeCoordinator()
    val commandHqOps = CommandHqOperationsSystem()
    val maintenanceEvents = BaseMaintenanceEventsSystem()
    private var dynamicProps: DynamicPropMeshes? = null
    private var phase3Meshes: Phase3DynamicMeshes? = null
    private var airfieldMeshes: AirfieldMeshes? = null
    private var gateBarrierMeshes: GateBarrierMeshes? = null
    private var rainStreakMesh: SectorRenderChunk? = null
    private var dustSpeckMesh: SectorRenderChunk? = null
    private var industrialShutterMesh: SectorRenderChunk? = null
    private var reverseLightMesh: SectorRenderChunk? = null
    private var cameraFlashMesh: SectorRenderChunk? = null
    private val update12CommandLock = Any()
    private val pendingUpdate12Actions = ArrayDeque<() -> Unit>()

    fun enqueueSimulationAction(action: () -> Unit) {
        synchronized(update12CommandLock) {
            pendingUpdate12Actions.addLast(action)
        }
    }

    fun startCommandMeetingAsync(topic: CommandMeetingTopic) {
        enqueueSimulationAction { commandHqOps.startMeeting(topic, npcManager.soldiers) }
    }

    fun endCommandMeetingAsync() {
        enqueueSimulationAction { commandHqOps.endMeeting(npcManager.soldiers) }
    }

    fun triggerOfficialVisitAsync() {
        enqueueSimulationAction { commandHqOps.triggerOfficialVisit(worldTimeController.formattedClock24()) }
    }

    fun completeOfficialVisitAsync() {
        enqueueSimulationAction { commandHqOps.completeActiveVisit(worldTimeController.formattedClock24()) }
    }

    fun triggerMaintenanceBreakdownAsync(type: BreakdownEventType) {
        enqueueSimulationAction { maintenanceEvents.triggerBreakdown(type, worldTimeController.formattedClock24()) }
    }

    fun dispatchMaintenanceRepairAsync(eventId: String) {
        enqueueSimulationAction { maintenanceEvents.dispatchRepair(eventId) }
    }

    fun setMaintenanceAutoAsync(enabled: Boolean) {
        enqueueSimulationAction { maintenanceEvents.autoEventsEnabled = enabled }
    }

    fun setMaintenanceFreqAsync(freq: MaintenanceEventFrequency) {
        enqueueSimulationAction { maintenanceEvents.eventFrequency = freq }
    }

    /**
     * Update 16: Captures current centralized daily schedule & formation state for persistent save/load.
     */
    fun captureScheduleSnapshot(): ScheduleSaveSnapshot {
        val mf = npcManager.morningFormation
        return ScheduleSaveSnapshot(
            sequenceStateName = mf.sequentialState.name,
            dayIndex = mf.activeDayIndex,
            morningCompleted = mf.isMorningCompletedForCurrentDay,
            summonedUnitNames = mf.getActiveSummonedUnits().map { it.name }.toSet()
        )
    }

    /**
     * Update 16: Restores saved daily schedule & summoned unit state on the GL simulation thread
     * WITHOUT duplicating any of the 160 existing characters.
     */
    fun restoreScheduleSnapshotAsync(snapshot: ScheduleSaveSnapshot) {
        enqueueSimulationAction {
            val parsedState = com.example.world.SequentialFormationState.entries
                .firstOrNull { it.name == snapshot.sequenceStateName }
                ?: com.example.world.SequentialFormationState.INACTIVE
            npcManager.morningFormation.restoreScheduleSnapshot(
                dayIndex = snapshot.dayIndex,
                savedState = parsedState,
                morningCompleted = snapshot.morningCompleted,
                summonedUnitNames = snapshot.summonedUnitNames,
                soldiers = npcManager.soldiers
            )
        }
    }

    data class ScheduleSaveSnapshot(
        val sequenceStateName: String,
        val dayIndex: Int,
        val morningCompleted: Boolean,
        val summonedUnitNames: Set<String>
    )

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
    private val binnacleMatrix = FloatArray(16)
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
        airfieldMeshes?.release()
        gateBarrierMeshes?.release()
        rainStreakMesh?.release()
        dustSpeckMesh?.release()
        industrialShutterMesh?.release()
        reverseLightMesh?.release()
        cameraFlashMesh?.release()

        // 1. All 10 locked military base zones + Phase 09 Military Airfield (SEC-K)
        staticChunks.add(BaseCoreZonesBuilder.buildTerrainAndRoadsChunk())
        staticChunks.add(BaseCoreZonesBuilder.buildMainEntranceChunk(worldColliders))
        staticChunks.add(BaseCoreZonesBuilder.buildPerimeterChunk(worldColliders, enterableFloorZones))
        staticChunks.add(BaseCoreZonesBuilder.buildHqAndParadeChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildBarracksChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseSpecializedZonesBuilder.buildVehicleGarageChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildAirDefenseChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildMissileUnitChunk(worldColliders, interactiveDoors, enterableFloorZones, interactiveStations))
        staticChunks.add(BaseSpecializedZonesBuilder.buildTrainingAreaChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(AirfieldZoneBuilder.buildAirfieldChunk(worldColliders))
        staticChunks.add(LogisticsAndVegetationBuilder.buildSupplyStorageAndVegetationChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(LogisticsAndVegetationBuilder.buildDedicatedLogisticsComplexChunk(worldColliders, interactiveDoors, enterableFloorZones))
        staticChunks.add(BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(worldColliders, interactiveDoors, enterableFloorZones))

        // 1B. Update 11 Part 3 Additive Expansion: Enterable Weapons Factory, Missile Production & Storage,
        //     Tall Radio Tower + HQ Roof Antennas, and Expanded Airfield (Control Tower, Runway 09/27, Hangar, Aircraft)
        staticChunks.add(
            IndustrialAndAirfieldExpansionBuilder.buildIndustrialAndCommsChunk(
                colliders = worldColliders,
                doors = interactiveDoors,
                floorZones = enterableFloorZones,
                screenMounts = BuildingInteriorsBuilder.controlRoomMonitors
            )
        )
        staticChunks.add(
            IndustrialAndAirfieldExpansionBuilder.buildExpandedAirfieldChunk(
                colliders = worldColliders,
                doors = interactiveDoors,
                floorZones = enterableFloorZones,
                screenMounts = BuildingInteriorsBuilder.controlRoomMonitors
            )
        )

        // 1C. Update 11 Part 2 Bilingual Exterior Building Name Signs & Base Directional Signs
        signageSystem.init(appContext, appLanguage)
        signageSystem.getHardwareChunk()?.let { staticChunks.add(it) }

        // 1D. Update 12 + Update 15: Separated Training Aquatics & Gym + Connected Surrounding Fictional Towns & Regional Highways
        staticChunks.add(WorldExpansionTownsBuilder.buildTrainingAquaticsAndGymChunk(worldColliders, enterableFloorZones))
        staticChunks.addAll(WorldExpansionTownsBuilder.buildAllTownChunks(worldColliders))

        // Register all EnterableFloorZones (buildings, ramps, Parade Platform stairs, pool deck) for real NPC ground sampling!
        com.example.world.BaseNavigationGraph.registerFloorZones(enterableFloorZones)

        // 2. Natural Desert Mountain, Mesa, Rock & Arid Vegetation Surroundings outside perimeter
        staticChunks.addAll(NaturalSurroundingsBuilder.buildAllQuadrants())

        // 3. Dynamic Soldier Rigs, Fictional Weapon Prop, Door Leaves, Radar, Flags & Phase 03/09 Meshes
        dynamicProps = DynamicPropsBuilder.buildAll()
        phase3Meshes = VehicleMeshesBuilder.buildAll()
        airfieldMeshes = AirfieldActivityManager.buildMeshes()
        gateBarrierMeshes = gateTraffic.buildBarrierMeshes()
        rainStreakMesh = MeshBuilder("fx_weather_rain_streak").apply {
            addBox(0f, -0.36f, 0f, 0.016f, 0.72f, 0.016f, MaterialType.EMISSIVE_LIGHT, 0.78f, 0.86f, 0.94f, 0f, 1f, skipBottom = false)
        }.buildAndUpload()
        dustSpeckMesh = MeshBuilder("fx_weather_dust_speck").apply {
            addBox(0f, -0.06f, 0f, 0.22f, 0.12f, 0.22f, MaterialType.TERRAIN_GROUND, 0.78f, 0.66f, 0.46f, 0f, 1f, skipBottom = false)
        }.buildAndUpload()
        industrialShutterMesh = MeshBuilder("u12_industrial_rollup_shutter").apply {
            addBox(0f, 0f, 0f, 1.0f, 1.0f, 0.16f, MaterialType.METAL_PAINTED, 0.46f, 0.49f, 0.52f, 0f, 2f, skipBottom = false)
            // Subtle yellow-black industrial safety bottom rail
            addBox(0f, 0.0f, 0.01f, 1.0f, 0.09f, 0.18f, MaterialType.MARKING_PAINT, 0.92f, 0.74f, 0.14f, 0f, 2f, skipBottom = false)
        }.buildAndUpload()
        reverseLightMesh = MeshBuilder("u12_vehicle_reverse_lights").apply {
            addBox(-0.68f, 0.95f, -0.04f, 0.26f, 0.16f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.98f, 0.92f, 0f, 1f, skipBottom = false)
            addBox(0.68f, 0.95f, -0.04f, 0.26f, 0.16f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.98f, 0.92f, 0f, 1f, skipBottom = false)
        }.buildAndUpload()
        cameraFlashMesh = MeshBuilder("u12_photographer_flash").apply {
            addBox(0f, 0f, 0f, 0.45f, 0.45f, 0.45f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.99f, 0.95f, 0f, 1f, skipBottom = false)
        }.buildAndUpload()

        // 3B. Phase 07 + Update 11 Dynamic 3D Control Room & Facility Information Screens
        controlRoomScreens.init(appContext, BuildingInteriorsBuilder.controlRoomMonitors)

        // 4. Populate all 9 Drivable Military Vehicles (6 Upgraded + 3 Tracked Tanks) + Living Base Personnel
        vehicleManager.populateFleet()
        appContext?.let { ctx ->
            for (v in vehicleManager.vehicles) {
                v.applySeatAdjustment(SeatPositionPreferences.load(ctx, v.id))
            }
            controller.onSeatOffsetSaved = { vehicleId, adj ->
                SeatPositionPreferences.save(ctx, vehicleId, adj)
            }
        }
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
        if (skyVao != 0) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(skyVao), 0)
            skyVao = 0
        }
        if (skyVbo != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(skyVbo), 0)
            skyVbo = 0
        }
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

    private fun rebuildShadowMap(requestedSize: Int) {
        val size = requestedSize.coerceIn(256, 2048)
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

        var status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            // Fallback to 16-bit depth texture for virtual/software GLES 3.0 drivers
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT16,
                size, size, 0, GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_SHORT, null
            )
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
            status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        }
        if (status == GLES30.GL_FRAMEBUFFER_COMPLETE) {
            shadowFboValid = true
        } else {
            Log.w(TAG, "Shadow FBO incomplete (status=$status), falling back to non-shadow PBR")
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (shaders.pbrProgram == 0 || shaders.skyProgram == 0) return
        val now = SystemClock.elapsedRealtimeNanos()
        val rawRealDt = ((now - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.50f)
        val dt = rawRealDt.coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedSeconds += dt

        val quality = graphicsQuality
        val advGfx = advancedGraphics
        // Update 13: Exact 30-minute real-world Day/Night cycle (15m day + 15m night) using unscaled real elapsed seconds
        worldTimeController.update(rawRealDt)
        weatherController.update(dt)
        val weatherSample = weatherController.sample()
        currentWeatherSample = weatherSample
        val rawLighting = worldTimeController.sampleLighting()
        val lighting = weatherController.modulateLighting(rawLighting)
        timeOfDay = worldTimeController.nearestPreset()
        currentNightFactor = lighting.nightFactor
        val isNightRoutine = lighting.isNightRoutineWindow
        val isLunchRoutine = lighting.isLunchRoutineWindow
        val isMorningFormation = lighting.isMorningFormationWindow

        val targetShadowSize = advGfx.shadowMapSize
        if (advGfx.shadowsEnabled && targetShadowSize != currentShadowSize) {
            rebuildShadowMap(targetShadowSize)
        }
        // Adaptive LOD scale when dynamic resolution is active and frame time rises above target budget
        val targetFrameSec = 1f / advGfx.targetFps.coerceIn(30, 120).toFloat()
        if (advGfx.dynamicResolution) {
            val pressure = if (dt > targetFrameSec * 1.18f) -0.02f else if (dt < targetFrameSec * 0.90f) 0.01f else 0f
            dynamicResScaleCurrent = (dynamicResScaleCurrent + pressure).coerceIn(0.68f, advGfx.resolutionScale)
        } else {
            dynamicResScaleCurrent = advGfx.resolutionScale
        }

        // 1. Update Animated Doors (with proximity auto-open for industrial factory doors + auto-close after passage)
        val allLogistics = logisticsManager.allRenderableVehicles()
        for (door in interactiveDoors) {
            if (door.motionType == DoorMotionType.INDUSTRIAL_ROLLUP) {
                val playerNear = door.distanceTo(controller.playerX, controller.playerZ) < 5.2f
                val vehNear = allLogistics.any { door.distanceTo(it.x, it.z) < 7.8f } ||
                    vehicleManager.vehicles.any { door.distanceTo(it.x, it.z) < 7.2f }
                val npcNear = npcManager.soldiers.any { door.distanceTo(it.x, it.z) < 4.2f }
                if (playerNear || vehNear || npcNear) {
                    door.requestPassageOpen(holdSec = 3.2f)
                }
            }
            door.update(dt)
        }
        val clockLabel = worldTimeController.formattedClock24()
        // Drain any UI-triggered Update 12 Commander actions on GL thread
        while (true) {
            val act = synchronized(update12CommandLock) {
                if (pendingUpdate12Actions.isNotEmpty()) pendingUpdate12Actions.removeFirst() else null
            } ?: break
            act()
        }
        airfieldActivity.update(dt)
        logisticsManager.update(
            dt = dt,
            playerX = controller.playerX,
            playerZ = controller.playerZ,
            playerVehicles = vehicleManager.vehicles,
            worldTimeHours = worldTimeController.worldTimeHours,
            staticColliders = worldColliders
        )
        nightSecurity.update(dt, lighting.nightFactor, worldTimeController.worldTimeHours)
        commandHqOps.update(dt, npcManager.soldiers, clockLabel)
        maintenanceEvents.update(dt, clockLabel)
        gateTraffic.update(
            dt = dt,
            clockLabel = clockLabel,
            playerX = controller.playerX,
            playerZ = controller.playerZ,
            drivableVehicles = vehicleManager.vehicles,
            logisticsEntryBusy = logisticsManager.hasVehicleNearEntryGate(),
            logisticsExitBusy = logisticsManager.hasVehicleNearExitGate(),
            worldTimeHours = worldTimeController.worldTimeHours
        )

        // Process pending Phase 09 Commander / Vehicle Troop Transport / Gate Inspection / Formation orders on GL thread
        if (controller.pendingApproveGate) {
            if (gateTraffic.approvePendingInspection(clockLabel)) audioEngine.playConsoleBeep()
            controller.pendingApproveGate = false
        }
        if (controller.pendingDenyGate) {
            if (gateTraffic.denyPendingInspection(clockLabel)) audioEngine.playConsoleBeep()
            controller.pendingDenyGate = false
        }
        if (controller.pendingTriggerFormation) {
            npcManager.morningFormation.triggerManualFormation()
            audioEngine.playNotificationChime()
            controller.pendingTriggerFormation = false
        }
        if (controller.pendingInspectFormation) {
            if (npcManager.morningFormation.performCommanderInspection()) audioEngine.playSaluteSnap()
            controller.pendingInspectFormation = false
        }
        if (controller.pendingLoadTroops) {
            controller.activeVehicle?.let { activeVeh ->
                if (npcManager.troopTransport.requestLoadNearbyTroops(activeVeh, npcManager.soldiers) > 0) {
                    audioEngine.playNotificationChime()
                }
            }
            controller.pendingLoadTroops = false
        }
        if (controller.pendingDismountTroops) {
            controller.activeVehicle?.let { activeVeh ->
                if (npcManager.troopTransport.requestDismountTroops(activeVeh, npcManager.soldiers) > 0) {
                    audioEngine.playConsoleBeep()
                }
            }
            controller.pendingDismountTroops = false
        }

        // Update 11 Part 1: Process dedicated Commander Unit Summon / Dismiss commands on GL thread
        controller.consumeUnitCommands(
            onSummonUnits = { units ->
                npcManager.morningFormation.summonUnits(units, npcManager.soldiers)
                audioEngine.playNotificationChime()
            },
            onSummonAll = {
                npcManager.morningFormation.summonAllUnits(npcManager.soldiers)
                audioEngine.playNotificationChime()
            },
            onDismissUnits = { units ->
                for (u in units) {
                    npcManager.morningFormation.dismissUnit(u, npcManager.soldiers)
                }
                audioEngine.playConsoleBeep()
            },
            onDismissAll = {
                npcManager.morningFormation.dismissAllUnits(npcManager.soldiers)
                audioEngine.playConsoleBeep()
            }
        )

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
        val isMenuMode = controller.isMainMenuActive || controller.isIntroCinematicActive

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
            isMorningFormationWindow = isMorningFormation,
            gateTraffic = gateTraffic,
            isMainMenuMode = isMenuMode,
            focusCamX = controller.camTargetX,
            focusCamZ = controller.camTargetZ,
            worldTimeHours = worldTimeController.worldTimeHours,
            gameMinutesPerRealSecond = worldTimeController.gameMinutesPerRealSecond,
            dailyLife = dailyLife,
            onSaluteSound = { audioEngine.playSaluteSnap() }
        )
        dailyLife.update(
            dt = dt,
            worldTimeHours = worldTimeController.worldTimeHours,
            soldiers = npcManager.soldiers,
            staticColliders = worldColliders,
            doors = interactiveDoors,
            vehicles = vehicleManager.vehicles
        )

        // Positional ambient audio factors: calm outdoor base breeze/crickets in Main Menu; full positional audio in Gameplay
        val inCockpit = !isMenuMode && (controller.activeVehicle != null && controller.vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR)
        val heliAudioFactor = airfieldActivity.rotorAudioFactorForListener(
            if (isMenuMode) controller.camPosX else controller.playerX,
            if (isMenuMode) controller.camPosZ else controller.playerZ
        )
        audioEngine.setPhase09WeatherAndAirfield(
            rainFactor = weatherSample.rainIntensity,
            windFactor = weatherSample.windStrength,
            dustFactor = weatherSample.dustIntensity,
            heliFactor = if (isMenuMode) heliAudioFactor * 0.45f else heliAudioFactor
        )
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
        audioEngine.setPhase10Atmosphere(
            logisticsLoading = if (!isMenuMode && logisticsManager.anyLoadingActivityNearPlayer) 0.72f else 0f,
            nightSecurity = if (nightSecurity.isNightSecurityActive) nightSecurity.spotlightIntensity * 0.65f else 0f
        )
        audioEngine.setBugleCallActive(
            active = !isMenuMode && npcManager.morningBugler.isBugleSoundPlaying
        )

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
        if (!Matrix.invertM(invViewProjMatrix, 0, viewProjMatrix, 0)) {
            Matrix.setIdentityM(invViewProjMatrix, 0)
        }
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
        val useShadows = advGfx.shadowsEnabled && shadowFboValid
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
                    if (mesh.lodTier == LodTier.DETAIL && !advGfx.pcfShadows) continue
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
        GLES30.glUniform3f(shaders.uSkyMoonDir, lighting.moonDir[0], lighting.moonDir[1], lighting.moonDir[2])
        GLES30.glUniform1f(shaders.uSkyNightFactor, lighting.nightFactor)
        GLES30.glUniform1f(shaders.uSkyCloudCover, weatherSample.cloudCover)
        GLES30.glUniform1f(shaders.uSkyWindStrength, weatherSample.windStrength)
        GLES30.glUniform1f(shaders.uSkyDustIntensity, weatherSample.dustIntensity)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        // 6. PBR World Geometry Pass (Continuous 24h Atmosphere, Dynamic Weather Wetness, Shadows & Night Lighting)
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
        GLES30.glUniform1f(shaders.uPbrRainWetness, weatherSample.rainWetness)
        GLES30.glUniform1f(shaders.uPbrTime, elapsedSeconds)
        GLES30.glUniform1f(shaders.uPbrWindStrength, weatherSample.windStrength)
        GLES30.glUniform1f(shaders.uPbrPuddleCoverage, weatherSample.puddleCoverage)
        GLES30.glUniform1f(shaders.uPbrCloudShadow, weatherSample.cloudShadowFactor)
        GLES30.glUniform1f(shaders.uPbrBuildingLightMult, maintenanceEvents.buildingLightMultiplier)
        GLES30.glUniform1f(shaders.uPbrEmergencyAmber, if (maintenanceEvents.emergencyLightingActive) 1.0f else 0.0f)
        GLES30.glUniform1i(shaders.uPbrWindSwayEnabled, 0)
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

        // Phase 10: Real-Time Sweeping Night Security Spotlight Illumination (up to 2 nearest active watchtower/HQ/Gate beams)
        val nearestSpots = nightSecurity.getNearestActiveSpotlights(
            refX = if (isMenuMode) controller.camTargetX else controller.playerX,
            refZ = if (isMenuMode) controller.camTargetZ else controller.playerZ,
            maxCount = 2
        )
        if (nearestSpots.isNotEmpty() && nightSecurity.isNightSecurityActive && nightSecurity.spotlightIntensity > 0.01f) {
            val s0 = nearestSpots[0]
            val s1 = nearestSpots.getOrNull(1) ?: s0
            GLES30.glUniform1i(shaders.uPbrSecSpotActive, nearestSpots.size.coerceAtMost(2))
            GLES30.glUniform3f(shaders.uPbrSecSpotPos0, s0.mountX, s0.mountY, s0.mountZ)
            GLES30.glUniform3f(shaders.uPbrSecSpotDir0, s0.dirX, s0.dirY, s0.dirZ)
            GLES30.glUniform3f(shaders.uPbrSecSpotPos1, s1.mountX, s1.mountY, s1.mountZ)
            GLES30.glUniform3f(shaders.uPbrSecSpotDir1, s1.dirX, s1.dirY, s1.dirZ)
            GLES30.glUniform1f(shaders.uPbrSecSpotIntensity, nightSecurity.spotlightIntensity * 2.45f)
        } else {
            GLES30.glUniform1i(shaders.uPbrSecSpotActive, 0)
            GLES30.glUniform1f(shaders.uPbrSecSpotIntensity, 0f)
        }

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(shaders.uPbrShadowMap, 1)
        GLES30.glUniform1i(shaders.uPbrAlbedoTex, 0)

        GLES30.glUniformMatrix4fv(shaders.uPbrModel, 1, false, identityMatrix, 0)
        GLES30.glUniformMatrix4fv(shaders.uPbrMvp, 1, false, viewProjMatrix, 0)

        val effDrawDist = advGfx.maxDrawDistance * (0.85f + 0.15f * dynamicResScaleCurrent)
        val effDetailDist = advGfx.detailLodDistance * (0.78f + 0.22f * dynamicResScaleCurrent)
        val maxDistSq = effDrawDist * effDrawDist
        val detailDistSq = effDetailDist * effDetailDist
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
                    speedKmh = v.speedKmh(),
                    isTracked = v.category.isTracked,
                    passengerCount = npcManager.troopTransport.passengerCountFor(v.id),
                    passengerCapacity = v.category.passengerCapacity
                )
            }
            val wSettings = weatherController.snapshotSettings()
            val nearGate = hypot(controller.playerX, controller.playerZ - GateTrafficAndInspectionSystem.GATE_Z) < 28f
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
                    },
                    autoTimeEnabled = worldTimeController.autoProgressionEnabled,
                    weatherEnabled = wSettings.dynamicWeatherEnabled,
                    weatherAutoChanges = wSettings.autoWeatherChanges,
                    weatherCondition = weatherSample.activeCondition,
                    weatherIntensity = wSettings.weatherIntensity,
                    formationPhase = npcManager.morningFormation.phase,
                    formationPresentCount = npcManager.morningFormation.presentCount,
                    formationExpectedCount = npcManager.morningFormation.expectedCount,
                    formationCommanderInspected = npcManager.morningFormation.commanderInspected,
                    formationAnnouncementEn = npcManager.morningFormation.currentAnnouncement(false),
                    formationAnnouncementAr = npcManager.morningFormation.currentAnnouncement(true),
                    airfieldHeliPhase = airfieldActivity.heliPhase,
                    airfieldHeliAirborne = airfieldActivity.isHelicopterAirborne(),
                    airfieldFlightsCompleted = airfieldActivity.totalFlightsLogged,
                    activeVehicleId = actVeh?.id,
                    activeVehicleSeatForeAft = actVeh?.seatForeAftOffset ?: 0f,
                    activeVehicleSeatHeight = actVeh?.seatHeightOffset ?: 0f,
                    activeVehiclePassengerCount = actVeh?.let { npcManager.troopTransport.passengerCountFor(it.id) } ?: 0,
                    activeVehiclePassengerCapacity = actVeh?.category?.passengerCapacity ?: 0,
                    totalBoardedTroops = npcManager.troopTransport.totalBoardedTroops(),
                    gateIncomingQueue = gateTraffic.incomingQueueCount(),
                    gateOutgoingQueue = gateTraffic.outgoingQueueCount(),
                    gateApprovedCount = gateTraffic.totalApprovedCount,
                    gateDeniedCount = gateTraffic.totalDeniedCount,
                    gateOutgoingTotalCount = gateTraffic.totalOutgoingCount,
                    pendingGateInspection = gateTraffic.pendingInspection,
                    recentIncomingGateLogs = gateTraffic.recentIncomingLogs(),
                    recentOutgoingGateLogs = gateTraffic.recentOutgoingLogs(),
                    nearMainGateCheckpoint = nearGate,
                    selectedMissileCompartmentCount = controller.selectedMissileCompartmentCount,
                    activeMissileCompartmentIndex = controller.activeMissileCompartmentIndex,
                    launchSupportLiftY = controller.launchSupportLiftY,
                    logisticsTotalVehicles = logisticsManager.vehicles.size,
                    logisticsSupplyActive = logisticsManager.activeMovingCount(LogisticsFleetType.SUPPLY_FOOD),
                    logisticsTroopActive = logisticsManager.activeMovingCount(LogisticsFleetType.SOLDIER_TRANSPORT),
                    logisticsEquipActive = logisticsManager.activeMovingCount(LogisticsFleetType.EQUIPMENT_SUPPLY),
                    logisticsDeliveriesCompleted = logisticsManager.totalDeliveriesCompleted,
                    nightSpotlightsActive = nightSecurity.isNightSecurityActive,
                    activeSpotlightCount = nightSecurity.activeSpotlightCount(),
                    unitSummonSummaries = npcManager.morningFormation.getUnitSummariesSnapshot(npcManager.soldiers),
                    autoDismissCountdownSec = kotlin.math.ceil(npcManager.morningFormation.autoDismissRemainingSec.toDouble()).toInt().coerceAtLeast(0),
                    isAutoDismissRunning = npcManager.morningFormation.isAutoDismissCountdownRunning,
                    onParadePlatform = controller.onParadePlatform,
                    selectedMissileVehicleIndex = controller.selectedMissileVehicleIndex,
                    selectedSingleCompartment = controller.selectedSingleCompartment,
                    isSingleCompartmentMode = controller.isSingleCompartmentMode,
                    trafficRecoveryCount = logisticsManager.totalTrafficRecoveries,
                    missileTransferShuttleTrips = logisticsManager.missileTransferShuttles.sumOf { it.tripsCompleted },
                    currentTownNameEn = WorldExpansionTownsBuilder.nearestTownName(controller.playerX, controller.playerZ, isArabic = false),
                    currentTownNameAr = WorldExpansionTownsBuilder.nearestTownName(controller.playerX, controller.playerZ, isArabic = true),
                    dailyRoutinePhase = dailyLife.currentPhase,
                    trainingGroupStatuses = dailyLife.getTrainingGroupStatuses(),
                    commandHqStatus = commandHqOps.snapshot(),
                    maintenanceStatus = maintenanceEvents.snapshot(),
                    rainIntensityScale = wSettings.rainIntensityScale,
                    windIntensityScale = wSettings.windIntensityScale,
                    reverseManeuversCompleted = logisticsManager.allRenderableVehicles().sumOf { it.reverseManeuversCompleted }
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
        GLES30.glUniform1i(shaders.uPbrWindSwayEnabled, if (mat == MaterialType.FOLIAGE) 1 else 0)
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

        // A. Articulated Third-Person Player (hidden in first-person cockpit, inside enclosed armored tanks/APC, & during menu/intro)
        val isMenuMode = controller.isMainMenuActive || controller.isIntroCinematicActive
        val inCockpit = !isMenuMode && (controller.activeVehicle != null && controller.vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR)
        val enclosedInArmor = controller.activeVehicle?.category?.driverEnclosedInArmor == true
        if (!isMenuMode && !enclosedInArmor && (!inCockpit || shadowPass)) {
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
        val advGfx = advancedGraphics
        val npcMaxDist = advGfx.viewDistance.npcDrawDist * (0.85f + 0.15f * dynamicResScaleCurrent)
        val baseLodDist = when (advGfx.viewDistance) {
            ViewDistanceSetting.NEAR -> 44f
            ViewDistanceSetting.MEDIUM -> 62f
            ViewDistanceSetting.FAR -> 78f
            ViewDistanceSetting.ULTRA -> 96f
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

        // B1A. Update 15 Part 1: Subordinate Commander NPC on Central Parade Platform (180s speech & stair descent)
        if (npcManager.morningFormation.isSubordinateCommanderVisible()) {
            val subCmd = npcManager.morningFormation.subordinateCommanderNpc
            val subRig = props.soldierRigs[subCmd.appearance] ?: props.soldierRigs[SoldierAppearance.LEADER_OFFICER] ?: props.playerRig
            drawHumanoid(
                rig = subRig,
                rifleProp = props.fictionalRifleProp,
                toolboxProp = null,
                muzzleFlashProp = null,
                x = subCmd.x,
                y = subCmd.y,
                z = subCmd.z,
                yawDeg = subCmd.yawDeg,
                pose = subCmd.pose,
                holdingWeapon = false,
                stowedOnBack = false,
                carryingToolbox = false,
                shadowPass = shadowPass,
                useLod = false
            ).let { draws += it.first; tris += it.second }
        }

        // B1A-2. Dedicated Morning Military Bugler NPC with 3D Brass Bugle Prop (zero duplicates, separate from 160 personnel)
        if (npcManager.morningBugler.isVisible()) {
            val bugler = npcManager.morningBugler.buglerNpc
            val buglerRig = props.soldierRigs[bugler.appearance] ?: props.soldierRigs[SoldierAppearance.ADMIN_OFFICER] ?: props.playerRig
            drawHumanoid(
                rig = buglerRig,
                rifleProp = props.fictionalRifleProp,
                toolboxProp = null,
                muzzleFlashProp = null,
                x = bugler.x,
                y = bugler.y,
                z = bugler.z,
                yawDeg = bugler.yawDeg,
                pose = bugler.pose,
                holdingWeapon = false,
                stowedOnBack = false,
                carryingToolbox = false,
                shadowPass = shadowPass,
                useLod = false,
                bugleProp = props.brassBugleProp,
                holdingBugleAtLips = npcManager.morningBugler.holdingBugleAtLips,
                carryingBugleAtSide = npcManager.morningBugler.carryingBugleAtSide
            ).let { draws += it.first; tris += it.second }
        }

        // B1A-3. Part 9: Dedicated Watchtower Heavy Machine Gun (HMG) Guards on ALL Perimeter & Expanded Watchtowers
        //        Kept strictly separate from npcManager.soldiers (preserves exact 160 organized unit personnel with zero duplicates!)
        val wtGuardRig = props.soldierRigs[SoldierAppearance.UNIT_NIGHT_SECURITY]
            ?: props.soldierRigs[SoldierAppearance.GUARD_HEAVY]
            ?: props.playerRig
        val wtGuardPose = HumanoidPose()
        val allWatchtowerSpecs = com.example.world.ArchitecturalModules.PERIMETER_WATCHTOWERS +
            com.example.world.BaseExpansionAndMosqueBuilder.EXPANDED_WATCHTOWERS.mapIndexed { i, (tx, tz) ->
                com.example.world.ArchitecturalModules.WatchtowerSpec(
                    id = "wt_exp_$i",
                    cx = tx,
                    cz = tz,
                    yawDeg = if (tz < 0f) 180f else 0f
                )
            }
        for ((idx, wtSpec) in allWatchtowerSpecs.withIndex()) {
            val (gx, gz) = wtSpec.guardWorldPos
            val distSq = (gx - controller.camPosX) * (gx - controller.camPosX) + (gz - controller.camPosZ) * (gz - controller.camPosZ)
            if (distSq > 220f * 220f) continue
            HumanoidPose.setMountedMachineGunGuard(wtGuardPose, elapsedSeconds, idx * 0.85f)
            drawHumanoid(
                rig = wtGuardRig,
                rifleProp = props.fictionalRifleProp,
                toolboxProp = null,
                muzzleFlashProp = null,
                x = gx,
                y = wtSpec.deckY,
                z = gz,
                yawDeg = wtSpec.yawDeg,
                pose = wtGuardPose,
                holdingWeapon = false,
                stowedOnBack = true,
                carryingToolbox = false,
                shadowPass = shadowPass,
                useLod = distSq > 95f * 95f
            ).let { draws += it.first; tris += it.second }
        }

        // B1B. Update 12 Dynamic 3D Humanoids: Official Visitor + Escort + 3 Media Photographers + Active Maintenance Techs
        val officerRig = props.soldierRigs[SoldierAppearance.ADMIN_OFFICER] ?: props.playerRig
        val escortRig = props.soldierRigs[SoldierAppearance.LEADER_OFFICER] ?: officerRig
        val techRig = props.soldierRigs[SoldierAppearance.MAINTENANCE_TECH] ?: props.playerRig
        val mediaRig = props.soldierRigs[SoldierAppearance.AIR_DEFENSE_UNIT] ?: props.playerRig
        val tempPose = HumanoidPose()
        if (commandHqOps.activeVisitor != null) {
            HumanoidPose.setIdle(tempPose, elapsedSeconds, 1.3f, holdingWeapon = false)
            drawHumanoid(officerRig, props.fictionalRifleProp, null, null, commandHqOps.visitorX, 0f, commandHqOps.visitorZ, commandHqOps.visitorYawDeg, tempPose, false, false, false, shadowPass, useLod = false)
                .let { draws += it.first; tris += it.second }
            drawHumanoid(escortRig, props.fictionalRifleProp, null, null, commandHqOps.escortX, 0f, commandHqOps.escortZ, commandHqOps.escortYawDeg, tempPose, false, false, false, shadowPass, useLod = false)
                .let { draws += it.first; tris += it.second }
            for (photo in commandHqOps.photographers) {
                tempPose.leftArmPitchDeg = -64f
                tempPose.rightArmPitchDeg = -68f
                tempPose.leftArmRollDeg = 14f
                tempPose.rightArmRollDeg = -14f
                drawHumanoid(mediaRig, props.fictionalRifleProp, null, null, photo.x, 0f, photo.z, photo.yawDeg, tempPose, false, false, false, shadowPass, useLod = false)
                    .let { draws += it.first; tris += it.second }
            }
        }
        val activeMaint = maintenanceEvents.snapshot().activeEvents
        for (ev in activeMaint) {
            if (ev.status == MaintenanceEventStatus.TECH_DISPATCHED || ev.status == MaintenanceEventStatus.REPAIRING) {
                HumanoidPose.setIdle(tempPose, elapsedSeconds * 1.5f, 2.7f, holdingWeapon = false)
                if (ev.status == MaintenanceEventStatus.REPAIRING) {
                    tempPose.torsoPitchDeg = 18f
                    tempPose.rightArmPitchDeg = -54f + sin(elapsedSeconds * 5.2f) * 14f
                    tempPose.leftArmPitchDeg = -46f
                }
                drawHumanoid(techRig, props.fictionalRifleProp, p3?.mechanicToolbox, null, ev.techX, 0f, ev.techZ, ev.techYawDeg, tempPose, false, false, carryingToolbox = true, shadowPass, useLod = false)
                    .let { draws += it.first; tris += it.second }
            }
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

                // Vehicle transform with smooth suspension heave, pitch (accel/brake) and body roll (turning)
                Matrix.setIdentityM(vehicleMatrix, 0)
                Matrix.translateM(vehicleMatrix, 0, veh.x, veh.suspensionHeaveY, veh.z)
                Matrix.rotateM(vehicleMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(vehicleMatrix, 0, veh.suspensionPitchDeg, 1f, 0f, 0f)
                Matrix.rotateM(vehicleMatrix, 0, veh.suspensionRollDeg, 0f, 0f, 1f)

                if (isCockpitVeh && !shadowPass) {
                    // Render detailed 3D interior cabin (mirrors, pedals, A-pillars, hood)
                    drawDynamicChunk(meshSet.cockpitInterior, vehicleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }

                    // Phase 10: Ergonomic 15-degree tilted physical 3D dashboard binnacle & cluster transform!
                    val dxBase = veh.category.seatLocalX
                    val dyBase = veh.category.seatLocalY + CockpitDashboardLayout.BINNACLE_Y_OFFSET
                    val dzBinnacle = veh.category.seatLocalZ + CockpitDashboardLayout.BINNACLE_Z_OFFSET
                    System.arraycopy(vehicleMatrix, 0, binnacleMatrix, 0, 16)
                    Matrix.translateM(binnacleMatrix, 0, dxBase, dyBase, dzBinnacle)
                    Matrix.rotateM(binnacleMatrix, 0, CockpitDashboardLayout.DASHBOARD_TILT_DEG, 1f, 0f, 0f)
                    drawDynamicChunk(meshSet.dashboardBinnacle, binnacleMatrix, shadowPass = false).let { draws += it.first; tris += it.second }

                    // Phase 09+10: Render the ACTUAL movable 3D Driver Seat mesh shifted by per-vehicle seat offsets!
                    System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                    Matrix.translateM(
                        modelMatrix, 0,
                        veh.category.seatLocalX,
                        veh.category.seatLocalY + veh.seatHeightOffset,
                        veh.category.seatLocalZ + veh.seatForeAftOffset
                    )
                    drawDynamicChunk(meshSet.driverSeat, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }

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

                    // Phase 07+10: High-Resolution Physical 3D Dashboard Dial Faces + Needles + LEDs aligned cleanly inside tilted binnacle!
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
                            zLocalOff: Float = CockpitDashboardLayout.DIAL_FACE_Z_FRONT,
                            emissive: Float = dialEmissive
                        ) {
                            System.arraycopy(binnacleMatrix, 0, modelMatrix, 0, 16)
                            Matrix.translateM(modelMatrix, 0, localXOff, localYOff, zLocalOff)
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

                        // Center Console Ruggedized Military Radio Panel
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
                        val sweepDeg = -130f + f * 260f
                        System.arraycopy(binnacleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, localXOff, localYOff, CockpitDashboardLayout.NEEDLE_Z_FRONT)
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
                        System.arraycopy(binnacleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, localXOff, localYOff, CockpitDashboardLayout.LED_Z_FRONT)
                        Matrix.scaleM(modelMatrix, 0, scaleX, scaleY, 1.0f)
                        drawDynamicChunk(ledChunk, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }

                    // 5 Smoothly Damped Real Rotating 3D Needles
                    drawPhysicalDialNeedle(CockpitDashboardLayout.SPEEDO_DX, CockpitDashboardLayout.SPEEDO_DY, veh.smoothSpeedFrac, CockpitDashboardLayout.SPEEDO_RADIUS * 0.80f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.RPM_DX, CockpitDashboardLayout.RPM_DY, veh.smoothRpmFrac, CockpitDashboardLayout.RPM_RADIUS * 0.80f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.FUEL_DX, CockpitDashboardLayout.FUEL_DY, veh.smoothFuelFrac, CockpitDashboardLayout.FUEL_RADIUS * 0.78f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.TEMP_DX, CockpitDashboardLayout.TEMP_DY, veh.smoothTempFrac, CockpitDashboardLayout.TEMP_RADIUS * 0.78f)
                    drawPhysicalDialNeedle(CockpitDashboardLayout.BATT_DX, CockpitDashboardLayout.BATT_DY, veh.smoothBattFrac, CockpitDashboardLayout.BATT_RADIUS * 0.78f)

                    // Top Physical Indicator Row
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

                    // Active Gear Illuminated Physical Indicator Pip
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

                // Render each individually mounted wheel / differential tank road wheel + animated moving tank track pads!
                if (!isCockpitVeh || shadowPass) {
                    for (wm in veh.wheelMounts) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, veh.x, 0f, veh.z)
                        Matrix.rotateM(modelMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                        Matrix.translateM(modelMatrix, 0, wm.localX, wm.localY, wm.localZ)
                        if (wm.isSteerable) {
                            Matrix.rotateM(modelMatrix, 0, veh.steerAngleDeg, 0f, 1f, 0f)
                        }
                        val spinDeg = if (veh.category.isTracked) {
                            if (wm.localX >= 0f) veh.leftWheelSpinDeg else veh.rightWheelSpinDeg
                        } else {
                            veh.wheelSpinDeg
                        }
                        Matrix.rotateM(modelMatrix, 0, spinDeg, 1f, 0f, 0f)
                        drawDynamicChunk(meshSet.wheel, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                    }

                    // Phase 10: Animated Moving Tank Track Pads cycling smoothly around left & right track runs!
                    if (veh.category.isTracked && !shadowPass && dx * dx + dz * dz < 110f * 110f) {
                        val trackHalfL = veh.category.halfLength * 0.80f
                        val trackSpan = trackHalfL * 2f
                        val trackX = veh.category.halfWidth - 0.30f
                        val topY = veh.category.wheelRadius * 2f + 0.10f
                        val padSpacing = 0.68f
                        val padCount = (trackSpan / padSpacing).toInt().coerceIn(5, 10)
                        for (side in intArrayOf(-1, 1)) {
                            val travel = if (side > 0) veh.leftTrackTravelM else veh.rightTrackTravelM
                            val phaseOff = ((travel % padSpacing) + padSpacing) % padSpacing
                            for (p in 0 until padCount) {
                                val zTop = -trackHalfL + ((p * padSpacing + phaseOff) % trackSpan)
                                Matrix.setIdentityM(modelMatrix, 0)
                                Matrix.translateM(modelMatrix, 0, veh.x, 0f, veh.z)
                                Matrix.rotateM(modelMatrix, 0, veh.yawDeg, 0f, 1f, 0f)
                                Matrix.translateM(modelMatrix, 0, side * trackX, topY, zTop)
                                drawDynamicChunk(p3.tankTrackPad, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                            }
                        }
                    }
                }
            }
        }

        // D. Interactive Doors (Swinging Double Doors + Repaired Overhead INDUSTRIAL_ROLLUP Factory Shutters!)
        val doorMaxDistSq = (quality.detailLodDistance + 45f) * (quality.detailLodDistance + 45f)
        for (door in interactiveDoors) {
            val dx = door.centerX - controller.camPosX
            val dz = door.centerZ - controller.camPosZ
            if (!shadowPass && dx * dx + dz * dz > doorMaxDistSq) continue
            if (shadowPass && (door.centerX - controller.playerX) * (door.centerX - controller.playerX) +
                (door.centerZ - controller.playerZ) * (door.centerZ - controller.playerZ) > 70f * 70f
            ) continue

            if (door.motionType == DoorMotionType.INDUSTRIAL_ROLLUP) {
                val shutter = industrialShutterMesh ?: continue
                // Overhead roll-up shutter compresses cleanly into header box above the doorway (zero floor/wall overlap!)
                val remainingFrac = (1f - door.openFraction * 0.90f).coerceIn(0.10f, 1.0f)
                val visibleHeight = door.doorHeight * remainingFrac
                val bottomY = door.centerY + (door.doorHeight - visibleHeight)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, door.centerX, bottomY, door.centerZ)
                Matrix.rotateM(modelMatrix, 0, door.yawDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, door.doorWidth, visibleHeight, 1.0f)
                drawDynamicChunk(shutter, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
            } else {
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

        // F. Ceremonial Waving Flags atop Parade Ground Flagpoles (Phase 09 wind strength reacts smoothly!)
        if (!shadowPass) {
            val windAmp = currentWeatherSample.windFlagWaveAmp
            val windFreq = 2.2f + currentWeatherSample.windStrength * 3.8f
            for ((idx, triple) in BaseSectorsMetadata.FLAGPOLE_POSITIONS.withIndex()) {
                val (fx, fh, fz) = triple
                val windYaw = 18f + sin(elapsedSeconds * windFreq + idx * 1.1f) * (12f * windAmp)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx, 0.66f + fh - 0.15f, fz)
                Matrix.rotateM(modelMatrix, 0, windYaw, 0f, 1f, 0f)
                drawDynamicChunk(props.ceremonialFlag, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }
        }

        // F2. Phase 09 Animated Military Airfield Helicopter + Rotors + Ground Service Tug (SEC-K)
        airfieldMeshes?.let { af ->
            // Helicopter fuselage
            Matrix.setIdentityM(torsoMatrix, 0)
            Matrix.translateM(torsoMatrix, 0, airfieldActivity.heliX, airfieldActivity.heliY, airfieldActivity.heliZ)
            Matrix.rotateM(torsoMatrix, 0, airfieldActivity.heliYawDeg, 0f, 1f, 0f)
            Matrix.rotateM(torsoMatrix, 0, airfieldActivity.heliPitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(torsoMatrix, 0, airfieldActivity.heliRollDeg, 0f, 0f, 1f)
            drawDynamicChunk(af.helicopterBody, torsoMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // Spinning Main Rotor Hub (mounted at local (0, 2.74, 0.25))
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, 2.74f, 0.25f)
            Matrix.rotateM(modelMatrix, 0, airfieldActivity.mainRotorAngleDeg, 0f, 1f, 0f)
            drawDynamicChunk(af.mainRotor, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // Spinning Tail Rotor (mounted at local (0.28, 2.52, -5.85))
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0.28f, 2.52f, -5.85f)
            Matrix.rotateM(modelMatrix, 0, airfieldActivity.tailRotorAngleDeg, 1f, 0f, 0f)
            drawDynamicChunk(af.tailRotor, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // Animated Ground Service Tug
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, airfieldActivity.tugX, 0.06f, airfieldActivity.tugZ)
            Matrix.rotateM(modelMatrix, 0, airfieldActivity.tugYawDeg, 0f, 1f, 0f)
            drawDynamicChunk(af.serviceTug, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
        }

        // F3. Phase 09 Animated Mechanical Main Gate Boom Barriers (Entry & Exit lanes)
        gateBarrierMeshes?.let { gb ->
            // Entry Lane (+X) Boom Arm lifts counter-clockwise (+Z rotation)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(
                modelMatrix, 0,
                GateTrafficAndInspectionSystem.ENTRY_BARRIER_PIVOT_X,
                GateTrafficAndInspectionSystem.ENTRY_BARRIER_PIVOT_Y,
                GateTrafficAndInspectionSystem.ENTRY_BARRIER_PIVOT_Z
            )
            Matrix.rotateM(modelMatrix, 0, gateTraffic.entryBarrierAngleDeg, 0f, 0f, 1f)
            drawDynamicChunk(gb.entryBarrierArm, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

            // Exit Lane (-X) Boom Arm lifts clockwise (-Z rotation)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(
                modelMatrix, 0,
                GateTrafficAndInspectionSystem.EXIT_BARRIER_PIVOT_X,
                GateTrafficAndInspectionSystem.EXIT_BARRIER_PIVOT_Y,
                GateTrafficAndInspectionSystem.EXIT_BARRIER_PIVOT_Z
            )
            Matrix.rotateM(modelMatrix, 0, -gateTraffic.exitBarrierAngleDeg, 0f, 0f, 1f)
            drawDynamicChunk(gb.exitBarrierArm, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
        }

        // F4. Phase 09 Active Incoming & Outgoing Main Gate Traffic Vehicles (reusing upgraded VehicleMeshSets!)
        if (p3 != null) {
            for (tVeh in gateTraffic.activeVehicles) {
                val cat = tVeh.type.renderCategory
                val meshSet = p3.vehicles[cat] ?: continue
                val dx = tVeh.x - controller.camPosX
                val dz = tVeh.z - controller.camPosZ
                if (!shadowPass && dx * dx + dz * dz > 260f * 260f) continue
                if (shadowPass && dx * dx + dz * dz > 90f * 90f) continue

                Matrix.setIdentityM(vehicleMatrix, 0)
                Matrix.translateM(vehicleMatrix, 0, tVeh.x, 0f, tVeh.z)
                Matrix.rotateM(vehicleMatrix, 0, tVeh.yawDeg, 0f, 1f, 0f)
                drawDynamicChunk(meshSet.chassis, vehicleMatrix, shadowPass).let { draws += it.first; tris += it.second }

                if (!shadowPass) {
                    val nightLights = currentNightFactor > 0.25f || currentWeatherSample.rainIntensity > 0.2f
                    drawDynamicChunk(if (nightLights) meshSet.headlightsOn else meshSet.headlightsOff, vehicleMatrix, shadowPass = false)
                        .let { draws += it.first; tris += it.second }
                    val isStopped = tVeh.speedMps < 0.2f
                    drawDynamicChunk(if (isStopped) meshSet.brakeLightsOn else if (nightLights) meshSet.tailLightsOn else meshSet.brakeLightsOff, vehicleMatrix, shadowPass = false)
                        .let { draws += it.first; tris += it.second }
                }

                // Draw spinning wheels (simple 4-wheel mounts for traffic vehicles)
                val xOff = cat.halfWidth * 0.88f
                val zOff = cat.halfLength * 0.62f
                for (wx in floatArrayOf(-xOff, xOff)) {
                    for (wz in floatArrayOf(zOff, -zOff)) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, tVeh.x, 0f, tVeh.z)
                        Matrix.rotateM(modelMatrix, 0, tVeh.yawDeg, 0f, 1f, 0f)
                        Matrix.translateM(modelMatrix, 0, wx, cat.wheelRadius, wz)
                        Matrix.rotateM(modelMatrix, 0, tVeh.wheelSpinDeg, 1f, 0f, 0f)
                        drawDynamicChunk(meshSet.wheel, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                    }
                }
            }

            // F5. Phase 10 + Update 11 Persistent Logistics Convoys (15 Base Fleet Vehicles + 2 Missile Facility Transfer Shuttles = 17!)
            for (lVeh in logisticsManager.allRenderableVehicles()) {
                val cat = lVeh.renderCategory
                val meshSet = p3.vehicles[cat] ?: continue
                val dx = lVeh.x - controller.camPosX
                val dz = lVeh.z - controller.camPosZ
                if (!shadowPass && dx * dx + dz * dz > 280f * 280f) continue
                if (shadowPass && dx * dx + dz * dz > 95f * 95f) continue

                Matrix.setIdentityM(vehicleMatrix, 0)
                Matrix.translateM(vehicleMatrix, 0, lVeh.x, 0f, lVeh.z)
                Matrix.rotateM(vehicleMatrix, 0, lVeh.yawDeg, 0f, 1f, 0f)
                drawDynamicChunk(meshSet.chassis, vehicleMatrix, shadowPass).let { draws += it.first; tris += it.second }

                if (!shadowPass) {
                    val nightLights = currentNightFactor > 0.25f || currentWeatherSample.rainIntensity > 0.2f
                    drawDynamicChunk(if (nightLights) meshSet.headlightsOn else meshSet.headlightsOff, vehicleMatrix, shadowPass = false)
                        .let { draws += it.first; tris += it.second }
                    val isStopped = lVeh.speedMps < 0.2f && !lVeh.isReversing
                    drawDynamicChunk(if (isStopped) meshSet.brakeLightsOn else if (nightLights) meshSet.tailLightsOn else meshSet.brakeLightsOff, vehicleMatrix, shadowPass = false)
                        .let { draws += it.first; tris += it.second }

                    // Update 12: Bright white reverse tail-lights when backing into loading/storage bays
                    if (lVeh.reverseLightsOn) {
                        reverseLightMesh?.let { rl ->
                            System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                            Matrix.translateM(modelMatrix, 0, 0f, 0f, -(cat.halfLength + 0.04f))
                            drawDynamicChunk(rl, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                        }
                    }

                    // Animated cargo crate moving cleanly beside the truck rear during LOADING_UNLOADING!
                    if (lVeh.state == LogisticsVehicleState.LOADING_UNLOADING && lVeh.fleet != LogisticsFleetType.SOLDIER_TRANSPORT) {
                        val liftWave = sin(lVeh.cargoLoadFraction * PI.toFloat()).coerceIn(0f, 1f)
                        System.arraycopy(vehicleMatrix, 0, modelMatrix, 0, 16)
                        Matrix.translateM(modelMatrix, 0, 0f, 0.35f + liftWave * 0.92f, -(cat.halfLength + 1.15f - lVeh.cargoLoadFraction * 0.85f))
                        drawDynamicChunk(p3.cargoCrateProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }

                val xOff = cat.halfWidth * 0.88f
                val zOff = cat.halfLength * 0.62f
                for (wx in floatArrayOf(-xOff, xOff)) {
                    for (wz in floatArrayOf(zOff, -zOff)) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, lVeh.x, 0f, lVeh.z)
                        Matrix.rotateM(modelMatrix, 0, lVeh.yawDeg, 0f, 1f, 0f)
                        Matrix.translateM(modelMatrix, 0, wx, cat.wheelRadius, wz)
                        Matrix.rotateM(modelMatrix, 0, lVeh.wheelSpinDeg, 1f, 0f, 0f)
                        drawDynamicChunk(meshSet.wheel, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                    }
                }
            }
        }

        // G. Update 11 Part 3 DUAL MATCHING 4-Compartment Fictional Missile Display Vehicles (Pad 01 Vehicle A & Pad 02 Vehicle B):
        // - BOTH vehicles share the identical redesigned rectangular 4-compartment housing, hydraulic lift arms,
        //   4 independent hinged compartment covers/hatches, and upgraded fictional missile display models.
        // - Selecting Vehicle A (0) or Vehicle B (1) and Compartment (1..4) animates ONLY that vehicle's chosen bay
        //   while the other 3 hatches AND the second vehicle remain 100% closed and stationary!
        if (p3 != null) {
            val padXs = floatArrayOf(TpsController.LAUNCH_PAD_X, TpsController.LAUNCH_PAD_B_X)
            for (vehIdx in 0..1) {
                val padX = padXs[vehIdx]
                val elevDeg = controller.cradleElevDegFor(vehIdx)
                val liftY = controller.supportLiftYFor(vehIdx)
                val jackExt = controller.supportJackExtendFor(vehIdx)
                val hingeY = TpsController.LAUNCH_HINGE_Y + liftY
                val hingeZ = TpsController.LAUNCH_HINGE_Z
                val pitchFromVertical = 90f - elevDeg

                // 0. Hydraulic Stabilizer Outrigger Support Jacks (extend smoothly to concrete Y=0)
                val jackRetractLiftY = (1f - jackExt) * 0.62f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, padX, jackRetractLiftY, hingeZ + 5.4f)
                drawDynamicChunk(p3.simSupportJacks, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

                // 0B. Stylized Fictional Hydraulic Support Lift Arms beneath the rectangular housing
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, padX, 1.38f + liftY * 0.85f, hingeZ + 5.4f)
                Matrix.scaleM(modelMatrix, 0, 1f, 0.72f + jackExt * 0.42f, 1f)
                drawDynamicChunk(p3.simHydraulicLiftArms, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

                // 1. Redesigned Rectangular 4-Compartment Display Housing (always permanently mounted on vehicle)
                Matrix.setIdentityM(torsoMatrix, 0)
                Matrix.translateM(torsoMatrix, 0, padX, hingeY, hingeZ)
                Matrix.rotateM(torsoMatrix, 0, pitchFromVertical, 1f, 0f, 0f)
                drawDynamicChunk(p3.simMainCylinder, torsoMatrix, shadowPass).let { draws += it.first; tris += it.second }

                // 2. FOUR Independent Rectangular Hinged Compartment Covers (Bays 1..4)!
                // Each bay's cover rotates independently via controller.hatchOpenDegFor(vehIdx, bayIdx)
                for (bayIdx in 1..4) {
                    val (bx, bz) = controller.compartmentLocalOffsetXZ(bayIdx)
                    val openDeg = controller.hatchOpenDegFor(vehIdx, bayIdx)
                    System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
                    // Hinge line sits at the -Z rear edge of each rectangular bay (bz - 0.42m)
                    Matrix.translateM(modelMatrix, 0, bx, 12.92f, bz - 0.42f)
                    Matrix.rotateM(modelMatrix, 0, -openDeg, 1f, 0f, 0f)
                    drawDynamicChunk(p3.simCylinderCap, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                }

                // 3. Separate Fictional Missile Display Model emerging ONLY from the chosen vehicle & active bay
                if (vehIdx == controller.selectedMissileVehicleIndex && controller.isMissileVisibleInCanister) {
                    val (compOffX, compOffZ) = controller.activeCompartmentLocalOffsetXZ()
                    val nozzleY = controller.currentMissileNozzleWorldY()
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, padX + compOffX, nozzleY, hingeZ + compOffZ)
                    drawDynamicChunk(p3.simMissile, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }

                    if (!shadowPass && (controller.launchPhase == LaunchSimPhase.ASCENT || controller.launchPhase == LaunchSimPhase.SEPARATE_PAUSE)) {
                        val isFullBurn = controller.launchPhase == LaunchSimPhase.ASCENT
                        val pulse = 0.88f + 0.22f * abs(sin(elapsedSeconds * 34f))
                        val flameScaleY = if (isFullBurn) (0.95f + pulse * 0.42f) else 0.36f
                        val flameScaleXZ = if (isFullBurn) pulse else 0.58f
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, padX + compOffX, nozzleY, hingeZ + compOffZ)
                        Matrix.scaleM(modelMatrix, 0, flameScaleXZ, flameScaleY, flameScaleXZ)
                        drawDynamicChunk(p3.simFlame, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }
            }

            // G1B. Update 11 Part 3 Animated Weapons Factory Robotic Arms & Moving Production Conveyors
            val distWeapons = hypot(controller.camPosX + 22f, controller.camPosZ + 82f)
            if (distWeapons < 78f) {
                for ((idx, anchor) in IndustrialAndAirfieldExpansionBuilder.WEAPONS_ROBOT_ANCHORS.withIndex()) {
                    val (ax, ay, az) = anchor
                    val yawOsc = sin(elapsedSeconds * 1.15f + idx * 1.6f) * 32f
                    val pitchOsc = sin(elapsedSeconds * 2.3f + idx * 1.1f) * 12f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, ax, ay, az)
                    Matrix.rotateM(modelMatrix, 0, yawOsc, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, pitchOsc, 1f, 0f, 0f)
                    drawDynamicChunk(p3.factoryRobotArm, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                }
                val spanW = IndustrialAndAirfieldExpansionBuilder.WEAPONS_CONVEYOR_X_MAX - IndustrialAndAirfieldExpansionBuilder.WEAPONS_CONVEYOR_X_MIN
                for (cIdx in 0..3) {
                    val frac = ((elapsedSeconds * 0.085f + cIdx * 0.25f) % 1f)
                    val cx = IndustrialAndAirfieldExpansionBuilder.WEAPONS_CONVEYOR_X_MIN + frac * spanW
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, cx, IndustrialAndAirfieldExpansionBuilder.WEAPONS_CONVEYOR_Y, IndustrialAndAirfieldExpansionBuilder.WEAPONS_CONVEYOR_Z)
                    drawDynamicChunk(p3.factoryConveyorCrate, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                }
            }
            val distMissileProd = hypot(controller.camPosX - 12f, controller.camPosZ + 70f)
            if (distMissileProd < 78f) {
                val spanM = IndustrialAndAirfieldExpansionBuilder.MISSILE_CONVEYOR_X_MAX - IndustrialAndAirfieldExpansionBuilder.MISSILE_CONVEYOR_X_MIN
                for (cIdx in 0..2) {
                    val frac = ((elapsedSeconds * 0.068f + cIdx * 0.333f) % 1f)
                    val cx = IndustrialAndAirfieldExpansionBuilder.MISSILE_CONVEYOR_X_MIN + frac * spanM
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, cx, IndustrialAndAirfieldExpansionBuilder.MISSILE_CONVEYOR_Y, IndustrialAndAirfieldExpansionBuilder.MISSILE_CONVEYOR_Z)
                    Matrix.scaleM(modelMatrix, 0, 1.35f, 1.15f, 1.25f)
                    drawDynamicChunk(p3.factoryConveyorCrate, modelMatrix, shadowPass).let { draws += it.first; tris += it.second }
                }
            }
        }

        // G1C. Update 11 Part 2 Bilingual 3D Exterior Building Signs & Directional Roadside Signs (1 batched draw call!)
        if (!shadowPass) {
            signageSystem.updateLanguageIfNeeded(appLanguage)
            signageSystem.getSignFaceBatch()?.let { (texId, signMesh) ->
                val nightF = currentNightFactor.coerceIn(0f, 1f)
                val signEmissive = 0.28f * (1f - nightF) + 0.72f * nightF
                drawCustomTexturedMesh(texId, signMesh, identityMatrix, signEmissive)
                    .let { draws += it.first; tris += it.second }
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
                    rotationTick = ControlRoomDynamicFeed.rotationTickForElapsed(elapsedSeconds),
                    weatherLabelEn = currentWeatherSample.activeCondition.labelEn,
                    weatherLabelAr = currentWeatherSample.activeCondition.labelAr,
                    formationActive = npcManager.morningFormation.phase != FormationPhase.INACTIVE,
                    formationPresentCount = npcManager.morningFormation.presentCount,
                    airfieldAirborne = airfieldActivity.isHelicopterAirborne(),
                    gateApprovedCount = gateTraffic.totalApprovedCount,
                    gatePendingCount = if (gateTraffic.pendingInspection != null) 1 else 0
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

            // 1c. Update 14 Part 2 §1: Physical Bolted Searchlight Mount Pedestals (FIXED, never rotate)
            //     + Rotating Searchlight Turret Heads on Watchtowers, HQ Roof & Main Gate!
            GLES30.glUniform1f(shaders.uPbrAlpha, 1.0f)
            val turretMesh = if (nightSecurity.isNightSecurityActive) p3.searchlightTurretHeadOn else p3.searchlightTurretHeadOff
            for (spot in nightSecurity.spotlights) {
                val dx = spot.mountX - controller.camPosX
                val dz = spot.mountZ - controller.camPosZ
                if (dx * dx + dz * dz > 340f * 340f) continue
                // Fixed steel mounting pedestal bolted to roof structure (no rotation!)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, spot.mountX, spot.structureTopY, spot.mountZ)
                drawDynamicChunk(p3.searchlightMountPedestal, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                // Rotating searchlight head & lens assembly (rotates horizontally + slight downward pitch)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, spot.mountX, spot.mountY, spot.mountZ)
                Matrix.rotateM(modelMatrix, 0, spot.currentYawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, spot.currentPitchDownDeg, 1f, 0f, 0f)
                drawDynamicChunk(turretMesh, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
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

            // 2a-ii. Phase 10 + Update 13: Rotating Perimeter Night Security Spotlight Cones + Night Patrol Guard Flashlights
            // Strictly OFF during daytime; visibly sweeping atmospheric beams at dusk/night!
            if (nightSecurity.isNightSecurityActive && nightSecurity.spotlightIntensity > 0.01f) {
                val spotAlpha = (0.075f + 0.155f * nightSecurity.spotlightIntensity).coerceIn(0.04f, 0.24f)
                GLES30.glUniform1f(shaders.uPbrAlpha, spotAlpha)
                for (spot in nightSecurity.spotlights) {
                    val dx = spot.mountX - controller.camPosX
                    val dz = spot.mountZ - controller.camPosZ
                    if (dx * dx + dz * dz > 280f * 280f) continue
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, spot.mountX, spot.mountY, spot.mountZ)
                    Matrix.rotateM(modelMatrix, 0, spot.currentYawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, spot.currentPitchDownDeg, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.45f, 1.45f, 40f)
                    drawDynamicChunk(p3.spotlightCone, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                }
                // Compact forward hand-held tactical flashlight cones on active night security patrols
                val flashAlpha = (0.055f + 0.095f * nightSecurity.spotlightIntensity).coerceIn(0.04f, 0.16f)
                GLES30.glUniform1f(shaders.uPbrAlpha, flashAlpha)
                for (npc in npcManager.soldiers) {
                    if (!npc.carriesFlashlightAtNight) continue
                    val dx = npc.x - controller.camPosX
                    val dz = npc.z - controller.camPosZ
                    if (dx * dx + dz * dz > 110f * 110f) continue
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, npc.x, npc.y + 1.24f, npc.z)
                    Matrix.rotateM(modelMatrix, 0, npc.yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, 12f, 1f, 0f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.26f, 0.26f, 8.5f)
                    drawDynamicChunk(p3.spotlightCone, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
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

            // 2d. Phase 09 + Update 12 Physical Dynamic Rain Streaks (illuminated at night!) & Desert Dust Particles
            if (controller.insideBuildingName == null && weatherController.dynamicWeatherEnabled) {
                val rainMesh = rainStreakMesh
                if (rainMesh != null && currentWeatherSample.rainIntensity > 0.05f) {
                    val count = (28 + (currentWeatherSample.rainIntensity * 46f).toInt())
                        .coerceAtMost(if (quality == GraphicsQuality.LOW) 30 else 74)
                    // Night rain streaks brighten subtly under base streetlights & active vehicle headlights
                    val nightRainBoost = currentNightFactor * (if (controller.activeVehicle?.headlightsOn == true) 0.22f else 0.14f)
                    val rainAlpha = (0.20f + currentWeatherSample.rainIntensity * 0.28f + nightRainBoost).coerceIn(0.16f, 0.66f)
                    GLES30.glUniform1f(shaders.uPbrAlpha, rainAlpha)
                    val offsetBuf = FloatArray(3)
                    for (pIdx in 0 until count) {
                        DynamicWeatherController.particleOffsetAroundCamera(pIdx, elapsedSeconds, isRain = true, windStrength = currentWeatherSample.windStrength, outPos = offsetBuf)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(
                            modelMatrix, 0,
                            controller.camPosX + offsetBuf[0],
                            (controller.camPosY + offsetBuf[1]).coerceAtLeast(0.4f),
                            controller.camPosZ + offsetBuf[2]
                        )
                        Matrix.rotateM(modelMatrix, 0, currentWeatherSample.windStrength * 16f, 0f, 0f, 1f)
                        drawDynamicChunk(rainMesh, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }
                val dustMesh = dustSpeckMesh
                if (dustMesh != null && currentWeatherSample.dustIntensity > 0.06f) {
                    val count = (18 + (currentWeatherSample.dustIntensity * 34f).toInt())
                        .coerceAtMost(if (quality == GraphicsQuality.LOW) 20 else 52)
                    val dustAlpha = (0.16f + currentWeatherSample.dustIntensity * 0.26f).coerceIn(0.12f, 0.46f)
                    GLES30.glUniform1f(shaders.uPbrAlpha, dustAlpha)
                    val offsetBuf = FloatArray(3)
                    for (pIdx in 0 until count) {
                        DynamicWeatherController.particleOffsetAroundCamera(pIdx + 200, elapsedSeconds, isRain = false, windStrength = currentWeatherSample.windStrength, outPos = offsetBuf)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(
                            modelMatrix, 0,
                            controller.camPosX + offsetBuf[0],
                            (controller.camPosY + offsetBuf[1]).coerceAtLeast(0.4f),
                            controller.camPosZ + offsetBuf[2]
                        )
                        drawDynamicChunk(dustMesh, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                    }
                }
            }

            // 2e. Update 12 Official Visit Media Photographers Camera Flash Bursts
            if (commandHqOps.activeVisitor != null) {
                cameraFlashMesh?.let { flash ->
                    for (photo in commandHqOps.photographers) {
                        if (photo.flashIntensity > 0.05f) {
                            GLES30.glUniform1f(shaders.uPbrAlpha, photo.flashIntensity.coerceIn(0.05f, 0.95f))
                            val fScale = 0.55f + photo.flashIntensity * 1.15f
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, photo.x, 1.55f, photo.z)
                            Matrix.scaleM(modelMatrix, 0, fScale, fScale, fScale)
                            drawDynamicChunk(flash, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
                        }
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
        useLod: Boolean,
        bugleProp: SectorRenderChunk? = null,
        holdingBugleAtLips: Boolean = false,
        carryingBugleAtSide: Boolean = false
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

        // 4C. Dedicated Morning Bugler Brass Bugle Prop (held at lips during Reveille or carried neatly at right side)
        if (!shadowPass && bugleProp != null && (holdingBugleAtLips || carryingBugleAtSide)) {
            System.arraycopy(torsoMatrix, 0, modelMatrix, 0, 16)
            if (holdingBugleAtLips) {
                Matrix.translateM(modelMatrix, 0, 0.01f, 0.665f, 0.145f)
                Matrix.rotateM(modelMatrix, 0, pose.headPitchDeg - 6f, 1f, 0f, 0f)
                drawDynamicChunk(bugleProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            } else {
                Matrix.translateM(modelMatrix, 0, 0.35f, -0.04f, 0.12f)
                Matrix.rotateM(modelMatrix, 0, 68f, 1f, 0f, 0f)
                Matrix.rotateM(modelMatrix, 0, -12f, 0f, 1f, 0f)
                drawDynamicChunk(bugleProp, modelMatrix, shadowPass = false).let { draws += it.first; tris += it.second }
            }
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
