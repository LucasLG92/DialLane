package es.sintonia.inicio;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.AbsListView;
import android.widget.AbsSeekBar;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** Accepts pulls from the header and from dashboard surfaces without their own drag gesture. */
final class PanelSwipeLayout extends LinearLayout {
    private final Runnable action;
    private final boolean opening;
    private final int header, distance, slop;
    private float startX, startY;
    private boolean armed, claimed, cancelled;

    PanelSwipeLayout(Context context, boolean opening, Runnable action) {
        super(context);
        this.action = action;
        this.opening = opening;
        float density = getResources().getDisplayMetrics().density;
        header = Math.round(72 * density);
        distance = Math.round(44 * density);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    private boolean childUsesDrag(View view, float x, float y) {
        if (view instanceof AbsListView || view instanceof HorizontalScrollView
                || view instanceof AbsSeekBar || view instanceof EditText) return true;
        if (view instanceof ScrollView && (opening || view.canScrollVertically(1) || view.canScrollVertically(-1)))
            return true;
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            float localX = x + group.getScrollX() - child.getX();
            float localY = y + group.getScrollY() - child.getY();
            if (child.getVisibility() == VISIBLE && localX >= 0 && localX < child.getWidth()
                    && localY >= 0 && localY < child.getHeight()) return childUsesDrag(child, localX, localY);
        }
        return false;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int type = event.getActionMasked();
        if (type == MotionEvent.ACTION_DOWN) {
            startX = event.getX();
            startY = event.getY();
            boolean edge = opening ? startY <= getPaddingTop() + header : startY >= getHeight() - slop * 2;
            armed = startY >= getPaddingTop() && (edge || !childUsesDrag(this, startX, startY));
            claimed = false;
            cancelled = false;
        } else if (type == MotionEvent.ACTION_POINTER_DOWN || type == MotionEvent.ACTION_CANCEL) {
            armed = false;
            cancelled = true;
        }
        float dx = Math.abs(event.getX() - startX);
        float dy = (opening ? 1 : -1) * (event.getY() - startY);
        if (armed && (type == MotionEvent.ACTION_MOVE || type == MotionEvent.ACTION_UP)) {
            if ((dx > slop && dx >= Math.abs(dy)) || dy < -slop) armed = false;
            else if (dy >= distance && dy > dx * 1.4f) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                armed = false;
                claimed = true;
            }
        }
        if (claimed) {
            if (type == MotionEvent.ACTION_UP && !cancelled && dy >= distance) action.run();
            return true;
        }
        return super.dispatchTouchEvent(event) || armed;
    }
}
