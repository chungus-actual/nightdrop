package io.github.chungus_actual.nightdrop

/**
 * The presets. Each one is a FEEDBACK pass in the MilkDrop tradition: it reads the previous frame
 * (uPrev), warps it a little (zoom, rotate, drift, all driven by the audio), lets it fade, and draws
 * something new on top. The trails, tunnels and smears are that loop, not anything drawn per se.
 * Coordinates are centred and aspect-correct: p.x in about -0.9..0.9, p.y in -0.5..0.5.
 */
object Shaders {

    val NAMES = listOf("Tunnel", "Horizon", "Flow", "Mirror", "Aurora", "Rain", "Ridge", "Warp", "Petals", "Ripple", "Shards",
        "Scope", "Plasma", "Vinyl", "Fireworks", "Contour", "Tesla", "Wormhole", "Harp", "Lava", "Spiro",
        "Planet", "Flame", "Moire", "Glitch", "Helix", "Mandala", "Radar", "Silk", "Prism", "Julia",
        "City", "Disco", "Weenies", "Bounce", "Eclipse", "Galaxy", "Singularity", "Storm", "Tide", "Jelly",
        "Koi", "Snow", "Critters", "Eyes", "Clockwork", "Pendulum", "Tape", "Life", "Coral", "Circuit")

    // A real vertex buffer (Renderer.tri), not the gl_VertexID trick: drawing with no attributes bound
    // gave the SHIELD's Tegra driver a triangle that covered only part of the screen, so everything above
    // one edge was never drawn (2026-10-25, the black half on the first run).
    const val VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    private const val COMMON = """#version 300 es
precision highp float;
uniform sampler2D uPrev;
uniform sampler2D uArt;
// 64x2: row 0 the waveform (0..1 = -1..1), row 1 the spectrum (0..1 = 0..2). A texture, not uniform
// arrays: the SHIELD's Tegra driver returned nothing for uWave[32..63] when indexed dynamically, which
// erased the upper half of the Tunnel's ring (2026-10-25, first run on the TV).
uniform sampler2D uAudio;
uniform vec2 uRes;
uniform float uTime, uBass, uMid, uTreb, uBeat, uHasArt, uEnergy;
uniform vec3 uC1, uC2, uC3;
in vec2 vUv;
out vec4 o;
const float TAU = 6.2831853;
float wave(float x) { return texture(uAudio, vec2(clamp(x, 0.0, 1.0) * (63.0 / 64.0) + 0.5 / 64.0, 0.25)).r * 2.0 - 1.0; }
float spec(float x) { return texture(uAudio, vec2(clamp(x, 0.0, 1.0) * (63.0 / 64.0) + 0.5 / 64.0, 0.75)).r * 2.0; }
mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int k = 0; k < 5; k++) { v += a * noise(p); p = p * 2.03 + 17.1; a *= 0.5; } return v; }
vec2 aspect() { return vec2(uRes.x / uRes.y, 1.0); }
vec2 centred() { return (vUv - 0.5) * aspect(); }
vec3 prevAt(vec2 p) { return texture(uPrev, p / aspect() + 0.5).rgb; }
vec3 art(vec2 uv) { return uHasArt > 0.5 ? texture(uArt, uv).rgb : mix(uC1, uC2, uv.y); }
float seg(vec2 p, vec2 a, vec2 b) { vec2 pa = p - a, ba = b - a; return length(pa - ba * clamp(dot(pa, ba) / max(dot(ba, ba), 1e-8), 0.0, 1.0)); }
// a fade that reaches black: in an 8-bit buffer a dim pixel times 0.98 rounds back to itself, so a
// slow multiply alone leaves every old trail stuck at a grey haze
vec3 decay(vec3 c, float k) { return max(c * k - 1.0 / 255.0, 0.0); }
// a slower fade that still reaches black: half a step of the buffer per frame on average, dithered
// (subtracting half a step from every pixel rounds them all down a whole one at once)
vec3 decaySlow(vec3 c, float k) {
    vec2 fc = gl_FragCoord.xy + 5.588238 * mod(floor(uTime * 60.0), 64.0);
    return max(c * k - fract(52.9829189 * fract(dot(fc, vec2(0.06711056, 0.00583715)))) / 255.0, 0.0);
}
"""

    /** Tunnel: the frame falls inward and turns; the waveform is a ring at the centre. */
    private const val TUNNEL = COMMON + """
void main() {
    vec2 p = centred();
    float z = 0.975 - 0.035 * uBass;
    vec2 q = rot(0.006 + 0.03 * uMid * sin(uTime * 0.3)) * p * z;
    q += 0.004 * vec2(sin(uTime * 0.7 + p.y * 6.0), cos(uTime * 0.6 + p.x * 6.0)) * (0.5 + uTreb);
    vec3 prev = prevAt(q) * (0.93 - 0.03 * uTreb);
    float r = length(p);
    float a = fract(atan(p.y, p.x) / TAU + 0.5);
    // the waveform mirrored top to bottom, so the ring closes where the angle wraps (a step on the left otherwise)
    float ring = 0.16 + 0.07 * wave(1.0 - abs(2.0 * a - 1.0)) + 0.06 * uBass + 0.05 * uBeat;
    float line = 1.0 - smoothstep(0.0, 0.010, abs(r - ring));
    vec3 col = mix(uC1, uC2, 0.5 + 0.5 * sin(a * TAU * 2.0 + uTime)) * line * (0.9 + 1.2 * uBeat);
    col += uC3 * (1.0 - smoothstep(0.0, 0.035, r)) * (0.3 + uBass);
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Horizon: a synthwave floor grid racing at the tempo, the album art as the sun, the spectrum as skyline. */
    private const val HORIZON = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = prevAt(p * 0.996 + vec2(0.0, 0.0015)) * 0.55;
    float hz = -0.08;
    vec3 col;
    if (p.y > hz) {
        col = mix(uC3 * 0.18, uC1 * 0.05, clamp((p.y - hz) * 2.2, 0.0, 1.0));
        vec2 sp = p - vec2(0.0, 0.13);
        float sr = 0.21 + 0.02 * uBass;
        float d = length(sp);
        col += uC2 * 0.45 * (1.0 - smoothstep(sr, sr + 0.18, d)) * (0.45 + uBeat);
        if (d < sr) {
            vec2 auv = sp / (2.0 * sr) + 0.5; auv.y = 1.0 - auv.y;
            float band = step(0.45, fract(sp.y * 22.0 - uTime * 0.6));
            float cut = sp.y < -0.03 ? mix(1.0, band, 1.0 - smoothstep(-0.17, -0.03, sp.y)) : 1.0;
            col = mix(col, art(auv) * 1.1, cut);
        }
        float bx = abs(floor(p.x * 40.0) / 40.0) / 0.9;
        float h = hz + 0.015 + 0.20 * spec(bx);
        if (p.y < h) col = mix(col, uC1 * 0.22 + uC3 * 0.06, 0.88);
    } else {
        float y = hz - p.y;
        float zz = 0.12 / max(y, 0.0008);
        // 12 columns and 3 rows per unit of depth: at 1x1 the near floor held one line each way
        vec2 g = vec2(p.x * zz * 12.0, zz * 3.0 + uTime * (2.0 + 3.3 * uBass));
        vec2 grid = abs(fract(g - 0.5) - 0.5) / (1.5 * fwidth(g));
        float line = 1.0 - min(min(grid.x, grid.y), 1.0);
        col = uC3 * 0.04 + uC1 * line * (0.55 + 0.9 * uBeat) * smoothstep(0.0, 0.35, y);
    }
    o = vec4(col + prev, 1.0);
}
"""

    /** Flow: a nebula that the frame is advected through, sparks on the beat. */
    private const val FLOW = COMMON + """
void main() {
    vec2 p = centred();
    float t = uTime * 0.05;
    vec2 f = vec2(fbm(p * 2.2 + t), fbm(p * 2.2 - t + 5.2)) - 0.5;
    vec3 prev = prevAt(p - f * (0.004 + 0.012 * uMid)) * (0.965 - 0.02 * uTreb);
    float n = fbm(p * 3.0 + f * 2.0 + uTime * 0.1);
    vec3 neb = mix(uC1, uC2, n) * pow(n, 3.0) * (0.05 + 0.25 * uBass);
    vec2 cell = floor(p * 40.0);
    float h = hash(cell + floor(uTime * 4.0));
    // a round glint in the middle of the cell (the whole cell lit read as confetti squares)
    float glint = 1.0 - smoothstep(0.08, 0.32, length(fract(p * 40.0) - 0.5));
    float spark = step(0.9965 - 0.012 * uBeat, h) * glint * (0.6 + 1.4 * uBeat);
    o = vec4(min(prev + neb + uC3 * spark, vec3(1.5)), 1.0);
}
"""

    /** Mirror: the album art, folded into a six-way kaleidoscope that breathes with the bass. */
    private const val MIRROR = COMMON + """
void main() {
    vec2 p = centred();
    float segs = 6.0;
    float a = atan(p.y, p.x) + uTime * 0.05;
    float r = length(p);
    a = mod(a, TAU / segs);
    a = abs(a - TAU / segs * 0.5);
    vec2 k = vec2(cos(a), sin(a)) * r;
    k = rot(uTime * 0.1) * k * (1.4 - 0.4 * uBass);
    vec3 c = art(fract(k + 0.5 + 0.02 * vec2(wave(r), wave(a / TAU))));
    vec3 prev = prevAt(p * 0.99) * 0.7;
    o = vec4(mix(prev, c * (0.65 + 0.6 * uBeat), 0.5), 1.0);
}
"""

    /** Aurora: curtains whose brightness is the spectrum, drifting upward. */
    private const val AURORA = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = prevAt(p + vec2(0.0, -0.0025)) * 0.945;
    float x = vUv.x;
    float s = spec(abs(x - 0.5) * 2.0);
    float curtain = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float y0 = -0.12 + 0.12 * fi + 0.08 * sin(x * 6.0 + uTime * (0.3 + 0.1 * fi) + fi);
        float band = exp(-pow((p.y - y0) * (9.0 - 2.0 * fi), 2.0));
        curtain += band * (0.35 + 1.6 * s) * (0.6 + 0.5 * fbm(vec2(x * 8.0, uTime * 0.2 + fi)));
    }
    vec3 col = mix(uC1, uC3, vUv.y) * curtain * 0.075 + uC2 * 0.02 * uBeat;
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    // ---- the second six ----

    /** Rain: neon rain down dark glass, two depths of lanes, each lane lit by its own band of the spectrum. */
    private const val RAIN = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = prevAt(p + vec2(0.0, 0.003 + 0.004 * uBass)) * (0.86 - 0.04 * uTreb);
    vec3 col = vec3(0.0);
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        float lanes = 34.0 + 22.0 * fk;
        float x = vUv.x * lanes;
        float lane = floor(x);
        float fx = abs(fract(x) - 0.5);
        float h = hash(vec2(lane, 3.0 + fk));
        float s = spec(abs(lane / lanes - 0.5) * 2.0);
        // a constant speed per lane: the music sets how long and bright a drop is, never where it is
        float head = 1.0 - fract(uTime * (0.10 + 0.22 * h) * (1.0 - 0.35 * fk) + h);
        float d = vUv.y - head;
        float len = 0.05 + 0.24 * s;
        float tail = d > 0.0 ? pow(max(0.0, 1.0 - d / len), 2.0) : 0.0;
        float glint = exp(-d * d * 6000.0);
        float w = 1.0 - smoothstep(0.03, 0.14 + 0.06 * fk, fx);
        vec3 c = mix(uC1, uC2, h) * (1.0 - 0.45 * fk);
        col += w * (c * tail * (0.2 + 1.3 * s) + mix(uC3, vec3(1.0), 0.4) * glint * (0.35 + 0.9 * uBeat));
    }
    col += uC1 * 0.05 * (1.0 - smoothstep(0.0, 0.25, vUv.y)) * (0.4 + uBass);
    o = vec4(min(prev + col * 0.55, vec3(1.5)), 1.0);
}
"""

    /** Ridge: each frame's spectrum is a new ridge in front; the older ones recede toward the horizon. */
    private const val RIDGE = COMMON + """
void main() {
    vec2 p = centred();
    vec2 vp = vec2(0.0, 0.30);
    vec3 prev = prevAt(vp + (p - vp) * 1.013) * 0.978;
    float x = p.x / 0.9;
    float env = 1.0 - smoothstep(0.2, 1.0, abs(x));
    float y0 = -0.36 + env * (0.11 * spec(abs(x)) * (0.6 + uBass) + 0.03 * wave(x * 0.5 + 0.5));
    float d = p.y - y0;
    float line = 1.0 - smoothstep(0.0, 0.0045, abs(d));
    // dim where the envelope ends: the flat ends of every old ridge otherwise stack into bands at the sides
    vec3 c = mix(uC1, uC2, 0.5 + 0.5 * x) * (0.75 + 1.1 * uBeat) * (0.12 + 0.88 * env);
    // the newest ridge hides whatever is behind it: below the line is black ground, not older lines
    vec3 col = d < 0.0 ? vec3(0.0) : prev;
    o = vec4(min(col + c * line, vec3(1.5)), 1.0);
}
"""

    /** Warp: stars born near the middle, flung outward by the zoom; the trails are the streaks. */
    private const val WARP = COMMON + """
void main() {
    vec2 p = centred();
    // under a star's width per frame, or the trail is a row of dots instead of a streak
    float z = 0.978 - 0.014 * uBass;
    mat2 turn = rot(0.002 + 0.006 * uMid);
    // the brighter of a full step and a half step back: fills the gap a fast star leaves between frames
    vec3 prev = max(prevAt(turn * p * z), prevAt(turn * p * (0.5 + 0.5 * z))) * (0.93 + 0.03 * uBass);
    float r = length(p);
    vec2 g = p * 70.0;
    float h = hash(floor(g) + vec2(floor(mod(uTime * 30.0, 997.0)), 0.0));
    float glint = 1.0 - smoothstep(0.08, 0.38, length(fract(g) - 0.5));
    float born = step(0.997 - 0.004 * uBeat - 0.002 * uTreb, h) * glint * (1.0 - smoothstep(0.1, 0.6, r));
    vec3 c = mix(uC3, vec3(1.0), 0.55) * born * (1.2 + 2.0 * uBeat);
    c += uC1 * 0.05 * (1.0 - smoothstep(0.0, 0.10, r)) * (0.3 + uBass);
    o = vec4(min(prev + c, vec3(1.5)), 1.0);
}
"""

    /** Petals: two polar roses, five petals and three, turning against each other; the trails fold inward. */
    private const val PETALS = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = prevAt(rot(-0.004 - 0.006 * uMid) * p * 1.006) * 0.945;
    float r = length(p), a = atan(p.y, p.x);
    float t = uTime * 0.15;
    float s = spec(1.0 - abs(2.0 * fract(a / TAU + 0.5) - 1.0));
    float r1 = (0.30 + 0.10 * uBass) * abs(cos(2.5 * a + t)) + 0.04 * s;
    float r2 = (0.19 + 0.06 * uMid) * abs(cos(1.5 * a - t * 1.3)) + 0.03 * s;
    float l1 = 1.0 - smoothstep(0.0, 0.006, abs(r - r1));
    float l2 = 1.0 - smoothstep(0.0, 0.005, abs(r - r2));
    vec3 col = (uC1 * l1 + uC2 * l2) * (0.7 + 1.2 * uBeat);
    col += uC3 * (1.0 - smoothstep(0.0, 0.02, r)) * (0.4 + uBass);
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Ripple: a still pond; every beat drops a ring at the centre and the water carries it out. */
    private const val RIPPLE = COMMON + """
