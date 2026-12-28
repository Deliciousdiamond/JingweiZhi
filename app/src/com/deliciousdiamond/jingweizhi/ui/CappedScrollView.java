package com.deliciousdiamond.jingweizhi.ui;

import android.content.Context;
import android.widget.ScrollView;

/** A ScrollView that wraps short content but caps its own height at a maximum, scrolling beyond it. */
public final class CappedScrollView extends ScrollView {
    private int maxHeight = Integer.MAX_VALUE;

    public CappedScrollView(Context context) {
        super(context);
    }

    public void setMaxHeight(int px) {
        if (px > 0 && px != maxHeight) {
            maxHeight = px;
            requestLayout();
        }
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int cap = Math.min(maxHeight, MeasureSpec.getSize(heightMeasureSpec));
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        if (cap <= 0) cap = maxHeight;
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
    }
}
