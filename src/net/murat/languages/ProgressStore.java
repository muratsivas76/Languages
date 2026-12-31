package net.murat.languages;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Learning progress of one language, kept in foreignLanguages/&lt;lang&gt;/.progress.db.
 * Uses the SQLite classes of the Android framework, no extra library. Words are identified
 * by their normalized Turkish and target texts, so editing data files or reordering lines
 * does not lose the history. The journal mode is TRUNCATE so that only one file stays.
 */
public final class ProgressStore {

  public static final String FILE_NAME = ".progress.db";

  private SQLiteDatabase db;

  /** Opens (or creates) the database in the language folder. Returns false on failure. */
  public boolean open(File langDir) {
    close();
    try {
      File f = new File(langDir, FILE_NAME);
      db = SQLiteDatabase.openDatabase(f.getAbsolutePath(), null,
          SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.CREATE_IF_NECESSARY);
      Cursor c = db.rawQuery("PRAGMA journal_mode=TRUNCATE", null);
      c.moveToFirst();
      c.close();
      db.execSQL("CREATE TABLE IF NOT EXISTS stats ("
          + "src TEXT NOT NULL, tgt TEXT NOT NULL, "
          + "good INTEGER NOT NULL DEFAULT 0, bad INTEGER NOT NULL DEFAULT 0, "
          + "last INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (src, tgt))");
      db.execSQL("CREATE TABLE IF NOT EXISTS sessions ("
          + "at INTEGER NOT NULL, total INTEGER NOT NULL, correct INTEGER NOT NULL)");
      return true;
    } catch (RuntimeException e) {
      close();
      return false;
    }
  }

  public boolean isOpen() {
    return db != null && db.isOpen();
  }

  /** Records one answer; written immediately so that a system kill loses nothing. */
  public void recordAnswer(Entry e, boolean correct) {
    if (!isOpen()) {
      return;
    }
    try {
      long now = System.currentTimeMillis();
      db.execSQL("INSERT OR IGNORE INTO stats (src, tgt) VALUES (?, ?)",
          new Object[] {e.sourceKey, e.targetKey});
      String col = correct ? "good" : "bad";
      db.execSQL("UPDATE stats SET " + col + " = " + col + " + 1, last = ? "
          + "WHERE src = ? AND tgt = ?", new Object[] {Long.valueOf(now), e.sourceKey, e.targetKey});
    } catch (RuntimeException ex) {
      // Progress is best effort; the practice session continues.
    }
  }

  /** Returns {good, bad} counts of an entry, or {0, 0} when it was never asked. */
  public int[] getStats(Entry e) {
    int[] r = new int[] {0, 0};
    if (!isOpen()) {
      return r;
    }
    Cursor c = null;
    try {
      c = db.rawQuery("SELECT good, bad FROM stats WHERE src = ? AND tgt = ?",
          new String[] {e.sourceKey, e.targetKey});
      if (c.moveToFirst()) {
        r[0] = c.getInt(0);
        r[1] = c.getInt(1);
      }
    } catch (RuntimeException ex) {
      // keep zeros
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return r;
  }

  /**
   * Returns {good, bad} for every entry that was answered wrong more often than right.
   * The map key is sourceKey + NUL + targetKey.
   */
  public Map<String, int[]> getWeakStats() {
    Map<String, int[]> r = new HashMap<String, int[]>();
    if (!isOpen()) {
      return r;
    }
    Cursor c = null;
    try {
      c = db.rawQuery("SELECT src, tgt, good, bad FROM stats WHERE bad > good", null);
      while (c.moveToNext()) {
        r.put(c.getString(0) + "\u0000" + c.getString(1), new int[] {c.getInt(2), c.getInt(3)});
      }
    } catch (RuntimeException ex) {
      // return what was read so far
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return r;
  }

  /** Stores the result of a finished practice session. */
  public void recordSession(int total, int correct) {
    if (!isOpen() || total <= 0) {
      return;
    }
    try {
      db.execSQL("INSERT INTO sessions (at, total, correct) VALUES (?, ?, ?)",
          new Object[] {Long.valueOf(System.currentTimeMillis()), Integer.valueOf(total),
              Integer.valueOf(correct)});
    } catch (RuntimeException ex) {
      // best effort
    }
  }

  /** Returns {total, correct} of the latest session, or null when there is none. */
  public int[] getLastSession() {
    if (!isOpen()) {
      return null;
    }
    Cursor c = null;
    try {
      c = db.rawQuery("SELECT total, correct FROM sessions ORDER BY rowid DESC LIMIT 1", null);
      if (c.moveToFirst()) {
        return new int[] {c.getInt(0), c.getInt(1)};
      }
    } catch (RuntimeException ex) {
      // fall through
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return null;
  }

  /** Stores the result of a finished Letter Snake round (the table is created on first use). */
  public void recordSnake(int score, int words) {
    if (!isOpen()) {
      return;
    }
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS snake ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, words INTEGER NOT NULL)");
      db.execSQL("INSERT INTO snake (at, score, words) VALUES (?, ?, ?)",
          new Object[] {Long.valueOf(System.currentTimeMillis()), Integer.valueOf(score),
              Integer.valueOf(words)});
    } catch (RuntimeException ex) {
      // best effort
    }
  }

  /** The best Letter Snake score of this language so far, or 0 when there is none. */
  public int getBestSnake() {
    if (!isOpen()) {
      return 0;
    }
    Cursor c = null;
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS snake ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, words INTEGER NOT NULL)");
      c = db.rawQuery("SELECT MAX(score) FROM snake", null);
      if (c.moveToFirst()) {
        return c.getInt(0);
      }
    } catch (RuntimeException ex) {
      // fall through
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return 0;
  }

