package net.murat.languages;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads and writes foreignLanguages/settings.txt. Format: "key = value", spaces and letter
 * case of the key are ignored, lines starting with # are comments. Missing or invalid values
 * fall back to defaults. Pure Java.
 */
public final class Settings {

  public static final String FILE_NAME = "settings.txt";

  public static final long DEFAULT_MAX_BYTES = 512L * 1024L;
  public static final int DEFAULT_CHOICES = 4;
  public static final int DEFAULT_QUESTIONS = 20;

  private static final String KEY_LAST = "lastlanguage";
  private static final String KEY_MAX = "maximumdatasize";
  private static final String KEY_CHOICES = "choicesperquestion";
  private static final String KEY_QUESTIONS = "questionspersession";
  private static final String KEY_REVIEW = "reviewwronganswers";
  private static final String KEY_EMOJI = "showemoji";
  private static final String KEY_SPEAK = "speak";
  private static final String KEY_AUTOPLAY = "autoplay";

  private static final String TEMPLATE =
      "# foreignLanguages settings file.\n"
      + "# Lines starting with # are comments. Format: key = value (spaces and letter case do not matter).\n"
      + "# If a key is missing or its value is invalid, the program uses its default value.\n"
      + "\n"
      + "# Language folder that was open when you last left the program.\n"
      + "# The program writes this itself whenever you change the language in the combo box.\n"
      + "Last language = \n"
      + "\n"
      + "# Maximum amount of data read from one language folder when the database is generated.\n"
      + "# Accepted forms: 512KB, 512 kb, 1MB, 2 mb, 10MB ... (a plain number means bytes).\n"
      + "# When the limit is reached, reading stops and the database is built from what was read so far.\n"
      + "# Change this value carefully: it is entirely your own responsibility.\n"
      + "# A value beyond your phone's power may cause out-of-memory errors, so keep within its capacity.\n"
      + "Maximum data size = 512KB\n"
      + "\n"
      + "# Number of answer choices shown in multiple choice questions (2-8).\n"
      + "Choices per question = 4\n"
      + "\n"
      + "# Number of questions in one practice session.\n"
      + "Questions per session = 20\n"
      + "\n"
      + "# How many questions of a session are taken from words you answered wrong before (0-100).\n"
      + "# They are mixed in at random; 0 switches this off. Fewer are used if you have fewer such words.\n"
      + "Review wrong answers = 5\n"
      + "\n"
      + "# Show emoji pictures for words that have an emoji tag (on/off).\n"
      + "Show emoji = on\n"
      + "\n"
      + "# Speaker buttons and the Listening exercise use the voice of your phone (on/off).\n"
      + "Speak = on\n"
      + "\n"
      + "# Speak the correct answer automatically after each answer (on/off).\n"
      + "Autoplay = off\n";

  private final File file;

  private String lastLanguage = "";
  private long maxBytes = DEFAULT_MAX_BYTES;
  private int choices = DEFAULT_CHOICES;
  private int questions = DEFAULT_QUESTIONS;
  private int review = 5;
  private boolean showEmoji = true;
  private boolean speak = true;
  private boolean autoplay = false;

  /** @param baseDir the foreignLanguages directory */
  public Settings(File baseDir) {
    this.file = new File(baseDir, FILE_NAME);
  }

  public String getLastLanguage() {
    return lastLanguage;
  }

  public long getMaxBytes() {
    return maxBytes;
  }

  public int getChoices() {
    return choices;
  }

  public int getQuestions() {
    return questions;
  }

  public int getReviewFirst() {
    return review;
  }

  public boolean isShowEmoji() {
    return showEmoji;
  }

  public boolean isSpeak() {
    return speak;
  }

  public boolean isAutoplay() {
    return autoplay;
  }

