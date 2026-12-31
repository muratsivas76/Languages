package net.murat.languages;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Random;

/**
 * The playing field of the Letter Snake Game: draws the grid, the snake and the letters, turns
 * swipes into directions and runs the game clock. The rules live in SnakeEngine.
 */
final class SnakeBoard extends View {

  /** Receives the events of the board. All calls are made on the main thread. */
  interface Listener {
    /** The grid size is known; the screen starts a fresh game here. */
    void onBoardReady();

    /** A correct letter was eaten; collected is the number eaten so far in this word. */
    void onLetterEaten(int collected);

    void onWrongLetter();

    /** The last letter of the word was eaten; the clock is stopped until setWord() is called. */
    void onWordComplete();

    void onCrash(boolean wall);
  }

  static final int READY = 0;
  static final int RUNNING = 1;
  static final int WORD_DONE = 2;
  static final int PAUSED = 3;
  static final int OVER = 4;

  private static final int MIN_CELLS = 6;

  private final Listener listener;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();
  private final Runnable tickRunnable = new Runnable() {
    @Override
    public void run() {
      tick();
    }
  };

  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();

  private SnakeEngine engine;
  private int state = READY;
  private boolean pausedAfterWord;
  private int intervalMs = 320;
  private boolean wordSet;

  private int cell;
  private int cols;
  private int rows;
  private int offX;
  private int offY;
  private final int swipeThreshold;
  private float downX;
  private float downY;
  private boolean swiped;

  SnakeBoard(Context context, Listener listener) {
    super(context);
    this.listener = listener;
    float density = context.getResources().getDisplayMetrics().density;
    swipeThreshold = Math.round(24 * density);
    stroke.setStyle(Paint.Style.STROKE);
    stroke.setStrokeWidth(2 * density);
    text.setTextAlign(Paint.Align.CENTER);
    text.setTypeface(Typeface.DEFAULT_BOLD);
  }

  // ---------------------------------------------------------------- control from the screen

  /** A fresh snake in the middle of the grid, waiting for the first swipe. */
  void newGame() {
    handler.removeCallbacks(tickRunnable);
    if (engine != null) {
      engine.reset();
    }
    wordSet = false;
    pausedAfterWord = false;
    state = READY;
    invalidate();
  }

  /** Lays out the letters of a new word. A stopped clock (after a word) starts again. */
  void setWord(List<String> letters, int stepMillis) {
    if (engine == null) {
      return;
    }
    intervalMs = stepMillis;
    engine.setWord(letters);
    wordSet = true;
    if (state == WORD_DONE) {
      state = RUNNING;
      schedule();
    } else if (state == PAUSED) {
      pausedAfterWord = false;
    }
    invalidate();
  }

  /** Stops the clock; a tap on the board goes on. Called when the app leaves the screen. */
  void pause() {
    if (state == RUNNING || state == WORD_DONE) {
      pausedAfterWord = state == WORD_DONE;
      state = PAUSED;
      handler.removeCallbacks(tickRunnable);
      invalidate();
    }
  }

  /** Removes pending clock callbacks for good. */
  void release() {
    handler.removeCallbacks(tickRunnable);
  }

  int getState() {
    return state;
  }

  // ---------------------------------------------------------------- game clock

  private void schedule() {
    handler.removeCallbacks(tickRunnable);
    handler.postDelayed(tickRunnable, intervalMs);
  }

  private void resume() {
    if (state == PAUSED && wordSet && !pausedAfterWord) {
      state = RUNNING;
      schedule();
      invalidate();
    }
  }

  private void tick() {
    if (state != RUNNING || engine == null) {
      return;
    }
    int result = engine.step();
    switch (result) {
      case SnakeEngine.CRASH_WALL:
        state = OVER;
        invalidate();
        listener.onCrash(true);
        return;
      case SnakeEngine.CRASH_SELF:
        state = OVER;
        invalidate();
        listener.onCrash(false);
        return;
      case SnakeEngine.EATEN:
        listener.onLetterEaten(engine.collected());
        break;
      case SnakeEngine.WORD_DONE:
        state = WORD_DONE;
        invalidate();
        listener.onLetterEaten(engine.collected());
        listener.onWordComplete();
        return;
      case SnakeEngine.WRONG:
        listener.onWrongLetter();
        break;
      default:
        break;
    }
    invalidate();
    schedule();
  }

