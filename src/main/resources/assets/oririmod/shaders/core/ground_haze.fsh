#version 150

uniform sampler2D Sampler0; // Seamless mipmapped 3-channel FBM cloud noise (R=banks, G=swirls, B=wisps)
uniform sampler2D Sampler1; // Blitted exact-format 3D vanilla scene depth buffer
uniform sampler2D Sampler2; // Ground 385x385 RGBA16F heightfield: R=floorY-mapBaseY, G=fogHeight, B=density, A=mask (-1=solidWall)
uniform sampler2D Sampler3; // Ground 385x385 RGBA8 sRGB-lit color + dense sea-of-clouds weight in A (0=mist, 1=dense)
uniform sampler2D Sampler4; // Volume 385x385 RGBA16F 3D room map: R=bottomY-volBaseY, G=height, B=density, A=mask (-1=solidWall)
uniform sampler2D Sampler5; // Volume 385x385 RGBA8 sRGB-lit room fog color: RGB=color
uniform sampler2D Sampler6; // Optional Distant Horizons 3D LOD depth buffer (when DH is installed & active)

uniform mat4 InvProjMat;
uniform mat4 InvViewMat;
uniform mat4 DhInvProjMat;
uniform vec4 ColorModulator;
uniform vec2 DepthBufferSize;
uniform vec3 CamWorldPos;   // Wrapped mod 256 camera XZ + exact Y
uniform vec3 MapRelOrigin;  // Ground map: (mapOriginX - camX, mapBaseY - camY, mapOriginZ - camZ)
uniform vec3 VolRelOrigin;  // Volume map: (volOriginX - camX, volBaseY - camY, volOriginZ - camZ)
uniform float MapSize;      // 385.0
uniform vec2 FogYBounds;    // Camera-relative (minFogY - camY, maxFogTopY - camY) for ground/dense fog
uniform vec2 VolYBounds;    // Camera-relative (minBottomY - camY, maxTopY - camY) for 3D volume fog
uniform float HasGroundFog; // 1.0 if ground/dense/biome fog active, else 0.0
uniform float HasVolumeFog; // 1.0 if 3D room/volume fog active, else 0.0
uniform float HasDhDepth;   // 1.0 if Distant Horizons depth buffer is bound in Sampler6
uniform float FogTime;

in vec2 vScreenUv;

out vec4 fragColor;

// Evaluates seamless 3-octave domain-warped world-space mist density, macro swell & soft internal highlight.
// Returns vec3(cloudMod, highlight, macroSwell).
vec3 sampleMistField(vec2 worldXZ, float detailAmt, float mipLod) {
    const float SCALE_1 = 12.0 / 256.0;    // 21.33-block billowing cloud banks
    const float SCALE_2 = 19.0 / 256.0;    // 13.47-block counter-drifting swirls (coprime to 12)
    const float SCALE_M =  4.0 / 256.0;    // 64.00-block macro atmospheric cloud swells

    vec2 uv1 = worldXZ * SCALE_1 + vec2(FogTime * 0.011, FogTime * 0.0065);
    vec3 n1 = textureLod(Sampler0, uv1, mipLod).rgb;

    vec2 warp = (n1.rg - 0.5) * 0.24;
    vec2 uv2 = worldXZ * SCALE_2 + warp + vec2(-FogTime * 0.009, FogTime * 0.0125);
    vec3 n2 = textureLod(Sampler0, uv2, mipLod).rgb;

    vec2 uvMacro = worldXZ * SCALE_M + vec2(FogTime * 0.004, -FogTime * 0.003);
    float macro = textureLod(Sampler0, uvMacro, max(0.0, mipLod - 1.0)).r;

    float mist = n1.r * 0.42 + n2.g * 0.36 + n2.b * 0.22;
    float rawCloudMod = mix(0.66, 1.24, mist) * mix(0.82, 1.16, macro);
    float rawHighlight = mix(0.95, 1.04, n1.r * 0.55 + n2.g * 0.45);

    float cloudMod = mix(0.96, rawCloudMod, detailAmt);
    float highlight = mix(1.0, rawHighlight, detailAmt);
    return vec3(cloudMod, highlight, macro * 0.65 + n1.r * 0.35);
}

