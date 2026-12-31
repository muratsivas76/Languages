package net.murat.languages;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Falling Words game: a word of the target language falls towards a red line. The Turkish
 * meaning (and its emoji) stays below, and the player types the falling word on a small keypad
 * made from the letters of the database. A correct key is +5, a wrong key is -5 with a buzz.
 * A word that reaches the line costs one of three lives. Rules are in FallEngine.
 */
final class FallingWordsScreen {

  private static final int IDLE = 0;
  private static final int PLAYING = 1;
  private static final int FLASH = 2;
  private static final int PAUSED = 3;
  private static final int OVER = 4;

  private static final int PENDING_NONE = 0;
  private static final int PENDING_NEXT = 1;
  private static final int PENDING_OVER = 2;

  private static final int DONE_FLASH_MS = 450;
  private static final int MISS_FLASH_MS = 900;
  private static final int MAX_KEYS_PER_ROW = 10;
  private static final String[] QWERTY_ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

  private final Languages host;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<FallWords.Prepared> pool;
  private final List<String> alphabet;
  private final FallEngine engine = new FallEngine();
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();
  private final List<FallWords.Prepared> bag = new ArrayList<FallWords.Prepared>();

  private final LinearLayout root;
  private final TextView scoreText;
  private final TextView bestText;
  private final TextView livesText;
  private final FrameLayout area;
  private final TextView wordView;
  private final TextView emojiView;
  private final TextView emojiWarning;
  private final TextView meaningText;
  private final LinearLayout pauseCard;
  private final LinearLayout overCard;
  private final TextView overWord;
  private final TextView overScore;

  private final Runnable frameRunnable = new Runnable() {
    @Override
    public void run() {
      frame();
    }
  };
  private final Runnable nextRunnable = new Runnable() {
    @Override
    public void run() {
      pending = PENDING_NONE;
      nextWord();
    }
  };
  private final Runnable overRunnable = new Runnable() {
    @Override
    public void run() {
      pending = PENDING_NONE;
      gameOver();
    }
  };

  private int state = IDLE;
  private int pending = PENDING_NONE;
  private boolean started;
  private boolean recorded;
  private int best;
  private FallWords.Prepared last;

  FallingWordsScreen(Languages host, String lang, List<FallWords.Prepared> pool,
      ProgressStore store, boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(lang);
    this.alphabet = FallWords.alphabet(pool);
    this.best = store.isOpen() ? store.getBestFalling() : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    // Top row: back arrow, score, best score and lives.
    LinearLayout top = new LinearLayout(c);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = Ui.text(c, "\u2190", 22, Ui.TEXT, true);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.pressBox(c, Ui.CARD, 0, 0, 12));
    int s = Ui.dp(c, 44);
    top.addView(back, new LinearLayout.LayoutParams(s, s));
    LinearLayout col = new LinearLayout(c);
    col.setOrientation(LinearLayout.VERTICAL);
    scoreText = Ui.text(c, "", 16, Ui.TEXT, true);
    bestText = Ui.text(c, "", 12, Ui.MUTED, false);
    col.addView(scoreText);
    col.addView(bestText);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    cl.leftMargin = Ui.dp(c, 12);
    top.addView(col, cl);
    livesText = Ui.text(c, "", 22, Ui.RED, true);
    top.addView(livesText, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    root.addView(top, Ui.matchWrap(c, 0));

    // The fall area: the word, the red line and the pause and game-over cards.
    area = new FrameLayout(c);
    area.setBackground(Ui.box(c, Ui.CARD, 0, 0, 12));
    wordView = Ui.text(c, "", 36, Ui.TEXT, true);
    wordView.setGravity(Gravity.CENTER);
    if (rtl) {
      wordView.setTextDirection(View.TEXT_DIRECTION_RTL);
    }
    area.addView(wordView, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    View line = new View(c);
    line.setBackgroundColor(Ui.RED);
    FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 3), Gravity.BOTTOM);
    ll.bottomMargin = Ui.dp(c, 8);
    ll.leftMargin = Ui.dp(c, 12);
    ll.rightMargin = Ui.dp(c, 12);
    area.addView(line, ll);

    pauseCard = Ui.card(c);
    pauseCard.setGravity(Gravity.CENTER_HORIZONTAL);
    pauseCard.setClickable(true);
    pauseCard.setVisibility(View.GONE);
    pauseCard.addView(Ui.text(c, "Paused", 24, Ui.TEXT, true));
    Button go = Ui.button(c, "Continue", Ui.PURPLE, 0xFFFFFFFF);
    pauseCard.addView(go, Ui.matchWrap(c, 14));
    area.addView(pauseCard, centered(c));

