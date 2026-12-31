package net.murat.languages;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays out its children in rows and wraps to the next row; respects right-to-left direction. */
final class FlowLayout extends ViewGroup {

  private final int hGap;
  private final int vGap;

  FlowLayout(Context c, int hGapPx, int vGapPx) {
    super(c);
    this.hGap = hGapPx;
    this.vGap = vGapPx;
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int maxW = View.MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
    int x = 0;
    int y = 0;
    int rowH = 0;
    for (int i = 0; i < getChildCount(); i++) {
      View ch = getChildAt(i);
      if (ch.getVisibility() == View.GONE) {
        continue;
      }
      ch.measure(View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
          View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
      int cw = ch.getMeasuredWidth();
      int chh = ch.getMeasuredHeight();
      if (x > 0 && x + cw > maxW) {
        x = 0;
        y += rowH + vGap;
        rowH = 0;
      }
      x += cw + hGap;
      rowH = Math.max(rowH, chh);
    }
    int h = y + rowH + getPaddingTop() + getPaddingBottom();
    h = Math.max(h, getSuggestedMinimumHeight());
    setMeasuredDimension(View.MeasureSpec.getSize(widthSpec), h);
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    int width = r - l;
    int maxW = width - getPaddingLeft() - getPaddingRight();
    boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    int x = 0;
    int y = 0;
    int rowH = 0;
    for (int i = 0; i < getChildCount(); i++) {
      View ch = getChildAt(i);
      if (ch.getVisibility() == View.GONE) {
        continue;
      }
      int cw = ch.getMeasuredWidth();
      int chh = ch.getMeasuredHeight();
      if (x > 0 && x + cw > maxW) {
        x = 0;
        y += rowH + vGap;
        rowH = 0;
      }
      int left = rtl ? width - getPaddingRight() - x - cw : getPaddingLeft() + x;
      int top = getPaddingTop() + y;
      ch.layout(left, top, left + cw, top + chh);
      x += cw + hGap;
      rowH = Math.max(rowH, chh);
    }
  }
}
