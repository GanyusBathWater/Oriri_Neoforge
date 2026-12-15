#version 150

uniform sampler2D Sampler0;  // Seamless mipmapped 3-channel FBM cloud noise (R=banks, G=swirls, B=wisps)
uniform sampler2D Sampler1;  // Blitted exact-format 3D vanilla scene depth buffer
uniform sampler2D Sampler2;  // Near Ground 385x385 RGBA16F (1 block/texel): R=floorY-baseY, G=fogH, B=den, A=mask (-1=wall)
uniform sampler2D Sampler3;  // Near Ground 385x385 RGBA8 sRGB color + denseFactor in A
uniform sampler2D Sampler4;  // Near Volume 385x385 RGBA16F (1 block/texel): R=botY-baseY, G=height, B=den, A=mask (-1=wall)
uniform sampler2D Sampler5;  // Near Volume 385x385 RGBA8 sRGB room fog color
uniform sampler2D Sampler6;  // Optional Distant Horizons 3D LOD depth buffer (when DH is installed & active)
uniform sampler2D Sampler7;  // Far Ground/Biome/Dense 129x129 RGBA16F (8 blocks/texel -> 512-block radius on DH!)
uniform sampler2D Sampler8;  // Far Ground/Biome/Dense 129x129 RGBA8 sRGB color + denseFactor in A
uniform sampler2D Sampler9;  // Far 3D Volume 129x129 RGBA16F (8 blocks/texel -> 512-block radius on DH!)
uniform sampler2D Sampler10; // Far 3D Volume 129x129 RGBA8 sRGB room fog color

uniform mat4 InvProjMat;
uniform mat4 InvViewMat;
uniform mat4 DhInvProjMat;
uniform vec4 ColorModulator;
uniform vec2 DepthBufferSize;
uniform vec3 CamWorldPos;     // Wrapped mod 256 camera XZ + exact Y
uniform vec3 MapRelOrigin;    // Near ground map: (originX - camX, baseY - camY, originZ - camZ)
uniform vec3 VolRelOrigin;    // Near volume map: (originX - camX, baseY - camY, originZ - camZ)
uniform vec3 FarRelOrigin;    // Far ground/biome map (129x129 @ 8 blocks)
uniform vec3 FarVolRelOrigin; // Far 3D volume map (129x129 @ 8 blocks)
uniform float MapSize;        // 385.0
uniform float FarMapSize;     // 129.0
uniform float FarCellStep;    // 8.0
uniform vec2 FogYBounds;      // Camera-relative (minFogY - camY, maxFogTopY - camY) near ground
uniform vec2 VolYBounds;      // Camera-relative (minBotY - camY, maxTopY - camY) near volume
uniform vec2 FarFogYBounds;   // Camera-relative Y bounds for far ground/biome/dense
uniform vec2 FarVolYBounds;   // Camera-relative Y bounds for far 3D volume
uniform float HasGroundFog;   // 1.0 if near ground/dense/biome fog active
uniform float HasVolumeFog;   // 1.0 if near 3D volume fog active
uniform float HasFarGround;   // 1.0 if far 512-block DH ground/biome/dense fog active
uniform float HasFarVolume;   // 1.0 if far 512-block DH 3D volume fog active
uniform float HasDhDepth;     // 1.0 if Distant Horizons depth buffer is bound in Sampler6
uniform float FogTime;

in vec2 vScreenUv;

out vec4 fragColor;

// Evaluates seamless 2-octave domain-warped world-space mist density, macro swell & soft internal highlight.
vec3 sampleMistField(vec2 worldXZ, float detailAmt, float mipLod) {
    const float SCALE_1 = 6.0 / 256.0;
    const float SCALE_2 = 9.0 / 256.0;
    const float SCALE_M = 3.0 / 256.0;

    vec2 uv1 = worldXZ * SCALE_1 + vec2(FogTime * 0.009, FogTime * 0.0055);
    vec3 n1 = textureLod(Sampler0, uv1, mipLod).rgb;

    vec2 warp = (n1.rg - 0.5) * 0.22;
    vec2 uv2 = worldXZ * SCALE_2 + warp + vec2(-FogTime * 0.007, FogTime * 0.010);
    vec3 n2 = textureLod(Sampler0, uv2, mipLod).rgb;

    vec2 uvMacro = worldXZ * SCALE_M + vec2(FogTime * 0.0035, -FogTime * 0.0025);
    float macro = textureLod(Sampler0, uvMacro, max(0.0, mipLod - 1.0)).r;

    // Omit high-frequency wispy octave (n2.b) so tiny isolated puffs do not appear
    float mist = n1.r * 0.56 + n2.g * 0.44;
    float rawCloudMod = mix(0.80, 1.18, mist) * mix(0.88, 1.12, macro);
    float rawHighlight = mix(0.96, 1.03, mist);

    float cloudMod = mix(0.96, rawCloudMod, detailAmt);
    float highlight = mix(1.0, rawHighlight, detailAmt);
    return vec3(cloudMod, highlight, macro * 0.65 + n1.r * 0.35);
}

