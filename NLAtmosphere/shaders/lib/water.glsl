uniform sampler2D depthtex1;

vec3 waterColor() {
    return mix(vec3(0.014, 0.077, 0.165), vec3(0.018, 0.185, 0.137), WATER_TINT);
}

vec3 refractWater(vec3 scene, vec3 normal, float depth) {
#if WATER_QUALITY > 0
    float floorDepth = eyeDepth(textureLod(depthtex1, screenUV, 0.0).r);
    float thickness = max(0.0, floorDepth - depth);
    float cover = isEyeInWater == 1 ? 1.0 : smoothstep(0.035, 1.13, thickness);
    vec3 slope = inView(vec3(normal.x, 0.0, normal.z));
    float scale = (0.7 + 0.38 * float(WATER_QUALITY)) * min(1.0, 9.0 / max(0.01, depth));
    vec2 offset = slope.xy * vec2(0.039, 0.060) * cover * scale;
    vec2 shifted = screenUV + offset;
    if (frameMargin(shifted) > 0.002 && surfaceType(metadata(shifted)) == LIQUID) {
        float behind = eyeDepth(textureLod(depthtex1, shifted, 0.0).r);
        float waterZ = eyeDepth(textureLod(depthtex0, shifted, 0.0).r);
        float allowed = smoothstep(0.0, 0.24, behind - depth) * (1.0 - smoothstep(0.18, 0.45 + depth * 0.06, abs(depth - waterZ)));
        scene = mix(scene, textureLod(colortex0, shifted, 0.0).rgb, allowed * 0.77);
    }
    if (isEyeInWater == 0) {
        vec3 transmission = exp(-vec3(0.105, 0.055, 0.039) * min(9.0, thickness));
        scene = mix(scene, scene * transmission + waterColor() * (1.0 - transmission), 0.40 * cover);
        scene += vec3(0.021, 0.034, 0.037) * (1.0 - cover) * smoothstep(0.0, 0.16, thickness);
    } else {
        float ripple = 0.56 + 0.44 * sin(43.0 * (normal.x + 0.61 * normal.z));
        scene += vec3(0.032, 0.080, 0.089) * ripple * smoothstep(28.0, 220.0, float(eyeBrightnessSmooth.y));
    }
#endif
    return scene;
}

vec3 underwater(vec3 scene, vec3 ray, float distanceToEye, float caustic, int category) {
#if UNDERWATER_FOG > 0
    float amount = distanceToEye / float(UNDERWATER_FOG);
    if (category == LIQUID && ray.y > 0.0) amount *= 0.55;
    if (category == RADIANT || category == SKY_OR_FX) amount *= 0.50;
    float sunlight = smoothstep(25.0, 220.0, float(eyeBrightnessSmooth.y));
    vec3 absorb = exp(-amount * vec3(1.44, 0.94, 0.79));
    vec3 scatter = mix(waterColor(), linearColor(fogColor), 0.21) * (0.28 + 0.72 * sunlight);
    scatter *= 0.89 + 0.39 * max(0.0, ray.y);
    scene = scene * absorb + scatter * (1.0 - absorb);
    scene += vec3(0.036, 0.084, 0.073) * caustic * absorb;
#endif
    return scene;
}
