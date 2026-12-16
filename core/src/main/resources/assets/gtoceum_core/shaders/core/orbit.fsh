#version 330
// SPDX-License-Identifier: MIT
#moj_import <minecraft:globals.glsl>

in vec4 vertexColor;
out vec4 fragColor;

const float TAU = 6.28318530718;

vec3 randomCell(vec2 cell) {
    vec3 p = fract(cell.xyx * vec3(.1031, .1030, .0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float stars(vec2 p, float angle, float density, float pixel) {
    vec2 grid = mat2(cos(angle), sin(angle), -sin(angle), cos(angle)) * p * density;
    vec3 seed = randomCell(floor(grid));
    vec2 delta = fract(grid) - (.08 + .84 * seed.xy);
    float size = max(pixel, .001 + .003 * seed.z * seed.z);
    float light = 1.0 - smoothstep(0.0, size, length(delta) / density);
    return light * seed.z * (.76 + .24 * sin(96.0 * angle + TAU * seed.x));
}

vec3 orbit(vec2 p, float radius, float angle, float pixel, vec3 color) {
    float line = 1.0 - smoothstep(0.0, 1.25 * pixel, abs(length(p) - radius));
    // Fold the rotating track into quadrants to space four satellites evenly.
    vec2 q = mat2(cos(angle), -sin(angle), sin(angle), cos(angle)) * p;
    if (abs(q.y) > abs(q.x)) q = vec2(q.y, -q.x);
    float d = length(vec2(abs(q.x) - radius, q.y));
    float trail = exp(-6.0 * d) * step(q.x * q.y, 0.0);
    return line * (vec3(.16, .23, .31) + color * trail)
         + color * (.65 * exp(-65.0 * d) + 1.0 - smoothstep(.006, .009, d));
}

void main() {
    float millis = dot(round(vertexColor.rgb * 255.0), vec3(65536.0, 256.0, 1.0));
    float phase = TAU * millis / 720000.0;
    vec2 uv = vec2(gl_FragCoord.x / ScreenSize.x, 1.0 - gl_FragCoord.y / ScreenSize.y);
    float radius = min(ScreenSize.x * .36, ScreenSize.y * .59);
    vec2 p = (uv - vec2(.89, .81)) * ScreenSize / radius;
    float r = length(p);
    vec3 sky = mix(vec3(.023, .051, .118), vec3(.082, .208, .325), uv.y);
    sky += vec3(.78, .90, 1.0) * (.60 * stars(p, phase, 10.0, 1.0 / radius)
                                      + stars(p, 2.0 * phase, 4.5, 1.0 / radius));
    sky += orbit(p, 1.18, 3.45 + 8.0 * phase, 1.0 / radius, vec3(1.0, .65, .32));
    sky += orbit(vec2(p.x, -p.y), 1.46, -4.05 + 5.0 * phase, 1.0 / radius, vec3(.43, .82, 1.0));

    // The sun drifts along the limb, with a cool atmospheric rim on the night side.
    float sunrise = 4.07 + .15 * sin(12.0 * phase);
    vec2 sun = vec2(cos(sunrise), sin(sunrise));
    float d = length(p - sun);
    vec3 planet = vec3(.008, .024, .07) + vec3(.064, .14, .22) * pow(min(r, 1.0), 4.0);
    vec3 scene = mix(planet, sky, smoothstep(.999, 1.003, r));
    scene += vec3(.30, .63, .91) * (exp(-90.0 * abs(r - 1.0)) + .24 * exp(-18.0 * abs(r - 1.0)));
    scene += vec3(1.0, .49, .18) * (1.45 * exp(-12.0 * d) + .27 * exp(-3.5 * d));
    scene += vec3(1.0, .87, .63) * exp(-43.0 * d);
    fragColor = vec4(scene, 1.0);
}
