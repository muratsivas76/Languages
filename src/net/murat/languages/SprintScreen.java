package net.murat.languages;

import android.content.Context;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.List;
import java.util.Random;

/**
 * True or False Sprint: a word of the target language is shown with a meaning, and the player
 * says before the time of the question runs out whether the two belong together. The time per
 * question gets shorter with every level. Right answers score (every fifth in a row gives a
 * bonus); a wrong answer or a timeout costs points and a life and plays a buzz. Rules are in
 * SprintEngine.
 */
final class SprintScreen implements GameScreen {

  private static final String GAME = "sprint";

  private static final int IDLE = 0;
  private static final int PLAYING = 1;
  private static final int PAUSED = 2;
  private static final int OVER = 3;

  private static final int FEEDBACK_MS = 180;
  private static final int BAR_MAX = 1000;

  private final Languages host;
  private final Vocabulary vocab;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<Entry> pool;
  private final SprintEngine engine = new SprintEngine();
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();

  private final LinearLayout root;
  private final GameHeader header;
  private final ProgressBar bar;
  private final FrameLayout stage;
  private final LinearLayout cardBox;
  private final TextView clockView;
  private final TextView emojiView;
  private final TextView wordView;
  private final TextView meaningView;
  private final LinearLayout pauseCard;
  private final LinearLayout overCard;
  private final TextView overDetail;
  private final Button trueButton;
  private final Button falseButton;

  private final Runnable frameRunnable = new Runnable() {
    @Override
    public void run() {
      frame();
    }
  };
  private final Runnable restoreCard = new Runnable() {
    @Override
    public void run() {
      cardBox.setBackground(Ui.box(host, Ui.CARD, 0, 0, 12));
    }
  };

  private int state = IDLE;
  private boolean recorded;
  private int best;
  private int shownSecond = -1;
  private SprintEngine.Card current;

  SprintScreen(Languages host, Vocabulary vocab, List<Entry> pool, ProgressStore store,
      boolean showEmoji) {
    this.host = host;
    this.vocab = vocab;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(vocab.getLang());
    this.best = store.isOpen() ? store.getBestGame(GAME) : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    header = new GameHeader(c, new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    }, Ui.RED);
    root.addView(header.getView(), Ui.matchWrap(c, 0));

    bar = Ui.bar(c);
    bar.setMax(BAR_MAX);
    bar.setProgress(BAR_MAX);
    LinearLayout.LayoutParams bl = Ui.matchWrap(c, 8);
    bl.height = Ui.dp(c, 8);
    root.addView(bar, bl);

    // The stage holds the question card; the pause and game-over cards lie on top of it.
    stage = new FrameLayout(c);
    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    sp.topMargin = Ui.dp(c, 10);
    root.addView(stage, sp);