// True 3D swirling mist field for tall room-filling & floating mid-air fog volumes.
vec2 sampleMistField3D(vec3 worldPos, float mipLod) {
    const float SCALE_1 = 5.5 / 256.0;
    const float SCALE_2 = 8.5 / 256.0;

    vec2 yShift1 = vec2(worldPos.y * 0.014, -worldPos.y * 0.009);
    vec2 uv1 = worldPos.xz * SCALE_1 + yShift1 + vec2(FogTime * 0.008, FogTime * 0.0045);
    vec3 n1 = textureLod(Sampler0, uv1, mipLod).rgb;

    vec2 warp = (n1.rg - 0.5) * 0.22;
    vec2 yShift2 = vec2(-worldPos.y * 0.018, worldPos.y * 0.012);
    vec2 uv2 = worldPos.xz * SCALE_2 + yShift2 + warp + vec2(-FogTime * 0.006, FogTime * 0.0085);
    vec3 n2 = textureLod(Sampler0, uv2, mipLod).rgb;

    float mist = n1.r * 0.56 + n2.g * 0.44;
    float cloudMod = mix(0.80, 1.18, mist);
    float highlight = mix(0.96, 1.04, mist);
    return vec2(cloudMod, highlight);
}

// Wall-aware normalized bilinear mask & geometry sampler.
// Interpolates geo.rgb ONLY across valid floor texels (a > 0.003) so INVALID_Y (-99999)
// on holes/walls never corrupts floorY or draws bright contour outlines.
vec4 sampleWallTightGeo(sampler2D geoTex, vec4 bilinearGeo, vec2 posXZ, int maxTexel) {
    ivec2 cell = clamp(ivec2(floor(posXZ)), ivec2(0), ivec2(maxTexel));
    vec4 selfGeo = texelFetch(geoTex, cell, 0);
    float selfMask = selfGeo.a;
    if (selfMask < -0.5) {
        return vec4(bilinearGeo.rgb, 0.0);
    }
    float bilinearMask = bilinearGeo.a;
    if (abs(bilinearMask) <= 0.002 && selfMask <= 0.003) {
        return vec4(bilinearGeo.rgb, 0.0);
    }

    vec2 p = posXZ - 0.5;
    ivec2 b = ivec2(floor(p));
    vec2 f = clamp(p - vec2(b), 0.0, 1.0);
    ivec2 b0 = clamp(b, ivec2(0), ivec2(maxTexel));
    ivec2 b1 = clamp(b + 1, ivec2(0), ivec2(maxTexel));

    vec4 g00 = texelFetch(geoTex, ivec2(b0.x, b0.y), 0);
    vec4 g10 = texelFetch(geoTex, ivec2(b1.x, b0.y), 0);
    vec4 g01 = texelFetch(geoTex, ivec2(b0.x, b1.y), 0);
    vec4 g11 = texelFetch(geoTex, ivec2(b1.x, b1.y), 0);

    float m00 = g00.a, m10 = g10.a, m01 = g01.a, m11 = g11.a;
    float f00 = (1.0 - f.x) * (1.0 - f.y);
    float f10 = f.x * (1.0 - f.y);
    float f01 = (1.0 - f.x) * f.y;
    float f11 = f.x * f.y;

    // Valid-floor-only & height-coherent interpolation for geo.rgb:
    // Never mix floorY across >2.2-block jumps (e.g. indoor floor vs. outdoor roof surface haze),
    // otherwise bilinear filtering sweeps floorY through mid-air and draws vertical veils!
    float refY = (selfMask > 0.003) ? selfGeo.r
            : ((m00 > 0.003) ? g00.r : ((m10 > 0.003) ? g10.r : ((m01 > 0.003) ? g01.r : g11.r)));
    float vg00 = (m00 > 0.003 && abs(g00.r - refY) <= 2.2) ? f00 : 0.0;
    float vg10 = (m10 > 0.003 && abs(g10.r - refY) <= 2.2) ? f10 : 0.0;
    float vg01 = (m01 > 0.003 && abs(g01.r - refY) <= 2.2) ? f01 : 0.0;
    float vg11 = (m11 > 0.003 && abs(g11.r - refY) <= 2.2) ? f11 : 0.0;
    float vgSum = vg00 + vg10 + vg01 + vg11;
    vec3 safeRGB = (vgSum > 1e-4)
            ? (vg00 * g00.rgb + vg10 * g10.rgb + vg01 * g01.rgb + vg11 * g11.rgb) / vgSum
            : selfGeo.rgb;

    // If any valid neighbor has a >2.2-block height jump (e.g. ceiling hole vs roof),
    // fade out smoothly using vgSum so the boundary never forms a hard 1x1 square edge.
    bool hasHeightJump = (m00 > 0.003 && abs(g00.r - refY) > 2.2)
            || (m10 > 0.003 && abs(g10.r - refY) > 2.2)
            || (m01 > 0.003 && abs(g01.r - refY) > 2.2)
            || (m11 > 0.003 && abs(g11.r - refY) > 2.2);
    float heightFade = hasHeightJump ? smoothstep(0.0, 1.0, vgSum) : 1.0;

    if (selfMask <= 0.003) {
        if (m00 < -0.5 || m10 < -0.5 || m01 < -0.5 || m11 < -0.5) {
            return vec4(safeRGB, 0.0);
        }
        return vec4(safeRGB, clamp(bilinearMask, 0.0, 1.0) * heightFade);
    }

    if (bilinearMask > 0.995 && selfMask > 0.995) {
        return vec4(safeRGB, heightFade);
    }

    float w00 = (m00 < -0.5) ? 0.0 : f00;
    float w10 = (m10 < -0.5) ? 0.0 : f10;
    float w01 = (m01 < -0.5) ? 0.0 : f01;
    float w11 = (m11 < -0.5) ? 0.0 : f11;
    float wSum = w00 + w10 + w01 + w11;
    float safeMask = (wSum <= 1e-4) ? selfMask
            : clamp((w00 * m00 + w10 * m10 + w01 * m01 + w11 * m11) / wSum, 0.0, 1.0);
    return vec4(safeRGB, safeMask * heightFade);
}