void main() {
    vec2 p = centred();
    float r = length(p);
    vec2 n = vec2(noise(p * 6.0 + uTime * 0.2), noise(p * 6.0 - uTime * 0.2 + 9.0)) - 0.5;
    // a fixed step outward, not a zoom: a zoom moves a ring in proportion to its radius, so the
    // new ones near the middle barely moved before they faded
    vec3 prev = prevAt(p - p / max(r, 0.001) * 0.0042 + n * 0.0012) * 0.986;
    // the middle only ever holds the newest ring: anything drawn there continuously is carried out
    // forever and the pond fogs over (the first version's grey wash)
    if (r < 0.03) prev = vec3(0.0);
    // a ring on the beat frame, and a slow drop of its own so a quiet room still ripples
    float drop = max(step(0.85, uBeat), step(0.985, fract(uTime * 0.4)));
    float ring = (1.0 - smoothstep(0.0, 0.005, abs(r - 0.035))) * drop;
    vec3 col = mix(uC1, uC2, 0.5 + 0.5 * sin(uTime * 0.3)) * ring * 0.9;
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Shards: the album art broken into slow glass cells, each cell lit by its own band of the spectrum. */
    private const val SHARDS = COMMON + """
void main() {
    vec2 p = centred();
    vec2 g = p * 5.0;
    vec2 id0 = floor(g), f = fract(g);
    float best = 9.0, second = 9.0;
    vec2 bid = vec2(0.0);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 b = vec2(float(i), float(j));
            vec2 id = id0 + b;
            vec2 h = vec2(hash(id), hash(id + 17.3));
            vec2 pt = b + 0.5 + 0.38 * sin(uTime * 0.2 + TAU * h);
            float d = length(pt - f);
            if (d < best) { second = best; best = d; bid = id; }
            else if (d < second) { second = d; }
        }
    }
    float lit = spec(hash(bid + 3.1));
    vec2 auv = p + 0.5 + (vec2(hash(bid + 5.0), hash(bid + 8.0)) - 0.5) * 0.06 * (0.5 + uMid);
    auv = abs(mod(auv + 1.0, 2.0) - 1.0);       // mirrored repeat: the square art across a wide screen
    auv.y = 1.0 - auv.y;
    vec3 c = art(auv) * (0.3 + 0.9 * lit);
    float edge = 1.0 - smoothstep(0.0, 0.04, second - best);
    c += uC3 * edge * (0.2 + 0.8 * uBeat);
    vec3 prev = prevAt(p * 0.998) * 0.6;
    o = vec4(mix(prev, c, 0.6), 1.0);
}
"""

    // ---- twenty more (0.2.0) ----

    /** Scope: the waveform plotted against itself a few samples on, an XY trace on a phosphor screen. */
    private const val SCOPE = COMMON + """
vec2 trace(float x) {
    vec2 v = vec2(wave(x), wave(x + 0.12));
    return v / (0.35 + length(v));      // soft-limited, so a quiet track and a loud one both fill the screen
}
void main() {
    vec2 p = centred();
    vec3 prev = decay(prevAt(p * 0.994), 0.88);
    float s = 0.52;
    float d = 9.0;
    if (length(p) < s * 0.82 + 0.04) {
        mat2 m = rot(uTime * 0.06);
        vec2 a = m * trace(0.0) * s;
        for (int i = 1; i <= 40; i++) {
            vec2 b = m * trace(float(i) / 40.0 * 0.86) * s;
            d = min(d, seg(p, a, b));
            a = b;
        }
    }
    float core = 1.0 - smoothstep(0.0, 0.0032, d);
    float halo = exp(-d * 55.0) * 0.12;
    vec3 c = mix(uC1, vec3(1.0), 0.35 * core) * (core * (0.55 + 0.6 * uBeat) + halo * (0.4 + uBass));
    // the graticule, under the trace and never fed back (max, not plus)
    vec2 g = abs(fract(p * 10.0 + 0.5) - 0.5) / 10.0;
    float grid = (1.0 - smoothstep(0.0, 0.0012, min(g.x, g.y))) * step(max(abs(p.x), abs(p.y)), 0.45);
    o = vec4(max(min(prev + c, vec3(1.5)), uC1 * grid * 0.07), 1.0);
}
"""

    /** Plasma: the old demoscene plasma, sines on sines, its bands pushed about by the bass. */
    private const val PLASMA = COMMON + """
void main() {
    vec2 q = centred();
    vec2 p = q * 3.2;
    float t = uTime * 0.35;
    float v = sin(p.x * 1.4 + t) + sin(p.y * 1.9 - t * 1.3) + sin((p.x + p.y) * 1.2 + t * 0.6)
            + sin(length(p - vec2(1.4 * sin(t * 0.5), 0.8 * cos(t * 0.4))) * 2.6 - t * 1.7);
    v += 0.9 * uBass * sin(length(p) * 2.5 - uTime * 2.0);
    float k = 0.5 + 0.5 * sin(v * 1.7);
    float k2 = 0.5 + 0.5 * sin(v * 3.4 + uTime * 0.5);
    vec3 c = mix(uC1, uC2, k) * (0.10 + 0.55 * k * k * k) + uC3 * pow(k2, 8.0) * (0.3 + 0.8 * uBeat);
    o = vec4(mix(prevAt(q * 0.996), c, 0.4), 1.0);
}
"""

    /** Vinyl: the cover as the label of a record turning at 33, the spectrum a ring of bars around it. */
    private const val VINYL = COMMON + """
void main() {
    vec2 p = centred();
    float r = length(p);
    float R = 0.30, L = 0.115;
    // the bars stream outward; nothing is fed back from the record itself, or its sheen would too
    vec3 col = r * 0.988 > R + 0.012 ? decay(prevAt(p * 0.988), 0.90) : vec3(0.0);
    // angle from the top, folded left to right: the bass at the top, the treble at the bottom
    float th = abs(atan(p.x, p.y)) / 3.14159265;
    float bi = floor(th * 32.0);
    float s = spec((bi + 0.5) / 32.0);
    float gap = step(0.18, fract(th * 32.0)) * step(fract(th * 32.0), 0.82);
    float r0 = R + 0.015;
    float bar = gap * step(r0, r) * step(r, r0 + 0.015 + 0.15 * s);
    col = max(col, mix(uC1, uC2, (bi + 0.5) / 32.0) * bar * (0.55 + 0.6 * uBeat));
    if (r < R) {
        float a = atan(p.y, p.x);
        float groove = 0.5 + 0.5 * sin(r * 900.0);
        // the sheen stays put while the record turns under it, as it does under a lamp
        float sheen = pow(abs(cos(a - 0.8)), 24.0) * (0.35 + 0.65 * groove);
        col = vec3(0.025) + mix(uC3, vec3(1.0), 0.5) * sheen * 0.16 * (0.8 + 0.4 * uBass);
        col += vec3(0.25) * (1.0 - smoothstep(0.0, 0.002, abs(r - R + 0.002)));
        if (r < L) {
            vec2 q = rot(uTime * 3.49) * p / (2.0 * L) + 0.5;     // 33 and a third turns a minute
            col = art(vec2(q.x, 1.0 - q.y)) * (0.85 + 0.25 * uBeat);
            col *= 1.0 - (1.0 - smoothstep(0.0, 0.0035, abs(r - L + 0.002))) * 0.6;
            if (r < 0.007) col = vec3(0.0);
        }
    }
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Fireworks: a shell bursts every second or so; the sparks fall and twinkle, the trails are the feedback. */
    private const val FIREWORKS = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = decay(prevAt(p + vec2(0.0, 0.0012)), 0.93);
    vec3 col = vec3(0.0);
    const float SLOT = 0.8;
    mat2 turn = rot(TAU / 24.0);
    for (int k = 0; k < 3; k++) {
        float slot = floor(uTime / SLOT) - float(k);
        float age = uTime - slot * SLOT;          // 0 .. 2.4 seconds
        float id = mod(slot, 997.0);
        vec2 c = vec2((hash(vec2(id, 1.0)) - 0.5) * 1.1, 0.04 + 0.26 * hash(vec2(id, 7.0)));
        // nowhere near this shell: skip its sparks
        if (abs(p.x - c.x) > 0.36 || p.y > c.y + 0.34) continue;
        float spread = 1.0 - exp(-age * 3.0);
        float life = 1.0 - smoothstep(1.3, 2.4, age);
        vec3 tint = mix(uC1, uC2, hash(vec2(id, 3.0)));
        vec2 dir = rot(hash(vec2(id, 5.0)) * TAU) * vec2(1.0, 0.0);
        float b = 0.0;
        for (int j = 0; j < 24; j++) {
            float fj = float(j);
            float v = 0.20 + 0.07 * hash(vec2(fj, id));
            vec2 d = p - (c + dir * v * spread - vec2(0.0, 0.055 * age * age));
            float tw = age > 1.0 ? 0.55 + 0.45 * sin(age * 37.0 + fj * 2.3) : 1.0;
            b += exp(-dot(d, d) * 9000.0) * tw;
            dir = turn * dir;
        }
        float flash = exp(-dot(p - c, p - c) * 400.0) * max(0.0, 1.0 - age * 6.0);
        col += (tint * b * 1.4 + mix(tint, vec3(1.0), 0.6) * flash) * life;
    }
    col *= 0.85 + 0.5 * uBeat;
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Contour: a topographic map of drifting terrain; each altitude lit by its own band, the bass a hill in the middle. */
    private const val CONTOUR = COMMON + """
void main() {
    vec2 p = centred();
    float t = uTime * 0.04;
    float h = fbm(p * 1.1 + vec2(t, -t * 0.7)) + 0.5 * noise(p * 0.9 - vec2(t * 0.5, t));
    h += 0.22 * uBass * exp(-dot(p, p) * 9.0);
    float v = h * 11.0;
    float dl = abs(fract(v - 0.5) - 0.5) / max(fwidth(v), 1e-4);
    float major = 1.0 - step(0.5, mod(floor(v + 0.5), 5.0));      // every fifth line, as on a survey map
    float line = 1.0 - smoothstep(0.5 + 0.6 * major, 1.6 + 0.8 * major, dl);
    float s = spec(fract(h * 1.3));
    vec3 c = mix(uC1, uC2, smoothstep(0.3, 0.9, h)) * line * (0.25 + 0.9 * s + 0.6 * major) * (0.85 + 0.4 * uBeat);
    o = vec4(max(c + uC3 * 0.025 * h, prevAt(p) * 0.8), 1.0);
}
"""

    /** Tesla: a plasma globe; arcs crawl from the core to the glass, each lit by its own band, striking anew a few times a second. */
    private const val TESLA = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = decay(prevAt(p * 0.996), 0.72);
    float r = length(p);
    float a = r > 0.001 ? atan(p.y, p.x) : 0.0;
    const float R = 0.40;
    vec3 col = vec3(0.0);
    float strike = mod(floor(uTime * 2.5), 997.0);
    float tip = exp(-abs(r - R) * 50.0);
    if (r < R) {
        for (int k = 0; k < 7; k++) {
            float fk = float(k);
            float base = fk / 7.0 * TAU + uTime * (0.15 + 0.1 * fk / 7.0) + hash(vec2(fk, strike)) * 0.6;
            float bend = (noise(vec2(r * 7.0 + fk * 13.0, uTime * 1.3 + fk)) - 0.5) * 1.6
                       + (noise(vec2(r * 23.0 + fk * 7.0, uTime * 4.0)) - 0.5) * 0.35;
            float ang = base + bend * smoothstep(0.03, R, r);
            float da = abs(mod(a - ang + 3.14159265, TAU) - 3.14159265) * r;
            float s = spec((fk + 0.5) / 7.0 * 0.8);
            float w = 0.0018 + 0.0025 * s;
            float glow = (1.0 - smoothstep(0.0, w, da)) * 1.1 + exp(-da * 70.0) * 0.18 + exp(-da * 40.0) * tip * 0.5;
            col += mix(uC1, uC2, fk / 6.0) * glow * (0.35 + 1.2 * s);
        }
        col += uC1 * 0.03 * (1.0 - r / R);
    }
    col += uC3 * exp(-abs(r - R) * 90.0) * 0.35;
    col += mix(uC3, vec3(1.0), 0.5) * (1.0 - smoothstep(0.0, 0.045, r)) * (0.8 + uBass);
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Wormhole: a tunnel lined with the album art, flown through at a steady clip, its seams lit on the beat. */
    private const val WORMHOLE = COMMON + """
void main() {
    vec2 p = centred();
    // the far end wanders, so the tunnel bends
    vec2 q = p - 0.07 * vec2(sin(uTime * 0.31), cos(uTime * 0.23)) * (1.0 - smoothstep(0.0, 0.5, length(p)));
    float r = max(length(q), 0.001);
    float a = atan(q.y, q.x);
    float depth = 0.35 / r + uTime * 0.9;
    // four times round (an even number: the mirrored repeat below has period 2, so the angle's wrap has no seam)
    float u = a / TAU * 4.0 + 0.08 / r * sin(uTime * 0.2);
    vec2 m = abs(mod(vec2(u, depth * 1.5), 2.0) - 1.0);
    // no cover: the demoscene checkerboard in the cover colours (the tile count round is even, so it meets)
    vec3 c = (uHasArt > 0.5 ? art(vec2(m.x, 1.0 - m.y)) : mix(uC1, uC2, mod(floor(u * 2.0) + floor(depth * 1.5), 2.0)) * 0.7)
           * (0.55 + 0.45 * uBass);
    // the tiles' seams: rings down the tunnel, and fainter lines along it
    vec2 g = 0.5 - abs(fract(vec2(u * 2.0, depth * 1.5)) - 0.5);
    float seam = max(1.0 - smoothstep(0.0, 0.035, g.y), 0.4 * (1.0 - smoothstep(0.0, 0.03, g.x)));
    c += uC3 * seam * (0.12 + 0.9 * uBeat);
    c *= smoothstep(0.0, 0.35, r);
    o = vec4(mix(prevAt(p * 1.01), c, 0.65), 1.0);
}
"""

    /** Harp: two dozen strings, each plucked by its own band of the spectrum, ringing in a standing wave. */
    private const val HARP = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = prevAt(p) * 0.78;
    const float N = 24.0, W = 1.5, H = 0.42;
    float sp = W / N;
    float y = clamp((p.y + H) / (2.0 * H), 0.0, 1.0);
    float inY = step(abs(p.y), H);
    float k0 = floor((p.x + W * 0.5) / sp);
    vec3 col = vec3(0.0);
    for (int j = -1; j <= 1; j++) {
        float k = k0 + float(j);
        if (k < 0.0 || k > N - 1.0) continue;
        float u = (k + 0.5) / N;
        float s = spec(u);
        float mode = 1.0 + floor(hash(vec2(k, 4.0)) * 3.0);
        float x0 = -W * 0.5 + (k + 0.5) * sp;
        // far faster than the frame rate: with the feedback, what shows is the blur of a ringing string
        float disp = sp * 0.42 * min(s, 1.2) * sin(3.14159265 * y * mode) * sin(uTime * (150.0 + 60.0 * hash(vec2(k, 1.0))));
        float d = abs(p.x - x0 - disp);
        col += mix(uC1, uC2, u) * (1.0 - smoothstep(0.0, 0.0028, d)) * (0.35 + 0.9 * s) * inY;
        if (j == 0) {
            float peg = min(length(p - vec2(x0, H)), length(p - vec2(x0, -H)));
            col += uC3 * (1.0 - smoothstep(0.004, 0.007, peg));
        }
    }
    float rails = (1.0 - smoothstep(0.0, 0.002, abs(abs(p.y) - H - 0.012))) * step(abs(p.x), W * 0.5);
    o = vec4(min(prev + col * 0.45 + uC3 * rails * 0.06, vec3(1.5)), 1.0);
}
"""

    /** Lava: a lava lamp; six blobs rise and sink and run together, each swelling with its own band. */
    private const val LAVA = COMMON + """
void main() {
    vec2 p = centred();
    float f = 0.0;
    float t = uTime * 0.16;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        vec2 c = vec2(0.55 * sin(t * (0.7 + 0.13 * fi) + fi * 1.7), 0.32 * sin(t * (0.9 + 0.11 * fi) + fi * 2.9));
        float rad = 0.11 + 0.05 * spec(fi / 6.0 + 0.04);
        vec2 d = p - c;
        f += rad * rad / max(dot(d, d), 1e-5);
    }
    float body = smoothstep(0.95, 1.05, f);
    float glow = smoothstep(1.0, 4.0, f);                     // brightest in the thick of a blob, lit from inside
    vec3 col = mix(uC2 * 0.08, vec3(0.0), vUv.y);             // and the lamp's warmth at the bottom
    col += uC1 * 0.10 * smoothstep(0.5, 1.0, f) * (1.0 - body);
    col += mix(uC1 * 0.5, mix(uC1, vec3(1.0), 0.3), glow) * body * (0.75 + 0.35 * uBass);
    o = vec4(mix(prevAt(p + vec2(0.0, -0.001)), col, 0.5), 1.0);
}
"""

    /** Spiro: three spirograph pens drawing at once; every 16 seconds the gears change, and the slow fade lets each figure build. */
    private const val SPIRO = COMMON + """
vec2 pen(float th, float r, float d) {
    float k = (1.0 - r) / r;
    return vec2(cos(th), sin(th)) * (1.0 - r) + vec2(cos(k * th), -sin(k * th)) * d;
}
void main() {
    vec2 p = centred();
    vec3 prev = decaySlow(prevAt(p), 0.999);     // about eight seconds from full to black: a figure has time to close
    float slot = mod(floor(uTime / 16.0), 997.0);
    vec3 col = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        // a gear ratio with small numbers, so the figure closes within a few turns
        float r = (2.0 + floor(hash(vec2(slot, fi)) * 5.0)) / (7.0 + floor(hash(vec2(slot, fi + 9.0)) * 6.0));
        float d = r * (0.5 + 0.7 * hash(vec2(slot, fi + 4.0)));
        float sc = (0.44 - 0.1 * fi) / (1.0 - r + d);
        float w = 4.0 + fi;
        float th = uTime * w;
        mat2 m = rot(uTime * 0.02 * (1.0 + fi));
        // the stretch of curve the pen covered since the last frame (and a little more), in six pieces
        vec2 a = m * pen(th, r, d) * sc;
        float dist = 9.0;
        for (int j = 1; j <= 6; j++) {
            vec2 b = m * pen(th - w * 0.021 * float(j) / 6.0, r, d) * sc;
            dist = min(dist, seg(p, a, b));
            a = b;
        }
        vec3 tint = i == 0 ? uC1 : i == 1 ? uC2 : uC3;
        float lvl = i == 0 ? uBass : i == 1 ? uMid : uTreb;
        col += tint * (1.0 - smoothstep(0.0, 0.0028, dist)) * (0.55 + 0.6 * lvl + 0.4 * uBeat);
    }
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Planet: the cover wrapped round a turning globe, its rings lit band by band from the spectrum. */
    private const val PLANET = COMMON + """
void main() {
    vec2 p = centred();
    vec2 sg = floor(p * 90.0);
    float star = step(0.985, hash(sg)) * (0.3 + 0.7 * hash(sg + 3.0)) * (1.0 - smoothstep(0.1, 0.4, length(fract(p * 90.0) - 0.5)));
    vec3 col = vec3(0.45) * star;
    const float R = 0.22;
    mat2 tilt = rot(-0.32);
    vec2 rp = tilt * p;
    float rr = length(vec2(rp.x, rp.y / 0.26));
    float rt = (rr - R * 1.35) / (R * 1.05);                   // 0..1 across the rings
    vec4 ring = vec4(0.0);
    if (rt > 0.0 && rt < 1.0) {
        float band = floor(rt * 24.0);
        float s = spec(band / 24.0);
        float edge = smoothstep(0.0, 0.15, fract(rt * 24.0)) * smoothstep(0.0, 0.15, 1.0 - fract(rt * 24.0));
        float cassini = smoothstep(0.02, 0.05, abs(rt - 0.62));
        ring = vec4(mix(uC2, uC3, rt) * (0.12 + 0.95 * s) * (0.8 + 0.5 * uBeat), (0.35 + 0.5 * edge) * cassini);
    }
    if (rp.y > 0.0) col = mix(col, ring.rgb, ring.a);        // the far half, behind the planet
    float r = length(p);
    if (r < R) {
        vec3 n = vec3(p, sqrt(R * R - r * r)) / R;
        vec3 l = normalize(vec3(-0.6, 0.45, 0.65));
        float lit = max(dot(n, l), 0.0);
        n.xy = tilt * n.xy;
        float lon = atan(n.x, n.z) + uTime * 0.12;
        float lat = asin(clamp(n.y, -1.0, 1.0));
        // longitude over pi: period 2 round the globe, so the mirrored repeat meets itself at the back
        float u = abs(mod(lon / 3.14159265, 2.0) - 1.0);
        vec3 surf = art(vec2(u, 1.0 - (lat / 3.14159265 + 0.5)));
        if (uHasArt < 0.5) surf *= 0.75 + 0.25 * sin(lat * 18.0 + 2.0 * noise(vec2(lon * 2.0, lat * 6.0)));   // no cover: a gas giant's bands
        col = surf * (0.06 + 1.05 * lit) + uC1 * pow(1.0 - n.z, 3.0) * 0.5;
    }
    if (rp.y <= 0.0) col = mix(col, ring.rgb, ring.a);       // the near half, in front of it
    o = vec4(max(col, prevAt(p) * 0.82), 1.0);
}
"""

    /** Flame: the spectrum is the heat along the floor; the frame rises through turbulence and cools in the cover's colours. */
    private const val FLAME = COMMON + """
void main() {
    vec2 p = centred();
    float t = uTime;
    // the turbulence rises with the flames
    vec2 j = vec2(noise(vec2(p.x * 7.0, p.y * 4.0 - t * 2.2)), noise(vec2(p.x * 6.0 + 4.0, p.y * 5.0 - t * 1.9))) - 0.5;
    vec2 q = p - vec2(j.x * 0.008, 0.008 + 0.003 * uBass + j.y * 0.003);
    // the heat is kept in alpha, which the screen pass ignores, as 1 - heat: every other preset writes
    // alpha 1, so a switch to this one starts cold. Three taps across: the heat spreads sideways too.
    vec2 uq = q / aspect() + 0.5;
    vec2 px = vec2(3.0 / uRes.x, 0.0);
    float h = 1.0 - (2.0 * texture(uPrev, uq).a + texture(uPrev, uq + px).a + texture(uPrev, uq - px).a) * 0.25;
    // a cooling map that rises with the flames carves the sheet into tongues
    float n = noise(vec2(p.x * 14.0, p.y * 5.0 - t * 2.4));
    h = max(h * 0.992 - 0.003 - 0.032 * n * n, 0.0);
    // the floor: hot spots, new every frame, as hot as the band under them is loud
    float x = vUv.x;
    float spot = hash(vec2(floor(x * 160.0), mod(floor(t * 60.0), 997.0)));
    float fuel = (0.3 + 1.5 * spec(abs(x - 0.5) * 2.0)) * (0.3 + 0.9 * spot) * (0.95 + 0.25 * uBeat);   // embers even in a quiet room
    h = max(h, (1.0 - smoothstep(0.0, 0.015, p.y + 0.5)) * min(1.0, fuel));
    // heat to colour through the cover's colours: the first, then the second, then white at the core
    vec3 col = uC1 * smoothstep(0.02, 0.4, h) * 0.55 + uC2 * smoothstep(0.25, 0.75, h) * 0.75 + vec3(1.0) * smoothstep(0.6, 1.0, h) * 0.5;
    o = vec4(col, 1.0 - h);
}
"""

    /** Moire: two sets of fine rings from two drifting centres; where they cross, slow interference blooms. */
    private const val MOIRE = COMMON + """
void main() {
    vec2 p = centred();
    float t = uTime;
    vec2 c1 = vec2(0.32 * sin(t * 0.13), 0.18 * cos(t * 0.17));
    vec2 c2 = vec2(-0.30 * sin(t * 0.11 + 1.0), -0.16 * cos(t * 0.15 + 2.0));
    const float K = 170.0;
    float a = pow(0.5 + 0.5 * cos(length(p - c1) * K - t * 2.0), 6.0);
    float b = pow(0.5 + 0.5 * cos(length(p - c2) * K - t * 2.0), 6.0);
    // dim lines; what glows is where they cross, and that is the moire
    vec3 col = uC1 * a * (0.10 + 0.2 * uBass) + uC2 * b * (0.10 + 0.2 * uMid) + uC3 * a * b * (0.8 + 1.2 * uBeat);
    col *= 1.0 - smoothstep(0.35, 1.0, length(p));
    o = vec4(mix(prevAt(p), col, 0.6), 1.0);
}
"""

    /** Glitch: the cover cut into strips that slip on the beat, its colour channels pulled apart, the sides smeared like a broken stream. */
    private const val GLITCH = COMMON + """
vec3 card(vec2 uv) {
    if (uHasArt > 0.5) return texture(uArt, vec2(uv.x, 1.0 - uv.y)).rgb;
    // no cover: colour bars in the cover colours, a test card to break instead
    if (uv.y < 0.22) return vec3(floor(uv.x * 6.0) / 5.0) * 0.8;
    float b = floor(uv.x * 7.0);
    return b < 1.0 ? vec3(0.8) : b < 2.0 ? uC1 : b < 3.0 ? uC2 : b < 4.0 ? uC3 : b < 5.0 ? uC1 * 0.55 : b < 6.0 ? uC2 * 0.55 : uC3 * 0.55;
}
void main() {
    vec2 p = centred();
    float slot = mod(floor(uTime * 8.0), 997.0);
    float rows = 6.0 + floor(hash(vec2(slot, 2.0)) * 20.0);
    float row = floor(vUv.y * rows);
    // the beat, and now and then out of nowhere
    float amt = 0.6 * uBeat + 0.5 * step(0.93, hash(vec2(slot, 9.0)));
    float shift = (hash(vec2(row, slot + 1.0)) - 0.5) * 0.3 * amt * step(0.55, hash(vec2(row, slot)));
    vec2 uv = vec2(p.x + shift, p.y) / 0.86 + 0.5;
    float split = 0.004 + 0.02 * (uTreb + uBeat);
    vec3 c = vec3(card(uv + vec2(split, 0.0)).r, card(uv).g, card(uv - vec2(split, 0.0)).b);
    c *= (0.88 + 0.12 * sin(vUv.y * uRes.y * 3.14159265)) * (0.85 + 0.3 * uBeat);
    // stale blocks, as when a stream loses a keyframe: they keep the last frame and slide
    vec2 blk = floor(vUv * vec2(24.0, 13.5));
    float mosh = step(0.92 - 0.1 * uBeat, hash(blk + mod(floor(uTime * 3.0), 997.0)));
    vec3 col;
    if (step(abs(uv.x - 0.5), 0.5) * step(abs(uv.y - 0.5), 0.5) > 0.5) col = mosh > 0.5 ? prevAt(p + vec2(0.0, 0.003)) : c;
    else col = prevAt(vec2(p.x * 0.985, p.y)) * 0.94;         // outside the cover: slipped strips smear outward
    o = vec4(col, 1.0);
}
"""

    /** Helix: a double helix turning across the screen, its rungs lit by the spectrum. */
    private const val HELIX = COMMON + """
void main() {
    vec2 sp = centred();
    vec3 prev = decay(prevAt(sp * 0.995 + vec2(0.0018, 0.0)), 0.80);
    vec2 p = rot(-0.18) * sp;
    float axis = 0.07 * sin(p.x * 1.6 + uTime * 0.3);
    float axisSlope = 0.112 * cos(p.x * 1.6 + uTime * 0.3);
    float A = 0.15 + 0.03 * uBass;
    float ph = p.x * 6.5 - uTime * 1.1;
    float ya = axis + A * sin(ph), yb = axis - A * sin(ph);
    float za = cos(ph);
    float sa = axisSlope + A * 6.5 * cos(ph), sb = axisSlope - A * 6.5 * cos(ph);
    // thicker and brighter on the near side
    float wa = 0.004 + 0.006 * (0.5 + 0.5 * za), wb = 0.004 + 0.006 * (0.5 - 0.5 * za);
    float la = 1.0 - smoothstep(wa * 0.5, wa, abs(p.y - ya) / sqrt(1.0 + sa * sa));
    float lb = 1.0 - smoothstep(wb * 0.5, wb, abs(p.y - yb) / sqrt(1.0 + sb * sb));
    float rx = p.x * 7.0;
    float ri = floor(rx + 0.5);
    float s = spec(fract(ri / 24.0 + 0.5));
    float rung = (1.0 - smoothstep(0.0, 0.0035, abs(rx - ri) / 7.0)) * step(min(ya, yb), p.y) * step(p.y, max(ya, yb));
    vec3 col = (za > 0.0 ? uC2 : uC1) * (za > 0.0 ? lb : la) * (0.3 + 0.2 * (1.0 - abs(za)));
    col = mix(col, mix(uC3, vec3(1.0), 0.2) * (0.15 + 1.1 * s) * (0.8 + 0.5 * uBeat), rung);
    col = mix(col, (za > 0.0 ? uC1 : uC2) * 1.1, za > 0.0 ? la : lb);
    o = vec4(max(col, prev), 1.0);
}
"""

    /** Mandala: the last frame folded eight ways and turned; a spoke traced from the waveform feeds it and the symmetry grows the rest. */
    private const val MANDALA = COMMON + """
void main() {
    vec2 p = centred();
    float r = length(p);
    float a = r > 0.001 ? atan(p.y, p.x) : 0.0;
    const float SEG = TAU / 8.0;
    float fa = abs(mod(a + uTime * 0.04, SEG) - SEG * 0.5);
    vec2 k = vec2(cos(fa), sin(fa)) * r;
    vec3 prev = decay(prevAt(rot(0.012 + 0.02 * uMid) * k * (0.985 - 0.012 * uBass)), 0.955);
    // drawn in the folded frame, so it is already symmetric (the fold samples one wedge of the last frame)
    float x = clamp(r * 2.0, 0.0, 1.0);
    float d = abs(k.y - (0.03 + 0.04 * wave(x)));
    float spoke = (1.0 - smoothstep(0.0, 0.003, d)) * step(0.05, r) * step(r, 0.46);
    vec3 col = mix(uC1, uC2, x) * spoke * (0.3 + 0.8 * spec(x)) * (0.8 + 0.6 * uBeat);
    o = vec4(min(prev + col, vec3(1.5)), 1.0);
}
"""

    /** Radar: a sweep round every three seconds; the spectrum comes back as a ring of returns that fades on the phosphor. */
    private const val RADAR = COMMON + """
void main() {
    vec2 p = centred();
    float r = length(p);
    float a = r > 0.001 ? atan(p.y, p.x) : 0.0;
    const float R = 0.44;
    vec3 prev = decaySlow(prevAt(p), 0.995);     // the trace lasts about one turn of the sweep
    float sweep = mod(-uTime * TAU / 3.0, TAU) - 3.14159265;     // clockwise
    float behind = mod(a - sweep, TAU);                           // how far the sweep has gone past this angle
    float inside = step(r, R);
    // soft at both ends and wider than a frame's turn (0.035): a hard leading edge leaves a spoke on the
    // phosphor at every frame, and a narrow one leaves the returns as a row of beads
    float lead = smoothstep(0.0, 0.04, behind);
    float beam = lead * (1.0 - smoothstep(0.04, 0.25, behind)) * inside;
    float edge = lead * (1.0 - smoothstep(0.04, 0.09, behind)) * inside;
    // loud bands return further out: one sweep plots the spectrum round the scope
    float s = spec(abs(a) / 3.14159265);
    float ret = (1.0 - smoothstep(0.002, 0.01, abs(r - (0.12 + 0.3 * min(s, 1.0))))) * edge;
    vec3 col = uC1 * beam * 0.05 + mix(uC1, vec3(1.0), 0.35) * ret * (0.9 + 0.5 * uBeat);
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        vec2 c = rot(fi * 1.9 + uTime * 0.02 * (fi - 2.0)) * vec2(0.1 + 0.06 * fi, 0.0);
        col += uC2 * (1.0 - smoothstep(0.004, 0.011, length(p - c))) * edge;
    }
    float rings = 1.0 - smoothstep(0.0, 0.0015, abs(fract(r / 0.11 + 0.5) - 0.5) * 0.11);
    float cross = 1.0 - smoothstep(0.0, 0.0015, min(abs(p.x), abs(p.y)));
    float grid = max(rings, cross) * inside * 0.12 + (1.0 - smoothstep(0.0, 0.003, abs(r - R))) * 0.35;
    o = vec4(max(min(prev + col, vec3(1.5)), uC1 * grid), 1.0);
}
"""

    /** Silk: the waveform as two threads mirrored about the middle; the frame streams away from them, so every moment leaves a ribbon. */
    private const val SILK = COMMON + """
