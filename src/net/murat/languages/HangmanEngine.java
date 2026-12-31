package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * The rules of Hangman, with no Android classes. The meaning of a word is shown and the player
 * guesses its letters. A guess is a key of the forgiving keypad: the key "n" also uncovers "n"
 * with a tilde, and an Arabic letter is guessed without its vowel marks. Six wrong guesses hang
 * the word and cost a life; three lost words end the round. A solved word scores 10 points plus
 * 2 for every wrong guess that was still free.
 */
final class HangmanEngine {

  static final int MAX_WRONG = 6;
  static final int START_LIVES = 3;
  static final int POINTS = 10;
  static final int BONUS = 2;

  /** Results of guess(). */
  static final int NONE = 0;
  static final int HIT = 1;
  static final int MISS = 2;
  static final int WON = 3;
  static final int LOST = 4;

  /** One playable word: the shown letters and the key of each letter. */
  static final class Word {
    final Entry entry;
    final List<String> units;
    final List<String> keys;

    Word(Entry entry, List<String> units, List<String> keys) {
      this.entry = entry;
      this.units = units;
      this.keys = keys;
    }

    @Override
    public String toString() {
      return entry.target + " " + keys;
    }
  }

  private int score;
  private int solved;
  private int lives = START_LIVES;
  private Word word;
  private boolean[] revealed = new boolean[0];
  private final List<String> tried = new ArrayList<String>();
  private int wrong;
  private boolean resolved = true;

  /**
   * Returns the playable word of an entry, or null. The word must be one word of 2 to 8 letters,
   * and every letter must have exactly one key (the folded letter is a single code point).
   */
  static Word prepare(Entry e, String lang) {
    List<String> units = SnakeWords.letters(e.target);
    if (units == null) {
      return null;
    }
    List<String> keys = new ArrayList<String>();
    for (int i = 0; i < units.size(); i++) {
      String folded = TextNormalizer.normalizeLoose(units.get(i), lang);
      if (folded.length() == 0 || folded.codePointCount(0, folded.length()) != 1) {
        return null;
      }
      keys.add(folded);
    }
    return new Word(e, units, keys);
  }

  /** All playable words of the given entries. */
  static List<Word> prepareAll(List<Entry> entries, String lang) {
    List<Word> out = new ArrayList<Word>();
    for (int i = 0; i < entries.size(); i++) {
      Word w = prepare(entries.get(i), lang);
      if (w != null) {
        out.add(w);
      }
    }
    return out;
  }

  /** The distinct keys of all words, sorted; this is the keypad of the game. */
  static List<String> alphabet(List<Word> words) {
    TreeSet<String> set = new TreeSet<String>();
    for (int i = 0; i < words.size(); i++) {
      set.addAll(words.get(i).keys);
    }
    List<String> out = new ArrayList<String>(set);
    Collections.sort(out);
    return out;
  }

  /** A new round: no score, full lives, no word. */
  void reset() {
    score = 0;
    solved = 0;
    lives = START_LIVES;
    word = null;
    revealed = new boolean[0];
    tried.clear();
    wrong = 0;
    resolved = true;
  }

  /** Starts a new word; nothing is uncovered. */
  void start(Word w) {
    word = w;
    revealed = new boolean[w.units.size()];
    tried.clear();
    wrong = 0;
    resolved = false;
  }

  /** Handles one key. A key that was tried before does nothing. */
  int guess(String key) {
    if (word == null || resolved || tried.contains(key)) {
      return NONE;
    }
    tried.add(key);
    boolean hit = false;
    for (int i = 0; i < word.keys.size(); i++) {
      if (word.keys.get(i).equals(key)) {
        revealed[i] = true;
        hit = true;
      }
    }
    if (hit) {
      if (allRevealed()) {
        resolved = true;
        solved++;
        score += POINTS + BONUS * (MAX_WRONG - wrong);
        return WON;
      }
      return HIT;
    }
    wrong++;
    if (wrong >= MAX_WRONG) {
      resolved = true;
      lives--;
      for (int i = 0; i < revealed.length; i++) {
        revealed[i] = true; // the word is shown
      }
      return LOST;
    }
    return MISS;
  }

  private boolean allRevealed() {
    for (int i = 0; i < revealed.length; i++) {
      if (!revealed[i]) {
        return false;
      }
    }
    return true;
  }

  boolean isRevealed(int unit) {
    return unit >= 0 && unit < revealed.length && revealed[unit];
  }

  /** True when the key was already tried in this word. */
  boolean wasTried(String key) {
    return tried.contains(key);
  }

  boolean isOver() {
    return lives <= 0;
  }

  int score() {
    return score;
  }

  int solved() {
    return solved;
  }

  int lives() {
    return lives;
  }

  int wrong() {
    return wrong;
  }

  Word word() {
    return word;
  }

  boolean isResolved() {
    return resolved;
  }

  @Override
  public String toString() {
    return "HangmanEngine[score=" + score + ", solved=" + solved + ", lives=" + lives
        + ", wrong=" + wrong + ", word=" + word + "]";
  }
}
