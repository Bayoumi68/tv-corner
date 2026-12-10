package tv.corner.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public final class StarField extends View {
    private static final int COUNT = 28;
    private final float[] drift;
    private final Paint paint;
    private final float[] phase;
    private boolean placed;
    private final float[] radius;
    private boolean running;
    private final float[] speed;
    private final Runnable tick;
    private final int[] tone;
    private final float[] x;
    private final float[] y;

    public StarField(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.paint = new Paint();
        this.x = new float[COUNT];
        this.y = new float[COUNT];
        this.speed = new float[COUNT];
        this.drift = new float[COUNT];
        this.radius = new float[COUNT];
        this.phase = new float[COUNT];
        this.tone = new int[COUNT];
        this.tick = new Runnable() {
            @Override
            public void run() {
                if (StarField.this.running) {
                    if (StarField.this.isShown()) {
                        StarField.this.step();
                        StarField.this.invalidate();
                    }
                    StarField.this.postDelayed(this, 110L);
                }
            }
        };
        this.paint.setStyle(Paint.Style.FILL);
    }

    public void setRunning(boolean run) {
        if (this.running == run) {
            return;
        }
        this.running = run;
        removeCallbacks(this.tick);
        if (this.running) {
            post(this.tick);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        int i;
        if (w <= 0 || h <= 0 || this.placed) {
            return;
        }
        this.placed = true;
        float density = getResources().getDisplayMetrics().density;
        for (int i2 = 0; i2 < COUNT; i2++) {
            this.x[i2] = (float) (Math.random() * w);
            this.y[i2] = (float) (Math.random() * h);
            this.speed[i2] = ((((float) Math.random()) * 1.1f) + 0.35f) * density;
            this.drift[i2] = (((float) Math.random()) - 0.5f) * density * 0.35f;
            this.radius[i2] = (i2 % 8 == 0 ? 3.4f : 2.1f) * density;
            this.phase[i2] = (float) (Math.random() * 6.2d);
            int pick = i2 % 5;
            int[] iArr = this.tone;
            if (pick == 0) {
                i = -11616;
            } else {
                i = pick == 1 ? -22338 : pick == 2 ? -4718602 : -722949;
            }
            iArr[i2] = i;
        }
    }

    public void step() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        for (int i = 0; i < COUNT; i++) {
            float[] fArr = this.y;
            fArr[i] = fArr[i] - this.speed[i];
            float[] fArr2 = this.x;
            fArr2[i] = fArr2[i] + this.drift[i];
            float[] fArr3 = this.phase;
            fArr3[i] = fArr3[i] + 0.11f;
            if (this.y[i] < -4.0f) {
                this.y[i] = h + 4;
            }
            if (this.x[i] < -4.0f) {
                this.x[i] = w;
            }
            if (this.x[i] > w + 4) {
                this.x[i] = 0.0f;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int i = 0; i < COUNT; i++) {
            float glow = (((((float) Math.sin(this.phase[i])) * 0.5f) + 0.5f) * 0.55f) + 0.45f;
            this.paint.setColor(this.tone[i]);
            this.paint.setAlpha((int) ((175.0f * glow) + 80.0f));
            canvas.drawCircle(this.x[i], this.y[i], this.radius[i] * ((0.35f * glow) + 0.8f), this.paint);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        setRunning(false);
        super.onDetachedFromWindow();
    }
}
