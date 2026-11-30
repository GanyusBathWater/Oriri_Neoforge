#version 150

uniform sampler2D Sampler0; // Seamless mipmapped 3-channel FBM cloud noise (R=banks, G=swirls, B=wisps)
uniform sampler2D Sampler1; // Blitted exact-format 3D scene depth buffer
uniform sampler2D Sampler2; // Ground 289x289 RGBA16F heightfield: R=floorY-mapBaseY, G=fogHeight, B=density, A=mask
uniform sampler2D Sampler3; // Ground 289x289 RGBA8 sRGB-lit fog color: RGB=color
uniform sampler2D Sampler4; // Volume 289x289 RGBA16F 3D room map: R=bottomY-volBaseY, G=height, B=density, A=mask
uniform sampler2D Sampler5; // Volume 289x289 RGBA8 sRGB-lit room fog color: RGB=color

uniform mat4 InvProjMat;
uniform mat4 InvViewMat;
uniform vec4 ColorModulator;
uniform vec2 DepthBufferSize;
uniform vec3 CamWorldPos;   // Wrapped mod 256 camera XZ + exact Y
uniform vec3 MapRelOrigin;  // Ground map: (mapOriginX - camX, mapBaseY - camY, mapOriginZ - camZ)
uniform vec3 VolRelOrigin;  // Volume map: (volOriginX - camX, volBaseY - camY, volOriginZ - camZ)
uniform float MapSize;      // 289.0
uniform vec2 FogYBounds;    // Camera-relative (minFogY - camY, maxFogTopY - camY) for ground fog
uniform vec2 VolYBounds;    // Camera-relative (minBottomY - camY, maxTopY - camY) for 3D volume fog
uniform float HasGroundFog; // 1.0 if ground/biome fog active, else 0.0
uniform float HasVolumeFog; // 1.0 if 3D room/volume fog active, else 0.0
uniform float FogTime;

in vec2 vScreenUv;

out vec4 fragColor;

// Evaluates seamless 3-octave domain-warped world-space mist density & soft internal highlight.
// Uses explicit textureLod (100% safe inside non-uniform raymarch loops — zero 2x2 quad artifacts!).
vec2 sampleMistField(vec2 worldXZ, float detailAmt, float mipLod) {
    const float SCALE_1 = 12.0 / 256.0;    // 21.33-block billowing cloud banks
    const float SCALE_2 = 19.0 / 256.0;    // 13.47-block counter-drifting swirls (coprime to 12)
    const float SCALE_M =  4.0 / 256.0;    // 64.00-block macro atmospheric mist rivers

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
    return vec2(cloudMod, highlight);
}

// True 3D swirling mist field for tall room-filling & floating mid-air fog volumes:
// adds subtle vertical Y parallax across octaves so tall halls billow organically in 3D instead of streaking vertically.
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

// Evaluates one ground-fog texel at camera-relative height pRelY, returning its density contribution.
float evalGroundCorner(vec4 g, float pRelY, float belowTol) {
    if (g.a <= 0.003 || g.b <= 0.001) {
        return 0.0;
    }
    float floorRelY = g.r + MapRelOrigin.y;
    float fogH = max(g.g, 0.5);
    float h = pRelY - floorRelY;
    if (h >= fogH || h < belowTol) {
        return 0.0;
    }
    float u = clamp(1.0 - max(h, 0.0) / fogH, 0.0, 1.0);
    float vertProfile = u * u;
    if (vertProfile * g.b <= 0.002) {
        return 0.0;
    }
    float sigma = 0.42 + 0.54 * g.b;
    return vertProfile * g.a * sigma;
}

