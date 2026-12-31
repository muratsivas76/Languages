package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * Prepares target words for the Falling Words game. A word is shown with its real spelling,
 * but it is typed with the forgiving keys of TextNormalizer.normalizeLoose: "ni\u00F1o" is typed
 * n-i-n-o, and "\u00DF" is typed s-s. Pure Java.
 */
final class FallWords {

  private FallWords() {
  }

  /** One playable word: what is shown and the keys that have to be pressed for it. */
  static final class Prepared {
    final Entry entry;
    /** The word as it is shown on the screen. */
    final String shown;
    /** The letters of the word (a base letter plus its marks). */
    final List<String> units;
    /** The keys to press, one code point each, in order. */
    final List<String> keys;
    /** unitKeyEnd[i] is the number of keys that must be pressed before unit i is complete. */
    final int[] unitKeyEnd;
    /** charEnd[i] is the length in chars of the shown text up to and including unit i. */
    final int[] charEnd;

    Prepared(Entry entry, String shown, List<String> units, List<String> keys, int[] unitKeyEnd,
        int[] charEnd) {
      this.entry = entry;
      this.shown = shown;
      this.units = units;
      this.keys = keys;
      this.unitKeyEnd = unitKeyEnd;
      this.charEnd = charEnd;
    }

    /** Number of letters that are complete after the given number of pressed keys. */
    int unitsDone(int pressedKeys) {
      int n = 0;
      while (n < unitKeyEnd.length && unitKeyEnd[n] <= pressedKeys) {
        n++;
      }
      return n;
    }

    @Override
    public String toString() {
      return shown + " " + keys;
    }
  }

  /** Returns the prepared word, or null when the entry is not playable. */
  static Prepared prepare(Entry e, String lang) {
    List<String> units = SnakeWords.letters(e.target);
    if (units == null) {
      return null;
    }
    String shown = e.target.trim();
    List<String> keys = new ArrayList<String>();
    int[] unitKeyEnd = new int[units.size()];
    int[] charEnd = new int[units.size()];
    int chars = 0;
    for (int i = 0; i < units.size(); i++) {
      String u = units.get(i);
      String folded = TextNormalizer.normalizeLoose(u, lang);
      int p = 0;
      while (p < folded.length()) {
        int cp = folded.codePointAt(p);
        p += Character.charCount(cp);
        keys.add(new String(Character.toChars(cp)));
      }
      unitKeyEnd[i] = keys.size();
      chars += u.length();
      charEnd[i] = chars;
    }
    if (keys.isEmpty() || chars != shown.length()) {
      return null;
    }
    return new Prepared(e, shown, units, keys, unitKeyEnd, charEnd);
  }

  /** All playable words of the given entries. */
  static List<Prepared> prepareAll(List<Entry> entries, String lang) {
    List<Prepared> out = new ArrayList<Prepared>();
    for (int i = 0; i < entries.size(); i++) {
      Prepared p = prepare(entries.get(i), lang);
      if (p != null) {
        out.add(p);
      }
    }
    return out;
  }

  /** The distinct keys of all words, sorted; this is the keypad of the game. */
  static List<String> alphabet(List<Prepared> words) {
    TreeSet<String> set = new TreeSet<String>();
    for (int i = 0; i < words.size(); i++) {
      set.addAll(words.get(i).keys);
    }
    List<String> out = new ArrayList<String>(set);
    Collections.sort(out);
    return out;
  }
}
