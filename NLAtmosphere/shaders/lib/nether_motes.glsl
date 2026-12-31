uniform sampler2D noisetex;

float netherMotes(vec3 view, int category) {
    bool spark = category == MOLTEN;
    if (!spark && category != GROUND && category != ALLOY) return 0.0;
    float amount = spark ? 1.0 : nlCrimson + nlWarped + nlDeltas + nlValley;
    if (amount < 0.01) return 0.0;
    float distanceToEye = length(view);
    float radius = spark ? 4.5 : 7.0;
    if (distanceToEye < radius || (spark && distanceToEye >= 26.0)) return 0.0;
    vec3 ray = mat3(gbufferModelViewInverse) * (view / distanceToEye);
    float period = float(textureSize(noisetex, 0).x);
    vec3 drift = spark ? vec3(-1.0, -9.0, 1.0) : vec3(1.0, 2.0, -1.0);
    float scale = spark ? 2.0 : 1.25;
    vec3 camera = mod(cameraPosition * scale, period);
    vec3 probe = camera + ray * (radius * scale) + drift * (frameTimeCounter * (period / 3600.0));
    vec3 cell = floor(probe);
    ivec2 index = ivec2(mod(cell.xy + cell.z * vec2(31.0, 71.0), period));
    vec3 seed = texelFetch(noisetex, index, 0).rgb;
#if NETHER_PARTICLES == 1
    if (fract(dot(seed, vec3(9.0, 19.0, 7.0))) > 0.51) return 0.0;
#endif
    vec3 offset = (seed - 0.5) * 0.46 + 0.5 - fract(probe);
    float along = dot(offset, ray);
    vec3 radial = offset - ray * along;
    if (spark) radial.y *= 0.66;
    float width = 0.025 + 0.022 * seed.b;
    float fleck = 1.0 - smoothstep(0.0, width * width, dot(radial, radial));
    float life = 1.0 - smoothstep(0.04, 0.19, abs(along));
    float visible = smoothstep(radius, radius + 0.85, distanceToEye);
    if (spark) visible *= 1.0 - smoothstep(13.0, 26.0, distanceToEye);
    return fleck * life * visible * amount;
}
