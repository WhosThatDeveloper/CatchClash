**Title:** Catch Clash: server-wide catching contests for Cobblemon (biggest catch, best IVs, first shiny...) with a live leaderboard and server records

**Body:**

I made a server-side addon that runs **catching contests** on Cobblemon servers. Players don't install anything. It runs on Fabric or NeoForge, with Cobblemon 1.8 and Minecraft 1.21.1.

**What it does**

- A contest starts by command (`/catchclash start big_splash 20m`) or on a schedule.
- Everyone online races to catch the biggest Pokémon, the best IVs, the most of a type, the most species, the highest level, or the first shiny.
- **Live leaderboard:** a boss bar countdown with the leader, a sidebar top five with your own place, and action-bar feedback on each catch.
- **Results** are broadcast with hover cards for each Pokémon, showing size (Alpha and size category included), IVs, nature, ball and catcher. There are lead-change and halfway announcements.
- **Rewards** are commands per place (`give {player} {ball:ultra_ball} 10`, economy commands, anything). Offline winners get theirs on their next join.
- **Permanent records**: the biggest of every species ever caught in a contest, the best result of every contest, a hall of fame, and recent history.

Cobblemon's size variation makes "Biggest Catch" a real hunt. An Alpha can win the whole thing.

Only wild catches made with a thrown ball during the contest count. `/givepokemon`, trades, fossils, starters, Pokémon with another original trainer, and released-then-recaught ones are all ignored.

Contest types are plain JSON files, with filters by species, type, level and legendaries. Everything else (display, schedule, blacklists, messages, permissions) is configurable.

Modrinth: https://modrinth.com/mod/catchclash

GitHub: https://github.com/WhosThatDeveloper/CatchClash (MPL-2.0)

It's an unofficial fan addon, not affiliated with or endorsed by the Cobblemon team, Nintendo, Game Freak or The Pokémon Company. I'd love to hear contest ideas!
