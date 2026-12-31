package net.murat.languages;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Picks the entries that the Letter Snake Game can use: a single word of at most eight letters.
 * A "letter" is a base letter together with the combining marks that follow it, so vowel signs
 * of Arabic script stay attached to their letter. Pure Java.
 */
final class SnakeWords {

  /** The game is offered only when the database has at least this many playable words. */
  static final int MIN_WORDS = 5;
  static final int MIN_LETTERS = 2;
  static final int MAX_LETTERS = 8;

  private SnakeWords() {
  }

  /**
   * Splits a target text into letters, or returns null when the text is not playable: it must
   * be one word made of letters only, with between MIN_LETTERS and MAX_LETTERS letters.
   */
  static List<String> letters(String target) {
    if (target == null) {
      return null;
    }
    String t = target.trim();
    if (t.length() == 0 || t.length() > 40) {
      return null;
    }
    List<String> out = new ArrayList<String>();
    int i = 0;
    while (i < t.length()) {
      int cp = t.codePointAt(i);
      int len = Character.charCount(cp);
      String piece = t.substring(i, i + len);
      i += len;
      if (Character.isLetter(cp)) {
        out.add(piece);
      } else if (isMark(cp) && !out.isEmpty()) {
        int last = out.size() - 1;
        out.set(last, out.get(last) + piece);
      } else {
        return null;
      }
    }
    if (out.size() < MIN_LETTERS || out.size() > MAX_LETTERS) {
      return null;
    }
    return out;
  }

  private static boolean isMark(int cp) {
    int type = Character.getType(cp);
    return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
        || type == Character.ENCLOSING_MARK;
  }

  /** All playable entries of the vocabulary, one per distinct target text. */
  static List<Entry> select(Vocabulary v) {
    List<Entry> out = new ArrayList<Entry>();
    if (v == null) {
      return out;
    }
    Set<String> seen = new HashSet<String>();
    List<Entry> all = v.getEntries();
    for (int i = 0; i < all.size(); i++) {
      Entry e = all.get(i);
      if (letters(e.target) != null && seen.add(e.targetKey)) {
        out.add(e);
      }
    }
    return out;
  }

  static int count(Vocabulary v) {
    return select(v).size();
  }
}
