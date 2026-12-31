#if defined(MATERIAL_REFLECTION) && REFLECTION_QUALITY > 0
vec4 glassEnvironment(vec3 origin, vec3 normal, float sky) {
    vec3 reflected = reflect(worldDirection(origin), normal);
    float access = smoothstep(0.25, 0.98, sky);
#if defined(NL_OVERWORLD)
    if (isEyeInWater != 0 || access < 0.001) return vec4(0.0);
    vec3 sun = worldDirection(sunPosition);
    float day = daylight(sun.y);
    vec3 vault = airColor(reflected, sun);
#if REFLECTION_QUALITY >= 2 && CLOUDS > 0
    if (reflected.y > -0.12) vault = cloudDeck(vault, reflected, sun);
#endif
    vec3 ground = mix(vec3(0.006, 0.009, 0.016), vec3(0.094, 0.126, 0.104), day);
    vec3 environment = mix(ground, vault, smoothstep(-0.12, 0.062, reflected.y));
    vec3 light = worldDirection(shadowLightPosition);
    float highlight = max(0.0, dot(reflected, light));
    float visible = smoothstep(0.005, 0.15, light.y) * (1.0 - stormCover());
    vec3 tint = mix(vec3(0.16, 0.24, 0.41), sunTint(sun.y), day);
    environment += tint * (0.33 * pow(highlight, 76.0) + 2.1 * pow(highlight, 510.0)) * visible;
#elif defined(NL_END) && defined(END_SKY)
    vec3 environment = mix(vec3(0.054, 0.031, 0.101), vec3(0.156, 0.126, 0.26), abs(reflected.y));
    access = 0.78;
#elif defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    vec3 environment = netherReflection(reflected.y, sky);
    access = 0.88;
#else
    vec3 environment = mix(linearColor(fogColor), linearColor(skyColor), smoothstep(-0.18, 0.71, reflected.y));
#endif
    return vec4(environment * access, access);
}
#endif

bool actorLayer(int category) {
    return category == ACTOR || category == PLATE;
}

vec3 filteredHit(vec2 uv, float hitZ, float travel, float rough, int quality, bool armor, bool actorHit) {
    vec3 center = textureLod(colortex0, armor || actorHit ? pixelCenter(uv) : uv, 0.0).rgb;
    float span = clamp(travel / max(hitZ, 0.25), 0.0, 1.5);
    float radius = REFLECTION_BLUR * (0.32 + rough * (6.0 + 20.0 * span));
    radius *= clamp(1.0 / (pixelSize().y * 900.0), 0.67, 1.80);
    if (radius < 0.55) return center;
    radius = min(radius, quality == 1 ? 2.35 : (quality == 2 ? 5.0 : 8.0));
    float depthRange = 0.12 + hitZ * 0.034;
    vec2 axis = vec2(0.934, 0.357);
    int samples = quality == 1 || radius < 1.35 ? 2 : (quality == 2 || radius < 2.6 ? 4 : 6);
    if (armor || actorHit) samples = quality == 1 ? 2 : 4;
    float total = 1.35;
    vec3 sum = center * total;
    for (int index = 0; index < 6; ++index) {
        if (index >= samples) break;
        float ring = (float(index) + 0.46) / float(samples);
        vec2 tap = uv + axis * pixelSize() * (radius * sqrt(ring));
        if (armor || actorHit) tap = pixelCenter(tap);
        axis = samples == 2 ? -axis : mat2(-0.7374, 0.6755, -0.6755, -0.7374) * axis;
        if (frameMargin(tap) < 0.001) continue;
        float tapZ = eyeDepth(textureLod(depthtex0, tap, 0.0).r);
        float difference = abs(tapZ - hitZ);
        if (difference >= depthRange) continue;
        int source = surfaceType(metadata(tap));
        if (source == FIRST_PERSON || (armor && source == PLATE)) continue;
        if (actorHit && !actorLayer(source)) continue;
#ifndef EFFECT_REFLECTION
        if (source == SKY_OR_FX) continue;
#endif
        float weight = (1.0 - 0.59 * ring) * (1.0 - smoothstep(0.25 * depthRange, depthRange, difference));
        sum += textureLod(colortex0, tap, 0.0).rgb * weight;
        total += weight;
    }
    return sum / total;
}

