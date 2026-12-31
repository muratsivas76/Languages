package net.murat.languages;

import java.util.List;
import java.util.Random;

/**
 * The rules of True or False Sprint, with no Android classes. A word of the target language is
 * shown with a meaning, and the player says whether the pair is right before the time of that
 * question runs out. The first question gives 30 seconds; every level (four right answers) makes
 * the time of a question 20 percent shorter, down to 3 seconds. A right answer is worth 10
 * points, and every fifth right answer in a row adds a bonus of 10. A wrong answer or a question
 * whose time runs out costs 5 points (never below zero), one of three lives and breaks the row.
 * The round ends when the lives are gone. Time is given in by the caller, so the engine can be
 * tested without a clock.
 */
final class SprintEngine {

  static final int START_LIVES = 3;
  static final int START_QUESTION_MS = 30000;
  static final int MIN_QUESTION_MS = 3000;
  /** Right answers needed for the next level. */
  static final int LEVEL_EVERY = 4;
  static final int POINTS = 10;
  static final int PENALTY = 5;
  static final int STREAK_EVERY = 5;
  static final int STREAK_BONUS = 10;

  /** One question: a meaning, a word and whether the two belong together. */
  static final class Card {
    final Entry entry;
    /** The meaning (source language text) that is shown. */
    final String meaning;
    /** The word (target language text) that is shown; it is wrong when truth is false. */
    final String shown;
    final boolean truth;

    Card(Entry entry, String meaning, String shown, boolean truth) {
      this.entry = entry;
      this.meaning = meaning;
      this.shown = shown;
      this.truth = truth;
    }

    @Override
    public String toString() {
      return meaning + " = " + shown + " (" + truth + ")";
    }
  }

  private int score;
  private int correct;
  private int wrong;
  private int streak;
  private int bestStreak;
  private int lives = START_LIVES;
  private int questionMs = START_QUESTION_MS;
  private long remainingBefore = START_QUESTION_MS;
  private long segmentStart;
  private boolean running;

  /** Starts a round: no score, full lives. Call startQuestion() for the first question. */
  void start(long now) {
    score = 0;
    correct = 0;
    wrong = 0;
    streak = 0;
    bestStreak = 0;
    lives = START_LIVES;
    questionMs = START_QUESTION_MS;
    remainingBefore = START_QUESTION_MS;
    segmentStart = now;
    running = false;
  }

  /** The level for a number of right answers, counted from 1. */
  static int levelFor(int rightAnswers) {
    return 1 + rightAnswers / LEVEL_EVERY;
  }

  /** The time given to a question at a level: 30 s at level 1, 20 percent less each level. */
  static int questionMillisFor(int level) {
    double ms = START_QUESTION_MS;
    for (int i = 1; i < level && ms > MIN_QUESTION_MS; i++) {
      ms = ms * 0.8;
    }
    return (int) Math.max(MIN_QUESTION_MS, Math.round(ms));
  }

  /** Starts the clock of a new question at the given time; the level decides its length. */
  void startQuestion(long now) {
    questionMs = questionMillisFor(level());
    remainingBefore = questionMs;
    segmentStart = now;
    running = true;
  }

  /** Time left for the current question. */
  long remaining(long now) {
    long used = running ? Math.max(0L, now - segmentStart) : 0L;
    return Math.max(0L, remainingBefore - used);
  }

  /** True when the time of the current question has run out. */
  boolean isTimedOut(long now) {
    return running && remaining(now) <= 0L;
  }

  /** True when no life is left. */
  boolean isOver() {
    return lives <= 0;
  }

  /** The time of the current question in milliseconds (for the time bar). */
  int questionMillis() {
    return questionMs;
  }

  void pause(long now) {
    if (running) {
      remainingBefore = remaining(now);
      running = false;
    }
  }

  void resume(long now) {
    if (!running && remainingBefore > 0L && lives > 0) {
      segmentStart = now;
      running = true;
    }
  }

  /** The time of the question ran out: it counts as a wrong answer. */
  void timeout() {
    running = false;
    penalize();
  }

  /**
   * Makes the next question from the pool. The pair is right in about half of the cases; a wrong
   * pair shows the word of another line that is not a valid answer. The same line never comes
   * twice in a row.
   */
  static Card makeCard(List<Entry> pool, Vocabulary v, Random rnd, Entry previous) {
    Entry e = pool.get(rnd.nextInt(pool.size()));
    if (pool.size() > 1) {
      int guard = 0;
      while (e == previous && guard < 20) {
        e = pool.get(rnd.nextInt(pool.size()));
        guard++;
      }
    }
    boolean truth = rnd.nextBoolean();
    String shown = e.target.trim();
    if (!truth) {
      List<Entry> d = v.distractors(e, 1, rnd);
      if (d.isEmpty()) {
        truth = true;
      } else {
        shown = d.get(0).target.trim();
      }
    }
    return new Card(e, e.source.trim(), shown, truth);
  }

  /** Handles the answer; returns true when it was right. */
  boolean answer(Card card, boolean saidTrue) {
    if (card.truth == saidTrue) {
      correct++;
      streak++;
      bestStreak = Math.max(bestStreak, streak);
      score += POINTS;
      if (streak % STREAK_EVERY == 0) {
        score += STREAK_BONUS;
      }
      return true;
    }
    penalize();
    return false;
  }

  private void penalize() {
    wrong++;
    streak = 0;
    lives--;
    score = Math.max(0, score - PENALTY);
  }

  int score() {
    return score;
  }

  int correct() {
    return correct;
  }

  int wrong() {
    return wrong;
  }

  int lives() {
    return lives;
  }

  int level() {
    return levelFor(correct);
  }

  int streak() {
    return streak;
  }

  int bestStreak() {
    return bestStreak;
  }

  @Override
  public String toString() {
    return "SprintEngine[score=" + score + ", correct=" + correct + ", wrong=" + wrong
        + ", lives=" + lives + ", level=" + level() + ", streak=" + streak + "]";
  }
}