void main() {
    vec2 p = centred();
    vec2 q = vec2(p.x * 0.997 + 0.0015 * sin(uTime * 0.6 + p.y * 9.0), p.y * (0.982 - 0.008 * uBass));
    vec3 prev = decay(prevAt(q), 0.95);
    float x = vUv.x;
    float e = 1.0 / 64.0;
    float amp = 0.16 * (0.7 + 0.6 * uBass) * smoothstep(0.0, 0.12, x) * smoothstep(0.0, 0.12, 1.0 - x);
    float y0 = amp * wave(x);
    float k = amp * (wave(x + e) - wave(x - e)) / (2.0 * e) / aspect().x;
    float d = min(abs(p.y - y0), abs(p.y + y0)) / sqrt(1.0 + k * k);
    float line = 1.0 - smoothstep(0.0, 0.003, d);
    vec3 c = mix(uC1, uC2, x) * line * (0.35 + 0.9 * spec(abs(x - 0.5) * 2.0)) * (0.8 + 0.6 * uBeat);
    o = vec4(min(prev + c, vec3(1.5)), 1.0);
}
"""

    /** Prism: a triangle struck on each beat and thrown outward, turning; the colour channels travel at different speeds and fan apart. */
    private const val PRISM = COMMON + """
float triEdge(vec2 p, float r) {
    // distance to the outline of an equilateral triangle (after Inigo Quilez's 2D distance functions)
    const float k = 1.7320508;
    p.x = abs(p.x) - r;
    p.y = p.y + r / k;
    if (p.x + k * p.y > 0.0) p = vec2(p.x - k * p.y, -k * p.x - p.y) / 2.0;
    p.x -= clamp(p.x, -2.0 * r, 0.0);
    return length(p);
}
void main() {
    vec2 p = centred();
    mat2 m = rot(0.010 + 0.02 * uMid);
    vec3 prev = decay(vec3(prevAt(m * p * 0.966).r, prevAt(m * p * 0.970).g, prevAt(m * p * 0.974).b), 0.985);
    // on the beat frame, and a slow strike of its own so a quiet room still has something
    float strike = max(step(0.85, uBeat), step(0.985, fract(uTime * 0.45)));
    float line = (1.0 - smoothstep(0.002, 0.006, triEdge(rot(uTime * 0.3) * p, 0.05))) * strike;
    o = vec4(min(prev + mix(vec3(1.0), uC3, 0.35) * line * 1.4, vec3(1.5)), 1.0);
}
"""

    /** Julia: a Julia set whose constant circles the edge of the Mandelbrot set, coloured by how fast each point escapes. */
    private const val JULIA = COMMON + """
