/* DRAWBUFFERS:0 */
#include "/lib/settings.glsl"
#include "/lib/atmosphere.glsl"

uniform int renderStage;
uniform float viewWidth;
uniform float viewHeight;
uniform mat4 gbufferProjectionInverse;
in vec4 vertexTint;

void main() {
    vec4 result = vec4(linearColor(vertexTint.rgb), vertexTint.a);
#if defined(NL_OVERWORLD) || MODDED_SKY == 1
    if (renderStage == MC_RENDER_STAGE_SKY && isEyeInWater < 2) {
        vec2 clipXY = 2.0 * gl_FragCoord.xy / vec2(viewWidth, viewHeight) - 1.0;
        vec4 viewRay = gbufferProjectionInverse * vec4(clipXY, 1.0, 1.0);
        vec3 air = airColor(worldDirection(viewRay.xyz), worldDirection(sunPosition));
        result.rgb = mix(air, result.rgb, nlSubmersion);
    }
#endif
    gl_FragData[0] = result;
}
