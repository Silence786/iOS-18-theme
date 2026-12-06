package com.glassos.glass

/**
 * Full AGSL (Android 13+ RuntimeShader) and GLSL ES 3.0 (API 26+ OpenGL ES fallback & Live Wallpaper)
 * shader sources for Liquid Glass refraction, chromatic split, specular sheen, noise grain,
 * edge glow, and iOS 18 flowing mesh gradient wallpapers.
 */
object GlassShaders {

    // ==================== AGSL SHADERS (API 33+) ====================

    const val GLASS_REFRACTION_AGSL = """
        uniform shader content;
        uniform float2 uSize;
        uniform float uCornerRadius;
        uniform float uRefractionStrength;
        uniform float uChromaticAberration;
        uniform float2 uTilt;

        float sdRoundedRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uSize * 0.5;
            float2 centered = fragCoord - halfSize;
            float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
            float dist = sdRoundedRect(centered, halfSize, r);

            // Edge band where liquid refraction bends light
            float edgeBand = smoothstep(-28.0, 0.0, dist);
            float2 normal = normalize(centered + float2(0.0001));
            float offsetMag = edgeBand * uRefractionStrength * 14.0;
            float2 refractedUv = fragCoord - normal * offsetMag + uTilt * (edgeBand * 6.0);

            float ca = uChromaticAberration * edgeBand * 220.0;
            half4 colR = content.eval(clamp(refractedUv + normal * ca, float2(0.0), uSize - 1.0));
            half4 colG = content.eval(clamp(refractedUv, float2(0.0), uSize - 1.0));
            half4 colB = content.eval(clamp(refractedUv - normal * ca, float2(0.0), uSize - 1.0));

            return half4(colR.r, colG.g, colB.b, colG.a);
        }
    """

    const val SPECULAR_SHEEN_AGSL = """
        uniform float2 uSize;
        uniform float2 uTilt;
        uniform float uTime;
        uniform float uIntensity;

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uSize, float2(1.0));
            float2 lightPos = float2(0.3 + uTilt.x * 0.35 + sin(uTime * 0.6) * 0.05,
                                     0.2 + uTilt.y * 0.35 + cos(uTime * 0.5) * 0.05);
            float d = distance(uv, lightPos);
            float sheen = exp(-d * d * 5.2) * uIntensity * 0.28;
            float diag = smoothstep(0.0, 0.45, 1.0 - abs((uv.x + uv.y) - (0.85 + uTilt.x * 0.25)));
            float total = clamp(sheen + diag * uIntensity * 0.10, 0.0, 0.45);
            return half4(total, total, total, total);
        }
    """

    const val NOISE_GRAIN_AGSL = """
        uniform float uAmount;
        uniform float uSeed;

        float hash12(float2 p) {
            float3 p3 = fract(float3(p.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        half4 main(float2 fragCoord) {
            float n = (hash12(fragCoord + uSeed) - 0.5) * uAmount;
            return half4(n, n, n, abs(n));
        }
    """

    const val CHROMATIC_SPLIT_AGSL = """
        uniform shader content;
        uniform float2 uSize;
        uniform float uSplit;

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uSize, float2(1.0));
            float2 dir = (uv - 0.5) * uSplit * 40.0;
            half r = content.eval(clamp(fragCoord + dir, float2(0.0), uSize - 1.0)).r;
            half4 base = content.eval(fragCoord);
            half b = content.eval(clamp(fragCoord - dir, float2(0.0), uSize - 1.0)).b;
            return half4(r, base.g, b, base.a);
        }
    """

    const val EDGE_GLOW_AGSL = """
        uniform float2 uSize;
        uniform float uCornerRadius;
        uniform float4 uGlowColor;
        uniform float uThickness;

        float sdRoundedRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = uSize * 0.5;
            float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
            float dist = sdRoundedRect(fragCoord - halfSize, halfSize, r);
            float rim = smoothstep(-uThickness * 2.5, 0.0, dist) * (1.0 - smoothstep(0.0, 1.5, dist));
            float2 uv = fragCoord / max(uSize, float2(1.0));
            float dirWeight = clamp(1.15 - (uv.x * 0.55 + uv.y * 0.55), 0.15, 1.0);
            return half4(uGlowColor.rgb, uGlowColor.a * rim * dirWeight);
        }
    """

    const val MESH_GRADIENT_WALLPAPER_AGSL = """
        uniform float2 uSize;
        uniform float uTime;
        uniform float4 uColorA;
        uniform float4 uColorB;
        uniform float4 uColorC;
        uniform float4 uColorD;

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uSize, float2(1.0));
            float2 p1 = float2(0.25 + 0.18 * sin(uTime * 0.41), 0.28 + 0.16 * cos(uTime * 0.37));
            float2 p2 = float2(0.75 + 0.15 * cos(uTime * 0.33), 0.32 + 0.18 * sin(uTime * 0.47));
            float2 p3 = float2(0.32 + 0.20 * cos(uTime * 0.52), 0.76 + 0.14 * sin(uTime * 0.29));
            float2 p4 = float2(0.78 + 0.16 * sin(uTime * 0.27), 0.78 + 0.15 * cos(uTime * 0.44));

            float w1 = exp(-distance(uv, p1) * 3.1);
            float w2 = exp(-distance(uv, p2) * 3.1);
            float w3 = exp(-distance(uv, p3) * 3.1);
            float w4 = exp(-distance(uv, p4) * 3.1);
            float sum = w1 + w2 + w3 + w4 + 0.001;

            float4 col = (uColorA * w1 + uColorB * w2 + uColorC * w3 + uColorD * w4) / sum;
            return half4(col);
        }
    """

