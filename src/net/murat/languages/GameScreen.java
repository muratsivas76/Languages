package net.murat.languages;

import android.view.View;

/**
 * What the host Activity needs from a game screen of the Games menu. The older games
 * (Letter Snake, Falling Words, Picture Puzzle) are handled directly by the host; every newer
 * game implements this interface, so the host needs only one field and one set of calls.
 */
interface GameScreen {

  /** The view to show with setContentView. */
  View getView();

  /** Back arrow and system back action. */
  void requestQuit();

  /** The app leaves the screen: timers stop and the score stays safe. */
  void pause();

  /** Saves the score, stops every timer and the sound; the screen is not used afterwards. */
  void release();
}
