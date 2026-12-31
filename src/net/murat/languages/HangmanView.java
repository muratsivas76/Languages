package net.murat.languages;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * Draws the gallows of the Hangman game. The figure grows with the number of wrong guesses
 * (head, body, two arms, two legs); at the sixth wrong guess it turns red.
 */
final class HangmanView extends View {

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private int wrong;

  HangmanView(Context context) {
    super(context);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeCap(Paint.Cap.ROUND);
  }

  /** Sets the number of wrong guesses (0 to HangmanEngine.MAX_WRONG) and redraws. */
  void setWrong(int count) {
    wrong = count;
    invalidate();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    int w = getWidth();
    int h = getHeight();
    if (w <= 0 || h <= 0) {
      return;
    }
    float s = Math.min(w, h) / 100f;
    float ox = (w - 100f * s) / 2f;
    float oy = (h - 100f * s) / 2f;
    paint.setStrokeWidth(3f * s);

    // The gallows is always there.
    paint.setColor(Ui.MUTED);
    line(canvas, ox, oy, s, 10, 95, 60, 95);
    line(canvas, ox, oy, s, 25, 95, 25, 10);
    line(canvas, ox, oy, s, 25, 10, 65, 10);
    line(canvas, ox, oy, s, 65, 10, 65, 22);

    paint.setColor(wrong >= HangmanEngine.MAX_WRONG ? Ui.RED : Ui.TEXT);
    if (wrong >= 1) {
      canvas.drawCircle(ox + 65f * s, oy + 30f * s, 8f * s, paint);
    }
    if (wrong >= 2) {
      line(canvas, ox, oy, s, 65, 38, 65, 64);
    }
    if (wrong >= 3) {
      line(canvas, ox, oy, s, 65, 45, 53, 56);
    }
    if (wrong >= 4) {
      line(canvas, ox, oy, s, 65, 45, 77, 56);
    }
    if (wrong >= 5) {
      line(canvas, ox, oy, s, 65, 64, 54, 82);
    }
    if (wrong >= 6) {
      line(canvas, ox, oy, s, 65, 64, 76, 82);
    }
  }

  private void line(Canvas canvas, float ox, float oy, float s, float x1, float y1, float x2,
      float y2) {
    canvas.drawLine(ox + x1 * s, oy + y1 * s, ox + x2 * s, oy + y2 * s, paint);
  }
}