  /** Stores the result of a finished Falling Words round (the table is created on first use). */
  public void recordFalling(int score, int words) {
    if (!isOpen()) {
      return;
    }
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS falling ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, words INTEGER NOT NULL)");
      db.execSQL("INSERT INTO falling (at, score, words) VALUES (?, ?, ?)",
          new Object[] {Long.valueOf(System.currentTimeMillis()), Integer.valueOf(score),
              Integer.valueOf(words)});
    } catch (RuntimeException ex) {
      // best effort
    }
  }

  /** The best Falling Words score of this language so far, or 0 when there is none. */
  public int getBestFalling() {
    if (!isOpen()) {
      return 0;
    }
    Cursor c = null;
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS falling ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, words INTEGER NOT NULL)");
      c = db.rawQuery("SELECT MAX(score) FROM falling", null);
      if (c.moveToFirst()) {
        return c.getInt(0);
      }
    } catch (RuntimeException ex) {
      // fall through
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return 0;
  }

  /** Stores the result of a finished Picture Puzzle session (the table is created on first use). */
  public void recordPuzzle(int score, int solved) {
    if (!isOpen()) {
      return;
    }
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS puzzle ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, solved INTEGER NOT NULL)");
      db.execSQL("INSERT INTO puzzle (at, score, solved) VALUES (?, ?, ?)",
          new Object[] {Long.valueOf(System.currentTimeMillis()), Integer.valueOf(score),
              Integer.valueOf(solved)});
    } catch (RuntimeException ex) {
      // best effort
    }
  }

  /** The best Picture Puzzle score of this language so far, or 0 when there is none. */
  public int getBestPuzzle() {
    if (!isOpen()) {
      return 0;
    }
    Cursor c = null;
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS puzzle ("
          + "at INTEGER NOT NULL, score INTEGER NOT NULL, solved INTEGER NOT NULL)");
      c = db.rawQuery("SELECT MAX(score) FROM puzzle", null);
      if (c.moveToFirst()) {
        return c.getInt(0);
      }
    } catch (RuntimeException ex) {
      // fall through
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return 0;
  }

  /**
   * Stores the result of a finished round of one of the newer games (the table is created on
   * first use). The game is a short name such as "match"; items is the number of rounds, words
   * or answers the game counts.
   */
  public void recordGame(String game, int score, int items) {
    if (!isOpen()) {
      return;
    }
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS game_results ("
          + "game TEXT NOT NULL, at INTEGER NOT NULL, score INTEGER NOT NULL, "
          + "items INTEGER NOT NULL)");
      db.execSQL("INSERT INTO game_results (game, at, score, items) VALUES (?, ?, ?, ?)",
          new Object[] {game, Long.valueOf(System.currentTimeMillis()), Integer.valueOf(score),
              Integer.valueOf(items)});
    } catch (RuntimeException ex) {
      // best effort
    }
  }

  /** The best score of the given newer game in this language so far, or 0 when there is none. */
  public int getBestGame(String game) {
    if (!isOpen()) {
      return 0;
    }
    Cursor c = null;
    try {
      db.execSQL("CREATE TABLE IF NOT EXISTS game_results ("
          + "game TEXT NOT NULL, at INTEGER NOT NULL, score INTEGER NOT NULL, "
          + "items INTEGER NOT NULL)");
      c = db.rawQuery("SELECT MAX(score) FROM game_results WHERE game = ?",
          new String[] {game});
      if (c.moveToFirst()) {
        return c.getInt(0);
      }
    } catch (RuntimeException ex) {
      // fall through
    } finally {
      if (c != null) {
        c.close();
      }
    }
    return 0;
  }

  /** Closes the database; safe to call more than once. */
  public void close() {
    if (db != null) {
      try {
        if (db.isOpen()) {
          db.close();
        }
      } catch (RuntimeException e) {
        // ignore
      }
      db = null;
    }
  }
}
