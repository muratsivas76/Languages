package net.murat.languages;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The in-memory database of one language. Entries with the same Turkish text form a group
 * of valid answers, so a collision is never counted as a mistake. Pure Java.
 */
public final class Vocabulary {

  private final String lang;
  private final List<Entry> entries = new ArrayList<Entry>();
  private final Map<String, List<Entry>> bySource = new HashMap<String, List<Entry>>();
  private final Map<String, List<Entry>> byTarget = new HashMap<String, List<Entry>>();
  private int emojiCount;

  public Vocabulary(String lang) {
    this.lang = lang;
  }

  public String getLang() {
    return lang;
  }

  public int size() {
    return entries.size();
  }

  public int emojiSize() {
    return emojiCount;
  }

  public List<Entry> getEntries() {
    return entries;
  }

  void add(Entry e) {
    entries.add(e);
    List<Entry> group = bySource.get(e.sourceKey);
    if (group == null) {
      group = new ArrayList<Entry>(1);
      bySource.put(e.sourceKey, group);
    }
    group.add(e);
    List<Entry> tg = byTarget.get(e.targetKey);
    if (tg == null) {
      tg = new ArrayList<Entry>(1);
      byTarget.put(e.targetKey, tg);
    }
    tg.add(e);
    if (e.hasEmoji()) {
      emojiCount++;
    }
  }

  /** Called after loading; reserved for future indexes. */
  void finish() {
  }

  /** Number of entries whose target text has at least the given number of words. */
  public int countWithWords(int minWords) {
    int c = 0;
    for (int i = 0; i < entries.size(); i++) {
      if (entries.get(i).wordCount() >= minWords) {
        c++;
      }
    }
    return c;
  }

  /** All valid answers (entries) for the Turkish text of the given entry. */
  public List<Entry> validAnswers(Entry question) {
    List<Entry> g = bySource.get(question.sourceKey);
    if (g == null) {
      List<Entry> one = new ArrayList<Entry>(1);
      one.add(question);
      return one;
    }
    return g;
  }

  /** All entries that share the target text of the given entry (valid Turkish answers). */
  public List<Entry> validSources(Entry question) {
    List<Entry> g = byTarget.get(question.targetKey);
    if (g == null) {
      List<Entry> one = new ArrayList<Entry>(1);
      one.add(question);
      return one;
    }
    return g;
  }

  /**
   * Reverse direction: picks wrong Turkish choices, distinct texts that are not valid
   * Turkish answers of the question.
   */
  public List<Entry> sourceDistractors(Entry question, int count, Random rnd) {
    Set<String> banned = new HashSet<String>();
    List<Entry> g = validSources(question);
    for (int i = 0; i < g.size(); i++) {
      banned.add(g.get(i).sourceKey);
    }
    List<Entry> out = new ArrayList<Entry>();
    int n = entries.size();
    if (n == 0 || count <= 0) {
      return out;
    }
    int tries = 0;
    int maxTries = Math.max(200, count * 50);
    while (out.size() < count && tries < maxTries) {
      tries++;
      Entry c = entries.get(rnd.nextInt(n));
      if (banned.add(c.sourceKey)) {
        out.add(c);
      }
    }
    return out;
  }

  /**
   * True when the typed or chosen text equals any valid answer of the question.
   * The comparison is forgiving: case, accents and punctuation are ignored.
   */
  public boolean isCorrect(Entry question, String answer) {
    String key = TextNormalizer.normalizeLoose(answer, lang);
    if (key.length() == 0) {
      return false;
    }
    List<Entry> g = validAnswers(question);
    for (int i = 0; i < g.size(); i++) {
      if (TextNormalizer.normalizeLoose(g.get(i).target, lang).equals(key)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Picks wrong choices: distinct targets that are not valid answers of the question.
   * Returns fewer than requested when the vocabulary is too small.
   */
  public List<Entry> distractors(Entry question, int count, Random rnd) {
    Set<String> banned = new HashSet<String>();
    List<Entry> g = validAnswers(question);
    for (int i = 0; i < g.size(); i++) {
      banned.add(g.get(i).targetKey);
    }
    List<Entry> out = new ArrayList<Entry>();
    int n = entries.size();
    if (n == 0 || count <= 0) {
      return out;
    }
    int tries = 0;
    int maxTries = Math.max(200, count * 50);
    while (out.size() < count && tries < maxTries) {
      tries++;
      Entry c = entries.get(rnd.nextInt(n));
      if (banned.add(c.targetKey)) {
        out.add(c);
      }
    }
    return out;
  }
}