void main() {
    vec2 p = centred();
    vec2 z = rot(uTime * 0.02) * p * 2.4;
    // the constant rides the rim of the Mandelbrot set's main cardioid, where the Julia sets are richest;
    // the bass nudges it in and out across the rim
    float th = uTime * 0.05;
    vec2 c = (vec2(cos(th), sin(th)) * 0.5 - vec2(cos(2.0 * th), sin(2.0 * th)) * 0.25) * (1.0 + 0.012 * (uBass - 0.5));
    float n = 0.0, m2 = 0.0;
    for (int i = 0; i < 64; i++) {
        z = vec2(z.x * z.x - z.y * z.y, 2.0 * z.x * z.y) + c;
        m2 = dot(z, z);
        if (m2 > 64.0) break;
        n += 1.0;
    }
    vec3 col = uC3 * 0.08;                                     // never escaped: inside the set
    if (m2 > 64.0) {
        float nu = n + 1.0 - log2(log2(m2) * 0.5);             // the smooth escape count
        float band = 0.5 + 0.5 * cos(nu * 0.45 + uTime * 0.4);
        col = mix(uC1, uC2, band) * (0.04 + 1.3 * pow(clamp(nu / 40.0, 0.0, 1.0), 0.9)) * (0.85 + 0.4 * uBeat);
    }
    o = vec4(mix(prevAt(p), col, 0.5), 1.0);
}
"""

    // ---- and twenty more (0.4.0) ----

    /** City: a night flight over a neon downtown; every tower's height and lit windows are its own band. */
    private const val CITY = COMMON + """
float tower(vec2 id) {
    float h = hash(id);
    return 0.35 + 1.5 * h * h + 0.75 * min(spec(hash(id + 7.7) * 0.8), 1.2);
}
void main() {
    vec2 p = centred();
    float t = uTime * 1.3;
    vec3 ro = vec3(2.0 * sin(t * 0.09), 3.1 + 0.3 * sin(t * 0.13), t);
    vec3 rd = normalize(vec3(p.x, p.y - 0.30, 0.95));
    rd.xz = rot(-0.22 * cos(t * 0.09)) * rd.xz;
    vec3 inv = 1.0 / (abs(rd) + 1e-5) * sign(rd + 1e-7);
    vec3 haze = mix(uC1, uC3, 0.35) * (0.24 + 0.16 * uBass);
    vec3 col = haze * exp(-max(rd.y + 0.02, 0.0) * 7.0);          // the glow over the skyline
    vec2 sg = rd.xy / max(rd.z, 0.1) * 60.0;
    col += step(0.988, hash(floor(sg))) * (1.0 - smoothstep(0.1, 0.4, length(fract(sg) - 0.5))) * 0.5 * smoothstep(0.02, 0.2, rd.y);
    // start where the ray drops under the tallest roof, then walk the blocks one at a time
    float t0 = rd.y < 0.0 ? max(0.0, (2.8 - ro.y) * inv.y) : 1e5;
    vec2 g = ro.xz + rd.xz * t0;
    vec2 id = floor(g);
    vec2 st = sign(rd.xz);
    vec2 side = (id + max(st, 0.0) - ro.xz) * inv.xz;
    float hit = -1.0;
    if (t0 < 60.0) {
        for (int i = 0; i < 40; i++) {
            float h = tower(id);
            vec3 lo = vec3(id.x + 0.14, 0.0, id.y + 0.14), hi = vec3(id.x + 0.86, h, id.y + 0.86);
            vec3 a = (lo - ro) * inv, b = (hi - ro) * inv;
            vec3 n = min(a, b), f = max(a, b);
            float tn = max(max(n.x, n.y), n.z), tf = min(min(f.x, f.y), f.z);
            if (tn < tf && tf > 0.0) {
                hit = tn;
                vec3 q = ro + rd * tn;
                float pick = hash(id + 2.2);
                vec3 tint = pick < 0.4 ? uC1 : pick < 0.75 ? uC2 : uC3;
                float s = min(spec(hash(id + 7.7) * 0.8), 1.2);
                if (n.y > max(n.x, n.z)) {
                    // the roof: a lit parapet
                    vec2 e = abs(q.xz - id - 0.5);
                    col = tint * 0.05 + uC3 * smoothstep(0.31, 0.35, max(e.x, e.y)) * (0.45 + 1.2 * uBeat);
                } else {
                    float u = n.x > n.z ? q.z : q.x;
                    vec2 w = vec2(u * 11.0, q.y * 9.0);
                    vec2 wi = floor(w), wf = abs(fract(w) - 0.5);
                    float lit = step(0.72 - 0.42 * s, hash(wi + id * 13.0));
                    float pane = (1.0 - smoothstep(0.26, 0.36, wf.x)) * (1.0 - smoothstep(0.24, 0.36, wf.y));
                    // far windows are smaller than a pixel: their average, not their shimmer
                    float win = mix(lit * pane, 0.20 + 0.25 * s, smoothstep(7.0, 17.0, tn));
                    vec3 lamp = mix(tint, vec3(1.0, 0.9, 0.7), 0.45 * hash(wi + 5.0));
                    col = tint * (n.x > n.z ? 0.10 : 0.045) + lamp * win * (0.85 + 0.7 * s);
                }
                break;
            }
            float tm = min(side.x, side.y);
            if (ro.y + rd.y * tm < 0.0 || tm > 60.0) break;
            if (side.x < side.y) { side.x += abs(inv.x); id.x += st.x; }
            else { side.y += abs(inv.z); id.y += st.y; }
        }
        if (hit < 0.0) {
            // the street: headlights one way, tail lights the other
            hit = -ro.y * inv.y;
            vec3 q = ro + rd * hit;
            float lx = fract(q.x + 0.5) - 0.5;
            float dir = lx > 0.0 ? 1.0 : -1.0;
            float cz = q.z * 5.0 - dir * uTime * 6.0;
            float car = step(0.62, hash(vec2(floor(cz), floor(q.x + 0.5) + dir * 0.3)));
            float lane = 1.0 - smoothstep(0.015, 0.05, abs(abs(lx) - 0.06));
            col = uC1 * 0.025 + mix(vec3(1.0, 0.15, 0.1), vec3(1.0, 0.95, 0.85), step(0.0, -dir)) * car * lane
                * (1.0 - smoothstep(0.05, 0.45, abs(fract(cz) - 0.5))) * 1.1;
        }
        col = mix(haze, col, exp(-hit * hit * 0.0035));
    }
    o = vec4(mix(prevAt(p), col, 0.6), 1.0);
}
"""

    /** Disco: a mirror ball; every tile throws back a scrap of the cover, and its spots of light turn round the room. */
    private const val DISCO = COMMON + """
