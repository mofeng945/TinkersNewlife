/* DRAWBUFFERS:0 */
#include "/lib/atmosphere.glsl"

in vec4 vertexTint;

void main() {
    vec3 cloud = linearColor(vertexTint.rgb);
#if defined(NL_OVERWORLD)
    cloud *= mix(vec3(1.0), vec3(0.52, 0.61, 0.69), stormCover());
    cloud += vec3(0.19, 0.215, 0.26) * lightning();
#endif
    gl_FragData[0] = vec4(cloud, vertexTint.a);
}
