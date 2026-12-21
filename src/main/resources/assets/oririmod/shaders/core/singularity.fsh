#version 150

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D SkyAtlas;
uniform sampler2D DhDepth;

uniform mat4 InvProj;
uniform mat4 Proj;
uniform mat4 BhFromView;
uniform mat4 ViewFromBh;
uniform mat4 ViewToWorld;

// ModeParams: x=renderMode (0=skyBake, 1=skyDirect/postWorld, 2=entity), y=quality (1=HIGH, 0=LOW),
//             z=hasSkyAtlas (1=yes, 0=no), w=lensingMode (1=full, 0=local)
uniform vec4 ModeParams;
// DiskParams: x=diskInner (r_s), y=diskOuter (r_s), z=localDistortRadius (r_s), w=timeSeconds
uniform vec4 DiskParams;
// FxParams:   x=gapProbe (1=on), y=hasSceneDepth (1=yes), z=visibilityFade (0..1), w=blackoutProgress (0..1)
uniform vec4 FxParams;
// PatchParams: x=halfYawRad, y=halfPitchRad, z=bhDistRs, w=diskTiltRad (used in sky modes)
uniform vec4 PatchParams;
// SkyParams:   x=angularScale (0.5 = 2x visual size), y=hasDhDepth (1=yes, 0=no), z=skyDyeStrength (0..1), w=reserved
uniform vec4 SkyParams;
// MorphParams: x=holeMorph (0=black hole, 1=white hole), y=collapseScale (1=normal, 0.08=pinch),
//              z=shockwaveRadius (r_s units, 0=off), w=flashBoost (0..1 tension/bounce glow)
uniform vec4 MorphParams;

uniform vec3 RingColor;
uniform vec3 InnerColor;
uniform vec3 OuterColor;
uniform vec3 SkyTop;
uniform vec3 SkyHorizon;

in vec2 texCoord;
out vec4 fragColor;

const float PI = 3.14159265359;
const float TWO_PI = 6.28318530718;
const float B_CRIT = 2.59807621135; // 3*sqrt(3)/2 — exact Schwarzschild shadow radius in r_s units

// -----------------------------------------------------------------------------
// Noise helpers for lush, azimuthally even swirling accretion disk plasma
// -----------------------------------------------------------------------------
float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbmDisk(vec2 p, bool highQuality) {
    float v = 0.0;
    float amp = 0.55;
    v += amp * valueNoise(p);
    p = p * 2.07 + vec2(17.1, 31.7);
    amp *= 0.5;
    v += amp * valueNoise(p);
    if (highQuality) {
        p = p * 2.03 + vec2(43.2, 11.9);
        amp *= 0.5;
        v += amp * valueNoise(p);
    }
    return v;
}

// -----------------------------------------------------------------------------
// 3x2 Cubemap Atlas sampler (matches SkyAtlasRenderer.java exact face bases)
// -----------------------------------------------------------------------------
vec3 sampleSkyAtlas(vec3 d) {
    vec3 a = abs(d);
    float u, v;
    float col, row;

    if (a.x >= a.y && a.x >= a.z) {
        if (d.x > 0.0) {
            // Face 0 (+X): right=+Z, up=+Y
            u = 0.5 + 0.5 * (d.z / d.x);
            v = 0.5 + 0.5 * (d.y / d.x);
            col = 0.0; row = 0.0;
        } else {
            // Face 1 (-X): right=-Z, up=+Y
            u = 0.5 + 0.5 * (d.z / d.x);
            v = 0.5 + 0.5 * (d.y / (-d.x));
            col = 1.0; row = 0.0;
        }
    } else if (a.y >= a.x && a.y >= a.z) {
        if (d.y > 0.0) {
            // Face 2 (+Y): right=+X, up=+Z
            u = 0.5 + 0.5 * (d.x / d.y);
            v = 0.5 + 0.5 * (d.z / d.y);
            col = 2.0; row = 0.0;
        } else {
            // Face 3 (-Y): right=+X, up=-Z
            u = 0.5 + 0.5 * (d.x / (-d.y));
            v = 0.5 + 0.5 * (d.z / d.y);
            col = 0.0; row = 1.0;
        }
    } else {
        if (d.z > 0.0) {
            // Face 4 (+Z): right=-X, up=+Y
            u = 0.5 + 0.5 * (-d.x / d.z);
            v = 0.5 + 0.5 * (d.y / d.z);
            col = 1.0; row = 1.0;
        } else {
            // Face 5 (-Z): right=+X, up=+Y
            u = 0.5 + 0.5 * (d.x / (-d.z));
            v = 0.5 + 0.5 * (d.y / (-d.z));
            col = 2.0; row = 1.0;
        }
    }

    // Half-texel inset prevents bleeding between adjacent faces in 512px tiles
    const float pad = 0.5 / 512.0;
    u = clamp(u, pad, 1.0 - pad);
    v = clamp(v, pad, 1.0 - pad);

    vec2 atlasUv = vec2((col + u) / 3.0, (row + v) / 2.0);
    return texture(SkyAtlas, atlasUv).rgb;
}

vec3 sampleSkyGradient(vec3 worldDir) {
    float h = clamp(worldDir.y, 0.0, 1.0);
    float below = clamp(-worldDir.y, 0.0, 1.0);
    vec3 upper = mix(SkyHorizon, SkyTop, pow(max(h, 1e-4), 0.55));
    return mix(upper, SkyHorizon * 0.35, smoothstep(0.0, 0.45, below));
}

// -----------------------------------------------------------------------------
// Reconstruct view-space position from depth buffer (Entity Mode)
// -----------------------------------------------------------------------------
vec3 reconstructViewPos(vec2 uv, float depthVal) {
    vec4 ndc = vec4(uv * 2.0 - 1.0, depthVal * 2.0 - 1.0, 1.0);
    vec4 viewP = InvProj * ndc;
    return viewP.xyz / max(abs(viewP.w), 1e-6) * sign(viewP.w);
}

