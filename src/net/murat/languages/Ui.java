package net.murat.languages;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Small helpers that build the styled views in code (no XML layouts). */
final class Ui {

  static final int BG = 0xFFF5F5F7;
  static final int CARD = 0xFFFFFFFF;
  static final int TEXT = 0xFF1A1A1A;
  static final int MUTED = 0xFF5F6368;
  static final int PURPLE = 0xFF6A1B9A;
  static final int TEAL = 0xFF00838F;
  static final int GREEN = 0xFF388E3C;
  static final int GREEN_BG = 0xFFE8F5E9;
  static final int RED = 0xFFC62828;
  static final int RED_BG = 0xFFFFEBEE;
  static final int GREY_BTN = 0xFFE5E5EA;
  static final int BORDER = 0xFFC7C7CC;

  private Ui() {
  }

  static int dp(Context c, int v) {
    return Math.round(v * c.getResources().getDisplayMetrics().density);
  }

  /** Rounded rectangle with an optional border (strokeDp 0 means none). */
  static GradientDrawable box(Context c, int fill, int stroke, int strokeDp, int radiusDp) {
    GradientDrawable d = new GradientDrawable();
    d.setShape(GradientDrawable.RECTANGLE);
    d.setColor(fill);
    d.setCornerRadius(dp(c, radiusDp));
    if (strokeDp > 0) {
      d.setStroke(dp(c, strokeDp), stroke);
    }
    return d;
  }

  /** Darker version of a colour, used for the pressed state of buttons. */
  static int darken(int color) {
    if (color == CARD) {
      return 0xFFE0E0E5;
    }
    int a = color & 0xFF000000;
    int r = Math.round(((color >> 16) & 0xFF) * 0.80f);
    int g = Math.round(((color >> 8) & 0xFF) * 0.80f);
    int b = Math.round((color & 0xFF) * 0.80f);
    return a | (r << 16) | (g << 8) | b;
  }

  /** Like box(), but the shape turns darker while the finger is on it. */
  static StateListDrawable pressBox(Context c, int fill, int stroke, int strokeDp, int radiusDp) {
    StateListDrawable d = new StateListDrawable();
    d.addState(new int[] {android.R.attr.state_pressed},
        box(c, darken(fill), stroke, strokeDp, radiusDp));
    d.addState(new int[] {}, box(c, fill, stroke, strokeDp, radiusDp));
    return d;
  }

  static TextView text(Context c, String s, int sp, int color, boolean bold) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    if (bold) {
      t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
    }
    return t;
  }

  static Button button(Context c, String label, int fill, int textColor) {
    Button b = new Button(c);
    b.setText(label);
    b.setAllCaps(false);
    b.setStateListAnimator(null);
    b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    b.setTextColor(textColor);
    b.setTypeface(b.getTypeface(), android.graphics.Typeface.BOLD);
    b.setBackground(pressBox(c, fill, 0, 0, 12));
    b.setMinHeight(0);
    b.setMinimumHeight(0);
    b.setPadding(dp(c, 12), dp(c, 14), dp(c, 12), dp(c, 14));
    return b;
  }

  /** White rounded card, vertical, with inner padding. */
  static LinearLayout card(Context c) {
    LinearLayout l = new LinearLayout(c);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setBackground(box(c, CARD, 0, 0, 12));
    int p = dp(c, 16);
    l.setPadding(p, p, p, p);
    return l;
  }

  /** Outlined speaker button that speaks the given text with the phone's own voice. */
  static Button speakButton(final Languages host, final String text, String label) {
    Button b = button(host, "\uD83D\uDD0A  " + label, CARD, TEAL);
    b.setBackground(pressBox(host, CARD, TEAL, 2, 12));
    b.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        host.speak(text);
      }
    });
    return b;
  }

  static LinearLayout.LayoutParams matchWrap(Context c, int topMarginDp) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    lp.topMargin = dp(c, topMarginDp);
    return lp;
  }

  static ProgressBar bar(Context c) {
    ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
    pb.setMax(100);
    pb.setProgressTintList(ColorStateList.valueOf(TEAL));
    pb.setProgressBackgroundTintList(ColorStateList.valueOf(GREY_BTN));
    return pb;
  }

  static void center(TextView t) {
    t.setGravity(Gravity.CENTER);
  }

  /**
   * Edge-to-edge handling: from Android 11 the system bars and the cutout are added to the
   * padding of the root view. Older versions draw inside the bars already.
   */
  static void applyInsets(final View root, final int basePx) {
    root.setPadding(basePx, basePx, basePx, basePx);
    if (Build.VERSION.SDK_INT >= 30) {
      root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
        @Override
        public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
          android.graphics.Insets bars = insets.getInsets(
              WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                  | WindowInsets.Type.ime());
          v.setPadding(basePx + bars.left, basePx + bars.top, basePx + bars.right,
              basePx + bars.bottom);
          return WindowInsets.CONSUMED;
        }
      });
    }
  }
}
