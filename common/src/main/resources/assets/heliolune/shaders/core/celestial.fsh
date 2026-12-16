#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 0) out vec4 fragColor;

const float PI = 3.141592653589793;
const float TWO_PI = 6.283185307179586;
const float SUN_EXTENT = 3.2;

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float noise1(float x) {
    float i = floor(x);
    float f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(hash11(i), hash11(i + 1.0), f);
}

void main() {
    // The four columns of TextureMat carry Heliolune's per-body parameters:
    // col0 = (type, phaseFraction, illumination, rainBrightness)
    // col1 = (solarMoonX, solarMoonY, moonRadiusRatio, moonEventTint)
    // col2 = (lunarShadowX, lunarShadowY, umbraRadius, penumbraRadius)
    // col3 = (lunarActive, librationLongitudeRad, librationLatitudeRad, coverage)
    vec4 p0 = TextureMat[0];
    vec4 p1 = TextureMat[1];
    vec4 p2 = TextureMat[2];
    vec4 p3 = TextureMat[3];

    vec2 p = texCoord0 * 2.0 - 1.0;
    vec2 q = vec2(p.x, -p.y);
    float type = p0.x;

    if (type < 4.5) {
        // ---- Sun pass: the quad spans [-SUN_EXTENT, SUN_EXTENT] solar radii ----
        vec2 u = q * SUN_EXTENT;
        float r = length(u);
        float aa = max(fwidth(r), 1e-4);
        float disc = smoothstep(1.0 + aa, 1.0 - aa, r);

        // Sun disc texture (sun.png), cropped at 98% of the image half-width.
        vec3 sunTex = texture(Sampler0, vec2(0.5 + u.x * 0.49, 0.5 - u.y * 0.49)).rgb;
        sunTex = pow(max(sunTex, vec3(0.0)), vec3(1.25)) * 1.35;
        vec3 color = sunTex * disc;

        float coverage = clamp(p3.w, 0.0, 1.0);
        float totalMask = smoothstep(0.985, 0.999, coverage) * smoothstep(0.995, 1.005, p1.z);
        if (totalMask > 0.001) {
            // The real lunar disc is drawn by the Moon pass in front of the
            // Sun. Here we only draw the corona, chromosphere and prominences
            // around that lunar limb.
            vec2 moonCenter = vec2(p1.x, p1.y);
            float moonRatio = max(p1.z, 0.01);
            vec2 moonDelta = u - moonCenter;
            float mr = length(moonDelta);
            float da = max(mr - moonRatio, 0.0);
            float ang = atan(moonDelta.y, moonDelta.x);

            // Broad helmet streamers, strongest near the equatorial limbs.
            // Real corona: two or three big, soft equatorial helmets plus a
            // smooth white inner halo; fine rays are only subtle striations.
            float sideRight = pow(max(0.0, cos(ang - 0.10)), 2.2);
            float sideLeft = pow(max(0.0, cos(ang - PI + 0.22)), 2.6);
            float helmet = sideRight * (0.75 + 0.25 * exp(-da * 2.0))
                    + sideLeft * (0.65 + 0.25 * exp(-da * 2.4));

            // Fine rays with a radial warp so they look like real streamer
            // striations, not a regular sine grid.
            float warp = 0.7 * sin(ang * 3.0 + 0.6) + 0.35 * sin(ang * 5.0 - 1.2);
            float rayA = pow(max(0.0, sin(ang * 9.0 + warp + 0.2)), 3.0);
            float rayB = pow(max(0.0, sin(ang * 17.0 - warp * 1.7 + 1.1)), 5.0);
            float rayC = pow(max(0.0, sin(ang * 29.0 + 0.5 * sin(ang * 4.0))), 7.0);
            float rays = rayA * 0.45 + rayB * 0.25 + rayC * 0.12;

            // Short, fine radial plumes in the polar regions.
            float polar = pow(abs(sin(ang)), 8.0);
            float plumeNoise = 0.5 + 0.5 * sin(ang * 67.0 + 3.5 * noise1(ang * 9.0 + 3.0));
            float plumes = polar * pow(plumeNoise, 2.0) * 0.30;

            // Coronal holes: darker low-frequency sectors between streamers.
            float holes = 0.84 + 0.16 * cos(ang * 2.0 + 1.1)
                    * (0.5 + 0.5 * cos(ang * 3.0 - 0.4));

            float inner = exp(-da * 8.5);
            float halo = 0.55 * exp(-da * 3.2) + 0.28 * exp(-da * 1.5) + 0.11 * exp(-da * 0.8);
            float brightness = inner * (0.95 + 0.10 * sin(ang * 4.0 + 0.8))
                    + halo
                    + helmet * (0.30 * exp(-da * 2.6) + 0.48 * exp(-da * 1.25))
                    + rays * (0.28 * exp(-da * 2.6) + 0.05 * exp(-da * 1.2))
                    + plumes * (0.28 * exp(-da * 5.0) + 0.10 * exp(-da * 1.8));
            brightness *= holes;

            float edgeFade = 1.0 - smoothstep(SUN_EXTENT * 0.62, SUN_EXTENT * 0.96, mr);
            vec3 innerColor = vec3(1.0, 0.96, 0.90);
            vec3 outerColor = vec3(0.90, 0.94, 1.0);
            vec3 coronaColor = mix(innerColor, outerColor, clamp(da * 0.55, 0.0, 1.0));
            color += coronaColor * (brightness * totalMask * edgeFade * 0.85);

            // Thin red-pink chromosphere ring plus a few small prominence arches.
            float chromoRing = exp(-pow((mr - moonRatio - 0.004) * 28.0, 2.0));
            float promShape = 0.5 + 0.5 * sin(ang * 7.0 + 0.8) * sin(ang * 13.0 - 1.0);
            float promMask = smoothstep(0.78, 0.97, promShape);
            float promGlow = exp(-pow((mr - moonRatio - 0.020) * 12.0, 2.0)) * promMask;
            vec3 chromoColor = vec3(0.95, 0.17, 0.20);
            color += chromoColor * ((chromoRing * 0.50 + promGlow * 0.55)
                    * totalMask * edgeFade);
        }

        // Premultiplied output: the opaque Sun disc replaces the sky; corona
        // and chromosphere are additive (alpha 0) outside the Sun's disc.
        fragColor = vec4(color, disc);
        return;
    }

    // ---- Moon pass: q is in lunar radii; the quad is the lunar disc ----
    float r = length(q);
    float aa = max(fwidth(r), 1e-4);
    float disc = smoothstep(1.0 + aa, 1.0 - aa, r);
    if (disc <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 n = vec3(q.x, q.y, sqrt(max(0.0, 1.0 - dot(q, q))));

    // Optical libration: rotate the sample normal slightly around Y and X.
    float lon = p3.y;
    float lat = p3.z;
    float cl = cos(lon), sl = sin(lon), cb = cos(lat), sb = sin(lat);
    vec3 n1 = vec3(cl * n.x + sl * n.z, n.y, -sl * n.x + cl * n.z);
    vec3 n2 = vec3(n1.x, cb * n1.y - sb * n1.z, sb * n1.y + cb * n1.z);

    // Equirectangular albedo lookup (moon.png): v=0 north pole, u=0.5 faces Earth.
    vec2 uv = vec2(atan(n2.x, n2.z) / TWO_PI + 0.5,
            0.5 - asin(clamp(n2.y, -1.0, 1.0)) / PI);
    vec3 albedo = texture(Sampler0, uv).rgb;

    if (type > 6.5) {
        // ---- Solar-eclipse Moon: the real lunar albedo, backlit and dark.
        // A faint earthshine keeps the maria and highlands recognisable as
        // the actual Moon instead of a flat black circle.
        vec3 eclipseColor = albedo * vec3(0.120, 0.125, 0.145)
                + albedo * albedo * vec3(0.012, 0.013, 0.017);
        eclipseColor *= mix(1.0, 0.80, smoothstep(0.68, 0.99, r));
        fragColor = vec4(eclipseColor * disc, disc);
        return;
    }

    if (type > 5.5) {
        // ---- Sun-Moon Harmony companion: full silver moon like the buff icon.
        vec3 silver = albedo * vec3(1.04, 1.07, 1.14) * 1.25;
        // Soft dark-blue limb ring mirrors the icon outline.
        float rim = smoothstep(0.84, 0.985, r);
        silver = mix(silver, vec3(0.065, 0.105, 0.205), rim * 0.62);
        float sheen = 0.92 + 0.08 * sqrt(max(0.0, 1.0 - r * r));
        fragColor = vec4(silver * sheen * disc, disc);
        return;
    }

    // ---- Normal Moon (type 5): phase-lit surface, event tints, lunar eclipse.
    // Continuous lunar phase: 0 new moon, 0.25 first quarter (right lit),
    // 0.5 full moon, 0.75 last quarter.
    float phase = p0.y;
    vec3 lightDir = vec3(sin(phase * TWO_PI), 0.0, -cos(phase * TWO_PI));
    float lit = smoothstep(-0.03, 0.05, dot(n, lightDir));
    vec3 moonTint = vec3(1.0, 0.98, 0.94) * 1.05;
    vec3 earthshine = albedo * vec3(0.045, 0.055, 0.085);
    vec3 color = mix(earthshine, albedo * moonTint, lit);

    // Named full-moon events tint/brighten the Moon (M09-M14).
    float moonEvent = p1.w;
    if (moonEvent > 0.5 && moonEvent < 1.5) {
        color *= 1.30; // supermoon
    } else if (moonEvent > 1.5 && moonEvent < 2.5) {
        color *= 0.78; // micromoon
    } else if (moonEvent > 2.5 && moonEvent < 3.5) {
        color *= vec3(0.88, 0.94, 1.08); // blue moon
    } else if (moonEvent > 3.5 && moonEvent < 4.5) {
        color *= vec3(1.16, 0.96, 0.76); // harvest moon
    } else if (moonEvent > 4.5) {
        color *= vec3(1.16, 0.84, 0.68); // hunter's moon
    }

    // Lunar eclipse: penumbral dimming and copper-red umbra.
    float lunarActive = p3.x;
    if (lunarActive > 0.5) {
        vec2 shadowCenter = vec2(p2.x, p2.y);
        float d = length(q - shadowCenter);
        float penumbra = smoothstep(p2.w, p2.w - 0.12, d);
        float umbra = smoothstep(p2.z, p2.z - 0.10, d);
        color *= (1.0 - 0.55 * penumbra);
        vec3 copper = albedo * vec3(0.95, 0.26, 0.10) * 0.85
                + albedo * vec3(0.06, 0.01, 0.005);
        color = mix(color, copper, umbra * (0.8 + 0.2 * lit));
    }

    // Rain dims the Moon slightly (kept visible, unlike an opaque cloud deck).
    color *= mix(0.45, 1.0, clamp(p0.w, 0.0, 1.0));

    // Premultiplied alpha: the lit part (and any eclipsed Moon) is opaque while
    // the unlit side is fully transparent, so a new Moon never blocks the Sun
    // or daytime sky and stars shine through the dark limb at night.
    float opaque = max(lit, lunarActive);
    vec3 premultiplied = color * disc * opaque;
    fragColor = vec4(premultiplied, disc * opaque);
}
