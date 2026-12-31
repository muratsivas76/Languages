package net.murat.languages;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.os.Bundle;
import android.view.KeyEvent;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import net.murat.uikit.MOptionPane;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Main and only Activity. Data lives in Download/foreignLanguages/&lt;lang&gt;/ and settings
 * in Download/foreignLanguages/settings.txt. The interface is always English.
 */
public class Languages extends Activity {

  private static final int SCREEN_MAIN = 0;
  private static final int SCREEN_PRACTICE = 1;
  private static final int SCREEN_GAMES = 2;

  private File baseDir;
  private Settings settings;
  private List<String> languages = new ArrayList<String>();
  private String currentLang = "";

  private Vocabulary vocab;
  private final ProgressStore store = new ProgressStore();
  private Speaker speaker;
  private boolean voiceSettingsOpened;
  private boolean loading;

  private MainScreen mainScreen;
  private PracticeScreen practiceScreen;
  private SessionScreen sessionScreen;
  private LetterSnakeScreen snakeScreen;
  private FallingWordsScreen fallScreen;
  private PicturePuzzleScreen puzzleScreen;
  /** The newer games (Memory Match, Word Balloons, Hangman, Word Search, Sprint). */
  private GameScreen gameScreen;
  private GamesScreen gamesScreen;
  private boolean returnToGames;
  private QuizEngine engine;
  private int screen = SCREEN_MAIN;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    MOptionPane.setThemeColors(Ui.CARD, Ui.TEXT, Ui.PURPLE);

    baseDir = new File(getMainPathName() + "/foreignLanguages");
    if (!baseDir.exists()) {
      baseDir.mkdirs();
    }
    settings = new Settings(baseDir);
    int selected = -1;
    if (baseDir.isDirectory()) {
      settings.load();
      languages = DataLoader.listLanguages(baseDir);
      selected = languages.indexOf(settings.getLastLanguage());
      if (selected < 0 && !languages.isEmpty()) {
        selected = 0;
      }
    }

    speaker = new Speaker(this, new Speaker.Listener() {
      @Override
      public void onSpeakerChanged() {
        if (mainScreen != null) {
          mainScreen.setSpeechAvailable(canSpeak(), speechStatus());
        }
      }
    });

    mainScreen = new MainScreen(this, languages, selected);
    setContentView(mainScreen.getView());
    registerBackHandling();

