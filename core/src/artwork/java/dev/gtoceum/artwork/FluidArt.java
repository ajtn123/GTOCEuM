// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.image.BufferedImage;
import java.util.Locale;

import static dev.gtoceum.artwork.Artwork.blend;
import static dev.gtoceum.artwork.Artwork.hue;
import static java.lang.StrictMath.*;

/** Full-colour atlas strips. GregTech disables the material tint for customStill fluids. */
final class FluidArt {
    static final int FRAMES = 16;
    private static final int SIZE = 32;

    static BufferedImage sprite(String key) {
        boolean flowing = key.endsWith("_flowing") || key.endsWith("_flow");
        String id = key.substring(key.lastIndexOf('/') + 1)
                .replaceFirst("^fluid[_.]", "").replaceFirst("_(flowing|flow|still)$", "");
        var liquid = Liquid.valueOf(id.toUpperCase(Locale.ROOT));
        var image = new BufferedImage(SIZE, SIZE * FRAMES, BufferedImage.TYPE_INT_ARGB);
        for (int frame = 0; frame < FRAMES; frame++) {
            double t = (double) frame / FRAMES;
            for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
                double u = (x + .5) / SIZE, v = (y + .5) / SIZE;
                // The flowing sprite is cropped on block sides. Stretch highlights down the current.
                if (flowing) {
                    // The warp vanishes on the half-tile cuts, keeping the cropped edges aligned.
                    u = u * 2 + .042 * wave(v - t) + .052 * wave(u) * wave(2 * v - t);
                    v -= t;
                }
                int rgb = liquid.surface(u, v, t, flowing);
                image.setRGB(x, frame * SIZE + y, 0xff000000 | rgb);
            }
            liquid.details(image, frame, t, flowing);
        }
        return image;
    }

    // One tile and one animation loop both span [0, 1). Integer frequencies wrap on all three axes.
    private static double wave(double phase) {
        return sin(TAU * phase);
    }

    private static double line(double phase, double width) {
        return max(0, 1 - abs(phase - rint(phase)) / width);
    }

    /** A drifting, periodically repeated field of grains. The two nearest centres define a facet edge. */
    private record Grain(double radius, double edge) {
        static Grain at(double x, double y, double t) {
            double first = 9, second = 9;
            for (int j = (int) floor(y) - 1; j <= (int) floor(y) + 1; j++) {
                for (int i = (int) floor(x) - 1; i <= (int) floor(x) + 1; i++) {
                    // The same four-by-four set of centres continues past the edges of the sprite.
                    double phase = ((i & 3) * 11 + (j & 3) * 5 + (i & 3) * (j & 3) * 3) / 17.0;
                    double dx = x - i - .5 - .32 * wave(t + phase);
                    double dy = y - j - .5 - .31 * wave(phase * 3 - t);
                    double r = dx * dx + dy * dy;
                    if (r < first) {
                        second = first;
                        first = r;
                    } else second = min(second, r);
                }
            }
            return new Grain(sqrt(first), max(0, 1 - (sqrt(second) - sqrt(first)) * 5));
        }
    }

    private enum Liquid {
        BLAZING_PYROTHEUM(0x911338, 0xd62e1f, 0xff6f14, 0xffbc27, 0xfff7aa),
        GELID_CRYOTHEUM(0x18569c, 0x2798cc, 0x39d8e4, 0x9df5ef, 0xf0fffe),
        CRYO_FUEL(0x171b72, 0x2552bd, 0x438ef1, 0x82d5ff, 0xd1fff8),
        HOOTCH(0x78381a, 0x9f511e, 0xcb7b2a, 0xf2b754, 0xffedaf),
        FIRE_WATER(0x742139, 0xb22d2e, 0xec5333, 0xff9050, 0xffe899),
        DEW_OF_THE_VOID(0x180f39, 0x381863, 0x673199, 0xb561e9, 0xf1c7ff),
        NUTRIENT_DISTILLATION(0x34421e, 0x53622c, 0x788835, 0xb2b74d, 0xe2e884),
        XP_JUICE(0x0a5927, 0x1c8d2a, 0x64d432, 0xb8ef35, 0xf6ff84),
        VAPOR_OF_LEVITY(0x7c78ab, 0xaba0d0, 0xcabee6, 0xe4e5fc, 0xfffaff),
        LIQUID_SUNSHINE(0xea6a18, 0xfaa629, 0xffda46, 0xffeb83, 0xffffd0),
        CLOUD_SEED(0x53749b, 0x759bc0, 0x9fbdd2, 0xc2dce4, 0xeaf8fa),
        CLOUD_SEED_CONCENTRATED(0x1b2247, 0x34436a, 0x54618b, 0x8995c7, 0xd6e7ff),

        CHAOS(0x09071a, 0x20102e, 0x52205c, 0xb438af, 0xff81df),
        CHAOS_INFINITY_ALLOY(0x140f24, 0x3d2041, 0x812f6e, 0xd96284, 0xffba76),
        COSMIC_NEUTRONIUM(0x080e20, 0x142345, 0x29446b, 0x5e91b9, 0xcaf7ff),
        DIMENSION_ALLYSHIFTED_SUPER_FLUID(0x193264, 0x313480, 0x534fac, 0x877ae7, 0xffc6fa),
        DIMENSIONALLYTRANSCENDENTRESIDUE(0x240f31, 0x49335a, 0x895663, 0xd88454, 0xffcf7a),
        ETERNITY(0x203892, 0x4864d4, 0x74abfd, 0xbde6ff, 0xf6ffff),
        INFINITY(0x29145c, 0x454985, 0x9a7bd4, 0xf298ef, 0xfff1fc),
        LIQUID_STARLIGHT(0x286997, 0x38a9d1, 0x78d9f8, 0xcff7ff, 0xfaedff),
        MAGMATTER(0x3e0539, 0x891550, 0xed2552, 0xff7058, 0xffcc81),
        MAGNETOHYDRODYNAMICALLY_CONSTRAINED_STAR_MATTER(0x510e24, 0xac262b, 0xed5b23, 0xffb832, 0xfffbaa),
        PRIMORDIALMATTER(0x230e42, 0x51286e, 0x9a427e, 0xe486a5, 0xfad9ba),
        RAW_STAR_MATTER_PLASMA(0xc6401d, 0xf58712, 0xffc527, 0xffeb73, 0xffffcb),
        SPACETIME(0x1b1248, 0x40288b, 0x7443d0, 0xa06bff, 0xf2bbff),
        SPACETIME_CONTINUUM(0x071343, 0x163986, 0x1779b7, 0x38cccd, 0x90fff0),
        SPATIALFLUID(0x053653, 0x0c657a, 0x23acb3, 0x47e9d6, 0xc0fff6),
        STABLE_BARYONIC_MATTER(0x75394d, 0xac5b65, 0xd9987e, 0xffd698, 0xfff8dc),
        STARLIGHT(0x241358, 0x413385, 0x5a65c0, 0x9aabf4, 0xfff4d1),
        TEMPORALFLUID(0x6c2c28, 0xad5529, 0xef9c36, 0xffde6b, 0xfff5b5),
        TRANSCENDING_MATTER(0x844b86, 0xd08da9, 0xffce9c, 0xffefc4, 0xfffffa);

        private final int[] tones = new int[9];
        private final int seed = Artwork.mix(name().hashCode());

        Liquid(int deep, int shade, int body, int light, int flare) {
            tones[0] = deep;
            tones[2] = shade;
            tones[4] = body;
            tones[6] = light;
            tones[8] = flare;
            for (int i = 1; i < 8; i += 2) tones[i] = blend(tones[i - 1], tones[i + 1], .5);
        }

        private int band(double value) {
            return tones[clamp(round(value * 8), 0, 8)];
        }

        private int surface(double u, double v, double t, boolean flowing) {
            // Each liquid has its own wave front. A source and its flowing form stay in phase.
            double phase = (seed & 255) / 256.0;
            double x = u + .068 * wave(v + t + phase) + .028 * wave(2 * u + 3 * v - t);
            double y = v + .073 * wave(u - t) - .037 * wave(2 * v - 3 * u + t + phase);
            double swell = .23 * wave(x + 2 * y - t) + .13 * wave(3 * x - y + t)
                    + .055 * wave(4 * x + 5 * y - t);
            double ribbon = flowing ? x * 3 + .08 * wave(2 * v) : y * 3 + .15 * wave(u + v + t);
            return switch (this) {
                case BLAZING_PYROTHEUM, GELID_CRYOTHEUM, CLOUD_SEED, CLOUD_SEED_CONCENTRATED,
                     DIMENSIONALLYTRANSCENDENTRESIDUE, RAW_STAR_MATTER_PLASMA, PRIMORDIALMATTER ->
                        grains(u, v, x, y, swell, t);
                case CRYO_FUEL -> band(.38 + .6 * swell + .46 * line(ribbon, .16) + .22 * line(2 * ribbon + .23, .18));
                case HOOTCH -> band(.44 + .65 * swell + .18 * line(ribbon - t, .21));
                case FIRE_WATER -> {
                    double flame = wave(2 * u + .27 * wave(u + v + t) + .12 * wave(3 * v + t));
                    yield band(.43 + .22 * flame + .72 * swell + .23 * line(x + y + t + .25 * flame, .2));
                }
                case DEW_OF_THE_VOID -> band(.29 + .72 * swell + .17 * line(3 * x - y - t, .28));
                case NUTRIENT_DISTILLATION -> band(.42 + .57 * swell + .11 * wave(5 * x - 4 * y + t));
                case XP_JUICE -> band(.43 + .72 * swell + .14 * wave(3 * x + 4 * y - t));
                case VAPOR_OF_LEVITY -> band(.48 + .16 * wave(ribbon) + .08 * wave(2 * ribbon + t)
                        + .33 * line(ribbon - .16, .13) + .3 * swell);
                case LIQUID_SUNSHINE -> band(.5 + .8 * swell + .23 * line(ribbon + t, .18));
                case CHAOS -> {
                    double arc = x + 2 * y + .13 * wave(5 * x + 3 * y + t);
                    yield band(.11 + .25 * abs(wave(2 * x - y + t)) + .68 * line(arc, .12) + .38 * swell);
                }
                case CHAOS_INFINITY_ALLOY -> {
                    double twist = 2 * x + y + .21 * wave(u - v + t);
                    int core = band(.28 + .68 * swell + .21 * line(twist + .21, .15));
                    yield blend(core, hue(x - y + t, .62, 1), .85 * line(twist, .22));
                }
                case COSMIC_NEUTRONIUM -> band(.28 + .48 * swell + .32 * line(x + y, .28)
                        + .1 * wave(6 * x - 2 * y - t));
                case DIMENSION_ALLYSHIFTED_SUPER_FLUID -> {
                    // Adjacent horizontal bands split a refracted ray into cyan and magenta.
                    double skew = floor(3 * wave(rint(v * 8) / 8 + t)) / 16;
                    double ray = 2 * u + v - t + skew;
                    int base = band(.36 + .62 * swell + .4 * line(ray + .12, .12));
                    yield blend(base, 0x59ffed, line(ray - .09, .12));
                }
                case ETERNITY -> band(.5 + .62 * swell + .35 * line(2 * x + y, .14)
                        + .32 * line(2 * x - y, .11));
                case INFINITY -> {
                    double stream = y + .12 * wave(x + t) - t;
                    int prism = hue(stream, .66, .79 + .16 * wave(x - y));
                    yield blend(prism, 0xfff5fe, .22 + .6 * line(3 * stream - x, .23));
                }
                case LIQUID_STARLIGHT -> band(.5 + .74 * swell + .34 * line(3 * y + .16 * wave(2 * x + t), .15));
                case MAGMATTER -> band(.32 + .71 * swell + .52 * line(5 * x + .27 * wave(y - t), .21));
                case MAGNETOHYDRODYNAMICALLY_CONSTRAINED_STAR_MATTER -> {
                    double coil = 4 * v + u - t + .29 * wave(x - t);
                    yield band(.26 + .38 * swell + .3 * wave(coil) + .47 * line(coil - .18, .21));
                }
                case SPACETIME -> {
                    double grid = min(abs(wave(2 * x)), abs(wave(2 * y)));
                    yield band(.28 + .54 * swell + .43 * max(0, 1 - 2.6 * grid));
                }
                case SPACETIME_CONTINUUM -> {
                    double lens = 1.45 * wave(u + t) + 1.43 * wave(v - t);
                    yield band(.27 + .36 * swell + .61 * line(lens + t, .24));
                }
                case SPATIALFLUID -> {
                    double a = 2 * u + 2 * v - t, b = 2 * u - 2 * v;
                    yield band(.28 + .12 * signum(wave(a)) + .11 * signum(wave(b)) + .28 * swell
                            + .45 * max(line(a, .11), line(b, .11)));
                }
                case STABLE_BARYONIC_MATTER -> band(.33 + .34 * swell + .22 * wave(2 * u + v + t)
                        + .12 * wave(3 * v - t));
                case STARLIGHT -> band(.31 + .6 * swell + .25 * line(2 * x - y + t, .36));
                case TEMPORALFLUID -> {
                    double dial = y * 2 + x - t;
                    yield band(.33 + .49 * swell + .36 * line(dial, .12)
                            + .72 * line(dial - .2, .15) * line(8 * u, .4));
                }
                case TRANSCENDING_MATTER -> band(.56 + .64 * swell + .36 * line(x + 2 * y + t, .2)
                        + .3 * line(x - 2 * y, .24));
            };
        }

        private int grains(double u, double v, double x, double y, double swell, double t) {
            // Flat ice faces and rounded droplets use the same moving centres with different refraction.
            boolean ice = this == GELID_CRYOTHEUM;
            Grain grain = Grain.at(4 * (ice ? u : x), 4 * (ice ? v : y), t);
            double r = grain.radius, edge = grain.edge;
            return band(switch (this) {
                case BLAZING_PYROTHEUM -> .28 + .49 * r + .41 * edge + .68 * swell;
                case GELID_CRYOTHEUM -> .29 + .39 * r + .4 * edge + .36 * swell
                        + .07 * signum(wave(3 * u + 2 * v + t));
                case CLOUD_SEED -> .74 - .57 * r + .5 * swell + .11 * wave(x + 3 * y);
                case CLOUD_SEED_CONCENTRATED -> .59 - .64 * r + .43 * swell
                        + edge * (.15 + .64 * line(u - v - t, .17));
                case DIMENSIONALLYTRANSCENDENTRESIDUE -> .18 + .6 * swell + .48 * r + .36 * edge;
                case RAW_STAR_MATTER_PLASMA -> .76 - .58 * r + .69 * swell + .31 * edge;
                case PRIMORDIALMATTER -> .2 + .66 * swell + .4 * r + .31 * line(r - .27, .12);
                default -> throw new AssertionError(this);
            });
        }

        /** Pixel highlights and suspended objects wrap onto the opposite edge, within this frame. */
        private void details(BufferedImage strip, int frame, double t, boolean flowing) {
            int count = switch (this) {
                case HOOTCH, XP_JUICE, NUTRIENT_DISTILLATION -> 10;
                case DEW_OF_THE_VOID, STABLE_BARYONIC_MATTER -> 5;
                case COSMIC_NEUTRONIUM, STARLIGHT -> 23;
                case CHAOS, SPACETIME, SPATIALFLUID, TEMPORALFLUID, MAGMATTER,
                     BLAZING_PYROTHEUM, RAW_STAR_MATTER_PLASMA -> 14;
                default -> 7;
            };
            // Keep one large droplet or baryon visible inside a cropped bucket.
            int startX = count == 5 ? 15 : (seed >> 6 & 31);
            int startY = count == 5 ? 14 : (seed >> 11 & 31);
            for (int i = 0; i < count; i++) {
                double a = t + i * .38 + (seed & 63) / 64.0;
                int x = (int) round(startX + i * 13 + 1.27 * wave(a));
                int y = (int) round(startY + i * 7 + (i % 4) * 3 + 1.56 * wave(a + .21));
                if (flowing) y += frame * SIZE / FRAMES;
                double glint = .5 + .5 * wave(a);
                switch (this) {
                    case HOOTCH, DEW_OF_THE_VOID, XP_JUICE -> {
                        int radius = this == DEW_OF_THE_VOID ? 3 - i % 3 : i % 2 + 1;
                        for (int j = -radius; j <= radius; j++) for (int k = -radius; k <= radius; k++) {
                            double distance = sqrt(k * k + j * j);
                            if (distance > radius + .3) continue;
                            double value = distance > radius - .58 ? .23 - .14 * j / radius
                                    : .65 + .21 * glint + .14 * j / radius;
                            pixel(strip, frame, x + k, y + j, band(value));
                        }
                        pixel(strip, frame, x - radius + 1, y - radius / 2, tones[8]);
                        if (radius == 3) pixel(strip, frame, x - 1, y - 2, 0xfff0ff);
                        if (this == XP_JUICE && radius == 2 && glint > .55) {
                            pixel(strip, frame, x, y, 0xf9ffbe);
                            pixel(strip, frame, x + 1, y, tones[8]);
                            pixel(strip, frame, x, y + 1, tones[8]);
                            pixel(strip, frame, x, y - 1, tones[8]);
                        }
                    }
                    case NUTRIENT_DISTILLATION -> {
                        int dx = (i & 1) == 0 ? 1 : -1;
                        pixel(strip, frame, x, y, tones[1]);
                        pixel(strip, frame, x + dx, y, tones[6]);
                        pixel(strip, frame, x, y + 1, tones[7]);
                        pixel(strip, frame, x + dx, y + 1, tones[8]);
                        pixel(strip, frame, x + dx * 2, y + 2, tones[2]);
                    }
                    case STABLE_BARYONIC_MATTER -> {
                        for (int k = 0; k < 3; k++) {
                            double p = k / 3.0 + a;
                            int q = x + (int) round(1.6 * wave(p)), r = y + (int) round(1.6 * wave(p + .25));
                            pixel(strip, frame, q, r, tones[8]);
                            pixel(strip, frame, q + 1, r, tones[6]);
                            pixel(strip, frame, q, r + 1, tones[5]);
                            pixel(strip, frame, q + 1, r + 1, tones[1]);
                        }
                    }
                    default -> {
                        if (glint < .1) continue;
                        pixel(strip, frame, x, y, band(.52 + glint * .52));
                        if (glint > .75 && (i < 6 || this == STARLIGHT)) {
                            pixel(strip, frame, x + 1, y, tones[6]);
                            pixel(strip, frame, x - 1, y, tones[6]);
                            pixel(strip, frame, x, y - 1, tones[7]);
                            pixel(strip, frame, x, y + 1, tones[7]);
                        }
                    }
                }
            }
        }

        private static void pixel(BufferedImage strip, int frame, int x, int y, int rgb) {
            strip.setRGB(floorMod(x, SIZE), frame * SIZE + floorMod(y, SIZE), 0xff000000 | rgb);
        }
    }
}