    overCard = Ui.card(c);
    overCard.setGravity(Gravity.CENTER_HORIZONTAL);
    overCard.setClickable(true);
    overCard.setVisibility(View.GONE);
    TextView overTitle = Ui.text(c, "Game over", 26, Ui.RED, true);
    overTitle.setGravity(Gravity.CENTER);
    overCard.addView(overTitle);
    overWord = Ui.text(c, "", 18, Ui.TEXT, true);
    overWord.setGravity(Gravity.CENTER);
    if (rtl) {
      overWord.setTextDirection(View.TEXT_DIRECTION_RTL);
    }
    overCard.addView(overWord, Ui.matchWrap(c, 10));
    overScore = Ui.text(c, "", 16, Ui.PURPLE, true);
    overScore.setGravity(Gravity.CENTER);
    overCard.addView(overScore, Ui.matchWrap(c, 10));
    Button again = Ui.button(c, "Play again", Ui.PURPLE, 0xFFFFFFFF);
    overCard.addView(again, Ui.matchWrap(c, 14));
    Button menu = Ui.button(c, "Back to menu", Ui.GREY_BTN, Ui.TEXT);
    overCard.addView(menu, Ui.matchWrap(c, 8));
    area.addView(overCard, centered(c));

    LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    ap.topMargin = Ui.dp(c, 10);
    root.addView(area, ap);

    // Meaning card: emoji and the Turkish meaning.
    LinearLayout meaningCard = Ui.card(c);
    meaningCard.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = Ui.dp(c, 10);
    meaningCard.setPadding(pad, pad, pad, pad);
    // Same structure as the Letter Snake card: emoji on top, the meaning below it.
    meaningCard.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    emojiView = new TextView(c);
    emojiView.setTextSize(34);
    emojiView.setGravity(Gravity.CENTER);
    emojiView.setVisibility(View.GONE);
    meaningCard.addView(emojiView, Ui.matchWrap(c, 0));
    meaningText = Ui.text(c, "", 22, Ui.TEXT, true);
    meaningText.setGravity(Gravity.CENTER);
    // The meaning is Turkish text: it never follows the right-to-left direction of the word.
    meaningText.setTextDirection(View.TEXT_DIRECTION_LTR);
    meaningCard.addView(meaningText, Ui.matchWrap(c, 2));
    emojiWarning = Ui.text(c, "This emoji is not supported on your phone.", 12, Ui.RED, false);
    emojiWarning.setGravity(Gravity.CENTER);
    emojiWarning.setVisibility(View.GONE);
    meaningCard.addView(emojiWarning, Ui.matchWrap(c, 2));
    root.addView(meaningCard, Ui.matchWrap(c, 10));

    // Keypad made from the alphabet of the database.
    root.addView(buildKeypad(c), Ui.matchWrap(c, 8));

