package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The rules of Memory Match, with no Android classes. A round has some pairs; each pair is two
 * cards, one with the word of the target language and one with its meaning. The player turns two
 * cards at a time. A match is worth 10 points, a mismatch costs 2 (never below zero). The next
 * round has more pairs. Cards of a mismatch stay open until hideMismatch() or the next flip.
 */
final class MatchEngine {

  /** Results of flip(). */
  static final int IGNORED = 0;
  static final int FIRST = 1;
  static final int MATCH = 2;
  static final int MISMATCH = 3;

  static final int MATCH_POINTS = 10;
  static final int MISS_PENALTY = 2;

  /** One card; pair tells which other card it belongs with. */
  static final class Card {
    final int pair;
    /** True for the card with the target language word, false for the meaning card. */
    final boolean targetSide;
    boolean up;
    boolean done;

    Card(int pair, boolean targetSide) {
      this.pair = pair;
      this.targetSide = targetSide;
    }

    @Override
    public String toString() {
      return (targetSide ? "T" : "S") + pair + (done ? "*" : up ? "^" : "");
    }
  }

  private final List<Card> cards = new ArrayList<Card>();
  private int pairs;
  private int matched;
  private int moves;
  private int misses;
  private int score;
  private int rounds;
  private int first = -1;
  private int second = -1;

  /** Number of pairs of a round; the rounds are counted from 0. */
  static int pairsFor(int round) {
    if (round <= 0) {
      return 6;
    }
    if (round == 1) {
      return 8;
    }
    if (round == 2) {
      return 10;
    }
    return 12;
  }

  /** Number of columns that fit the given number of pairs on a phone screen. */
  static int columnsFor(int pairs) {
    return pairs <= 6 ? 3 : 4;
  }

  /** Forgets everything: the next round is the first one and the score is zero. */
  void reset() {
    score = 0;
    rounds = 0;
    cards.clear();
    pairs = 0;
    matched = 0;
    moves = 0;
    misses = 0;
    first = -1;
    second = -1;
  }

  /** Deals a new round of the given number of pairs (the score is kept). */
  void startRound(int pairCount, Random rnd) {
    cards.clear();
    pairs = pairCount;
    matched = 0;
    moves = 0;
    misses = 0;
    first = -1;
    second = -1;
    for (int p = 0; p < pairCount; p++) {
      cards.add(new Card(p, true));
      cards.add(new Card(p, false));
    }
    Collections.shuffle(cards, rnd);
  }

  /** Turns a card. Returns what happened. */
  int flip(int index) {
    if (index < 0 || index >= cards.size()) {
      return IGNORED;
    }
    if (second >= 0) {
      hideMismatch(); // the player is quicker than the timer
    }
    Card c = cards.get(index);
    if (c.up || c.done) {
      return IGNORED;
    }
    c.up = true;
    if (first < 0) {
      first = index;
      return FIRST;
    }
    moves++;
    Card a = cards.get(first);
    if (a.pair == c.pair) {
      a.done = true;
      c.done = true;
      matched++;
      score += MATCH_POINTS;
      first = -1;
      if (matched == pairs) {
        rounds++;
      }
      return MATCH;
    }
    misses++;
    score = Math.max(0, score - MISS_PENALTY);
    second = index;
    return MISMATCH;
  }

  /** Turns the two cards of the last mismatch face down again. */
  void hideMismatch() {
    if (second >= 0 && first >= 0) {
      cards.get(first).up = false;
      cards.get(second).up = false;
    }
    first = -1;
    second = -1;
  }

  /** Turns every card face up (the preview at the start of a round). */
  void showAll() {
    first = -1;
    second = -1;
    for (int i = 0; i < cards.size(); i++) {
      cards.get(i).up = true;
    }
  }

  /** Turns every card that is not matched face down again (the end of the preview). */
  void hideAll() {
    first = -1;
    second = -1;
    for (int i = 0; i < cards.size(); i++) {
      Card c = cards.get(i);
      if (!c.done) {
        c.up = false;
      }
    }
  }

  boolean hasPendingMismatch() {
    return second >= 0;
  }

  boolean finished() {
    return pairs > 0 && matched == pairs;
  }

  int size() {
    return cards.size();
  }

  Card card(int index) {
    return cards.get(index);
  }

  int pairs() {
    return pairs;
  }

  int matched() {
    return matched;
  }

  int moves() {
    return moves;
  }

  int misses() {
    return misses;
  }

  int score() {
    return score;
  }

  /** Number of rounds that were finished completely. */
  int rounds() {
    return rounds;
  }

  @Override
  public String toString() {
    return "MatchEngine[score=" + score + ", rounds=" + rounds + ", matched=" + matched + "/"
        + pairs + ", moves=" + moves + ", cards=" + cards + "]";
  }
}
