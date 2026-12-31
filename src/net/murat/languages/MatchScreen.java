package net.murat.languages;

import android.content.Context;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.murat.uikit.MOptionPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Memory Match game: cards lie face down; each pair is a word of the target language and its
 * meaning. Turn two cards at a time. A match scores, a mismatch costs a little and the cards
 * turn back. Every finished round brings more pairs. Rules are in MatchEngine.
 */
final class MatchScreen implements GameScreen {

  private static final String GAME = "match";
  private static final int HIDE_DELAY_MS = 1100;
  /** How long all cards are shown face up at the start of a round. */
  private static final int PREVIEW_SECONDS = 12;
  private static final String HINT_TEXT = "Turn two cards: a word and its meaning make a pair.";
  private static final String WAIT_TEXT = "Please wait and memorize the words";

  private final Languages host;
  private final ProgressStore store;
  private final boolean showEmoji;
  private final boolean rtl;
  private final List<Entry> pool;
  private final MatchEngine engine = new MatchEngine();
  private final ErrorTone tone = new ErrorTone();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random rnd = new Random();
  private final List<Entry> bag = new ArrayList<Entry>();
  private final List<Entry> roundEntries = new ArrayList<Entry>();
  private final List<TextView> cardViews = new ArrayList<TextView>();

  private final LinearLayout root;
  private final GameHeader header;
  private final TextView hintText;
  private final LinearLayout gridBox;
  private final LinearLayout doneRow;
  private final TextView doneText;

  private final Runnable hideRunnable = new Runnable() {
    @Override
    public void run() {
      engine.hideMismatch();
      refresh();
    }
  };

  private final Runnable previewTick = new Runnable() {
    @Override
    public void run() {
      previewLeft--;
      if (previewLeft <= 0) {
        endPreview();
      } else {
        showPreviewText();
        handler.postDelayed(previewTick, 1000);
      }
    }
  };

  private boolean recorded;
  private boolean previewing;
  private int previewLeft;
  private int best;

