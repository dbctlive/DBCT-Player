//!DESC DBCT-AI-CAS-Clarity-Balanced
//!HOOK OUTPUT
//!BIND HOOKED

// True AMD FidelityFX CAS-style Sharpening + Halo-Free Micro-HDR Pop

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec4 hook() {
    vec4 col = HOOKED_tex(HOOKED_pos);
    vec3 e = col.rgb;
    vec3 b = HOOKED_texOff(vec2( 0.0, -1.0)).rgb;
    vec3 d = HOOKED_texOff(vec2(-1.0,  0.0)).rgb;
    vec3 f = HOOKED_texOff(vec2( 1.0,  0.0)).rgb;
    vec3 h = HOOKED_texOff(vec2( 0.0,  1.0)).rgb;
    vec3 a = HOOKED_texOff(vec2(-1.0, -1.0)).rgb;
    vec3 c = HOOKED_texOff(vec2( 1.0, -1.0)).rgb;
    vec3 g = HOOKED_texOff(vec2(-1.0,  1.0)).rgb;
    vec3 i = HOOKED_texOff(vec2( 1.0,  1.0)).rgb;

    vec3 mnRGB = min(min(min(d, e), min(f, b)), h);
    vec3 mnRGB2 = min(mnRGB, min(min(a, c), min(g, i)));
    mnRGB = (mnRGB + mnRGB2) * 0.5;

    vec3 mxRGB = max(max(max(d, e), max(f, b)), h);
    vec3 mxRGB2 = max(mxRGB, max(max(a, c), max(g, i)));
    mxRGB = (mxRGB + mxRGB2) * 0.5;

    // True CAS: sqrt reduces gain near pure black/white to prevent edge speckles
    vec3 rcpMRGB = 1.0 / max(mxRGB, vec3(1e-4));
    vec3 ampRGB = sqrt(clamp(min(mnRGB, 2.0 - mxRGB) * rcpMRGB, 0.0, 1.0));

    float peak = -1.0 / mix(8.0, 5.0, 0.85);
    vec3 wRGB = ampRGB * peak;
    vec3 rcpWeight = 1.0 / (1.0 + 4.0 * wRGB);
    vec3 sharp = clamp(((b + d + f + h) * wRGB + e) * rcpWeight, mnRGB2, mxRGB2);

    // Gentle local clarity (clamped to neighborhood min/max -> zero speckles)
    vec3 blur = (a + b + c + d + e + f + g + h + i) / 9.0;
    vec3 outCol = clamp(sharp + (sharp - blur) * 0.22, mnRGB2, mxRGB2);
    float l = luma(outCol);
    outCol = clamp(mix(vec3(l), outCol, 1.07), 0.0, 1.0);

    return vec4(outCol, col.a);
}
