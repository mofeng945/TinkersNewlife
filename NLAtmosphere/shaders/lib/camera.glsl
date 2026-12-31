#if ANTIALIASING == 2 || defined(MOTION_BLUR)
uniform mat4 gbufferPreviousModelView;
uniform mat4 gbufferPreviousProjection;
uniform vec3 previousCameraPosition;

vec3 previousPixel(vec3 relativePos) {
    vec3 delta = cameraPosition - previousCameraPosition;
    vec4 previousView = gbufferPreviousModelView * vec4(relativePos + delta, 1.0);
    vec4 clip = gbufferPreviousProjection * previousView;
    vec2 previousUV = clip.xy / max(0.0001, clip.w) * 0.5 + 0.5;
#if ANTIALIASING == 2
    previousUV += sampleShift(frameCounter - 1);
#endif
    return vec3(previousUV, -previousView.z);
}
#endif

#if ANTIALIASING == 2
uniform sampler2D colortex6;

vec4 temporalResolve(vec3 color, vec3 relativePos, float depth, int category, float reflection) {
    bool stable = category == GROUND || category == ALLOY || category == BASIN || category == RAIN_FILM;
    if (!stable || depth < 0.1 || depth > far) return vec4(color, -1.0);
    vec3 previous = previousPixel(relativePos);
    if (previous.z <= 0.0 || frameMargin(previous.xy) < 0.004 || frameCounter < 2) return vec4(color, depth);
    vec4 history = textureLod(colortex6, previous.xy, 0.0);
    float difference = abs(history.a - previous.z);
    if (history.a <= 0.0 || difference > 0.07 + 0.012 * depth || any(isnan(history)) || any(isinf(history))) return vec4(color, depth);
    vec2 pixel = pixelSize();
    vec3 west = textureLod(colortex0, screenUV - vec2(pixel.x, 0.0), 0.0).rgb;
    vec3 east = textureLod(colortex0, screenUV + vec2(pixel.x, 0.0), 0.0).rgb;
    vec3 north = textureLod(colortex0, screenUV + vec2(0.0, pixel.y), 0.0).rgb;
    vec3 south = textureLod(colortex0, screenUV - vec2(0.0, pixel.y), 0.0).rgb;
    vec3 low = min(min(west, east), min(north, south));
    vec3 high = max(max(west, east), max(north, south));
    vec3 extent = min(vec3(0.13), 0.008 + (high - low) * 0.43);
    vec3 clipped = clamp(history.rgb, color - extent, color + extent);
    float motion = length((previous.xy - screenUV) / pixel);
    float trust = 0.78 * (1.0 - smoothstep(1.0, 26.0, motion));
    if (category == BASIN) trust *= 0.28;
    trust *= (1.0 - 0.82 * reflection) * (1.0 - smoothstep(0.06, 0.32, length(history.rgb - color)));
    return vec4(mix(color, clipped, trust), depth);
}
#endif

vec3 lensEffects(vec3 scene, vec3 relativePos, float depth, int category) {
    if (category == FIRST_PERSON || category == RADIANT) return scene;
#ifdef DEPTH_OF_FIELD
    float focus = eyeDepth(textureLod(depthtex0, vec2(0.5), 0.0).r);
    float radius = min(4.0, abs(1.0 / max(0.4, depth) - 1.0 / max(0.4, focus)) * 11.0);
    if (radius > 0.45) {
        vec2 diagonal = pixelSize() * radius * 0.75;
        vec3 blur = textureLod(colortex0, screenUV + diagonal, 0.0).rgb + textureLod(colortex0, screenUV - diagonal, 0.0).rgb;
        diagonal.y = -diagonal.y;
        blur += textureLod(colortex0, screenUV + diagonal, 0.0).rgb + textureLod(colortex0, screenUV - diagonal, 0.0).rgb;
        scene = mix(scene, blur * 0.25, 0.56 * smoothstep(0.45, 2.8, radius));
    }
#endif
#ifdef MOTION_BLUR
    vec3 prior = previousPixel(relativePos);
    vec2 velocity = (prior.xy - screenUV) * 0.25;
    float movement = length(velocity / pixelSize());
    if (prior.z > 0.0 && movement > 0.7 && movement < 64.0 && frameMargin(prior.xy) > 0.0) {
        velocity *= min(1.0, 5.0 / movement);
        vec3 smear = textureLod(colortex0, screenUV + velocity, 0.0).rgb + textureLod(colortex0, screenUV - velocity, 0.0).rgb;
        scene = mix(scene, smear * 0.5, 0.32);
    }
#endif
#ifdef LENS_RAIN
    float rain = rainStrength * rainArea() * smoothstep(198.0, 237.0, float(eyeBrightnessSmooth.y));
    if (rain > 0.01) {
        vec2 grid = screenUV * vec2(18.0, 10.0) + vec2(0.0, frameTimeCounter * 0.17);
        float seed = cellSeed(floor(grid));
        vec2 offset = fract(grid) - vec2(0.29 + 0.42 * seed, 0.5);
        float lens = (1.0 - smoothstep(0.012, 0.105, length(offset))) * step(0.72, seed);
        if (lens > 0.0) scene = mix(scene, textureLod(colortex0, screenUV - offset * 0.052, 0.0).rgb, rain * lens);
    }
#endif
    return scene;
}
