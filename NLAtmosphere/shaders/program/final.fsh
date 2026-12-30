#include "/lib/settings.glsl"

uniform sampler2D colortex0;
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

void main() {
    vec3 scene = max(texture(colortex0, screenUV).rgb, vec3(0.0)) * EXPOSURE;
    float luminance = dot(scene, vec3(0.2126, 0.7152, 0.0722));
    float dimArea = 1.0 - smoothstep(32.0, 228.0, float(max(eyeBrightnessSmooth.x, eyeBrightnessSmooth.y)));
    float lift = 0.10 + 0.14 * dimArea + 0.17 * clamp(nlBrightness, 0.0, 1.0);
#if defined(NL_OVERWORLD)
    float sunHeight = normalize(mat3(gbufferModelViewInverse) * sunPosition).y;
    float night = 1.0 - smoothstep(-0.17, 0.13, sunHeight);
    lift += (NIGHT_BRIGHTNESS - 1.0) * night;
#endif
    scene = max(mix(vec3(luminance), scene, SATURATION), vec3(0.0));
    float midtone = max(luminance, 0.000001);
    float gain = pow(midtone / 0.18, CONTRAST - 1.0);
    gain *= 1.0 + lift / (1.0 + 28.0 * midtone);
    scene *= pow(midtone * gain, 1.0 / GAMMA) / midtone;
    float brightest = max(scene.r, max(scene.g, scene.b));
    float shoulder = max(0.0, brightest - 0.62);
    float mapped = min(brightest, 0.62) + 0.38 * shoulder / (0.38 + shoulder);
    scene = displayColor(scene * (mapped / max(brightest, 0.000001)));
    float dither = fract(52.371 * fract(dot(gl_FragCoord.xy, vec2(0.0637, 0.0171)))) - 0.5;
    gl_FragData[0] = vec4(clamp(scene + dither / 255.0, 0.0, 1.0), 1.0);
}