float sampleWallTightMask(sampler2D geoTex, float bilinearMask, vec2 posXZ, int maxTexel) {
    return sampleWallTightGeo(geoTex, vec4(0.0, 0.0, 0.0, bilinearMask), posXZ, maxTexel).a;
}

// Helper: clip ray [tMin, tMax] against an axis-aligned box. Returns false if missed.
bool intersectRayAABB(vec3 rayDir, vec2 minXZ, vec2 maxXZ, vec2 boundsY, inout float tMin, inout float tMax) {
    if (abs(rayDir.y) > 1e-5) {
        float invY = 1.0 / rayDir.y;
        float t1 = boundsY.x * invY;
        float t2 = boundsY.y * invY;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < boundsY.x || 0.0 > boundsY.y) {
        return false;
    }
    if (abs(rayDir.x) > 1e-5) {
        float invX = 1.0 / rayDir.x;
        float t1 = minXZ.x * invX;
        float t2 = maxXZ.x * invX;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < minXZ.x || 0.0 > maxXZ.x) {
        return false;
    }
    if (abs(rayDir.z) > 1e-5) {
        float invZ = 1.0 / rayDir.z;
        float t1 = minXZ.y * invZ;
        float t2 = maxXZ.y * invZ;
        tMin = max(tMin, min(t1, t2));
        tMax = min(tMax, max(t1, t2));
    } else if (0.0 < minXZ.y || 0.0 > maxXZ.y) {
        return false;
    }
    return tMax > tMin + 0.005;
}

