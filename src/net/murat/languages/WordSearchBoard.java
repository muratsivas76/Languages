package net.murat.languages;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Locale;

/**
 * The playing field of Word Search: a square grid of letters. The finger draws a straight line
 * over the letters; when it is lifted the line is given to the listener, which asks the rules.
 * Found words stay marked with a coloured band. The rules live in WordSearchEngine.
 */
final class WordSearchBoard extends View {

  /** Receives a marked line: start cell, direction and number of cells. */
  interface Listener {
    void onSelected(int row, int col, int dr, int dc, int length);
  }

  private static final int[] BAND_COLORS = {
      0x886A1B9A, 0x8800838F, 0x88EF6C00, 0x881565C0, 0x88388E3C, 0x88C2185B};

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();
  private final float density;
  private final boolean rtl;
  private final Runnable clearHint = new Runnable() {
    @Override
    public void run() {
      hintRow = -1;
      invalidate();
    }
  };

  private WordSearchEngine engine;
  private Listener listener;
  private boolean locked;
  private boolean dragging;
  private int startRow;
  private int startCol;
  private int selDr;
  private int selDc;
  private int selLen;
  private int hintRow = -1;
  private int hintCol = -1;

  WordSearchBoard(Context context, boolean rtl) {
    super(context);
    this.rtl = rtl;
    density = context.getResources().getDisplayMetrics().density;
    band.setStyle(Paint.Style.STROKE);
    band.setStrokeCap(Paint.Cap.ROUND);
    fill.setStyle(Paint.Style.FILL);
    letter.setTextAlign(Paint.Align.CENTER);
    letter.setFakeBoldText(true);
  }

  void setListener(Listener l) {
    listener = l;
  }

  /** A new grid. */
  void setEngine(WordSearchEngine e) {
    engine = e;
    locked = false;
    dragging = false;
    selLen = 0;
    hintRow = -1;
    invalidate();
  }

  /** A locked board ignores touches (the grid is finished). */
  void setLocked(boolean on) {
    locked = on;
    dragging = false;
    selLen = 0;
    invalidate();
  }

  /** Marks the first letter of a word for two seconds. */
  void showHint(int row, int col) {
    hintRow = row;
    hintCol = col;
    handler.removeCallbacks(clearHint);
    handler.postDelayed(clearHint, 2000);
    invalidate();
  }

  void release() {
    handler.removeCallbacks(clearHint);
    engine = null;
    listener = null;
  }

  // ---------------------------------------------------------------- drawing

  @Override
  protected void onDraw(Canvas canvas) {
    WordSearchEngine eng = engine;
    int w = getWidth();
    int h = getHeight();
    int side = Math.min(w, h);
    if (eng == null || side <= 0 || eng.size() == 0) {
      return;
    }
    float ox = (w - side) / 2f;
    float oy = (h - side) / 2f;
    int n = eng.size();
    float cs = side / (float) n;

    fill.setColor(Ui.CARD);
    rect.set(ox, oy, ox + side, oy + side);
    canvas.drawRoundRect(rect, 12 * density, 12 * density, fill);

    // Bands of the found words, then the line that is being drawn.
    List<WordSearchEngine.Placed> words = eng.words();
    for (int i = 0; i < words.size(); i++) {
      WordSearchEngine.Placed p = words.get(i);
      if (p.found) {
        drawBand(canvas, ox, oy, cs, p.row, p.col, p.dr, p.dc, p.length(),
            BAND_COLORS[i % BAND_COLORS.length]);
      }
    }
    if (dragging && selLen > 0) {
      drawBand(canvas, ox, oy, cs, startRow, startCol, selDr, selDc, selLen, 0x66FFB300);
    }
    if (hintRow >= 0) {
      fill.setColor(0x88FFB300);
      canvas.drawCircle(ox + (hintCol + 0.5f) * cs, oy + (hintRow + 0.5f) * cs, cs * 0.46f, fill);
    }

    letter.setTextSize(cs * 0.5f);
    letter.setColor(Ui.TEXT);
    Paint.FontMetrics fm = letter.getFontMetrics();
    float baseShift = -(fm.ascent + fm.descent) / 2f;
    for (int r = 0; r < n; r++) {
      for (int c = 0; c < n; c++) {
        String t = eng.cell(r, c);
        if (!rtl) {
          t = t.toUpperCase(Locale.ROOT);
        }
        canvas.drawText(t, ox + (c + 0.5f) * cs, oy + (r + 0.5f) * cs + baseShift, letter);
      }
    }
  }

  private void drawBand(Canvas canvas, float ox, float oy, float cs, int row, int col, int dr,
      int dc, int len, int color) {
    band.setColor(color);
    band.setStrokeWidth(cs * 0.78f);
    float x1 = ox + (col + 0.5f) * cs;
    float y1 = oy + (row + 0.5f) * cs;
    float x2 = ox + (col + dc * (len - 1) + 0.5f) * cs;
    float y2 = oy + (row + dr * (len - 1) + 0.5f) * cs;
    canvas.drawLine(x1, y1, x2, y2, band);
  }

  // ---------------------------------------------------------------- touch

  /** The cell under a point; a point outside the grid is moved to the nearest cell. */
  private int[] cellAt(float x, float y) {
    int w = getWidth();
    int h = getHeight();
    int side = Math.min(w, h);
    int n = engine.size();
    float cs = side / (float) n;
    float px = x - (w - side) / 2f;
    float py = y - (h - side) / 2f;
    int col = (int) Math.floor(px / cs);
    int row = (int) Math.floor(py / cs);
    col = Math.max(0, Math.min(n - 1, col));
    row = Math.max(0, Math.min(n - 1, row));
    return new int[] {row, col};
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    WordSearchEngine eng = engine;
    if (locked || eng == null || eng.size() == 0) {
      return true;
    }
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: {
        int[] cell = cellAt(e.getX(), e.getY());
        startRow = cell[0];
        startCol = cell[1];
        selDr = 0;
        selDc = 0;
        selLen = 1;
        dragging = true;
        invalidate();
        return true;
      }
      case MotionEvent.ACTION_MOVE: {
        if (!dragging) {
          return true;
        }
        int[] cell = cellAt(e.getX(), e.getY());
        int[] line = eng.snap(startRow, startCol, cell[0], cell[1]);
        selDr = line[0];
        selDc = line[1];
        selLen = line[2];
        invalidate();
        return true;
      }
      case MotionEvent.ACTION_UP: {
        performClick();
        if (dragging && selLen >= 2 && listener != null) {
          int r = startRow;
          int c = startCol;
          int dr = selDr;
          int dc = selDc;
          int len = selLen;
          dragging = false;
          selLen = 0;
          invalidate();
          listener.onSelected(r, c, dr, dc, len);
        } else {
          dragging = false;
          selLen = 0;
          invalidate();
        }
        return true;
      }
      case MotionEvent.ACTION_CANCEL:
        dragging = false;
        selLen = 0;
        invalidate();
        return true;
      default:
        return true;
    }
  }

  @Override
  public boolean performClick() {
    return super.performClick();
  }
}
