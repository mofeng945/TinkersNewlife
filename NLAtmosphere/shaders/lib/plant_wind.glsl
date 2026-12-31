uniform vec3 cameraPosition;
uniform float frameTimeCounter;
uniform float rainStrength;
in vec3 at_midBlock;

bool catchesWind(int plant) {
    return plant == 107 || plant == 122 || (plant >= 181 && plant <= 186);
}

vec3 plantOffset(vec3 relative, int plant) {
    float rangeSq = dot(relative, relative);
    if (rangeSq >= 3600.0) return vec3(0.0);
    bool canopy = plant == 107;
    bool upper = plant == 183 || plant == 185;
    float tip = float(gl_MultiTexCoord0.y < mc_midTexCoord.y);
    float bend = canopy ? 1.0 : tip;
    if (plant >= 182 && plant <= 185) bend = upper ? mix(0.50, 1.22, tip) : tip * 0.50;
    if (bend == 0.0) return vec3(0.0);
    vec3 world = mod(cameraPosition, 1000.0) + relative;
    vec3 anchor = canopy ? floor(world + 0.5) : floor(world + at_midBlock * (1.0 / 64.0));
    if (upper) anchor.y -= 1.0;
    anchor = mod(anchor, 1000.0);
    float seed = fract(dot(anchor, vec3(0.347, 0.157, 0.619)));
    seed = fract(seed * (11.72 + 14.91 * seed));
    float time = mod(frameTimeCounter, 3600.0) * 0.00174532925;
    float cycles = floor(mix(canopy ? 362.0 : 635.0, canopy ? 805.0 : 1489.0, seed));
    float phase = time * cycles + 6.2831853 * seed;
    float gust = sin(time * 397.0 - dot(anchor.xz, vec2(0.21362830, 0.12566371)));
    float sway = sin(phase + 0.54 * gust);
    float crosswind = sin(time * (cycles + 317.0) - seed * 13.0);
    float strength = (0.70 + 0.30 * gust) * (1.0 + 0.45 * rainStrength);
    strength *= bend * (1.0 - smoothstep(676.0, 3600.0, rangeSq));
    strength *= canopy ? 0.023 : (plant == 186 ? 0.037 : (plant == 122 || plant == 182 || plant == 183 ? 0.084 : 0.065));
#if PLANT_WIND == 2
    strength *= 1.42;
#endif
    return vec3(0.72 * sway + 0.51 * gust, -0.068 * sway * sway, 0.32 * sway + 0.39 * crosswind) * strength;
}