vec4 sceneReflection(vec2 originUV, vec3 origin, vec3 normal, float rough, float weight, int category) {
    int quality = category == LIQUID ? WATER_REFLECTION : REFLECTION_QUALITY;
    if (quality == 0 || weight < 0.022 || rough > 0.56 || category == FIRST_PERSON) return vec4(0.0);
    if (quality == 1 && category == RAIN_FILM && abs(normal.y) < 0.5) return vec4(0.0);
    int steps = quality == 1 ? 10 : (quality == 2 ? 16 : 22);
    float reach = quality == 1 ? 36.0 : (quality == 2 ? 56.0 : 72.0);
    float distanceToEye = length(origin);
    if (distanceToEye > reach || distanceToEye < 0.12) return vec4(0.0);
    vec3 viewNormal = inView(normal);
    vec3 incoming = origin / distanceToEye;
    float facing = -dot(incoming, viewNormal);
    if (facing <= 0.015) return vec4(0.0);
    bool armor = category == PLATE;
    bool sceneSurface = !actorLayer(category);
    vec3 ray = reflect(incoming, viewNormal);
    vec3 start = origin + viewNormal * (0.038 + 0.002 * distanceToEye);
    float previous = 0.0;
    float first = 0.085 + distanceToEye * 0.003;
    float budget = min(reach, max(3.0, (far + origin.z) / max(0.01, -ray.z)));
    float nearWeight = mix(0.065, 0.24, smoothstep(2.0, 23.0, distanceToEye));
    float wall = sceneSurface ? 1.0 - smoothstep(0.30, 0.72, abs(normal.y)) : 0.0;
    float wallRange = min(budget, -start.z / max(0.001, ray.z));
    float closeRange = min(budget, float(steps) * (quality == 1 ? 0.54 : 0.48));
    vec4 curve = vec4(wall * closeRange, (1.0 - wall) * budget * nearWeight,
                      (1.0 - wall) * budget * (1.0 - nearWeight), wall * max(0.0, wallRange - closeRange));
    float depthRate = max(ray.z, -1.55 * ray.z);
    vec3 clipStart = (gbufferProjection * vec4(start, 1.0)).xyw;
    vec3 clipRay = (gbufferProjection * vec4(ray, 0.0)).xyw;
    vec2 center = vec2(0.5);
#if ANTIALIASING == 2
    center += sampleShift(frameCounter);
#endif
    for (int index = 1; index <= 22; ++index) {
        if (index > steps) break;
        float progress = float(index) / float(steps);
        float squared = progress * progress;
        float travel = first + dot(curve, vec4(progress, squared, squared * progress, squared * squared * squared));
        float pointZ = start.z + ray.z * travel;
        if (pointZ > -0.07) break;
        vec3 clip = clipStart + clipRay * travel;
        vec2 uv = center + 0.5 * clip.xy / clip.z;
        if (frameMargin(uv) < 0.002) break;
        float sampled = textureLod(depthtex0, uv, 0.0).r;
        float gap = -pointZ - eyeDepth(sampled);
        bool crossed = sampled < 1.0 && gap >= 0.0;
        if (!crossed && sceneSurface && sampled < 1.0 && abs(ray.z) > 0.05 && gap >= -depthRate * (travel - previous)) {
            crossed = actorLayer(surfaceType(metadata(uv)));
        }
        if (!crossed) {
            previous = travel;
            continue;
        }
        float lower = previous;
        float upper = travel;
        float hitDepth = sampled;
        for (int refine = 0; refine < 4; ++refine) {
            if (gap < 0.0 || (refine == 3 && quality == 1)) break;
            float middle = (lower + upper) * 0.5;
            vec3 testClip = clipStart + clipRay * middle;
            vec2 midpoint = center + 0.5 * testClip.xy / testClip.z;
            float target = textureLod(depthtex0, midpoint, 0.0).r;
            if (-(start.z + ray.z * middle) > eyeDepth(target)) {
                upper = middle;
                hitDepth = target;
                uv = midpoint;
            } else lower = middle;
        }
        pointZ = start.z + ray.z * upper;
        vec3 hit = viewAt(uv, hitDepth);
        float thickness = min(0.65, 0.095 + abs(pointZ) * 0.007 + (travel - previous) * 0.055);
        float mismatch = abs(hit.z - pointZ);
        if ((armor || (category == LIQUID && quality >= 2)) && mismatch > 0.025 && ray.z < -0.05) {
            float planeTravel = clamp((hit.z - start.z) / ray.z, lower, upper);
            vec3 candidate = start + ray * planeTravel;
            vec2 targetUV = projectView(candidate);
            float correctedDepth = textureLod(depthtex0, targetUV, 0.0).r;
            float error = abs(eyeDepth(correctedDepth) + candidate.z);
            if (correctedDepth < 1.0 && error < mismatch) {
                hitDepth = correctedDepth;
                uv = targetUV;
                hit = viewAt(uv, hitDepth);
                mismatch = error;
            }
        }
        if (hitDepth >= 1.0) break;
        int targetKind = surfaceType(metadata(uv));
        if (targetKind == FIRST_PERSON || (armor && targetKind == PLATE)) break;
        bool actorHit = sceneSurface && actorLayer(targetKind);
        if (actorHit && abs(ray.z) > 0.05) {
            float actorTravel = (hit.z - origin.z) / ray.z;
            if (actorTravel < 0.06 || actorTravel > reach) break;
            vec2 actorUV = projectView(origin + ray * actorTravel);
            if (frameMargin(actorUV) < 0.002) break;
            int layer = surfaceType(metadata(actorUV));
            if (!actorLayer(layer)) break;
            float actorDepth = textureLod(depthtex0, actorUV, 0.0).r;
            if (actorDepth >= 1.0) break;
            vec3 actor = viewAt(actorUV, actorDepth);
            mismatch = abs(actor.z - hit.z);
            thickness = min(0.34, 0.16 - 0.014 * hit.z);
            upper = actorTravel;
            hit = actor;
            uv = actorUV;
            targetKind = layer;
        }
        if (mismatch > thickness) break;
        float separation = dot(hit - origin, viewNormal);
        float screenGap = length((uv - originUV) / pixelSize());
        if (screenGap < 1.5 || separation < 0.021) break;
        vec2 hitUV = pixelCenter(uv);
        float incidence = 1.0;
        if (targetKind == SKY_OR_FX) {
#ifndef EFFECT_REFLECTION
            break;
#endif
        } else if (!actorHit && targetKind != RADIANT && targetKind != MOLTEN) {
            vec3 hitNormal = inView(unpackNormal(textureLod(colortex2, hitUV, 0.0).rg));
            incidence = -dot(hitNormal, ray);
            if (incidence <= 0.025) break;
        }
        float confidence = smoothstep(0.003, actorHit ? 0.032 : 0.078, frameMargin(uv));
        confidence *= 1.0 - smoothstep(0.55, 1.0, max(distanceToEye, upper) / reach);
        confidence *= 1.0 - smoothstep(0.45, 1.0, mismatch / thickness);
        confidence *= 1.0 - smoothstep(0.32, 0.56, rough);
        if (armor) {
            confidence *= smoothstep(0.025, 0.32, min(facing, incidence)) * smoothstep(1.5, 7.0, screenGap);
            confidence *= smoothstep(0.021, 0.22, separation) * smoothstep(0.018, 0.15, frameMargin(uv));
            confidence *= 1.0 - smoothstep(0.28, 0.92, mismatch / thickness);
            if (targetKind == ACTOR) confidence *= smoothstep(0.40, 1.45, upper);
            rough = max(0.38, rough);
        }
        if (confidence < 0.003) break;
        vec3 color = filteredHit(uv, -hit.z, upper, rough, quality, armor, actorHit);
#ifdef EFFECT_REFLECTION
        if (targetKind == RADIANT || targetKind == ACTOR || targetKind == PLATE) color *= 1.26;
#endif
        return vec4(min(color, vec3(8.0)) * confidence, confidence);
    }
    return vec4(0.0);
}
