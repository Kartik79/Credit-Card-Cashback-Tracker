# Cashback Tracker

A personal Android app that reads credit card transaction SMS from the phone, works out how much cashback each card has earned in the current billing cycle, and shows it per card and in total.

It is built for one user and two cards (an HSBC card and an ICICI card, India, INR). Everything runs on the phone. The app has no `INTERNET` permission, no account and no server.

> The cashback figure is an **estimate**. The bank statement is the source of truth.

## Features

- **SMS ingestion.** Backfills the inbox on first launch and picks up new messages as they arrive. Only senders on an editable allowlist are read.
- **Parsing.** One parser per bank with regex templates. OTP messages are skipped, so a purchase is not counted twice. Messages that look like spends but match no template go to an **Unparsed** screen instead of being dropped.
- **Categories.** Merchant names are normalized and mapped to categories. You can correct a category once and the app remembers it for that merchant.
- **Cashback rules per card**, editable in a form:
  - rate by category or merchant name, with priorities
  - caps per cycle, shared across rules
  - excluded categories, minimum transaction amount, minimum cycle spend
  - statement-cycle or calendar-month caps
  - rounding: exact, floor to rupee, ceil to rupee, or round per cycle
- **Billing cycles** from a statement day, including short months, with a manual "move to another cycle" override per transaction.
- **Refunds** reverse the cashback of the matching purchase.
- **Explainable numbers.** Every transaction shows the rule that applied and what it earned.
- **Export** transactions to CSV or JSON from Settings.
- **Mac dashboard** (optional): a local web page that shows the data pulled from the phone over ADB.

## How it works

```
SMS inbox / new SMS
  -> sender allowlist
  -> parser (per bank)  -> Success | Ignored (OTP, notices) | Failed (Unparsed screen)
  -> card lookup by bank + last 4 digits
  -> merchant normalization -> category (your overrides first)
  -> transaction saved (deduplicated by hash)
  -> rule engine computes cashback for a card and cycle, on demand
```

Cashback is never stored. It is recomputed from transactions and rules, so changing a rule or a category updates every cycle immediately. All money is integer paise.

## Project layout

| Module | What it holds |
|---|---|
| `domain/` | Pure Kotlin, no Android code. Parsers, merchant normalizer, category classifier, billing cycle, rule engine, rule JSON schema. Unit tested on the JVM. |
| `app/` | Android app. Jetpack Compose UI, Room database, WorkManager, SMS reader and receiver. |
| `cli/` | Small command-line wrapper around the rule engine. Used by the Mac dashboard so it shows the same numbers as the app. |
| `tools/` | Scripts for talking to the phone over ADB and the local dashboard. See [tools/README.md](tools/README.md). |

Stack: Kotlin 2.0, Jetpack Compose with Material 3, Room, WorkManager, kotlinx.serialization, Gradle Kotlin DSL with a version catalog. Dependency injection is manual.

## Requirements

- JDK 21 (newer JDKs such as 27 fail with this Kotlin version)
- Android SDK with platform 35 and build-tools 35
- An Android 8.0+ phone (min SDK 26)

Point Gradle at the SDK with an `ANDROID_HOME` environment variable or a `local.properties` file containing `sdk.dir=/path/to/Android/sdk`. Android Studio creates that file for you. It is git-ignored.

## Build and test

```
./gradlew :domain:test          # parser, classifier, cycle and rule engine tests
./gradlew :app:assembleDebug    # debug APK in app/build/outputs/apk/debug/
```

## Install on a phone

The app reads SMS, so it is meant to be sideloaded, not published.

1. Copy `app-debug.apk` to the phone and open it, or install over ADB with `./gradlew :app:installDebug`.
2. On first launch, allow SMS access. On some phones you also need Settings > Apps > Cashback Tracker > three dots > **Allow restricted settings**.
3. Add your cards in the **Cards** tab: bank, last 4 digits, statement day. Rules start from a template for the bank and can be edited.
4. Updates installed with the same debug key keep your data.

## Setting up cashback rules

Each card stores its rules as JSON, edited through the form in the Cards tab (the JSON can also be imported and exported there). The two built-in templates in `DefaultRules` are starting points that match the terms the author was using. Check them against your own card's terms.

- Rules are checked in priority order. The first match wins.
- A rule matches a **merchant name** (substring of the normalized name) **or** a **category**.
- Rules that share a cap group share one cap.
- Bank exclusions are by merchant category code (MCC), which SMS does not contain. The app approximates them with the categories it assigns, so an unrecognized merchant can earn cashback that the bank would exclude. Correct such merchants once and the app remembers.

## Supporting a new SMS format

SMS formats are bank-specific, and only templates seen in real messages are implemented.

1. Open the **Unparsed** tab and copy the message (or run `tools/pull.sh` and read `tools/out/unparsed.txt`).
2. Add a regex in `domain/.../parser/<Bank>Parser.kt` with a test in `ParserTest.kt`. Mask card digits and reference numbers in the test sample.
3. Run `./gradlew :domain:test`, install, then use Settings > **Re-scan whole inbox**. Re-scanning is safe: transactions are deduplicated and your category edits are kept.

## Mac dashboard and phone tools

With the phone connected over ADB (wireless or USB):

```
tools/pull.sh                    # copy the app database off the phone (debug build only)
python3 tools/dashboard.py       # dashboard at http://127.0.0.1:8765
tools/deploy.sh                  # run tests, build, install over the old app
```

Pulled files land in `tools/out/` and contain your SMS text. That folder is git-ignored. Setup and pairing steps are in [tools/README.md](tools/README.md).

## Privacy

- No `INTERNET` permission, so the app cannot send data anywhere. `allowBackup` is off and the database is excluded from device transfer.
- SMS bodies are stored in the app's private database so messages can be re-parsed later. The database is **not encrypted**; Android's app sandbox protects it.
- The dashboard server binds to `127.0.0.1` only.
- Do not commit anything from `tools/out/` or real SMS text. Sample messages in tests have card digits and reference ids masked.

## Limitations

- Android only. iOS does not allow apps to read SMS.
- Tested with only the SMS formats listed in the parser tests. Refund, reversal, EMI, international and payment-received messages from HSBC have no templates yet.
- After a cap is reached, extra spend in that rule earns nothing. Whether a bank pays a lower rate on the overflow is not modeled.
- Reward points, bill reminders and budgeting are out of scope.

## Disclaimer

This is an independent personal project. It is not affiliated with HSBC, ICICI Bank or Amazon, and it is not financial advice.
