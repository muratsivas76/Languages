# Languages

An offline, Duolingo-style language practice app for Android. It builds its exercises from
plain text files that **you** write, so it works with any language, needs no internet, no
account and no extra libraries.

The interface is always English, whatever language you study. The source (known) language
of the data is whatever language you write on the left of the colon (the language you already
know, for example Turkish or English): each line is `source language: target language`.

License: GPL v3. Package `net.murat.languages`, pure Android (`extends Activity`, no androidx).

## Features

Five exercises, all built from your own data:

- **Multiple choice**: a source language text is shown, pick the target language text.
- **Reverse choice**: the target text is shown, pick the source language meaning.
- **Typed answer**: type the translation yourself.
- **Sentence ordering**: put shuffled words in the right order (entries with 3 to 12 words).
- **Listening**: the phone speaks the target text, pick the source language meaning.

Eight games, all behind one **Games** button on the main screen (learn words by playing!):

- **Letter Snake Game**: the meaning (and its emoji) is shown on top; swipe to steer a
  snake over the letters of the target word, in the right order. Only single words of at most
  eight letters are used. A wrong letter costs a point and plays a short buzz, and the round ends
  when the snake hits the wall or itself. The best score is kept per language.
- **Falling Words**: a word of the target language falls towards a red line; type it on the
  small keypad at the bottom (built from the letters of your data, accents are not needed).
  Correct key +5, wrong key -5 with a buzz, three lives. The meaning (and its emoji)
  stays below the falling area. Only single words of at most eight letters are used. The word
  falls faster as you go; the current level is shown at the top.
- **Picture Puzzle**: a word of at most eight letters (with its emoji, when it has one) is drawn
  into a 512x512 picture in memory, cut into pieces and shuffled. Touch a piece and then another
  one to swap them, or drag a piece onto another. Press **Control**: a complete picture scores
  and shows "Congratulations!", otherwise the error buzz plays. The grid grows from 3x3 to 5x5
  as you solve pictures. **Show picture** (hold the button) shows the finished picture for
  3 points.
- **Memory Match**: cards lie face down; each pair is a word of the target language and its
  meaning. Turn two cards at a time. A match +10, a mismatch -2. Every finished round brings
  more pairs (6, 8, 10, 12). Short phrases work too, not only single words.
- **Word Balloons**: the meaning (and its emoji) is shown on top and four balloons with target
  words rise one after the other. Touch the right one: +10. A wrong balloon -5 and it is gone;
  if the right one flies away you lose one of three lives. The balloons get faster, and the
  current level is shown at the top.
- **Hangman**: the meaning (and its emoji) is shown, the word is hidden behind blanks. Guess its
  letters on the keypad (accents are not needed). Six wrong guesses hang the word and cost one
  of three lives; a solved word scores 10 plus 2 for every wrong guess you did not need.
- **Word Search**: 4 to 6 words are hidden in a grid of letters (8x8 up to 10x10); their
  meanings are the clues. Drag a finger over the letters of a word. A found word +10, a
  finished grid +20, a hint -3. Later grids also use diagonals and backwards lines.
- **True or False Sprint**: a target word is shown with a meaning; say before the time runs out
  whether they belong together. The first question gives 30 seconds, and every level (four right
  answers) makes the time 20 percent shorter, down to 3 seconds. Right +10 (every fifth in a row
  +10 more). A wrong answer or a timeout costs 5 points and one of three lives. The current
  level is shown at the top.

Other details:

- Words you answered wrong are asked again more often. Each session also mixes in up to a
  chosen number of words that you answered wrong more often than right (`Review wrong answers`).
- Optional emoji pictures for words that carry an emoji tag.
- Progress is kept per language, next to your data, and survives uninstalling the app.
- Any answer that is valid for a word is accepted, even if two lines share the same text.
- Arabic-script languages (fa, ar, ur, ps) are compared in a forgiving way: Arabic and Persian
  letter variants are unified and vowel marks, tatweel and zero-width marks are ignored.
- The app closes completely when you press Exit (`finishAndRemoveTask()`).

## Requirements

- Android 10 or newer (min SDK 29, target SDK 36).
- **All files access** (`MANAGE_EXTERNAL_STORAGE`). The app uses plain `File` access, not the
  Storage Access Framework. See "Permission" below.
- For Listening and the speaker buttons: a text-to-speech engine on the phone with a voice for
  your language. See "Audio".

## The data folder

Everything lives in the **Download** folder of the phone:

```
Download/
  foreignLanguages/
    settings.txt          created by the app on first start
    fa/                   one folder per language, the folder name is the language code
      words_01.txt
      sentences.txt
      .progress.db        created by the app
    it/
      ...
```