    cardBox = Ui.card(c);
    cardBox.setGravity(Gravity.CENTER);
    cardBox.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    clockView = Ui.text(c, "", 22, Ui.RED, true);
    clockView.setGravity(Gravity.CENTER);
    cardBox.addView(clockView, Ui.matchWrap(c, 6));
    TextView ask = Ui.text(c, "Does this word mean this?", 13, Ui.MUTED, false);
    ask.setGravity(Gravity.CENTER);
    cardBox.addView(ask, Ui.matchWrap(c, 0));
    emojiView = new TextView(c);
    emojiView.setTextSize(40);
    emojiView.setGravity(Gravity.CENTER);
    emojiView.setVisibility(View.GONE);
    cardBox.addView(emojiView, Ui.matchWrap(c, 10));
    meaningView = Ui.text(c, "", 24, Ui.TEXT, true);
    meaningView.setGravity(Gravity.CENTER);
    meaningView.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    cardBox.addView(meaningView, Ui.matchWrap(c, 6));
    TextView means = Ui.text(c, "=", 22, Ui.MUTED, true);
    means.setGravity(Gravity.CENTER);
    cardBox.addView(means, Ui.matchWrap(c, 6));
    wordView = Ui.text(c, "", 34, Ui.PURPLE, true);
    wordView.setGravity(Gravity.CENTER);
    wordView.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG);
    wordView.setAutoSizeTextTypeUniformWithConfiguration(16, 34, 1, TypedValue.COMPLEX_UNIT_SP);
    cardBox.addView(wordView, Ui.matchWrap(c, 6));
    FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    stage.addView(cardBox, cp);

    pauseCard = Ui.card(c);
    pauseCard.setGravity(Gravity.CENTER_HORIZONTAL);
    pauseCard.setClickable(true);
    pauseCard.setVisibility(View.GONE);
    pauseCard.addView(Ui.text(c, "Paused", 24, Ui.TEXT, true));
    Button go = Ui.button(c, "Continue", Ui.PURPLE, 0xFFFFFFFF);
    pauseCard.addView(go, Ui.matchWrap(c, 14));
    stage.addView(pauseCard, centered(c));

    overCard = Ui.card(c);
    overCard.setGravity(Gravity.CENTER_HORIZONTAL);
    overCard.setClickable(true);
    overCard.setVisibility(View.GONE);
    TextView overTitle = Ui.text(c, "Game over!", 26, Ui.RED, true);
    overTitle.setGravity(Gravity.CENTER);
    overCard.addView(overTitle);
    overDetail = Ui.text(c, "", 16, Ui.PURPLE, true);
    overDetail.setGravity(Gravity.CENTER);
    overCard.addView(overDetail, Ui.matchWrap(c, 10));
    Button again = Ui.button(c, "Play again", Ui.PURPLE, 0xFFFFFFFF);
    overCard.addView(again, Ui.matchWrap(c, 14));
    Button menu = Ui.button(c, "Back to menu", Ui.GREY_BTN, Ui.TEXT);
    overCard.addView(menu, Ui.matchWrap(c, 8));
    stage.addView(overCard, centered(c));

    LinearLayout buttons = new LinearLayout(c);
    buttons.setOrientation(LinearLayout.HORIZONTAL);
    falseButton = Ui.button(c, "\u2717  False", Ui.RED, 0xFFFFFFFF);
    LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
        0, Ui.dp(c, 72), 1f);
    fp.rightMargin = Ui.dp(c, 6);
    buttons.addView(falseButton, fp);
    trueButton = Ui.button(c, "\u2713  True", Ui.GREEN, 0xFFFFFFFF);
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
        0, Ui.dp(c, 72), 1f);
    tp.leftMargin = Ui.dp(c, 6);
    buttons.addView(trueButton, tp);
    root.addView(buttons, Ui.matchWrap(c, 10));

    trueButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onAnswer(true);
      }
    });
    falseButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        onAnswer(false);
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
        SprintScreen.this.host.endPractice();
      }
    });

    updateHeader(0);
    root.post(new Runnable() {
      @Override
      public void run() {
        if (state == IDLE) {
          startNewGame();
        }
      }
    });
  }

  @Override
  public View getView() {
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

  // ---------------------------------------------------------------- game flow

  private void startNewGame() {
    handler.removeCallbacksAndMessages(null);
    stage.removeCallbacks(frameRunnable);
    overCard.setVisibility(View.GONE);
    pauseCard.setVisibility(View.GONE);
    recorded = false;
    shownSecond = -1;
    current = null;
    long now = SystemClock.uptimeMillis();
    engine.start(now);
    state = PLAYING;
    nextCard();
    engine.startQuestion(now);
    updateHeader(engine.remaining(now));
    stage.postOnAnimation(frameRunnable);
  }

  private void nextCard() {
    Entry previous = current == null ? null : current.entry;
    current = SprintEngine.makeCard(pool, vocab, rnd, previous);
    Entry e = current.entry;
    meaningView.setText(current.meaning);
    wordView.setText(current.shown);
    if (showEmoji && e.emoji != null && new Paint().hasGlyph(e.emoji)) {
      emojiView.setText(e.emoji);
      emojiView.setVisibility(View.VISIBLE);
    } else {
      emojiView.setVisibility(View.GONE);
    }
  }

  private void onAnswer(boolean saidTrue) {
    if (state != PLAYING || current == null) {
      return;
    }
    boolean right = engine.answer(current, saidTrue);
    handler.removeCallbacks(restoreCard);
    if (right) {
      cardBox.setBackground(Ui.box(host, Ui.GREEN_BG, Ui.GREEN, 2, 12));
    } else {
      tone.play();
      cardBox.setBackground(Ui.box(host, Ui.RED_BG, Ui.RED, 2, 12));
    }
    handler.postDelayed(restoreCard, FEEDBACK_MS);
    if (engine.isOver()) {
      gameOver();
      return;
    }
    advance();
  }

  /** Shows the next question and starts its clock. */
  private void advance() {
    nextCard();
    long now = SystemClock.uptimeMillis();
    engine.startQuestion(now);
    shownSecond = -1;
    updateHeader(engine.remaining(now));
  }

  /** One animation frame: moves the time bar, or handles a question whose time ran out. */
  private void frame() {
    if (state != PLAYING) {
      return;
    }
    long now = SystemClock.uptimeMillis();
    if (engine.isTimedOut(now)) {
      engine.timeout();
      tone.play();
      handler.removeCallbacks(restoreCard);
      cardBox.setBackground(Ui.box(host, Ui.RED_BG, Ui.RED, 2, 12));
      handler.postDelayed(restoreCard, FEEDBACK_MS);
      if (engine.isOver()) {
        gameOver();
        return;
      }
      advance();
      stage.postOnAnimation(frameRunnable);
      return;
    }
    long left = engine.remaining(now);
    bar.setProgress((int) (left * BAR_MAX / engine.questionMillis()));
    int second = (int) ((left + 999) / 1000);
    if (second != shownSecond) {
      shownSecond = second;
      clockView.setText(second + " s");
    }
    stage.postOnAnimation(frameRunnable);
  }

  private void gameOver() {
    state = OVER;
    saveRound();
    best = Math.max(best, engine.score());
    bar.setProgress(0);
    updateHeader(0);
    overDetail.setText("Score " + engine.score() + "  \u00B7  Level " + engine.level()
        + "\nRight " + engine.correct() + "  \u00B7  Wrong " + engine.wrong()
        + "\nBest row " + engine.bestStreak() + "  \u00B7  Best " + best);
    overCard.setVisibility(View.VISIBLE);
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((engine.score() > 0 || engine.correct() > 0) && store.isOpen()) {
      store.recordGame(GAME, engine.score(), engine.correct());
    }
  }

  private void updateHeader(long leftMillis) {
    header.setScore("Score " + engine.score() + "  \u00B7  Row " + engine.streak());
    header.setBest("Level " + engine.level() + "  \u00B7  Best " + Math.max(best, engine.score()));
    header.setRight(GameHeader.hearts(engine.lives(), SprintEngine.START_LIVES));
    clockView.setText(((leftMillis + 999) / 1000) + " s");
  }

  // ---------------------------------------------------------------- GameScreen

  @Override
  public void pause() {
    if (state == PLAYING) {
      engine.pause(SystemClock.uptimeMillis());
      stage.removeCallbacks(frameRunnable);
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
    stage.removeCallbacks(frameRunnable);
    stage.postOnAnimation(frameRunnable);
  }

  @Override
  public void requestQuit() {
    if (state == OVER || state == IDLE
        || (engine.score() == 0 && engine.correct() == 0 && engine.wrong() == 0)) {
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

  @Override
  public void release() {
    saveRound();
    handler.removeCallbacksAndMessages(null);
    stage.removeCallbacks(frameRunnable);
    tone.release();
  }
}
