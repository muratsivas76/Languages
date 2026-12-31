package net.murat.languages;

/**
 * One data line: a Turkish text, its target language text and an optional emoji.
 * The keys are the normalized forms used for comparison.
 */
public final class Entry {

  public final String source;
  public final String target;
  public final String sourceKey;
  public final String targetKey;
  /** Emoji as a ready-to-draw string, or null when the line has no emoji tag. */
  public final String emoji;

  public Entry(String source, String target, String sourceKey, String targetKey, String emoji) {
    this.source = source;
    this.target = target;
    this.sourceKey = sourceKey;
    this.targetKey = targetKey;
    this.emoji = emoji;
  }

  /** Number of whitespace separated words of the target text. */
  public int wordCount() {
    String t = target.trim();
    if (t.length() == 0) {
      return 0;
    }
    return t.split("\\s+").length;
  }

  public boolean hasEmoji() {
    return emoji != null;
  }

  @Override
  public String toString() {
    return source + ": " + target;
  }
}
