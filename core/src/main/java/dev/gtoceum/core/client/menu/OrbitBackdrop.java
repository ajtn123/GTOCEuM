// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import java.util.Random;

import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;

/** A rotating star field and orbital tracks around the night side of a planet. */
final class OrbitBackdrop {
    private final float[] stars = new float[360 * 3];
    private float x, y, radius;
    private RadialGradient planet, flare;

    OrbitBackdrop() {
        var rng = new Random(271828);
        for (int i = 0; i < stars.length; i++) stars[i] = rng.nextFloat();
    }

    void resize(int w, int h) {
        x = .89f * w;
        y = .81f * h;
        radius = Math.min(w * .36f, h * .59f);
        planet = gradient(1.02f, new int[]{0xff020612, 0xff091425, 0xff102742, 0xff326689, 0xffb2ecff, 0x00459bde},
                new float[]{0, .76f, .94f, .973f, .98f, 1});
        flare = gradient(.42f, new int[]{0xfffffcdf, 0xffffc48d, 0x83ff9d56, 0x00ee8544},
                new float[]{0, .055f, .25f, 1});
    }

    private RadialGradient gradient(float factor, int[] colors, float[] stops) {
        return new RadialGradient(0, 0, radius * factor, colors, stops, Shader.TileMode.CLAMP, null);
    }

    void draw(Canvas canvas, Paint paint) {
        canvas.save();
        canvas.translate(x, y);
        float angle = (System.nanoTime() % 720_000_000_000L) / 2_000_000_000f;
        canvas.save();
        canvas.rotate(angle);
        for (int i = 0; i < stars.length; i += 3) {
            float s = stars[i + 2];
            paint.setColor(((int) (70 + 176 * s) << 24) | 0xcbe6ff);
            canvas.drawCircle((stars[i] - .5f) * 4 * radius, (stars[i + 1] - .5f) * 4 * radius,
                    Math.max(.5f, radius * .0036f * s), paint);
        }
        canvas.restore();
        paint.setStroke(true);
        paint.setStrokeWidth(Math.max(1, radius / 680));
        paint.setColor(0x45bce4ff);
        canvas.drawCircle(0, 0, 1.18f * radius, paint);
        canvas.drawCircle(0, 0, 1.46f * radius, paint);
        paint.setStroke(false);
        canvas.save();
        canvas.rotate(2 * angle);
        paint.setColor(0xffffbd78);
        canvas.drawCircle(-1.18f * radius, 0, .012f * radius, paint);
        canvas.restore();
        paint.setColor(0xffffffff);
        paint.setShader(planet);
        canvas.drawCircle(0, 0, radius * 1.02f, paint);
        canvas.translate(-.6f * radius, -.8f * radius);
        paint.setShader(flare);
        canvas.drawCircle(0, 0, .42f * radius, paint);
        paint.setShader(null);
        canvas.restore();
    }
}
