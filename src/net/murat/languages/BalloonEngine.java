package net.murat.languages;

import java.util.List;

/**
 * The rules of Word Balloons, with no Android classes. A meaning is shown and four balloons with
 * words of the target language rise one after the other; only one word is right. The right
 * balloon is worth 10 points, a wrong one costs 5 (never below zero) and is gone. When the right
 * balloon reaches the top, a life is lost; the round ends when the three lives are gone. Each
 * right answer makes the next balloons a little faster. Time is given in by the caller.
 */
final class BalloonEngine {

  static final int START_LIVES = 3;
  static final int OPTIONS = 4;
  /** Right answers needed for the next level (only a number to show; the speed rises at each one). */
  static final int LEVEL_EVERY = 3;
  static final int POINTS = 10;
  static final int PENALTY = 5;
  static final int START_RISE_MS = 9000;
  static final int MIN_RISE_MS = 3800;
  static final int SPEED_UP_MS = 250;
  /** Each balloon starts this part of a rise time after the one before it. */
  static final float STAGGER = 0.16f;

  /** Results of pop(). */
  static final int NONE = 0;
  static final int CORRECT = 1;
  static final int WRONG = 2;

  private int score;
  private int answered;
  private int lives = START_LIVES;
  private Entry question;
  private List<Entry> options;
  private int correctIndex = -1;
  private int[] rank;
  private boolean[] popped;
  private boolean resolved = true;
  private int riseMs = START_RISE_MS;
  private long elapsedBefore;
  private long segmentStart;
  private boolean running;

  /** A new round: no score, full lives, no question. */
  void reset() {
    score = 0;
    answered = 0;
    lives = START_LIVES;
    question = null;
    options = null;
    correctIndex = -1;
    rank = null;
    popped = null;
    resolved = true;
    running = false;
    elapsedBefore = 0;
  }

  /**
   * Starts a question at the given time. rank[i] says how early balloon i starts rising
   * (0 is first); it is a permutation of 0 to options.size() - 1.
   */
  void startQuestion(Entry q, List<Entry> opts, int correct, int[] startRank, long now) {
    question = q;
    options = opts;
    correctIndex = correct;
    rank = startRank;
    popped = new boolean[opts.size()];
    resolved = false;
    riseMs = Math.max(MIN_RISE_MS, START_RISE_MS - SPEED_UP_MS * answered);
    elapsedBefore = 0;
    segmentStart = now;
    running = true;
  }

  /** A balloon was touched. */
  int pop(int index) {
    if (question == null || resolved || index < 0 || index >= popped.length || popped[index]) {
      return NONE;
    }
    if (index == correctIndex) {
      resolved = true;
      running = false;
      popped[index] = true;
      score += POINTS;
      answered++;
      return CORRECT;
    }
    popped[index] = true;
    score = Math.max(0, score - PENALTY);
    return WRONG;
  }

  /** How far balloon i has risen: 0.0 is the bottom edge, 1.0 is gone over the top. */
  float progress(int index, long now) {
    if (question == null || rank == null || index < 0 || index >= rank.length) {
      return 0f;
    }
    long elapsed = elapsedBefore + (running ? Math.max(0L, now - segmentStart) : 0L);
    float start = rank[index] * STAGGER * riseMs;
    float p = (elapsed - start) / riseMs;
    return Math.max(0f, Math.min(1f, p));
  }

  /** True when the right balloon has gone over the top and was not popped. */
  boolean isMissed(long now) {
    return question != null && !resolved && progress(correctIndex, now) >= 1f;
  }

  /** The right balloon escaped: one life is lost. Returns true when no life is left. */
  boolean miss() {
    if (resolved) {
      return lives <= 0;
    }
    resolved = true;
    running = false;
    lives--;
    return lives <= 0;
  }

  void pause(long now) {
    if (running) {
      elapsedBefore += Math.max(0L, now - segmentStart);
      running = false;
    }
  }

  void resume(long now) {
    if (question != null && !resolved && !running) {
      segmentStart = now;
      running = true;
    }
  }

  int score() {
    return score;
  }

  /** The level to show, counted from 1. */
  int level() {
    return 1 + answered / LEVEL_EVERY;
  }

  int answered() {
    return answered;
  }

  int lives() {
    return lives;
  }

  Entry question() {
    return question;
  }

  Entry option(int index) {
    return options.get(index);
  }

  int optionCount() {
    return options == null ? 0 : options.size();
  }

  int correctIndex() {
    return correctIndex;
  }

  int rank(int index) {
    return rank[index];
  }

  boolean isPopped(int index) {
    return popped != null && index >= 0 && index < popped.length && popped[index];
  }

  boolean isResolved() {
    return resolved;
  }

  int riseMillis() {
    return riseMs;
  }

  @Override
  public String toString() {
    return "BalloonEngine[score=" + score + ", answered=" + answered + ", lives=" + lives
        + ", question=" + question + ", resolved=" + resolved + "]";
  }
}
