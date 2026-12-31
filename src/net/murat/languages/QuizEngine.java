package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Runs one practice session: picks the words (weak words are more likely), builds multiple
 * choice questions, scores the answers and writes them to the progress store.
 */
public final class QuizEngine {

  /** Longest sentence (in words) used by the ordering exercise. */
  public static final int MAX_ORDER_WORDS = 12;

  private final Vocabulary vocab;
  private final ProgressStore store;
  private final int choices;
  private final Random rnd;
  private final boolean reverse;
  private final int minWords;
  private final List<Entry> plan = new ArrayList<Entry>();

  private int questionsWanted;
  private int reviewFirst;
  private int next;
  private int answered;
  private int correct;
  private boolean finished;

  public QuizEngine(Vocabulary vocab, ProgressStore store, int choices, int questions, Random rnd) {
    this(vocab, store, choices, questions, rnd, false);
  }

  /** @param reverse true to show the target text and ask for the Turkish meaning */
  public QuizEngine(Vocabulary vocab, ProgressStore store, int choices, int questions, Random rnd,
      boolean reverse) {
    this(vocab, store, choices, questions, rnd, reverse, 0);
  }

  /**
   * Engine for exercises that need whole entries (typed answer, sentence ordering).
   *
   * @param minWords minimum number of target words an entry must have, 0 for any entry
   */
  public static QuizEngine forEntries(Vocabulary vocab, ProgressStore store, int questions,
      Random rnd, int minWords) {
    return new QuizEngine(vocab, store, 2, questions, rnd, false, minWords);
  }

  private QuizEngine(Vocabulary vocab, ProgressStore store, int choices, int questions,
      Random rnd, boolean reverse, int minWords) {
    this.minWords = minWords;
    this.reverse = reverse;
    this.vocab = vocab;
    this.store = store;
    this.choices = Math.max(2, choices);
    this.rnd = rnd;
    this.questionsWanted = questions;
    buildPlan(questions);
  }

  /**
   * Makes up to this many questions of the session come from entries that were answered wrong
   * more often than right before. Call right after creating the engine, before the first question.
   */
  public void setReviewFirst(int count) {
    if (next != 0) {
      return;
    }
    reviewFirst = Math.max(0, count);
    plan.clear();
    buildPlan(questionsWanted);
  }

  /** A session needs at least two entries to offer a choice. */
  public static boolean canStart(Vocabulary v) {
    return v != null && v.size() >= 2;
  }

  public int total() {
    return plan.size();
  }

  /** Number of the question handed out last (1-based), 0 before the first one. */
  public int position() {
    return next;
  }

  public int answeredCount() {
    return answered;
  }

  public int correctCount() {
    return correct;
  }

  public boolean hasNext() {
    return next < plan.size();
  }

  /** Builds the next question, or returns null when the session is over. */
  public Question next() {
    if (next >= plan.size()) {
      return null;
    }
    Entry e = plan.get(next++);
    List<Entry> wrong = reverse ? vocab.sourceDistractors(e, choices - 1, rnd)
        : vocab.distractors(e, choices - 1, rnd);
    String right = reverse ? e.source : e.target;
    List<String> opts = new ArrayList<String>();
    opts.add(right);
    for (int i = 0; i < wrong.size(); i++) {
      opts.add(reverse ? wrong.get(i).source : wrong.get(i).target);
    }
    Collections.shuffle(opts, rnd);
    int idx = opts.indexOf(right);
    return new Question(e, opts.toArray(new String[opts.size()]), idx, reverse);
  }

  /** Hands out the next planned entry, or null when the session is over. */
  public Entry nextEntry() {
    if (next >= plan.size()) {
      return null;
    }
    return plan.get(next++);
  }

  /** Scores an answer given outside of multiple choice. Returns the same flag. */
  public boolean submit(Entry e, boolean ok) {
    answered++;
    if (ok) {
      correct++;
    }
    if (store != null) {
      store.recordAnswer(e, ok);
    }
    return ok;
  }