// a direction to its tile: rows of latitude, each with as many tiles as fit round it
vec3 tile(vec3 n, float spin, out vec2 f) {
    float la = asin(clamp(n.y, -1.0, 1.0)) / 3.14159265 + 0.5;
    float row = floor(la * 18.0);
    float mid = ((row + 0.5) / 18.0 - 0.5) * 3.14159265;
    float cnt = max(floor(cos(mid) * 36.0), 3.0);
    float lo = fract(atan(n.x, n.z) / TAU + 0.5 + spin) * cnt;
    f = vec2(fract(lo), fract(la * 18.0)) - 0.5;
    return vec3(floor(lo), row, cnt);
}
void main() {
    vec2 p = centred();
    vec2 q = p - vec2(0.0, 0.07);
    const float R = 0.25;
    float spin = uTime * 0.045;
    float r = length(q);
    vec2 f;
    vec3 col;
    if (r < R) {
        vec3 n = vec3(q, sqrt(R * R - r * r)) / R;
        vec3 id = tile(n, spin, f);
        // the tile is flat: one normal for all of it, at its middle
        float lo = ((id.x + 0.5) / id.z - 0.5 - spin) * TAU, la = ((id.y + 0.5) / 18.0 - 0.5) * 3.14159265;
        vec3 tn = vec3(sin(lo) * cos(la), sin(la), cos(lo) * cos(la));
        tn = normalize(tn + 0.10 * (vec3(hash(id.xy), hash(id.xy + 3.0), hash(id.xy + 6.0)) - 0.5));
        vec3 rf = reflect(vec3(0.0, 0.0, -1.0), tn);
        vec2 uv = abs(mod(rf.xy * 1.1 + 0.5 + 1.0, 2.0) - 1.0);
        float s = spec(hash(id.xy + 9.0));
        col = art(vec2(uv.x, 1.0 - uv.y)) * (0.22 + 0.75 * s) * (0.55 + 0.45 * n.z);
        float spark = pow(max(dot(rf, normalize(vec3(-0.5, 0.7, 0.55))), 0.0), 24.0)
                    + pow(max(dot(rf, normalize(vec3(0.75, 0.1, 0.6))), 0.0), 40.0);
        col += mix(uC3, vec3(1.0), 0.7) * spark * (0.8 + 1.6 * uBeat);
        col *= smoothstep(0.5, 0.40, max(abs(f.x), abs(f.y))) * 0.9 + 0.1;
    } else {
        // the room: what the ball throws on the wall behind it
        vec3 d = normalize(vec3(q, 0.42));
        vec3 id = tile(d, -spin, f);
        float s = spec(hash(id.xy + 4.0));
        float dot0 = 1.0 - smoothstep(0.10, 0.36, length(f * vec2(1.0, 1.1)));
        float pick = hash(id.xy + 1.0);
        vec3 tint = pick < 0.4 ? uC1 : pick < 0.75 ? uC2 : uC3;
        col = tint * dot0 * (0.06 + 0.85 * s * step(0.35, hash(id.xy + 2.0))) * (0.7 + 0.7 * uBeat);
        col += uC1 * 0.05 * exp(-(r - R) * 9.0) * (0.5 + uBass);
        col = max(col, prevAt(p) * 0.86 - 0.004);
        if (q.y > 0.0) col = mix(col, vec3(0.28), 1.0 - smoothstep(0.0012, 0.0028, abs(q.x)));       // what it hangs from
    }
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Weenies: hot dogs tumbling through space, each plumped by its own band, the waveform piped on in mustard. */
    private const val WEENIES = COMMON + """
void main() {
    vec2 p = centred();
    // the stars and the glow stream the way the hot dogs do
    vec3 col = decay(prevAt(p + vec2(0.006 + 0.004 * uBass, -0.0008)), 0.90);
    vec2 sg = p * 55.0 + vec2(floor(uTime * 60.0) * 0.33, 0.0);
    col += mix(uC3, vec3(1.0), 0.5) * step(0.9962, hash(floor(sg))) * (1.0 - smoothstep(0.1, 0.4, length(fract(sg) - 0.5))) * (0.3 + 0.7 * uBeat);
    float neb = fbm(p * 1.6 + vec2(uTime * 0.05, 3.0));
    col = max(col, mix(uC1, uC3, vUv.x) * neb * neb * (0.22 + 0.30 * uBass));
    for (int i = 0; i < 10; i++) {
        float fi = float(i);
        float near = (fi + 1.0) / 10.0;                            // far ones first
        float trip = uTime * (0.035 + 0.085 * near) + hash(vec2(fi, 1.0));
        float id = mod(floor(trip), 97.0) + fi * 3.0;
        float s = min(spec(hash(vec2(fi, 6.0)) * 0.6), 1.2);
        float sc = (0.35 + 0.95 * near) * (1.0 + 0.10 * s);
        vec2 c = vec2(1.15 - fract(trip) * 2.3, (hash(vec2(id, 2.0)) - 0.5) * 0.85 + 0.03 * sin(uTime * 0.8 + fi));
        vec2 q = p - c;
        if (dot(q, q) > 0.036 * sc * sc) continue;
        q = rot((hash(vec2(id, 3.0)) - 0.5) * 2.0 + uTime * (hash(vec2(id, 4.0)) - 0.5) * 1.6) * q / sc;
        q.y += 1.6 * q.x * q.x - 0.012;                              // the bend in it
        float shade = 0.22 + 0.78 * near;
        // the bun, then the sausage in it, then the mustard: each lit as a rounded thing from the upper left
        float dB = seg(q, vec2(-0.085, 0.0), vec2(0.085, 0.0)) / 0.058;
        float dS = seg(q, vec2(-0.128, 0.0), vec2(0.128, 0.0)) / (0.027 + 0.004 * s);
        float cover = 0.0;
        vec3 c0 = vec3(0.0);
        if (dB < 1.0) {
            float z = sqrt(1.0 - dB * dB);
            c0 = mix(vec3(0.50, 0.25, 0.09), vec3(0.98, 0.72, 0.38), z * 0.75 + 2.2 * q.y + 0.1);
            c0 *= 0.45 + 0.55 * smoothstep(0.42, 0.72, dB);           // the crease the sausage sits in
            cover = smoothstep(1.0, 0.95, dB);
        }
        if (dS < 1.0) {
            float z = sqrt(1.0 - dS * dS);
            vec3 m = mix(vec3(0.30, 0.06, 0.03), vec3(0.93, 0.34, 0.18), z);
            m += vec3(0.8) * pow(max(z - abs(q.y - 0.013) * 28.0, 0.0), 3.0) * 0.6;
            float must = 0.010 * sin(q.x * 95.0) + 0.012 * wave(q.x * 3.6 + 0.5);
            m = mix(m, vec3(1.0, 0.80, 0.10) * (0.85 + 0.4 * uBeat), (1.0 - smoothstep(0.0035, 0.006, abs(q.y - must))) * step(abs(q.x), 0.108));
            c0 = mix(c0, m, smoothstep(1.0, 0.93, dS));
            cover = max(cover, smoothstep(1.0, 0.93, dS));
        }
        float rim = smoothstep(0.80, 1.0, min(dB, dS)) * cover;
        c0 = c0 * shade + mix(uC1, uC2, hash(vec2(id, 8.0))) * rim * (0.25 + 0.9 * uBeat) * shade;
        col = mix(col, c0, cover);
    }
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Bounce: the cover drifts about the screen and turns at the edges, trailing colour; one day it hits the corner. */
    private const val BOUNCE = COMMON + """
void main() {
    vec2 p = centred();
    float S = 0.165 + 0.014 * uBass;
    vec2 room = aspect() * 0.5 - 0.182;
    vec2 k = vec2(uTime * 0.061 + 0.1, uTime * 0.0973 + 0.3);
    vec2 tri = abs(fract(k) * 2.0 - 1.0) * 2.0 - 1.0;                // -1..1 and back, at a steady speed
    vec2 c = tri * room;
    vec2 v = -sign(fract(k) - 0.5);
    float hits = floor(k.x * 2.0) + floor(k.y * 2.0);                 // a new colour at every edge
    float pick = mod(hits, 3.0);
    vec3 tint = pick < 0.5 ? uC1 : pick < 1.5 ? uC2 : uC3;
    vec2 q = p - c;
    // the trail swells away from the cover and slips backward, so it streams off it like a flag
    vec3 prev = decay(prevAt(c + q * 0.990 + v * 0.0010), 0.988);
    float d = max(abs(q.x), abs(q.y));
    float side = abs(q.x) > abs(q.y) ? q.y : q.x;
    float lip = S + 0.010 + 0.035 * abs(wave(side / S * 0.5 + 0.5));
    float glow = (1.0 - smoothstep(0.0, 0.006, abs(d - lip))) * (0.55 + 1.0 * uBeat);
    vec3 col = max(prev, tint * glow);
    // the corner: both at once, and the whole room knows
    vec2 near = 1.0 - abs(tri);
    float corner = 1.0 - smoothstep(0.0, 0.03, max(near.x, near.y));
    col += tint * corner * exp(-dot(q, q) * 7.0) * 0.6;
    if (d < S) {
        vec2 uv = q / (2.0 * S) + 0.5;
        col = art(vec2(uv.x, 1.0 - uv.y)) * (0.92 + 0.25 * uBeat);
    }
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Eclipse: totality; the corona streams off the hidden sun as far as each band is loud, a diamond on the beat. */
    private const val ECLIPSE = COMMON + """
void main() {
    vec2 p = centred();
    float r = length(p);
    vec2 u = p / max(r, 1e-4);
    const float R = 0.165;
    vec3 prev = decay(prevAt(p * (0.988 - 0.004 * uBass)), 0.94);
    // noise on the direction, not the angle, so the streamers have no seam
    float n = noise(u * 5.0 + vec2(uTime * 0.06, -uTime * 0.04)) * 0.6 + noise(u * 13.0 - r * 2.0 + uTime * 0.1) * 0.4;
    float s = spec(abs(atan(u.x, u.y)) / 3.14159265);
    float reach = 0.05 + 0.16 * s + 0.10 * n;
    float out0 = max(r - R, 0.0);
    float corona = exp(-out0 / reach) * (0.15 + 0.95 * n * n + 0.35 * s);
    vec3 col = mix(mix(uC1, vec3(1.0), 0.30), uC2, smoothstep(0.0, 0.20, out0)) * corona * 0.115;
    // the thin red rim, and the flames that stand on it
    float prom = 0.004 + 0.022 * pow(noise(u * 9.0 + uTime * 0.12), 4.0) * (1.0 + 2.0 * uMid);
    col += mix(uC3, vec3(1.0, 0.25, 0.2), 0.4) * (1.0 - smoothstep(0.0, prom, out0)) * 0.7;
    col += prev * step(R, r);
    col /= max(1.0, max(col.r, max(col.g, col.b)) / 1.15);         // what adds up past white keeps its colour
    if (r < R) {
        // the dark side by earthshine: the cover, barely there
        vec2 uv = p / (2.0 * R) + 0.5;
        float z = sqrt(max(1.0 - r * r / (R * R), 0.0));
        col = art(vec2(uv.x, 1.0 - uv.y)) * (0.035 + 0.03 * uBass) * (0.4 + 0.6 * z);
    }
    // the diamond: a bead of sun at the edge, and its ray
    float da = uTime * 0.11;
    vec2 b = p - R * vec2(cos(da), sin(da));
    float bead = exp(-dot(b, b) * 2600.0) * 1.5 + exp(-length(b) * 26.0) * 0.45;
    vec2 br = rot(da) * b;
    bead += exp(-abs(br.y) * 420.0) * exp(-abs(br.x) * 9.0) * 0.5;
    col += mix(uC3, vec3(1.0), 0.75) * bead * (0.18 + 1.3 * uBeat);
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Galaxy: a spiral seen from above its plane; the arms turn, and each distance from the core shines with its own band. */
    private const val GALAXY = COMMON + """
void main() {
    vec2 sp = centred();
    vec2 p = rot(0.42 + 0.06 * sin(uTime * 0.05)) * sp;
    p.y /= 0.50 + 0.06 * sin(uTime * 0.07);
    float r = length(p);
    float a = r > 1e-4 ? atan(p.y, p.x) : 0.0;
    float lr = log(max(r, 0.004));
    float turn = uTime * 0.10;
    float ph = a - lr * 2.3 + turn;                                // constant along an arm
    float s = min(spec(clamp(r * 1.25, 0.0, 1.0)), 1.3);
    // dust: noise that follows the arms (sampled on the turned plane, so it has no seam)
    vec2 tp = rot(-lr * 2.3 + turn) * (p / max(r, 1e-4));
    float dust = noise(tp * 3.0 + vec2(lr * 5.0, 3.0)) * 0.6 + noise(tp * 8.0 + vec2(lr * 11.0, 9.0)) * 0.4;
    float arm = pow(0.5 + 0.5 * cos(2.0 * ph + (dust - 0.5) * 1.6), 2.5);
    float fall = exp(-r * 3.4) * smoothstep(0.95, 0.5, r);
    vec3 col = mix(uC2, uC1, smoothstep(0.05, 0.5, r)) * arm * (0.45 + 1.1 * dust) * fall * (0.95 + 1.6 * s);
    col += uC3 * pow(arm, 4.0) * pow(dust, 4.0) * fall * 2.2 * (0.5 + uBeat);     // where stars are being born
    // two sizes of star, in cells that wind with the arms
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        float m = 44.0 + 40.0 * fk;
        vec2 g = vec2(fract(ph / TAU) * m, lr * m / TAU);
        vec2 id = floor(g);
        float h = hash(id + 31.0 * fk);
        vec2 off = vec2(hash(id + 1.7), hash(id + 5.1)) * 0.5 + 0.25;
        float d = length(fract(g) - off);
        float lit = step(0.80 - 0.45 * arm, h) * (1.0 - smoothstep(0.03, 0.16, d));
        float tw = 0.7 + 0.3 * sin(uTime * (2.0 + 5.0 * h) + h * 40.0);
        col += mix(vec3(1.0), h > 0.9 ? uC2 : uC1, 0.35) * lit * tw * (0.45 + 1.0 * s) * smoothstep(0.03, 0.12, r) * smoothstep(0.95, 0.6, r);
    }
    col += mix(uC3, vec3(1.0, 0.95, 0.85), 0.6) * (exp(-r * 22.0) * (0.9 + 0.7 * uBass) + exp(-r * 8.0) * 0.16);
    o = vec4(mix(prevAt(sp), col, 0.45), 1.0);
}
"""

    /** Singularity: a black hole, light bent round it for real; the spectrum is the glowing gas, bass at the inner edge. */
    private const val SINGULARITY = COMMON + """
void main() {
    vec2 p = centred();
    float tilt = 0.16 + 0.07 * sin(uTime * 0.06);
    // units of the hole's own radius; the camera a dozen of them out, just above the disc
    vec3 pos = vec3(0.0, 12.0 * sin(tilt), -12.0 * cos(tilt));
    vec3 v = vec3(rot(0.12 * sin(uTime * 0.05)) * p * 1.15, 1.0);
    v.yz = vec2(v.y * cos(tilt) - v.z * sin(tilt), v.y * sin(tilt) + v.z * cos(tilt));
    v = normalize(v);
    vec3 L = cross(pos, v);
    float h2 = dot(L, L);
    vec3 col = vec3(0.0);
    float open = 1.0;                                             // how much still shines through from behind
    bool gone = false;
    for (int i = 0; i < 80; i++) {
        float r2 = dot(pos, pos);
        if (r2 < 1.0) { gone = true; break; }
        if (r2 > 170.0 && dot(pos, v) > 0.0) break;
        float r = sqrt(r2);
        float dt = max(0.05, 0.14 * (r - 0.85));
        v -= 1.5 * h2 * pos / (r2 * r2 * r) * dt;                  // a photon's path round a Schwarzschild hole
        vec3 q = pos + v * dt;
        if (pos.y * q.y < 0.0) {
            vec3 c = mix(pos, q, pos.y / (pos.y - q.y));
            float cr = length(c.xz);
            float x = (cr - 2.4) / 4.8;
            if (x > 0.0 && x < 1.0) {
                float w = 1.9 / (cr * sqrt(cr));                     // Kepler: the inside goes round faster
                // left to itself that winds the gas ever tighter, to a grain after a minute: so two copies,
                // each let go for twelve seconds and started over while the other covers for it
                float gas = 0.35;
                for (int k = 0; k < 2; k++) {
                    float cyc = uTime / 12.0 + 0.5 * float(k);
                    vec2 g = rot((fract(cyc) - 0.5) * 36.0 * w) * c.xz / cr;
                    float seed = mod(floor(cyc), 97.0) * 3.1 + 7.0 * float(k);
                    gas += (1.0 - abs(2.0 * fract(cyc) - 1.0)) * 1.8 * noise(g * 3.0 + cr * 2.6 + seed) * noise(g * 7.0 + cr * 6.0 + 4.0 + seed);
                }
                float s = min(spec(x * 0.85), 1.3);
                float body = smoothstep(0.0, 0.06, x) * pow(1.0 - x, 1.4);
                float beam = 1.0 + 0.65 * c.x / cr;                   // the side coming toward us is brighter
                vec3 tint = mix(mix(vec3(1.0), uC2, 0.45), uC1, smoothstep(0.05, 0.75, x));
                col += open * tint * gas * body * beam * beam * (0.28 + 1.15 * s) * (0.85 + 0.4 * uBeat);
                open *= 1.0 - 0.75 * body;
            }
        }
        pos = q;
    }
    if (!gone) {
        vec3 d = normalize(v);
        vec2 sg = vec2(atan(d.x, d.z), asin(clamp(d.y, -1.0, 1.0))) * 42.0;
        float star = step(0.978, hash(floor(sg))) * (1.0 - smoothstep(0.08, 0.38, length(fract(sg) - 0.5)));
        col += open * (star * mix(uC3, vec3(1.0), 0.7) * 0.75 + uC3 * 0.05 * pow(noise(sg * 0.09 + 7.0), 2.0));
    }
    o = vec4(min(mix(prevAt(p), col, 0.55), vec3(1.5)), 1.0);
}
"""

    /** Storm: a thunderhead at night, lit from inside by the beat; now and then a bolt reaches the hills. */
    private const val STORM = COMMON + """
float bolt(float y, float id) {
    return (noise(vec2(y * 7.0, id)) - 0.5) * 0.20 + (noise(vec2(y * 23.0, id + 5.0)) - 0.5) * 0.06 + (noise(vec2(y * 70.0, id + 9.0)) - 0.5) * 0.016;
}
void main() {
    vec2 p = centred();
    float t = uTime;
    // a strike every 2.2 seconds or so; it flickers, then it is gone
    float slot = mod(floor(t / 2.2), 997.0);
    float age = fract(t / 2.2) * 2.2 - 0.8 * hash(vec2(slot, 2.0));
    float x0 = (hash(vec2(slot, 4.0)) - 0.5) * 1.2;
    float live = age > 0.0 ? exp(-age * 5.0) * (0.65 + 0.35 * sin(age * 90.0)) : 0.0;
    vec2 cp = vec2(p.x * 1.7 + t * 0.035, p.y * 3.4);
    float warp = noise(cp * 1.3 + 4.0);
    float cloud = fbm(cp + warp * 0.9 + vec2(0.0, t * 0.02));
    float deck = smoothstep(-0.16, 0.16, p.y + (cloud - 0.5) * 0.35);
    // lit from within: a glow behind the billows, brightest where they are thin
    float in1 = exp(-length((p - vec2(x0, 0.27)) * vec2(1.0, 1.7)) * 4.0) * live * 3.0;
    float bx = 0.55 * sin(floor(t * 1.0) * 2.4);
    float in2 = exp(-length((p - vec2(bx, 0.34)) * vec2(1.0, 1.6)) * 4.5) * uBeat * 1.8;
    float thin = pow(clamp(1.15 - cloud, 0.0, 1.0), 2.0);
    vec3 col = mix(uC3 * 0.24, uC1 * 0.18, vUv.y);
    col = mix(col, mix(uC1, uC3, 0.3 * warp) * (0.10 + 2.3 * cloud * cloud * cloud * (0.7 + uBass)), deck);
    col += mix(uC2, vec3(1.0), 0.35) * (in1 + in2) * (0.25 + thin * 2.0) * (0.25 + 0.75 * deck);
    // the bolt, from the cloud to the ground, and one fork off it
    if (live > 0.02 && p.y < 0.24) {
        float bxm = x0 + bolt(p.y, slot);
        float d = abs(p.x - bxm);
        float fy = -0.02 + 0.12 * hash(vec2(slot, 7.0));
        float sgn = hash(vec2(slot, 8.0)) > 0.5 ? 1.0 : -1.0;
        float d2 = p.y < fy && p.y > fy - 0.20 ? abs(p.x - (x0 + bolt(fy, slot) + sgn * (fy - p.y) * 0.8 + bolt(p.y, slot + 40.0) - bolt(fy, slot + 40.0))) : 9.0;
        float core = (1.0 - smoothstep(0.0, 0.004, d)) + 0.6 * (1.0 - smoothstep(0.0, 0.003, d2));
        col += mix(uC2, vec3(1.0), 0.75) * (core * 1.5 + exp(-min(d, d2 + 0.02) * 30.0) * 0.30) * live;
    }
    // rain, slanting, seen when something lights it
    vec2 rp = rot(-0.12) * p;
    float ln = floor(rp.x * 130.0);
    float dropy = fract(rp.y * 1.6 + t * (2.2 + hash(vec2(ln, 1.0))) + hash(vec2(ln, 3.0)));
    float rain = step(0.55, hash(vec2(ln, 6.0))) * smoothstep(0.86, 1.0, dropy) * (1.0 - smoothstep(0.1, 0.45, abs(fract(rp.x * 130.0) - 0.5)));
    col += mix(uC1, vec3(1.0), 0.5) * rain * (0.10 + 0.10 * uTreb + 0.35 * live + 0.12 * uBeat);
    // the hills, and on them a town whose windows are the spectrum
    float hill = -0.36 + 0.05 * noise(vec2(p.x * 3.0, 2.0)) + 0.02 * noise(vec2(p.x * 11.0, 5.0));
    if (p.y < hill) {
        col = uC1 * 0.012 + uC2 * 0.05 * live * smoothstep(-0.02, 0.0, p.y - hill);
        vec2 g = vec2(p.x * 90.0, (p.y - hill) * 90.0);
        vec2 id = floor(g);
        float house = step(0.80, hash(id)) * step(-7.0, id.y) * step(id.y, -2.0);
        col += mix(uC2, vec3(1.0, 0.85, 0.6), 0.5) * house * (1.0 - smoothstep(0.12, 0.4, length(fract(g) - 0.5))) * (0.08 + 0.9 * spec(hash(id + 4.0)));
    }
    o = vec4(min(mix(prevAt(p), col, 0.6), vec3(1.5)), 1.0);
}
"""

    /** Tide: the cover as a moon over a night sea; the swell is the bass and the moon's road breaks up on it. */
    private const val TIDE = COMMON + """
const vec2 MOON = vec2(0.0, 0.20);
const float MR = 0.145;
vec3 sky(vec2 q) {
    float d = length(q - MOON);
    vec3 c = mix(uC1 * 0.26, uC3 * 0.06, clamp((q.y + 0.08) * 1.9, 0.0, 1.0));
    c += mix(uC2, vec3(1.0), 0.3) * (exp(-max(d - MR, 0.0) * 9.0) * 0.20 + exp(-max(d - MR, 0.0) * 40.0) * 0.20) * (0.8 + 0.5 * uBeat);
    if (d < MR) {
        vec2 uv = (q - MOON) / (2.0 * MR) + 0.5;
        c = mix(c, art(vec2(uv.x, 1.0 - uv.y)) * (1.0 + 0.2 * uBeat), smoothstep(MR, MR - 0.004, d));
    }
    return c;
}
void main() {
    vec2 p = centred();
    const float HZ = -0.08;
    vec3 col;
    if (p.y > HZ) {
        col = sky(p);
        vec2 sg = p * 75.0;
        float h = hash(floor(sg));
        float star = step(0.985, h) * (1.0 - smoothstep(0.1, 0.4, length(fract(sg) - 0.5))) * smoothstep(MR + 0.03, MR + 0.15, length(p - MOON));
        col += vec3(0.7) * star * (0.5 + 0.5 * sin(uTime * 2.0 + h * 900.0));
        // a thin bank of cloud across the low sky
        float cl = fbm(vec2(p.x * 2.2 + uTime * 0.02, p.y * 11.0));
        col = mix(col, uC1 * 0.10 + uC2 * 0.05, smoothstep(0.50, 0.75, cl) * 0.6 * exp(-abs(p.y - 0.06) * 10.0));
    } else {
        float y = HZ - p.y;
        float z = 0.16 / (y + 0.004);                                // how far out this bit of water is
        vec2 w = vec2(p.x * z * 3.2, z * 2.6);
        float t = uTime;
        float s = spec(clamp(1.0 - y * 2.4, 0.0, 1.0));               // bass at the shore, treble at the horizon
        // three swells and a chop, their slope up and across
        float sl = cos(w.y * 1.7 + t * 1.1 + 0.6 * sin(w.x * 0.5)) * 0.8 + cos(w.y * 3.9 - w.x * 0.7 + t * 1.9) * 0.5
                 + (noise(w * vec2(1.6, 4.0) + vec2(t * 0.4, t * 1.4)) - 0.5) * 2.4 + (noise(w * vec2(4.0, 9.0) - vec2(t * 0.5, -t * 2.0)) - 0.5) * 1.4;
        float amp = (0.4 + 0.8 * uBass + 0.7 * s) * (0.35 + 1.3 * y);
        vec2 q = vec2(p.x + sl * 0.035 * amp, HZ + y * 0.95 + abs(sl) * 0.13 * amp);
        col = sky(q) * (0.50 + 0.35 * smoothstep(0.42, 0.0, y));
        // glints: the crests that happen to face the moon
        float road = exp(-abs(p.x) * (9.0 - 9.0 * y));
        float gl = smoothstep(1.15, 1.9, sl + 0.5 * s);
        col += mix(uC2, vec3(1.0), 0.45) * gl * road * (0.45 + 0.8 * uBeat);
        col += uC1 * 0.05 * smoothstep(0.9, 1.8, sl) * (0.4 + s);
    }
    col += mix(uC1, uC2, 0.5) * exp(-abs(p.y - HZ) * 90.0) * 0.10;
    o = vec4(mix(prevAt(p), col, 0.45), 1.0);
}
"""

    /** Jelly: jellyfish rising through dark water, each bell squeezing with its own band; the glow they leave is the feedback. */
    private const val JELLY = COMMON + """
void main() {
    vec2 p = centred();
    vec3 prev = decay(prevAt(p + vec2(0.0008 * sin(p.y * 9.0 + uTime * 0.7), 0.0011)), 0.93);
    vec3 col = mix(uC3, uC1, 0.35) * (0.03 + 0.13 * smoothstep(-0.5, 0.7, p.y)) * (0.8 + 0.5 * uBass);
    // marine snow
    vec2 sg = p * 34.0 + vec2(0.4 * sin(uTime * 0.2), uTime * 0.7);
    vec2 si = floor(sg);
    col += uC3 * 0.35 * step(0.975, hash(si)) * (1.0 - smoothstep(0.03, 0.20, length(fract(sg) - 0.5))) * (0.3 + 0.7 * uTreb);
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float near = 0.45 + 0.11 * fi;
        float trip = uTime * (0.020 + 0.010 * near) + hash(vec2(fi, 2.0));
        float id = mod(floor(trip), 97.0) + 7.0 * fi;
        float s = min(spec(0.04 + fi * 0.10), 1.2);
        float beat = sin(uTime * (1.5 + 0.3 * hash(vec2(fi, 3.0))) + fi * 1.9);
        float sq = 0.5 + 0.5 * beat;                               // 0 open, 1 squeezed
        vec2 c = vec2((hash(vec2(id, 1.0)) - 0.5) * 1.45 + 0.05 * sin(uTime * 0.23 + fi), fract(trip) * 1.7 - 0.75 + 0.012 * beat);
        float R = 0.115 * near * (1.0 + 0.18 * s);
        vec2 q = rot(0.22 * sin(uTime * 0.3 + fi * 2.0)) * (p - c) / R;
        if (abs(q.x) > 1.7 || q.y > 1.5 || q.y < -5.0) continue;
        vec3 tint = mix(uC1, uC2, hash(vec2(id, 5.0)));
        float lvl = (0.75 + 1.1 * s) * near;
        // the bell: half an ellipse, wide when open and tall when squeezed
        vec2 e = q / vec2(1.12 - 0.26 * sq, 0.86 + 0.22 * sq);
        float d = length(e);
        float hem = -0.10 - 0.09 * cos(e.x * 15.0) - 0.10 * sq * e.x * e.x;
        if (e.y > hem) {
            float rim = smoothstep(0.55, 1.0, d) * (1.0 - smoothstep(0.96, 1.04, d));
            float skin = 1.0 - smoothstep(0.96, 1.04, d);
            float ribs = 0.6 + 0.4 * cos(atan(e.x, e.y + 0.4) * 15.0);
            float gut = exp(-dot(e - vec2(0.0, 0.25), e - vec2(0.0, 0.25)) * 11.0);
            col += tint * (skin * 0.13 * ribs + rim * 0.48) * lvl + mix(uC3, vec3(1.0), 0.35) * gut * 0.5 * lvl * (0.6 + 0.8 * uBeat);
        }
        // the arms, trailing later the further down they hang
        if (e.y < 0.05) {
            float dn = -q.y;
            float fade = exp(-dn * 0.75) * smoothstep(4.9, 3.0, dn);
            float sway = 0.20 * sin(dn * 1.7 - uTime * 1.7 + fi) * min(dn, 1.6);
            float thread = 0.0;
            for (int k = 0; k < 6; k++) {
                float fk = float(k) - 2.5;
                float x = fk * 0.30 * (1.0 - 0.22 * sq) * (1.0 - 0.07 * dn) + sway + 0.07 * sin(dn * 4.0 - uTime * 2.4 + fk * 2.0) * min(dn, 1.0);
                float wd = abs(k == 2 || k == 3 ? 0.075 : 0.035);
                thread += 1.0 - smoothstep(0.0, wd, abs(q.x - x));
            }
            col += tint * thread * fade * 0.42 * lvl;
        }
    }
    o = vec4(min(max(col, prev * 0.55 + col * 0.75), vec3(1.5)), 1.0);
}
"""

    /** Koi: a pond from above; five fish in the cover's colours, quicker when the music is, over slow light on the bottom. */
    private const val KOI = COMMON + """
