// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import java.util.List;
import java.util.function.Consumer;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MeasureSpec;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.TextView;

final class MenuLayout extends ViewGroup {
    private static final int GOLD = 0xffffb876;
    private static final int WHITE = 0xfff3f7fc;
    private final Paint paint = new Paint();
    private final OrbitBackdrop orbit;
    private final int count;
    private float unit;
    private int left, top;

    MenuLayout(Context context, boolean paused, List<MenuFragment.Action> actions, MenuFragment.Action credits,
               Consumer<Runnable> dispatch) {
        super(context);
        setWillNotDraw(false);
        orbit = paused ? null : new OrbitBackdrop();
        count = actions.size();
        addView(heading("G R E G T E C H™", GOLD));
        addView(heading("ODYSSEY", WHITE));
        for (var action : actions) addView(new Row(context, action, dispatch, false));
        addView(new Row(context, credits, dispatch, true));
    }

    private TextView heading(String title, int color) {
        var text = new TextView(getContext());
        text.setText(title);
        text.setTextStyle(java.awt.Font.BOLD);
        text.setTextColor(color);
        text.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        text.setSingleLine();
        return text;
    }

    // Always reserve seven rows, so the wordmark and first action stay fixed across menus.
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        unit = Math.min(w / 460f, h / 600f);
        left = Math.round(Math.min(w * .094f, 142 * unit));
        top = Math.round((h - 454 * unit) / 2);
        measureText(0, 16, 310, 24);
        measureText(1, 54, 340, 70);
        for (int i = 2; i < count + 2; i++) {
            int inset = Math.round(17 * unit);
            getChildAt(i).setPadding(inset, 0, inset, 0);
            measureText(i, 17, 270, 42);
        }
        measureText(count + 2, 11, 410, 24);
    }

    private void measureText(int index, float size, int width, int height) {
        var text = (TextView) getChildAt(index);
        text.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.round(size * unit));
        text.measure(MeasureSpec.makeMeasureSpec(Math.round(unit * width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.round(unit * height), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        place(0, left, top);
        place(1, left - Math.round(2 * unit), top + Math.round(18 * unit));
        for (int i = 0; i < count; i++) place(i + 2, left, top + Math.round((128 + i * 47) * unit));
        var footer = getChildAt(count + 2);
        place(count + 2, r - l - footer.getMeasuredWidth() - Math.round(14 * unit),
                b - t - footer.getMeasuredHeight() - Math.round(5 * unit));
    }

    private void place(int index, int x, int y) {
        var view = getChildAt(index);
        view.layout(x, y, x + view.getMeasuredWidth(), y + view.getMeasuredHeight());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (w <= 0 || h <= 0) return;
        if (orbit != null) orbit.resize(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (orbit != null) {
            orbit.draw(canvas, paint);
            postInvalidateOnAnimation();
        }
        paint.setColor(0xe006101d);
        canvas.drawRoundRect(left - 6 * unit, top + 122 * unit,
                left + 276 * unit, top + (129 + 47 * count) * unit, 10 * unit, paint);
        float y = top + 99 * unit;
        paint.setColor(0x4cdee8f3);
        canvas.drawRect(left, y, left + 270 * unit, y + Math.max(1, unit), paint);
        paint.setColor(GOLD);
        canvas.drawRect(left, y, left + 52 * unit, y + 2 * unit, paint);
    }

    private static final class Row extends TextView {
        private final boolean footer;
        private final Paint fill = new Paint();

        Row(Context context, MenuFragment.Action action, Consumer<Runnable> dispatch, boolean footer) {
            super(context);
            this.footer = footer;
            setGravity((footer ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            setText(action.label());
            setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
            setSingleLine();
            setTextColor(action.run() == null ? 0x70ffffff : footer ? 0xb0ffffff : WHITE);
            if (action.run() != null) {
                setFocusable(true);
                setOnClickListener(view -> dispatch.accept(action.run()));
            } else setEnabled(false);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean active = isEnabled() && (isHovered() || isFocused() || isPressed());
            if (active) {
                float h = getHeight();
                fill.setColor(isPressed() ? 0x59ffaf62 : 0x30ecf5ff);
                canvas.drawRoundRect(0, 0, getWidth(), h, h * .10f, fill);
                if (!footer) {
                    fill.setColor(GOLD);
                    canvas.drawRoundRect(0, .22f * h, .075f * h, .78f * h, .035f * h, fill);
                }
            }
            super.onDraw(canvas);
        }
    }
}