  /** Scores an answer and stores it immediately. Returns true when it was right. */
  public boolean answer(Question q, int chosen) {
    boolean ok = chosen == q.correctIndex;
    answered++;
    if (ok) {
      correct++;
    }
    if (store != null) {
      store.recordAnswer(q.entry, ok);
    }
    return ok;
  }

  /** Stores the session result once; safe to call more than once. */
  public void finish() {
    if (finished) {
      return;
    }
    finished = true;
    if (store != null) {
      store.recordSession(answered, correct);
    }
  }

  /** Picks distinct Turkish texts; words that were missed before get a higher weight. */
  private void buildPlan(int questions) {
    List<Entry> all = vocab.getEntries();
    if (minWords > 0) {
      List<Entry> eligible = new ArrayList<Entry>();
      for (int i = 0; i < all.size(); i++) {
        int w = all.get(i).wordCount();
        if (w >= minWords && w <= MAX_ORDER_WORDS) {
          eligible.add(all.get(i));
        }
      }
      all = eligible;
    }
    int n = all.size();
    if (n == 0 || questions <= 0) {
      return;
    }
    Set<String> used = new HashSet<String>();
    pickWeak(all, Math.min(reviewFirst, questions), used);
    int rest = questions - plan.size();
    int poolSize = Math.min(n - plan.size(), rest * 5);
    List<Entry> pool = new ArrayList<Entry>();
    int guard = 0;
    while (pool.size() < poolSize && guard < poolSize * 20) {
      guard++;
      Entry e = all.get(rnd.nextInt(n));
      if (used.add(reverse ? e.targetKey : e.sourceKey)) {
        pool.add(e);
      }
    }
    int[] weight = new int[pool.size()];
    int sum = 0;
    for (int i = 0; i < pool.size(); i++) {
      int w = 1;
      if (store != null) {
        int[] st = store.getStats(pool.get(i));
        w = Math.max(1, 1 + 3 * st[1] - st[0]);
      }
      weight[i] = w;
      sum += w;
    }
    int want = Math.min(rest, pool.size());
    for (int k = 0; k < want; k++) {
      int r = rnd.nextInt(sum);
      int pick = 0;
      int acc = 0;
      for (int i = 0; i < pool.size(); i++) {
        if (weight[i] == 0) {
          continue;
        }
        acc += weight[i];
        if (r < acc) {
          pick = i;
          break;
        }
      }
      plan.add(pool.get(pick));
      sum -= weight[pick];
      weight[pick] = 0;
    }
    Collections.shuffle(plan, rnd);
  }

  /** Adds up to max entries that were answered wrong more often than right (weighted pick). */
  private void pickWeak(List<Entry> all, int max, Set<String> used) {
    if (max <= 0 || store == null || !store.isOpen()) {
      return;
    }
    Map<String, int[]> weak = store.getWeakStats();
    if (weak.isEmpty()) {
      return;
    }
    List<Entry> cand = new ArrayList<Entry>();
    List<Integer> weights = new ArrayList<Integer>();
    int sum = 0;
    for (int i = 0; i < all.size(); i++) {
      Entry e = all.get(i);
      int[] st = weak.get(e.sourceKey + "\u0000" + e.targetKey);
      if (st != null) {
        int w = Math.max(1, 1 + 3 * st[1] - st[0]);
        cand.add(e);
        weights.add(Integer.valueOf(w));
        sum += w;
      }
    }
    int taken = 0;
    while (taken < max && !cand.isEmpty() && sum > 0) {
      int r = rnd.nextInt(sum);
      int acc = 0;
      int pick = cand.size() - 1;
      for (int i = 0; i < cand.size(); i++) {
        acc += weights.get(i).intValue();
        if (r < acc) {
          pick = i;
          break;
        }
      }
      Entry e = cand.get(pick);
      sum -= weights.get(pick).intValue();
      cand.remove(pick);
      weights.remove(pick);
      if (used.add(reverse ? e.targetKey : e.sourceKey)) {
        plan.add(e);
        taken++;
      }
    }
  }
}
