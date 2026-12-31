package net.murat.languages;

/** One multiple choice question: the entry asked, the shuffled options and the right index. */
public final class Question {

  public final Entry entry;
  public final String[] options;
  public final int correctIndex;
  /** True when the target text is shown and the Turkish meaning is asked. */
  public final boolean reverse;

  public Question(Entry entry, String[] options, int correctIndex) {
    this(entry, options, correctIndex, false);
  }

  public Question(Entry entry, String[] options, int correctIndex, boolean reverse) {
    this.entry = entry;
    this.options = options;
    this.correctIndex = correctIndex;
    this.reverse = reverse;
  }

  /** The text shown as the question. */
  public String prompt() {
    return reverse ? entry.target : entry.source;
  }
}
