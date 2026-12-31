package net.murat.languages;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Hangman game: the meaning of a word (and its emoji) is shown, the word is hidden behind
 * blanks and the player guesses its letters on a keypad. Six wrong guesses hang the word and
 * cost one of three lives. Rules are in HangmanEngine.
 */
final class HangmanScreen implements GameScreen {

  private static final String GAME = "hangman";

  private static final int PLAYING = 0;
  private static final int RESOLVED = 1;
  private static final int OVER = 2;

  private final Languages host;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<HangmanEngine.Word> pool;
  private final HangmanEngine engine = new HangmanEngine();
  private final ErrorTone tone = new ErrorTone();
  private final Random rnd = new Random();
  private final List<HangmanEngine.Word> bag = new ArrayList<HangmanEngine.Word>();

  private final LinearLayout root;
  private final GameHeader header;
  private final MeaningCard meaning;
  private final HangmanView gallows;
  private final TextView wordText;
  private final KeyPad pad;
  private final LinearLayout resultRow;
  private final TextView resultTitle;
  private final TextView resultDetail;
  private final Button primary;
  private final Button secondary;

  private int state = PLAYING;
  private boolean recorded;
  private int best;
  private HangmanEngine.Word last;

  HangmanScreen(Languages host, String lang, List<HangmanEngine.Word> pool,
      ProgressStore store, boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(lang);
    this.best = store.isOpen() ? store.getBestGame(GAME) : 0;
    Context c = host;

    root = new LinearLayout(c);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.BG);
    Ui.applyInsets(root, Ui.dp(c, 14));