    // ==================== GLSL ES 3.0 SHADERS (API 26+ OpenGL ES) ====================

    const val VERTEX_SHADER_ES3 = """#version 300 es
        layout(location = 0) in vec2 aPosition;
        layout(location = 1) in vec2 aTexCoord;
        out vec2 vTexCoord;
        void main() {
            vTexCoord = aTexCoord;
            gl_Position = vec4(aPosition, 0.0, 1.0);
        }
    """

    const val MESH_GRADIENT_FRAG_ES3 = """#version 300 es
        precision highp float;
        in vec2 vTexCoord;
        uniform float uTime;
        uniform vec2 uOffset;
        uniform vec2 uTilt;
        uniform vec3 uColorA;
        uniform vec3 uColorB;
        uniform vec3 uColorC;
        uniform vec3 uColorD;
        out vec4 fragColor;

        void main() {
            vec2 uv = vTexCoord + uOffset * 0.06 + uTilt * 0.03;
            vec2 p1 = vec2(0.25 + 0.18 * sin(uTime * 0.41), 0.28 + 0.16 * cos(uTime * 0.37));
            vec2 p2 = vec2(0.75 + 0.15 * cos(uTime * 0.33), 0.32 + 0.18 * sin(uTime * 0.47));
            vec2 p3 = vec2(0.32 + 0.20 * cos(uTime * 0.52), 0.76 + 0.14 * sin(uTime * 0.29));
            vec2 p4 = vec2(0.78 + 0.16 * sin(uTime * 0.27), 0.78 + 0.15 * cos(uTime * 0.44));

            float w1 = exp(-distance(uv, p1) * 3.1);
            float w2 = exp(-distance(uv, p2) * 3.1);
            float w3 = exp(-distance(uv, p3) * 3.1);
            float w4 = exp(-distance(uv, p4) * 3.1);
            float sum = w1 + w2 + w3 + w4 + 0.001;

            vec3 col = (uColorA * w1 + uColorB * w2 + uColorC * w3 + uColorD * w4) / sum;
            fragColor = vec4(col, 1.0);
        }
    """

    const val AURORA_FRAG_ES3 = """#version 300 es
        precision highp float;
        in vec2 vTexCoord;
        uniform float uTime;
        uniform vec2 uOffset;
        uniform vec3 uColorA;
        uniform vec3 uColorB;
        uniform vec3 uColorC;
        out vec4 fragColor;

        void main() {
            vec2 uv = vTexCoord + uOffset * 0.05;
            float wave1 = sin(uv.x * 5.0 + uTime * 0.7) * 0.14 + 0.55;
            float wave2 = cos(uv.x * 3.6 - uTime * 0.5) * 0.18 + 0.42;
            float band1 = exp(-abs(uv.y - wave1) * 9.0);
            float band2 = exp(-abs(uv.y - wave2) * 7.5);
            vec3 sky = mix(vec3(0.03, 0.05, 0.14), vec3(0.06, 0.09, 0.22), uv.y);
            vec3 col = sky + uColorA * band1 * 0.85 + uColorB * band2 * 0.7 + uColorC * (band1 * band2) * 0.6;
            fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        }
    """

    const val GLASS_BUBBLES_FRAG_ES3 = """#version 300 es
        precision highp float;
        in vec2 vTexCoord;
        uniform float uTime;
        uniform vec2 uOffset;
        uniform vec3 uColorA;
        uniform vec3 uColorB;
        out vec4 fragColor;

        void main() {
            vec2 uv = vTexCoord + uOffset * 0.04;
            vec3 bg = mix(uColorA * 0.35, uColorB * 0.45, uv.y);
            for (int i = 0; i < 6; i++) {
                float fi = float(i);
                vec2 center = vec2(
                    fract(0.17 * fi + 0.15 + sin(uTime * 0.25 + fi) * 0.08),
                    fract(0.23 * fi + uTime * (0.04 + 0.01 * fi))
                );
                float r = 0.09 + 0.025 * mod(fi, 3.0);
                float d = distance(uv, center);
                float rim = smoothstep(r, r - 0.015, d) - smoothstep(r - 0.015, r - 0.04, d);
                float fill = smoothstep(r, 0.0, d) * 0.14;
                bg += vec3(0.75, 0.88, 1.0) * (rim * 0.55 + fill);
            }
            fragColor = vec4(clamp(bg, 0.0, 1.0), 1.0);
        }
    """

    const val KAWASE_BLUR_FRAG_ES3 = """#version 300 es
        precision mediump float;
        in vec2 vTexCoord;
        uniform sampler2D uTexture;
        uniform vec2 uTexelSize;
        uniform float uOffset;
        out vec4 fragColor;

        void main() {
            vec2 d = uTexelSize * uOffset;
            vec4 sum = texture(uTexture, vTexCoord + vec2(-d.x, -d.y));
            sum += texture(uTexture, vTexCoord + vec2(d.x, -d.y));
            sum += texture(uTexture, vTexCoord + vec2(-d.x, d.y));
            sum += texture(uTexture, vTexCoord + vec2(d.x, d.y));
            fragColor = sum * 0.25;
        }
    """
}