  MatchScreen(Languages host, Vocabulary vocab, List<Entry> pool, ProgressStore store,
      boolean showEmoji) {
    this.host = host;
    this.pool = pool;
    this.store = store;
    this.showEmoji = showEmoji;
    this.rtl = TextNormalizer.isArabicScript(vocab.getLang());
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
    }, Ui.TEAL);
    root.addView(header.getView(), Ui.matchWrap(c, 0));

    hintText = Ui.text(c, HINT_TEXT, 14, Ui.MUTED, false);
    hintText.setGravity(Gravity.CENTER);
    root.addView(hintText, Ui.matchWrap(c, 8));

    gridBox = new LinearLayout(c);
    gridBox.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    gp.topMargin = Ui.dp(c, 8);
    root.addView(gridBox, gp);

    doneRow = new LinearLayout(c);
    doneRow.setOrientation(LinearLayout.VERTICAL);
    doneRow.setGravity(Gravity.CENTER_HORIZONTAL);
    doneRow.setVisibility(View.GONE);
    TextView cong = Ui.text(c, "Congratulations!", 24, Ui.GREEN, true);
    cong.setGravity(Gravity.CENTER);
    doneRow.addView(cong);
    doneText = Ui.text(c, "", 14, Ui.TEXT, true);
    doneText.setGravity(Gravity.CENTER);
    doneRow.addView(doneText, Ui.matchWrap(c, 2));
    Button next = Ui.button(c, "Next round", Ui.PURPLE, 0xFFFFFFFF);
    next.setOnClickListener(new View.OnClickListener() {
      @Override
      public void onClick(View v) {
        startRound();
      }
    });
    doneRow.addView(next, Ui.matchWrap(c, 8));
    root.addView(doneRow, Ui.matchWrap(c, 6));

    engine.reset();
    startRound();
  }

  @Override
  public View getView() {
    return root;
  }

  // ---------------------------------------------------------------- game flow

  private void startRound() {
    handler.removeCallbacks(hideRunnable);
    int pairs = Math.min(MatchEngine.pairsFor(engine.rounds()), pool.size());
    if (bag.size() < pairs) {
      bag.clear();
      bag.addAll(pool);
      Collections.shuffle(bag, rnd);
    }
    roundEntries.clear();
    for (int i = 0; i < pairs; i++) {
      roundEntries.add(bag.remove(bag.size() - 1));
    }
    engine.startRound(pairs, rnd);
    doneRow.setVisibility(View.GONE);
    buildGrid();
    // The player first sees every card for a few seconds and memorizes the words.
    engine.showAll();
    previewing = true;
    previewLeft = PREVIEW_SECONDS;
    showPreviewText();
    handler.removeCallbacks(previewTick);
    handler.postDelayed(previewTick, 1000);
    refresh();
  }

  private void showPreviewText() {
    hintText.setTextColor(Ui.PURPLE);
    hintText.setTypeface(null, android.graphics.Typeface.BOLD);
    hintText.setText(WAIT_TEXT + "  (" + previewLeft + ")");
  }

  /** The preview is over: the cards turn face down and the round begins. */
  private void endPreview() {
    handler.removeCallbacks(previewTick);
    if (!previewing) {
      return;
    }
    previewing = false;
    engine.hideAll();
    hintText.setTextColor(Ui.MUTED);
    hintText.setTypeface(null, android.graphics.Typeface.NORMAL);
    hintText.setText(HINT_TEXT);
    refresh();
  }

  private void buildGrid() {
    Context c = host;
    gridBox.removeAllViews();
    cardViews.clear();
    int count = engine.size();
    int cols = MatchEngine.columnsFor(engine.pairs());
    int rows = (count + cols - 1) / cols;
    int index = 0;
    for (int r = 0; r < rows; r++) {
      LinearLayout row = new LinearLayout(c);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
      for (int k = 0; k < cols; k++) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        int m = Ui.dp(c, 4);
        lp.setMargins(m, m, m, m);
        if (index < count) {
          final int cardIndex = index;
          TextView t = new TextView(c);
          t.setGravity(Gravity.CENTER);
          t.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
          t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
          t.setAutoSizeTextTypeUniformWithConfiguration(10, 20, 1,
              TypedValue.COMPLEX_UNIT_SP);
          t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
              onCard(cardIndex);
            }
          });
          cardViews.add(t);
          row.addView(t, lp);
          index++;
        } else {
          row.addView(new View(c), lp);
        }
      }
      LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
      gridBox.addView(row, rp);
    }
  }

  private void onCard(int index) {
    if (previewing || engine.finished()) {
      return;
    }
    handler.removeCallbacks(hideRunnable);
    int result = engine.flip(index);
    if (result == MatchEngine.MISMATCH) {
      tone.play();
      handler.postDelayed(hideRunnable, HIDE_DELAY_MS);
    } else if (result == MatchEngine.MATCH) {
      if (host.isAutoplay()) {
        host.speak(roundEntries.get(engine.card(index).pair).target.trim());
      }
      if (engine.finished()) {
        doneText.setText("Round " + engine.rounds() + " finished with " + engine.moves()
            + " moves.");
        doneRow.setVisibility(View.VISIBLE);
      }
    }
    refresh();
  }

  /** Draws every card and the header from the engine state. */
  private void refresh() {
    for (int i = 0; i < cardViews.size() && i < engine.size(); i++) {
      styleCard(cardViews.get(i), engine.card(i));
    }
    header.setScore("Score " + engine.score() + "  \u00B7  Round " + (engine.rounds()
        + (engine.finished() ? 0 : 1)));
    header.setBest("Best " + Math.max(best, engine.score()));
    header.setRight("Moves " + engine.moves());
  }

  private void styleCard(TextView t, MatchEngine.Card card) {
    Context c = host;
    Entry e = roundEntries.get(card.pair);
    if (card.done) {
      t.setBackground(Ui.box(c, Ui.GREEN_BG, Ui.GREEN, 2, 12));
      t.setTextColor(Ui.TEXT);
      t.setText(cardText(e, card));
    } else if (card.up) {
      t.setBackground(Ui.box(c, Ui.CARD, Ui.PURPLE, 2, 12));
      t.setTextColor(Ui.TEXT);
      t.setText(cardText(e, card));
    } else {
      t.setBackground(Ui.pressBox(c, Ui.PURPLE, 0, 0, 12));
      t.setTextColor(0xFFFFFFFF);
      t.setText("?");
    }
    if (card.targetSide && rtl) {
      t.setTextDirection(View.TEXT_DIRECTION_RTL);
    } else {
      t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    }
  }

  private String cardText(Entry e, MatchEngine.Card card) {
    if (card.targetSide) {
      return e.target.trim();
    }
    if (showEmoji && e.emoji != null && new Paint().hasGlyph(e.emoji)) {
      return e.emoji + "\n" + e.source.trim();
    }
    return e.source.trim();
  }

  private void saveRound() {
    if (recorded) {
      return;
    }
    recorded = true;
    if (engine.score() > 0 && store.isOpen()) {
      store.recordGame(GAME, engine.score(), engine.rounds());
    }
  }

  // ---------------------------------------------------------------- GameScreen

  @Override
  public void pause() {
    // Nothing runs in the background; the preview ends and open mismatching cards turn back.
    handler.removeCallbacks(hideRunnable);
    if (previewing) {
      endPreview();
    }
    engine.hideMismatch();
    refresh();
  }

  @Override
  public void requestQuit() {
    if (engine.score() == 0) {
      host.endPractice();
      return;
    }
    pause();
    MOptionPane pane = new MOptionPane(host);
    pane.showConfirmDialog("Quit the game? Your score is saved.",
        new MOptionPane.OnConfirmListener() {
          @Override
          public void onResult(int option) {
            if (option == MOptionPane.YES_OPTION) {
              host.endPractice();
            }
          }
        });
  }

  @Override
  public void release() {
    saveRound();
    handler.removeCallbacksAndMessages(null);
    tone.release();
  }
}