// -----------------------------------------------------------------------------
// Stylized, azimuthally even, gap-free accretion disk shading
// Returns vec4(emissiveRGB, opacity)
// `crossingOrder` = 0 for primary disk hit, >= 1 for tightly lensed secondary hits
// -----------------------------------------------------------------------------
vec4 shadeDisk(vec2 xz, float r, float rInner, float rOuter, float timeSec, bool highQuality, int crossingOrder, float holeMorph) {
    if (r < 1.02 || r > rOuter) {
        return vec4(0.0);
    }

    // Normalized radial coordinates
    float tOuter = clamp((r - rInner) / max(rOuter - rInner, 0.001), 0.0, 1.0);
    float angle = atan(xz.y, xz.x);

    // Differential orbital swirl: smoothly crossfade inward black-hole swirl -> outward white-hole stream
    float omega = 1.45 / pow(max(r * 0.45, 0.6), 1.15);
    float twistIn  = angle - timeSec * omega + 3.8 * log(max(r, 1.02));
    float twistOut = angle + timeSec * omega * 1.15 - 3.2 * log(max(r, 1.02));

    vec2 ringCoordIn  = vec2(cos(twistIn),  sin(twistIn))  * (1.2 + 0.35 * r) + vec2(r * 1.45, -timeSec * 0.18);
    vec2 ringCoordOut = vec2(cos(twistOut), sin(twistOut)) * (1.2 + 0.35 * r) + vec2(r * 1.45,  timeSec * 0.32);

    float nIn  = fbmDisk(ringCoordIn, highQuality);
    float nOut = (holeMorph > 0.01) ? fbmDisk(ringCoordOut, highQuality) : nIn;
    float n1 = mix(nIn, nOut, holeMorph);

    vec2 ringCoord2 = vec2(cos(twistIn * 2.0), sin(twistIn * 2.0)) * (0.9 + 0.25 * r) + vec2(r * 2.6, timeSec * 0.12);
    float n2 = highQuality ? valueNoise(ringCoord2) : n1;

    // Anti-alias high-frequency swirl/lanes on tightly lensed inner/secondary orbits to prevent stipple moire
    float detailFilter = smoothstep(1.35, rInner * 1.25, r) * (crossingOrder == 0 ? 1.0 : 0.32);

    // Concentric luminous plasma lanes (inward wave for black hole, outward wave for white hole)
    float lanesIn  = 0.55 + 0.45 * sin(r * 4.8 - timeSec * 1.4 + n1 * 3.2);
    float lanesOut = 0.55 + 0.45 * sin(r * 4.8 + timeSec * 2.2 - n1 * 3.0);
    float rawLanes = mix(lanesIn, lanesOut, holeMorph);
    float lanes = mix(0.85, rawLanes, detailFilter);
    float rawSwirl = mix(0.62, 1.38, clamp(0.65 * n1 + 0.35 * n2, 0.0, 1.0));
    float swirl = mix(1.02, rawSwirl, detailFilter);
    float textureFactor = mix(0.78, 1.24, lanes) * swirl;

    // Smooth radial temperature palette: RingColor (innermost) -> InnerColor -> OuterColor
    vec3 col;
    if (r < rInner) {
        float p = clamp((r - 1.02) / max(rInner - 1.02, 0.001), 0.0, 1.0);
        col = mix(RingColor * 1.45, InnerColor * 1.32, smoothstep(0.0, 0.85, p));
        // Black hole darkens smoothly toward horizon; white hole stays luminous right up to its blazing core
        float horizonRamp = smoothstep(1.06, 1.72, r);
        col *= mix(mix(0.0, 1.15, horizonRamp), mix(1.15, 1.28, horizonRamp), holeMorph);
    } else {
        vec3 hotCol = mix(RingColor * 1.25, InnerColor * 1.2, smoothstep(0.0, 0.22, tOuter));
        col = mix(hotCol, OuterColor, pow(max(tOuter, 1e-4), 0.72));
        col *= mix(1.22, 0.38, smoothstep(0.28, 1.0, tOuter));
    }

    // In White Hole mode, lift the core & inner-to-mid disk edges strongly toward luminous white
    // while keeping the chosen color palette glowing cleanly through the outer disk
    vec3 whiteTint = mix(RingColor, vec3(1.0, 0.99, 0.97), 0.68) * 1.38;
    vec3 whiteLift = mix(col, whiteTint, clamp(0.62 - 0.38 * tOuter, 0.14, 0.68));
    col = mix(col, whiteLift, holeMorph) * textureFactor;

    // Opacity profile (identical gap-free sealing in both Black Hole & White Hole modes)
    float outerFade = 1.0 - smoothstep(0.56, 1.0, tOuter);
    float innerRamp = mix(smoothstep(1.04, 1.48, r), smoothstep(1.02, 1.22, r), holeMorph);
    float baseAlpha = innerRamp * 0.99 * outerFade;
    float noisyAlpha = clamp(baseAlpha * mix(0.90, 1.10, mix(0.5, n1, detailFilter)), 0.0, 1.0);

    float bodySolid = innerRamp * (1.0 - smoothstep(0.45, 0.72, tOuter));
    float alpha = max(noisyAlpha, bodySolid * 0.98);

    return vec4(col, alpha);
}

// Half-thickness of the volumetric disk slab for edge-on continuity
float diskHalfThickness(float r, float rInner, float rOuter) {
    float t = clamp((r - rInner) / max(rOuter - rInner, 0.001), 0.0, 1.0);
    return mix(0.09, 0.24, t) * (1.0 - smoothstep(0.75, 1.0, t));
}

