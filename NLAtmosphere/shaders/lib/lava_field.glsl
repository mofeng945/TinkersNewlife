float lavaContact(vec2 uv, vec3 origin, float radius) {
    if (frameMargin(uv) <= 0.001 || surfaceType(metadata(uv)) != MOLTEN) return 0.0;
    float depth = textureLod(depthtex0, uv, 0.0).r;
    vec3 delta = viewAt(uv, depth) - origin;
    float below = -(mat3(gbufferModelViewInverse) * delta).y;
    float reach = 1.0 - smoothstep(radius * radius * 0.32, radius * radius, dot(delta, delta));
    return reach * smoothstep(-0.06, 0.24, below);
}

void lavaField(vec2 uv, vec3 origin, float light, int category, out float bounce, out float heat) {
    float depth = -origin.z;
    heat = 0.0;
    bounce = 0.0;
#if defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE)
    if (depth > 42.0) return;
#else
    if (depth > 26.0) return;
#endif
    float nearFade = 1.0 - smoothstep(11.0, 26.0, depth);
    if (category == MOLTEN) {
#ifdef LAVA_HEAT_HAZE
        heat = nearFade;
#endif
#if defined(NETHER_ATMOSPHERE) && defined(LAVA_BOUNCE)
        if (nearFade > 0.0) {
            vec2 bank = uv + vec2(0.0, min(0.013, gbufferProjection[1].y * 0.058 / max(depth, 0.1)));
            if (bank.y < 1.0 && surfaceType(metadata(bank)) == GROUND) {
                float wall = eyeDepth(textureLod(depthtex0, bank, 0.0).r);
                bounce = nearFade * (1.0 - smoothstep(0.14, 0.76, abs(wall - depth)));
            }
        }
#endif
        return;
    }
#ifdef NETHER_ATMOSPHERE
    if (light < 0.08) return;
#endif
    vec3 down = inView(vec3(0.0, -1.0, 0.0));
    vec2 projection = vec2(gbufferProjection[0].x, gbufferProjection[1].y);
    vec2 drop = 0.5 * (projection * down.xy + (2.0 * uv - 1.0) * down.z) / max(1.0, depth);
    float close = 0.0;
    if (nearFade > 0.0) {
        close = lavaContact(uv + drop * min(0.44, 0.065 * depth), origin, 1.65);
#ifdef LAVA_HEAT_HAZE
        heat = 0.76 * close * nearFade;
#endif
    }
#ifdef LAVA_BOUNCE
#ifdef NETHER_ATMOSPHERE
    float height = 0.42 + 15.0 * (1.0 - light);
    float below = lavaContact(uv + drop * height, origin, height + 3.25);
    bounce = (0.27 * close + 0.73 * below) * smoothstep(0.12, 0.98, light);
    bounce *= 1.0 - smoothstep(23.0, 42.0, depth);
#endif
#endif
}
