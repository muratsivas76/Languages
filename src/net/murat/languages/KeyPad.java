package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A small on-screen keypad made from the letters of the database. Latin letters get a QWERTY
 * layout, other scripts keep plain balanced rows. A key reacts when the finger touches it, and
 * it can be marked as right or wrong (Hangman uses this to show the letters already tried).
 */
final class KeyPad {

  /** Receives the pressed key (one code point as a string). */
  interface Listener {
    void onKey(String key);
  }

  private static final int MAX_KEYS_PER_ROW = 10;
  private static final String[] QWERTY_ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

  private final Context c;
  private final boolean rtl;
  private final List<String> alphabet;
  private final Listener listener;
  private final Map<String, TextView> keyViews = new HashMap<String, TextView>();
  private final LinearLayout view;

  KeyPad(Context c, List<String> alphabet, boolean rtl, Listener listener) {
    this.c = c;
    this.alphabet = alphabet;
    this.rtl = rtl;
    this.listener = listener;
    this.view = build();
  }

  View getView() {
    return view;
  }

  /** Colours a key green (good) or red (bad); it keeps the colour until resetMarks(). */
  void mark(String key, boolean good) {
    TextView t = keyViews.get(key);
    if (t == null) {
      return;
    }
    if (good) {
      t.setBackground(Ui.box(c, Ui.GREEN_BG, Ui.GREEN, 1, 10));
      t.setTextColor(Ui.GREEN);
    } else {
      t.setBackground(Ui.box(c, Ui.RED_BG, Ui.RED, 1, 10));
      t.setTextColor(Ui.RED);
    }
  }

  /** Every key looks plain again. */
  void resetMarks() {
    for (TextView t : keyViews.values()) {
      t.setBackground(Ui.pressBox(c, Ui.CARD, Ui.BORDER, 1, 10));
      t.setTextColor(Ui.TEXT);
    }
  }

  private LinearLayout build() {
    int latin = 0;
    for (int i = 0; i < alphabet.size(); i++) {
      if (isQwertyKey(alphabet.get(i))) {
        latin++;
      }
    }
    if (rtl || latin * 2 < alphabet.size()) {
      return buildPlain();
    }
    LinearLayout pad = new LinearLayout(c);
    pad.setOrientation(LinearLayout.VERTICAL);
    pad.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    for (int r = 0; r < QWERTY_ROWS.length; r++) {
      String letters = QWERTY_ROWS[r];
      List<String> slots = new ArrayList<String>();
      boolean any = false;
      for (int k = 0; k < letters.length(); k++) {
        String key = String.valueOf(letters.charAt(k));
        if (alphabet.contains(key)) {
          slots.add(key);
          any = true;
        } else {
          slots.add(null); // an empty place keeps the other keys where a keyboard has them
        }
      }
      if (any) {
        addRow(pad, slots, letters.length());
      }
    }
    // Letters that are not a to z (rare) go to extra rows below, without gaps.
    List<String> extra = new ArrayList<String>();
    for (int i = 0; i < alphabet.size(); i++) {
      String key = alphabet.get(i);
      if (!isQwertyKey(key)) {
        extra.add(key);
      }
    }
    for (int from = 0; from < extra.size(); from += MAX_KEYS_PER_ROW) {
      List<String> part = extra.subList(from, Math.min(extra.size(), from + MAX_KEYS_PER_ROW));
      addRow(pad, part, part.size());
    }
    return pad;
  }

  private static boolean isQwertyKey(String key) {
    if (key.length() != 1) {
      return false;
    }
    for (int r = 0; r < QWERTY_ROWS.length; r++) {
      if (QWERTY_ROWS[r].indexOf(key.charAt(0)) >= 0) {
        return true;
      }
    }
    return false;
  }

  /** One row; a null slot is an empty place. The row is centered in a width of ten keys. */
  private void addRow(LinearLayout pad, List<String> slots, int count) {
    LinearLayout row = new LinearLayout(c);
    row.setOrientation(LinearLayout.HORIZONTAL);
    float side = (MAX_KEYS_PER_ROW - count) / 2f;
    if (side > 0f) {
      row.addView(new View(c), new LinearLayout.LayoutParams(0, Ui.dp(c, 44), side));
    }
    for (int i = 0; i < slots.size(); i++) {
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f);
      int m = Ui.dp(c, 2);
      lp.setMargins(m, m, m, m);
      String key = slots.get(i);
      if (key == null) {
        row.addView(new View(c), lp);
      } else {
        row.addView(makeKey(key), lp);
      }
    }
    if (side > 0f) {
      row.addView(new View(c), new LinearLayout.LayoutParams(0, Ui.dp(c, 44), side));
    }
    pad.addView(row, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
  }

  private LinearLayout buildPlain() {
    LinearLayout pad = new LinearLayout(c);
    pad.setOrientation(LinearLayout.VERTICAL);
    pad.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    int n = alphabet.size();
    int rowCount = Math.max(1, (n + MAX_KEYS_PER_ROW - 1) / MAX_KEYS_PER_ROW);
    int perRow = Math.max(1, (n + rowCount - 1) / rowCount);
    int index = 0;
    for (int r = 0; r < rowCount; r++) {
      LinearLayout row = new LinearLayout(c);
      row.setOrientation(LinearLayout.HORIZONTAL);
      for (int k = 0; k < perRow; k++) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f);
        int m = Ui.dp(c, 2);
        lp.setMargins(m, m, m, m);
        if (index < n) {
          row.addView(makeKey(alphabet.get(index)), lp);
          index++;
        } else {
          row.addView(new View(c), lp); // keeps the keys of the last row as wide as the others
        }
      }
      pad.addView(row, new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
    return pad;
  }

  private TextView makeKey(final String key) {
    String label = rtl ? key : key.toUpperCase(Locale.ROOT);
    final TextView t = Ui.text(c, label, 20, Ui.TEXT, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(Ui.pressBox(c, Ui.CARD, Ui.BORDER, 1, 10));
    t.setOnTouchListener(new View.OnTouchListener() {
      @Override
      public boolean onTouch(View v, MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
          v.setPressed(true);
          listener.onKey(key);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
          v.setPressed(false);
        }
        return true;
      }
    });
    keyViews.put(key, t);
    return t;
  }
}
