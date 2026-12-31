package net.murat.languages;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

/**
 * The playing field of the Picture Puzzle game: a square grid of picture pieces. A piece is
 * moved either by touching it and then touching another piece (the two swap), or by dragging
 * it onto another piece. The rules live in PuzzleEngine.
 */
final class PuzzleBoard extends View {

  private static final int BACK = 0xFF1B1B2B;

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF dst = new RectF();
  private final Rect src = new Rect();
  private final float density;
  private final float dragSlop;
  private final Runnable clearFlash = new Runnable() {
    @Override
    public void run() {
      wrongFlash = false;
      invalidate();
    }
  };

  private Bitmap bitmap;
  private PuzzleEngine engine;
  private boolean locked;
  private boolean peek;
  private boolean wrongFlash;
  private int selected = -1;

  private int downCell = -1;
  private boolean dragging;
  private float dragX;
  private float dragY;
  private float downX;
  private float downY;

  PuzzleBoard(Context context) {
    super(context);
    density = context.getResources().getDisplayMetrics().density;
    dragSlop = 10 * density;
    bitmapPaint.setFilterBitmap(true);
    fill.setStyle(Paint.Style.FILL);
    stroke.setStyle(Paint.Style.STROKE);
  }

  // ---------------------------------------------------------------- control from the screen

  /** A new picture. The board keeps the bitmap until the next one comes. */
  void setPuzzle(Bitmap picture, PuzzleEngine rules) {
    bitmap = picture;
    engine = rules;
    selected = -1;
    downCell = -1;
    dragging = false;
    locked = false;
    peek = false;
    wrongFlash = false;
    invalidate();
  }

  /** A locked board shows the finished picture and ignores touches. */
  void setLocked(boolean on) {
    locked = on;
    selected = -1;
    dragging = false;
    invalidate();
  }

  /** While true the whole finished picture is shown instead of the pieces. */
  void setPeek(boolean on) {
    peek = on;
    invalidate();
  }

  /** A red frame for a short moment: the picture is not complete yet. */
  void flashWrong() {
    wrongFlash = true;
    handler.removeCallbacks(clearFlash);
    handler.postDelayed(clearFlash, 400);
    invalidate();
  }

  void release() {
    handler.removeCallbacks(clearFlash);
    bitmap = null;
    engine = null;
  }

  // ---------------------------------------------------------------- drawing

  @Override
  protected void onDraw(Canvas canvas) {
    int w = getWidth();
    int h = getHeight();
    int side = Math.min(w, h);
    float ox = (w - side) / 2f;
    float oy = (h - side) / 2f;
    dst.set(ox, oy, ox + side, oy + side);
    fill.setColor(BACK);
    canvas.drawRect(dst, fill);
    Bitmap bmp = bitmap;
    PuzzleEngine eng = engine;
    if (bmp == null || eng == null || side <= 0) {
      return;
    }
    if (peek) {
      canvas.drawBitmap(bmp, null, dst, bitmapPaint);
      return;
    }
    int n = eng.size();
    float cs = side / (float) n;
    float gap = (locked ? 0f : 1.5f) * density;
    for (int cell = 0; cell < n * n; cell++) {
      if (dragging && cell == downCell) {
        continue; // this piece is in the finger
      }
      cellRect(ox, oy, cs, n, cell, gap);
      pieceSource(bmp, n, eng.pieceAt(cell));
      canvas.drawBitmap(bmp, src, dst, bitmapPaint);
    }
    if (selected >= 0) {
      cellRect(ox, oy, cs, n, selected, gap);
      stroke.setColor(Ui.PURPLE);
      stroke.setStrokeWidth(4 * density);
      canvas.drawRect(dst, stroke);
    }
    if (dragging && downCell >= 0) {
      int target = cellAt(dragX, dragY);
      if (target >= 0 && target != downCell) {
        cellRect(ox, oy, cs, n, target, gap);
        stroke.setColor(Ui.TEAL);
        stroke.setStrokeWidth(4 * density);
        canvas.drawRect(dst, stroke);
      }
      // The dragged piece follows the finger, a little see-through.
      dst.set(dragX - cs / 2f, dragY - cs / 2f, dragX + cs / 2f, dragY + cs / 2f);
      pieceSource(bmp, n, eng.pieceAt(downCell));
      bitmapPaint.setAlpha(210);
      canvas.drawBitmap(bmp, src, dst, bitmapPaint);
      bitmapPaint.setAlpha(255);
    }
    if (wrongFlash) {
      dst.set(ox, oy, ox + side, oy + side);
      stroke.setColor(Ui.RED);
      stroke.setStrokeWidth(6 * density);
      canvas.drawRect(dst, stroke);
    }
  }

  /** Puts the rectangle of a cell into dst. */
  private void cellRect(float ox, float oy, float cs, int n, int cell, float gap) {
    int col = cell % n;
    int row = cell / n;
    dst.set(ox + col * cs + gap, oy + row * cs + gap,
        ox + (col + 1) * cs - gap, oy + (row + 1) * cs - gap);
  }

  /** Puts the part of the bitmap that belongs to a piece into src. */
  private void pieceSource(Bitmap bmp, int n, int piece) {
    int bw = bmp.getWidth();
    int bh = bmp.getHeight();
    int col = piece % n;
    int row = piece / n;
    src.set(col * bw / n, row * bh / n, (col + 1) * bw / n, (row + 1) * bh / n);
  }

  /** The cell under a point, or -1 when the point is outside the grid. */
  private int cellAt(float x, float y) {
    PuzzleEngine eng = engine;
    if (eng == null) {
      return -1;
    }
    int w = getWidth();
    int h = getHeight();
    int side = Math.min(w, h);
    float px = x - (w - side) / 2f;
    float py = y - (h - side) / 2f;
    if (px < 0 || py < 0 || px >= side || py >= side) {
      return -1;
    }
    int n = eng.size();
    float cs = side / (float) n;
    int col = Math.min(n - 1, (int) (px / cs));
    int row = Math.min(n - 1, (int) (py / cs));
    return row * n + col;
  }

  // ---------------------------------------------------------------- touch

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    if (locked || peek || engine == null || bitmap == null) {
      return true;
    }
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = e.getX();
        downY = e.getY();
        downCell = cellAt(downX, downY);
        dragging = false;
        return true;
      case MotionEvent.ACTION_MOVE:
        if (downCell < 0) {
          return true;
        }
        if (!dragging && Math.max(Math.abs(e.getX() - downX), Math.abs(e.getY() - downY))
            >= dragSlop) {
          dragging = true;
          selected = -1;
        }
        if (dragging) {
          dragX = e.getX();
          dragY = e.getY();
          invalidate();
        }
        return true;
      case MotionEvent.ACTION_UP:
        finishTouch(e.getX(), e.getY());
        return true;
      case MotionEvent.ACTION_CANCEL:
        dragging = false;
        downCell = -1;
        invalidate();
        return true;
      default:
        return true;
    }
  }

  private void finishTouch(float x, float y) {
    PuzzleEngine eng = engine;
    if (eng != null && downCell >= 0) {
      if (dragging) {
        int target = cellAt(x, y);
        if (target >= 0 && target != downCell) {
          eng.swap(downCell, target);
        }
      } else {
        performClick();
        if (selected < 0) {
          selected = downCell;
        } else if (selected == downCell) {
          selected = -1;
        } else {
          eng.swap(selected, downCell);
          selected = -1;
        }
      }
    }
    dragging = false;
    downCell = -1;
    invalidate();
  }

  @Override
  public boolean performClick() {
    return super.performClick();
  }
}
