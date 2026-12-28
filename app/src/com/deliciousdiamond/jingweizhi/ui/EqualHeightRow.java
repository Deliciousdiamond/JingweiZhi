package com.deliciousdiamond.jingweizhi.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/** Horizontal row whose visible children all end up as tall as the tallest one. */
public final class EqualHeightRow extends LinearLayout {
    public EqualHeightRow(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setBaselineAligned(false);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Let every child measure its natural content height first (tiles can wrap text).
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);

        int maxChild = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            maxChild = Math.max(maxChild, child.getMeasuredHeight());
        }
        if (maxChild <= 0) return;

        boolean changed = false;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp != null && lp.height != maxChild) {
                lp.height = maxChild;
                changed = true;
            }
        }
        if (changed) {
            int width = getMeasuredWidth();
            int wSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            int hSpec = MeasureSpec.makeMeasureSpec(maxChild + getPaddingTop() + getPaddingBottom(), MeasureSpec.EXACTLY);
            super.onMeasure(wSpec, hSpec);
        }
    }
}
