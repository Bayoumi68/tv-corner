package tv.corner.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public final class StarField extends View {
    private static final int COUNT = 28;
    private final Paint paint = new Paint();
    private final float[] x = new float[COUNT];
    private final float[] y = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final float[] drift = new float[COUNT];
    private final float[] radius = new float[COUNT];
    private final float[] phase = new float[COUNT];
    private final int[] tone = new int[COUNT];
    private boolean running;
    private boolean placed;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (isShown()) {
                step();
                invalidate();
            }
            postDelayed(this, 110);
        }
    };

    public StarField(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setRunning(boolean run) {
        if (running == run) return;
        running = run;
        removeCallbacks(tick);
        if (running) post(tick);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (w <= 0 || h <= 0 || placed) return;
        placed = true;
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < COUNT; i++) {
            x[i] = (float) (Math.random() * w);
            y[i] = (float) (Math.random() * h);
            speed[i] = density * (0.35f + (float) Math.random() * 1.1f);
            drift[i] = density * ((float) Math.random() - 0.5f) * 0.35f;
            radius[i] = density * (i % 8 == 0 ? 3.4f : 2.1f);
            phase[i] = (float) (Math.random() * 6.2);
            int pick = i % 5;
            tone[i] = pick == 0 ? 0xFFFFD2A0 : pick == 1 ? 0xFFFFA8BE : pick == 2 ? 0xFFB7FFF6 : 0xFFF4F7FB;
        }
    }

    private void step() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        for (int i = 0; i < COUNT; i++) {
            y[i] -= speed[i];
            x[i] += drift[i];
            phase[i] += 0.11f;
            if (y[i] < -4) y[i] = h + 4;
            if (x[i] < -4) x[i] = w;
            if (x[i] > w + 4) x[i] = 0;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int i = 0; i < COUNT; i++) {
            float glow = 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(phase[i]));
            paint.setColor(tone[i]);
            paint.setAlpha((int) (80 + 175 * glow));
            canvas.drawCircle(x[i], y[i], radius[i] * (0.8f + 0.35f * glow), paint);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        setRunning(false);
        super.onDetachedFromWindow();
    }
}