// Evaluates a single ground/dense/biome fog contribution at pRel. Returns vec4(rgb * tau, tau).
vec4 evalGroundFogSample(
        vec4 geo, vec4 gColSample, float localMask, float mapBaseRelY,
        vec3 pRel, float t, float stepLen, float detailAmt, float fogTravel,
        inout float maxDenseHit) {
    if (localMask <= 0.003) {
        return vec4(0.0);
    }
    float floorRelY = geo.r + mapBaseRelY;
    float fogH = max(geo.g, 0.45);
    float h = pRel.y - floorRelY;
    float denseFactor = gColSample.a;

    float fluidEdge = smoothstep(0.0, 0.85, localMask);
    float slumpedH = fogH * mix(1.0, mix(0.65, 1.0, fluidEdge), denseFactor);
    float maxH = slumpedH + denseFactor * 2.2 * fluidEdge;
    if (h >= maxH || h < -0.25) {
        return vec4(0.0);
    }

    float mipLod = clamp(log2(max(1.0, t * 0.10)) + (1.0 - detailAmt) * 2.2, 0.0, 5.0);
    vec3 mistInfo = sampleMistField(CamWorldPos.xz + pRel.xz, mix(detailAmt, 1.0, denseFactor * 0.65), mipLod);

    float waveAmp = mix(min(0.28, slumpedH * 0.20), min(3.2, slumpedH * 0.24), denseFactor);
    float topWave = fluidEdge * (mistInfo.z - 0.5) * waveAmp;
    float effTop = max(0.45, slumpedH + topWave);
    if (h >= effTop) {
        return vec4(0.0);
    }

    float u = clamp(1.0 - max(h, 0.0) / effTop, 0.0, 1.0);
    float mistVert = u * u;
    float denseVert = smoothstep(0.0, 0.36, u);
    // Feather the underside smoothly to 0 so viewing fog from below (through glass/water/ledges) never shows a sharp contour
    float botFade = smoothstep(-0.12, 0.22, h);
    float vertProfile = mix(mistVert, denseVert, denseFactor) * botFade;
    float localDen = geo.b;
    if (vertProfile * localDen <= 0.002) {
        return vec4(0.0);
    }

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
    float dampRate = mix(0.12, 0.035, denseFactor);
    float horizonDamp = 1.0 / (1.0 + fogTravel * dampRate);

    float mistSigma = localDen * (1.15 + 0.45 * localDen);
    float denseSigma = localDen * (1.40 + 0.90 * localDen);
    float sigma = mix(mistSigma, denseSigma, denseFactor);

    float shapedMask = localMask * localMask;
    float cloudDensityMod = mix(mistInfo.x, mix(0.82, 1.28, mistInfo.z), denseFactor);
    float gTau = stepLen * vertProfile * shapedMask * nearClear * cloudDensityMod * sigma * horizonDamp;

    maxDenseHit = max(maxDenseHit, denseFactor * shapedMask);
    return vec4(gCol * gTau, gTau);
}

// Evaluates a single 3D floating/room volume fog contribution at pRel. Returns vec4(rgb * tau, tau).
vec4 evalVolumeFogSample(
        vec4 vGeo, vec3 vColRaw, float vMask, float volBaseRelY,
        vec3 pRel, float t, float stepLen, float fogTravel) {
    if (vMask <= 0.003) {
        return vec4(0.0);
    }
    float vBotRelY = vGeo.r + volBaseRelY;
    float vHeight = max(vGeo.g, 0.5);
    float hFromBot = pRel.y - vBotRelY;
    float hFromTop = vHeight - hFromBot;
    if (hFromBot <= 0.0 || hFromTop <= 0.0) {
        return vec4(0.0);
    }
    float feather = min(1.8, vHeight * 0.32);
    float vertFeather = smoothstep(0.0, feather, hFromBot) * smoothstep(0.0, feather, hFromTop);
    float vDen = vGeo.b;
    if (vertFeather * vDen <= 0.002) {
        return vec4(0.0);
    }
    float nearClear = smoothstep(0.55, 3.0, t);
    float mipLod = clamp(log2(max(1.0, t * 0.09)), 0.0, 4.5);
    vec2 mist3D = sampleMistField3D(CamWorldPos + pRel, mipLod);
    vec3 vCol = vColRaw * mist3D.y;
    float roomDamp = 1.0 / (1.0 + fogTravel * 0.025);
    float sigmaVol = vDen * (0.145 + 0.075 * vDen);
    float shapedVMask = vMask * vMask;
    float vTau = stepLen * vertFeather * shapedVMask * nearClear * mist3D.x * sigmaVol * roomDamp;
    return vec4(vCol * vTau, vTau);
}