  /** Creates the file from the template when missing, then loads it. */
  public void load() {
    if (!file.exists()) {
      writeText(TEMPLATE);
    }
    List<String> lines = readLines();
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      String trimmed = line.trim();
      if (trimmed.length() == 0 || trimmed.charAt(0) == '#') {
        continue;
      }
      int eq = trimmed.indexOf('=');
      if (eq < 0) {
        continue;
      }
      String key = normalizeKey(trimmed.substring(0, eq));
      String value = trimmed.substring(eq + 1).trim();
      apply(key, value);
    }
  }

  /** Saves the last used language; every other line of the file stays untouched. */
  public void saveLastLanguage(String lang) {
    this.lastLanguage = lang == null ? "" : lang.trim();
    List<String> lines = readLines();
    boolean found = false;
    for (int i = 0; i < lines.size(); i++) {
      String trimmed = lines.get(i).trim();
      if (trimmed.length() == 0 || trimmed.charAt(0) == '#') {
        continue;
      }
      int eq = trimmed.indexOf('=');
      if (eq > 0 && normalizeKey(trimmed.substring(0, eq)).equals(KEY_LAST)) {
        lines.set(i, "Last language = " + this.lastLanguage);
        found = true;
        break;
      }
    }
    if (!found) {
      lines.add("");
      lines.add("Last language = " + this.lastLanguage);
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < lines.size(); i++) {
      sb.append(lines.get(i)).append('\n');
    }
    writeText(sb.toString());
  }

  private void apply(String key, String value) {
    if (key.equals(KEY_LAST)) {
      lastLanguage = value;
    } else if (key.equals(KEY_MAX)) {
      long v = parseSize(value);
      if (v > 0) {
        maxBytes = v;
      }
    } else if (key.equals(KEY_CHOICES)) {
      int v = parseInt(value, -1);
      if (v >= 2 && v <= 8) {
        choices = v;
      }
    } else if (key.equals(KEY_QUESTIONS)) {
      int v = parseInt(value, -1);
      if (v >= 1 && v <= 500) {
        questions = v;
      }
    } else if (key.equals(KEY_REVIEW)) {
      int v = parseInt(value, -1);
      if (v >= 0 && v <= 100) {
        review = v;
      }
    } else if (key.equals(KEY_EMOJI)) {
      showEmoji = parseOnOff(value, showEmoji);
    } else if (key.equals(KEY_SPEAK)) {
      speak = parseOnOff(value, speak);
    } else if (key.equals(KEY_AUTOPLAY)) {
      autoplay = parseOnOff(value, autoplay);
    }
  }

  private static boolean parseOnOff(String value, boolean def) {
    String v = value.trim().toLowerCase(Locale.ROOT);
    if (v.equals("on") || v.equals("true") || v.equals("yes") || v.equals("1")) {
      return true;
    }
    if (v.equals("off") || v.equals("false") || v.equals("no") || v.equals("0")) {
      return false;
    }
    return def;
  }

  /** Parses sizes like 512KB, 512 kb, 1MB, 2 mb or a plain number of bytes. Returns -1 when invalid. */
  public static long parseSize(String text) {
    if (text == null) {
      return -1;
    }
    String s = text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    long mult = 1;
    if (s.endsWith("kb")) {
      mult = 1024L;
      s = s.substring(0, s.length() - 2);
    } else if (s.endsWith("mb")) {
      mult = 1024L * 1024L;
      s = s.substring(0, s.length() - 2);
    } else if (s.endsWith("k")) {
      mult = 1024L;
      s = s.substring(0, s.length() - 1);
    } else if (s.endsWith("m")) {
      mult = 1024L * 1024L;
      s = s.substring(0, s.length() - 1);
    } else if (s.endsWith("b")) {
      s = s.substring(0, s.length() - 1);
    }
    if (s.length() == 0 || s.length() > 12) {
      return -1;
    }
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) < '0' || s.charAt(i) > '9') {
        return -1;
      }
    }
    long n = Long.parseLong(s);
    return n <= 0 ? -1 : n * mult;
  }

  private static int parseInt(String s, int def) {
    try {
      return Integer.parseInt(s.trim());
    } catch (NumberFormatException e) {
      return def;
    }
  }

  private static String normalizeKey(String key) {
    return key.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
  }

  private List<String> readLines() {
    List<String> lines = new ArrayList<String>();
    BufferedReader r = null;
    try {
      r = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
      String line;
      boolean first = true;
      while ((line = r.readLine()) != null) {
        if (first && line.length() > 0 && line.charAt(0) == '\uFEFF') {
          line = line.substring(1);
        }
        first = false;
        lines.add(line);
      }
    } catch (IOException e) {
      // Unreadable file: behave as if it were empty, defaults stay in place.
    } finally {
      closeQuietly(r);
    }
    return lines;
  }

  private void writeText(String text) {
    Writer w = null;
    try {
      File dir = file.getParentFile();
      if (dir != null && !dir.exists()) {
        dir.mkdirs();
      }
      w = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
      w.write(text);
      w.flush();
    } catch (IOException e) {
      // Settings are best effort; the program keeps running with the values in memory.
    } finally {
      closeQuietly(w);
    }
  }

  private static void closeQuietly(java.io.Closeable c) {
    if (c != null) {
      try {
        c.close();
      } catch (IOException e) {
        // ignore
      }
    }
  }
}
