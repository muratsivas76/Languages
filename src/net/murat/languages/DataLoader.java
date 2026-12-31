package net.murat.languages;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the txt files of one language folder and builds a Vocabulary. Files are read in
 * alphabetical order; reading stops as soon as the byte limit is reached. Pure Java.
 */
public final class DataLoader {

  /** What happened while loading, for the status card. */
  public static final class Report {
    public int filesRead;
    public int filesSkipped;
    public int lines;
    public int badLines;
    public int duplicates;
    public long bytesRead;
    public boolean limitReached;
  }

  private DataLoader() {
  }

  /** Lists language folders (direct subfolders without a leading dot), sorted by name. */
  public static List<String> listLanguages(File baseDir) {
    List<String> out = new ArrayList<String>();
    File[] dirs = baseDir.listFiles();
    if (dirs == null) {
      return out;
    }
    for (int i = 0; i < dirs.length; i++) {
      File f = dirs[i];
      if (f.isDirectory() && !f.getName().startsWith(".")) {
        out.add(f.getName());
      }
    }
    java.util.Collections.sort(out);
    return out;
  }

  /**
   * Loads one language folder.
   *
   * @param langDir folder such as foreignLanguages/fa
   * @param lang language code used for normalization
   * @param maxBytes maximum number of bytes to read in total
   * @param report filled with the loading statistics
   */
  public static Vocabulary load(File langDir, String lang, long maxBytes, Report report) {
    Vocabulary vocab = new Vocabulary(lang);
    File[] files = langDir.listFiles();
    if (files == null) {
      return vocab;
    }
    List<File> txt = new ArrayList<File>();
    for (int i = 0; i < files.length; i++) {
      String name = files[i].getName();
      if (files[i].isFile() && !name.startsWith(".")
          && name.toLowerCase(Locale.ROOT).endsWith(".txt")) {
        txt.add(files[i]);
      }
    }
    File[] sorted = txt.toArray(new File[txt.size()]);
    Arrays.sort(sorted);

    Set<String> seen = new HashSet<String>();
    for (int i = 0; i < sorted.length; i++) {
      if (report.limitReached) {
        report.filesSkipped++;
        continue;
      }
      // The file in which the limit is hit still counts as read (partly).
      readFile(sorted[i], lang, maxBytes, report, vocab, seen);
      report.filesRead++;
    }
    vocab.finish();
    return vocab;
  }

  private static void readFile(File f, String lang, long maxBytes, Report report,
      Vocabulary vocab, Set<String> seen) {
    BufferedReader r = null;
    try {
      r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
      String line;
      boolean first = true;
      while ((line = r.readLine()) != null) {
        if (first && line.length() > 0 && line.charAt(0) == '\uFEFF') {
          line = line.substring(1);
        }
        first = false;
        long len = line.getBytes("UTF-8").length + 1L;
        if (report.bytesRead + len > maxBytes) {
          report.limitReached = true;
          return;
        }
        report.bytesRead += len;
        if (line.trim().length() == 0) {
          continue;
        }
        report.lines++;
        Entry e = parseLine(line, lang);
        if (e == null) {
          report.badLines++;
          continue;
        }
        if (!seen.add(e.sourceKey + "\u0001" + e.targetKey)) {
          report.duplicates++;
          continue;
        }
        vocab.add(e);
      }
    } catch (IOException ex) {
      report.badLines++;
    } finally {
      if (r != null) {
        try {
          r.close();
        } catch (IOException ex) {
          // ignore
        }
      }
    }
  }

  /** Parses "Turkish: target [u+xxxx]". Returns null for an invalid line. */
  public static Entry parseLine(String line, String lang) {
    String body = line;
    String emoji = null;
    int tag = EmojiUtil.findTag(line);
    if (tag >= 0) {
      emoji = EmojiUtil.tagToEmoji(line.substring(tag));
      body = line.substring(0, tag);
    }
    int colon = body.indexOf(':');
    if (colon <= 0) {
      return null;
    }
    String source = body.substring(0, colon).trim();
    String target = body.substring(colon + 1).trim();
    if (source.length() == 0 || target.length() == 0) {
      return null;
    }
    String sk = TextNormalizer.normalizeSource(source);
    String tk = TextNormalizer.normalizeTarget(target, lang);
    if (sk.length() == 0 || tk.length() == 0) {
      return null;
    }
    return new Entry(source, target, sk, tk, emoji);
  }
}
