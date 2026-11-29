# Catch Clash

[![Modrinth](https://img.shields.io/modrinth/dt/catchclash?logo=modrinth&label=Modrinth&color=00AF5C)](https://modrinth.com/mod/catchclash)

**Download:** [Modrinth](https://modrinth.com/mod/catchclash) · [GitHub releases](https://github.com/WhosThatDeveloper/CatchClash/releases)

![A live Catch Clash contest and its results, on Pixelmon and on Cobblemon](docs/images/hero.png)

**Works with: Pixelmon · Cobblemon · NeoForge · Fabric**

Server-wide catching contests with a live leaderboard. A contest runs for a set time, or starts by itself on a schedule. Everyone online races to catch the biggest Pokémon, the one with the best IVs, the most Water types, the most species, or the first shiny. The leader is always on screen, the results are broadcast with a hover card for every Pokémon, and the server keeps a permanent record book.

Catch Clash is a **server-side** mod for **Minecraft 1.21.1**. Players install nothing. One jar works on every loader:

| Loader | Works with | Also needs |
|---|---|---|
| **NeoForge** 21.1 | **Pixelmon 9.4.2** or later, or **Cobblemon 1.8** or later | Kotlin for Forge, if you use Cobblemon |
| **Fabric** (loader 0.16 or later) | **Cobblemon 1.8** or later | Fabric API |

It finds whichever mod is installed when the server starts. On NeoForge with both installed, it uses Pixelmon. On Fabric, Forge Config API Port and the Fabric Permissions API are bundled inside the jar, so there is nothing else to install.

> **Unofficial addon.** Catch Clash is a fan-made addon. It is not made by, affiliated with, or endorsed by the Pixelmon team, the Cobblemon team, Nintendo, Game Freak or The Pokémon Company.

## What players see

- **A start announcement** in chat, with a title and a bell. It gives the goal, the filter, the time, and who gets rewards. There is a click-to-open leaderboard button.
- **A boss bar countdown** with the contest, the time left and the current leader.
- **A live sidebar** with the top five, your own place if you're further down, the time left and the number of trainers. It is sent to each player directly, so it never touches the server's scoreboard, and the server's own sidebar comes back afterwards. Anyone can hide it with `/catchclash hide`.
- **Action-bar feedback** on every catch: `✔ Counted! Gyarados · 6.65 m · new best · 2nd of 7`, or the reason it doesn't count, such as `✘ Doesn't count: this contest is for Water types`.
- **Announcements** when someone takes the lead, at halfway (with the top three), and with one minute left.
- **The results**, broadcast at the end. Every Pokémon name has a **hover card** showing its dex number, types, level, size, IVs, nature, gender, ball, and who caught it and when. Players who placed outside the top five are told their own place. The winner gets a title and everyone hears a fanfare.
- **Records.** A new server record for a species, such as the biggest Gyarados ever caught in a contest, is announced the moment it happens.

## What counts

Only **wild Pokémon caught with a thrown ball during the contest** count, in or out of battle.

- Command-given, traded, hatched, fossil, starter and raid Pokémon never count. They don't come from a thrown ball at a wild Pokémon, so Catch Clash never hears about them.
- A Pokémon that counted once never counts again, even after being released and recaught. The server remembers every Pokémon that has ever counted.
- A Pokémon whose original trainer is someone else, a player or an NPC, doesn't count.
- On Cobblemon, a catch that couldn't be stored because the party and PC were full doesn't count.
- By default, catches in creative mode don't count.
- Server owners can leave out species and dimensions, and legendaries.

Everything is checked on the server.

## Contest types

Each contest is a JSON file in `config/catchclash/contests/`. Six come ready to use, and you can edit them, delete them or add your own:

| File | Goal | Filter |
|---|---|---|
| `biggest.json` | Biggest catch | — |
| `big_splash.json` | Biggest catch | Water types |
| `top_ivs.json` | Best IV total | — |
| `water_rush.json` | Most catches | Water types |
| `dex_dash.json` | Most different species | — |
| `shiny_showdown.json` | First shiny (ends when one is caught) | — |

A contest file looks like this:

```json
{
  "name": "Big Splash",
  "description": "The biggest Water type wins. Head for the coast!",
  "metric": "size",
  "filter": { "types": ["water"] },
  "duration": "20m",
  "scheduled": true,
  "color": "blue",
  "min_players": 1,
  "rewards": [
    { "places": "1",   "commands": ["give {player} {ball:dive_ball} 10", "give {player} minecraft:heart_of_the_sea 1"] },
    { "places": "2-3", "commands": ["give {player} {ball:dive_ball} 5"] },
    { "places": "all", "commands": ["give {player} {ball:poke_ball} 5"] }
  ]
}
```

| Key | What it does |
|---|---|
| `name`, `description` | What players see. |
| `metric` | `size` (the Pokémon's height in metres, as it is drawn), `iv_total`, `level`, `catches`, `species` (distinct species) or `shiny`. For the first three, each player's best catch counts. For the others, every catch adds up. Ties go to whoever got there first. |
| `filter` | Optional. `species` (a list), `types` (a list; any one matches), `exclude_species`, `shiny_only`, `min_level`, `max_level`, and `legendary`: `"any"`, `"only"` or `"exclude"`. Legendary covers legendaries, mythicals and Ultra Beasts. |
| `duration` | `20m`, `1h`, `1h30m`, `90s`. `/catchclash start` can override it. |
| `scheduled` | Whether the schedule may pick this contest. |
| `end_on_first` | End the contest as soon as anyone scores. It is on by default for `shiny`. |
| `color` | The boss bar colour: `pink`, `blue`, `red`, `green`, `yellow`, `purple` or `white`. |
| `min_players` | Rewards are only given if at least this many players scored. |
| `rewards` | A list of command lists. `places` is `"1"`, `"2-3"`, `"4+"` or `"all"`. A player gets every block their place matches. |

`/catchclash reload` reloads the contest files and the messages, and lists any mistakes it finds in them.

## Rewards

Rewards are console commands, so they can give anything another mod or plugin can. These placeholders are filled in:

| Placeholder | Becomes |
|---|---|
| `{player}` | The player's name. |
| `{uuid}` | The player's UUID. |
| `{rank}` / `{place}` | Their place: `1`, `2`, `3`... |
| `{score}` | Their score, as shown: `6.65 m`, `12 catches`. |
| `{contest}` / `{contest_name}` | The contest's file name / display name. |
| `{mod}` | `pixelmon` or `cobblemon`. |
| `{ball:<ball>}` | That Poké Ball's item on whichever mod is installed, so one file works on both. `give {player} {ball:ultra_ball} 10` gives Ultra Balls on Pixelmon and on Cobblemon. |

Some examples:

```json
"rewards": [
  { "places": "1",   "commands": ["modtoken give {player} shiny 1", "give {player} minecraft:diamond 5"] },
  { "places": "2-3", "commands": ["modtoken give {player} perfect_iv 1"] },
  { "places": "4+",  "commands": ["give {player} {ball:great_ball} 5"] },
  { "places": "all", "commands": ["tellraw {player} {\"text\":\"Thanks for playing! You came {rank} with {score}.\"}"] }
]
```

- **[TinkerTokens](https://github.com/WhosThatDeveloper/TinkerTokens)**: `modtoken give {player} shiny 1` gives a Shiny Token. `modtoken give {player} perfect_iv 1`, `nature`, `ball` and the rest work the same way.
- **Economy plugins or mods**: `eco give {player} 500`, or whatever your economy's command is.
- **LuckPerms**: `lp user {player} permission settemp catchclash.champion true 7d` gives a week-long perk.
- **Pixelmon**: `pokegive {player} eevee lvl:10`. **Cobblemon**: `givepokemon {player} eevee level=10`. Use one or the other, since `{ball:}` is the only placeholder that adapts to the mod.

A player who is offline when the contest ends gets their rewards the next time they join. They are kept in the world's save across restarts, so nothing is lost.

## Schedules

Contests can start on their own, either every so often or at set times of day. A scheduled contest only starts if enough players are online, and it is announced a few minutes ahead. `/catchclash next` says when the next one is.

## Records

Everything is saved in the world folder, in `<world>/catchclash/records.json`, and survives restarts:

- **Per contest**: the best winning score each contest has ever had.
- **Per species**: the biggest, best-IV and highest-level of each species ever caught in a contest, with who caught it, when and in which contest. `/catchclash records gyarados` lists them, with hover cards.
- **Hall of fame**: wins, podiums and catches for every player.
- **History**: the last contests, with their top three.

Admins can reset them with `/catchclash resetrecords all` or `/catchclash resetrecords <contest>`.

## Commands and permissions

| Command | What it does | Permission | Default |
|---|---|---|---|
| `/catchclash` | The running contest, the leaderboard and your place. | `catchclash.command.view` | everyone |
| `/catchclash top` · `list` · `info <contest>` | The leaderboard, the contests, or one contest's goal, record and rewards. | `catchclash.command.view` | everyone |
| `/catchclash records [species]` · `history` · `next` | The record book, recent contests and the next scheduled one. | `catchclash.command.view` | everyone |
| `/catchclash hide` · `show` | Hide or show the sidebar for yourself. | `catchclash.command.view` | everyone |
| `/catchclash start <contest> [duration]` | Start a contest now. | `catchclash.command.run` | operators |
| `/catchclash end` · `cancel` | End now and give rewards, or stop without results or rewards. | `catchclash.command.run` | operators |
| `/catchclash extend <duration>` | Add time to the running contest, or take it away with `-5m`. | `catchclash.command.run` | operators |
| `/catchclash reload` · `resetrecords` | Reload the contest files and messages, or reset records. | `catchclash.command.admin` | operators |
| — | Taking part. Without it, catches don't count. | `catchclash.play` | everyone |

On NeoForge the nodes go through NeoForge's permission API, and on Fabric through the Fabric Permissions API, so LuckPerms and similar mods can grant or deny them. Without a permission mod, the operator level decides.

## Config

The server config is `catchclash-server.toml`. It reloads while the server is running. Every option is explained in the file. These are the main ones:

| Section | Option | Default | What it does |
|---|---|---|---|
| `schedule` | `mode` | `INTERVAL` | `OFF`, `INTERVAL` (every `interval_minutes`, the first `first_delay_minutes` after start-up) or `TIMES` (at the times of day in `times`, such as `["18:00", "21:30"]`). |
| | `interval_minutes` | `90` | Minutes from the end of one contest to the start of the next. |
| | `contests` | `[]` | Which contests the schedule picks from. Empty means every file with `"scheduled": true`. |
| | `order` | `RANDOM` | `RANDOM` (never the same twice in a row) or `ROTATE`. |
| | `min_players` | `2` | A scheduled contest is skipped with fewer players online. |
| | `warning_minutes` | `5` | How long before a scheduled contest it is announced. |
| `display` | `bossbar`, `sidebar`, `action_bar`, `titles`, `sounds` | `true` | Turn each part off. Turn the sidebar off if another mod already uses it. |
| | `sidebar_size` / `results_size` | `5` | How many places the sidebar and the results show. |
| | `announce_halfway`, `announce_final_minute`, `announce_lead_changes` | `true` | The announcements during a contest. |
| `rules` | `species_blacklist` | `[]` | Species that never count, such as `["ditto", "magikarp"]`. |
| | `dimension_blacklist` | `[]` | Dimensions where catches never count, such as `["minecraft:the_end"]`. |
| | `count_legendaries` | `true` | Whether legendaries, mythicals and Ultra Beasts count. |
| | `count_creative` | `false` | Whether catches in creative mode count. |
| `rewards` | `queue_offline_rewards` | `true` | Keep offline players' rewards for when they join. |
| `records` | `enabled` / `announce` | `true` | Keep species records, and announce new ones. |
| | `history_size` | `20` | How many past contests to keep. |

Every message players see is in `config/catchclash/messages.json`, which you can edit. `messages-default.json` beside it always holds the current defaults, for reference.

## For server owners

1. Drop the jar into the server's `mods` folder, next to Pixelmon or Cobblemon, and start the server. The contest files and the config are written on first start.
2. Try a contest: `/catchclash start biggest 10m`, then go catch something.
3. Edit the rewards in `config/catchclash/contests/*.json` for your economy, then run `/catchclash reload`.
4. Set the schedule in `catchclash-server.toml`. For example, use `TIMES` with `["19:00"]` for a nightly contest, or keep the default of one every 90 minutes once two players are online.

## Building

You need JDK 21.

```sh
./gradlew build
```

The jar for every loader is written to `build/libs/catchclash-<version>.jar`.

Pixelmon and Cobblemon are compile-only dependencies, downloaded from the Modrinth Maven. Neither is included in this repository or in the jar.

### How it fits together

- `common/`: everything that doesn't depend on the loader.
  - `platform/`: `CaughtMon` and `Platform`, the small interfaces the contests are written against.
  - `cobblemon/`: the Cobblemon backend, shared by both loaders.
  - `contest/`: contest files, metrics, filters, and the contest manager (scoring, schedule, results, rewards).
  - `display/`: the boss bar, the packet-only sidebar and the hover cards.
  - `data/`: the records and the saved state, as JSON in the world folder.
  - `config/` and `command/`: the server config and `/catchclash`.
- `neoforge/`: the NeoForge entry point, and the Pixelmon backend (Pixelmon is NeoForge-only).
- `fabric/`: the Fabric entry point.

`./gradlew build` merges the two loaders' jars into one. The Fabric half's classes are moved to the package `io.github.whosthatdeveloper.catchclashfabric`, so the two halves never clash.

The logo is original, and is drawn by `tools/logo.py` (`uv run --with pillow python tools/logo.py <out.png>`).

## More from WhosThatDeveloper

- **[TinkerTokens](https://github.com/WhosThatDeveloper/TinkerTokens)**: single-use tokens that change one thing about a Pokémon (shiny, nature, IVs, ball...). It makes a good contest prize.
- **[PixelPebbles](https://github.com/WhosThatDeveloper/PixelPebbles)**

## Licence

[Mozilla Public License 2.0](LICENSE).
