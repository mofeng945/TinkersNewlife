const int STONE_ORE = 150;
const int VIOLET_ORE = 151;
const int BISMUTHINITE_ORE = 152;
const int NETHER_ORE = 153;
const int END_ORE = 154;
const int DARK_ROCK_ORE = 155;
const int MUD_ORE = 156;
const int SCULK_ORE = 157;
const int ICE_ORE = 158;
const int GHELOTH_ORE = 159;
const int TITANIUM_ORE = 160;

float mineralMask(int ore, vec3 texel, float high) {
    float low = min(texel.r, min(texel.g, texel.b));
    float chroma = high - low;
    if (ore == STONE_ORE) return max(smoothstep(0.035, 0.085, chroma), smoothstep(0.645, 0.745, low));
    if (ore == BISMUTHINITE_ORE) return max(1.0 - smoothstep(0.16, 0.215, high), smoothstep(0.57, 0.75, low));
    if (ore == NETHER_GOLD || ore == QUARTZ_VEIN || ore == NETHER_ORE) {
        float contrast = max(smoothstep(0.05, 0.14, abs(texel.g - texel.b)), 1.0 - smoothstep(0.035, 0.14, texel.r - texel.g));
        return max(contrast, smoothstep(0.54, 0.70, high));
    }
    if (ore == END_ORE) {
        float yellow = 0.5 * (texel.r + texel.g) - texel.b;
        return max(smoothstep(0.045, 0.105, abs(texel.r - texel.g)), smoothstep(0.06, 0.15, abs(yellow - 0.235)));
    }
    if (ore == DARK_ROCK_ORE) return smoothstep(0.24, 0.37, high);
    if (ore == SCULK_ORE) return smoothstep(0.42, 0.56, high);
    if (ore == ICE_ORE) return smoothstep(0.73, 0.81, texel.g) * (1.0 - smoothstep(0.966, 0.985, texel.b));
    if (ore == GHELOTH_ORE) return smoothstep(0.065, 0.18, texel.g - texel.b);
    if (ore == TITANIUM_ORE) return smoothstep(0.003, 0.015, texel.g - max(texel.r, texel.b));
    if (ore == VIOLET_ORE) return smoothstep(0.08, 0.20, texel.b - texel.g);
    if (ore == MUD_ORE) return smoothstep(0.09, 0.22, texel.g - texel.r);
    if (ore == DEBRIS) return smoothstep(0.34, 0.51, low);
    if (ore == SOUL_RUBY) return smoothstep(0.18, 0.40, chroma);
    return 0.0;
}

vec3 mineralLight(int ore, vec3 texel, vec3 albedo, vec3 light, vec3 scene) {
    if ((ore < NETHER_GOLD || ore > TITANIUM_ORE) && ore != QUARTZ_VEIN && ore != DEBRIS && ore != SOUL_RUBY) return scene;
    float exposure = peak(light);
    if (exposure >= 0.57 || (min(texel.r, texel.b) > 0.98 && texel.g < 0.02)) return scene;
    float high = peak(texel);
    float mask = mineralMask(ore, texel, high);
    if (mask <= 0.0) return scene;
    float darkness = 1.0 - smoothstep(0.055, 0.57, exposure);
    float floorLight = 0.064 + 0.19 * high * high;
    vec3 pigment = albedo / max(peak(albedo), 0.003);
    if (ore == BISMUTHINITE_ORE) {
        pigment = mix(vec3(0.64, 0.77, 1.0), pigment, 0.32);
        floorLight *= 0.65;
    }
    return scene + pigment * (mask * darkness * max(0.0, floorLight - peak(scene)));
}