// -----------------------------------------------------------------------------
// Background lookup helper for escaped rays
// -----------------------------------------------------------------------------
vec4 sampleBackground(
    vec3 finalDirView,
    vec3 finalDirWorld,
    float renderMode,
    float hasSkyAtlas,
    float hasSceneDepth,
    float bhDistView,
    float patchEdgeMask
) {
    // Mode 0: Sky Bake (offscreen texture for curved sky dome patch)
    if (renderMode < 0.5) {
        if (hasSkyAtlas > 0.5) {
            // Lunar skybox: full 360-degree lensed cubemap atlas!
            return vec4(sampleSkyAtlas(finalDirWorld), 1.0);
        } else {
            // Vanilla sky under shaderpack: gradient sky, alpha fades cleanly at patch edge
            return vec4(sampleSkyGradient(finalDirWorld), 0.0);
        }
    }

    // Mode 1: Sky Direct / Post-World Mode (bends LIVE native-res Lunar or Complementary sky!)
    // Uses SkyAtlas ONLY as off-screen / behind-terrain fallback so live stars & Earth stay crisp & animated!
    if (renderMode < 1.5) {
        vec3 origSky = texture(SceneColor, texCoord).rgb;
        vec3 fallbackSky = (hasSkyAtlas > 0.5)
            ? sampleSkyAtlas(finalDirWorld)
            : ((hasSceneDepth > 0.5)
                ? mix(origSky, sampleSkyGradient(finalDirWorld), 0.12)
                : mix(origSky, sampleSkyGradient(finalDirWorld), 0.45));

        if (finalDirView.z >= -0.01) {
            return vec4(fallbackSky, 1.0);
        }
        // Project with w=0.0 (direction at infinity) so Minecraft's view-bobbing translation in Proj never shakes the skybox!
    vec4 clip = Proj * vec4(finalDirView, 0.0);
        if (clip.w <= 0.0001) {
            return vec4(fallbackSky, 1.0);
        }
        vec2 uv = (clip.xy / clip.w) * 0.5 + 0.5;
        vec2 edgeDist = min(uv, 1.0 - uv);
        float inScreen = smoothstep(0.0, 0.08, min(edgeDist.x, edgeDist.y));
        vec2 safeUv = clamp(uv, 0.002, 0.998);

        // In post-world shader mode (Complementary/Iris), never smear foreground terrain into bent sky!
        if (hasSceneDepth > 0.5) {
            float bentD = texture(SceneDepth, safeUv).r;
            bool bentHitTerrain = (bentD < 0.9999);
            if (!bentHitTerrain && SkyParams.y > 0.5) {
                if (texture(DhDepth, safeUv).r < 0.9999) {
                    bentHitTerrain = true;
                }
            }
            if (bentHitTerrain) {
                return vec4(fallbackSky, 1.0);
            }
        }

        vec3 screenCol = texture(SceneColor, safeUv).rgb;
        return vec4(mix(fallbackSky, screenCol, inScreen), 1.0);
    }

    // Mode 2: Entity Mode (bends terrain, entities, and sky!)
    vec3 skyFallback = (hasSkyAtlas > 0.5) ? sampleSkyAtlas(finalDirWorld) : sampleSkyGradient(finalDirWorld);
    if (finalDirView.z >= -0.01) {
        return vec4(skyFallback, 1.0);
    }
    // Project with w=0.0 (direction at infinity) so Minecraft's view-bobbing translation in Proj never shakes the skybox!
    vec4 clip = Proj * vec4(finalDirView, 0.0);
    if (clip.w <= 0.0001) {
        return vec4(skyFallback, 1.0);
    }
    vec2 bentUv = (clip.xy / clip.w) * 0.5 + 0.5;
    vec2 edgeDist = min(bentUv, 1.0 - bentUv);
    float inScreen = smoothstep(0.0, 0.06, min(edgeDist.x, edgeDist.y));
    vec2 safeUv = clamp(bentUv, 0.002, 0.998);

    // Prevent foreground objects (closer than the black hole) from being smeared into the lensed ring
    if (hasSceneDepth > 0.5) {
        float bentDepth = texture(SceneDepth, safeUv).r;
        if (bentDepth < 0.9999) {
            vec3 bentViewPos = reconstructViewPos(safeUv, bentDepth);
            float bentDist = length(bentViewPos);
            if (bentDist < bhDistView * 0.85) {
                // Blend softly back toward the unbent pixel so foreground edges stay clean
                vec3 origCol = texture(SceneColor, texCoord).rgb;
                return vec4(mix(origCol, skyFallback, 0.15), 1.0);
            }
        }
    }

    vec3 bentCol = texture(SceneColor, safeUv).rgb;
    vec3 blended = (hasSkyAtlas > 0.5)
        ? mix(skyFallback, bentCol, inScreen)
        : mix(mix(bentCol, skyFallback, 0.55), bentCol, inScreen);
    return vec4(blended, 1.0);
}

// -----------------------------------------------------------------------------
// Soft self-contained bloom / tonemapping (consistent with & without shaderpacks)
// -----------------------------------------------------------------------------
vec3 softTonemap(vec3 hdr) {
    // Filmic-ish shoulder that preserves bright core glow without harsh clipping
    return hdr / (1.0 + 0.38 * hdr);
}

