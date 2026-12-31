package net.murat.languages;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Text normalization used for answer comparison and for grouping equal answers.
 * Pure Java, no Android dependency.
 */
public final class TextNormalizer {

  private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

  private TextNormalizer() {
  }

  /** Returns true for languages written in Arabic script that need script-specific folding. */
  public static boolean isArabicScript(String lang) {
    if (lang == null) {
      return false;
    }
    String l = lang.trim().toLowerCase(Locale.ROOT);
    return l.equals("fa") || l.equals("ar") || l.equals("ur") || l.equals("ps");
  }

  /** Normalizes a text of the Turkish (known language) side. */
  public static String normalizeSource(String text) {
    if (text == null) {
      return "";
    }
    String s = Normalizer.normalize(text, Normalizer.Form.NFC);
    s = s.toLowerCase(TURKISH);
    return collapseSpaces(s);
  }

  /** Normalizes a text of the target language side according to the language code. */
  public static String normalizeTarget(String text, String lang) {
    if (text == null) {
      return "";
    }
    String s = Normalizer.normalize(text, Normalizer.Form.NFC);
    if (isArabicScript(lang)) {
      return foldArabicScript(s);
    }
    s = s.toLowerCase(Locale.ROOT);
    return collapseSpaces(s);
  }


  /**
   * Forgiving form used only to judge typed answers: case, accents, punctuation and
   * near letters are ignored (for example "niño" equals "nino" and "¿Cómo?" equals "como").
   * The strict normalizeTarget keys are not touched, so stored progress stays valid.
   */
  public static String normalizeLoose(String text, String lang) {
    if (text == null) {
      return "";
    }
    String s = Normalizer.normalize(text, Normalizer.Form.NFC);
    boolean arabic = isArabicScript(lang);
    if (arabic) {
      s = foldArabicScript(s);
    } else {
      s = s.toLowerCase(Locale.ROOT);
      s = Normalizer.normalize(s, Normalizer.Form.NFD);
    }
    StringBuilder sb = new StringBuilder(s.length());
    boolean prevSpace = true;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      int type = Character.getType(c);
      if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
          || type == Character.COMBINING_SPACING_MARK) {
        continue; // accents and other combining marks
      }
      if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
        if (!prevSpace) {
          sb.append(' ');
          prevSpace = true;
        }
        continue;
      }
      String rep = foldLetter(c, arabic);
      if (rep != null) {
        sb.append(rep);
        prevSpace = false;
      } else if (Character.isLetterOrDigit(c)) {
        sb.append(c);
        prevSpace = false;
      }
      // everything else (punctuation, symbols) is dropped
    }
    int n = sb.length();
    if (n > 0 && sb.charAt(n - 1) == ' ') {
      sb.setLength(n - 1);
    }
    return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC);
  }

  /** Maps look-alike letters and digits to one form; returns null when c needs no mapping. */
  private static String foldLetter(char c, boolean arabic) {
    if (c >= '\u0660' && c <= '\u0669') {
      return String.valueOf((char) ('0' + (c - '\u0660')));
    }
    if (c >= '\u06F0' && c <= '\u06F9') {
      return String.valueOf((char) ('0' + (c - '\u06F0')));
    }
    if (arabic) {
      switch (c) {
        case '\u0622': case '\u0623': case '\u0625': case '\u0671':
          return "\u0627"; // alef variants -> alef
        case '\u0629': case '\u06C0':
          return "\u0647"; // teh marbuta, heh with yeh above -> heh
        case '\u0624':
          return "\u0648"; // waw with hamza -> waw
        case '\u0626':
          return "\u06CC"; // yeh with hamza -> yeh
        default:
          return null;
      }
    }
    switch (c) {
      case '\u00F8': return "o";   // o with stroke
      case '\u00E6': return "ae";
      case '\u0153': return "oe";
      case '\u00DF': return "ss";
      case '\u0142': return "l";
      case '\u0111': return "d";
      case '\u0131': return "i";   // dotless i
      case '\u00F0': return "d";
      case '\u00FE': return "th";
      default: return null;
    }
  }

  /**
   * Arabic script folding: Arabic kaf and yeh become Persian forms, and zero-width joiners,
   * vowel marks, tatweel and all whitespace are removed.
   */
  private static String foldArabicScript(String s) {
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\u0643') {
        sb.append('\u06A9'); // Arabic kaf -> Persian kaf
      } else if (c == '\u064A' || c == '\u0649') {
        sb.append('\u06CC'); // Arabic yeh / alef maksura -> Persian yeh
      } else if (c == '\u200C' || c == '\u200D' || c == '\u200E' || c == '\u200F' || c == '\u0640') {
        continue; // ZWNJ, ZWJ, direction marks, tatweel
      } else if ((c >= '\u064B' && c <= '\u065F') || c == '\u0670') {
        continue; // harakat and dagger alef
      } else if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
        continue;
      } else {
        sb.append(c);
      }
    }
    return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC);
  }

  private static String collapseSpaces(String s) {
    StringBuilder sb = new StringBuilder(s.length());
    boolean prevSpace = true;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
        if (!prevSpace) {
          sb.append(' ');
          prevSpace = true;
        }
      } else {
        sb.append(c);
        prevSpace = false;
      }
    }
    int n = sb.length();
    if (n > 0 && sb.charAt(n - 1) == ' ') {
      sb.setLength(n - 1);
    }
    return sb.toString();
  }
}
