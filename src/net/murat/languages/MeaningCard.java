package net.murat.languages;

import android.content.Context;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A white card that shows the meaning of a word in the known (source) language, with its emoji
 * on top when the line has one. The text follows its own direction, because the known language
 * may be written left-to-right or right-to-left.
 */
final class MeaningCard {

  private final LinearLayout view;
  private final TextView emojiView;
  private final TextView warning;
  private final TextView meaningText;

  MeaningCard(Context c, int meaningSp) {
    view = Ui.card(c);
    view.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = Ui.dp(c, 10);
    view.setPadding(pad, pad, pad, pad);
    view.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    emojiView = new TextView(c);
    emojiView.setTextSize(34);
    emojiView.setGravity(Gravity.CENTER);
    emojiView.setVisibility(View.GONE);
    view.addView(emojiView, Ui.matchWrap(c, 0));
    meaningText = Ui.text(c, "", meaningSp, Ui.TEXT, true);
    meaningText.setGravity(Gravity.CENTER);
    meaningText.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    view.addView(meaningText, Ui.matchWrap(c, 2));
    warning = Ui.text(c, "This emoji is not supported on your phone.", 12, Ui.RED, false);
    warning.setGravity(Gravity.CENTER);
    warning.setVisibility(View.GONE);
    view.addView(warning, Ui.matchWrap(c, 2));
  }

  View getView() {
    return view;
  }

  /** Shows the meaning; the emoji only when asked for and when the line has one. */
  void set(String meaning, String emoji, boolean showEmoji) {
    meaningText.setText(meaning);
    if (showEmoji && emoji != null) {
      emojiView.setText(emoji);
      emojiView.setVisibility(View.VISIBLE);
      boolean ok = new Paint().hasGlyph(emoji);
      warning.setVisibility(ok ? View.GONE : View.VISIBLE);
    } else {
      emojiView.setVisibility(View.GONE);
      warning.setVisibility(View.GONE);
    }
  }
}
