package net.murat.languages;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Helpers for the optional trailing emoji tag of a data line, for example
 * "limon: limone [u+1f34b]" or a flag "[u+1f1f9 u+1f1f7]". Pure Java.
 */
public final class EmojiUtil {

  /** Matches the trailing tag, including the whitespace around it. */
  private static final Pattern TAG = Pattern.compile(
      "\\s*\\[u\\+[0-9a-f]{4,6}(?:\\s+u\\+[0-9a-f]{4,6})*\\]\\s*$", Pattern.CASE_INSENSITIVE);

  private static final Pattern CODE = Pattern.compile("u\\+([0-9a-f]{4,6})", Pattern.CASE_INSENSITIVE);

  private EmojiUtil() {
  }

  /** Returns the start index of the trailing tag in the line, or -1 when there is none. */
  public static int findTag(String line) {
    Matcher m = TAG.matcher(line);
    if (m.find()) {
      return m.start();
    }
    return -1;
  }

  /**
   * Converts the tag text (for example " [u+1f1f9 u+1f1f7]") to the emoji string.
   * Returns null when a code point is invalid.
   */
  public static String tagToEmoji(String tag) {
    Matcher m = CODE.matcher(tag);
    StringBuilder sb = new StringBuilder();
    boolean any = false;
    while (m.find()) {
      int cp = Integer.parseInt(m.group(1), 16);
      if (!Character.isValidCodePoint(cp)) {
        return null;
      }
      sb.appendCodePoint(cp);
      any = true;
    }
    return any ? sb.toString() : null;
  }
}
