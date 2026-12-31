package net.murat.languages;

/**
 * The rules of the Falling Words game, with no Android classes. One word falls at a time; every
 * correct key is worth 5 points, every wrong key costs 5 points (never below zero). A word that
 * reaches the bottom line costs a life, and the round ends when the lives are gone. Time is
 * given in by the caller, so the engine can be tested without a clock.
 */
final class FallEngine {

  static final int START_LIVES = 3;
  /** Right answers needed for the next level (only a number to show; the speed rises at each one). */
  static final int LEVEL_EVERY = 3;
  static final int POINTS = 5;
  static final int START_FALL_MS = 9000;
  static final int MIN_FALL_MS = 3500;
  static final int SPEED_UP_MS = 300;

  /** Results of press(). */
  static final int NONE = 0;
  static final int CORRECT = 1;
  static final int WRONG = 2;
  static final int WORD_DONE = 3;

  private int score;
  private int words;
  private int lives = START_LIVES;
  private FallWords.Prepared word;
  private int typed;
  private boolean resolved = true;
  private int fallMs = START_FALL_MS;
  private long elapsedBefore;
  private long segmentStart;
  private boolean running;

  /** A new round: no score, full lives, no word. */
  void reset() {
    score = 0;
    words = 0;
    lives = START_LIVES;
    word = null;
    typed = 0;
    resolved = true;
    running = false;
    elapsedBefore = 0;
  }

  /** Starts the fall of a new word at the given time. */
  void startWord(FallWords.Prepared w, long now) {
    word = w;
    typed = 0;
    resolved = false;
    fallMs = Math.max(MIN_FALL_MS, START_FALL_MS - SPEED_UP_MS * words);
    elapsedBefore = 0;
    segmentStart = now;
    running = true;
  }

  /** Handles one pressed key (a single code point as a string). */
  int press(String key) {
    if (word == null || resolved) {
      return NONE;
    }
    if (word.keys.get(typed).equals(key)) {
      typed++;
      score += POINTS;
      if (typed >= word.keys.size()) {
        resolved = true;
        running = false;
        words++;
        return WORD_DONE;
      }
      return CORRECT;
    }
    score = Math.max(0, score - POINTS);
    return WRONG;
  }

  /** How far the word has fallen, from 0.0 (top) to 1.0 (at the line). */
  float fraction(long now) {
    if (word == null) {
      return 0f;
    }
    long elapsed = elapsedBefore + (running ? Math.max(0L, now - segmentStart) : 0L);
    return Math.min(1f, (float) elapsed / fallMs);
  }

  /** True when the falling word has reached the line and was not finished. */
  boolean isMissed(long now) {
    return word != null && !resolved && fraction(now) >= 1f;
  }

  void pause(long now) {
    if (running) {
      elapsedBefore += Math.max(0L, now - segmentStart);
      running = false;
    }
  }

  void resume(long now) {
    if (word != null && !resolved && !running) {
      segmentStart = now;
      running = true;
    }
  }

  /** The word reached the line: one life is lost. Returns true when no life is left. */
  boolean miss() {
    if (resolved) {
      return lives <= 0;
    }
    resolved = true;
    running = false;
    lives--;
    return lives <= 0;
  }

  int score() {
    return score;
  }

  /** The level to show, counted from 1. */
  int level() {
    return 1 + words / LEVEL_EVERY;
  }

  int words() {
    return words;
  }

  int lives() {
    return lives;
  }

  /** Number of keys of the current word that were pressed correctly. */
  int typed() {
    return typed;
  }

  /** Number of complete letters of the current word (for the green colouring). */
  int unitsDone() {
    return word == null ? 0 : word.unitsDone(typed);
  }

  FallWords.Prepared word() {
    return word;
  }

  boolean isResolved() {
    return resolved;
  }

  int fallMillis() {
    return fallMs;
  }

  @Override
  public String toString() {
    return "FallEngine[score=" + score + ", words=" + words + ", lives=" + lives + ", typed="
        + typed + ", word=" + word + ", resolved=" + resolved + "]";
  }
}
