package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The rules of Word Search, with no Android classes. Some words of the target language are
 * hidden in a square grid of letters; their meanings are the clues. The player marks a straight
 * line of letters. A found word is worth 10 points, a finished grid adds 20, and a hint costs 3.
 * Words run in reading direction (right-to-left for Arabic script) and downwards; later grids
 * also use diagonals and backwards lines. The grid grows from 8x8 to 10x10.
 */
final class WordSearchEngine {

  static final int POINTS = 10;
  static final int ROUND_BONUS = 20;
  static final int HINT_COST = 3;

  /** A hidden word with its place; (row, col) is its first letter, (dr, dc) its direction. */
  static final class Placed {
    final Entry entry;
    final List<String> units;
    int row;
    int col;
    int dr;
    int dc;
    boolean found;

    Placed(Entry entry, List<String> units) {
      this.entry = entry;
      this.units = units;
    }

    int length() {
      return units.size();
    }

    @Override
    public String toString() {
      return entry.target + "@" + row + "," + col + " d" + dr + "," + dc + (found ? "*" : "");
    }
  }

  private final boolean rtl;
  private final Random rnd;
  private int size;
  private String[][] cells = new String[0][0];
  private final List<Placed> words = new ArrayList<Placed>();
  private int score;
  private int rounds;
  private int foundTotal;

  WordSearchEngine(boolean rtl, Random rnd) {
    this.rtl = rtl;
    this.rnd = rnd;
  }

  /** Side of the grid of a round; the rounds are counted from 0. */
  static int sizeFor(int round) {
    if (round <= 0) {
      return 8;
    }
    if (round == 1) {
      return 9;
    }
    return 10;
  }

  /** Number of hidden words of a round. */
  static int wordCountFor(int round) {
    if (round <= 0) {
      return 4;
    }
    if (round == 1) {
      return 5;
    }
    return 6;
  }

  /** Forgets everything: the next grid is the first one and the score is zero. */
  void reset() {
    score = 0;
    rounds = 0;
    foundTotal = 0;
    words.clear();
    size = 0;
    cells = new String[0][0];
  }

  /**
   * Builds the grid of the given round from the pool (single words of 2 to 8 letters, see
   * SnakeWords). Returns false when too few words could be placed.
   */
  boolean newRound(List<Entry> pool, int round) {
    words.clear();
    size = sizeFor(round);
    cells = new String[size][size];
    int wanted = Math.min(wordCountFor(round), pool.size());
    int[][] dirs = directions(round);

    List<Entry> candidates = new ArrayList<Entry>(pool);
    Collections.shuffle(candidates, rnd);
    for (int i = 0; i < candidates.size() && words.size() < wanted; i++) {
      List<String> units = SnakeWords.letters(candidates.get(i).target);
      if (units == null) {
        continue;
      }
      Placed p = new Placed(candidates.get(i), units);
      if (place(p, dirs)) {
        words.add(p);
      }
    }
    if (words.size() < Math.min(3, wanted)) {
      return false;
    }
    fillRest(pool);
    return true;
  }

  /** The directions allowed in a round, as {dr, dc} pairs. */
  private int[][] directions(int round) {
    int rd = rtl ? -1 : 1;
    int[][] all = {{0, rd}, {1, 0}, {1, rd}, {0, -rd}, {-1, 0}, {-1, rd}};
    int count = Math.min(all.length, 2 + Math.max(0, round));
    int[][] out = new int[count][];
    for (int i = 0; i < count; i++) {
      out[i] = all[i];
    }
    return out;
  }

  private boolean place(Placed p, int[][] dirs) {
    int len = p.length();
    for (int attempt = 0; attempt < 120; attempt++) {
      int[] d = dirs[rnd.nextInt(dirs.length)];
      int row = startCoordinate(d[0], len);
      int col = startCoordinate(d[1], len);
      if (row < 0 || col < 0) {
        continue;
      }
      boolean fits = true;
      for (int k = 0; k < len; k++) {
        String have = cells[row + d[0] * k][col + d[1] * k];
        if (have != null && !have.equals(p.units.get(k))) {
          fits = false;
          break;
        }
      }
      if (!fits) {
        continue;
      }
      for (int k = 0; k < len; k++) {
        cells[row + d[0] * k][col + d[1] * k] = p.units.get(k);
      }
      p.row = row;
      p.col = col;
      p.dr = d[0];
      p.dc = d[1];
      return true;
    }
    return false;
  }

