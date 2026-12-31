uniform float nightVision;
uniform float darknessLightFactor;
#if defined(NL_NATURAL_SKY) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
uniform float nlClimate;
#endif
#if defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
uniform ivec2 eyeBrightnessSmooth;
#endif

#if defined(NL_OVERWORLD)
const float sunPathRotation = -28.0;
const float ambientOcclusionLevel = 0.78;
#endif

vec3 blockLight(float level) {
#if defined(NL_OVERWORLD)
    float steps = (1.0 - level) * 15.0;
    float core = 1.0 / (1.0 + steps * (0.19 + 0.082 * steps));
    vec3 flame = mix(vec3(1.0, 0.46, 0.205), vec3(1.0, 0.685, 0.37), core * core);
    return flame * (level * level * (0.13 + 1.95 * core));
#else
    float falloff = level * level * (0.17 + 0.83 * level * level);
    vec3 flame = mix(vec3(1.0, 0.36, 0.115), vec3(1.0, 0.668, 0.325), falloff);
    return flame * (1.72 * falloff);
#endif
}

#if defined(NL_TERRAIN) && defined(NL_OVERWORLD)
#ifdef NL_LAMP_FIELD
float lampPlane(vec3 face, vec3 gradient, float energy, float irradiance) {
    vec3 axis = abs(face);
    float strength = dot(gradient, gradient);
    if (energy < 0.003 || strength < 0.012 || max(axis.x, max(axis.y, axis.z)) < 0.995) return 1.0;
    float plane = axis.y > 0.995 ? 0.0 : (axis.x > 0.995 ? 2.0 : 4.0);
    vec2 change = plane == 0.0 ? gradient.xz : (plane == 2.0 ? gradient.yz : gradient.xy);
    plane += float(change.x * change.y < -0.06);
    float trust = smoothstep(0.012, 0.48, strength) * (1.0 - smoothstep(2.5, 6.0, strength));
    float local = min(1.0, energy / max(0.045, irradiance));
    return (plane * 40.0 + 4.0 + 32.0 * trust * local) / 255.0;
}
#endif

float lampResponse(vec3 position, float level, vec3 face, vec3 normal, out vec3 gradient) {
    vec3 across = dFdx(position);
    vec3 along = dFdy(position);
    vec2 change = vec2(dFdx(level), dFdy(level)) * 15.0;
    gradient = vec3(0.0);
    if (level <= 0.06) return 1.0;
    vec3 tangent = cross(along, face);
    float area = dot(across, tangent);
    gradient = (change.x * tangent + change.y * cross(face, across)) * sign(area) / max(1e-8, abs(area));
    float strength = dot(gradient, gradient);
    float trust = 1.0 - smoothstep(2.4, 7.5, strength);
    trust *= 1.0 - smoothstep(0.04, 0.36, max(dot(across, across), dot(along, along)));
    float weight = trust * smoothstep(0.06, 0.55, level);
#if defined(NL_SOFT_LAMP) && !defined(NL_TRANSLUCENT)
    float tilt = dot(normal, gradient) * inversesqrt(0.48 + strength);
    float response = 0.86 * tilt - 0.19 * (1.0 - dot(face, normal));
#ifndef NL_LAMP_FIELD
    float ridge = max(0.0, 1.0 - abs(1.0 - strength));
    response -= 0.085 * ridge * (1.0 - smoothstep(0.69, 0.91, level));
#endif
    return 1.0 + weight * response;
#else
    vec3 towardLight = (face + gradient) * inversesqrt(1.0 + strength);
    return mix(1.0, 0.63 + 0.45 * max(0.0, dot(normal, towardLight)), weight);
#endif
}
#endif

