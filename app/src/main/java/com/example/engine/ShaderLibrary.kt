package com.example.engine

import android.opengl.GLES30
import android.util.Log

/**
 * Compiles and manages OpenGL ES 3.00 shaders for:
 * 1. Physically Based Rendering (Cook-Torrance GGX + Screen-Space Micro-Bump + PCF Shadow Mapping + Baked Vertex AO + Atmospheric Fog + ACES Filmic Tonemapping)
 * 2. Directional Sun Shadow Depth Pass
 * 3. Atmospheric Rayleigh/Mie Sky Dome Pass
 */
class ShaderLibrary {

    var pbrProgram = 0; private set
    var shadowProgram = 0; private set
    var skyProgram = 0; private set

    // PBR Uniforms
    var uPbrMvp = -1
    var uPbrModel = -1
    var uPbrLightVP = -1
    var uPbrCameraPos = -1
    var uPbrSunDir = -1
    var uPbrSunColor = -1
    var uPbrSunIntensity = -1
    var uPbrSkyZenith = -1
    var uPbrSkyHorizon = -1
    var uPbrGroundAmbient = -1
    var uPbrFogColor = -1
    var uPbrFogDensity = -1
    var uPbrNightFactor = -1
    var uPbrRoughness = -1
    var uPbrMetallic = -1
    var uPbrBumpStrength = -1
    var uPbrEmissiveFactor = -1
    var uPbrNightWindowGlow = -1
    var uPbrShadowsEnabled = -1
    var uPbrPcfEnabled = -1
    var uPbrShadowTexelSize = -1
    var uPbrAlbedoTex = -1
    var uPbrShadowMap = -1
    var uPbrAlpha = -1
    var uPbrHeadlightActive = -1
    var uPbrHeadlightPosL = -1
    var uPbrHeadlightPosR = -1
    var uPbrHeadlightDir = -1
    var uPbrHeadlightIntensity = -1
    var uPbrRainWetness = -1
    var uPbrSecSpotActive = -1
    var uPbrSecSpotPos0 = -1
    var uPbrSecSpotDir0 = -1
    var uPbrSecSpotPos1 = -1
    var uPbrSecSpotDir1 = -1
    var uPbrSecSpotIntensity = -1
    var uPbrTime = -1
    var uPbrWindStrength = -1
    var uPbrWindSwayEnabled = -1
    var uPbrPuddleCoverage = -1
    var uPbrCloudShadow = -1
    var uPbrBuildingLightMult = -1
    var uPbrEmergencyAmber = -1

    // Shadow Uniforms
    var uShadowLightMvp = -1

    // Sky Uniforms
    var uSkyInvViewProj = -1
    var uSkySunDir = -1
    var uSkySunColor = -1
    var uSkyZenith = -1
    var uSkyHorizon = -1
    var uSkyTime = -1
    var uSkyMoonDir = -1
    var uSkyNightFactor = -1
    var uSkyCloudCover = -1
    var uSkyWindStrength = -1
    var uSkyDustIntensity = -1

    fun init() {
        release()
        pbrProgram = linkProgram(PBR_VERTEX_SHADER, PBR_FRAGMENT_SHADER)
        shadowProgram = linkProgram(SHADOW_VERTEX_SHADER, SHADOW_FRAGMENT_SHADER)
        skyProgram = linkProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)