  /** A random first coordinate so that a word of the given length stays inside the grid. */
  private int startCoordinate(int step, int len) {
    if (len > size) {
      return -1;
    }
    if (step > 0) {
      return rnd.nextInt(size - len + 1);
    }
    if (step < 0) {
      return len - 1 + rnd.nextInt(size - len + 1);
    }
    return rnd.nextInt(size);
  }

  /** Fills the empty cells with letters taken from the words of the pool. */
  private void fillRest(List<Entry> pool) {
    List<String> letters = new ArrayList<String>();
    Set<String> seen = new HashSet<String>();
    for (int i = 0; i < pool.size(); i++) {
      List<String> u = SnakeWords.letters(pool.get(i).target);
      if (u == null) {
        continue;
      }
      for (int k = 0; k < u.size(); k++) {
        if (seen.add(u.get(k))) {
          letters.add(u.get(k));
        }
      }
    }
    if (letters.isEmpty()) {
      letters.add("a");
    }
    for (int r = 0; r < size; r++) {
      for (int c = 0; c < size; c++) {
        if (cells[r][c] == null) {
          cells[r][c] = letters.get(rnd.nextInt(letters.size()));
        }
      }
    }
  }

  // ---------------------------------------------------------------- selecting

  /**
   * Turns a touch from the start cell to the cell under the finger into a straight line: the
   * nearest of the eight directions. Returns {dr, dc, length}; the length is at least 1 and
   * the line never leaves the grid.
   */
  int[] snap(int r0, int c0, int r1, int c1) {
    int dr = r1 - r0;
    int dc = c1 - c0;
    int adr = Math.abs(dr);
    int adc = Math.abs(dc);
    int sr = Integer.signum(dr);
    int sc = Integer.signum(dc);
    int len;
    if (adr == 0 && adc == 0) {
      return new int[] {0, 0, 1};
    }
    if (adr > 2 * adc) {
      sc = 0;
      len = adr + 1;
    } else if (adc > 2 * adr) {
      sr = 0;
      len = adc + 1;
    } else {
      len = Math.max(adr, adc) + 1;
    }
    int maxLen = Integer.MAX_VALUE;
    if (sr > 0) {
      maxLen = Math.min(maxLen, size - r0);
    } else if (sr < 0) {
      maxLen = Math.min(maxLen, r0 + 1);
    }
    if (sc > 0) {
      maxLen = Math.min(maxLen, size - c0);
    } else if (sc < 0) {
      maxLen = Math.min(maxLen, c0 + 1);
    }
    return new int[] {sr, sc, Math.max(1, Math.min(len, maxLen))};
  }

  /**
   * Checks a marked line. When it is exactly a hidden word that was not found yet (forwards or
   * backwards), the word is marked as found, the score grows and its index is returned;
   * otherwise -1.
   */
  int check(int r0, int c0, int dr, int dc, int len) {
    for (int i = 0; i < words.size(); i++) {
      Placed p = words.get(i);
      if (p.found || p.length() != len) {
        continue;
      }
      int endRow = p.row + p.dr * (len - 1);
      int endCol = p.col + p.dc * (len - 1);
      boolean forward = r0 == p.row && c0 == p.col && dr == p.dr && dc == p.dc;
      boolean backward = r0 == endRow && c0 == endCol && dr == -p.dr && dc == -p.dc;
      if (forward || backward) {
        p.found = true;
        foundTotal++;
        score += POINTS;
        if (roundComplete()) {
          score += ROUND_BONUS;
          rounds++;
        }
        return i;
      }
    }
    return -1;
  }

  /** A hint: the first letter of a word that is not found yet. Costs points. */
  int[] hint() {
    List<Placed> open = new ArrayList<Placed>();
    for (int i = 0; i < words.size(); i++) {
      if (!words.get(i).found) {
        open.add(words.get(i));
      }
    }
    if (open.isEmpty()) {
      return null;
    }
    Placed p = open.get(rnd.nextInt(open.size()));
    score = Math.max(0, score - HINT_COST);
    return new int[] {p.row, p.col};
  }

  boolean roundComplete() {
    if (words.isEmpty()) {
      return false;
    }
    for (int i = 0; i < words.size(); i++) {
      if (!words.get(i).found) {
        return false;
      }
    }
    return true;
  }

  int size() {
    return size;
  }

  String cell(int row, int col) {
    return cells[row][col];
  }

  List<Placed> words() {
    return words;
  }

  int score() {
    return score;
  }

  /** Number of grids that were finished completely. */
  int rounds() {
    return rounds;
  }

  int foundTotal() {
    return foundTotal;
  }

  @Override
  public String toString() {
    return "WordSearchEngine[size=" + size + ", score=" + score + ", rounds=" + rounds
        + ", words=" + words + "]";
  }
}
