# Modrinth / CurseForge listing

**Name:** Catch Clash

**Summary (short description):** Server-wide catching contests for Pixelmon and Cobblemon, with a live leaderboard, hover-card results, rewards and permanent server records. Server-side only.

**Categories / tags:** Game Mechanics, Social, Utility, Server Utility, Minigame
**Environment:** Server: required. Client: unsupported (not needed).
**Loaders:** NeoForge, Fabric
**Game versions:** 1.21.1
**Dependencies:**
- NeoForge: Pixelmon 9.4.2+ *or* Cobblemon 1.8+ (with Kotlin for Forge). Both are optional, but one is needed.
- Fabric: Cobblemon 1.8+ and Fabric API, both required.
**Licence:** MPL-2.0
**Modrinth:** https://modrinth.com/mod/catchclash
**Source:** https://github.com/WhosThatDeveloper/CatchClash
**Issues:** https://github.com/WhosThatDeveloper/CatchClash/issues

---

## Description

![Catch Clash](https://raw.githubusercontent.com/WhosThatDeveloper/CatchClash/main/docs/images/hero.png)

**Catch Clash** runs timed catching contests that everyone on the server joins just by playing. Race to catch the biggest Pokémon, the best IVs, the most Water types, the most species, or the first shiny, with the leader always on screen.

### Features

- **Six contest types**, each a JSON file you can edit, copy or delete: biggest catch, best IV total, highest level, most catches, most distinct species, first shiny. Filter by species, types, level range or legendaries.
- **Start by command** (`/catchclash start <contest> [duration]`) **or on a schedule**: every N minutes, or at set times of day, with a minimum number of players online and an advance warning.
- **Live display:** a boss bar countdown with the leader, a sidebar top five with your own place, and action-bar feedback on every catch, including why a catch didn't count.
- **Announcements** at the start, at halfway, on lead changes and in the final minute.
- **Results** broadcast with **hover cards** for every Pokémon: dex number, types, level, size, IVs, nature, gender, ball, and who caught it.
- **Rewards:** any console commands per place, with `{player}`, `{rank}`, `{score}` and a cross-mod `{ball:<ball>}` placeholder. Offline players get theirs when they join.
- **Permanent records**, saved with the world: the best of every species and contest, a hall of fame, and history. New records are announced live.
- **Fair:** only wild Pokémon caught with a thrown ball during the contest count. Given, traded, hatched, fossil, starter and raid Pokémon never count, and neither does a Pokémon that has counted before, even after a release and recatch.
- **Configurable:** display parts, schedule, species and dimension blacklists, legendaries, creative mode, and every message.
- **Permissions** for every command and for taking part, through the NeoForge and Fabric permission APIs (LuckPerms works).
- **Server-side only:** players install nothing.

### Works with

| Loader | Pokémon mod |
|---|---|
| NeoForge 21.1 | Pixelmon 9.4.2+ or Cobblemon 1.8+ |
| Fabric | Cobblemon 1.8+ |

One jar for all of them.

### Reward ideas

```json
{ "places": "1",   "commands": ["modtoken give {player} shiny 1"] },
{ "places": "2-3", "commands": ["give {player} {ball:ultra_ball} 10"] },
{ "places": "all", "commands": ["eco give {player} 100"] }
```

`modtoken` is from [TinkerTokens](https://github.com/WhosThatDeveloper/TinkerTokens), single-use Pokémon tokens by the same author.

*Catch Clash is an unofficial fan-made addon. It is not made by, affiliated with, or endorsed by the Pixelmon team, the Cobblemon team, Nintendo, Game Freak or The Pokémon Company.*
