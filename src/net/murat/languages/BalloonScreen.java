package net.murat.languages;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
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
import java.util.Random;

/**
 * Word Balloons game: the meaning of a word is shown on top and four balloons with words of the
 * target language rise one after the other. Touch the balloon with the right word. A wrong
 * balloon costs points and is gone; when the right balloon escapes over the top, a life is lost.
 * Each right answer makes the balloons faster. Rules are in BalloonEngine.
 */
final class BalloonScreen implements GameScreen {

  private static final String GAME = "balloons";

  private static final int IDLE = 0;
  private static final int PLAYING = 1;
  private static final int FLASH = 2;
  private static final int PAUSED = 3;
  private static final int OVER = 4;

  private static final int PENDING_NONE = 0;
  private static final int PENDING_NEXT = 1;
  private static final int PENDING_OVER = 2;

  private static final int DONE_FLASH_MS = 650;
  private static final int MISS_FLASH_MS = 1100;
  private static final int[] COLORS = {0xFF6A1B9A, 0xFF00838F, 0xFFEF6C00, 0xFF1565C0};

  private final Languages host;
  private final Vocabulary vocab;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<Entry> pool;
  private final BalloonEngine engine = new BalloonEngine();
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();
  private final List<Entry> bag = new ArrayList<Entry>();
  private final List<TextView> balloons = new ArrayList<TextView>();

  private final LinearLayout root;
  private final GameHeader header;
  private final MeaningCard meaning;
  private final FrameLayout area;
  private final TextView statusText;
  private final LinearLayout startCard;
  private final LinearLayout pauseCard;
  private final LinearLayout overCard;
  private final TextView overDetail;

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
      nextQuestion();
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
  private boolean recorded;
  private int best;
  private Entry last;
  private int balloonHeight;