  // ---------------------------------------------------------------- input

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = e.getX();
        downY = e.getY();
        swiped = false;
        return true;
      case MotionEvent.ACTION_MOVE:
        float dx = e.getX() - downX;
        float dy = e.getY() - downY;
        if (Math.max(Math.abs(dx), Math.abs(dy)) >= swipeThreshold) {
          if (Math.abs(dx) > Math.abs(dy)) {
            onSwipe(dx > 0 ? 1 : -1, 0);
          } else {
            onSwipe(0, dy > 0 ? 1 : -1);
          }
          // The next swipe is measured from here, so several turns fit in one gesture.
          downX = e.getX();
          downY = e.getY();
          swiped = true;
        }
        return true;
      case MotionEvent.ACTION_UP:
        if (!swiped) {
          performClick();
          if (state == PAUSED) {
            resume();
          }
        }
        return true;
      default:
        return true;
    }
  }

  @Override
  public boolean performClick() {
    return super.performClick();
  }

  private void onSwipe(int dx, int dy) {
    if (engine == null) {
      return;
    }
    if (state == PAUSED) {
      resume();
    }
    if (state == READY) {
      if (!wordSet || (dx == -engine.dirX() && dy == -engine.dirY())) {
        return;
      }
      engine.requestDirection(dx, dy);
      state = RUNNING;
      schedule();
      invalidate();
      return;
    }
    if (state == RUNNING) {
      engine.requestDirection(dx, dy);
    }
  }

  // ---------------------------------------------------------------- layout and drawing

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    if (w <= 0 || h <= 0) {
      return;
    }
    float density = getResources().getDisplayMetrics().density;
    int target = Math.max(1, Math.round(36 * density));
    cols = Math.max(MIN_CELLS, w / target);
    rows = Math.max(MIN_CELLS, h / target);
    cell = Math.max(1, Math.min(w / cols, h / rows));
    offX = (w - cell * cols) / 2;
    offY = (h - cell * rows) / 2;
    handler.removeCallbacks(tickRunnable);
    engine = new SnakeEngine(cols, rows, rnd);
    wordSet = false;
    pausedAfterWord = false;
    state = READY;
    listener.onBoardReady();
  }

  @Override
  protected void onDetachedFromWindow() {
    handler.removeCallbacks(tickRunnable);
    super.onDetachedFromWindow();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    if (engine == null || cell <= 0) {
      return;
    }
    float left = offX;
    float top = offY;
    float right = offX + cell * cols;
    float bottom = offY + cell * rows;

    fill.setStyle(Paint.Style.FILL);
    fill.setColor(0xFFFFFFFF);
    rect.set(left, top, right, bottom);
    canvas.drawRect(rect, fill);
    fill.setColor(0xFFF0F0F5);
    for (int x = 0; x < cols; x++) {
      for (int y = 0; y < rows; y++) {
        if (((x + y) & 1) == 0) {
          cellRect(x, y, 0f);
          canvas.drawRect(rect, fill);
        }
      }
    }
    stroke.setColor(Ui.BORDER);
    rect.set(left, top, right, bottom);
    canvas.drawRect(rect, stroke);

    List<SnakeEngine.Item> items = engine.items();
    for (int i = 0; i < items.size(); i++) {
      SnakeEngine.Item it = items.get(i);
      if (!it.eaten) {
        drawLetter(canvas, it);
      }
    }
    drawSnake(canvas);

    if (state == READY) {
      drawMessage(canvas, wordSet ? "Swipe to start" : "");
    } else if (state == PAUSED) {
      drawMessage(canvas, "Paused \u00B7 tap to continue");
    }
  }

  /** Sets rect to the cell (x, y) shrunk by the given inset in pixels. */
  private void cellRect(int x, int y, float inset) {
    float l = offX + x * cell + inset;
    float t = offY + y * cell + inset;
    rect.set(l, t, l + cell - 2 * inset, t + cell - 2 * inset);
  }

  private void drawLetter(Canvas canvas, SnakeEngine.Item it) {
    float radius = cell * 0.22f;
    cellRect(it.x, it.y, cell * 0.07f);
    fill.setStyle(Paint.Style.FILL);
    fill.setColor(it.flash ? Ui.RED_BG : 0xFFE0F2F1);
    canvas.drawRoundRect(rect, radius, radius, fill);
    stroke.setColor(it.flash ? Ui.RED : Ui.TEAL);
    canvas.drawRoundRect(rect, radius, radius, stroke);

    text.setColor(it.flash ? Ui.RED : Ui.TEXT);
    float size = cell * 0.58f;
    text.setTextSize(size);
    float width = text.measureText(it.letter);
    float max = cell * 0.78f;
    if (width > max) {
      size = size * max / width;
      text.setTextSize(size);
    }
    Paint.FontMetrics fm = text.getFontMetrics();
    float cx = rect.centerX();
    float cy = rect.centerY() - (fm.ascent + fm.descent) / 2f;
    canvas.drawText(it.letter, cx, cy, text);
  }

  private void drawSnake(Canvas canvas) {
    List<int[]> snake = engine.snake();
    float radius = cell * 0.28f;
    fill.setStyle(Paint.Style.FILL);
    for (int i = snake.size() - 1; i >= 0; i--) {
      int[] c = snake.get(i);
      cellRect(c[0], c[1], cell * 0.05f);
      fill.setColor(i == 0 ? Ui.PURPLE : Ui.GREEN);
      canvas.drawRoundRect(rect, radius, radius, fill);
    }
    // Two eyes on the head, looking in the moving direction.
    int[] head = snake.get(0);
    cellRect(head[0], head[1], 0f);
    float cx = rect.centerX();
    float cy = rect.centerY();
    int dx = engine.dirX();
    int dy = engine.dirY();
    float fwd = cell * 0.14f;
    float side = cell * 0.17f;
    float r = cell * 0.08f;
    fill.setColor(0xFFFFFFFF);
    canvas.drawCircle(cx + dx * fwd - dy * side, cy + dy * fwd + dx * side, r, fill);
    canvas.drawCircle(cx + dx * fwd + dy * side, cy + dy * fwd - dx * side, r, fill);
  }

  private void drawMessage(Canvas canvas, String msg) {
    if (msg.length() == 0) {
      return;
    }
    float density = getResources().getDisplayMetrics().density;
    text.setTextSize(18 * density);
    float w = text.measureText(msg);
    float cx = offX + cell * cols / 2f;
    float cy = offY + cell * rows / 2f;
    float padX = 18 * density;
    float padY = 14 * density;
    Paint.FontMetrics fm = text.getFontMetrics();
    rect.set(cx - w / 2f - padX, cy + fm.ascent - padY, cx + w / 2f + padX, cy + fm.descent + padY);
    fill.setStyle(Paint.Style.FILL);
    fill.setColor(0xDD1A1A1A);
    canvas.drawRoundRect(rect, 14 * density, 14 * density, fill);
    text.setColor(0xFFFFFFFF);
    canvas.drawText(msg, cx, cy, text);
  }
}