    back.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    });
    go.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        resume();
      }
    });
    again.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        startNewGame();
      }
    });
    menu.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        FallingWordsScreen.this.host.endPractice();
      }
    });
    area.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
      @Override
      public void onLayoutChange(View v, int left, int top, int right, int bottom,
          int oldLeft, int oldTop, int oldRight, int oldBottom) {
        if (!started && bottom - top > 0) {
          started = true;
          area.removeOnLayoutChangeListener(this);
          startNewGame();
        }
      }
    });
    updateHeader();
  }

  View getView() {
    return root;
  }

  private static FrameLayout.LayoutParams centered(Context c) {
    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.CENTER);
    p.leftMargin = Ui.dp(c, 24);
    p.rightMargin = Ui.dp(c, 24);
    return p;
  }

  // ---------------------------------------------------------------- keypad

  /** Latin letters get a QWERTY keyboard; other scripts keep the plain balanced rows. */
  private LinearLayout buildKeypad(Context c) {
    int latin = 0;
    for (int i = 0; i < alphabet.size(); i++) {
      if (isQwertyKey(alphabet.get(i))) {
        latin++;
      }
    }
    if (rtl || latin * 2 < alphabet.size()) {
      return buildPlainKeypad(c);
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
        addKeyRow(c, pad, slots, letters.length());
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
      addKeyRow(c, pad, part, part.size());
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

  /**
   * One row of a keyboard. A null slot is an empty place. The row is centered in a width of ten
   * keys, so every key has the same size in every row.
   */
  private void addKeyRow(Context c, LinearLayout pad, List<String> slots, int count) {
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
        row.addView(makeKey(c, key), lp);
      }
    }
    if (side > 0f) {
      row.addView(new View(c), new LinearLayout.LayoutParams(0, Ui.dp(c, 44), side));
    }
    pad.addView(row, new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
  }

  private LinearLayout buildPlainKeypad(Context c) {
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            0, Ui.dp(c, 44), 1f);
        int m = Ui.dp(c, 2);
        lp.setMargins(m, m, m, m);
        if (index < n) {
          row.addView(makeKey(c, alphabet.get(index)), lp);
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

  private TextView makeKey(final Context c, final String key) {
    String label = rtl ? key : key.toUpperCase(Locale.ROOT);
    final TextView t = Ui.text(c, label, 20, Ui.TEXT, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(Ui.pressBox(c, Ui.CARD, Ui.BORDER, 1, 10));
    // The key reacts when the finger touches it, not when it is lifted: typing stays fast.
    t.setOnTouchListener(new View.OnTouchListener() {
      @Override
      public boolean onTouch(View v, MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
          v.setPressed(true);
          onKey(t, key);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
          v.setPressed(false);
        }
        return true;
      }
    });
    return t;
  }

  private void flashWrongKey(final TextView key) {
    final android.graphics.drawable.Drawable normal = key.getBackground();
    key.setBackground(Ui.box(host, Ui.RED_BG, Ui.RED, 1, 10));
    handler.postDelayed(new Runnable() {
      @Override
      public void run() {
        key.setBackground(normal);
      }
    }, 160);
  }

  // ---------------------------------------------------------------- game flow

  private void startNewGame() {
    handler.removeCallbacksAndMessages(null);
    wordView.removeCallbacks(frameRunnable);
    pending = PENDING_NONE;
    overCard.setVisibility(View.GONE);
    pauseCard.setVisibility(View.GONE);
    recorded = false;
    engine.reset();
    updateHeader();
    nextWord();
  }

  private void nextWord() {
    FallWords.Prepared p = pickWord();
    if (p == null) {
      return;
    }
    last = p;
    state = PLAYING;
    engine.startWord(p, SystemClock.uptimeMillis());
    wordView.setTextColor(Ui.TEXT);
    wordView.setTranslationY(0f);
    renderWord();
    meaningText.setText(p.entry.source);
    if (showEmoji && p.entry.emoji != null) {
      emojiView.setText(p.entry.emoji);
      emojiView.setVisibility(View.VISIBLE);
      boolean ok = new android.graphics.Paint().hasGlyph(p.entry.emoji);
      emojiWarning.setVisibility(ok ? View.GONE : View.VISIBLE);
    } else {
      emojiView.setVisibility(View.GONE);
      emojiWarning.setVisibility(View.GONE);
    }
    wordView.removeCallbacks(frameRunnable);
    wordView.postOnAnimation(frameRunnable);
  }

  private FallWords.Prepared pickWord() {
    if (pool.isEmpty()) {
      return null;
    }
    if (bag.isEmpty()) {
      bag.addAll(pool);
      Collections.shuffle(bag, rnd);
      // The same word never comes twice in a row, also across two bags.
      if (bag.size() > 1 && bag.get(bag.size() - 1) == last) {
        Collections.swap(bag, bag.size() - 1, 0);
      }
    }
    return bag.remove(bag.size() - 1);
  }

  /** Writes the word; the letters that are complete are green. */
  private void renderWord() {
    FallWords.Prepared p = engine.word();
    if (p == null) {
      return;
    }
    SpannableString text = new SpannableString(p.shown);
    int done = engine.unitsDone();
    if (done > 0) {
      text.setSpan(new ForegroundColorSpan(Ui.GREEN), 0, p.charEnd[done - 1],
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    wordView.setText(text);
  }

  /** One animation frame: moves the word down, or notices that it reached the line. */
  private void frame() {
    if (state != PLAYING) {
      return;
    }
    long now = SystemClock.uptimeMillis();
    if (engine.isMissed(now)) {
      onMissed();
      return;
    }
    int travel = Math.max(0, area.getHeight() - wordView.getHeight() - Ui.dp(host, 12));
    wordView.setTranslationY(engine.fraction(now) * travel);
    wordView.postOnAnimation(frameRunnable);
  }

  private void onKey(TextView keyView, String key) {
    if (state != PLAYING) {
      return;
    }
    int result = engine.press(key);
    if (result == FallEngine.CORRECT) {
      renderWord();
    } else if (result == FallEngine.WRONG) {
      tone.play();
      flashWrongKey(keyView);
    } else if (result == FallEngine.WORD_DONE) {
      renderWord();
      state = FLASH;
      wordView.removeCallbacks(frameRunnable);
      if (host.isAutoplay()) {
        host.speak(engine.word().shown);
      }
      pending = PENDING_NEXT;
      handler.postDelayed(nextRunnable, DONE_FLASH_MS);
    }
    updateHeader();
  }

  /** The word reached the line: it turns red, and a life is gone. */
  private void onMissed() {
    state = FLASH;
    wordView.removeCallbacks(frameRunnable);
    FallWords.Prepared p = engine.word();
    wordView.setText(p.shown);
    wordView.setTextColor(Ui.RED);
    boolean over = engine.miss();
    updateHeader();
    if (over) {
      pending = PENDING_OVER;
      handler.postDelayed(overRunnable, MISS_FLASH_MS);
    } else {
      pending = PENDING_NEXT;
      handler.postDelayed(nextRunnable, MISS_FLASH_MS);
    }
  }

  private void gameOver() {
    state = OVER;
    saveRound();
    best = Math.max(best, engine.score());
    updateHeader();
    FallWords.Prepared p = engine.word();
    overWord.setText(p == null ? "" : p.entry.source + "  =  " + p.shown);
    overScore.setText("Score " + engine.score() + "  \u00B7  Words " + engine.words()
        + "\nLevel " + engine.level() + "  \u00B7  Best " + best);
    overCard.setVisibility(View.VISIBLE);
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((engine.score() > 0 || engine.words() > 0) && store.isOpen()) {
      store.recordFalling(engine.score(), engine.words());
    }
  }

  private void updateHeader() {
    scoreText.setText("Score " + engine.score() + "  \u00B7  Words " + engine.words());
    bestText.setText("Level " + engine.level() + "  \u00B7  Best "
        + Math.max(best, engine.score()));
    StringBuilder hearts = new StringBuilder();
    for (int i = 0; i < FallEngine.START_LIVES; i++) {
      hearts.append(i < engine.lives() ? "\u2665" : "\u2661");
      if (i < FallEngine.START_LIVES - 1) {
        hearts.append(' ');
      }
    }
    livesText.setText(hearts.toString());
  }

  // ---------------------------------------------------------------- called by the host

  /** The app leaves the screen: the word stops falling and a Continue card appears. */
  void pause() {
    if (state == FLASH) {
      // Finish the short pause after a word at once, so no timer runs in the background.
      handler.removeCallbacksAndMessages(null);
      int what = pending;
      pending = PENDING_NONE;
      if (what == PENDING_OVER) {
        gameOver();
      } else if (what == PENDING_NEXT) {
        nextWord();
      }
    }
    if (state == PLAYING) {
      engine.pause(SystemClock.uptimeMillis());
      wordView.removeCallbacks(frameRunnable);
      state = PAUSED;
      pauseCard.setVisibility(View.VISIBLE);
    }
  }

  private void resume() {
    if (state != PAUSED) {
      return;
    }
    pauseCard.setVisibility(View.GONE);
    state = PLAYING;
    engine.resume(SystemClock.uptimeMillis());
    wordView.removeCallbacks(frameRunnable);
    wordView.postOnAnimation(frameRunnable);
  }

  /** Back arrow and system back action. */
  void requestQuit() {
    if (state == OVER || state == IDLE
        || (engine.score() == 0 && engine.words() == 0 && engine.lives() == FallEngine.START_LIVES)) {
      host.endPractice();
      return;
    }
    pause();
    MOptionPane pane = new MOptionPane(host);
    pane.showConfirmDialog("Quit the game? Your score is saved.",
        new MOptionPane.OnConfirmListener() {
          @Override
          public void onResult(int option) {
            if (option == MOptionPane.YES_OPTION) {
              saveRound();
              host.endPractice();
            }
          }
        });
  }

  /** Stops every timer and the sound for good; the screen is not used afterwards. */
  void release() {
    handler.removeCallbacksAndMessages(null);
    wordView.removeCallbacks(frameRunnable);
    tone.release();
  }
}
