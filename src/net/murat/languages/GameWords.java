package net.murat.languages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Picks the lines that the pair games (Memory Match, Word Balloons, True or False Sprint) can
 * use. Unlike the letter games these also accept short phrases; they only have to fit on a card.
 * "Source" is the known language (left side of a line), "target" the language being studied.
 * Pure Java.
 */
final class GameWords {

  /** Memory Match and Word Balloons need at least this many usable lines. */
  static final int MIN_PAIRS = 6;

  private GameWords() {
  }

  /**
   * All lines whose source and target texts are short enough, one line per distinct source text
   * and per distinct target text, so that no card or balloon can have two right partners.
   */
  static List<Entry> compact(Vocabulary v, int maxTarget, int maxSource) {
    List<Entry> out = new ArrayList<Entry>();
    if (v == null) {
      return out;
    }
    Set<String> seenTarget = new HashSet<String>();
    Set<String> seenSource = new HashSet<String>();
    List<Entry> all = v.getEntries();
    for (int i = 0; i < all.size(); i++) {
      Entry e = all.get(i);
      String t = e.target.trim();
      String s = e.source.trim();
      if (t.length() == 0 || s.length() == 0 || t.length() > maxTarget || s.length() > maxSource) {
        continue;
      }
      if (e.sourceKey.equals(e.targetKey)) {
        continue; // the same text on both sides makes a pointless card
      }
      if (seenTarget.contains(e.targetKey) || seenSource.contains(e.sourceKey)) {
        continue;
      }
      seenTarget.add(e.targetKey);
      seenSource.add(e.sourceKey);
      out.add(e);
    }
    return out;
  }

  /**
   * Wrong choices taken from the given pool: distinct target texts that are not a valid answer
   * of the question. Returns fewer than requested when the pool is too small.
   */
  static List<Entry> distractors(List<Entry> pool, Vocabulary v, Entry question, int count,
      Random rnd) {
    Set<String> banned = new HashSet<String>();
    List<Entry> valid = v.validAnswers(question);
    for (int i = 0; i < valid.size(); i++) {
      banned.add(valid.get(i).targetKey);
    }
    banned.add(question.targetKey);
    List<Entry> copy = new ArrayList<Entry>(pool);
    Collections.shuffle(copy, rnd);
    List<Entry> out = new ArrayList<Entry>();
    for (int i = 0; i < copy.size() && out.size() < count; i++) {
      Entry e = copy.get(i);
      if (banned.add(e.targetKey)) {
        out.add(e);
      }
    }
    return out;
  }
}