        uPbrMvp = GLES30.glGetUniformLocation(pbrProgram, "uMVP")
        uPbrModel = GLES30.glGetUniformLocation(pbrProgram, "uModel")
        uPbrLightVP = GLES30.glGetUniformLocation(pbrProgram, "uLightVP")
        uPbrCameraPos = GLES30.glGetUniformLocation(pbrProgram, "uCameraPos")
        uPbrSunDir = GLES30.glGetUniformLocation(pbrProgram, "uSunDir")
        uPbrSunColor = GLES30.glGetUniformLocation(pbrProgram, "uSunColor")
        uPbrSunIntensity = GLES30.glGetUniformLocation(pbrProgram, "uSunIntensity")
        uPbrSkyZenith = GLES30.glGetUniformLocation(pbrProgram, "uSkyZenith")
        uPbrSkyHorizon = GLES30.glGetUniformLocation(pbrProgram, "uSkyHorizon")
        uPbrGroundAmbient = GLES30.glGetUniformLocation(pbrProgram, "uGroundAmbient")
        uPbrFogColor = GLES30.glGetUniformLocation(pbrProgram, "uFogColor")
        uPbrFogDensity = GLES30.glGetUniformLocation(pbrProgram, "uFogDensity")
        uPbrNightFactor = GLES30.glGetUniformLocation(pbrProgram, "uNightFactor")
        uPbrRoughness = GLES30.glGetUniformLocation(pbrProgram, "uRoughness")
        uPbrMetallic = GLES30.glGetUniformLocation(pbrProgram, "uMetallic")
        uPbrBumpStrength = GLES30.glGetUniformLocation(pbrProgram, "uBumpStrength")
        uPbrEmissiveFactor = GLES30.glGetUniformLocation(pbrProgram, "uEmissiveFactor")
        uPbrNightWindowGlow = GLES30.glGetUniformLocation(pbrProgram, "uNightWindowGlow")
        uPbrShadowsEnabled = GLES30.glGetUniformLocation(pbrProgram, "uShadowsEnabled")
        uPbrPcfEnabled = GLES30.glGetUniformLocation(pbrProgram, "uPcfEnabled")
        uPbrShadowTexelSize = GLES30.glGetUniformLocation(pbrProgram, "uShadowTexelSize")
        uPbrAlbedoTex = GLES30.glGetUniformLocation(pbrProgram, "uAlbedoTex")
        uPbrShadowMap = GLES30.glGetUniformLocation(pbrProgram, "uShadowMap")
        uPbrAlpha = GLES30.glGetUniformLocation(pbrProgram, "uAlpha")
        uPbrHeadlightActive = GLES30.glGetUniformLocation(pbrProgram, "uHeadlightActive")
        uPbrHeadlightPosL = GLES30.glGetUniformLocation(pbrProgram, "uHeadlightPosL")
        uPbrHeadlightPosR = GLES30.glGetUniformLocation(pbrProgram, "uHeadlightPosR")
        uPbrHeadlightDir = GLES30.glGetUniformLocation(pbrProgram, "uHeadlightDir")
        uPbrHeadlightIntensity = GLES30.glGetUniformLocation(pbrProgram, "uHeadlightIntensity")
        uPbrRainWetness = GLES30.glGetUniformLocation(pbrProgram, "uRainWetness")
        uPbrSecSpotActive = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotActive")
        uPbrSecSpotPos0 = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotPos0")
        uPbrSecSpotDir0 = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotDir0")
        uPbrSecSpotPos1 = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotPos1")
        uPbrSecSpotDir1 = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotDir1")
        uPbrSecSpotIntensity = GLES30.glGetUniformLocation(pbrProgram, "uSecSpotIntensity")
        uPbrTime = GLES30.glGetUniformLocation(pbrProgram, "uTime")
        uPbrWindStrength = GLES30.glGetUniformLocation(pbrProgram, "uWindStrength")
        uPbrWindSwayEnabled = GLES30.glGetUniformLocation(pbrProgram, "uWindSwayEnabled")
        uPbrPuddleCoverage = GLES30.glGetUniformLocation(pbrProgram, "uPuddleCoverage")
        uPbrCloudShadow = GLES30.glGetUniformLocation(pbrProgram, "uCloudShadow")
        uPbrBuildingLightMult = GLES30.glGetUniformLocation(pbrProgram, "uBuildingLightMult")
        uPbrEmergencyAmber = GLES30.glGetUniformLocation(pbrProgram, "uEmergencyAmber")

        uShadowLightMvp = GLES30.glGetUniformLocation(shadowProgram, "uLightMVP")

