uniform sampler2D depthtex1;

vec3 waterColor() {
    return mix(vec3(0.009, 0.071, 0.16), vec3(0.009, 0.188, 0.141), WATER_TINT);
}

vec3 refractWater(vec3 scene, vec3 normal, vec3 relativePos, float depth, float sky, float hit) {
#if WATER_QUALITY > 0
    float distanceToEye = max(length(relativePos), 0.001);
    vec3 ray = relativePos / distanceToEye;
    float pathScale = min(2.4, distanceToEye / max(0.01, depth));
    float floorDepth = eyeDepth(textureLod(depthtex1, screenUV, 0.0).r);
    float thickness = max(0.0, floorDepth - depth) * pathScale;
    float cover = isEyeInWater == 1 ? 1.0 : smoothstep(0.035, 1.13, thickness);
    vec3 slope = inView(vec3(normal.x, 0.0, normal.z));
    float scale = (0.7 + 0.38 * float(WATER_QUALITY)) * min(1.0, 9.0 / max(0.01, depth));
    vec2 offset = vec2(slope.x, slope.y - 0.61 * slope.z) * vec2(0.044, 0.062) * cover * scale;
    vec2 shifted = screenUV + offset;
    if (frameMargin(shifted) > 0.002 && surfaceType(metadata(shifted)) == LIQUID) {
        float behind = eyeDepth(textureLod(depthtex1, shifted, 0.0).r);
        float waterZ = eyeDepth(textureLod(depthtex0, shifted, 0.0).r);
        float allowed = smoothstep(0.0, 0.24, behind - depth) * (1.0 - smoothstep(0.18, 0.45 + depth * 0.06, abs(depth - waterZ)));
        scene = mix(scene, textureLod(colortex0, shifted, 0.0).rgb, allowed * 0.77);
    }
    if (isEyeInWater == 0) {
        vec3 transmission = exp(-vec3(0.42, 0.221, 0.156) * min(30.0, thickness));
        float light = 0.12 + 0.88 * sky * sky;
#if defined(NL_OVERWORLD)
        vec3 sun = worldDirection(sunPosition);
        light *= mix(0.124, 1.0, daylight(sun.y)) * (1.0 - 0.31 * stormCover());
#endif
        vec3 scatter = waterColor() * light;
        scene = scene * transmission + scatter * (1.0 - transmission);
        scene += vec3(0.022, 0.057, 0.063) * light * (1.0 - cover) * smoothstep(0.0, 0.12, thickness);
#if defined(NL_OVERWORLD) && WATER_REFLECTION > 0
        vec3 reflection = reflect(ray, normal);
        float fresnel = 1.0 - clamp(-dot(ray, normal), 0.0, 1.0);
        float skyWeight = (0.048 + 0.72 * pow(fresnel, 4.0)) * smoothstep(0.0, 0.15, thickness) * (1.0 - hit);
        skyWeight *= smoothstep(-0.06, 0.105, reflection.y) * smoothstep(0.46, 0.99, sky);
        if (skyWeight > 0.001) {
            vec3 reflectedSky = airColor(reflection, sun);
            float night = 1.0 - daylight(sun.y);
            if (night > 0.0) {
                float angle = max(0.0, dot(reflection, worldDirection(shadowLightPosition)));
                float star = smoothstep(0.990, 1.0, cellSeed(floor(reflection.xz * 138.0)));
                reflectedSky += vec3(0.36, 0.61, 0.92) * (0.49 * pow(angle, 80.0) + 0.09 * star) * night * (1.0 - stormCover());
            }
            scene = mix(scene, reflectedSky, skyWeight);
        }
#endif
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
#if defined(NL_OVERWORLD)
    sunlight *= mix(0.23, 1.0, daylight(worldDirection(sunPosition).y));
#endif
    vec3 absorb = exp(-amount * vec3(1.44, 0.94, 0.79));
    vec3 scatter = mix(waterColor(), linearColor(fogColor), 0.21) * (0.28 + 0.72 * sunlight);
    scatter *= 0.89 + 0.39 * max(0.0, ray.y);
    scene = scene * absorb + scatter * (1.0 - absorb);
    scene += vec3(0.061, 0.128, 0.117) * caustic * absorb * sunlight;
#endif
    return scene;
}
