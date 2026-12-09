# Handoff: Bank Views RuneLite plugin

Paste this into a Claude Code session running **on your own computer** (desktop app → Code → Local, opened on your `runelite-bank-views` folder).

---

## Context

This is **Bank Views**, a RuneLite plugin for viewing the OSRS bank in more ways (by slot, later by colour and other views).

- Repo: https://github.com/PatDoubleYou/runelite-bank-views
- Work branch: `claude/slot-filters` (version 1, pushed, not merged)
- Rules: follow the repo's `AGENTS.md` (RuneLite's plugin rules and Jagex's restrictions). **Never click, type or otherwise interact with the game.** Only I play and confirm behaviour.

## What's built (v1)

The plugin hooks the bank's `bankSearchFilter` script callback (the same hook RuneLite's Bank Tags plugin uses) and adds a `slot:` search:

| Search | Shows |
|---|---|
| `slot:head` | head slot items (aliases: helm, helmets, hat…) |
| `slot:tops` | body slot items (body, top, torso, chest…) |
| `slot:body,legs` or `slot:body slot:legs` | both slots |
| `slot:legs dragon` | leg items with "dragon" in the name |
| `slot:2h` | two-handed weapons |

Searches without a recognised `slot:` word are left to the game and other plugins.

Files:
- `src/main/java/com/bankviews/BankViewsPlugin.java`: callback hook; canonicalises placeholders and noted items, then looks up slot data with `ItemManager.getItemStats`
- `src/main/java/com/bankviews/SlotQuery.java`: search parser and aliases (no client dependencies)
- `src/test/java/com/bankviews/SlotQueryTest.java`: 8 unit tests, all passing
- `src/test/java/com/bankviews/BankViewsPluginTest.java`: launcher used by `./gradlew run`

Built and tested against RuneLite client 1.13.9. **Not yet tested in game.**

## Steps

1. If this folder isn't a clone of the repo yet, clone it. Then:
   ```bash
   git fetch origin claude/slot-filters
   ```
   ```bash
   git checkout claude/slot-filters
   ```
2. Check for a Java 11+ JDK with `java -version`. If it's missing, tell me how to install one (e.g. Adoptium Temurin) and wait.
3. Run the unit tests:
   ```bash
   ./gradlew test
   ```
4. Launch the development client in the background (it keeps running while the client is open):
   ```bash
   ./gradlew run
   ```
5. Tell me to log in by following https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts (the dev client needs this for Jagex accounts).
6. Ask me to test these in my bank and report back:
   - `slot:head` shows only head items, including placeholders
   - `slot:body,legs`, and `slot:legs <a word from an item name>`
   - `slot:2h`
   - a normal search like `lobster`, and a Bank Tags `tag:` search, still work as before
7. Fix anything I report, re-run the tests, then commit and push to `claude/slot-filters`. Don't call it done until I confirm it works in game.

## Next ideas

1. **Colour search** (`color:red`): work out each item's dominant colour from its icon (`ItemManager.getImage`), cache it, then filter or sort by hue. Multicoloured items will be imperfect.
2. **Side panel** with one-click slot buttons. Check how Inventory Setups filters the bank, and avoid typing into the search box: the rules forbid autotyping.
3. **More views**: sort by hue (a rainbow fashionscape tab), group by set, untradeables, value.
4. **Plugin Hub submission**: PR to https://github.com/runelite/plugin-hub once it's tested in game.
