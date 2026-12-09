# Bank Views

A RuneLite plugin for viewing your bank in more ways. To start with, it filters the bank by equipment slot.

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

## Ideas for later

- Filter by colour, worked out from each item's icon
- A side panel with one-click slot buttons
- Sorting views, such as a rainbow fashionscape tab

## Development

```bash
./gradlew test   # unit tests
./gradlew run    # launch a development RuneLite client with the plugin loaded
```

To log in to the development client with a Jagex account, follow
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
