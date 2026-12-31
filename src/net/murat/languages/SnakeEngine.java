package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The rules of the Letter Snake Game on a grid, with no Android classes. The snake moves one
 * cell per step(). The letters of the current word lie on the grid and must be eaten in order;
 * a wrong letter costs a point in the screen, stays where it is and does not end the round.
 * A round ends only when the head hits the wall or the snake's own body.
 */
final class SnakeEngine {

  static final int MOVED = 0;
  static final int EATEN = 1;
  static final int WRONG = 2;
  static final int WORD_DONE = 3;
  static final int CRASH_WALL = 4;
  static final int CRASH_SELF = 5;

  /** Length of the snake at the start and after every finished word. */
  static final int START_LENGTH = 3;

  /** One letter lying on the grid. */
  static final class Item {
    final String letter;
    final int x;
    final int y;
    boolean eaten;
    /** True during the step after the head touched this letter wrongly. */
    boolean flash;

    Item(String letter, int x, int y) {
      this.letter = letter;
      this.x = x;
      this.y = y;
    }

    @Override
    public String toString() {
      return letter + "@" + x + "," + y;
    }
  }

  private final int cols;
  private final int rows;
  private final Random rnd;
  private final List<int[]> snake = new ArrayList<int[]>();
  private final List<Item> items = new ArrayList<Item>();
  private List<String> needed = new ArrayList<String>();
  private int next;
  private int dirX = 1;
  private int dirY = 0;
  private final int[] queueX = new int[2];
  private final int[] queueY = new int[2];
  private int queued;
  private boolean over;

  SnakeEngine(int cols, int rows, Random rnd) {
    if (cols < START_LENGTH + 3 || rows < 4) {
      throw new IllegalArgumentException("grid too small: " + cols + "x" + rows);
    }
    this.cols = cols;
    this.rows = rows;
    this.rnd = rnd;
    reset();
  }

  /** Puts the snake back at the start, heading right, and removes all letters. */
  void reset() {
    snake.clear();
    items.clear();
    needed = new ArrayList<String>();
    next = 0;
    int hy = rows / 2;
    for (int i = 0; i < START_LENGTH; i++) {
      snake.add(new int[] {START_LENGTH - i, hy});
    }
    dirX = 1;
    dirY = 0;
    queued = 0;
    over = false;
  }

  /**
   * Starts a new word: the snake shrinks back to its start length and the letters are laid out
   * on free cells, never on the snake and never in the three cells right in front of its head.
   */
  void setWord(List<String> letters) {
    while (snake.size() > START_LENGTH) {
      snake.remove(snake.size() - 1);
    }
    needed = new ArrayList<String>(letters);
    next = 0;
    items.clear();
    boolean[][] blocked = new boolean[cols][rows];
    for (int i = 0; i < snake.size(); i++) {
      int[] s = snake.get(i);
      blocked[s[0]][s[1]] = true;
    }
    int[] head = snake.get(0);
    for (int k = 1; k <= 3; k++) {
      int ax = head[0] + dirX * k;
      int ay = head[1] + dirY * k;
      if (ax >= 0 && ay >= 0 && ax < cols && ay < rows) {
        blocked[ax][ay] = true;
      }
    }
    List<int[]> free = new ArrayList<int[]>();
    for (int x = 0; x < cols; x++) {
      for (int y = 0; y < rows; y++) {
        if (!blocked[x][y]) {
          free.add(new int[] {x, y});
        }
      }
    }
    Collections.shuffle(free, rnd);
    for (int i = 0; i < letters.size() && i < free.size(); i++) {
      int[] p = free.get(i);
      items.add(new Item(letters.get(i), p[0], p[1]));
    }
  }

  /**
   * Queues a turn. A turn into the opposite direction or into the same direction is ignored,
   * and at most two turns wait, so quick swipes are not lost between two steps.
   * Returns true when the turn was accepted.
   */
  boolean requestDirection(int dx, int dy) {
    int lastX = queued > 0 ? queueX[queued - 1] : dirX;
    int lastY = queued > 0 ? queueY[queued - 1] : dirY;
    if (dx == lastX && dy == lastY) {
      return false;
    }
    if (dx == -lastX && dy == -lastY) {
      return false;
    }
    if (queued >= queueX.length) {
      return false;
    }
    queueX[queued] = dx;
    queueY[queued] = dy;
    queued++;
    return true;
  }

  /** Moves the snake one cell and tells what happened (see the result constants). */
  int step() {
    if (over) {
      return CRASH_SELF;
    }
    for (int i = 0; i < items.size(); i++) {
      items.get(i).flash = false;
    }
    if (queued > 0) {
      dirX = queueX[0];
      dirY = queueY[0];
      queueX[0] = queueX[1];
      queueY[0] = queueY[1];
      queued--;
    }
    int[] head = snake.get(0);
    int nx = head[0] + dirX;
    int ny = head[1] + dirY;
    if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) {
      over = true;
      return CRASH_WALL;
    }
    Item hit = itemAt(nx, ny);
    boolean correct = hit != null && next < needed.size()
        && hit.letter.equals(needed.get(next));
    // When the snake grows, its tail stays, so the tail cell is dangerous too.
    int limit = correct ? snake.size() : snake.size() - 1;
    for (int i = 0; i < limit; i++) {
      int[] s = snake.get(i);
      if (s[0] == nx && s[1] == ny) {
        over = true;
        return CRASH_SELF;
      }
    }
    snake.add(0, new int[] {nx, ny});
    if (correct) {
      hit.eaten = true;
      next++;
      return next >= needed.size() ? WORD_DONE : EATEN;
    }
    snake.remove(snake.size() - 1);
    if (hit != null) {
      hit.flash = true;
      return WRONG;
    }
    return MOVED;
  }

  private Item itemAt(int x, int y) {
    for (int i = 0; i < items.size(); i++) {
      Item it = items.get(i);
      if (!it.eaten && it.x == x && it.y == y) {
        return it;
      }
    }
    return null;
  }

  int cols() {
    return cols;
  }

  int rows() {
    return rows;
  }

  int dirX() {
    return dirX;
  }

  int dirY() {
    return dirY;
  }

  /** Cells of the snake, head first. Do not modify. */
  List<int[]> snake() {
    return snake;
  }

  /** The letters on the grid, eaten ones included. Do not modify. */
  List<Item> items() {
    return items;
  }

  /** How many letters of the current word were eaten so far. */
  int collected() {
    return next;
  }

  /** The letter that has to be eaten next, or null when the word is complete. */
  String nextLetter() {
    return next < needed.size() ? needed.get(next) : null;
  }

  boolean isOver() {
    return over;
  }

  @Override
  public String toString() {
    return "SnakeEngine[" + cols + "x" + rows + ", length=" + snake.size() + ", next=" + next
        + "/" + needed.size() + ", over=" + over + "]";
  }
}