void main() {
    float renderMode   = ModeParams.x;
    bool  highQuality  = ModeParams.y > 0.5;
    float hasSkyAtlas  = ModeParams.z;
    bool  fullLensing  = ModeParams.w > 0.5;

    float diskInner    = DiskParams.x;
    float diskOuter    = DiskParams.y;
    float localRadius  = DiskParams.z;
    float timeSec      = DiskParams.w;

    bool  gapProbe     = FxParams.x > 0.5;
    float hasDepth     = FxParams.y;
    float visFade      = FxParams.z;
    float blackout     = FxParams.w;

    float holeMorph      = clamp(MorphParams.x, 0.0, 1.0);
    float collapseScale  = max(MorphParams.y, 0.06);
    float shockwaveRad   = MorphParams.z;
    float flashBoost     = clamp(MorphParams.w, 0.0, 1.0);

    // Fast path: full blackout takeover (Entity Mode end state)
    if (renderMode > 1.5 && blackout >= 0.999) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    // Fast path: Post-World Sky Mode (Complementary/Iris) — preserve all solid terrain, water & DH chunks!
    if (renderMode >= 0.5 && renderMode < 1.5 && hasDepth > 0.5) {
        float rawD = texture(SceneDepth, texCoord).r;
        bool isTerrain = (rawD < 0.9999);
        if (!isTerrain && SkyParams.y > 0.5) {
            if (texture(DhDepth, texCoord).r < 0.9999) {
                isTerrain = true;
            }
        }
        if (isTerrain) {
            fragColor = texture(SceneColor, texCoord);
            return;
        }
    }

    // -------------------------------------------------------------------------
    // 1. Construct camera ray in View space & Black-Hole local space (r_s = 1)
    // -------------------------------------------------------------------------
    vec3 rayOriginBh;
    vec3 rayDirBh;
    vec3 origDirView;
    vec3 origDirPatch = vec3(0.0, 0.0, -1.0);
    vec3 bhRayPatch   = vec3(0.0, 0.0, -1.0);
    float patchEdgeTaper = 1.0; // Smoothly fades lensing to 0 at Sky Bake patch edges
    bool isSkyMode = (renderMode < 1.5);

    if (isSkyMode) {
        if (renderMode < 0.5) {
            // Sky Bake Mode: texCoord maps to curved spherical angular patch (yaw, pitch)
            vec2 ndc = texCoord * 2.0 - 1.0;
            float yaw   = ndc.x * PatchParams.x;
            float pitch = ndc.y * PatchParams.y;

            float radialEdge = max(abs(ndc.x), abs(ndc.y));
            patchEdgeTaper = 1.0 - smoothstep(0.78, 0.99, radialEdge);

            float cp = cos(pitch);
            origDirPatch = normalize(vec3(sin(yaw) * cp, sin(pitch), -cos(yaw) * cp));
            origDirView  = origDirPatch;
        } else {
            // Sky Direct / Post-World Mode: reconstruct view ray and rotate into Patch space (-Z = BH_DIR)
            vec4 farClip = vec4(texCoord * 2.0 - 1.0, 1.0, 1.0);
            vec4 farView = InvProj * farClip;
            origDirView  = normalize(farView.xyz / max(abs(farView.w), 1e-6));
            origDirPatch = normalize((BhFromView * vec4(origDirView, 0.0)).xyz);
        }

        // Exact spherical angular magnification around BH_DIR (angularScale = 0.5 -> 2x larger on sky!)
        // Dividing by collapseScale compresses the sky hole to a pinpoint during the cinematic bounce!
        float angScale = clamp(SkyParams.x / collapseScale, 0.2, 12.0);
        float cosT = clamp(-origDirPatch.z, -1.0, 1.0);
        float theta = acos(cosT);
        float bhTheta = min(theta * angScale, PI * 0.98);
        float rxy = length(origDirPatch.xy);
        vec2 xyDir = (rxy > 1e-5) ? (origDirPatch.xy / rxy) : vec2(1.0, 0.0);
        bhRayPatch = vec3(xyDir * sin(bhTheta), -cos(bhTheta));

        // Camera sits at distance bhDistRs along +Z in patch space, tilted so camera looks down onto the disk
        float tilt = PatchParams.w;
        float ct = cos(tilt);
        float st = sin(tilt);
        rayOriginBh = vec3(0.0, PatchParams.z * st, PatchParams.z * ct);
        rayDirBh    = normalize(vec3(
            bhRayPatch.x,
            bhRayPatch.y * ct + bhRayPatch.z * st,
            -bhRayPatch.y * st + bhRayPatch.z * ct
        ));
    } else {
        // Entity Mode: screen-space ray reconstruction from InvProj
        vec4 farClip = vec4(texCoord * 2.0 - 1.0, 1.0, 1.0);
        vec4 farView = InvProj * farClip;
        origDirView  = normalize(farView.xyz / max(abs(farView.w), 1e-6));

        rayOriginBh = (BhFromView * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
        rayDirBh    = normalize((BhFromView * vec4(origDirView, 0.0)).xyz);
    }

    // -------------------------------------------------------------------------
    // 2. Scene Depth check (Entity Mode per-pixel block occlusion)
    // -------------------------------------------------------------------------
    float sceneDistBh = 1e9;
    float bhDistView  = 1e9;
    bool  hasSolidPixel = false;
    vec3  origSceneCol = vec3(0.0);

    if (renderMode > 1.5) {
        origSceneCol = texture(SceneColor, texCoord).rgb;
        vec3 bhPosView = (ViewFromBh * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
        bhDistView = length(bhPosView);

        if (hasDepth > 0.5) {
            float rawDepth = texture(SceneDepth, texCoord).r;
            if (rawDepth < 0.9999) {
                hasSolidPixel = true;
                vec3 scenePosView = reconstructViewPos(texCoord, rawDepth);
                vec3 scenePosBh   = (BhFromView * vec4(scenePosView, 1.0)).xyz;
                sceneDistBh       = length(scenePosBh - rayOriginBh);
            }
        }
    }

    // Check if camera is ALREADY inside the shadow sphere (Entity Mode engulfment!)
    float camDistBh = length(rayOriginBh);
    if (renderMode > 1.5 && camDistBh <= B_CRIT * 1.02) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    // Compute impact parameter b = |pos x dir| and exact finite-distance critical shadow radius
    vec3 Lvec = cross(rayOriginBh, rayDirBh);
    float h2  = dot(Lvec, Lvec);
    float b   = sqrt(h2);
    float camDist3 = max(camDistBh * camDistBh * camDistBh, 1.0);
    float bCritLocal = inversesqrt((4.0 / 27.0) + (1.0 / camDist3));
    bool facingCenter = dot(rayOriginBh, rayDirBh) < 0.0;

    // -------------------------------------------------------------------------
    // 3. Ray Trace: HIGH (Adaptive Schwarzschild Geodesic) vs LOW (Beloborodov Analytic)
    // -------------------------------------------------------------------------
    vec3  accumColor = vec3(0.0);
    float T          = 1.0;        // Remaining background transmittance
    bool  captured   = false;
    bool  hitTerrain = false;
    bool  crossedCoreDisk = false;
    int   diskCrossings = 0;
    float minR       = camDistBh;
    vec3  escapedDirBh = rayDirBh;

    if (highQuality) {
        // --- HIGH QUALITY: Symplectic Velocity-Verlet Schwarzschild Geodesic ---
        vec3 pos = rayOriginBh;
        vec3 vel = rayDirBh;
        float traveled = 0.0;

        float rBound = max(diskOuter * 4.2, 34.0);
        float rEscape = max(rBound + 4.0, camDistBh + 2.0);

        // Fast-forward through flat outer space to the gravity bounding sphere
        bool enterGravitySphere = true;
        if (camDistBh > rBound) {
            float bDot = dot(pos, vel);
            float c = camDistBh * camDistBh - rBound * rBound;
            float disc = bDot * bDot - c;
            if (disc <= 0.0 || bDot > 0.0) {
                enterGravitySphere = false;
                minR = b;
                if (hasSolidPixel && sceneDistBh < camDistBh) {
                    hitTerrain = true;
                }
            } else {
                float tEnter = max(0.0, -bDot - sqrt(disc));
                if (tEnter >= sceneDistBh) {
                    enterGravitySphere = false;
                    hitTerrain = true;
                } else {
                    pos += vel * tEnter;
                    traveled = tEnter;
                    minR = length(pos);
                }
            }
        }

        if (enterGravitySphere) {
            float r2 = dot(pos, pos);
            float r  = sqrt(r2);
            vec3 acc = (-1.5 * h2 / max(r2 * r2 * r, 1e-6)) * pos;

            const int MAX_STEPS = 128;
            for (int step = 0; step < MAX_STEPS; step++) {
                // Fine adaptive step size near the photon sphere & event horizon for silky-smooth curves
                float dt = clamp(0.036 * r, 0.024, 2.5);
                if (r < diskOuter * 1.15 && abs(pos.y) < 1.2) {
                    dt = min(dt, max(0.024, abs(pos.y) * 0.40 + 0.032));
                }

                vec3 prevPos = pos;
                vec3 velHalf = vel + 0.5 * dt * acc;
                pos += dt * velHalf;

                vec3 seg = pos - prevPos;
                float stepLen = length(seg);
                traveled += stepLen;

                // Per-pixel terrain occlusion check (Entity Mode)
                if (traveled >= sceneDistBh) {
                    hitTerrain = true;
                    break;
                }

                // Exact continuous closest approach of segment [prevPos, pos] to origin (no step quantization!)
                float segLen2 = max(dot(seg, seg), 1e-8);
                float tClosestSeg = clamp(-dot(prevPos, seg) / segLen2, 0.0, 1.0);
                float segMinR = length(prevPos + seg * tClosestSeg);
                minR = min(minR, segMinR);

                r2 = dot(pos, pos);
                r  = sqrt(r2);

                // 1) Exact sign-change disk plane crossing BEFORE horizon break
                //    (guarantees front disk never notches at discrete capture steps!)
                if (prevPos.y * pos.y <= 0.0) {
                    float denom = abs(prevPos.y) + abs(pos.y);
                    float frac = (denom > 1e-6) ? (abs(prevPos.y) / denom) : 0.5;
                    vec3 hit = mix(prevPos, pos, frac);
                    float rHit = length(hit.xz);
                    if (rHit >= 1.06 && rHit <= diskOuter) {
                        if (rHit <= diskOuter * 0.58) {
                            crossedCoreDisk = true;
                        }
                        vec4 dCol = shadeDisk(hit.xz, rHit, diskInner, diskOuter, timeSec, true, diskCrossings, holeMorph);
                        // Smoothly fade deep plunging hits inside the analytic shadow cone on the far side
                        float plungeMask = (traveled < camDistBh)
                            ? 1.0
                            : smoothstep(bCritLocal * 0.992, bCritLocal * 1.015, b);
                        float effAlpha = dCol.a * plungeMask;
                        accumColor += T * dCol.rgb * effAlpha;
                        T *= (1.0 - effAlpha);
                        diskCrossings++;
                    }
                } else if (r > 2.05) {
                    // 2) Edge-on volumetric slab continuity (outside inner photon sphere to avoid step blocks!)
                    vec3 mid = 0.5 * (prevPos + pos);
                    float rMid = length(mid.xz);
                    if (rMid >= 2.05 && rMid <= diskOuter) {
                        float hSlab = diskHalfThickness(rMid, diskInner, diskOuter);
                        if (abs(mid.y) < hSlab) {
                            float yProfile = exp(-3.5 * (mid.y * mid.y) / max(hSlab * hSlab, 1e-4));
                            float innerSlabFade = smoothstep(2.05, 2.85, rMid);
                            vec4 dCol = shadeDisk(mid.xz, rMid, diskInner, diskOuter, timeSec, true, diskCrossings, holeMorph);
                            float volAlpha = (1.0 - exp(-stepLen * 1.45 * yProfile * dCol.a)) * innerSlabFade;
                            accumColor += T * dCol.rgb * volAlpha;
                            T *= (1.0 - volAlpha);
                        }
                    }
                }

                // Event horizon capture (strictly opaque black)
                if (segMinR <= 1.04 || r <= 1.04) {
                    captured = true;
                    T = 0.0;
                    break;
                }

                // Compute new acceleration & complete Verlet velocity kick
                acc = (-1.5 * h2 / max(r2 * r2 * r, 1e-6)) * pos;
                vel = velHalf + 0.5 * dt * acc;

                // Early exit once fully opaque or ray escaped outward
                if (T < 0.008) {
                    T = 0.0;
                    break;
                }
                if (r > rEscape && dot(pos, vel) > 0.0) {
                    break;
                }
            }
            escapedDirBh = normalize(vel);
        } else if (!hitTerrain && fullLensing && facingCenter) {
            // Smooth weak-field Einstein deflection outside rBound (no seam at rBound!)
            float defl = (2.0 / max(b, 1.0)) * smoothstep(rBound * 3.0, rBound, b);
            vec3 toCenter = normalize(-rayOriginBh - rayDirBh * dot(-rayOriginBh, rayDirBh));
            escapedDirBh = normalize(rayDirBh * cos(defl) + toCenter * sin(defl));
        }

        // Enforce analytically smooth shadow core inside bCritLocal (eliminates any residual step-aliasing!)
        if (!hitTerrain && facingCenter && b < bCritLocal * 0.995) {
            captured = true;
            T = 0.0;
        }
    } else {
        // --- LOW QUALITY: Zero-loop Beloborodov (2002) Analytic Black Hole ---
        float tClosest = max(0.0, -dot(rayOriginBh, rayDirBh));

        if (tClosest >= sceneDistBh) {
            hitTerrain = true;
        } else if (facingCenter && b <= bCritLocal * 1.002) {
            // Captured inside the shadow
            captured = true;
            minR = 1.0;
            T = 0.0;
            // Check front-side disk plane crossing in front of the shadow!
            if (abs(rayDirBh.y) > 1e-4) {
                float tPlane = -rayOriginBh.y / rayDirBh.y;
                if (tPlane > 0.0 && tPlane < tClosest && tPlane < sceneDistBh) {
                    vec3 hit = rayOriginBh + rayDirBh * tPlane;
                    float rHit = length(hit.xz);
                    if (rHit >= 1.06 && rHit <= diskOuter) {
                        vec4 dCol = shadeDisk(hit.xz, rHit, diskInner, diskOuter, timeSec, false, 0, holeMorph);
                        accumColor += dCol.rgb * dCol.a;
                    }
                }
            }
        } else {
            minR = facingCenter ? max(1.5, b - 1.1 * exp(-0.4 * max(b - bCritLocal, 0.0))) : camDistBh;

            // 1) Primary disk crossing (with gentle gravitational radial pull)
            if (abs(rayDirBh.y) > 1e-4) {
                float tPlane = -rayOriginBh.y / rayDirBh.y;
                if (tPlane > 0.0 && tPlane < sceneDistBh) {
                    vec3 hit = rayOriginBh + rayDirBh * tPlane;
                    float rHit = length(hit.xz);
                    if (rHit >= 1.06 && rHit <= diskOuter) {
                        if (rHit <= diskOuter * 0.58) {
                            crossedCoreDisk = true;
                        }
                        vec4 dCol = shadeDisk(hit.xz, rHit, diskInner, diskOuter, timeSec, false, 0, holeMorph);
                        accumColor += T * dCol.rgb * dCol.a;
                        T *= (1.0 - dCol.a);
                    }
                }
            }

            // 2) Lensed upper & lower warped disk halo (closed-form Interstellar arch!)
            if (facingCenter && tClosest < sceneDistBh && b > bCritLocal && b < diskOuter * 1.05) {
                vec3 closestPt = rayOriginBh + rayDirBh * tClosest;
                float bExcess = max(b - bCritLocal, 0.0);
                float rWarp = mix(1.35, diskOuter, clamp(bExcess / max(diskOuter - bCritLocal, 0.001), 0.0, 1.0));
                vec2 warpXZ = vec2(closestPt.x, abs(closestPt.y) + 0.15 * b);
                if (length(warpXZ) > 1e-4) {
                    warpXZ = normalize(warpXZ) * rWarp;
                }
                vec4 warpCol = shadeDisk(warpXZ, rWarp, diskInner, diskOuter, timeSec, false, 1, holeMorph);
                float archMask = (1.0 - smoothstep(bCritLocal + 0.3, diskOuter * 0.92, b));
                float aWarp = clamp(warpCol.a * archMask * 0.95, 0.0, 1.0);
                accumColor += T * warpCol.rgb * aWarp;
                T *= (1.0 - aWarp);
            }

            // 3) Analytic Beloborodov light deflection for background rays
            if (facingCenter) {
                float bSafe = max(b, bCritLocal + 0.05);
                float defl = (2.0 / bSafe) + (2.95 / (bSafe * bSafe))
                    + (0.85 / pow(bSafe - bCritLocal + 0.22, 0.65)) * smoothstep(bCritLocal + 4.5, bCritLocal, bSafe);
                defl = min(defl, 2.2);
                vec3 perp = -rayOriginBh - rayDirBh * dot(-rayOriginBh, rayDirBh);
                if (length(perp) > 1e-5) {
                    vec3 toCenter = normalize(perp);
                    escapedDirBh = normalize(rayDirBh * cos(defl) + toCenter * sin(defl));
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Silky Anti-Aliased Photon Ring + White Hole Polar Jets + Shockwave Ring
    //    Keyed to continuous analytic impact parameter `b` vs `bCritLocal` -> ZERO staircase steps!
    // -------------------------------------------------------------------------
    if (!hitTerrain && facingCenter) {
        float bDelta = b - bCritLocal;
        // Ultra-smooth sub-pixel shadow rim transition (pure pitch-black inside, blazing ring on rim)
        float smoothRimMask = smoothstep(-0.045, 0.025, bDelta);
        float ringDist = abs(bDelta - 0.035);
        float sharpRing = exp(-ringDist * 8.5);
        float softHalo  = exp(-max(bDelta, 0.0) * 1.85);

        float ringBoost = 1.0 + flashBoost * 0.85 + holeMorph * 0.45;
        vec3 activeRingCol = mix(RingColor, vec3(1.0, 0.99, 0.97), 0.58 * holeMorph);
        vec3 ringEmission = activeRingCol * (sharpRing * 1.75 + softHalo * 0.48) * ringBoost * smoothRimMask;

        // Subtle warm outer atmospheric glow around the disk
        float diskGlow = exp(-max(b - diskInner, 0.0) * 0.42) * (0.16 + 0.14 * holeMorph)
            * (1.0 - smoothstep(diskOuter * 0.8, diskOuter * 1.35, b));
        vec3 haloEmission = mix(InnerColor, OuterColor, 0.45) * diskGlow * smoothRimMask;

        accumColor += ringEmission + haloEmission;

        // Seal transmittance smoothly at the photon ring rim
        float ringSeal = clamp(sharpRing * 0.98 * smoothRimMask, 0.0, 1.0);
        T *= (1.0 - ringSeal);

        // White Hole twin polar jets along +-Y spin axis (emerge smoothly as holeMorph -> 1)
        if (holeMorph > 0.02) {
            float tJet = max(0.0, -dot(rayOriginBh, rayDirBh));
            if (tJet < sceneDistBh) {
                vec3 jetPt = rayOriginBh + rayDirBh * tJet;
                float axisDist = length(jetPt.xz);
                float axisY = abs(jetPt.y);
                float jetMask = smoothstep(bCritLocal * 0.72, bCritLocal * 1.35, axisY)
                              * (1.0 - smoothstep(diskOuter * 1.2, diskOuter * 2.7, axisY));
                float jetWidth = 0.28 + 0.095 * axisY;
                float jetCore = exp(-(axisDist * axisDist) / max(jetWidth * jetWidth * 0.28, 1e-4));
                float jetSheath = exp(-(axisDist * axisDist) / max(jetWidth * jetWidth * 1.35, 1e-4));
                float jetStream = 0.72 + 0.28 * sin(axisY * 2.8 - timeSec * 7.5 + axisDist * 3.0);
                vec3 jetCol = (mix(RingColor, vec3(1.0), 0.35) * jetCore * 1.15
                             + InnerColor * jetSheath * 0.48) * jetStream * jetMask * (holeMorph * holeMorph);
                accumColor += jetCol;
            }
        }

        // Expanding relativistic bounce shockwave ring (during transition explosion!)
        if (shockwaveRad > 0.05) {
            float waveDist = abs(b - shockwaveRad);
            float waveCrest = exp(-waveDist * 2.2);
            float waveFade = 1.0 - smoothstep(10.0, 24.0, shockwaveRad);
            vec3 waveCol = mix(RingColor, vec3(1.0, 0.98, 0.94), 0.45) * waveCrest * waveFade * 1.55;
            accumColor += waveCol;
        }
    }

    // -------------------------------------------------------------------------
    // 5. GapProbe Diagnostic Mode (paints MAGENTA if any sky leaks inside shadow/core)
    // -------------------------------------------------------------------------
    if (gapProbe && !hitTerrain && !captured && ((facingCenter && b < bCritLocal * 1.16) || crossedCoreDisk) && T > 0.08) {
        fragColor = vec4(1.0, 0.0, 1.0, 1.0);
        return;
    }

    // -------------------------------------------------------------------------
    // 6. Composite Escaped Background with Local vs Full Lensing Toggle
    // -------------------------------------------------------------------------
    float lensWeight = 1.0;
    if (!captured && !hitTerrain) {
        if (!fullLensing) {
            // Local distortion mode: confine background bending strictly to near space
            lensWeight = 1.0 - smoothstep(diskOuter * 0.65, max(localRadius, diskOuter * 0.85), b);
        }
        if (renderMode < 0.5) {
            // Sky Bake edge taper so the baked sky patch seamlessly joins the live skybox
            lensWeight *= patchEdgeTaper;
        }
    }

    // Convert final direction back to View & World space
    vec3 finalDirView;
    if (isSkyMode) {
        // Undo disk tilt around X to return escaped ray into Patch space
        float tilt = PatchParams.w;
        float ct = cos(tilt);
        float st = sin(tilt);
        vec3 escapedPatch = normalize(vec3(
            escapedDirBh.x,
            escapedDirBh.y * ct - escapedDirBh.z * st,
            escapedDirBh.y * st + escapedDirBh.z * ct
        ));
        // Apply gravitational deflection delta onto the UN-ZOOMED real sky direction!
        vec3 deflDelta = (!captured && !hitTerrain) ? ((escapedPatch - bhRayPatch) * lensWeight) : vec3(0.0);
        vec3 finalDirPatch = normalize(origDirPatch + deflDelta);

        if (renderMode < 0.5) {
            finalDirView = finalDirPatch;
        } else {
            finalDirView = normalize((ViewFromBh * vec4(finalDirPatch, 0.0)).xyz);
        }
    } else {
        vec3 finalDirBh = (!captured && !hitTerrain)
            ? normalize(mix(rayDirBh, escapedDirBh, lensWeight))
            : rayDirBh;
        finalDirView = normalize((ViewFromBh * vec4(finalDirBh, 0.0)).xyz);
    }
    vec3 finalDirWorld = normalize((ViewToWorld * vec4(finalDirView, 0.0)).xyz);

    vec3 outRgb;
    float outAlpha = 1.0;

    if (hitTerrain) {
        // Ray hit solid foreground block before reaching the hole: composite any foreground disk over it
        outRgb = accumColor + T * origSceneCol;
    } else if (captured) {
        // Black hole -> pure pitch-black core; White hole -> radiant textured luminous core (never flat-clipped!)
        vec3 horizonRgb = vec3(0.0);
        if (holeMorph > 0.001 || flashBoost > 0.01) {
            float rCore = clamp(b / max(bCritLocal, 0.001), 0.0, 1.0);
            float coreAngle = atan(rayDirBh.y, rayDirBh.x);
            vec2 coreUv = vec2(cos(coreAngle), sin(coreAngle)) * (1.6 + 1.8 * rCore)
                        + vec2(rCore * 3.2 - timeSec * 1.4, timeSec * 0.45);
            float coreTex = mix(0.84, 1.16, valueNoise(coreUv));
            // Controlled HDR curve: stays bright crisp white much further toward the rim,
            // with subtle textured plasma & gentle palette tinting at the very edge (never flat-clipped!)
            vec3 coreCenter = vec3(1.0, 0.995, 0.985);
            vec3 coreEdge   = mix(vec3(0.98, 0.96, 0.93), RingColor * 1.2, 0.28);
            vec3 whiteCore  = mix(coreCenter, coreEdge, smoothstep(0.50, 1.0, rCore)) * (1.85 * coreTex);
            horizonRgb = mix(vec3(0.0), whiteCore, holeMorph);
            // Pinch flash glow during black->white collapse
            horizonRgb = mix(horizonRgb, mix(RingColor, vec3(1.0), 0.5) * 1.85, flashBoost * 0.65);
        }
        outRgb = accumColor + horizonRgb;
    } else {
        vec4 bg = sampleBackground(finalDirView, finalDirWorld, renderMode, hasSkyAtlas, hasDepth, bhDistView, patchEdgeTaper);

        // Atmospheric Sky Dye based on the active Black/White Hole palette (Sky Mode only)
        if (isSkyMode && SkyParams.z > 0.002) {
            float dyeAmt = clamp(SkyParams.z, 0.0, 1.0);
            float elev = clamp(finalDirWorld.y, 0.0, 1.0);
            float towardHole = pow(clamp(-origDirPatch.z, 0.0, 1.0), 1.8);

            if (hasSkyAtlas < 0.5) {
                // Normal / Complementary Sky: strong atmospheric tint preserving clouds & stars!
                float lum = dot(bg.rgb, vec3(0.299, 0.587, 0.114));
                vec3 bhZenith  = OuterColor * 0.42 + InnerColor * 0.12;
                vec3 bhHorizon = mix(OuterColor, InnerColor, 0.58);
                vec3 whZenith  = mix(InnerColor * 0.72, RingColor * 0.85, 0.45);
                vec3 whHorizon = mix(InnerColor, mix(RingColor, vec3(1.0, 0.99, 0.96), 0.35), 0.65);

                vec3 zenithCol  = mix(bhZenith,  whZenith,  holeMorph);
                vec3 horizonCol = mix(bhHorizon, whHorizon, holeMorph);
                vec3 skyTint    = mix(horizonCol, zenithCol, pow(max(elev, 1e-4), 0.52));

                // Preserve bright clouds & stars via luminance modulation (moodier for BH, brighter for WH)
                float contrastBase = mix(0.36, 0.62, holeMorph);
                float contrastGain = mix(1.05, 0.92, holeMorph);
                vec3 dyedSky = skyTint * (contrastBase + contrastGain * lum);

                // Extra warm/radiant atmospheric scatter looking toward the hole
                dyedSky += mix(InnerColor, RingColor, holeMorph) * (towardHole * (0.14 + 0.18 * holeMorph + 0.22 * flashBoost));

                float blendFactor = clamp((0.68 + 0.16 * towardHole) * dyeAmt, 0.0, 0.88);
                bg.rgb = mix(bg.rgb, dyedSky, blendFactor);
            } else {
                // Lunar Skybox: keep deep space dark & crisp, add subtle colored nebula/horizon glow!
                float horizonBand = 1.0 - smoothstep(0.0, 0.48, abs(finalDirWorld.y));
                float nebulaMask = horizonBand * 0.12 + towardHole * (0.16 + 0.10 * holeMorph);
                vec3 nebulaCol = mix(OuterColor, InnerColor, 0.42 + 0.38 * holeMorph);
                bg.rgb += nebulaCol * (nebulaMask * dyeAmt);
            }
        }

        outRgb = accumColor + T * bg.rgb;

        // Special alpha handling for Sky Bake WITHOUT SkyAtlas (vanilla sky under shaderpacks):
        // Fade cleanly to transparent outside the black hole & glow so the shaderpack sky shines through!
        if (renderMode < 0.5 && hasSkyAtlas < 0.5) {
            float lum = max(accumColor.r, max(accumColor.g, accumColor.b));
            float fgAlpha = clamp((1.0 - T) + lum * 0.9, 0.0, 1.0);
            outAlpha = fgAlpha * patchEdgeTaper;
            outRgb = (outAlpha > 0.002) ? (accumColor / max(outAlpha, 0.05)) : vec3(0.0);
        }
    }

    // Tonemap emissive glow cleanly (preserve un-tonemapped original scene where T ~ 1 and no glow!)
    float effectStrength = clamp((1.0 - T) + length(accumColor), 0.0, 1.0);
    vec3 tonemapped = softTonemap(outRgb);
    outRgb = mix(outRgb, tonemapped, smoothstep(0.0, 0.35, effectStrength));

    // Apply visibility fade & Entity Mode blackout takeover
    if (renderMode > 1.5) {
        outRgb = mix(origSceneCol, outRgb, clamp(visFade, 0.0, 1.0));
        outRgb = mix(outRgb, vec3(0.0), clamp(blackout, 0.0, 1.0));
        outAlpha = 1.0;
    } else if (renderMode >= 0.5 && renderMode < 1.5) {
        // Sky Direct Mode: smoothly fade outside influence zone to keep surrounding sky crisp
        outRgb = mix(texture(SceneColor, texCoord).rgb, outRgb, clamp(visFade, 0.0, 1.0));
    }

    fragColor = vec4(outRgb, outAlpha);
}