vec2 swim(float i, float t) {
    return vec2(0.62 * sin(t * (0.31 + 0.05 * i) + i * 2.1) + 0.12 * sin(t * 0.83 + i), 0.31 * sin(t * (0.43 - 0.04 * i) + i * 1.3) + 0.07 * cos(t * 0.71 + i * 3.0));
}
void main() {
    vec2 p = centred();
    float t = uTime;
    // the surface: rings from the middle of nowhere on each beat bend what is under it
    float rr = length(p - vec2(0.5 * sin(floor(t * 0.5) * 2.3), 0.25 * cos(floor(t * 0.5) * 3.1)));
    float ring = sin(rr * 60.0 - fract(t * 0.5) * 34.0) * exp(-abs(rr - fract(t * 0.5) * 0.62) * 16.0) * (1.0 - fract(t * 0.5));
    vec2 w = p + 0.006 * ring + 0.003 * vec2(sin(p.y * 17.0 + t), cos(p.x * 15.0 - t * 1.1));
    // the bottom: light through moving water
    vec2 cq = w * 4.2;
    float ca = abs(noise(cq + vec2(t * 0.16, t * 0.1)) + noise(cq * 1.7 - vec2(t * 0.13, -t * 0.17)) - 1.0);
    vec3 col = mix(mix(uC1, uC3, 0.6), vec3(0.05, 0.42, 0.50), 0.72) * (0.19 + 0.08 * uBass + 0.34 * pow(1.0 - clamp(ca * 2.2, 0.0, 1.0), 3.0) * (0.6 + uMid));
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        float ft = t * 0.8 + fi * 11.0;
        vec2 c = swim(fi, ft);
        if (dot(w - c, w - c) > 0.075) continue;
        vec2 v = swim(fi, ft + 0.05) - c;
        float sp = length(v) / 0.05;
        v = normalize(v);
        float L = 0.125 + 0.018 * fi;
        vec2 q = vec2(dot(w - c, v), dot(w - c, vec2(-v.y, v.x))) / L;       // x along the fish, the nose at +0.8
        float back = clamp(0.8 - q.x, 0.0, 2.2);
        float s = min(spec(0.05 + 0.12 * fi), 1.2);
        q.y += 0.10 * sin(back * 3.1 - ft * (6.0 + 5.0 * sp)) * back * back * 0.45 * (0.7 + 0.5 * s);
        // its shadow on the bottom first
        float body = 0.235 * sqrt(clamp(back * 1.7, 0.0, 1.0)) * (1.0 - smoothstep(0.45, 1.55, back) * 0.90);
        float on = step(-0.76, q.x) * step(q.x, 0.8);
        float shade = (1.0 - smoothstep(body, body + 0.10, abs(q.y + 0.16))) * on;
        col *= 1.0 - 0.45 * shade;
        // fins: a pair behind the gills, and the tail
        vec2 f = vec2(q.x - 0.22 + 0.55 * abs(q.y), abs(q.y) - 0.27);
        float fin = 1.0 - smoothstep(0.8, 1.0, length(f / vec2(0.13, 0.17)));
        float tb = clamp((-0.66 - q.x) / 0.62, 0.0, 1.0);
        float tail = step(q.x, -0.66) * (1.0 - smoothstep(tb * 0.30 + 0.02, tb * 0.30 + 0.06, abs(q.y))) * (1.0 - smoothstep(0.75, 1.0, tb + 0.35 * (0.30 - abs(q.y))));
        vec3 main0 = i == 0 ? uC2 : i == 1 ? vec3(0.95) : i == 2 ? uC1 : i == 3 ? mix(uC2, vec3(1.0), 0.75) : uC3;
        vec3 spot = i == 1 ? uC2 : i == 3 ? uC3 : vec3(0.95);
        float rays = 0.65 + 0.35 * sin(q.y * 70.0);
        col = mix(col, main0 * 0.75 * rays, max(fin, tail) * 0.60);
        float in0 = (1.0 - smoothstep(body - 0.02, body + 0.015, abs(q.y))) * on;
        float patch0 = smoothstep(0.50, 0.58, noise(q * vec2(2.6, 3.4) + fi * 9.0));
        float round0 = sqrt(max(1.0 - pow(q.y / max(body, 0.01), 2.0), 0.0));
        vec3 fc = mix(main0, spot, patch0) * (0.45 + 0.55 * round0) * (0.62 + 0.5 * s + 0.25 * uBeat);
        fc *= 1.0 - 0.25 * step(0.0, sin(q.x * 52.0) * sin(q.y * 52.0)) * step(q.x, 0.45) * round0;     // scales
        float eye = 1.0 - smoothstep(0.018, 0.032, length(vec2(q.x - 0.62, abs(q.y) - 0.115)));
        col = mix(col, mix(fc, vec3(0.02), eye), in0);
    }
    // lily pads on top, each with its notch
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        vec2 c = vec2(i < 2 ? -0.70 : 0.72, 0.0) + vec2(0.13 * sin(fi * 5.0), i == 0 ? 0.33 : i == 1 ? -0.38 : i == 2 ? 0.36 : -0.28) + 0.008 * vec2(sin(t * 0.4 + fi), cos(t * 0.33 + fi));
        vec2 q = rot(fi * 1.7 + 0.05 * sin(t * 0.3 + fi)) * (p - c);
        float R = 0.095 + 0.02 * sin(fi * 3.0);
        float r = length(q), a = atan(q.y, q.x);
        if (r < R && abs(a) > 0.22) {
            float vein = 1.0 - smoothstep(0.0, 0.10, abs(fract(a * 1.9) - 0.5) * r / R);
            col = mix(vec3(0.05, 0.22, 0.10), uC1 * 0.35, 0.35) * (0.7 + 0.5 * r / R + 0.35 * vein) * (0.9 + 0.3 * uBass);
        }
    }
    col += vec3(0.7) * max(ring, 0.0) * 0.12;
    o = vec4(min(mix(prevAt(p), col, 0.6), vec3(1.5)), 1.0);
}
"""

    /** Snow: six-armed flakes no two alike, falling at three depths; the drift along the bottom is the spectrum. */
    private const val SNOW = COMMON + """
// one flake, about 1 across: a sixth of it, folded, with a few side branches that its number decides
float flake(vec2 q, float id) {
    float r = length(q);
    if (r > 0.5) return 0.0;
    float a = atan(q.y, q.x);
    a = abs(mod(a, TAU / 6.0) - TAU / 12.0);
    vec2 k = vec2(cos(a), sin(a)) * r;                             // k.x along an arm's gap; the arm is at 30 degrees
    k = rot(TAU / 12.0) * k;
    k.y = abs(k.y);
    float d = seg(k, vec2(0.0), vec2(0.46, 0.0));
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float x = 0.13 + 0.11 * fi + 0.04 * hash(vec2(id, fi));
        float len = (0.05 + 0.11 * hash(vec2(id, fi + 4.0))) * (1.25 - 0.25 * fi);
        d = min(d, seg(k, vec2(x, 0.0), vec2(x + len * 0.5, len * 0.866)));
    }
    float hx = abs(r * cos(a) - (0.05 + 0.06 * hash(vec2(id, 9.0))));     // the plate in the middle
    return 1.0 - smoothstep(0.006, 0.026, min(d, hx));
}
void main() {
    vec2 p = centred();
    float t = uTime;
    vec3 col = mix(uC1 * 0.24, uC3 * 0.10, smoothstep(-0.45, 0.5, p.y)) * (0.8 + 0.5 * uBass);
    vec3 ice = mix(uC1, vec3(1.0), 0.72);
    // far: dots
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        vec2 g = p * (30.0 - 11.0 * fk) + vec2(0.7 * sin(t * 0.3 + p.y * 3.0 + fk), t * (1.5 + 0.4 * fk));
        vec2 id = floor(g);
        float h = hash(id + 11.0 * fk);
        vec2 off = vec2(hash(id + 2.0), hash(id + 3.0)) * 0.6 + 0.2;
        col += ice * step(0.62, h) * (1.0 - smoothstep(0.03, 0.16, length(fract(g) - off))) * (0.16 + 0.12 * fk + 0.3 * uTreb);
    }
    // near: the flakes themselves, turning as they come
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        float cells = 6.5 - 3.1 * fk;
        vec2 g = p * cells + vec2(0.35 * sin(t * 0.25 + fk * 2.0) + 3.0 * fk, t * (0.42 + 0.06 * fk));
        g.y += 37.0 * hash(vec2(floor(g.x), 4.0 + fk));              // each column its own, or they fall in rows
        vec2 id = floor(g);
        float n = id.x * 17.0 + mod(id.y, 251.0) + 91.0 * fk;
        float h = hash(vec2(n, 1.0));
        if (h < 0.42) continue;
        vec2 off = 0.5 + (vec2(hash(vec2(n, 2.0)), hash(vec2(n, 3.0))) - 0.5) * 0.36;
        vec2 q = rot(t * (h - 0.7) * 1.4 + h * 20.0) * (fract(g) - off) / (0.46 + 0.16 * h);
        float s = spec(hash(vec2(n, 5.0)) * 0.8);
        col += mix(ice, mix(uC2, uC3, h), 0.25) * flake(q, n) * (0.22 + 0.75 * s + 0.35 * uBeat);
    }
    // the drift
    float x = abs(p.x) / 0.9;
    float bank = -0.43 + 0.035 * sin(p.x * 4.0 + 1.0) + 0.10 * spec(x * 0.9) * (0.6 + 0.4 * uBass) + 0.010 * noise(vec2(p.x * 30.0, 1.0));
    float in0 = smoothstep(0.004, -0.004, p.y - bank);
    float glit = step(0.985, hash(floor(p * 190.0))) * (0.5 + 0.5 * sin(t * 3.0 + hash(floor(p * 190.0) + 3.0) * 60.0));
    vec3 snow = mix(ice * 0.62, uC1 * 0.20, clamp((bank - p.y) * 5.0, 0.0, 1.0)) + vec3(0.6) * glit;
    snow += mix(uC2, vec3(1.0), 0.4) * exp((p.y - bank) * 70.0) * (0.15 + 0.5 * uBeat);
    col = mix(col, snow, in0);
    o = vec4(min(mix(prevAt(p), col, 0.5), vec3(1.5)), 1.0);
}
"""

    /** Critters: little pixel creatures nobody drew, hopping each to its own band; every sixteen seconds a new family. */
    private const val CRITTERS = COMMON + """