    if (!baseDir.isDirectory()) {
      mainScreen.showProblem("Folder not found", baseDir.getAbsolutePath()
          + "\nCreate it and add one folder per language (fa, de, it ...). "
          + "If the folder exists, see management.txt about file access.");
    } else if (languages.isEmpty()) {
      mainScreen.showProblem("No language folders", "Add a folder such as fa or it inside "
          + baseDir.getAbsolutePath() + ". If it is there, grant file access (management.txt).");
    } else {
      currentLang = languages.get(selected);
      generate();
    }
  }

  /**
   * Resolves the base download path (e.g., Download/) without exposing the internal
   * Android/data/... structure. Same method as the Ray Tracer project.
   */
  private String getMainPathName() {
    File path = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
    String px = path.getAbsolutePath();

    String exclude = "Android/data/" + getPackageName() + "/files/";
    px = px.replace(exclude, "");

    return px;
  }

  // ---------------------------------------------------------------- called by the screens

  /** The user picked another language in the combo box. */
  void onLanguageChosen(String lang) {
    if (loading) {
      return;
    }
    currentLang = lang;
    settings.saveLastLanguage(lang);
    generate();
  }

  /** The Generate button: rebuild the database of the selected language. */
  void onGenerateClicked() {
    String lang = mainScreen.getSelectedLanguage();
    if (lang == null) {
      return;
    }
    currentLang = lang;
    settings.saveLastLanguage(lang);
    generate();
  }

  /** @param reverse true to show the target text and ask for the Turkish meaning */
  void startPractice(boolean reverse) {
    if (!QuizEngine.canStart(vocab) || !store.isOpen()) {
      new MOptionPane(this).showMessageDialog("Generate a database with at least two entries first.");
      return;
    }
    engine = new QuizEngine(vocab, store, settings.getChoices(), settings.getQuestions(),
        new Random(), reverse);
    engine.setReviewFirst(settings.getReviewFirst());
    practiceScreen = new PracticeScreen(this, engine, settings.isShowEmoji());
    screen = SCREEN_PRACTICE;
    setContentView(practiceScreen.getView());
  }

  /** True when speaking is switched on in settings and the phone has a voice for the language. */
  boolean canSpeak() {
    return settings.isSpeak() && speaker != null && speaker.isAvailable();
  }

  /** Explains why speaking is unavailable; shown under the Listening button. */
  String speechStatus() {
    if (!settings.isSpeak()) {
      return "Speaking is switched off in settings.txt (Speak = off).";
    }
    return speaker == null ? "" : speaker.getStatus();
  }

  /** Opens the text-to-speech settings of the phone; falls back to the main settings. */
  void openVoiceSettings() {
    voiceSettingsOpened = true;
    try {
      startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
    } catch (RuntimeException e) {
      try {
        startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
      } catch (RuntimeException e2) {
        voiceSettingsOpened = false;
      }
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    // After the user changed voice settings the engine is started again to see the new data.
    if (voiceSettingsOpened && speaker != null) {
      voiceSettingsOpened = false;
      String lang = speaker.getLanguage();
      speaker.shutdown();
      speaker = new Speaker(this, new Speaker.Listener() {
        @Override
        public void onSpeakerChanged() {
          if (mainScreen != null) {
            mainScreen.setSpeechAvailable(canSpeak(), speechStatus());
          }
        }
      });
      speaker.setLanguage(lang);
    }
  }

  boolean isAutoplay() {
    return settings.isAutoplay();
  }

  void speak(String text) {
    if (canSpeak()) {
      speaker.speak(text);
    }
  }

  /** Listening exercise: hear the target text, choose the Turkish meaning. */
  void startListening() {
    if (!QuizEngine.canStart(vocab) || !store.isOpen() || !canSpeak()) {
      return;
    }
    engine = new QuizEngine(vocab, store, settings.getChoices(), settings.getQuestions(),
        new Random(), true);
    engine.setReviewFirst(settings.getReviewFirst());
    sessionScreen = new ListeningScreen(this, engine);
    screen = SCREEN_PRACTICE;
    setContentView(sessionScreen.getView());
  }

  /** Typed answer exercise. */
  void startTyped() {
    if (!QuizEngine.canStart(vocab) || !store.isOpen()) {
      return;
    }
    engine = QuizEngine.forEntries(vocab, store, settings.getQuestions(), new Random(), 0);
    engine.setReviewFirst(settings.getReviewFirst());
    sessionScreen = new TypedScreen(this, engine, vocab, settings.isShowEmoji());
    screen = SCREEN_PRACTICE;
    setContentView(sessionScreen.getView());
  }

  /** Sentence ordering exercise; uses only entries with three or more words. */
  void startOrdering() {
    if (!QuizEngine.canStart(vocab) || !store.isOpen()) {
      return;
    }
    engine = QuizEngine.forEntries(vocab, store, settings.getQuestions(), new Random(), 3);
    engine.setReviewFirst(settings.getReviewFirst());
    if (engine.total() == 0) {
      engine = null;
      new MOptionPane(this).showMessageDialog("No sentences with at least three words found.");
      return;
    }
    sessionScreen = new OrderScreen(this, engine, vocab, settings.isShowEmoji());
    screen = SCREEN_PRACTICE;
    setContentView(sessionScreen.getView());
  }

  /** The Games menu with the three games. */
  void openGames() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    if (gamesScreen == null) {
      gamesScreen = new GamesScreen(this);
    }
    screen = SCREEN_GAMES;
    setContentView(gamesScreen.getView());
  }

  /** Back from the Games menu to the main screen. */
  void closeGames() {
    screen = SCREEN_MAIN;
    setContentView(mainScreen.getView());
  }

  /** Letter Snake Game: spell the target words by steering the snake over their letters. */
  void startSnake() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = SnakeWords.select(vocab);
    if (pool.size() < SnakeWords.MIN_WORDS) {
      new MOptionPane(this).showMessageDialog("The game needs at least " + SnakeWords.MIN_WORDS
          + " single words of up to " + SnakeWords.MAX_LETTERS + " letters.");
      return;
    }
    snakeScreen = new LetterSnakeScreen(this, vocab.getLang(), pool, store,
        settings.isShowEmoji());
    returnToGames = true;
    screen = SCREEN_PRACTICE;
    setContentView(snakeScreen.getView());
  }

  /** Falling Words game: type the falling word on the keypad before it reaches the line. */
  void startFalling() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<FallWords.Prepared> pool =
        FallWords.prepareAll(SnakeWords.select(vocab), vocab.getLang());
    if (pool.size() < SnakeWords.MIN_WORDS) {
      new MOptionPane(this).showMessageDialog("The game needs at least " + SnakeWords.MIN_WORDS
          + " single words of up to " + SnakeWords.MAX_LETTERS + " letters.");
      return;
    }
    fallScreen = new FallingWordsScreen(this, vocab.getLang(), pool, store,
        settings.isShowEmoji());
    returnToGames = true;
    screen = SCREEN_PRACTICE;
    setContentView(fallScreen.getView());
  }

  /** Picture Puzzle: put the pieces of a picture with a word and emoji back together. */
  void startPuzzle() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = SnakeWords.select(vocab);
    if (pool.size() < SnakeWords.MIN_WORDS) {
      new MOptionPane(this).showMessageDialog("The game needs at least " + SnakeWords.MIN_WORDS
          + " single words of up to " + SnakeWords.MAX_LETTERS + " letters.");
      return;
    }
    puzzleScreen = new PicturePuzzleScreen(this, vocab.getLang(), pool, store,
        settings.isShowEmoji());
    returnToGames = true;
    screen = SCREEN_PRACTICE;
    setContentView(puzzleScreen.getView());
  }

  /** Opens one of the newer games and remembers to return to the Games menu afterwards. */
  private void openGame(GameScreen game) {
    gameScreen = game;
    returnToGames = true;
    screen = SCREEN_PRACTICE;
    setContentView(game.getView());
  }

  private void showNotEnough(String what) {
    new MOptionPane(this).showMessageDialog("The game needs at least " + what + ".");
  }

  /** Memory Match: turn cards and find each word of the language with its meaning. */
  void startMatch() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = GameWords.compact(vocab, 22, 26);
    if (pool.size() < GameWords.MIN_PAIRS) {
      showNotEnough(GameWords.MIN_PAIRS + " different short words or phrases");
      return;
    }
    openGame(new MatchScreen(this, vocab, pool, store, settings.isShowEmoji()));
  }

  /** Word Balloons: pop the balloon that carries the word of the shown meaning. */
  void startBalloons() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = GameWords.compact(vocab, 22, 26);
    if (pool.size() < GameWords.MIN_PAIRS) {
      showNotEnough(GameWords.MIN_PAIRS + " different short words or phrases");
      return;
    }
    openGame(new BalloonScreen(this, vocab, pool, store, settings.isShowEmoji()));
  }

  /** Hangman: guess the letters of a word from its meaning. */
  void startHangman() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<HangmanEngine.Word> pool =
        HangmanEngine.prepareAll(SnakeWords.select(vocab), vocab.getLang());
    if (pool.size() < SnakeWords.MIN_WORDS) {
      showNotEnough(SnakeWords.MIN_WORDS + " single words of up to " + SnakeWords.MAX_LETTERS
          + " letters");
      return;
    }
    openGame(new HangmanScreen(this, vocab.getLang(), pool, store, settings.isShowEmoji()));
  }

  /** Word Search: find hidden words in a grid of letters. */
  void startWordSearch() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = SnakeWords.select(vocab);
    if (pool.size() < SnakeWords.MIN_WORDS) {
      showNotEnough(SnakeWords.MIN_WORDS + " single words of up to " + SnakeWords.MAX_LETTERS
          + " letters");
      return;
    }
    openGame(new WordSearchScreen(this, vocab.getLang(), pool, store, settings.isShowEmoji()));
  }

  /** True or False Sprint: 60 seconds of "does this word mean this?". */
  void startSprint() {
    if (vocab == null || !store.isOpen()) {
      return;
    }
    List<Entry> pool = GameWords.compact(vocab, 30, 40);
    if (pool.size() < GameWords.MIN_PAIRS) {
      showNotEnough(GameWords.MIN_PAIRS + " different short words or phrases");
      return;
    }
    openGame(new SprintScreen(this, vocab, pool, store, settings.isShowEmoji()));
  }

  void endPractice() {
    if (snakeScreen != null) {
      snakeScreen.release();
      snakeScreen = null;
    }
    if (fallScreen != null) {
      fallScreen.release();
      fallScreen = null;
    }
    if (puzzleScreen != null) {
      puzzleScreen.release();
      puzzleScreen = null;
    }
    if (gameScreen != null) {
      gameScreen.release();
      gameScreen = null;
    }
    if (speaker != null) {
      speaker.stop();
    }
    if (engine != null) {
      engine.finish();
    }
    engine = null;
    practiceScreen = null;
    sessionScreen = null;
    mainScreen.setLastSession(store.getLastSession());
    if (returnToGames && gamesScreen != null) {
      // A game was played: go back to the Games menu, not to the main screen.
      returnToGames = false;
      screen = SCREEN_GAMES;
      setContentView(gamesScreen.getView());
    } else {
      returnToGames = false;
      screen = SCREEN_MAIN;
      setContentView(mainScreen.getView());
    }
  }

  /** Saves the last language, closes the progress database and removes the task. */
  void exitApp() {
    if (currentLang.length() > 0) {
      settings.saveLastLanguage(currentLang);
    }
    store.close();
    if (speaker != null) {
      speaker.shutdown();
    }
    finishAndRemoveTask();
  }

  // ---------------------------------------------------------------- database generation

  private void generate() {
    if (loading || currentLang.length() == 0) {
      return;
    }
    loading = true;
    mainScreen.showBusy();
    final String lang = currentLang;
    final File langDir = new File(baseDir, lang);
    final long maxBytes = settings.getMaxBytes();
    store.close();
    new Thread(new Runnable() {
      @Override
      public void run() {
        final DataLoader.Report r = new DataLoader.Report();
        final Vocabulary v = DataLoader.load(langDir, lang, maxBytes, r);
        runOnUiThread(new Runnable() {
          @Override
          public void run() {
            onGenerated(lang, langDir, v, r, maxBytes);
          }
        });
      }
    }).start();
  }

  private void onGenerated(String lang, File langDir, Vocabulary v, DataLoader.Report r,
      long maxBytes) {
    loading = false;
    if (isFinishing() || isDestroyed()) {
      return;
    }
    vocab = v;
    speaker.setLanguage(lang);
    boolean opened = store.open(langDir);
    if (v.size() == 0) {
      mainScreen.showProblem("No data found", "The folder " + lang
          + " has no readable .txt lines. Each line must look like \"known language: target language\".");
    } else {
      mainScreen.showReady(v, r, maxBytes);
      if (!opened) {
        mainScreen.showProblem("Progress file problem", "Could not open .progress.db in the "
            + lang + " folder. Practice is disabled.");
      }
    }
    mainScreen.setLastSession(opened ? store.getLastSession() : null);
  }

  // ---------------------------------------------------------------- back handling

  private void handleBack() {
    if (screen == SCREEN_PRACTICE && practiceScreen != null) {
      practiceScreen.requestQuit();
    } else if (screen == SCREEN_PRACTICE && sessionScreen != null) {
      sessionScreen.requestQuit();
    } else if (screen == SCREEN_PRACTICE && snakeScreen != null) {
      snakeScreen.requestQuit();
    } else if (screen == SCREEN_PRACTICE && fallScreen != null) {
      fallScreen.requestQuit();
    } else if (screen == SCREEN_PRACTICE && puzzleScreen != null) {
      puzzleScreen.requestQuit();
    } else if (screen == SCREEN_PRACTICE && gameScreen != null) {
      gameScreen.requestQuit();
    } else if (screen == SCREEN_GAMES) {
      closeGames();
    } else {
      exitApp();
    }
  }

  /**
   * Android 13+ delivers the back gesture to a callback, older versions send a key event.
   */
  private void registerBackHandling() {
    if (Build.VERSION.SDK_INT >= 33) {
      getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
          OnBackInvokedDispatcher.PRIORITY_DEFAULT, new OnBackInvokedCallback() {
            @Override
            public void onBackInvoked() {
              handleBack();
            }
          });
    }
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    if (Build.VERSION.SDK_INT < 33 && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
      if (event.getAction() == KeyEvent.ACTION_UP) {
        handleBack();
      }
      return true;
    }
    return super.dispatchKeyEvent(event);
  }

  @Override
  protected void onPause() {
    if (snakeScreen != null) {
      snakeScreen.pause();
    }
    if (fallScreen != null) {
      fallScreen.pause();
    }
    if (puzzleScreen != null) {
      puzzleScreen.pause();
    }
    if (gameScreen != null) {
      gameScreen.pause();
    }
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    if (snakeScreen != null) {
      snakeScreen.release();
      snakeScreen = null;
    }
    if (fallScreen != null) {
      fallScreen.release();
      fallScreen = null;
    }
    if (puzzleScreen != null) {
      puzzleScreen.release();
      puzzleScreen = null;
    }
    if (gameScreen != null) {
      gameScreen.release();
      gameScreen = null;
    }
    store.close();
    if (speaker != null) {
      speaker.shutdown();
    }
    super.onDestroy();
  }
}
