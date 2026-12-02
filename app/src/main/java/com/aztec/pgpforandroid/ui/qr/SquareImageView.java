package com.aztec.pgpforandroid.ui.qr;

import android.content.Context;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatImageView;

/** ImageView whose height equals its width (capped so the QR fits on landscape screens). */
public class SquareImageView extends AppCompatImageView {

    public SquareImageView(Context context) {
        super(context);
    }

    public SquareImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public SquareImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int size = getMeasuredWidth();
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        size = Math.min(size, (int) (screenHeight * 0.75f));
        setMeasuredDimension(getMeasuredWidth(), size);
    }
}