// True 3D swirling mist field for tall room-filling & floating mid-air fog volumes.
vec2 sampleMistField3D(vec3 worldPos, float mipLod) {
    const float SCALE_1 = 10.0 / 256.0;
    const float SCALE_2 = 17.0 / 256.0;

    vec2 yShift1 = vec2(worldPos.y * 0.016, -worldPos.y * 0.011);
    vec2 uv1 = worldPos.xz * SCALE_1 + yShift1 + vec2(FogTime * 0.009, FogTime * 0.0055);
    vec3 n1 = textureLod(Sampler0, uv1, mipLod).rgb;

    vec2 warp = (n1.rg - 0.5) * 0.26;
    vec2 yShift2 = vec2(-worldPos.y * 0.021, worldPos.y * 0.014);
    vec2 uv2 = worldPos.xz * SCALE_2 + yShift2 + warp + vec2(-FogTime * 0.007, FogTime * 0.010);
    vec3 n2 = textureLod(Sampler0, uv2, mipLod).rgb;

    float mist = n1.r * 0.44 + n2.g * 0.36 + n2.b * 0.20;
    float cloudMod = mix(0.72, 1.24, mist);
    float highlight = mix(0.95, 1.05, n1.r * 0.55 + n2.g * 0.45);
    return vec2(cloudMod, highlight);
}

// Wall-aware normalized bilinear mask sampler using negative sentinel (-1.0) on solidWall texels:
// - Foggy cells touching a 1-block-thick wall or 90-deg concave corner exclude wall texels from bilinear
//   averaging & re-normalize floor weights -> 100% flush wall & corner hugging with ZERO dip/crease/gap!
// - Dry cells on the opposite side of a 1-block-thick wall return 0.0 -> ZERO bleed through thin walls!
// - Open radial/cliff borders (no wall in 2x2) preserve exact silky hardware bilinear interpolation!
float sampleWallTightMask(sampler2D geoTex, float bilinearMask, vec2 posXZ, int maxTexel) {
    ivec2 cell = clamp(ivec2(floor(posXZ)), ivec2(0), ivec2(maxTexel));
    float selfMask = texelFetch(geoTex, cell, 0).a;
    if (selfMask < -0.5) {
        return 0.0;
    }
    // Fast-path: deep open air or full interior away from any wall
    if (abs(bilinearMask) <= 0.002 && selfMask <= 0.003) {
        return 0.0;
    }
    if (bilinearMask > 0.995 && selfMask > 0.995) {
        return 1.0;
    }

    vec2 p = posXZ - 0.5;
    ivec2 b = ivec2(floor(p));
    vec2 f = clamp(p - vec2(b), 0.0, 1.0);
    ivec2 b0 = clamp(b, ivec2(0), ivec2(maxTexel));
    ivec2 b1 = clamp(b + 1, ivec2(0), ivec2(maxTexel));

    float m00 = texelFetch(geoTex, ivec2(b0.x, b0.y), 0).a;
    float m10 = texelFetch(geoTex, ivec2(b1.x, b0.y), 0).a;
    float m01 = texelFetch(geoTex, ivec2(b0.x, b1.y), 0).a;
    float m11 = texelFetch(geoTex, ivec2(b1.x, b1.y), 0).a;

    // Dry cell (0.0) beside a solid wall (-1.0): block all bleed across 1-block-thick walls & corners
    if (selfMask <= 0.003) {
        if (m00 < -0.5 || m10 < -0.5 || m01 < -0.5 || m11 < -0.5) {
            return 0.0;
        }
        return clamp(bilinearMask, 0.0, 1.0);
    }

    // Foggy cell: exclude solidWall (-1.0) texels and re-normalize floor weights
    float w00 = (m00 < -0.5) ? 0.0 : (1.0 - f.x) * (1.0 - f.y);
    float w10 = (m10 < -0.5) ? 0.0 : f.x * (1.0 - f.y);
    float w01 = (m01 < -0.5) ? 0.0 : (1.0 - f.x) * f.y;
    float w11 = (m11 < -0.5) ? 0.0 : f.x * f.y;
    float wSum = w00 + w10 + w01 + w11;
    if (wSum <= 1e-4) {
        return selfMask;
    }
    return clamp((w00 * m00 + w10 * m10 + w01 * m01 + w11 * m11) / wSum, 0.0, 1.0);
}