void main() {
    bool useGround = (HasGroundFog > 0.5);
    bool useVolume = (HasVolumeFog > 0.5);
    bool useFarGround = (HasFarGround > 0.5);
    bool useFarVolume = (HasFarVolume > 0.5);
    if (!useGround && !useVolume && !useFarGround && !useFarVolume) {
        discard;
    }

    vec2 screenUV = clamp(gl_FragCoord.xy / max(DepthBufferSize, vec2(1.0)), vec2(0.0005), vec2(0.9995));

    // 1. Reconstruct exact camera-relative 3D ray and scene hit distance (vanilla depth + Distant Horizons LOD depth!)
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
    bool hitSolidSurface = (sceneDepth < 0.99999);
    float tScene = hitSolidSurface ? min(rawDist, 490.0) : 490.0;

    // Beyond vanilla render distance: read Distant Horizons' exact 3D LOD depth buffer up to 490 blocks!
    if (!hitSolidSurface && HasDhDepth > 0.5) {
        float dhDepth = textureLod(Sampler6, screenUV, 0.0).r;
        if (dhDepth > 0.0001 && dhDepth < 0.99999) {
            vec4 dhClip = vec4(screenUV * 2.0 - 1.0, dhDepth * 2.0 - 1.0, 1.0);
            vec4 dhViewH = DhInvProjMat * dhClip;
            vec3 dhViewPos = dhViewH.xyz / max(abs(dhViewH.w), 1e-6);
            float dhDist = length(dhViewPos);
            tScene = min(dhDist, 490.0);
            hitSolidSurface = (dhDist < 488.0);
        }
    }

    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float detailAmt = smoothstep(0.05, 0.30, abs(rayDir.y));

    vec3 accumColor = vec3(0.0);
    float transmittance = 1.0;
    float maxDenseHit = 0.0;
    float fogTravel = 0.0;
    float invMapSize = 1.0 / MapSize;
    int maxTexel = int(MapSize) - 1;

    // 2. PASS A: Crisp Near/Mid-Range Raymarch (385x385 @ 1 block -> 192-block radius: Ground, Dense, Near Biome & 3D Volume)
    if (useGround || useVolume) {
        float unionMinY = useGround ? (useVolume ? min(FogYBounds.x, VolYBounds.x) : FogYBounds.x) : VolYBounds.x;
        float unionMaxY = useGround ? (useVolume ? max(FogYBounds.y, VolYBounds.y) : FogYBounds.y) : VolYBounds.y;
        vec2 boxMinXZ = useGround ? (useVolume ? min(MapRelOrigin.xz, VolRelOrigin.xz) : MapRelOrigin.xz) : VolRelOrigin.xz;
        vec2 boxMaxXZ = (useGround ? (useVolume ? max(MapRelOrigin.xz, VolRelOrigin.xz) : MapRelOrigin.xz) : VolRelOrigin.xz) + vec2(MapSize);

        float tMin = 0.0;
        float tMax = min(tScene, 215.0);
        if (intersectRayAABB(rayDir, boxMinXZ, boxMaxXZ, vec2(unionMinY, unionMaxY), tMin, tMax)) {
            float marchSpan = tMax - tMin;
            int steps = (marchSpan < 48.0)
                    ? clamp(int(ceil(marchSpan / 0.55)), 12, 56)
                    : 36;
            float invSteps = 1.0 / float(steps);
            float power = mix(1.0, 1.85, smoothstep(24.0, 160.0, marchSpan));

            float prevFrac = 0.0;
            for (int i = 0; i < 56; i++) {
                if (i >= steps) break;
                float nextFrac = pow(float(i + 1) * invSteps, power);
                float fracSpan = nextFrac - prevFrac;
                float stepLen = marchSpan * fracSpan;
                float t = tMin + marchSpan * (prevFrac + jitter * fracSpan);
                prevFrac = nextFrac;
                vec3 pRel = rayDir * t;

                float totalStepTau = 0.0;
                vec3 weightedCol = vec3(0.0);

                if (useGround && pRel.y >= FogYBounds.x && pRel.y <= FogYBounds.y) {
                    vec2 localPosXZ = pRel.xz - MapRelOrigin.xz;
                    vec2 mapUV = localPosXZ * invMapSize;
                    if (mapUV.x > 0.001 && mapUV.x < 0.999 && mapUV.y > 0.001 && mapUV.y < 0.999) {
                        vec4 rawGeo = textureLod(Sampler2, mapUV, 0.0);
                        vec4 geo = sampleWallTightGeo(Sampler2, rawGeo, localPosXZ, maxTexel);
                        float localMask = geo.a;
                        if (localMask > 0.003) {
                            vec4 gColSample = textureLod(Sampler3, mapUV, 0.0);
                            vec4 res = evalGroundFogSample(geo, gColSample, localMask, MapRelOrigin.y,
                                    pRel, t, stepLen, detailAmt, fogTravel, maxDenseHit);
                            totalStepTau += res.a;
                            weightedCol += res.rgb;
                        }
                    }
                }

                if (useVolume && pRel.y >= VolYBounds.x && pRel.y <= VolYBounds.y) {
                    vec2 volPosXZ = pRel.xz - VolRelOrigin.xz;
                    vec2 volUV = volPosXZ * invMapSize;
                    if (volUV.x > 0.001 && volUV.x < 0.999 && volUV.y > 0.001 && volUV.y < 0.999) {
                        vec4 rawVGeo = textureLod(Sampler4, volUV, 0.0);
                        vec4 vGeo = sampleWallTightGeo(Sampler4, rawVGeo, volPosXZ, maxTexel);
                        float vMask = vGeo.a;
                        if (vMask > 0.003) {
                            vec3 vColRaw = textureLod(Sampler5, volUV, 0.0).rgb;
                            vec4 res = evalVolumeFogSample(vGeo, vColRaw, vMask, VolRelOrigin.y,
                                    pRel, t, stepLen, fogTravel);
                            totalStepTau += res.a;
                            weightedCol += res.rgb;
                        }
                    }
                }

                if (totalStepTau > 0.0005) {
                    fogTravel += stepLen;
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

            // Downward-only surface-grazing endpoint guard ONLY for far terrain (> 48 blocks)
            // where raymarch steps are coarser; near range (< 48 blocks) already uses 0.55-block steps
            // so walls and hole rims never get artificial bright horizontal bands.
            float nearDownFactor = smoothstep(-0.12, -0.32, rayDir.y);
            if (useGround && hitSolidSurface && nearDownFactor > 0.005 && tScene > 48.0 && tScene <= 198.0 && transmittance > 0.25 && fogTravel < 2.4) {
                vec3 pHit = rayDir * max(0.2, tScene - 0.35);
                if (pHit.y >= FogYBounds.x && pHit.y <= FogYBounds.y) {
                    vec2 localPosXZ = pHit.xz - MapRelOrigin.xz;
                    vec2 mapUV = localPosXZ * invMapSize;
                    if (mapUV.x > 0.001 && mapUV.x < 0.999 && mapUV.y > 0.001 && mapUV.y < 0.999) {
                        vec4 rawGeo = textureLod(Sampler2, mapUV, 0.0);
                        vec4 geo = sampleWallTightGeo(Sampler2, rawGeo, localPosXZ, maxTexel);
                        float localMask = geo.a;
                        if (localMask > 0.003) {
                            float floorRelY = geo.r + MapRelOrigin.y;
                            float fogH = max(geo.g, 0.45);
                            float hHit = pHit.y - floorRelY;
                            if (hHit >= -0.25 && hHit < fogH) {
                                float chordLen = clamp((fogH - max(0.0, hHit)) / max(-rayDir.y, 0.25), 0.4, 4.0);
                                float missingWeight = smoothstep(2.4, 0.0, fogTravel) * nearDownFactor;
                                float missingLen = max(0.0, chordLen - fogTravel) * missingWeight;
                                if (missingLen > 0.1) {
                                    vec4 gColSample = textureLod(Sampler3, mapUV, 0.0);
                                    vec4 res = evalGroundFogSample(geo, gColSample, localMask, MapRelOrigin.y,
                                            pHit, tScene, missingLen, detailAmt, fogTravel, maxDenseHit);
                                    if (res.a > 0.0005) {
                                        float stepAlpha = 1.0 - exp(-res.a);
                                        accumColor += transmittance * stepAlpha * (res.rgb / res.a);
                                        transmittance *= (1.0 - stepAlpha);
                                        fogTravel += missingLen;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. PASS B: Far-Horizon Distant Horizons LOD Pass (129x129 @ 8 blocks -> 512-block radius!)
    //    Covers Distant Horizons biome ground haze (Elderwoods, Beach, Swamp, Valley, Plains) AND
    //    cached far Normal FogSource, Dense FogSource, and 3D Volume FogSource out to ~480 blocks!
    float minTransFinal = mix(0.20, 0.025, maxDenseHit);
    if ((useFarGround || useFarVolume) && transmittance > minTransFinal && tScene > 18.0) {
        float farSpanWorld = FarMapSize * FarCellStep;
        float invFarWorld = 1.0 / farSpanWorld;

        // 3a. Far Ground / Biome / Dense LOD raymarch + analytic terrain-hit integration
        if (useFarGround) {
            float tFMin = 18.0;
            float tFMax = tScene;
            if (intersectRayAABB(rayDir, FarRelOrigin.xz, FarRelOrigin.xz + vec2(farSpanWorld), FarFogYBounds, tFMin, tFMax)) {
                float farSpan = tFMax - tFMin;
                int fSteps = (farSpan < 40.0) ? 8 : 14;
                float invFSteps = 1.0 / float(fSteps);
                float fPower = mix(1.0, 1.55, smoothstep(40.0, 260.0, farSpan));
                float farFogTravel = 0.0;

                float prevF = 0.0;
                for (int i = 0; i < 14; i++) {
                    if (i >= fSteps) break;
                    float nextF = pow(float(i + 1) * invFSteps, fPower);
                    float fFrac = nextF - prevF;
                    float stepLen = farSpan * fFrac;
                    float t = tFMin + farSpan * (prevF + jitter * fFrac);
                    prevF = nextF;
                    vec3 pRel = rayDir * t;

                    if (pRel.y >= FarFogYBounds.x && pRel.y <= FarFogYBounds.y) {
                        vec2 farUV = (pRel.xz - FarRelOrigin.xz) * invFarWorld;
                        if (farUV.x > 0.004 && farUV.x < 0.996 && farUV.y > 0.004 && farUV.y < 0.996) {
                            vec4 fGeo = textureLod(Sampler7, farUV, 0.0);
                            float fMask = clamp(fGeo.a, 0.0, 1.0);
                            if (fMask > 0.003) {
                                vec4 fColSample = textureLod(Sampler8, farUV, 0.0);
                                vec4 res = evalGroundFogSample(fGeo, fColSample, fMask, FarRelOrigin.y,
                                        pRel, t, stepLen, detailAmt * 0.5, fogTravel + farFogTravel, maxDenseHit);
                                if (res.a > 0.0005) {
                                    farFogTravel += stepLen;
                                    float stepAlpha = 1.0 - exp(-res.a);
                                    accumColor += transmittance * stepAlpha * (res.rgb / res.a);
                                    transmittance *= (1.0 - stepAlpha);
                                    if (transmittance < mix(0.20, 0.025, maxDenseHit)) {
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }

                // Downward-only surface-grazing analytic integration at Distant Horizons terrain hit:
                // Only activates on downward-sloping rays (rayDir.y < -0.08) and evaluates at exact pHit.y
                // so vertical tree trunks & walls stay 100% stripe-free while distant lakes/valleys stay smooth!
                float farDownFactor = smoothstep(-0.08, -0.25, rayDir.y);
                if (hitSolidSurface && farDownFactor > 0.005 && transmittance > 0.22 && farFogTravel < 2.6) {
                    vec3 pHit = rayDir * max(18.0, tScene - 0.5);
                    if (pHit.y >= FarFogYBounds.x && pHit.y <= FarFogYBounds.y) {
                        vec2 farUV = (pHit.xz - FarRelOrigin.xz) * invFarWorld;
                        if (farUV.x > 0.004 && farUV.x < 0.996 && farUV.y > 0.004 && farUV.y < 0.996) {
                            vec4 fGeo = textureLod(Sampler7, farUV, 0.0);
                            float fMask = clamp(fGeo.a, 0.0, 1.0);
                            if (fMask > 0.003) {
                                float floorRelY = fGeo.r + FarRelOrigin.y;
                                float fogH = max(fGeo.g, 0.5);
                                float hHit = pHit.y - floorRelY;
                                if (hHit >= -0.45 && hHit < fogH) {
                                    float chordLen = clamp((fogH - max(0.0, hHit)) / max(-rayDir.y, 0.14), 0.5, 14.0);
                                    float missingWeight = smoothstep(2.6, 0.0, farFogTravel) * farDownFactor;
                                    float missingLen = max(0.0, chordLen - farFogTravel) * missingWeight;
                                    if (missingLen > 0.1) {
                                        vec4 fColSample = textureLod(Sampler8, farUV, 0.0);
                                        vec4 res = evalGroundFogSample(fGeo, fColSample, fMask, FarRelOrigin.y,
                                                pHit, tScene, missingLen, detailAmt * 0.4, fogTravel + farFogTravel, maxDenseHit);
                                        if (res.a > 0.0005) {
                                            float stepAlpha = 1.0 - exp(-res.a);
                                            accumColor += transmittance * stepAlpha * (res.rgb / res.a);
                                            transmittance *= (1.0 - stepAlpha);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3b. Far 3D Volume FogSource LOD raymarch (160..480 blocks on Distant Horizons!)
        if (useFarVolume && transmittance > 0.20 && tScene > 155.0) {
            float tVMin = 155.0;
            float tVMax = tScene;
            if (intersectRayAABB(rayDir, FarVolRelOrigin.xz, FarVolRelOrigin.xz + vec2(farSpanWorld), FarVolYBounds, tVMin, tVMax)) {
                float vSpan = tVMax - tVMin;
                int vSteps = 10;
                float stepLen = vSpan / float(vSteps);
                for (int i = 0; i < 10; i++) {
                    float t = tVMin + (float(i) + jitter) * stepLen;
                    vec3 pRel = rayDir * t;
                    if (pRel.y >= FarVolYBounds.x && pRel.y <= FarVolYBounds.y) {
                        vec2 fvUV = (pRel.xz - FarVolRelOrigin.xz) * invFarWorld;
                        if (fvUV.x > 0.004 && fvUV.x < 0.996 && fvUV.y > 0.004 && fvUV.y < 0.996) {
                            vec4 fvGeo = textureLod(Sampler9, fvUV, 0.0);
                            float fvMask = clamp(fvGeo.a, 0.0, 1.0);
                            if (fvMask > 0.003) {
                                vec3 fvColRaw = textureLod(Sampler10, fvUV, 0.0).rgb;
                                vec4 res = evalVolumeFogSample(fvGeo, fvColRaw, fvMask, FarVolRelOrigin.y,
                                        pRel, t, stepLen, fogTravel);
                                if (res.a > 0.0005) {
                                    fogTravel += stepLen;
                                    float stepAlpha = 1.0 - exp(-res.a);
                                    accumColor += transmittance * stepAlpha * (res.rgb / res.a);
                                    transmittance *= (1.0 - stepAlpha);
                                    if (transmittance < 0.20) {
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    float rawAlpha = 1.0 - transmittance;
    if (rawAlpha <= 0.003) {
        discard;
    }

    float contactFade = smoothstep(0.0, 0.25, tScene);
    vec3 finalRGB = clamp(accumColor / rawAlpha, 0.0, 1.0) * ColorModulator.rgb;
    float baseCap = (useVolume || useFarVolume) ? 0.74 : 0.68;
    float maxCap = mix(baseCap, 0.975, clamp(maxDenseHit, 0.0, 1.0));
    float finalAlpha = clamp(rawAlpha * contactFade * ColorModulator.a, 0.0, maxCap);
    if (finalAlpha <= 0.003) {
        discard;
    }

    fragColor = vec4(finalRGB, finalAlpha);
}