**The app creates `foreignLanguages` itself when it does not exist**, and writes a commented
`settings.txt` into it. (Creating the folder works only after "All files access" has been
granted, so grant it first and start the app again if the folder is missing.)

The app does **not** create the language folders. You create a folder such as `fa`, `it`, `de`
inside `foreignLanguages` and put your `.txt` files into it. The language code is also used for
text-to-speech, so use standard codes (`fa`, `it`, `de`, `en`, `no`, ...).

## Data format

Plain UTF-8 `.txt` files, one entry per line:

```
source language text: target language text
limon: limone [u+1f34b]
Nasılsın?: Come stai?
```

- The line is split at the **first** colon. Spaces around the parts are trimmed.
- Exactly one translation per line. Do not put two alternatives in one line.
- An optional emoji tag at the end shows a picture for the word: `[u+1f34b]`. Several code
  points are allowed: `[u+1f468 u+200d u+1f4bb]`. Lines without a tag are fine.
- Files are read in alphabetical order. Exact duplicate lines are skipped.
- Lines that do not match the format are counted and ignored.
- If two different source texts have the same target text (or the other way round), any of
  the valid answers is accepted, and valid answers are never used as wrong options.
- Please use only data you are allowed to use. This repository does not ship a course.

The more distinct entries a folder has, the better the multiple choice questions get. Keep each
folder consistent: always `source: target`, never the reverse.
An English speaker who learns Italian writes `dog: cane`; a Turkish speaker writes `köpek: cane`.

## settings.txt

Created automatically. Format `key = value`, case and spaces do not matter, `#` starts a
comment. A missing or invalid value falls back to its default.

| Key | Default | Meaning |
|---|---|---|
| `Last language` | empty | Written by the app. The language opened at start. |
| `Maximum data size` | `512KB` | Data read per language folder. Forms like `512KB`, `1MB`, `10MB`. Reading stops at the limit and the database is built from what was read. Large values may cause out-of-memory errors on weak phones. |
| `Choices per question` | `4` | Options in multiple choice (2 to 8). |
| `Questions per session` | `20` | Questions in one session (1 to 500). |
| `Review wrong answers` | `5` | Questions per session taken from words you got wrong before (0 to 100, 0 = off). |
| `Show emoji` | `on` | Show emoji pictures for tagged words. |
| `Speak` | `on` | Speaker buttons and the Listening exercise. |
| `Autoplay` | `off` | Speak the correct answer automatically after each answer. |

## Audio

Audio uses only the phone's own text-to-speech engine. There are no audio files and no extra
libraries.

- Speaker buttons appear after you answer, and the Listening exercise becomes available, only
  when the engine has a voice for the language of the open folder.
- If a language is not available (for example Persian with the Google engine), the Listening
  button is greyed out and a line explains why. "Open voice settings" opens the speech settings
  of the phone, where you can pick another engine or install voice data.
- If the engine is missing or disabled, install or enable "Speech Services by Google" (or another
  engine) in the phone settings.

## Permission

Grant the file permission once:

1. Open Settings.
2. Go to Apps (or App management).
3. Open Special app access.
4. Select All files access.
5. Pick this app and switch on "Allow management of all files".

(The same steps are in `management.txt`.)

## Build

The project is built from the command line, without an IDE. It needs the Android SDK
(build-tools 36.0.0 and platform android-36) under `/usr/java/android`, and a JDK. The scripts
use that path; change the variables at the top of `make.sh` if your SDK is elsewhere.

```
./kstore.sh      # creates Languages.keystore (run once; do not run again when it exists)
./make.sh        # builds bin/Languages.apk
./control.sh     # quick compile check, no APK
./clean.sh       # removes generated files, keeps bin/*.apk
./jdoc.sh        # Javadoc into doc/
```

Project layout:

```
AndroidManifest.xml
src/net/murat/languages/   app code (Languages is the main Activity)
src/net/murat/uikit/       small dialog and picker classes
res/                       strings, colors, theme, drawables, logo.png
libs obj bin assets        build folders
```

Code rules: Java 8 compatible, no lambdas, no androidx, no deprecated APIs, comments in English.

The keystore password in the scripts is public on purpose. It is only meant to give your own
builds a stable signature. Do not use it for anything else.

## Credits and AI assistance

The ideas, the requirements and the design of this app come from **Murat İnan**, who also took
part in every design decision and tests the app on his own phone. The source code was written
by **Claude**, an AI assistant made by Anthropic, working from his instructions.

## Contact

Murat İnan: muratsivas76@gmail.com

## License

GNU General Public License v3.0.
