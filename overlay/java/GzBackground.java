package net.kdt.pojavlaunch.fragments;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import java.util.Random;

/** Dark gradient with slowly rising, rotating blocks. Redraws only while it is on screen. */
final class GzBackground extends Drawable {
    private static final int COUNT = 28;
    private final Paint mBase = new Paint();
    private final Paint mBlock = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[][] mBlocks = new float[COUNT][5];
    private final Runnable mTick = this::invalidateSelf;

    GzBackground() {
        Random random = new Random(7);
        for (float[] block : mBlocks)
            for (int i = 0; i < block.length; i++) block[i] = random.nextFloat();
    }

    @Override
    protected void onBoundsChange(Rect b) {
        mBase.setShader(new LinearGradient(0, 0, b.width() * 0.4f, b.height(),
                new int[]{0xFF38383D, 0xFF121214, 0xFF030303}, null, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        canvas.drawRect(b, mBase);
        float seconds = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f;
        float unit = Math.min(b.width(), b.height());
        for (float[] p : mBlocks) {
            float size = unit * (0.015f + p[2] * 0.06f);
            float travel = (p[1] + seconds * (0.015f + p[3] * 0.04f)) % 1f;
            float x = b.left + p[0] * b.width();
            float y = b.bottom + size - travel * (b.height() + size * 2);
            canvas.save();
            canvas.rotate(p[4] * 360 + seconds * (p[3] - 0.5f) * 50, x, y);
            mBlock.setStyle(Paint.Style.FILL);
            mBlock.setColor(((int) (8 + p[4] * 18) << 24) | 0xFFFFFF);
            canvas.drawRect(x - size / 2, y - size / 2, x + size / 2, y + size / 2, mBlock);
            mBlock.setStyle(Paint.Style.STROKE);
            mBlock.setStrokeWidth(2);
            mBlock.setColor(0x33FFFFFF);
            canvas.drawRect(x - size / 2, y - size / 2, x + size / 2, y + size / 2, mBlock);
            canvas.restore();
        }
        unscheduleSelf(mTick);
        scheduleSelf(mTick, SystemClock.uptimeMillis() + 33);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
