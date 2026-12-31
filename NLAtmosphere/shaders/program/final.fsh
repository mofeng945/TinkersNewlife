#include "/lib/settings.glsl"

#if ANTIALIASING == 2
uniform sampler2D colortex6;
#else
uniform sampler2D colortex0;
#endif
uniform vec3 sunPosition;
uniform mat4 gbufferModelViewInverse;
uniform ivec2 eyeBrightnessSmooth;
uniform float nlBrightness;
in vec2 screenUV;

vec3 displayColor(vec3 linearRGB) {
    vec3 low = linearRGB * 12.92;
    vec3 high = 1.055 * pow(linearRGB, vec3(1.0 / 2.4)) - 0.055;
    return mix(low, high, greaterThan(linearRGB, vec3(0.0031308)));
}

float edgeLuma(vec3 color) {
    return sqrt(max(0.0, dot(color, vec3(0.2126, 0.7152, 0.0722))));
}

vec3 antiAlias() {
#if ANTIALIASING == 2
    return textureLod(colortex6, screenUV, 0.0).rgb;
#else
    vec3 center = textureLod(colortex0, screenUV, 0.0).rgb;
#if ANTIALIASING == 1
    vec2 pixel = 1.0 / vec2(textureSize(colortex0, 0));
    vec2 other = vec2(-pixel.x, pixel.y);
    vec3 upperRight = textureLod(colortex0, screenUV + pixel, 0.0).rgb;
    vec3 upperLeft = textureLod(colortex0, screenUV + other, 0.0).rgb;
    vec3 lowerLeft = textureLod(colortex0, screenUV - pixel, 0.0).rgb;
    vec3 lowerRight = textureLod(colortex0, screenUV - other, 0.0).rgb;
    float ne = edgeLuma(upperRight);
    float nw = edgeLuma(upperLeft);
    float sw = edgeLuma(lowerLeft);
    float se = edgeLuma(lowerRight);
    float middle = edgeLuma(center);
    float low = min(middle, min(min(ne, nw), min(se, sw)));
    float high = max(middle, max(max(ne, nw), max(se, sw)));
    float threshold = max(0.028, high * 0.125);
    if (high - low <= threshold) return center;
    vec2 tangent = vec2(sw + se - nw - ne, ne + se - nw - sw);
    float bias = max(0.008, 0.03 * (ne + nw + sw + se));
    tangent = pixel * clamp(tangent / (min(abs(tangent.x), abs(tangent.y)) + bias), -5.0, 5.0);
    vec3 inner = 0.5 * (textureLod(colortex0, screenUV - tangent / 6.0, 0.0).rgb + textureLod(colortex0, screenUV + tangent / 6.0, 0.0).rgb);
    vec3 outer = 0.5 * inner + 0.25 * (textureLod(colortex0, screenUV - tangent * 0.5, 0.0).rgb + textureLod(colortex0, screenUV + tangent * 0.5, 0.0).rgb);
    float test = edgeLuma(outer);
    float contrast = (high - low) / max(high, 0.04);
    float edge = smoothstep(0.15, 0.68, contrast);
    float valid = smoothstep(0.0, 0.15 * (high - low), min(test - low, high - test));
    vec3 filtered = mix(center, mix(inner, outer, valid), 0.39 + 0.40 * edge);
    float isolated = abs(middle - 0.25 * (ne + nw + se + sw)) / (high - low);
    float speck = smoothstep(0.36, 0.84, isolated) * (1.0 - smoothstep(0.49, 0.83, contrast));
    vec3 neighborhood = (upperRight + upperLeft + lowerRight + lowerLeft) * 0.25;
    filtered = mix(filtered, neighborhood, 0.24 * speck);
    return mix(center, filtered, smoothstep(threshold, 1.92 * threshold, high - low));
#else
    return center;
#endif
#endif
}

void main() {
    vec3 scene = max(antiAlias(), vec3(0.0)) * EXPOSURE;
    float luminance = dot(scene, vec3(0.2126, 0.7152, 0.0722));
    float dimArea = 1.0 - smoothstep(32.0, 228.0, float(max(eyeBrightnessSmooth.x, eyeBrightnessSmooth.y)));
    float lift = 0.064 + 0.21 * dimArea + 0.18 * clamp(nlBrightness, 0.0, 1.0);
    float daylightAdaptation = 0.0;
#if defined(NL_OVERWORLD)
    float sunHeight = normalize(mat3(gbufferModelViewInverse) * sunPosition).y;
    float night = 1.0 - smoothstep(-0.17, 0.13, sunHeight);
    lift += (NIGHT_BRIGHTNESS - 1.0) * night;
    daylightAdaptation = smoothstep(-0.14, 0.24, sunHeight) * smoothstep(28.0, 194.0, float(eyeBrightnessSmooth.y));
#endif
    scene = max(mix(vec3(luminance), scene, SATURATION), vec3(0.0));
    float midtone = max(luminance, 0.000001);
    float gain = pow(midtone / 0.18, CONTRAST - 1.0);
    gain *= 1.0 + lift / (1.0 + 28.0 * midtone);
    float toe = 1.0 - smoothstep(0.023, 0.12, midtone);
    float indoor = 0.90 + 0.16 * smoothstep(0.012, 0.27, midtone) + 0.16 * toe;
    float outdoor = 0.94 + 0.235 / (1.0 + 12.0 * midtone);
    gain *= mix(indoor, outdoor, daylightAdaptation);
    scene *= pow(midtone * gain, 1.0 / GAMMA) / midtone;
    float brightest = max(scene.r, max(scene.g, scene.b));
    float knee = mix(0.54, 0.445, daylightAdaptation);
    float shoulder = max(0.0, brightest - knee);
    float mapped = min(brightest, knee) + (1.0 - knee) * shoulder / (1.0 - knee + shoulder);
#if defined(NL_OVERWORLD) && !defined(NL_MINING)
    float highLight = daylightAdaptation * smoothstep(0.42, 2.65, brightest);
    float neutral = min(scene.r, min(scene.g, scene.b));
    float pastel = smoothstep(0.18, 0.78, neutral / max(0.001, brightest));
    scene = mix(scene, vec3(brightest), 0.27 * pastel * highLight);
#endif
    scene = displayColor(scene * (mapped / max(brightest, 0.000001)));
    float dither = fract(52.371 * fract(dot(gl_FragCoord.xy, vec2(0.0637, 0.0171)))) - 0.5;
    gl_FragData[0] = vec4(clamp(scene + dither / 255.0, 0.0, 1.0), 1.0);
}
