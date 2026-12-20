package com.example

import com.example.engine.AABB
import com.example.engine.MainMenuCameraRig
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.engine.WorldTimeController
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.DrivableVehicleManager
import com.example.world.NpcSoldierManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.sqrt

class IronBaseMainMenuTest {

    @Test
    fun cinematicCameraMovesSmoothlyAndAvoidsAllBuildingsAndTerrain() {
        val sampleBuildings = listOf(
            // Main Gate Pylons & Canopy
            AABB(-14f, 0f, 117f, 14f, 9.2f, 123f),
            // Administration HQ
            AABB(-42f, 0f, -38f, 42f, 12.5f, -6f),
            // Barracks & Watchtowers
            AABB(-120f, 0f, -34f, -48f, 10.0f, 38f),
            AABB(-50f, 0f, 112f, -42f, 13.0f, 120f)
        )

        for (isRtl in listOf(false, true)) {
            var prev = MainMenuCameraRig.evaluatePose(0f, isRtl, sampleBuildings)
            var minX = prev.camX
            var maxX = prev.camX
            var minZ = prev.camZ
            var maxZ = prev.camZ

            // Sample 120 seconds at 0.25s steps
            for (step in 1..480) {
                val t = step * 0.25f
                val cur = MainMenuCameraRig.evaluatePose(t, isRtl, sampleBuildings)

                // Always safely above terrain & every building/watchtower
                assertTrue("Camera altitude must stay clear above structures", cur.camY >= MainMenuCameraRig.MIN_SAFE_ALTITUDE)

                // Smooth velocity with zero abrupt jumps
                val dx = cur.camX - prev.camX
                val dy = cur.camY - prev.camY
                val dz = cur.camZ - prev.camZ
                val jump = sqrt(dx * dx + dy * dy + dz * dz)
                assertTrue("Cinematic camera step must be smooth (got $jump)", jump < 1.2f)

                // Never inside any building collider
                for (b in sampleBuildings) {
                    val inside = cur.camX in b.minX..b.maxX && cur.camY in b.minY..b.maxY && cur.camZ in b.minZ..b.maxZ
                    assertFalse("Camera must never clip into building $b", inside)
                }

                minX = minOf(minX, cur.camX)
                maxX = maxOf(maxX, cur.camX)
                minZ = minOf(minZ, cur.camZ)
                maxZ = maxOf(maxZ, cur.camZ)
                prev = cur
            }

            // Confirm continuous pan + approach/pull-back across the base
            assertTrue("Camera should pan smoothly across horizontal arc", (maxX - minX) > 35f)
            assertTrue("Camera should gently approach and pull back", (maxZ - minZ) > 20f)
        }
    }

    @Test
    fun mainMenuModeProtectsGameplayStateAndRestoresTpsCameraCleanly() {
        val controller = TpsController()
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        val npcs = NpcSoldierManager().apply { populateBaseSoldiers() }

        // Enter live 3D main menu mode
        controller.enterMainMenuMode(snapImmediately = true)
        assertTrue(controller.isMainMenuActive)

        // Simulate touch drags & joystick inputs while menu is open -> must be ignored!
        val startPlayerX = controller.playerX
        val startPlayerZ = controller.playerZ
        controller.addCameraDrag(250f, -120f)
        controller.setJoystickInput(1f, 1f)

        var time = 0f
        repeat(60) {
            time += 0.05f
            controller.update(
                dt = 0.05f,
                worldTime = time,
                staticColliders = emptyList(),
                doors = emptyList(),
                floorZones = emptyList(),
                stations = emptyList(),
                vehicleManager = vehicles,
                npcManager = npcs,
                audioEngine = null,
                isNightTime = false
            )
        }

        // Camera should be high in panoramic menu vantage, player completely untouched
        assertTrue("Menu camera should stay elevated over base", controller.camPosY > 18f)
        assertEquals(startPlayerX, controller.playerX, 0.001f)
        assertEquals(startPlayerZ, controller.playerZ, 0.001f)

        // Now transition into gameplay via Continue -> restores standard TPS follow camera immediately
        controller.enterGameplayFromMenu()
        assertFalse(controller.isMainMenuActive)
        controller.update(
            dt = 0.016f,
            worldTime = time + 0.016f,
            staticColliders = emptyList(),
            doors = emptyList(),
            floorZones = emptyList(),
            stations = emptyList(),
            vehicleManager = vehicles,
            npcManager = npcs,
            audioEngine = null,
            isNightTime = false
        )
        val distToPlayer = hypot(controller.camPosX - controller.playerX, controller.camPosZ - controller.playerZ)
        assertTrue("Gameplay TPS camera must snap back behind operator (dist=$distToPlayer)", distToPlayer < 10f && controller.camPosY < 8f)
    }

