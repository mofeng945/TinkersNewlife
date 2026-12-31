vec2 lampNeighbor(vec2 uv, float planeDepth) {
    if (planeDepth < 0.10) return vec2(0.0);
    float margin = frameMargin(uv);
    if (margin <= 0.0) return vec2(0.0);
    float light = surfaceRecord(uv).a;
    if (light < 0.02 || light > 0.98) return vec2(0.0);
    float depth = eyeDepth(textureLod(depthtex0, uv, 0.0).r);
    float confidence = 1.0 - smoothstep(0.065, 0.22 + 0.004 * depth, abs(depth - planeDepth));
    return vec2((255.0 * light - 8.0) / 16.0, confidence * smoothstep(0.0, 0.065, margin));
}

float roundLamp(vec2 uv, float depth, float light, float packedPlane) {
    if (packedPlane > 0.94 || light < 0.225 || light > 0.975 || depth > 32.0) return 0.0;
    float code = floor(packedPlane * 255.0 + 0.5);
    float plane = floor(code * (1.0 / 40.0));
    float weight = clamp((code - plane * 40.0 - 4.0) / 32.0, 0.0, 1.0);
    if (weight < 0.075) return 0.0;
    float level = (255.0 * light - 8.0) / 16.0;
    float reach = max(0.0, 14.0 - level);
    float radiusHint = clamp(0.48 * reach, 0.84, 4.6);
    float turn = 2.0 * mod(plane, 2.0) - 1.0;
    vec3 tangent = plane < 2.0 ? vec3(1.0, 0.0, turn) : (plane < 4.0 ? vec3(0.0, 1.0, turn) : vec3(1.0, turn, 0.0));
    vec3 axis = inView(tangent);
    vec2 projected = axis.xy * vec2(gbufferProjection[0].x, gbufferProjection[1].y);
    vec2 room = (1.0 - abs(2.0 * uv - 1.0)) * depth;
    vec2 limit = room / max(abs(projected) + abs(axis.z), vec2(0.001));
    float span = min(radiusHint, 0.84 * min(limit.x, limit.y));
    if (span < 0.44) return 0.0;
    vec2 center = uv - 0.5;
#if ANTIALIASING == 2
    center -= sampleShift(frameCounter);
#endif
    vec2 offset = (0.5 * projected + center * axis.z) * span;
    float delta = axis.z * span;
    vec2 left = lampNeighbor(uv - offset / (depth + delta), depth + delta);
    vec2 right = lampNeighbor(uv + offset / (depth - delta), depth - delta);
    float ridge = level - 0.5 * (left.x + right.x);
    float aspect = clamp(ridge / max(0.47, span - 0.40), 0.0, 1.0);
    float radius = sqrt(0.5 + 0.5 * aspect * aspect);
    float adjustment = clamp(0.67 * reach * (0.822 - radius), -1.05, 0.64);
    float coverage = span / radiusHint;
    adjustment *= mix(smoothstep(0.25, 0.97, coverage), 1.0, aspect);
    weight *= smoothstep(0.44, 0.90, span) * smoothstep(0.62, 2.05, reach);
    weight *= left.y * right.y * (1.0 - smoothstep(18.0, 32.0, depth));
    weight *= smoothstep(0.225, 0.36, light);
    weight *= smoothstep(-0.65, -0.04, ridge) * (1.0 - smoothstep(1.12, 1.44, ridge / span));
    return weight * (exp2(adjustment) - 1.0);
}
