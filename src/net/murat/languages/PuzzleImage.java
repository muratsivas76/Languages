package net.murat.languages;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Draws the picture of the Picture Puzzle game: a coloured background with random circles and
 * stripes (so that every piece looks different), the emoji of the word when there is one, and
 * the word itself in big letters. Nothing is read from a file; the bitmap is made in memory.
 */
final class PuzzleImage {

  static final int SIZE = 512;

  private static final int TEXT_MAX_WIDTH = 440;

  private PuzzleImage() {
  }

  /**
   * @param word the target word as it is written in the language
   * @param emoji the emoji of the word, or null when it has none or should not be shown
   */
  static Bitmap make(String word, String emoji, Random rnd) {
    Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bmp);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Background: a diagonal blend of two colours that are not too close to each other.
    float h0 = rnd.nextFloat() * 360f;
    float h1 = (h0 + 50f + rnd.nextFloat() * 90f) % 360f;
    int c0 = Color.HSVToColor(new float[] {h0, 0.55f, 0.95f});
    int c1 = Color.HSVToColor(new float[] {h1, 0.70f, 0.55f});
    p.setShader(new LinearGradient(0, 0, SIZE, SIZE, c0, c1, Shader.TileMode.CLAMP));
    canvas.drawRect(0, 0, SIZE, SIZE, p);
    p.setShader(null);

    // Circles and stripes give each piece its own look.
    p.setStyle(Paint.Style.FILL);
    for (int i = 0; i < 10; i++) {
      boolean light = (i % 2) == 0;
      p.setColor(light ? Color.argb(55, 255, 255, 255) : Color.argb(45, 0, 0, 0));
      canvas.drawCircle(rnd.nextInt(SIZE), rnd.nextInt(SIZE), 35 + rnd.nextInt(120), p);
    }
    p.setStyle(Paint.Style.STROKE);
    for (int i = 0; i < 7; i++) {
      p.setStrokeWidth(8 + rnd.nextInt(22));
      p.setColor(Color.argb(60, 255, 255, 255));
      float x = rnd.nextInt(SIZE + 200) - 100;
      float y = rnd.nextInt(SIZE + 200) - 100;
      canvas.drawLine(x, y, x + 300 + rnd.nextInt(300), y + 200 + rnd.nextInt(300), p);
    }

    // A frame, so the pieces on the edge are different from the ones inside.
    p.setStrokeWidth(12);
    p.setColor(Color.argb(210, 255, 255, 255));
    canvas.drawRect(6, 6, SIZE - 6, SIZE - 6, p);

    boolean hasEmoji = emoji != null && emoji.length() > 0 && p.hasGlyph(emoji);
    if (hasEmoji) {
      Paint e = new Paint(Paint.ANTI_ALIAS_FLAG);
      e.setTextAlign(Paint.Align.CENTER);
      e.setTextSize(200f);
      Paint.FontMetrics fm = e.getFontMetrics();
      float base = 190f - (fm.ascent + fm.descent) / 2f;
      canvas.drawText(emoji, SIZE / 2f, base, e);
    }
    drawWord(canvas, word == null ? "" : word, hasEmoji ? 395f : SIZE / 2f);
    return bmp;
  }

  /** White letters with a dark outline, as big as the picture allows. */
  private static void drawWord(Canvas canvas, String word, float centerY) {
    Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    t.setTextAlign(Paint.Align.CENTER);
    t.setTypeface(Typeface.DEFAULT_BOLD);
    float size = 150f;
    t.setTextSize(size);
    while (size > 40f && t.measureText(word) > TEXT_MAX_WIDTH) {
      size -= 4f;
      t.setTextSize(size);
    }
    Paint.FontMetrics fm = t.getFontMetrics();
    float base = centerY - (fm.ascent + fm.descent) / 2f;
    t.setStyle(Paint.Style.STROKE);
    t.setStrokeJoin(Paint.Join.ROUND);
    t.setStrokeWidth(size * 0.14f);
    t.setColor(Color.argb(220, 20, 20, 40));
    canvas.drawText(word, SIZE / 2f, base, t);
    t.setStyle(Paint.Style.FILL);
    t.setColor(Color.WHITE);
    canvas.drawText(word, SIZE / 2f, base, t);
  }
}