    @Test
    fun livingBackgroundNpcsAnimateWithoutInteractingWithMenuUi() {
        val npcs = NpcSoldierManager().apply { populateBaseSoldiers() }
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        var saluteTriggers = 0

        val patrolSoldier = npcs.soldiers.first { it.unitId == com.example.world.BaseUnitId.INFANTRY }
        val initialX = patrolSoldier.x
        val initialZ = patrolSoldier.z

        // Stand invisible player right next to gate guard while in Main Menu mode
        var t = 0f
        repeat(120) {
            t += 0.05f
            npcs.updateAll(
                dt = 0.05f,
                worldTime = t,
                playerX = 0f,
                playerY = 0f,
                playerZ = 114f,
                colliders = emptyList(),
                vehicles = vehicles.vehicles,
                doors = emptyList(),
                isNightTime = false,
                isLunchWindow = false,
                isMorningFormationWindow = true,
                isMainMenuMode = true,
                focusCamX = 0f,
                focusCamZ = 20f,
                onSaluteSound = { saluteTriggers++ }
            )
        }

        assertEquals("Background soldiers must never salute or interact during Main Menu", 0, saluteTriggers)
        val movedDist = hypot(patrolSoldier.x - initialX, patrolSoldier.z - initialZ)
        assertTrue("Patrolling soldiers should continue walking naturally in the live background (moved=$movedDist)", movedDist > 0.5f)
    }

    @Test
    fun dynamicDayAndNightMenuLightingRespectsPlayerSelection() {
        val clock = WorldTimeController(initialHours = 7.5f, initialAuto = false, initialPaused = false)

        // Manual mode strictly holds player-selected time across updates
        clock.update(10f)
        assertEquals(7.5f, clock.worldTimeHours, 0.001f)

        clock.selectPreset(TimeOfDay.MORNING)
        val morning = clock.sampleLighting()
        assertTrue("Morning should have low nightFactor", morning.nightFactor < 0.2f)

        clock.selectPreset(TimeOfDay.MIDDAY)
        val noon = clock.sampleLighting()
        assertTrue("Noon should have peak sun intensity", noon.sunIntensity > 3.2f)

        clock.selectPreset(TimeOfDay.GOLDEN_HOUR)
        val sunset = clock.sampleLighting()
        assertTrue("Sunset should have warm golden sun color", sunset.sunColor[0] > sunset.sunColor[2])

        clock.selectPreset(TimeOfDay.DUSK_OPS)
        val night = clock.sampleLighting()
        assertTrue("Night should activate building & vehicle night lighting", night.nightFactor > 0.85f)
    }

    @Test
    fun ironBaseMainMenuBilingualLocalizationIsComplete() {
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH).menu
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC).menu

        assertEquals("IRON BASE", en.gameTitle)
        assertTrue(en.developerCredit.contains("FALCON GAMES"))
        assertEquals("CONTINUE", en.btnContinue)
        assertEquals("NEW GAME", en.btnNewGame)
        assertEquals("SETTINGS", en.btnSettings)
        assertEquals("LANGUAGE", en.btnLanguage)
        assertEquals("ABOUT", en.btnAbout)
        assertEquals("EXIT", en.btnExit)

        assertEquals("IRON BASE", ar.gameTitle)
        assertTrue(ar.developerCredit.contains("FALCON GAMES"))
        assertTrue(ar.btnContinue.isNotBlank())
        assertTrue(ar.btnNewGame.isNotBlank())
        assertTrue(ar.btnSettings.isNotBlank())
        assertTrue(ar.btnLanguage.isNotBlank())
        assertTrue(ar.btnAbout.isNotBlank())
        assertTrue(ar.btnExit.isNotBlank())
    }
}
