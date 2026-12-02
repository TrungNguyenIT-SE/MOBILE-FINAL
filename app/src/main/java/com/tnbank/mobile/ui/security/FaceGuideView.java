package com.tnbank.mobile.ui.security;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.tnbank.mobile.R;

/** Visual guide only; face analysis is performed from the CameraX image stream. */
public final class FaceGuideView extends View {
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outside = new Path();

    public FaceGuideView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        shade.setColor(Color.argb(145, 0, 18, 30));
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(dp(3));
        border.setColor(ContextCompat.getColor(context, R.color.tnbank_mint));
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float horizontal = getWidth() * 0.16f;
        float vertical = getHeight() * 0.09f;
        RectF oval = new RectF(horizontal, vertical, getWidth() - horizontal,
                getHeight() - vertical);
        outside.reset();
        outside.setFillType(Path.FillType.EVEN_ODD);
        outside.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        outside.addOval(oval, Path.Direction.CW);
        canvas.drawPath(outside, shade);
        canvas.drawOval(oval, border);
    }

    private float dp(int value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