// Evaluates one 3D room-volume texel at camera-relative height pRelY, returning its density contribution.
float evalVolumeCorner(vec4 v, float pRelY) {
    if (v.a <= 0.003 || v.b <= 0.001) {
        return 0.0;
    }
    float vBotRelY = v.r + VolRelOrigin.y;
    float vHeight = max(v.g, 0.5);
    float hFromBot = pRelY - vBotRelY;
    float hFromTop = vHeight - hFromBot;
    if (hFromBot <= 0.0 || hFromTop <= 0.0) {
        return 0.0;
    }
    float feather = min(1.8, vHeight * 0.32);
    float vertFeather = smoothstep(0.0, feather, hFromBot) * smoothstep(0.0, feather, hFromTop);
    if (vertFeather * v.b <= 0.002) {
        return 0.0;
    }
    float sigmaVol = 0.055 + 0.095 * v.b;
    return vertFeather * v.a * sigmaVol;
}

void main() {
    bool useGround = (HasGroundFog > 0.5);
    bool useVolume = (HasVolumeFog > 0.5);
    if (!useGround && !useVolume) {
        discard;
    }

    vec2 screenUV = clamp(gl_FragCoord.xy / max(DepthBufferSize, vec2(1.0)), vec2(0.0005), vec2(0.9995));

    // 1. Reconstruct exact camera-relative 3D ray and scene hit distance from 3D depth buffer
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
    float tScene = (sceneDepth >= 0.99999) ? 155.0 : min(rawDist, 155.0);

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

    if (tMax <= tMin + 0.005) {
        discard;
    }

    float maxSpan = useVolume ? 52.0 : 44.0;
    float marchSpan = min(tMax - tMin, maxSpan);
    tMax = tMin + marchSpan;

    // Interleaved Gradient Noise per-pixel jitter eliminates step banding completely with zero flicker
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));

    int steps = (marchSpan < 6.0) ? 10 : 16;
    float stepLen = marchSpan / float(steps);
    float invMapSize = 1.0 / MapSize;
    float detailAmt = smoothstep(0.05, 0.30, abs(rayDir.y));

    vec3 accumColor = vec3(0.0);
    float transmittance = 1.0;

    for (int i = 0; i < 16; i++) {
        if (i >= steps) break;
        float t = tMin + (float(i) + jitter) * stepLen;
        vec3 pRel = rayDir * t;
        float distInSlab = t - tMin;

        float totalStepTau = 0.0;
        vec3 weightedCol = vec3(0.0);

        // ── Layer A: Ground-hugging fog (natural biomes + FogSourceBlock) ──
        if (useGround && pRel.y >= FogYBounds.x && pRel.y <= FogYBounds.y) {
            vec2 mapUV = (pRel.xz - MapRelOrigin.xz) * invMapSize;
            if (mapUV.x > 0.001 && mapUV.x < 0.999 && mapUV.y > 0.001 && mapUV.y < 0.999) {
                int maxIdx = int(MapSize) - 1;
                vec2 tc = (pRel.xz - MapRelOrigin.xz) - 0.5;
                ivec2 i0 = ivec2(floor(tc));
                vec2 f = fract(tc);

                ivec2 c00 = clamp(i0,                ivec2(0), ivec2(maxIdx));
                ivec2 c10 = clamp(i0 + ivec2(1, 0),  ivec2(0), ivec2(maxIdx));
                ivec2 c01 = clamp(i0 + ivec2(0, 1),  ivec2(0), ivec2(maxIdx));
                ivec2 c11 = clamp(i0 + ivec2(1, 1),  ivec2(0), ivec2(maxIdx));

                vec4 g00 = texelFetch(Sampler2, c00, 0);
                vec4 g10 = texelFetch(Sampler2, c10, 0);
                vec4 g01 = texelFetch(Sampler2, c01, 0);
                vec4 g11 = texelFetch(Sampler2, c11, 0);

                float maxMask = max(max(g00.a, g10.a), max(g01.a, g11.a));
                if (maxMask > 0.003) {
                    bool allValid = (g00.b > 0.001 && g10.b > 0.001 && g01.b > 0.001 && g11.b > 0.001);
                    float yMin = min(min(g00.r, g10.r), min(g01.r, g11.r));
                    float yMax = max(max(g00.r, g10.r), max(g01.r, g11.r));

                    float gBaseDen = 0.0;
                    vec3 gRawCol = vec3(0.0);

                    if (allValid && (yMax - yMin) <= 1.5) {
                        // Continuous surface (flat floors, gentle hills, 45-deg stairs): silky bilinear height interpolation
                        vec4 geo = textureLod(Sampler2, mapUV, 0.0);
                        gBaseDen = evalGroundCorner(geo, pRel.y, -0.35);
                        if (gBaseDen > 0.0005) {
                            gRawCol = textureLod(Sampler3, mapUV, 0.0).rgb;
                        }
                    } else {
                        // Height discontinuity (ceiling hole, floor hole, doorway, cliff):
                        // evaluate each corner at its own true floorY BEFORE blending so no fake vertical curtain forms!
                        float d00 = evalGroundCorner(g00, pRel.y, -0.12) * ((1.0 - f.x) * (1.0 - f.y));
                        float d10 = evalGroundCorner(g10, pRel.y, -0.12) * (f.x * (1.0 - f.y));
                        float d01 = evalGroundCorner(g01, pRel.y, -0.12) * ((1.0 - f.x) * f.y);
                        float d11 = evalGroundCorner(g11, pRel.y, -0.12) * (f.x * f.y);
                        gBaseDen = d00 + d10 + d01 + d11;
                        if (gBaseDen > 0.0005) {
                            vec3 colSum = vec3(0.0);
                            if (d00 > 0.0) colSum += texelFetch(Sampler3, c00, 0).rgb * d00;
                            if (d10 > 0.0) colSum += texelFetch(Sampler3, c10, 0).rgb * d10;
                            if (d01 > 0.0) colSum += texelFetch(Sampler3, c01, 0).rgb * d01;
                            if (d11 > 0.0) colSum += texelFetch(Sampler3, c11, 0).rgb * d11;
                            gRawCol = colSum / gBaseDen;
                        }
                    }

                    if (gBaseDen > 0.0005) {
                        float mipLod = clamp(log2(max(1.0, t * 0.10)) + (1.0 - detailAmt) * 2.2, 0.0, 5.0);
                        vec2 mistInfo = sampleMistField(CamWorldPos.xz + pRel.xz, detailAmt, mipLod);
                        vec3 gCol = gRawCol * mistInfo.y;
                        float horizonDamp = 1.0 / (1.0 + distInSlab * 0.14);
                        float gTau = stepLen * gBaseDen * mistInfo.x * horizonDamp;
                        totalStepTau += gTau;
                        weightedCol += gCol * gTau;
                    }
                }
            }
        }

        // ── Layer B: 3D Floating / Room-Filling Volume Fog (VolumeFogSourceBlock) ──
        if (useVolume && pRel.y >= VolYBounds.x && pRel.y <= VolYBounds.y) {
            vec2 volUV = (pRel.xz - VolRelOrigin.xz) * invMapSize;
            if (volUV.x > 0.001 && volUV.x < 0.999 && volUV.y > 0.001 && volUV.y < 0.999) {
                int maxIdx = int(MapSize) - 1;
                vec2 vtc = (pRel.xz - VolRelOrigin.xz) - 0.5;
                ivec2 vi0 = ivec2(floor(vtc));
                vec2 vf = fract(vtc);

                ivec2 vc00 = clamp(vi0,               ivec2(0), ivec2(maxIdx));
                ivec2 vc10 = clamp(vi0 + ivec2(1, 0), ivec2(0), ivec2(maxIdx));
                ivec2 vc01 = clamp(vi0 + ivec2(0, 1), ivec2(0), ivec2(maxIdx));
                ivec2 vc11 = clamp(vi0 + ivec2(1, 1), ivec2(0), ivec2(maxIdx));

                vec4 v00 = texelFetch(Sampler4, vc00, 0);
                vec4 v10 = texelFetch(Sampler4, vc10, 0);
                vec4 v01 = texelFetch(Sampler4, vc01, 0);
                vec4 v11 = texelFetch(Sampler4, vc11, 0);

                float vMaxMask = max(max(v00.a, v10.a), max(v01.a, v11.a));
                if (vMaxMask > 0.003) {
                    bool vAllValid = (v00.b > 0.001 && v10.b > 0.001 && v01.b > 0.001 && v11.b > 0.001);
                    float bMin = min(min(v00.r, v10.r), min(v01.r, v11.r));
                    float bMax = max(max(v00.r, v10.r), max(v01.r, v11.r));
                    float t00 = v00.r + v00.g;
                    float t10 = v10.r + v10.g;
                    float t01 = v01.r + v01.g;
                    float t11 = v11.r + v11.g;
                    float tMinV = min(min(t00, t10), min(t01, t11));
                    float tMaxV = max(max(t00, t10), max(t01, t11));

                    float vBaseDen = 0.0;
                    vec3 vRawCol = vec3(0.0);

                    if (vAllValid && (bMax - bMin) <= 1.5 && (tMaxV - tMinV) <= 1.5) {
                        vec4 vGeo = textureLod(Sampler4, volUV, 0.0);
                        vBaseDen = evalVolumeCorner(vGeo, pRel.y);
                        if (vBaseDen > 0.0005) {
                            vRawCol = textureLod(Sampler5, volUV, 0.0).rgb;
                        }
                    } else {
                        float vd00 = evalVolumeCorner(v00, pRel.y) * ((1.0 - vf.x) * (1.0 - vf.y));
                        float vd10 = evalVolumeCorner(v10, pRel.y) * (vf.x * (1.0 - vf.y));
                        float vd01 = evalVolumeCorner(v01, pRel.y) * ((1.0 - vf.x) * vf.y);
                        float vd11 = evalVolumeCorner(v11, pRel.y) * (vf.x * vf.y);
                        vBaseDen = vd00 + vd10 + vd01 + vd11;
                        if (vBaseDen > 0.0005) {
                            vec3 vColSum = vec3(0.0);
                            if (vd00 > 0.0) vColSum += texelFetch(Sampler5, vc00, 0).rgb * vd00;
                            if (vd10 > 0.0) vColSum += texelFetch(Sampler5, vc10, 0).rgb * vd10;
                            if (vd01 > 0.0) vColSum += texelFetch(Sampler5, vc01, 0).rgb * vd01;
                            if (vd11 > 0.0) vColSum += texelFetch(Sampler5, vc11, 0).rgb * vd11;
                            vRawCol = vColSum / vBaseDen;
                        }
                    }

                    if (vBaseDen > 0.0005) {
                        // Atmospheric & playable: keeps 0.6..3.0m around player clear, thickens smoothly across room
                        float nearClear = smoothstep(0.55, 3.0, t);
                        float mipLod = clamp(log2(max(1.0, t * 0.09)), 0.0, 4.5);
                        vec2 mist3D = sampleMistField3D(CamWorldPos + pRel, mipLod);
                        vec3 vCol = vRawCol * mist3D.y;
                        float roomDamp = 1.0 / (1.0 + distInSlab * 0.035);
                        float vTau = stepLen * vBaseDen * nearClear * mist3D.x * roomDamp;
                        totalStepTau += vTau;
                        weightedCol += vCol * vTau;
                    }
                }
            }
        }

        if (totalStepTau > 0.0005) {
            float stepAlpha = 1.0 - exp(-totalStepTau);
            vec3 stepCol = weightedCol / totalStepTau;
            accumColor += transmittance * stepAlpha * stepCol;
            transmittance *= (1.0 - stepAlpha);
            if (transmittance < 0.20) {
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
    float maxCap = useVolume ? 0.74 : 0.68;
    float finalAlpha = clamp(rawAlpha * contactFade * ColorModulator.a, 0.0, maxCap);
    if (finalAlpha <= 0.003) {
        discard;
    }

    fragColor = vec4(finalRGB, finalAlpha);
}