void main() {
    vec2 p = centred();
    const float COLS = 9.0, ROWS = 5.0;
    vec2 g = vec2(p.x / 0.19, p.y / 0.19) + vec2(COLS, ROWS) * 0.5;
    vec2 id = floor(g);
    vec3 col = vec3(0.0);
    vec2 back = abs(fract(p * 20.0) - 0.5);
    col += uC1 * 0.035 * (1.0 - smoothstep(0.02, 0.08, 0.5 - max(back.x, back.y)));
    float family = mod(floor(uTime / 16.0), 997.0);
    if (id.x >= 0.0 && id.x < COLS && id.y >= 0.0 && id.y < ROWS) {
        float me = id.x + id.y * COLS;
        float s = min(spec((abs(id.x - 4.0) + 0.5) / 5.0 * 0.6 + 0.30 * id.y / ROWS), 1.2);
        float hop = floor(s * 3.2 + 0.2) / 13.0;                       // whole pixels, like everything here
        vec2 f = fract(g);
        f.y -= hop * 0.95 - 0.02;
        vec2 px = floor((f - vec2(0.5, 0.08)) * 13.0);                  // 13 to the cell; px.x is mirrored next
        vec2 in1 = fract((f - vec2(0.5, 0.08)) * 13.0);
        float mx = px.x < 0.0 ? -px.x - 1.0 : px.x;
        float kind = id.y + 10.0 * mod(id.x, 2.0) + family * 31.0;       // neighbours differ, the pattern repeats
        float on = 0.0, eye = 0.0;
        if (mx < 5.0 && px.y >= 0.0 && px.y < 8.0) {
            // likelier near the middle, so it holds together as a body
            float want = 0.98 - 0.13 * mx - 0.07 * abs(px.y - 4.0);
            on = step(hash(vec2(mx + 8.0 * px.y, kind)), want);
            if (mx < 2.0 && px.y > 1.0 && px.y < 6.0) on = 1.0;
            if (px.y > 6.0) on = step(0.5, hash(vec2(mx, kind + 3.0))) * step(0.5, mx);       // ears, horns, feelers
            // the legs step on the beat
            float foot = mod(floor(uTime * 2.0) + id.x, 2.0);
            if (px.y < 1.0) on = step(0.5, mod(mx + foot, 2.0)) * step(mx, 3.5);
            float ex = 1.0 + step(0.6, hash(vec2(kind, 5.0)));
            eye = step(abs(mx - ex), 0.5) * step(abs(px.y - 4.0), 0.5);
            float blink = step(0.965, hash(vec2(me, mod(floor(uTime * 5.0), 997.0))));
            eye *= 1.0 - blink;
        }
        vec3 tint = mod(id.y, 3.0) < 0.5 ? uC1 : mod(id.y, 3.0) < 1.5 ? uC2 : uC3;
        float cell = smoothstep(0.0, 0.10, min(min(in1.x, 1.0 - in1.x), min(in1.y, 1.0 - in1.y)));
        col = mix(col, tint * (0.42 + 0.65 * s) * (0.55 + 0.45 * cell) * (0.9 + 0.35 * uBeat), on);
        col = mix(col, vec3(1.0) * (0.75 + 0.25 * cell), eye);
    }
    // the tube it is all on: glow from the last frame, and scan lines
    vec3 prev = (prevAt(p + vec2(0.003, 0.0)) + prevAt(p - vec2(0.003, 0.0)) + prevAt(p + vec2(0.0, 0.003))) / 3.0;
    col = max(col, decay(prev, 0.88));
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Eyes: a wall of them, all watching the same thing go by; pupils widen with the bass, and somebody always blinks. */
    private const val EYES = COMMON + """
void main() {
    vec2 p = centred();
    vec2 g = p * vec2(4.1, 6.6) + vec2(0.5, 0.5);
    float row = floor(g.y);
    g.x += 0.5 * mod(row, 2.0);
    vec2 id = vec2(floor(g.x), row);
    vec2 q = (fract(g) - 0.5) / vec2(4.1, 6.6) / 0.105;                // about -1.15..1.15 across an eye
    float h = hash(id + 3.0);
    float s = min(spec(h * 0.8), 1.2);
    // what they watch: it jumps, the way eyes do, and they are not all as quick
    float beatNo = uTime * 0.75 + 0.10 * h;
    float k = floor(beatNo), m = smoothstep(0.0, 0.16, fract(beatNo));
    vec2 g0 = vec2(hash(vec2(mod(k, 997.0), 1.0)) - 0.5, hash(vec2(mod(k, 997.0), 2.0)) - 0.5) * vec2(1.7, 0.9);
    vec2 g1 = vec2(hash(vec2(mod(k + 1.0, 997.0), 1.0)) - 0.5, hash(vec2(mod(k + 1.0, 997.0), 2.0)) - 0.5) * vec2(1.7, 0.9);
    vec2 aim = mix(g0, g1, m);
    vec2 c = vec2((id.x + 0.5 - 0.5 * mod(row, 2.0) - 0.5) / 4.1, row / 6.6);
    vec2 look = (aim - c) / (0.45 + length(aim - c)) * vec2(0.40, 0.20);
    // the lids: two arcs, opened by the band and shut by a blink
    float bl = fract(uTime * (0.13 + 0.12 * h) + h * 7.0);
    float blink = smoothstep(0.0, 0.012, bl) * (1.0 - smoothstep(0.020, 0.045, bl));
    float open = (0.50 + 0.16 * s + 0.10 * uBeat) * (1.0 - blink) + 0.015;
    float arc = max(1.0 - q.x * q.x, 0.0);
    float up = q.y - open * arc, dn = -q.y - open * 0.78 * arc;
    float lid = max(up, dn);
    vec3 skin = mix(uC1, uC3, smoothstep(0.3, 0.7, noise(p * 1.7 + uTime * 0.05))) * (0.17 + 0.12 * uBass);
    // folds above, and a soft swell of light
    vec3 col = skin * (0.75 + 0.55 * exp(-abs(up - 0.13) * 16.0) - 0.5 * exp(-abs(up - 0.06) * 30.0));
    if (lid < 0.0) {
        float ball = 1.0 - 0.45 * dot(q, q) * 0.8;
        col = vec3(0.90, 0.88, 0.86) * ball * (0.78 + 0.25 * s);
        col = mix(col, vec3(0.75, 0.12, 0.10), 0.35 * smoothstep(0.55, 1.05, abs(q.x)) * noise(vec2(q.x * 6.0, q.y * 40.0) + h * 30.0));
        vec2 e = q - look;
        float r = length(e);
        const float IR = 0.385;
        if (r < IR) {
            float a = atan(e.y, e.x);
            float fib = noise(vec2(cos(a), sin(a)) * 9.0 + r * 3.0 + h * 20.0) * 0.6 + noise(vec2(cos(a), sin(a)) * 24.0 + h * 9.0) * 0.4;
            float pick = hash(id + 8.0);
            vec3 tint = pick < 0.36 ? uC1 : pick < 0.72 ? uC2 : uC3;
            float pup = 0.12 + 0.10 * uBass + 0.05 * s;
            col = tint * (0.35 + 1.0 * fib) * (0.65 + 0.5 * s);
            col += mix(tint, vec3(1.0), 0.5) * exp(-abs(r - pup - 0.02) * 22.0) * 0.35;
            col *= 1.0 - 0.75 * smoothstep(IR - 0.09, IR, r);
            col *= smoothstep(pup - 0.012, pup + 0.012, r);
        }
        col += vec3(0.95) * (1.0 - smoothstep(0.045, 0.075, length(e - vec2(-0.12, 0.14))));      // the window it all happens by
        col *= 0.35 + 0.65 * smoothstep(0.0, 0.20, -up);              // the upper lid's shadow
    }
    col = mix(col, vec3(0.012), (1.0 - smoothstep(0.012, 0.045, abs(lid))) * step(abs(q.x), 1.02));
    // lashes on the upper lid
    float lx = q.x * 7.0;
    float lash = (1.0 - smoothstep(0.05, 0.16, abs(fract(lx + 0.35 * up * sign(q.x) * 4.0) - 0.5))) * step(0.0, up) * step(up, 0.15 * arc + 0.02) * step(abs(q.x), 0.94);
    col = mix(col, vec3(0.012), lash);
    o = vec4(min(mix(prevAt(p), col, 0.65), vec3(1.5)), 1.0);
}
"""

    /** Clockwork: a train of brass wheels, every tooth in mesh; the big one carries the cover, each glows with its band. */
    private const val CLOCKWORK = COMMON + """
const float M = 0.0118;                                               // how much radius a tooth is worth
// paints one wheel over col: n teeth, turned by phi
void wheel(inout vec3 col, vec2 p, vec2 c, float n, float phi, float band, vec3 tint) {
    vec2 q = p - c;
    float R = n * M * 0.5;
    float r = length(q);
    if (r > R + 0.022) { col *= 1.0 - 0.35 * exp(-(r - R - 0.022) * 70.0); return; }      // the shadow it throws
    float a = atan(q.y, q.x);
    float tooth = cos(n * (a - phi));
    float edge = R + 0.0052 * smoothstep(-0.45, 0.45, tooth) * 2.0 - 0.0052;
    float in0 = 1.0 - smoothstep(edge - 0.0012, edge + 0.0012, r);
    if (in0 <= 0.0) { col *= 0.75; return; }
    float s = min(spec(band), 1.2);
    // brushed metal: a sheen that stays with the lamp while the wheel turns
    float sheen = pow(abs(cos(a - 0.9)), 10.0) + 0.6 * pow(abs(cos(a + 0.5)), 26.0);
    float brush = 0.85 + 0.15 * noise(vec2(r * 420.0, 3.0));
    vec3 metal = mix(vec3(0.42, 0.33, 0.20), tint, 0.50);
    vec3 m = metal * (0.36 + 0.75 * sheen) * brush;
    // turned grooves by the rim, and the glow of its band between them
    m += tint * (1.0 - smoothstep(0.0, 0.004, abs(r - R + 0.016))) * (0.12 + 1.1 * s) * (0.8 + 0.5 * uBeat);
    vec2 w = rot(phi) * q;
    if (n > 40.0) {
        float fr = R - 0.032;
        if (r < fr) {
            vec2 uv = w / (2.0 * fr) + 0.5;
            m = art(vec2(uv.x, 1.0 - uv.y)) * (0.78 + 0.25 * uBeat) * smoothstep(fr, fr - 0.003, r);
        }
    } else {
        // spokes: cut the holes between them
        float ri = max(R * 0.30, 0.018), ro = R - 0.026;
        float sn = n > 22.0 ? 5.0 : 4.0;
        float wa = atan(w.y, w.x);
        float sd = abs(mod(wa, TAU / sn) - TAU / sn * 0.5) * r;             // 0 on the hole's middle, the spoke at its sides
        float hole = smoothstep(ri, ri + 0.002, r) * smoothstep(ro, ro - 0.002, r) * smoothstep(0.0, 0.002, TAU / sn * 0.5 * r - sd - 0.0085);
        if (hole > 0.5) { col *= 0.80; return; }
    }
    float hub = smoothstep(0.0145, 0.0130, r);
    m = mix(m, vec3(0.75, 0.65, 0.5) * (0.35 + 0.9 * max(dot(q, vec2(-0.6, 0.8)) / 0.014, 0.0)), hub);
    m = mix(m, vec3(0.75, 0.08, 0.16), smoothstep(0.0062, 0.0050, r));            // a ruby
    col = mix(col, m, in0);
}
// where the next wheel's teeth must stand to sit in the last one's gaps
float mesh(float n1, float phi1, float n2, float th) { return th + 3.14159265 - (3.14159265 - n1 * (th - phi1)) / n2; }
vec2 at(vec2 c, float n1, float n2, float th) { return c + (n1 + n2) * M * 0.5 * vec2(cos(th), sin(th)); }
void main() {
    vec2 p = centred();
    // the back plate
    float dots = 1.0 - smoothstep(0.10, 0.18, length(fract(rot(0.785) * p * 26.0) - 0.5));
    vec3 col = mix(uC1, uC3, 0.5) * (0.085 + 0.05 * uBass) * (1.0 - 0.6 * dots);
    float drive = uTime * 0.16;                                       // steady: the music lights a clock, it does not hurry it
    vec2 c0 = vec2(0.0, 0.0);
    float a1 = 0.62, a2 = 2.72, a3 = -0.75, a4 = -2.45, a5 = 0.05, a6 = 3.35, a7 = 1.9, a8 = -1.45;
    float f0 = drive;
    float f1 = mesh(48.0, f0, 20.0, a1); vec2 c1 = at(c0, 48.0, 20.0, a1);
    float f2 = mesh(48.0, f0, 26.0, a2); vec2 c2 = at(c0, 48.0, 26.0, a2);
    float f3 = mesh(48.0, f0, 28.0, a3); vec2 c3 = at(c0, 48.0, 28.0, a3);
    float f4 = mesh(48.0, f0, 18.0, a4); vec2 c4 = at(c0, 48.0, 18.0, a4);
    float f5 = mesh(20.0, f1, 34.0, a5); vec2 c5 = at(c1, 20.0, 34.0, a5);
    float f6 = mesh(26.0, f2, 32.0, a6); vec2 c6 = at(c2, 26.0, 32.0, a6);
    float f7 = mesh(20.0, f1, 14.0, a7); vec2 c7 = at(c1, 20.0, 14.0, a7);
    float f8 = mesh(18.0, f4, 24.0, a8 - 1.3); vec2 c8 = at(c4, 18.0, 24.0, a8 - 1.3);
    float f9 = mesh(28.0, f3, 22.0, 0.15); vec2 c9 = at(c3, 28.0, 22.0, 0.15);
    // back to front. A loop, not ten calls: each call is a copy of the wheel to compile (0.7 s of it on a Tegra X1)
    vec4 w[10];                                                       // centre, teeth, turn
    w[0] = vec4(c5, 34.0, f5);
    w[1] = vec4(c6, 32.0, f6);
    w[2] = vec4(c8, 24.0, f8);
    w[3] = vec4(c9, 22.0, f9);
    w[4] = vec4(c7, 14.0, f7);
    w[5] = vec4(c1, 20.0, f1);
    w[6] = vec4(c2, 26.0, f2);
    w[7] = vec4(c3, 28.0, f3);
    w[8] = vec4(c4, 18.0, f4);
    w[9] = vec4(c0, 48.0, f0);
    for (int i = 0; i < 10; i++) {
        float fi = float(i);
        float k = mod(fi, 3.0);
        vec3 tint = k < 0.5 ? uC1 : k < 1.5 ? uC2 : uC3;
        // the big wheels low, the small ones high: a wheel's band follows its size
        wheel(col, p, w[i].xy, w[i].z, w[i].w, clamp(1.0 - w[i].z / 48.0, 0.03, 0.8), tint);
    }
    o = vec4(min(mix(prevAt(p), col, 0.7), vec3(1.5)), 1.0);
}
"""

    /** Pendulum: twenty-five weights, each a hair quicker than the last; they drift from a line into waves and back every minute. */
    private const val PENDULUM = COMMON + """
void main() {
    vec2 p = centred();
    // the trail falls away behind them, toward a point above the middle
    vec2 vp = vec2(0.0, 0.10);
    vec3 col = decay(prevAt(vp + (p - vp) * 1.0125), 0.965);
    const float N = 25.0, W = 1.56;
    float sp = W / N;
    float k0 = floor((p.x + W * 0.5) / sp);
    vec3 add = vec3(0.0);
    for (int j = -1; j <= 1; j++) {
        float k = k0 + float(j);
        if (k < 0.0 || k > N - 1.0) continue;
        float u = (k + 0.5) / N;
        float s = min(spec(abs(u - 0.5) * 1.8), 1.2);
        // 20 swings a minute for the first, 44 for the last: once a minute they all agree
        float y = 0.29 * cos(TAU * mod(uTime, 60.0) * (20.0 + k) / 60.0);
        vec2 c = vec2(-W * 0.5 + (k + 0.5) * sp, y - 0.04);
        vec3 tint = u < 0.5 ? mix(uC1, uC2, u * 2.0) : mix(uC2, uC3, u * 2.0 - 1.0);
        vec2 q = p - c;
        float R = 0.0135 + 0.0110 * s;
        float d = length(q);
        // the thread it hangs by, only just there
        add += tint * (1.0 - smoothstep(0.0, 0.0016, abs(q.x))) * step(0.0, q.y) * 0.035;
        float ball = 1.0 - smoothstep(R - 0.0015, R + 0.0015, d);
        float lit = 0.55 + 0.45 * clamp(dot(q, vec2(-0.55, 0.83)) / R, -1.0, 1.0);
        vec3 bc = tint * lit * (0.65 + 0.55 * s + 0.35 * uBeat) + vec3(1.0) * exp(-dot(q - R * vec2(-0.32, 0.42), q - R * vec2(-0.32, 0.42)) * 22000.0) * 0.6;
        col = mix(col, bc, ball);
        add += tint * exp(-max(d - R, 0.0) * 75.0) * (0.06 + 0.14 * uBeat) * (1.0 - ball);
    }
    o = vec4(min(max(col, add) + add * 0.25, vec3(1.5)), 1.0);
}
"""

    /** Tape: a cassette with the cover on its label, the reels winding from one side to the other every three minutes. */
    private const val TAPE = COMMON + """
float box(vec2 p, vec2 b, float r) { vec2 d = abs(p) - b + r; return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r; }
void main() {
    vec2 p = centred();
    // what it is playing streams off both ends
    float dir = sign(p.x);
    vec2 b = vec2(0.425, 0.270);
    vec2 from = p - vec2(dir * 0.0065, 0.0);
    vec3 col = abs(from.x) > b.x + 0.001 ? decay(prevAt(from), 0.975) : vec3(0.0);     // the shell itself does not smear
    float ax = abs(p.x) - b.x;
    // the spectrum written on the way out, bass in the middle, like the lines on a voiceprint
    if (ax > 0.0 && ax < 0.010 && abs(p.y) < 0.24) {
        float s = spec(abs(p.y) / 0.24 * 0.9);
        float teeth = 1.0 - smoothstep(0.22, 0.42, abs(fract(p.y * 62.0) - 0.5));
        col = max(col, mix(uC1, uC2, abs(p.y) / 0.24) * teeth * s * (0.45 + 0.7 * s) * (0.75 + 0.6 * uBeat));
    }
    float d = box(p, b, 0.022);
    if (d < 0.0) {
        // the shell
        col = mix(uC1, vec3(0.5), 0.40) * (0.25 + 0.08 * vUv.y) + vec3(0.02) * noise(p * 300.0);
        col += vec3(0.20) * smoothstep(-0.006, -0.001, d) * (0.5 + 0.5 * sign(p.y));
        // the label
        vec2 lp = p - vec2(0.0, 0.045);
        float ld = box(lp, vec2(0.375, 0.178), 0.014);
        if (ld < 0.0) {
            col = vec3(0.90, 0.87, 0.80) * 0.80;
            if (lp.y < 0.098) {
                // the cover, printed right across below the writing
                vec2 uv = vec2(lp.x / 0.75 + 0.5, (lp.y + 0.178) / 0.276 * 0.46 + 0.27);
                col = art(vec2(uv.x, 1.0 - uv.y)) * 0.82;
            } else {
                // the writing: whatever the waveform has to say, in ballpoint, over a ruled line
                float rule = 1.0 - smoothstep(0.0, 0.0016, abs(lp.y - 0.112));
                col = mix(col, uC2 * 0.55, rule * 0.8 * step(abs(lp.x), 0.33));
                float x = lp.x / 0.66 + 0.5;
                float ink = abs(lp.y - 0.136 - 0.017 * wave(x) * step(abs(lp.x), 0.33));
                col = mix(col, vec3(0.06, 0.08, 0.28), (1.0 - smoothstep(0.0012, 0.0030, ink)) * step(abs(lp.x), 0.33));
            }
            // the window with the reels behind it
            vec2 wp = lp - vec2(0.0, -0.030);
            float wd = box(wp, vec2(0.245, 0.072), 0.070);
            if (wd < 0.0) {
                col = vec3(0.018);
                float side = sign(wp.x);
                float play = fract(uTime / 180.0);
                float full = side < 0.0 ? 1.0 - play : play;
                // the tape on a reel is an area, so its radius goes as a square root
                float tr = sqrt(mix(0.052 * 0.052, 0.145 * 0.145, full));
                vec2 q = vec2(abs(wp.x) - 0.165, wp.y);
                q.x *= side;
                float r = length(q);
                float wound = smoothstep(tr + 0.0015, tr - 0.0015, r);
                float gr = 0.5 + 0.5 * sin(r * 1500.0);
                float sheen = pow(abs(cos(atan(q.y, q.x) - 0.9)), 12.0);
                col = mix(col, vec3(0.115, 0.070, 0.045) * (0.8 + 0.35 * gr) + vec3(0.25, 0.19, 0.15) * sheen * (0.5 + 0.8 * uBass), wound);
                if (r < 0.046) {
                    // the hub: six teeth inside, turning as fast as the tape on it asks
                    float turn = -uTime * 0.16 / tr;
                    vec2 k = rot(-turn) * q;
                    float a = atan(k.y, k.x);
                    float teeth = 0.027 - 0.0085 * smoothstep(0.55, 0.8, cos(6.0 * a));
                    col = vec3(0.86) * (0.62 + 0.38 * smoothstep(0.046, 0.040, r));
                    col = mix(col, vec3(0.02), smoothstep(teeth + 0.0012, teeth - 0.0012, r));
                }
                // the marks on the window, lit up to the level
                float mk = (wp.x + 0.075) / 0.150;
                if (mk > 0.0 && mk < 1.0 && abs(wp.y) < 0.030) {
                    float cell = floor(mk * 9.0);
                    float lit = step((cell + 0.5) / 9.0, clamp(0.10 + 0.75 * uBass + 0.25 * uBeat, 0.0, 1.0));
                    float bar = step(abs(fract(mk * 9.0) - 0.5), 0.33);
                    col = mix(col, (cell > 6.5 ? uC2 : uC1) * (0.10 + 1.0 * lit), bar);
                }
                col += vec3(0.05) * smoothstep(0.02, 0.0, abs(wp.y - 0.052 - 0.1 * wp.x));       // a reflection
            }
            col = mix(col, vec3(0.05), (1.0 - smoothstep(0.0, 0.0022, abs(wd))));
        }
        // the thick end, where the heads go in, and five screws
        vec2 tp = p - vec2(0.0, -0.215);
        float slope = 0.265 - 0.12 * (tp.y + 0.055);
        if (abs(tp.x) < slope && tp.y < 0.042) {
            col *= 1.30;
            col = mix(col, vec3(0.012), 1.0 - smoothstep(0.011, 0.013, length(vec2(abs(tp.x) - 0.165, tp.y + 0.012))));
            col = mix(col, vec3(0.012), step(max(abs(abs(tp.x) - 0.085), abs(tp.y + 0.018)), 0.010));
        }
        vec2 sc = vec2(abs(p.x) - 0.402, abs(p.y) - 0.247);
        float sr = length(sc);
        if (sr < 0.0105) col = vec3(0.32) * (0.6 + 0.4 * smoothstep(0.0105, 0.004, sr)) * (1.0 - 0.8 * step(min(abs(sc.x), abs(sc.y)), 0.0016) * step(sr, 0.007));
    } else {
        col += mix(uC1, uC2, step(0.0, p.x)) * exp(-d * 28.0) * 0.05 * uBeat * step(ax, 0.0);
    }
    o = vec4(min(col, vec3(1.5)), 1.0);
}
"""

    /** Life: Conway's, played on a wall of lamps; every beat scatters new cells, and what dies leaves its colour behind. */
    private const val LIFE = COMMON + """
// The board lives in alpha, which the screen pass ignores, as 1 - (alive * 0.5 + tick * 0.25): every other
// preset writes 1, so a switch to this one starts on an empty board. The tick is the clock's last
// parity, kept in every cell: the board moves on only when it differs from the clock's now.
const float CELL = 10.0;
vec2 cellAt(vec2 id) {
    vec2 uv = (id + 0.5) * CELL / uRes;
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) return vec2(0.0);
    float v = 1.0 - texture(uPrev, uv).a;
    float alive = step(0.40, v);
    return vec2(alive, step(0.125, v - 0.5 * alive));
}
void main() {
    vec2 id = floor(gl_FragCoord.xy / CELL);
    vec2 board = floor(uRes / CELL);
    vec2 me = cellAt(id);
    float tick = mod(floor(uTime * 9.0), 2.0);
    float alive = me.x;
    if (abs(tick - me.y) > 0.5) {
        float n = cellAt(id + vec2(-1, -1)).x + cellAt(id + vec2(0, -1)).x + cellAt(id + vec2(1, -1)).x + cellAt(id + vec2(-1, 0)).x
                + cellAt(id + vec2(1, 0)).x + cellAt(id + vec2(-1, 1)).x + cellAt(id + vec2(0, 1)).x + cellAt(id + vec2(1, 1)).x;
        alive = n > 2.5 && n < 3.5 ? 1.0 : n > 1.5 && n < 2.5 ? me.x : 0.0;
        // the music seeds it: a burst somewhere on the beat, and the spectrum along the floor
        float now = mod(floor(uTime * 9.0), 997.0);
        vec2 at = vec2(0.15 + 0.7 * hash(vec2(now, 1.0)), 0.2 + 0.65 * hash(vec2(now, 2.0))) * board;
        float burst = step(length(id - at), 7.0) * step(0.55, uBeat + 0.6 * step(0.93, hash(vec2(now, 3.0))));
        alive = max(alive, burst * step(0.55, hash(id + now)));
        float s = spec(abs((id.x + 0.5) / board.x - 0.5) * 2.0);
        alive = max(alive, step(id.y, 1.5) * step(1.0 - 0.45 * s, hash(id + now + 5.0)));
    }
    vec2 f = fract(gl_FragCoord.xy / CELL) - 0.5;
    float lamp = 1.0 - smoothstep(0.30, 0.46, length(max(abs(f) - 0.20, 0.0)) + 0.20);
    vec2 uv = (id + 0.5) / board;
    vec3 tint = mix(mix(uC1, uC2, uv.x), uC3, 0.55 * noise(id * 0.09 + uTime * 0.15));
    // the trail: each cell keeps its own colour and lets it go, first quickly, then slowly
    vec3 prev = decaySlow(texture(uPrev, vUv).rgb, 0.955);
    float s2 = spec(abs(uv.x - 0.5) * 2.0);
    vec3 col = max(prev, tint * alive * lamp * (0.85 + 0.45 * s2 + 0.45 * uBeat));
    col = max(col, uC1 * lamp * 0.022);
    o = vec4(min(col, vec3(1.5)), 1.0 - (alive * 0.5 + tick * 0.25));
}
"""

    /** Coral: a pattern that grows itself, the way a brain coral or a zebra does: each point copies its neighbours and shuns those further out. */
    private const val CORAL = COMMON + """
// The growth is kept in alpha as 1 - v, like Flame's heat, so a switch to this one starts bare.
float at(vec2 q) { return 1.0 - texture(uPrev, q / aspect() + 0.5).a; }
void main() {
    vec2 p = centred();
    float t = uTime;
    // the reef creeps outward from the middle and turns, so there is always new ground to fill
    vec2 q = rot(0.0012 * sin(t * 0.11)) * p * (0.9985 - 0.0012 * uBass);
    vec2 sway = 0.0009 * vec2(sin(p.y * 7.0 + t * 0.5), cos(p.x * 6.0 - t * 0.4));
    q += sway;
    // finer where the treble is up
    float k = 0.0050 + 0.0022 * noise(p * 2.0 + t * 0.05);
    float near = at(q), far = 0.0;
    vec2 d = rot(hash(vec2(mod(floor(t * 60.0), 61.0), 1.0)) * TAU) * vec2(1.0, 0.0);
    mat2 st = rot(TAU / 8.0);
    float ring = 0.0;
    for (int i = 0; i < 8; i++) {
        ring += at(q + d * k);
        far += at(q + d * k * 2.7);
        d = st * d;
    }
    float inner = (near * 2.0 + ring) / 10.0;
    float outer = far / 8.0;
    float v = near + (inner - outer) * 0.75 + (inner - 0.5) * 0.015;
    // seeds: on bare ground, and wherever the beat lands
    vec2 c = vec2(0.55 * sin(floor(t * 2.0) * 1.7), 0.32 * sin(floor(t * 2.0) * 2.9));
    float seed = step(0.90, noise(p * 60.0 + mod(floor(t * 20.0), 97.0) * 3.0));
    v += seed * (0.5 * (1.0 - smoothstep(0.0, 0.10, length(p - c))) * uBeat + 0.12 * step(outer + inner, 0.05));
    v = clamp(v, 0.0, 1.0);
    // lit as a relief: the slope of the growth against a lamp up and to the left
    float e = 0.0032;
    vec2 g = vec2(at(q + vec2(e, 0.0)) - at(q - vec2(e, 0.0)), at(q + vec2(0.0, e)) - at(q - vec2(0.0, e)));
    float r = length(p);
    float s = spec(clamp(r * 1.1, 0.0, 1.0));
    float body = smoothstep(0.25, 0.75, v);
    float lamp = clamp(0.5 + dot(g, vec2(0.55, -0.75)) * 0.9, 0.0, 1.4);
    vec3 tint = mix(uC1, uC2, smoothstep(0.25, 0.75, noise(p * 1.8 + t * 0.06)));
    vec3 col = mix(uC3 * 0.09, tint * (0.25 + 0.85 * lamp) * (0.65 + 0.85 * s), body);
    col += mix(uC3, vec3(1.0), 0.35) * min(length(g), 1.0) * (0.06 + 0.45 * uBeat * exp(-abs(r - 0.6 * (1.0 - uBeat)) * 7.0));
    o = vec4(min(col, vec3(1.5)), 1.0 - v);
}
"""

    /** Circuit: a board whose traces never stop carrying something; the cover is the chip, and the current is the spectrum. */
    private const val CIRCUIT = COMMON + """
void main() {
    vec2 p = centred();
    const float S = 11.0;
    vec2 g = p * S + vec2(0.5, 0.5);
    vec2 id = floor(g), f = fract(g) - 0.5;
    float h = hash(id + 4.0);
    // each square joins its four sides in two pairs, one way or the other
    float flip = h < 0.5 ? 1.0 : -1.0;
    vec2 q = vec2(f.x * flip, f.y);
    float side = q.x + q.y > 0.0 ? 1.0 : -1.0;
    vec2 c = q - 0.5 * side;                                          // from the corner this trace goes round
    vec2 ac = abs(c);
    // round the corner as a board does it: straight out, a 45, straight in
    float d = abs(max(max(ac.x, ac.y), (ac.x + ac.y) * 0.7071) - 0.5) / S;
    // how far along it is, 0 at a left or right side and 1 at a top or bottom one; squares alternate, so the current runs on
    float along = atan(ac.x, ac.y) / (0.25 * TAU);
    if (mod(id.x + id.y, 2.0) > 0.5) along = 1.0 - along;
    float s = min(spec(clamp(length(id) / S * 1.05, 0.0, 1.0)), 1.2);
    float ph = fract(along - uTime * 0.9);
    float pulse = pow(ph, 7.0) + 0.55 * exp(-pow((ph - 0.5) * 9.0, 2.0)) * step(0.7, hash(id + 8.0));
    float trace = 1.0 - smoothstep(0.0032, 0.0046, d);
    vec3 col = mix(uC1, uC3, 0.6) * (0.065 + 0.02 * noise(p * 40.0));                 // the board
    col = mix(col, mix(uC1, uC2, 0.3) * 0.30 + vec3(0.02), trace);
    vec3 tint = mix(uC2, uC3, step(0.55, hash(id + 6.0)));
    col += tint * pulse * (trace * (0.65 + 1.5 * s) + exp(-d * 110.0) * (0.10 + 0.40 * s)) * (0.8 + 0.6 * uBeat);
    // some squares carry a part: a via, or a little chip with legs
    float part = hash(id + 15.0);
    float fr = length(f);
    if (part > 0.86) {
        vec2 a = abs(f);
        float body = step(max(a.x, a.y * 1.6), 0.30);
        float legs = step(a.y, 0.27) * step(abs(fract(f.x * 8.0) - 0.5), 0.22) * step(a.x, 0.28);
        col = mix(col, vec3(0.30, 0.29, 0.27), legs);
        col = mix(col, vec3(0.022) + tint * 0.05, body);
        float led = 1.0 - smoothstep(0.035, 0.065, length(f - vec2(-0.19, 0.08)));
        col += tint * led * (0.15 + 1.3 * step(0.45, spec(part * 5.0 - 4.2)));
    } else if (part > 0.70) {
        float rg = abs(length(f - vec2(0.32, -0.32)) - 0.075);
        col = mix(col, mix(vec3(0.55, 0.42, 0.18), uC2, 0.3) * 0.55, 1.0 - smoothstep(0.028, 0.042, rg));
    }
    // the chip in the middle, its legs in the traces' current
    vec2 a = abs(p);
    float m = max(a.x, a.y);
    const float B = 0.150;
    if (m < B + 0.034) {
        float lo = a.x > a.y ? p.y : p.x;
        float leg = step(abs(fract(lo * 42.0) - 0.5), 0.24) * step(min(a.x, a.y), B - 0.012);
        float ls = spec((floor(lo * 42.0) + 7.0) / 14.0);
        if (m > B) col = mix(uC1 * 0.05, mix(vec3(0.42, 0.40, 0.36), uC2, 0.25) * (0.35 + 1.0 * ls), leg);
        else {
            col = vec3(0.030) + vec3(0.05) * smoothstep(B - 0.006, B, m);
            float w = B - 0.020;
            if (m < w) col = art(vec2(p.x, -p.y) / (2.0 * w) + 0.5) * (0.80 + 0.30 * uBeat);
            col += uC3 * (1.0 - smoothstep(0.0, 0.0022, abs(m - w))) * (0.25 + 0.9 * uBeat);
        }
    }
    o = vec4(min(mix(prevAt(p), col, 0.6), vec3(1.5)), 1.0);
}
"""

    val PRESETS = listOf(TUNNEL, HORIZON, FLOW, MIRROR, AURORA, RAIN, RIDGE, WARP, PETALS, RIPPLE, SHARDS,
        SCOPE, PLASMA, VINYL, FIREWORKS, CONTOUR, TESLA, WORMHOLE, HARP, LAVA, SPIRO,
        PLANET, FLAME, MOIRE, GLITCH, HELIX, MANDALA, RADAR, SILK, PRISM, JULIA,
        CITY, DISCO, WEENIES, BOUNCE, ECLIPSE, GALAXY, SINGULARITY, STORM, TIDE, JELLY,
        KOI, SNOW, CRITTERS, EYES, CLOCKWORK, PENDULUM, TAPE, LIFE, CORAL, CIRCUIT)

    /**
     * The screen pass: soft tone-map, vignette, dither (the 8-bit feedback buffer bands otherwise).
     * highp, and a dither whose numbers stay small: the first version hashed vUv * 1920x1080 at mediump,
     * which the Tegra runs as 16-bit floats (max 65504), so past a diagonal line the dot product
     * overflowed, sin(inf) gave NaN and that part of the screen was black (2026-10-25, the "half screen").
     * Interleaved gradient noise on gl_FragCoord never leaves single digits.
     */
    const val COMPOSITE = """#version 300 es
precision highp float;
uniform sampler2D uTex;
uniform float uTime, uFade;
in vec2 vUv;
out vec4 o;
void main() {
    vec3 c = texture(uTex, vUv).rgb;
    c = c / (1.0 + c * 0.25);
    vec2 d = vUv - 0.5;
    c *= 1.0 - dot(d, d) * 0.9;
    vec2 fc = gl_FragCoord.xy + 5.588238 * mod(floor(uTime * 60.0), 64.0);
    float n = fract(52.9829189 * fract(dot(fc, vec2(0.06711056, 0.00583715))));
    c += (n - 0.5) / 255.0;
    o = vec4(c * uFade, 1.0);
}
"""
}