    header = new GameHeader(c, new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        requestQuit();
      }
    }, Ui.RED);
    root.addView(header.getView(), Ui.matchWrap(c, 0));

    meaning = new MeaningCard(c, 22);
    root.addView(meaning.getView(), Ui.matchWrap(c, 10));

    gallows = new HangmanView(c);
    LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    gp.topMargin = Ui.dp(c, 6);
    root.addView(gallows, gp);

    wordText = Ui.text(c, "", 34, Ui.TEXT, true);
    wordText.setGravity(Gravity.CENTER);
    wordText.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
    root.addView(wordText, Ui.matchWrap(c, 4));

    pad = new KeyPad(c, HangmanEngine.alphabet(pool), rtl, new KeyPad.Listener() {
      @Override
      public void onKey(String key) {
        onGuess(key);
      }
    });
    root.addView(pad.getView(), Ui.matchWrap(c, 8));

    resultRow = new LinearLayout(c);
    resultRow.setOrientation(LinearLayout.VERTICAL);
    resultRow.setGravity(Gravity.CENTER_HORIZONTAL);
    resultRow.setVisibility(View.GONE);
    resultTitle = Ui.text(c, "", 24, Ui.GREEN, true);
    resultTitle.setGravity(Gravity.CENTER);
    resultRow.addView(resultTitle);
    resultDetail = Ui.text(c, "", 16, Ui.TEXT, true);
    resultDetail.setGravity(Gravity.CENTER);
    resultDetail.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    resultRow.addView(resultDetail, Ui.matchWrap(c, 4));
    primary = Ui.button(c, "Next word", Ui.PURPLE, 0xFFFFFFFF);
    resultRow.addView(primary, Ui.matchWrap(c, 8));
    secondary = Ui.button(c, "Back to menu", Ui.GREY_BTN, Ui.TEXT);
    secondary.setVisibility(View.GONE);
    resultRow.addView(secondary, Ui.matchWrap(c, 6));
    root.addView(resultRow, Ui.matchWrap(c, 8));

    primary.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        if (state == OVER) {
          startNewGame();
        } else {
          startWord();
        }
      }
    });
    secondary.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        HangmanScreen.this.host.endPractice();
      }
    });

    startNewGame();
  }

  @Override
  public View getView() {
    return root;
  }

  // ---------------------------------------------------------------- game flow

  private void startNewGame() {
    recorded = false;
    engine.reset();
    startWord();
  }

  private void startWord() {
    HangmanEngine.Word w = pickWord();
    if (w == null) {
      return;
    }
    last = w;
    state = PLAYING;
    engine.start(w);
    pad.resetMarks();
    gallows.setWrong(0);
    meaning.set(w.entry.source.trim(), w.entry.emoji, showEmoji);
    resultRow.setVisibility(View.GONE);
    secondary.setVisibility(View.GONE);
    pad.getView().setVisibility(View.VISIBLE);
    renderWord(Ui.TEXT);
    updateHeader();
  }

  private HangmanEngine.Word pickWord() {
    if (pool.isEmpty()) {
      return null;
    }
    if (bag.isEmpty()) {
      bag.addAll(pool);
      Collections.shuffle(bag, rnd);
      // The same word never comes twice in a row, also across two bags.
      if (bag.size() > 1 && bag.get(bag.size() - 1) == last) {
        Collections.swap(bag, bag.size() - 1, 0);
      }
    }
    return bag.remove(bag.size() - 1);
  }

  /** Writes the word with blanks for the letters that are not uncovered. */
  private void renderWord(int color) {
    HangmanEngine.Word w = engine.word();
    if (w == null) {
      return;
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < w.units.size(); i++) {
      if (i > 0 && !rtl) {
        sb.append(' ');
      }
      if (engine.isRevealed(i)) {
        String u = w.units.get(i);
        sb.append(rtl ? u : u.toUpperCase(Locale.ROOT));
      } else {
        sb.append('_');
      }
    }
    wordText.setTextColor(color);
    wordText.setText(sb.toString());
  }

  private void onGuess(String key) {
    if (state != PLAYING) {
      return;
    }
    int result = engine.guess(key);
    if (result == HangmanEngine.NONE) {
      return;
    }
    boolean good = result == HangmanEngine.HIT || result == HangmanEngine.WON;
    pad.mark(key, good);
    gallows.setWrong(engine.wrong());
    if (!good) {
      tone.play();
    }
    if (result == HangmanEngine.WON) {
      renderWord(Ui.GREEN);
      finishWord(true);
    } else if (result == HangmanEngine.LOST) {
      renderWord(Ui.RED);
      finishWord(false);
    } else {
      renderWord(Ui.TEXT);
    }
    updateHeader();
  }

  private void finishWord(boolean won) {
    Entry e = engine.word().entry;
    pad.getView().setVisibility(View.GONE);
    resultRow.setVisibility(View.VISIBLE);
    if (won) {
      state = RESOLVED;
      resultTitle.setTextColor(Ui.GREEN);
      resultTitle.setText("Correct!");
      resultDetail.setText(e.source.trim() + "  =  " + e.target.trim());
      primary.setText("Next word");
    } else if (engine.isOver()) {
      state = OVER;
      saveRound();
      best = Math.max(best, engine.score());
      resultTitle.setTextColor(Ui.RED);
      resultTitle.setText("Game over");
      resultDetail.setText(e.source.trim() + "  =  " + e.target.trim() + "\nScore "
          + engine.score() + "  \u00B7  Words " + engine.solved() + "\nBest " + best);
      primary.setText("Play again");
      secondary.setVisibility(View.VISIBLE);
    } else {
      state = RESOLVED;
      resultTitle.setTextColor(Ui.RED);
      resultTitle.setText("The word was");
      resultDetail.setText(e.source.trim() + "  =  " + e.target.trim());
      primary.setText("Next word");
    }
    if (host.isAutoplay()) {
      host.speak(e.target.trim());
    }
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if ((engine.score() > 0 || engine.solved() > 0) && store.isOpen()) {
      store.recordGame(GAME, engine.score(), engine.solved());
    }
  }

  private void updateHeader() {
    header.setScore("Score " + engine.score() + "  \u00B7  Words " + engine.solved());
    header.setBest("Best " + Math.max(best, engine.score()));
    header.setRight(GameHeader.hearts(engine.lives(), HangmanEngine.START_LIVES));
  }

  // ---------------------------------------------------------------- GameScreen

  @Override
  public void pause() {
    // Nothing runs in the background in this game.
  }

  @Override
  public void requestQuit() {
    if (state == OVER || (engine.score() == 0 && engine.solved() == 0
        && engine.lives() == HangmanEngine.START_LIVES)) {
      host.endPractice();
      return;
    }
    MOptionPane pane = new MOptionPane(host);
    pane.showConfirmDialog("Quit the game? Your score is saved.",
        new MOptionPane.OnConfirmListener() {
          @Override
          public void onResult(int option) {
            if (option == MOptionPane.YES_OPTION) {
              saveRound();
              host.endPractice();
            }
          }
        });
  }

  @Override
  public void release() {
    saveRound();
    tone.release();
  }
}
