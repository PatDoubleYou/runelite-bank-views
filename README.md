# Bank Views

A RuneLite plugin for viewing your bank, and every wearable item in the game, in more ways.
Plan an outfit by slot and colour, even while you're out skilling.

## Wardrobe

Open the **Bank Views** side panel (the shirt icon).

- **Only items I have** (your bank, what you're wearing and your inventory) or **every wearable item in the game**.
  Your bank is remembered per account, so this works without the bank open once you've opened it once.
- **Slots**: squares laid out like the equipment screen, each showing how many items match.
- **Colours**: each item's top three colours are worked out from its icon. Filter by "main colour is"
  or "has any of", with a count on every swatch.
- **Search** by name, **sort** by name, rainbow (hue), GE price or high alch, and **group** by slot or colour.
  Degradable and charged versions of an item are shown once.
- **Items**: a grid in the panel you can browse anywhere, with an icon size slider and a choice of background.
  Click an item for its card: price, high alch, how many you have, its colours and a link to its wiki page.
- **Show wardrobe in the bank**: lays the same items out in the bank, in labelled sections. Items you don't
  have are faded; click one to see its card.

Click a section heading to fold it away. Your settings are kept between sessions.

Colours are worked out on your computer from the game's own item icons, a few at a time, and saved in the
plugin's folder. The plugin downloads nothing; the wiki only opens in your browser when you click the button.

## Searching by slot

Type these in the normal bank search box:

| Search | Shows |
|---|---|
| `slot:head` | helmets and hats |
| `slot:tops` | body slot items |
| `slot:body,legs` | body and leg slot items |
| `slot:head slot:cape` | head and cape slot items |
| `slot:legs dragon` | leg slot items with "dragon" in the name |
| `slot:2h` | two-handed weapons |

Slot names: `head` (helm, hat), `cape` (back), `neck` (amulet), `weapon`, `body` (top, torso, chest),
`shield` (offhand), `legs` (bottoms, pants, skirt), `hands` (gloves), `feet` (boots), `ring`, `ammo`, and `2h`.
Plural names such as `helmets` work too.

## Settings

- **Wardrobe item limit** (default 800): the most items laid out in the bank at once.

## Development

```bash
./gradlew test   # unit tests
./gradlew run    # launch a development RuneLite client with the plugin loaded
```

To log in to the development client with a Jagex account, follow
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
