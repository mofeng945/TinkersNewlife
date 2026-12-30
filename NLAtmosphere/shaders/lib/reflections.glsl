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
    if (dot(incoming, viewNormal) >= -0.015) return vec4(0.0);
    vec3 ray = reflect(incoming, viewNormal);
    vec3 start = origin + viewNormal * (0.038 + 0.002 * distanceToEye);
    float previous = 0.0;
    float first = 0.085 + distanceToEye * 0.003;
    float budget = min(reach, max(3.0, (far + origin.z) / max(0.01, -ray.z)));
    float nearWeight = mix(0.065, 0.24, smoothstep(2.0, 23.0, distanceToEye));
    for (int index = 1; index <= 22; ++index) {
        if (index > steps) break;
        float progress = float(index) / float(steps);
        float travel = first + budget * progress * progress * mix(nearWeight, 1.0, progress);
        vec3 point = start + ray * travel;
        if (point.z > -0.07) break;
        vec2 uv = projectView(point);
        if (frameMargin(uv) < 0.002) break;
        float sampled = textureLod(depthtex0, uv, 0.0).r;
        float gap = -point.z - eyeDepth(sampled);
        if (sampled >= 1.0 || gap < 0.0) {
            previous = travel;
            continue;
        }
        float lower = previous;
        float upper = travel;
        for (int refine = 0; refine < 4; ++refine) {
            if (refine == 3 && quality == 1) break;
            float middle = (lower + upper) * 0.5;
            vec3 testPoint = start + ray * middle;
            float target = eyeDepth(textureLod(depthtex0, projectView(testPoint), 0.0).r);
            if (-testPoint.z > target) upper = middle;
            else lower = middle;
        }
        point = start + ray * upper;
        uv = projectView(point);
        float hitDepth = textureLod(depthtex0, uv, 0.0).r;
        vec3 hit = viewAt(uv, hitDepth);
        float thickness = min(0.65, 0.095 + abs(point.z) * 0.007 + (travel - previous) * 0.055);
        float mismatch = abs(hit.z - point.z);
        if (category == LIQUID && quality >= 2 && mismatch > 0.025 && ray.z < -0.05) {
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
        if (hitDepth >= 1.0 || mismatch > thickness) break;
        if (length((uv - originUV) / pixelSize()) < 1.5 || dot(hit - origin, viewNormal) < 0.021) break;
        vec2 hitUV = pixelCenter(uv);
        int targetKind = surfaceType(metadata(hitUV));
        if (targetKind == FIRST_PERSON) break;
        if (targetKind == SKY_OR_FX) {
#ifndef EFFECT_REFLECTION
            break;
#endif
        } else if (targetKind != RADIANT && targetKind != MOLTEN) {
            vec3 hitNormal = inView(unpackNormal(textureLod(colortex2, hitUV, 0.0).rg));
            if (dot(hitNormal, ray) >= -0.025) break;
        }
        float confidence = smoothstep(0.003, 0.078, frameMargin(uv));
        confidence *= 1.0 - smoothstep(0.55, 1.0, max(distanceToEye, upper) / reach);
        confidence *= 1.0 - smoothstep(0.45, 1.0, mismatch / thickness);
        confidence *= 1.0 - smoothstep(0.32, 0.56, rough);
        vec3 color = textureLod(colortex0, uv, 0.0).rgb;
        if (rough > 0.11) {
            vec2 radius = pixelSize() * min(3.8, rough * (2.5 + upper * 0.45));
            vec2 offset = radius * vec2(0.93, 0.37);
            color = 0.5 * color + 0.25 * (textureLod(colortex0, uv + offset, 0.0).rgb + textureLod(colortex0, uv - offset, 0.0).rgb);
        }
#ifdef EFFECT_REFLECTION
        if (targetKind == RADIANT || targetKind == ACTOR || targetKind == PLATE) color *= 1.26;
#endif
        return vec4(min(color, vec3(8.0)) * confidence, confidence);
    }
    return vec4(0.0);
}
