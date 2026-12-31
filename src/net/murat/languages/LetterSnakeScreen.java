package net.murat.languages;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Letter Snake Game: the Turkish meaning (and its emoji) is shown on top, and the snake has to
 * eat the letters of the target word in the right order. A wrong letter costs a point and plays
 * a buzz; the round ends when the snake hits the wall or itself. Words are single words of
 * at most eight letters (see SnakeWords).
 */
final class LetterSnakeScreen implements SnakeBoard.Listener {

  private static final int POINTS_PER_LETTER = 10;
  private static final int BONUS_PER_LETTER = 5;
  private static final int PAUSE_AFTER_WORD_MS = 900;
  private static final int START_STEP_MS = 320;
  private static final int FASTEST_STEP_MS = 160;
  private static final int SPEED_UP_PER_WORD_MS = 12;

  private final Languages host;
  private final List<Entry> pool;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final Random rnd = new Random();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ErrorTone tone = new ErrorTone();
  private final List<Entry> bag = new ArrayList<Entry>();

  private final LinearLayout root;
  private final TextView scoreText;
  private final TextView bestText;
  private final TextView emojiView;
  private final TextView emojiWarning;
  private final TextView meaningText;
  private final TextView slotsText;
  private final SnakeBoard board;
  private final LinearLayout overlay;
  private final TextView overTitle;
  private final TextView overReason;
  private final TextView overWord;
  private final TextView overScore;

  private final Runnable nextWordRunnable = new Runnable() {
    @Override
    public void run() {
      waitingNext = false;
      loadNextWord();
    }
  };

  private Entry current;
  private Entry lastEntry;
  private List<String> currentLetters = new ArrayList<String>();
  private int collected;
  private int score;
  private int words;
  private int best;
  private boolean waitingNext;
  private boolean gameOver = true;
  private boolean recorded;