  BalloonScreen(Languages host, Vocabulary vocab, List<Entry> pool, ProgressStore store,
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

    meaning = new MeaningCard(c, 22);
    root.addView(meaning.getView(), Ui.matchWrap(c, 10));

    // The sky: balloons rise inside it, the pause and game-over cards lie on top of it.
    area = new FrameLayout(c);
    area.setBackground(Ui.box(c, 0xFFE3F2FD, 0, 0, 12));
    area.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

    // The game starts only when the player touches Start, after the screen is ready.
    startCard = Ui.card(c);
    startCard.setGravity(Gravity.CENTER_HORIZONTAL);
    startCard.setClickable(true);
    TextView startTitle = Ui.text(c, "Word Balloons", 24, Ui.TEXT, true);
    startTitle.setGravity(Gravity.CENTER);
    startCard.addView(startTitle);
    TextView startInfo = Ui.text(c,
        "Pop the balloon with the right word before it flies away.", 14, Ui.MUTED, false);
    startInfo.setGravity(Gravity.CENTER);
    startCard.addView(startInfo, Ui.matchWrap(c, 8));
    Button startButton = Ui.button(c, "Start", Ui.PURPLE, 0xFFFFFFFF);
    startCard.addView(startButton, Ui.matchWrap(c, 14));
    area.addView(startCard, centered(c));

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
    overDetail = Ui.text(c, "", 16, Ui.PURPLE, true);
    overDetail.setGravity(Gravity.CENTER);
    overCard.addView(overDetail, Ui.matchWrap(c, 10));
    Button again = Ui.button(c, "Play again", Ui.PURPLE, 0xFFFFFFFF);
    overCard.addView(again, Ui.matchWrap(c, 14));
    Button menu = Ui.button(c, "Back to menu", Ui.GREY_BTN, Ui.TEXT);
    overCard.addView(menu, Ui.matchWrap(c, 8));
    area.addView(overCard, centered(c));

    LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    ap.topMargin = Ui.dp(c, 10);
    root.addView(area, ap);

    statusText = Ui.text(c, " ", 18, Ui.TEXT, true);
    statusText.setGravity(Gravity.CENTER);
    statusText.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    root.addView(statusText, Ui.matchWrap(c, 8));

    startButton.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        startNewGame();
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
        BalloonScreen.this.host.endPractice();
      }
    });
    updateHeader();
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
    area.removeCallbacks(frameRunnable);
    pending = PENDING_NONE;
    startCard.setVisibility(View.GONE);
    overCard.setVisibility(View.GONE);
    pauseCard.setVisibility(View.GONE);
    recorded = false;
    engine.reset();
    updateHeader();
    nextQuestion();
  }

  private void nextQuestion() {
    Entry q = pickQuestion();
    if (q == null) {
      return;
    }
    last = q;
    List<Entry> options = GameWords.distractors(pool, vocab, q, BalloonEngine.OPTIONS - 1, rnd);
    options.add(q);
    Collections.shuffle(options, rnd);
    int correct = options.indexOf(q);
    List<Integer> order = new ArrayList<Integer>();
    for (int i = 0; i < options.size(); i++) {
      order.add(Integer.valueOf(i));
    }
    Collections.shuffle(order, rnd);
    int[] rank = new int[options.size()];
    for (int i = 0; i < rank.length; i++) {
      rank[i] = order.get(i).intValue();
    }
    state = PLAYING;
    statusText.setText(" ");
    meaning.set(q.source.trim(), q.emoji, showEmoji);
    engine.startQuestion(q, options, correct, rank, SystemClock.uptimeMillis());
    buildBalloons();
    area.removeCallbacks(frameRunnable);
    area.postOnAnimation(frameRunnable);
  }

  private Entry pickQuestion() {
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

  private void buildBalloons() {
    Context c = host;
    for (int i = 0; i < balloons.size(); i++) {
      area.removeView(balloons.get(i));
    }
    balloons.clear();
    int w = area.getWidth();
    int h = area.getHeight();
    int bw = Math.min(Ui.dp(c, 165), (int) (w * 0.46f));
    int bh = Ui.dp(c, 64);
    balloonHeight = bh;
    int pad = (int) (w * 0.04f);
    int jitterRange = Math.max(1, (int) (w * 0.10f));
    for (int i = 0; i < engine.optionCount(); i++) {
      final int index = i;
      TextView t = new TextView(c);
      t.setText(engine.option(i).target.trim());
      t.setGravity(Gravity.CENTER);
      t.setTextColor(0xFFFFFFFF);
      t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
      t.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4));
      t.setAutoSizeTextTypeUniformWithConfiguration(10, 22, 1, TypedValue.COMPLEX_UNIT_SP);
      t.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG);
      t.setBackground(Ui.box(c, COLORS[i % COLORS.length], 0, 0, 32));
      int lane = engine.rank(i) % 2;
      int jitter = rnd.nextInt(jitterRange);
      float x = lane == 0 ? pad + jitter : w - bw - pad - jitter;
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(bw, bh,
          Gravity.TOP | Gravity.LEFT);
      t.setTranslationX(x);
      t.setTranslationY(h);
      // The balloons go under the pause and game-over cards (these were added first).
      area.addView(t, 0, lp);
      t.setOnTouchListener(new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            onBalloon(index);
          }
          return true;
        }
      });
      balloons.add(t);
    }
  }

  /** One animation frame: moves the balloons up, or notices that the right one escaped. */
  private void frame() {
    if (state != PLAYING) {
      return;
    }
    long now = SystemClock.uptimeMillis();
    if (engine.isMissed(now)) {
      onMissed();
      return;
    }
    int h = area.getHeight();
    for (int i = 0; i < balloons.size(); i++) {
      TextView t = balloons.get(i);
      if (engine.isPopped(i)) {
        continue;
      }
      float p = engine.progress(i, now);
      t.setTranslationY(h - p * (h + balloonHeight));
    }
    area.postOnAnimation(frameRunnable);
  }

  private void onBalloon(int index) {
    if (state != PLAYING) {
      return;
    }
    int result = engine.pop(index);
    TextView t = balloons.get(index);
    if (result == BalloonEngine.WRONG) {
      tone.play();
      t.setBackground(Ui.box(host, Ui.RED, 0, 0, 32));
      t.setVisibility(View.INVISIBLE);
      statusText.setTextColor(Ui.RED);
      statusText.setText(engine.option(index).target.trim() + "  \u2717");
    } else if (result == BalloonEngine.CORRECT) {
      state = FLASH;
      area.removeCallbacks(frameRunnable);
      t.setBackground(Ui.box(host, Ui.GREEN, 0, 0, 32));
      statusText.setTextColor(Ui.GREEN);
      statusText.setText(engine.question().source.trim() + "  =  "
          + engine.question().target.trim());
      if (host.isAutoplay()) {
        host.speak(engine.question().target.trim());
      }
      pending = PENDING_NEXT;
      handler.postDelayed(nextRunnable, DONE_FLASH_MS);
    }
    updateHeader();
  }

  /** The right balloon escaped: its word is shown in red, and a life is gone. */
  private void onMissed() {
    state = FLASH;
    area.removeCallbacks(frameRunnable);
    statusText.setTextColor(Ui.RED);
    statusText.setText(engine.question().source.trim() + "  =  "
        + engine.question().target.trim());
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
    overDetail.setText("Score " + engine.score() + "  \u00B7  Words " + engine.answered()
        + "\nLevel " + engine.level() + "  \u00B7  Best " + best);
    overCard.setVisibility(View.VISIBLE);
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((engine.score() > 0 || engine.answered() > 0) && store.isOpen()) {
      store.recordGame(GAME, engine.score(), engine.answered());
    }
  }

  private void updateHeader() {
    header.setScore("Score " + engine.score() + "  \u00B7  Words " + engine.answered());
    header.setBest("Level " + engine.level() + "  \u00B7  Best " + Math.max(best, engine.score()));
    header.setRight(GameHeader.hearts(engine.lives(), BalloonEngine.START_LIVES));
  }

  // ---------------------------------------------------------------- GameScreen

  @Override
  public void pause() {
    if (state == FLASH) {
      // Finish the short pause after a question at once, so no timer runs in the background.
      handler.removeCallbacksAndMessages(null);
      int what = pending;
      pending = PENDING_NONE;
      if (what == PENDING_OVER) {
        gameOver();
      } else if (what == PENDING_NEXT) {
        nextQuestion();
      }
    }
    if (state == PLAYING) {
      engine.pause(SystemClock.uptimeMillis());
      area.removeCallbacks(frameRunnable);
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
    area.removeCallbacks(frameRunnable);
    area.postOnAnimation(frameRunnable);
  }

  @Override
  public void requestQuit() {
    if (state == OVER || state == IDLE
        || (engine.score() == 0 && engine.answered() == 0
            && engine.lives() == BalloonEngine.START_LIVES)) {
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
    area.removeCallbacks(frameRunnable);
    tone.release();
  }
}