        uSkyInvViewProj = GLES30.glGetUniformLocation(skyProgram, "uInvViewProj")
        uSkySunDir = GLES30.glGetUniformLocation(skyProgram, "uSunDir")
        uSkySunColor = GLES30.glGetUniformLocation(skyProgram, "uSunColor")
        uSkyZenith = GLES30.glGetUniformLocation(skyProgram, "uSkyZenith")
        uSkyHorizon = GLES30.glGetUniformLocation(skyProgram, "uSkyHorizon")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")
        uSkyMoonDir = GLES30.glGetUniformLocation(skyProgram, "uMoonDir")
        uSkyNightFactor = GLES30.glGetUniformLocation(skyProgram, "uNightFactor")
        uSkyCloudCover = GLES30.glGetUniformLocation(skyProgram, "uCloudCover")
        uSkyWindStrength = GLES30.glGetUniformLocation(skyProgram, "uWindStrength")
        uSkyDustIntensity = GLES30.glGetUniformLocation(skyProgram, "uDustIntensity")
    }

    fun release() {
        if (pbrProgram != 0) GLES30.glDeleteProgram(pbrProgram)
        if (shadowProgram != 0) GLES30.glDeleteProgram(shadowProgram)
        if (skyProgram != 0) GLES30.glDeleteProgram(skyProgram)
        pbrProgram = 0
        shadowProgram = 0
        skyProgram = 0
    }

    private fun linkProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(prog)
            Log.e(TAG, "Program link failed: $log")
            GLES30.glDeleteProgram(prog)
            throw RuntimeException("OpenGL Program link failed: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed ($type): $log")
            GLES30.glDeleteShader(shader)
            throw RuntimeException("OpenGL Shader compile failed: $log")
        }
        return shader
    }

    companion object {
        private const val TAG = "ShaderLibrary"

        private val SHADOW_VERTEX_SHADER = """
            #version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            uniform mat4 uLightMVP;
            void main() {
                gl_Position = uLightMVP * vec4(aPos, 1.0);
            }
        """.trimIndent()

        private val SHADOW_FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            void main() {
                // Depth buffer written automatically
            }
        """.trimIndent()

        private val SKY_VERTEX_SHADER = """
            #version 300 es
            precision highp float;
            layout(location = 0) in vec2 aPos;
            out vec2 vNdc;
            void main() {
                vNdc = aPos;
                gl_Position = vec4(aPos, 0.9999, 1.0);
            }
        """.trimIndent()

        private val SKY_FRAGMENT_SHADER = """
            #version 300 es
            precision highp float;
            in vec2 vNdc;
            out vec4 fragColor;

            uniform mat4 uInvViewProj;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyZenith;
            uniform vec3 uSkyHorizon;
            uniform float uTime;
            uniform vec3 uMoonDir;
            uniform float uNightFactor;
            uniform float uCloudCover;
            uniform float uWindStrength;
            uniform float uDustIntensity;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            float noise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash(i + vec2(0.0, 0.0)), hash(i + vec2(1.0, 0.0)), u.x),
                    mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
                    u.y
                );
            }

            float fbm(vec2 p) {
                float v = 0.0;
                float a = 0.5;
                for (int i = 0; i < 4; i++) {
                    v += a * noise(p);
                    p *= 2.05;
                    a *= 0.5;
                }
                return v;
            }

            void main() {
                vec4 farClip = uInvViewProj * vec4(vNdc, 1.0, 1.0);
                vec4 nearClip = uInvViewProj * vec4(vNdc, -1.0, 1.0);
                vec3 dir = normalize((farClip.xyz / farClip.w) - (nearClip.xyz / nearClip.w));

                float elev = clamp(dir.y, 0.0, 1.0);
                float horizonCurve = pow(1.0 - elev, 2.3);
                vec3 sky = mix(uSkyZenith, uSkyHorizon, horizonCurve);

                float dayVis = clamp(1.0 - uNightFactor * 1.15, 0.0, 1.0);
                float clearSkyVis = clamp(1.0 - uCloudCover * 0.78 - uDustIntensity * 0.65, 0.08, 1.0);

                // Daytime Solar Disc & Mie Scattering Halo
                float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
                float mieHalo = (pow(sunDot, 10.0) * 0.30 + pow(sunDot, 92.0) * 0.52) * clearSkyVis;
                float sunDisc = smoothstep(0.9985, 0.9996, sunDot) * 2.25 * dayVis * clearSkyVis;
                sky += uSunColor * (mieHalo * (0.35 + 0.65 * dayVis) + sunDisc);

                // Phase 09 Nighttime Visible Moon & Twinkling Starfield
                if (uNightFactor > 0.12 && dir.y > 0.02) {
                    float nightVis = smoothstep(0.12, 0.72, uNightFactor) * clearSkyVis;
                    float moonDot = max(dot(dir, normalize(uMoonDir)), 0.0);
                    float moonHalo = pow(moonDot, 28.0) * 0.22 * nightVis;
                    float moonDisc = smoothstep(0.9988, 0.9995, moonDot) * 1.65 * nightVis;
                    vec3 moonCol = vec3(0.84, 0.90, 1.0);
                    sky += moonCol * (moonHalo + moonDisc);

                    // Crisp procedural night starfield
                    vec2 starUv = floor(dir.xz / (dir.y + 0.35) * 180.0);
                    float starSeed = hash(starUv);
                    if (starSeed > 0.9945) {
                        float twinkle = 0.65 + 0.35 * sin(uTime * 2.8 + starSeed * 628.0);
                        float starElevMask = smoothstep(0.06, 0.38, dir.y);
                        sky += vec3(0.86, 0.91, 1.0) * twinkle * starElevMask * nightVis * 0.95;
                    }
                }

                // Phase 09 Animated Multi-Layer Drifting Clouds lit consistently by sun/moon/horizon
                if (dir.y > 0.02) {
                    float windRate = 0.005 + uWindStrength * 0.018;
                    vec2 baseUv = dir.xz / (dir.y + 0.16);
                    vec2 uv1 = baseUv * 1.05 + vec2(uTime * windRate, uTime * windRate * 0.35);
                    vec2 uv2 = baseUv * 2.10 + vec2(uTime * windRate * 1.55 + 4.2, -uTime * windRate * 0.45);
                    float c1 = fbm(uv1);
                    float c2 = fbm(uv2);
                    float cloudDensity = c1 * 0.72 + c2 * 0.28;

                    float threshold = mix(0.68, 0.24, clamp(uCloudCover, 0.0, 1.0));
                    float cloudMask = smoothstep(threshold, threshold + 0.32, cloudDensity) * smoothstep(0.02, 0.22, dir.y);
                    cloudMask *= mix(0.28, 0.92, clamp(uCloudCover, 0.0, 1.0));

                    vec3 cloudDay = mix(uSkyHorizon * 0.92, uSunColor * 1.08, pow(sunDot, 3.0) * 0.45 + 0.28);
                    vec3 cloudStormDark = mix(cloudDay, uSkyZenith * 0.75 + vec3(0.14, 0.16, 0.18), clamp(uCloudCover * 0.65, 0.0, 0.75));
                    vec3 cloudNight = mix(uSkyHorizon * 0.68, vec3(0.16, 0.21, 0.30), 0.55);
                    vec3 cloudCol = mix(cloudStormDark, cloudNight, uNightFactor);
                    sky = mix(sky, cloudCol, clamp(cloudMask, 0.0, 0.92));
                }

                // Desert dust horizon veil during dust storms
                if (uDustIntensity > 0.02) {
                    vec3 dustSky = mix(vec3(0.76, 0.61, 0.43), vec3(0.16, 0.13, 0.10), uNightFactor);
                    float dustVeil = uDustIntensity * (0.28 + 0.55 * horizonCurve);
                    sky = mix(sky, dustSky, clamp(dustVeil, 0.0, 0.78));
                }

                // Ground below horizon fallback
                if (dir.y < 0.0) {
                    sky = mix(uSkyHorizon, uSkyHorizon * 0.55, clamp(-dir.y * 4.0, 0.0, 1.0));
                }

                // ACES Filmic tonemap + gamma
                vec3 mapped = (sky * (2.51 * sky + 0.03)) / (sky * (2.43 * sky + 0.59) + 0.14);
                mapped = pow(clamp(mapped, 0.0, 1.0), vec3(1.0 / 2.2));
                fragColor = vec4(mapped, 1.0);
            }
        """.trimIndent()

        private val PBR_VERTEX_SHADER = """
            #version 300 es
            precision highp float;

            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aUV;
            layout(location = 3) in vec4 aColorAO;

            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform mat4 uLightVP;
            uniform float uTime;
            uniform float uWindStrength;
            uniform int uWindSwayEnabled;

            out vec3 vWorldPos;
            out vec3 vWorldNormal;
            out vec2 vUV;
            out vec4 vColorAO;
            out vec4 vLightSpacePos;

            void main() {
                vec3 localPos = aPos;
                vec4 worldPos = uModel * vec4(localPos, 1.0);
                // Update 12: Wind-reactive foliage & tree canopy sway
                if (uWindSwayEnabled == 1 && uWindStrength > 0.02) {
                    float canopyFactor = clamp(worldPos.y * 0.28, 0.0, 1.25);
                    float phase = uTime * (1.85 + uWindStrength * 2.4) + worldPos.x * 0.38 + worldPos.z * 0.31;
                    float swayX = sin(phase) * uWindStrength * 0.24 * canopyFactor;
                    float swayZ = cos(phase * 0.83) * uWindStrength * 0.16 * canopyFactor;
                    localPos.x += swayX;
                    localPos.z += swayZ;
                    worldPos.x += swayX;
                    worldPos.z += swayZ;
                }
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(mat3(uModel) * aNormal);
                vUV = aUV;
                vColorAO = aColorAO;
                // Slight normal offset prevents shadow acne on sloped surfaces
                vec4 offsetWorld = vec4(worldPos.xyz + vWorldNormal * 0.14, 1.0);
                vLightSpacePos = uLightVP * offsetWorld;
                gl_Position = uMVP * vec4(localPos, 1.0);
            }
        """.trimIndent()

        private val PBR_FRAGMENT_SHADER = """
            #version 300 es
            precision highp float;

            in vec3 vWorldPos;
            in vec3 vWorldNormal;
            in vec2 vUV;
            in vec4 vColorAO;
            in vec4 vLightSpacePos;

            out vec4 fragColor;

            uniform sampler2D uAlbedoTex;
            uniform sampler2D uShadowMap;

            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uSunIntensity;
            uniform vec3 uSkyZenith;
            uniform vec3 uSkyHorizon;
            uniform vec3 uGroundAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uNightFactor;

            uniform float uRoughness;
            uniform float uMetallic;
            uniform float uBumpStrength;
            uniform float uEmissiveFactor;
            uniform float uNightWindowGlow;
            uniform int uShadowsEnabled;
            uniform int uPcfEnabled;
            uniform float uShadowTexelSize;
            uniform float uAlpha;
            uniform int uHeadlightActive;
            uniform vec3 uHeadlightPosL;
            uniform vec3 uHeadlightPosR;
            uniform vec3 uHeadlightDir;
            uniform float uHeadlightIntensity;
            uniform float uRainWetness;
            uniform int uSecSpotActive;
            uniform vec3 uSecSpotPos0;
            uniform vec3 uSecSpotDir0;
            uniform vec3 uSecSpotPos1;
            uniform vec3 uSecSpotDir1;
            uniform float uSecSpotIntensity;
            uniform float uTime;
            uniform float uPuddleCoverage;
            uniform float uCloudShadow;
            uniform float uBuildingLightMult;
            uniform float uEmergencyAmber;

            const float PI = 3.14159265359;

            vec3 evalHeadlightBeam(vec3 lightPos, vec3 spotDir, vec3 fragPos, vec3 N, vec3 V, vec3 albedo, vec3 kD, float rough, vec3 F0) {
                vec3 toFrag = fragPos - lightPos;
                float dist = length(toFrag);
                if (dist > 48.0 || dist < 0.25) return vec3(0.0);
                vec3 dirToFrag = toFrag / dist;
                float cosAngle = dot(dirToFrag, spotDir);
                float cone = smoothstep(0.70, 0.94, cosAngle);
                if (cone <= 0.001) return vec3(0.0);

                // Smooth physical range attenuation out to ~46m
                float rangeFade = clamp(1.0 - dist / 48.0, 0.0, 1.0);
                float atten = (rangeFade * rangeFade) / (1.0 + 0.018 * dist + 0.0028 * dist * dist);

                vec3 L = -dirToFrag;
                // Gentle grazing floor fill so flat roads ahead illuminate brightly even at shallow angles
                float rawNdotL = dot(N, L);
                float roadGrazing = max(N.y, 0.0) * 0.42;
                float NdotL = clamp(max(rawNdotL, roadGrazing), 0.0, 1.0);
                vec3 H = normalize(V + L);
                float specPow = mix(64.0, 8.0, rough);
                float specTerm = pow(max(dot(N, H), 0.0), specPow) * (1.0 - rough * 0.7) * 0.35;
                vec3 beamColor = vec3(1.0, 0.94, 0.78) * uHeadlightIntensity;
                return (kD * albedo / PI + F0 * specTerm) * beamColor * NdotL * cone * atten * 3.8;
            }

            vec3 evalSecuritySpotlight(vec3 lightPos, vec3 spotDir, vec3 fragPos, vec3 N, vec3 albedo, vec3 kD) {
                vec3 toFrag = fragPos - lightPos;
                float dist = length(toFrag);
                if (dist > 96.0 || dist < 1.2) return vec3(0.0);
                vec3 dirToFrag = toFrag / dist;
                float cosAngle = dot(dirToFrag, normalize(spotDir));
                float cone = smoothstep(0.82, 0.962, cosAngle);
                if (cone <= 0.001) return vec3(0.0);

                vec3 L = -dirToFrag;
                // Facing-normal occlusion guard with grazing floor fill so flat roads & perimeter walls illuminate brightly
                float rawNdotL = dot(N, L);
                float groundGrazing = max(N.y, 0.0) * 0.42;
                float litFactor = clamp(max(rawNdotL, groundGrazing), 0.0, 1.0);
                if (litFactor <= 0.05) return vec3(0.0);
                float rangeFade = clamp(1.0 - dist / 96.0, 0.0, 1.0);
                float atten = (rangeFade * rangeFade) / (1.0 + 0.008 * dist + 0.00085 * dist * dist);
                vec3 beamCol = vec3(0.95, 0.98, 1.0) * uSecSpotIntensity * 4.6;
                return (kD * albedo / PI) * beamCol * litFactor * cone * atten;
            }

            float DistributionGGX(vec3 N, vec3 H, float roughness) {
                float a = roughness * roughness;
                float a2 = a * a;
                float NdotH = max(dot(N, H), 0.0);
                float NdotH2 = NdotH * NdotH;
                float denom = (NdotH2 * (a2 - 1.0) + 1.0);
                return a2 / max(PI * denom * denom, 0.0001);
            }

            float GeometrySchlickGGX(float NdotV, float roughness) {
                float r = roughness + 1.0;
                float k = (r * r) / 8.0;
                return NdotV / max(NdotV * (1.0 - k) + k, 0.0001);
            }

            float GeometrySmith(vec3 N, vec3 V, vec3 L, float roughness) {
                float NdotV = max(dot(N, V), 0.0);
                float NdotL = max(dot(N, L), 0.0);
                return GeometrySchlickGGX(NdotV, roughness) * GeometrySchlickGGX(NdotL, roughness);
            }

            vec3 FresnelSchlick(float cosTheta, vec3 F0) {
                return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
            }

            float computeShadow(vec4 lightSpacePos, float NdotL) {
                if (uShadowsEnabled == 0) return 1.0;
                vec3 proj = lightSpacePos.xyz / lightSpacePos.w;
                proj = proj * 0.5 + 0.5;
                if (proj.z > 0.999 || proj.x < 0.01 || proj.x > 0.99 || proj.y < 0.01 || proj.y > 0.99) {
                    return 1.0;
                }
                float bias = max(0.0018 * (1.0 - NdotL), 0.0005);
                float shadow = 0.0;
                if (uPcfEnabled == 1) {
                    for (int x = -1; x <= 1; x++) {
                        for (int y = -1; y <= 1; y++) {
                            float depth = texture(uShadowMap, proj.xy + vec2(float(x), float(y)) * uShadowTexelSize).r;
                            shadow += (proj.z - bias > depth) ? 0.0 : 1.0;
                        }
                    }
                    shadow /= 9.0;
                } else {
                    float depth = texture(uShadowMap, proj.xy).r;
                    shadow = (proj.z - bias > depth) ? 0.0 : 1.0;
                }
                // Soft fade near shadow box border to eliminate hard cutoff
                vec2 edgeDist = min(proj.xy, 1.0 - proj.xy);
                float fade = smoothstep(0.01, 0.12, min(edgeDist.x, edgeDist.y));
                return mix(1.0, shadow, fade);
            }

            void main() {
                vec3 texSample = texture(uAlbedoTex, vUV).rgb;
                vec3 albedoSrgb = texSample * vColorAO.rgb;
                vec3 albedo = pow(max(albedoSrgb, vec3(0.001)), vec3(2.2));
                float ao = clamp(vColorAO.a, 0.22, 1.0);

                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uSunDir);

                // Screen-space procedural micro-bump from texture luminance gradient
                if (uBumpStrength > 0.01) {
                    float h = dot(texSample, vec3(0.299, 0.587, 0.114));
                    vec3 dpdx = dFdx(vWorldPos);
                    vec3 dpdy = dFdy(vWorldPos);
                    float dhdx = dFdx(h);
                    float dhdy = dFdy(h);
                    vec3 r1 = cross(dpdy, N);
                    vec3 r2 = cross(N, dpdx);
                    float det = dot(dpdx, r1);
                    if (abs(det) > 1e-6) {
                        vec3 surfGrad = sign(det) * (dhdx * r1 + dhdy * r2);
                        float distFade = clamp(1.0 - length(uCameraPos - vWorldPos) / 140.0, 0.0, 1.0);
                        N = normalize(N - surfGrad * (uBumpStrength * 0.45 * distFade));
                    }
                }

                vec3 H = normalize(V + L);
                float NdotL = max(dot(N, L), 0.0);
                float NdotV = max(dot(N, V), 0.001);

                float rough = clamp(uRoughness, 0.06, 0.98);
                float metal = clamp(uMetallic, 0.0, 1.0);
                // Update 12 Physical Weather: Wet roads, wet roofs & procedural mirror puddles with subtle ripples
                float upMask = smoothstep(0.75, 0.96, N.y);
                float wetGroundMask = clamp(uRainWetness, 0.0, 1.0) * upMask * smoothstep(0.55, 0.0, vWorldPos.y - 0.18);
                float wetRoofMask = clamp(uRainWetness, 0.0, 1.0) * upMask * smoothstep(2.4, 3.6, vWorldPos.y) * 0.82;
                float wetSurfaceMask = max(wetGroundMask, wetRoofMask);

                float puddleMask = 0.0;
                if (uPuddleCoverage > 0.02 && wetGroundMask > 0.05) {
                    vec2 pUv = vWorldPos.xz * 0.16;
                    float wave = sin(pUv.x * 1.7 + cos(pUv.y * 1.4)) * 0.5 + sin(pUv.y * 2.3 - pUv.x * 0.9) * 0.5;
                    float patchVal = wave * 0.5 + 0.5;
                    puddleMask = smoothstep(0.68 - uPuddleCoverage * 0.34, 0.84 - uPuddleCoverage * 0.24, patchVal) * wetGroundMask;
                    if (puddleMask > 0.05) {
                        // Subtle raindrop ripple disturbance on puddle normals
                        float rip = sin(vWorldPos.x * 7.5 + uTime * 8.0) * cos(vWorldPos.z * 7.5 - uTime * 7.2);
                        N = normalize(N + vec3(rip * 0.022, 0.0, -rip * 0.022) * puddleMask);
                    }
                }
                if (wetSurfaceMask > 0.01) {
                    albedo *= mix(1.0, 0.62, wetSurfaceMask);
                    rough = mix(rough, 0.14, wetSurfaceMask * 0.85);
                    rough = mix(rough, 0.045, puddleMask * 0.92);
                }
                vec3 F0 = mix(vec3(0.04), albedo, metal);
                if (wetSurfaceMask > 0.01) {
                    F0 = mix(F0, vec3(0.085), wetSurfaceMask);
                    F0 = mix(F0, vec3(0.16), puddleMask);
                }

                // Cook-Torrance Direct Sun BRDF with dynamic cloud shadow response
                float NDF = DistributionGGX(N, H, rough);
                float G = GeometrySmith(N, V, L, rough);
                vec3 F = FresnelSchlick(max(dot(H, V), 0.0), F0);

                vec3 kS = F;
                vec3 kD = (vec3(1.0) - kS) * (1.0 - metal);
                vec3 numerator = NDF * G * F;
                float denom = max(4.0 * NdotV * NdotL, 0.001);
                vec3 specular = numerator / denom;

                float visibility = computeShadow(vLightSpacePos, NdotL);
                float cloudWave = 0.5 + 0.5 * sin(vWorldPos.x * 0.018 + uTime * 0.14) * cos(vWorldPos.z * 0.016 - uTime * 0.11);
                float cloudAtten = mix(1.0, 0.52 + 0.24 * cloudWave, clamp(uCloudShadow, 0.0, 1.0));
                vec3 directLight = (kD * albedo / PI + specular) * (uSunColor * uSunIntensity * cloudAtten) * NdotL * visibility;

                // Hemisphere Sky/Ground Ambient + Environment Fresnel Reflection
                float hemi = N.y * 0.5 + 0.5;
                vec3 skyAmb = mix(uSkyHorizon, uSkyZenith, 0.45);
                vec3 ambientIrradiance = mix(uGroundAmbient, skyAmb, hemi) * 0.62;
                vec3 ambientDiffuse = kD * albedo * ambientIrradiance * ao;

                // Approximate environment specular reflection for glass, metallic vehicles, wet roofs & puddles
                vec3 R = reflect(-V, N);
                float rElev = clamp(R.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 envColor = mix(uGroundAmbient * 0.7, mix(uSkyHorizon, uSkyZenith, clamp(R.y, 0.0, 1.0)), rElev);
                vec3 envFresnel = FresnelSchlick(NdotV, F0);
                vec3 ambientSpec = envColor * envFresnel * (1.0 - rough * 0.85) * (0.45 + 0.55 * ao) * (1.0 + wetSurfaceMask * 1.45 + puddleMask * 1.75);

                // Emissive lights, power-outage dimming, emergency amber lighting & interior lit windows
                float bldgMult = clamp(uBuildingLightMult, 0.08, 1.0);
                vec3 emissive = vec3(0.0);
                if (uEmissiveFactor > 0.01) {
                    float boost = mix(0.55, 2.4, uNightFactor) * bldgMult;
                    emissive += albedo * uEmissiveFactor * boost;
                }
                if (uNightWindowGlow > 0.01 && uNightFactor > 0.05) {
                    // Subtle warm interior light behind architectural glass panes (dims during outage, glows amber on backup generator)
                    float paneMask = smoothstep(0.35, 0.55, texSample.b);
                    vec3 warmOffice = mix(vec3(1.0, 0.76, 0.42), vec3(1.0, 0.46, 0.14), clamp(uEmergencyAmber, 0.0, 1.0));
                    emissive += warmOffice * (uNightWindowGlow * uNightFactor * 0.75 * paneMask * max(bldgMult, uEmergencyAmber * 0.62));
                }

                vec3 vehicleLight = vec3(0.0);
                if (uHeadlightActive == 1 && uHeadlightIntensity > 0.01) {
                    vec3 sDir = normalize(uHeadlightDir);
                    vehicleLight += evalHeadlightBeam(uHeadlightPosL, sDir, vWorldPos, N, V, albedo, kD, rough, F0);
                    vehicleLight += evalHeadlightBeam(uHeadlightPosR, sDir, vWorldPos, N, V, albedo, kD, rough, F0);
                }
                if (uSecSpotActive >= 1 && uSecSpotIntensity > 0.01) {
                    vehicleLight += evalSecuritySpotlight(uSecSpotPos0, uSecSpotDir0, vWorldPos, N, albedo, kD);
                    if (uSecSpotActive >= 2) {
                        vehicleLight += evalSecuritySpotlight(uSecSpotPos1, uSecSpotDir1, vWorldPos, N, albedo, kD);
                    }
                }

                vec3 color = directLight + vehicleLight + ambientDiffuse + ambientSpec + emissive;

                // Atmospheric distance perspective fog
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = 1.0 - exp(-pow(dist * uFogDensity, 1.45));
                fogFactor = clamp(fogFactor, 0.0, 0.92);
                color = mix(color, uFogColor, fogFactor);

                // ACES Filmic Tone Mapping + Gamma 2.2
                color = (color * (2.51 * color + 0.03)) / (color * (2.43 * color + 0.59) + 0.14);
                color = pow(clamp(color, 0.0, 1.0), vec3(1.0 / 2.2));

                fragColor = vec4(color, clamp(uAlpha, 0.0, 1.0));
            }
        """.trimIndent()
    }
}
