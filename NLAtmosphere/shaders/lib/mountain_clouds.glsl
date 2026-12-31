#include "/lib/cloud_field.glsl"

flat in vec4 bankSun;
flat in vec3 bankBase;
flat in vec3 bankLight;

vec2 bankLayer(vec3 direction, float reach, float altitude, float focus, vec2 wind) {
    float offset = altitude - cameraPosition.y;
    float along = clamp((direction.y * offset + 0.042 * focus) / (direction.y * direction.y + 0.042), 48.0, 158.0);
    float height = direction.y * along - offset;
    if (abs(height) >= 16.0 || reach <= along - 20.0) return vec2(0.0);
    vec2 plane = (cameraPosition.xz + direction.xz * along) * 0.026 + wind;
    vec3 mass = vaporNoise(plane);
    vec3 curl = vaporNoise(plane * 3.27 + 0.58 * mass.rb + vec2(4.7, 11.2));
    float relative = (height + 6.0 * (mass.g - 0.5) + 3.8 * (curl.r - 0.5)) / (4.0 + 6.2 * mass.b);
    float body = mass.r * 0.62 + curl.g * 0.38 - 0.30 * abs(relative);
    float opacity = smoothstep(0.16, 0.65, body) * (1.0 - smoothstep(0.48, 1.0, abs(relative)));
    opacity *= smoothstep(along - 20.0, along + 12.0, reach);
    float lit = smoothstep(-0.67, 0.79, relative + 0.74 * (curl.b - 0.5) + 0.38 * (1.0 - opacity));
    return vec2(opacity, opacity * lit);
}

vec3 mountainClouds(vec3 scene, vec3 relativePos, float sky, bool background) {
    if (bankSun.w < 0.001 || sky <= 0.08) return scene;
    float distance = max(length(relativePos), 0.001);
    vec3 ray = relativePos / distance;
    float reach = background ? far : distance;
    if (reach <= 40.0 || abs(ray.y) >= 0.80) return scene;
    vec2 wind = 1.74 * cloudWind();
    vec2 bank = bankLayer(ray, reach, 185.0, 69.0, wind);
#if MOUNTAIN_CLOUDS == 2
    vec2 crest = bankLayer(ray, reach, 192.0, 106.0, wind * 0.83 + vec2(7.3, -35.1));
    bank += (1.0 - bank.x) * crest * 0.83;
#endif
    if (bank.x < 0.001) return scene;
    float forward = max(dot(ray, bankSun.xyz), 0.0);
    float blend = bankSun.w * smoothstep(0.08, 0.66, sky) * (1.0 - smoothstep(0.50, 0.80, abs(ray.y))) * smoothstep(40.0, 82.0, reach);
    vec3 cloud = bankBase * bank.x + bankLight * (bank.y + 0.24 * forward * forward * bank.x);
    return scene * (1.0 - bank.x * blend) + cloud * blend;
}
