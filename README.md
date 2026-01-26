# Overhead Cursor Plugin - Courage Journey

A Minecraft Paper plugin for the "מסע האומץ" (Courage Journey) educational program. Features overhead text displays, Courage Coins (CC), ranks, quests, and a right-side HUD scoreboard.

## Version 3.0.0

### Features

#### 1. Right-Side HUD (Scoreboard)
A persistent sidebar HUD for each player showing their stats in Hebrew:
- **Title:** "מסע האומץ" (Courage Journey)
- **Line 1:** "שם: <overhead_name>" (Name)
- **Line 2:** "דרגה: <rank>" (Rank)
- **Line 3:** "CC: <coins>" (Courage Coins)

The HUD:
- Updates automatically every 20 ticks (1 second) or when values change
- Persists across world changes (`/mv`, `/mvtp`)
- Re-applies on respawn and join
- Works in all worlds
- Flicker-free implementation

#### 2. Book of Courage (ספר האומץ)
A locked custom item in hotbar slot 9 (index 8) for every player:
- **Locked:** Cannot be moved, dropped, stored, swapped, or lost
- **Right-click** opens a GUI menu with:
  - **"משימות אומץ"** (Courage Quests) - Opens quest list
  - **"טלפורט"** (Teleport) - Opens teleport menu with:
    - SMP Map → `/mvtp students`
    - Spawn → `/mvtp t_hub`
    - Back button

#### 3. Quest System
A full quest tracking system with:
- Quest definitions in `quests/` folder (one YAML file per quest)
- Quest instances in `quest_instances.yml`
- Player completion tracking in `overhead.yml`
- Visual completion status in GUI (green ✓ = completed, red ✗ = not completed)

**Starter Quests:**
1. **נשימת הגיבור** (Hero's Breath) - 20 CC reward
2. **דיבור פנימי** (Self Talk) - 5 CC reward
3. **הצבת גבולות** (Setting Boundaries) - 50 CC reward

#### 4. Overhead Text Display
- All players can see overhead text above other players (within 10 blocks)
- Self-view support in F5 frontal mode
- New players automatically get "NEW" as their overhead text

#### 5. Tab List
- Players sorted by Courage Coins (highest first)
- Shows: `(<rank>) <rankName> | <name> | <CC>¢¢`

### Commands

#### /overhead (OP Only)
| Command | Description |
|---------|-------------|
| `/overhead set <player> "<text>"` | Set overhead text for a player |
| `/overhead remove <player>` | Remove all data for a player |
| `/overhead cc add <player\|selector> <amount>` | Add/remove Courage Coins |
| `/overhead rank add <player\|selector> <amount>` | Add/remove rank levels |
| `/overhead wand` | Get the management wand |
| `/overhead reload` | Reload all configuration files |

**Examples:**
```
/overhead cc add Steve 100           # Add 100 CC to Steve
/overhead cc add @a 10               # Add 10 CC to all players
/overhead rank add Steve 1           # Increase Steve's rank by 1
```

#### /courage (Teachers)
| Command | Description |
|---------|-------------|
| `/courage complete <player> <quest_id> [answer...]` | Complete a quest for a player |

**Examples:**
```
/courage complete Steve heros_breath
/courage complete Steve self_talk "I am brave"
```

**Permission:** `courage.teacher` or OP

### Data Storage

All data is stored in `plugins/OverheadCursor/`:

#### config.yml
```yaml
hud:
  enabled: true
  update_interval_ticks: 20
  title: "מסע האומץ"

book:
  enabled: true
  slot: 8  # Hotbar slot 9 (0-indexed)

teleport:
  smp_command: "mvtp students"
  spawn_command: "mvtp t_hub"
```

#### overhead.yml
```yaml
players:
  <uuid>:
    overhead_name: "<string>"
    rank: <int>
    cc: <int>
    quests:
      - "<quest_instance_id>"
      - "<quest_instance_id>"
```

#### quest_instances.yml
```yaml
instances:
  <quest_instance_id>:
    quest_id: "<quest_id>"
    player: "<uuid>"
    answer: "<string optional>"
    completed_at: <epoch_millis>
```

#### quests/ folder
One YAML file per quest:
```yaml
id: "heros_breath"
name: "נשימת הגיבור"
description: "נשימת הגיבור - בצעו את מסלול האתגרים עכשיו!"
graduation: "קבלה ממורה"
coins: 20
item: chicken_egg
```

#### ranks.yml
```yaml
ranks:
  0:
    name: "New"
    color: "&f"  # White
  1:
    name: "Beginner"
    color: "&e"  # Yellow
  # ... up to 7 (Master)
```

### Default Ranks

| Level | Name | Color |
|-------|------|-------|
| 0 | New | White |
| 1 | Beginner | Yellow |
| 2 | Friendship | Yellow |
| 3 | Respect | Yellow |
| 4 | Courage | Yellow |
| 5 | Assertive | Yellow |
| 6 | Leader | Green |
| 7 | Master | Black |

### Adding New Quests

1. Create a new YAML file in `plugins/OverheadCursor/quests/`
2. Use this format:
```yaml
id: "unique_quest_id"
name: "Quest Display Name"
description: "Description shown on hover"
graduation: "קבלה ממורה"
coins: 10
item: chicken_egg  # or any Material name
```
3. Run `/overhead reload` to load the new quest

### Management Wand

Use `/overhead wand` to receive a diamond management wand:
- Right-click any player to open their management GUI
- Change their overhead name
- Manage their Courage Coins

### Installation

1. Build with `./build.sh` (or see Build Requirements below)
2. Copy `build/libs/OverheadCursor-3.0.0.jar` to `plugins/`
3. Restart the server
4. (Optional) Edit configuration files

### Build Requirements

- **Java 21** (via Homebrew: `brew install openjdk@21`)
- Gradle wrapper included

**Build command:**
```bash
./build.sh
```

Or manually:
```bash
export JAVA_HOME="$(brew --prefix openjdk@21)"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew build --no-daemon
```

### Server Requirements

- Paper MC 1.21.1+
- Java 21+
- Optional: Multiverse-Core for teleport commands