vec3 surfaceLight(vec3 lightmapRGB, vec2 level, vec3 normal, vec3 toEye, vec3 toLight,
                  float sunHeight, float visibility, int kind, bool blades, vec3 lamp, out float direct) {
    float sky = level.y * level.y;
    float upward = clamp(0.5 + normal.y * 0.5, 0.0, 1.0);
    float incidence = dot(normal, toLight);
    float lit = max(incidence, 0.0) * visibility;
    vec3 result;
#if defined(NL_OVERWORLD)
    float day = daylight(sunHeight);
#if defined(NL_SOFT_LAMP) && defined(NL_TERRAIN) && !defined(NL_TRANSLUCENT)
    float ember = sky * (1.0 - day) * smoothstep(0.20, 0.90, level.x);
#ifndef NL_LAMP_FIELD
    ember *= 0.62;
#endif
    lamp *= vec3(1.0) + vec3(0.67, 0.26, 0.12) * ember;
#endif
    float dusk = goldenHour(sunHeight);
    float storm = stormCover();
    float sunUp = smoothstep(-0.035, 0.24, sunHeight);
    float moonUp = 1.0 - smoothstep(-0.31, -0.01, sunHeight);
#if defined(NL_MINING)
    float aboveHorizon = smoothstep(0.012, 0.17, toLight.y);
    sunUp *= aboveHorizon;
    moonUp *= aboveHorizon;
#endif
    float access = smoothstep(0.47, 0.99, level.y);
#ifdef NL_NATURAL_SKY
    vec3 vault = mix(vec3(0.039, 0.065, 0.127), vec3(0.331, 0.465, 0.676), day);
    vault = mix(vault, vec3(0.222, 0.239, 0.378), 0.57 * dusk);
    vec3 bounce = mix(vec3(0.021, 0.026, 0.044), vec3(0.234, 0.239, 0.271), day);
    bounce = mix(bounce, vec3(0.142, 0.116, 0.190), 0.73 * dusk);
#else
    vec3 vault = mix(vec3(0.039, 0.065, 0.127), vec3(0.345, 0.485, 0.705), day);
    vault = mix(vault, vec3(0.235, 0.271, 0.403), 0.61 * dusk);
    vec3 bounce = mix(vec3(0.021, 0.026, 0.044), vec3(0.235, 0.201, 0.174), day);
#endif
    vec3 ambient = mix(bounce, vault, upward * (0.68 + 0.32 * upward));
    ambient *= 0.93 + 0.07 * normal.z;
    vec3 overcast = mix(vec3(0.033, 0.055, 0.087), vec3(0.48, 0.575, 0.665), day);
    ambient = mix(ambient, overcast * (0.47 + upward * 0.53), storm);
    float beam = access * (1.0 - 0.91 * storm);
    vec3 sunlight = sunTint(sunHeight) * sunUp * (1.39 + 0.53 * dusk);
    vec3 moonlight = vec3(0.078, 0.125, 0.206) * moonUp;
    direct = lit * beam * (sunUp + 0.21 * moonUp);
    if (kind == FOLIAGE) {
        float backlit = max(0.0, dot(-toEye, toLight));
        float transmission = 0.23 + 0.21 * abs(incidence) + 0.32 * backlit * backlit;
#ifdef NL_NATURAL_SKY
        if (!blades) {
            float through = backlit * backlit * (0.47 + 0.32 * dusk);
            transmission += through * (1.0 - 0.53 * abs(incidence));
            ambient += vec3(0.093, 0.118, 0.088) * (day * (0.68 + through) * (1.0 - storm));
        }
#endif
        lit = 0.57 * lit + 0.49 * visibility * transmission;
        if (blades) {
            float tuft = 0.14 + 0.74 * max(toLight.y, 0.0) + 0.08 * backlit * backlit;
            lit = mix(lit, tuft * visibility, 0.82);
            ambient = mix(ambient, mix(vault, overcast, storm), 0.62);
        }
        ambient *= vec3(1.04, 1.065, 0.93);
    }
    vec3 outdoors = ambient * sky;
#if defined(NL_TERRAIN)
    float softDay = smoothstep(-0.26, 0.22, sunHeight);
    float skylightBounce = (level.y - sky) * smoothstep(0.04, 0.36, level.y);
    vec3 reflectedSky = ambient * (0.54 + 0.18 * storm) + vec3(0.103, 0.098, 0.083) * (0.60 + 0.40 * dusk);
    outdoors += reflectedSky * (skylightBounce * softDay);
    float diffuseSky = level.y * smoothstep(0.10, 0.69, level.y);
    float scattered = diffuseSky * (0.094 + 0.081 * upward) * (1.0 - storm);
    vec3 daylightFill = mix(sunlight, vec3(sunlight.g), 0.48);
    outdoors += daylightFill * scattered;
    outdoors += sunlight * (0.041 * beam * (1.0 - visibility) * max(incidence, 0.0));
#if defined(NL_NATURAL_SKY) && !defined(NL_TRANSLUCENT)
    float cold = 1.0 - smoothstep(0.04, 0.37, nlClimate);
    float reflectedSnow = cold * (0.24 + 0.76 * (1.0 - upward)) * diffuseSky * day * (1.0 - 0.72 * storm);
    outdoors += vec3(0.119, 0.151, 0.204) * reflectedSnow;
    if (kind == SNOW) {
        float softLight = smoothstep(-0.30, 0.84, incidence) * visibility;
        lit = mix(lit, softLight, 0.23);
        outdoors *= mix(vec3(1.0), vec3(0.82, 0.913, 1.064), day * (1.0 - 0.79 * lit));
    }
#ifdef NL_LANDSCAPE
    float relief = sunUp * (1.0 - storm) * smoothstep(0.55, 0.96, level.y);
    float facing = smoothstep(-0.12, 0.78, incidence) * visibility;
    float exposure = relief * (kind == FOLIAGE ? 0.21 : (kind == SNOW ? 0.74 : 0.46));
    outdoors *= 1.0 - vec3(1.02, 0.97, 0.88) * exposure * (1.0 - 0.65 * facing);
    if (kind == SNOW || kind == STONE || kind == WOOD) lit *= 1.0 - 0.43 * relief * (1.0 - smoothstep(0.06, 0.54, incidence));
    sunlight *= 1.0 + vec3(0.39, 0.29, 0.18) * relief;
#endif
#endif
    sunlight *= 0.82;
#endif
    outdoors += (sunlight + moonlight) * (lit * beam);
    outdoors += lightning() * sky * vec3(0.48, 0.60, 0.84);
#if defined(NL_MINING)
    vec3 mineAmbient = vec3(0.49, 0.515, 0.55) * (0.73 + 0.27 * upward);
    result = outdoors + mineAmbient * (1.0 - 0.80 * day * sky);
    result += lamp * (0.77 - 0.26 * day * sky);
#else
    result = outdoors + lamp * (1.0 - 0.43 * day * sky);
    result += (vec3(0.018, 0.022, 0.03) + 0.135 * lightmapRGB) * (1.0 - sky);
#endif
#elif defined(NL_NETHER) && defined(NETHER_ATMOSPHERE)
    float warmth = level.x * level.x;
    float underlight = clamp(0.52 - 0.48 * normal.y, 0.0, 1.0);
    vec3 fill = mix(vec3(0.202, 0.113, 0.127), vec3(0.273, 0.218, 0.284), upward);
    fill *= (0.94 + 0.09 * normal.z - 0.055 * normal.x) * mix(0.74, 1.0, visibility);
    float adaptation = 1.0 + 0.12 * (1.0 - smoothstep(15.0, 182.0, float(eyeBrightnessSmooth.x)));
    fill *= netherTint() * (NETHER_AMBIENT * adaptation);
    vec3 reflected = vec3(1.06, 0.295, 0.065) * (warmth * underlight * LAVA_INTENSITY);
    float cool = (nlValley + 0.30 * nlWarped) * NETHER_BIOME_TINT * (1.0 - smoothstep(0.63, 0.96, level.x));
    vec3 local = reflected + lamp * vec3(0.83, 0.71, 0.61);
    result = fill + mix(local, vec3(0.18, 0.64, 0.91) * lamp.r, 0.78 * cool);
    direct = 0.34 * warmth * underlight;
#elif defined(NL_END)
    float crown = smoothstep(-0.32, 0.92, incidence);
    float overhead = crown * mix(0.25, 1.0, visibility);
    direct = 0.31 * overhead;
#ifdef END_SKY
    vec3 diffuseSky = vec3(0.30, 0.268, 0.404) + vec3(0.36, 0.382, 0.535) * overhead;
#else
    vec3 diffuseSky = vec3(0.325 + 0.37 * overhead);
#endif
    result = diffuseSky * (0.77 + 0.23 * upward) + lamp * 0.72;
#else
    float beam = smoothstep(0.38, 0.98, level.y) * smoothstep(0.015, 0.18, toLight.y);
    direct = lit * beam;
    float shade = beam * smoothstep(0.0, 0.23, incidence) * (1.0 - visibility);
    result = lightmapRGB * (0.69 + 0.31 * upward + 0.37 * direct) * (1.0 - 0.20 * shade);
#endif
    result = mix(result, max(result, lightmapRGB), clamp(nightVision, 0.0, 1.0));
    return mix(result, min(result, lightmapRGB), clamp(darknessLightFactor * 2.0, 0.0, 1.0));
}
