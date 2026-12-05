package com.doclite.app.ui.components.liquidglass

/**
 * Android Graphics Shading Language (AGSL) Shaders.
 * Direct implementation of the Kyant0/AndroidLiquidGlass shader mathematics:
 * - Rounded rectangle signed distance field (SDF) and surface normal gradients
 * - Directional liquid glass specular rim highlights (45° angle, falloff = 1.0)
 * - Dynamic touch highlight glow with smoothstep radial falloff
 * - Refraction lens distortion using circleMap
 */
object LiquidGlassShaders {

    private const val RoundedRectSDF = """
float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

    const val DefaultHighlightShader = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

$RoundedRectSDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    return color * intensity;
}
"""

    const val TouchHighlightShader = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}
"""

    const val RefractionShader = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$RoundedRectSDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    
    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}
"""

    /**
     * Camera Cutout Subtle Transparent Blur & Micro-Texture Shader:
     * Applies a very gentle, transparent optical blur and delicate organic texture
     * as content passes beneath the camera punch hole, with ZERO black/dark tint.
     */
    const val CutoutBlurNoiseShader = """
uniform shader content;
uniform float2 size;
uniform float cutoutHeight;
uniform float isDark;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 coord) {
    if (coord.y >= cutoutHeight) {
        return content.eval(coord);
    }
    
    // Smooth cubic falloff for gentle, natural transition
    float t = 1.0 - (coord.y / cutoutHeight);
    float falloff = t * t * (3.0 - 2.0 * t);
    
    // Very subtle, transparent optical blur (only a very little)
    float blurRadius = 3.0 * falloff;
    half4 sum = content.eval(coord) * 0.32;
    sum += content.eval(coord + float2(-blurRadius, -blurRadius * 0.6)) * 0.11;
    sum += content.eval(coord + float2(blurRadius, -blurRadius * 0.6)) * 0.11;
    sum += content.eval(coord + float2(-blurRadius * 0.7, blurRadius * 0.7)) * 0.11;
    sum += content.eval(coord + float2(blurRadius * 0.7, blurRadius * 0.7)) * 0.11;
    sum += content.eval(coord + float2(0.0, -blurRadius)) * 0.12;
    sum += content.eval(coord + float2(0.0, blurRadius)) * 0.12;
    
    // Very faint, delicate organic micro-texture (transparent)
    float noise = hash(coord) - 0.5;
    float noiseIntensity = 0.03 * falloff;
    sum.rgb += half3(noise * noiseIntensity);
    
    return sum;
}
"""
}