void main() {
    bool useGround = (HasGroundFog > 0.5);
    bool useVolume = (HasVolumeFog > 0.5);
    if (!useGround && !useVolume) {
        discard;
    }

    vec2 screenUV = clamp(gl_FragCoord.xy / max(DepthBufferSize, vec2(1.0)), vec2(0.0005), vec2(0.9995));

    // 1. Reconstruct exact camera-relative 3D ray and scene hit distance from vanilla depth (+ Distant Horizons LOD depth!)
    float sceneDepth = textureLod(Sampler1, screenUV, 0.0).r;
    vec4 clipPos = vec4(screenUV * 2.0 - 1.0, sceneDepth * 2.0 - 1.0, 1.0);
    vec4 viewH = InvProjMat * clipPos;
    vec3 viewPos = viewH.xyz / max(abs(viewH.w), 1e-6);
    vec3 sceneRelWorld = (InvViewMat * vec4(viewPos, 0.0)).xyz;

    float rawDist = length(sceneRelWorld);
    if (rawDist <= 0.001) {
        discard;
    }
    vec3 rayDir = sceneRelWorld / rawDist;
    float tScene = (sceneDepth >= 0.99999) ? 215.0 : min(rawDist, 215.0);

    // Beyond vanilla render distance: fall through seamlessly to Distant Horizons' exact 3D LOD depth buffer!
    if (sceneDepth >= 0.99999 && HasDhDepth > 0.5) {
        float dhDepth = textureLod(Sampler6, screenUV, 0.0).r;
        if (dhDepth > 0.0001 && dhDepth < 0.99999) {
            vec4 dhClip = vec4(screenUV * 2.0 - 1.0, dhDepth * 2.0 - 1.0, 1.0);
            vec4 dhViewH = DhInvProjMat * dhClip;
            vec3 dhViewPos = dhViewH.xyz / max(abs(dhViewH.w), 1e-6);
            float dhDist = length(dhViewPos);
            tScene = min(dhDist, 215.0);
        }
    }

    // 2. Analytic ray-AABB clipping against the union of active fog layers
    float unionMinY = useGround ? (useVolume ? min(FogYBounds.x, VolYBounds.x) : FogYBounds.x) : VolYBounds.x;
    float unionMaxY = useGround ? (useVolume ? max(FogYBounds.y, VolYBounds.y) : FogYBounds.y) : VolYBounds.y;

    vec2 boxMinXZ = useGround ? (useVolume ? min(MapRelOrigin.xz, VolRelOrigin.xz) : MapRelOrigin.xz) : VolRelOrigin.xz;
    vec2 boxMaxXZ = useGround ? (useVolume ? max(MapRelOrigin.xz, VolRelOrigin.xz) : MapRelOrigin.xz) : VolRelOrigin.xz;
    boxMaxXZ += vec2(MapSize);

    float tMin = 0.0;
    float tMax = tScene;

    if (abs(rayDir.y) > 1e-5) {
        float invY = 1.0 / rayDir.y;
        float t1 = unionMinY * invY;
        float t2 = unionMaxY * invY;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < unionMinY || 0.0 > unionMaxY) {
        discard;
    }

    if (abs(rayDir.x) > 1e-5) {
        float invX = 1.0 / rayDir.x;
        float t1 = boxMinXZ.x * invX;
        float t2 = boxMaxXZ.x * invX;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < boxMinXZ.x || 0.0 > boxMaxXZ.x) {
        discard;
    }
    if (abs(rayDir.z) > 1e-5) {
        float invZ = 1.0 / rayDir.z;
        float t1 = boxMinXZ.y * invZ;
        float t2 = boxMaxXZ.y * invZ;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < boxMinXZ.y || 0.0 > boxMaxXZ.y) {
        discard;
    }

    float marchSpan = tMax - tMin;
    if (marchSpan <= 0.005) {
        discard;
    }

    // Interleaved Gradient Noise per-pixel jitter eliminates step banding completely with zero flicker
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));

    // Progressive power-spaced raymarch across the FULL [tMin, tMax] span (up to 215 blocks, covering
    // both near corridors AND distant dungeons / Distant Horizons LODs from ANY camera elevation!).
    int steps = (marchSpan < 8.0) ? 10 : ((marchSpan < 48.0) ? 18 : 28);
    float invSteps = 1.0 / float(steps);
    float power = mix(1.0, 1.85, smoothstep(24.0, 160.0, marchSpan));
    float invMapSize = 1.0 / MapSize;
    int maxTexel = int(MapSize) - 1;
    float detailAmt = smoothstep(0.05, 0.30, abs(rayDir.y));

    vec3 accumColor = vec3(0.0);
    float transmittance = 1.0;
    float maxDenseHit = 0.0;
    float fogTravel = 0.0;

    float prevFrac = 0.0;
    for (int i = 0; i < 28; i++) {
        if (i >= steps) break;
        float nextFrac = pow(float(i + 1) * invSteps, power);
        float fracSpan = nextFrac - prevFrac;
        float stepLen = marchSpan * fracSpan;
        float t = tMin + marchSpan * (prevFrac + jitter * fracSpan);
        prevFrac = nextFrac;
        vec3 pRel = rayDir * t;

        float totalStepTau = 0.0;
        vec3 weightedCol = vec3(0.0);
        bool hitFog = false;

        // ── Layer A: Ground-hugging mist & Dense Sea-of-Clouds ──
        if (useGround && pRel.y >= FogYBounds.x && pRel.y <= FogYBounds.y) {
            vec2 localPosXZ = pRel.xz - MapRelOrigin.xz;
            vec2 mapUV = localPosXZ * invMapSize;
            if (mapUV.x > 0.001 && mapUV.x < 0.999 && mapUV.y > 0.001 && mapUV.y < 0.999) {
                vec4 geo = textureLod(Sampler2, mapUV, 0.0);
                float localMask = sampleWallTightMask(Sampler2, geo.a, localPosXZ, maxTexel);

                if (localMask > 0.003) {
                    float floorRelY = geo.r + MapRelOrigin.y;
                    float fogH = max(geo.g, 0.45);
                    float h = pRel.y - floorRelY;
                    vec4 gColSample = textureLod(Sampler3, mapUV, 0.0);
                    float denseFactor = gColSample.a;

                    // Gravity-fluid edge slump: fogH already carries the fluid-basin gravity curve from CPU;
                    // gently damp cloud-crest waves to zero along shallow shorelines and outer slumped toes
                    float fluidEdge = smoothstep(0.0, 0.85, localMask);
                    float slumpedH = fogH * mix(1.0, mix(0.65, 1.0, fluidEdge), denseFactor);

                    float maxH = slumpedH + denseFactor * 2.2 * fluidEdge;
                    if (h < maxH && h >= -0.45) {
                        float mipLod = clamp(log2(max(1.0, t * 0.10)) + (1.0 - detailAmt) * 2.2, 0.0, 5.0);
                        vec3 mistInfo = sampleMistField(CamWorldPos.xz + pRel.xz, mix(detailAmt, 1.0, denseFactor * 0.65), mipLod);

                        float topWave = denseFactor * fluidEdge * (mistInfo.z - 0.5) * min(3.2, slumpedH * 0.24);
                        float effTop = max(0.45, slumpedH + topWave);

                        if (h < effTop) {
                            float u = clamp(1.0 - max(h, 0.0) / effTop, 0.0, 1.0);
                            float mistVert = u * u;
                            float denseVert = smoothstep(0.0, 0.36, u);
                            float vertProfile = mix(mistVert, denseVert, denseFactor);
                            float localDen = geo.b;

                            if (vertProfile * localDen > 0.002) {
                                float crestLit = mix(1.07, 0.80, smoothstep(0.10, 0.88, u));
                                float swellShade = mix(0.88, 1.08, mistInfo.z);
                                vec3 denseTint = vec3(
                                        mix(0.95, 1.02, 1.0 - u),
                                        mix(0.97, 1.02, 1.0 - u),
                                        mix(1.03, 1.00, 1.0 - u));
                                vec3 gCol = gColSample.rgb * mix(
                                        vec3(mistInfo.y),
                                        denseTint * (crestLit * swellShade),
                                        denseFactor);

                                float nearClear = mix(1.0, smoothstep(0.45, 2.8, t), denseFactor);
                                float dampRate = mix(0.14, 0.035, denseFactor);
                                float horizonDamp = 1.0 / (1.0 + fogTravel * dampRate);

                                // Smooth zero-at-boundary optical extinction (no hard cutoff floor at edges!)
                                float mistSigma = localDen * (1.15 + 0.45 * localDen);
                                float denseSigma = localDen * (1.40 + 0.90 * localDen);
                                float sigma = mix(mistSigma, denseSigma, denseFactor);

                                // Feather the gravity-slumped vapor toe softly into the ground
                                float shapedMask = mix(localMask, localMask * sqrt(localMask), denseFactor);
                                float cloudDensityMod = mix(mistInfo.x, mix(0.82, 1.28, mistInfo.z), denseFactor);
                                float gTau = stepLen * vertProfile * shapedMask * nearClear * cloudDensityMod * sigma * horizonDamp;

                                totalStepTau += gTau;
                                weightedCol += gCol * gTau;
                                maxDenseHit = max(maxDenseHit, denseFactor * shapedMask);
                                hitFog = true;
                            }
                        }
                    }
                }
            }
        }

        // ── Layer B: 3D Floating / Room-Filling Volume Fog (VolumeFogSourceBlock) ──
        if (useVolume && pRel.y >= VolYBounds.x && pRel.y <= VolYBounds.y) {
            vec2 volPosXZ = pRel.xz - VolRelOrigin.xz;
            vec2 volUV = volPosXZ * invMapSize;
            if (volUV.x > 0.001 && volUV.x < 0.999 && volUV.y > 0.001 && volUV.y < 0.999) {
                vec4 vGeo = textureLod(Sampler4, volUV, 0.0);
                float vMask = sampleWallTightMask(Sampler4, vGeo.a, volPosXZ, maxTexel);

                if (vMask > 0.003) {
                    float vBotRelY = vGeo.r + VolRelOrigin.y;
                    float vHeight = max(vGeo.g, 0.5);
                    float hFromBot = pRel.y - vBotRelY;
                    float hFromTop = vHeight - hFromBot;
                    if (hFromBot > 0.0 && hFromTop > 0.0) {
                        float feather = min(1.8, vHeight * 0.32);
                        float vertFeather = smoothstep(0.0, feather, hFromBot) * smoothstep(0.0, feather, hFromTop);
                        float vDen = vGeo.b;
                        if (vertFeather * vDen > 0.002) {
                            float nearClear = smoothstep(0.55, 3.0, t);
                            float mipLod = clamp(log2(max(1.0, t * 0.09)), 0.0, 4.5);
                            vec2 mist3D = sampleMistField3D(CamWorldPos + pRel, mipLod);
                            vec3 vCol = textureLod(Sampler5, volUV, 0.0).rgb * mist3D.y;
                            float roomDamp = 1.0 / (1.0 + fogTravel * 0.035);
                            float sigmaVol = 0.055 + 0.095 * vDen;
                            float vTau = stepLen * vertFeather * vMask * nearClear * mist3D.x * sigmaVol * roomDamp;
                            totalStepTau += vTau;
                            weightedCol += vCol * vTau;
                            hitFog = true;
                        }
                    }
                }
            }
        }

        if (hitFog) {
            fogTravel += stepLen;
        }

        if (totalStepTau > 0.0005) {
            float stepAlpha = 1.0 - exp(-totalStepTau);
            vec3 stepCol = weightedCol / totalStepTau;
            accumColor += transmittance * stepAlpha * stepCol;
            transmittance *= (1.0 - stepAlpha);
            float minTrans = mix(0.20, 0.025, maxDenseHit);
            if (transmittance < minTrans) {
                break;
            }
        }
    }

    float rawAlpha = 1.0 - transmittance;
    if (rawAlpha <= 0.003) {
        discard;
    }

    float contactFade = smoothstep(0.0, 0.25, tScene);
    vec3 finalRGB = clamp(accumColor / rawAlpha, 0.0, 1.0) * ColorModulator.rgb;
    float baseCap = useVolume ? 0.74 : 0.68;
    float maxCap = mix(baseCap, 0.975, clamp(maxDenseHit, 0.0, 1.0));
    float finalAlpha = clamp(rawAlpha * contactFade * ColorModulator.a, 0.0, maxCap);
    if (finalAlpha <= 0.003) {
        discard;
    }

    fragColor = vec4(finalRGB, finalAlpha);
}
