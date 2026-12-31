package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The top row that every newer game shares: a back arrow, the score with the best score below
 * it, and a free text on the right (lives, moves or the clock).
 */
final class GameHeader {

  private final LinearLayout view;
  private final TextView scoreText;
  private final TextView bestText;
  private final TextView rightText;

  GameHeader(Context c, View.OnClickListener onBack, int rightColor) {
    view = new LinearLayout(c);
    view.setOrientation(LinearLayout.HORIZONTAL);
    view.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = Ui.text(c, "\u2190", 22, Ui.TEXT, true);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.pressBox(c, Ui.CARD, 0, 0, 12));
    back.setOnClickListener(onBack);
    int s = Ui.dp(c, 44);
    view.addView(back, new LinearLayout.LayoutParams(s, s));
    LinearLayout col = new LinearLayout(c);
    col.setOrientation(LinearLayout.VERTICAL);
    scoreText = Ui.text(c, "", 16, Ui.TEXT, true);
    bestText = Ui.text(c, "", 12, Ui.MUTED, false);
    col.addView(scoreText);
    col.addView(bestText);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    cl.leftMargin = Ui.dp(c, 12);
    view.addView(col, cl);
    rightText = Ui.text(c, "", 20, rightColor, true);
    view.addView(rightText, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
  }

  View getView() {
    return view;
  }

  void setScore(String text) {
    scoreText.setText(text);
  }

  void setBest(String text) {
    bestText.setText(text);
  }

  void setRight(String text) {
    rightText.setText(text);
  }

  /** Hearts for the given number of lives: full hearts first, then empty ones. */
  static String hearts(int lives, int max) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < max; i++) {
      sb.append(i < lives ? "\u2665" : "\u2661");
      if (i < max - 1) {
        sb.append(' ');
      }
    }
    return sb.toString();
  }
}
