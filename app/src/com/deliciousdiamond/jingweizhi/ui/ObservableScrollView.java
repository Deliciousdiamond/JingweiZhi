package com.deliciousdiamond.jingweizhi.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

/** ScrollView that reports vertical scroll changes so bars and FABs can react. */
public final class ObservableScrollView extends ScrollView {
    public interface OnScrollListener {
        void onScroll(int scrollY);
    }

    private OnScrollListener listener;

    public ObservableScrollView(Context context) {
        super(context);
    }

    public ObservableScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ObservableScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setOnScrollListener(OnScrollListener l) {
        this.listener = l;
    }

    @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        if (listener != null) listener.onScroll(t);
    }
}
