package net.murat.languages;

import android.media.AudioManager;
import android.media.ToneGenerator;

/**
 * The short "wrong" beep of the games. It uses the tone generator of the phone, so the app needs
 * no sound file and no hand-made audio buffer. The tone follows the media volume. Every failure
 * is swallowed: a phone that cannot play the tone simply stays silent.
 */
final class ErrorTone {

  private static final int MILLIS = 250;

  private ToneGenerator generator;

  ErrorTone() {
    try {
      generator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
    } catch (RuntimeException e) {
      generator = null;
    }
  }

  /** Plays the beep from the beginning; does nothing when there is no sound. */
  void play() {
    ToneGenerator g = generator;
    if (g == null) {
      return;
    }
    try {
      g.startTone(ToneGenerator.TONE_PROP_NACK, MILLIS);
    } catch (RuntimeException e) {
      // The game goes on without sound.
    }
  }

  void release() {
    ToneGenerator g = generator;
    generator = null;
    if (g != null) {
      try {
        g.release();
      } catch (RuntimeException e) {
        // nothing to do
      }
    }
  }
}