  LetterSnakeScreen(Languages host, String lang, List<Entry> pool, ProgressStore store,
      boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(lang);
    this.best = store.isOpen() ? store.getBestSnake() : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    // Top row: back arrow, score and best score.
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
    root.addView(top, Ui.matchWrap(c, 0));

    // Word card: emoji, Turkish meaning and the letters collected so far.
    LinearLayout card = Ui.card(c);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = Ui.dp(c, 10);
    card.setPadding(pad, pad, pad, pad);
    emojiView = new TextView(c);
    emojiView.setTextSize(44);
    emojiView.setGravity(Gravity.CENTER);
    emojiView.setVisibility(View.GONE);
    card.addView(emojiView, Ui.matchWrap(c, 0));
    emojiWarning = Ui.text(c, "This emoji is not supported on your phone.", 12, Ui.RED, false);
    emojiWarning.setGravity(Gravity.CENTER);
    emojiWarning.setVisibility(View.GONE);
    card.addView(emojiWarning, Ui.matchWrap(c, 2));
    meaningText = Ui.text(c, "", 22, Ui.TEXT, true);
    meaningText.setGravity(Gravity.CENTER);
    card.addView(meaningText, Ui.matchWrap(c, 2));
    slotsText = Ui.text(c, "", 26, Ui.TEAL, true);
    slotsText.setGravity(Gravity.CENTER);
    if (rtl) {
      slotsText.setTextDirection(View.TEXT_DIRECTION_RTL);
    }
    card.addView(slotsText, Ui.matchWrap(c, 6));
    root.addView(card, Ui.matchWrap(c, 10));

    // Board with the game-over card on top of it.
    FrameLayout stack = new FrameLayout(c);
    board = new SnakeBoard(c, this);
    stack.addView(board, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

    overlay = Ui.card(c);
    overlay.setGravity(Gravity.CENTER_HORIZONTAL);
    overlay.setClickable(true);
    overlay.setVisibility(View.GONE);
    overTitle = Ui.text(c, "Game over", 26, Ui.RED, true);
    overTitle.setGravity(Gravity.CENTER);
    overlay.addView(overTitle);
    overReason = Ui.text(c, "", 15, Ui.MUTED, false);
    overReason.setGravity(Gravity.CENTER);
    overlay.addView(overReason, Ui.matchWrap(c, 4));
    overWord = Ui.text(c, "", 20, Ui.TEXT, true);
    overWord.setGravity(Gravity.CENTER);
    if (rtl) {
      overWord.setTextDirection(View.TEXT_DIRECTION_RTL);
    }
    overlay.addView(overWord, Ui.matchWrap(c, 10));
    overScore = Ui.text(c, "", 16, Ui.PURPLE, true);
    overScore.setGravity(Gravity.CENTER);
    overlay.addView(overScore, Ui.matchWrap(c, 10));
    Button again = Ui.button(c, "Play again", Ui.PURPLE, 0xFFFFFFFF);
    overlay.addView(again, Ui.matchWrap(c, 14));
    Button menu = Ui.button(c, "Back to menu", Ui.GREY_BTN, Ui.TEXT);
    overlay.addView(menu, Ui.matchWrap(c, 8));
    FrameLayout.LayoutParams ol = new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.CENTER);
    ol.leftMargin = Ui.dp(c, 24);
    ol.rightMargin = Ui.dp(c, 24);
    stack.addView(overlay, ol);

    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    sp.topMargin = Ui.dp(c, 10);
    root.addView(stack, sp);

    back.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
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
        LetterSnakeScreen.this.host.endPractice();
      }
    });
    updateHeader();
  }

  View getView() {
    return root;
  }

  // ---------------------------------------------------------------- game flow

  /** A fresh round: score zero, new snake, first word. */
  private void startNewGame() {
    handler.removeCallbacks(nextWordRunnable);
    waitingNext = false;
    overlay.setVisibility(View.GONE);
    score = 0;
    words = 0;
    gameOver = false;
    recorded = false;
    board.newGame();
    loadNextWord();
  }

  private void loadNextWord() {
    if (pool.isEmpty()) {
      return;
    }
    List<String> letters = null;
    for (int tries = 0; letters == null && tries < 20; tries++) {
      current = nextEntry();
      letters = SnakeWords.letters(current.target);
    }
    if (letters == null) {
      return;
    }
    lastEntry = current;
    currentLetters = letters;
    collected = 0;
    showCard(false);
    board.setWord(letters, stepMillis());
  }

  private Entry nextEntry() {
    if (bag.isEmpty()) {
      bag.addAll(pool);
      Collections.shuffle(bag, rnd);
      // The same word never comes twice in a row, also across two bags.
      if (bag.size() > 1 && bag.get(bag.size() - 1) == lastEntry) {
        Collections.swap(bag, bag.size() - 1, 0);
      }
    }
    return bag.remove(bag.size() - 1);
  }

  /** Time of one step: the snake gets a little faster with every finished word. */
  private int stepMillis() {
    return Math.max(FASTEST_STEP_MS, START_STEP_MS - SPEED_UP_PER_WORD_MS * words);
  }

  private void showCard(boolean done) {
    meaningText.setText(current.source);
    if (showEmoji && current.emoji != null) {
      emojiView.setText(current.emoji);
      emojiView.setVisibility(View.VISIBLE);
      boolean ok = new android.graphics.Paint().hasGlyph(current.emoji);
      emojiWarning.setVisibility(ok ? View.GONE : View.VISIBLE);
    } else {
      emojiView.setVisibility(View.GONE);
      emojiWarning.setVisibility(View.GONE);
    }
    slotsText.setTextColor(done ? Ui.GREEN : Ui.TEAL);
    slotsText.setText(done ? current.target.trim() : slotString());
  }

  /** The letters eaten so far followed by one underscore for each missing letter. */
  private String slotString() {
    StringBuilder sb = new StringBuilder();
    int n = currentLetters.size();
    if (rtl) {
      // Arabic script joins its letters, so eaten letters are written together.
      for (int i = 0; i < collected; i++) {
        sb.append(currentLetters.get(i));
      }
      for (int i = collected; i < n; i++) {
        sb.append(' ').append('_');
      }
    } else {
      for (int i = 0; i < n; i++) {
        if (i > 0) {
          sb.append(' ');
        }
        sb.append(i < collected ? currentLetters.get(i) : "_");
      }
    }
    return sb.toString();
  }

  private void updateHeader() {
    scoreText.setText("Score " + score + "  \u00B7  Words " + words);
    bestText.setText("Best " + Math.max(best, score));
  }

  // ---------------------------------------------------------------- board events

  @Override
  public void onBoardReady() {
    startNewGame();
  }

  @Override
  public void onLetterEaten(int eaten) {
    collected = eaten;
    score += POINTS_PER_LETTER;
    updateHeader();
    if (eaten < currentLetters.size()) {
      showCard(false);
    }
  }

  @Override
  public void onWrongLetter() {
    if (score > 0) {
      score--;
    }
    tone.play();
    updateHeader();
  }

  @Override
  public void onWordComplete() {
    words++;
    score += BONUS_PER_LETTER * currentLetters.size();
    updateHeader();
    showCard(true);
    if (host.isAutoplay()) {
      host.speak(current.target);
    }
    waitingNext = true;
    handler.postDelayed(nextWordRunnable, PAUSE_AFTER_WORD_MS);
  }

  @Override
  public void onCrash(boolean wall) {
    gameOver = true;
    saveRound();
    best = Math.max(best, score);
    updateHeader();
    overReason.setText(wall ? "You hit the wall." : "You bit your own tail.");
    overWord.setText(current == null ? "" : current.source + "  =  " + current.target.trim());
    overScore.setText("Score " + score + "  \u00B7  Words " + words + "\nBest " + best);
    overlay.setVisibility(View.VISIBLE);
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((score > 0 || words > 0) && store.isOpen()) {
      store.recordSnake(score, words);
    }
  }

  // ---------------------------------------------------------------- called by the host

  /** The app leaves the screen: the clock stops and the game waits for a tap. */
  void pause() {
    board.pause();
    if (waitingNext) {
      handler.removeCallbacks(nextWordRunnable);
      waitingNext = false;
      loadNextWord();
    }
  }

  /** Back arrow and system back action. */
  void requestQuit() {
    if (gameOver || (score == 0 && words == 0)) {
      host.endPractice();
      return;
    }
    board.pause();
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

  /** Stops the clock and the sound for good; the screen is not used afterwards. */
  void release() {
    handler.removeCallbacksAndMessages(null);
    board.release();
    tone.release();
  }
}
