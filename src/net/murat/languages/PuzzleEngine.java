package net.murat.languages;

import java.util.Random;

/**
 * Rules of the Picture Puzzle game, without any Android class. The picture is cut into
 * size x size pieces. Piece number p belongs to cell p (row-major), and order[cell] tells which
 * piece sits in a cell now. The picture is complete when every cell holds its own piece.
 */
final class PuzzleEngine {

  static final int MIN_SIZE = 3;
  static final int MAX_SIZE = 5;
  /** Score of a solved picture is this many points per piece. */
  static final int POINTS_PER_PIECE = 2;
  /** Looking at the finished picture costs this many points (the score never goes below 0). */
  static final int PEEK_COST = 3;

  private final Random rnd;
  private int size = MIN_SIZE;
  private int[] order = new int[MIN_SIZE * MIN_SIZE];
  private int score;
  private int solved;
  private boolean done;

  PuzzleEngine(Random rnd) {
    this.rnd = rnd;
    start(MIN_SIZE);
  }

  /** The grid size for the next picture: it grows when more pictures are solved. */
  static int sizeFor(int solvedCount) {
    if (solvedCount < 2) {
      return 3;
    }
    if (solvedCount < 5) {
      return 4;
    }
    return 5;
  }

  /** Starts a new picture of the given grid size with the pieces shuffled (never in place). */
  void start(int newSize) {
    size = Math.max(MIN_SIZE, Math.min(MAX_SIZE, newSize));
    int n = size * size;
    order = new int[n];
    for (int i = 0; i < n; i++) {
      order[i] = i;
    }
    do {
      for (int i = n - 1; i > 0; i--) {
        int j = rnd.nextInt(i + 1);
        int t = order[i];
        order[i] = order[j];
        order[j] = t;
      }
    } while (isComplete());
    done = false;
  }

  /** Back to the first level with a score of 0. */
  void reset() {
    score = 0;
    solved = 0;
    start(sizeFor(0));
  }

  int size() {
    return size;
  }

  int cells() {
    return size * size;
  }

  /** The piece that sits in the given cell. */
  int pieceAt(int cell) {
    return order[cell];
  }

  /** Swaps the pieces of two cells; ignored when a cell is out of range or the picture is done. */
  boolean swap(int a, int b) {
    if (done || a == b || a < 0 || b < 0 || a >= order.length || b >= order.length) {
      return false;
    }
    int t = order[a];
    order[a] = order[b];
    order[b] = t;
    return true;
  }

  /** True when every piece is in its own cell. */
  boolean isComplete() {
    for (int i = 0; i < order.length; i++) {
      if (order[i] != i) {
        return false;
      }
    }
    return true;
  }

  /** The Control button. A complete picture scores and locks the board; returns the result. */
  boolean control() {
    if (done) {
      return true;
    }
    if (!isComplete()) {
      return false;
    }
    done = true;
    solved++;
    score += POINTS_PER_PIECE * order.length;
    return true;
  }

  /** Looking at the finished picture: costs points, never below 0. */
  void peek() {
    if (!done) {
      score = Math.max(0, score - PEEK_COST);
    }
  }

  boolean isDone() {
    return done;
  }

  /** Points that the current picture gives when it is solved. */
  int pointsForCurrent() {
    return POINTS_PER_PIECE * order.length;
  }

  int score() {
    return score;
  }

  int solved() {
    return solved;
  }
}
