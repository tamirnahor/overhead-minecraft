# Verification World Design

## Purpose
A dedicated isolated world where unverified players are teleported.
They cannot see or interact with other players for safety (anti-predator).

## Design Requirements
- **Isolated**: Separate Minecraft world
- **No player visibility**: Players cannot see each other
- **No chat visibility**: Players cannot see each other's messages
- **No escape**: Cannot leave until verified
- **Clear instructions**: Player understands what to do

## Recommended Design: "Welcome Lobby"

### Layout
```
┌─────────────────────────────────────────────┐
│                                             │
│   ┌───────────────────────────────────┐     │
│   │                                   │     │
│   │     WELCOME SIGN (Hebrew)         │     │
│   │     "ברוכים הבאים!"               │     │
│   │                                   │     │
│   └───────────────────────────────────┘     │
│                                             │
│              ┌─────────┐                    │
│              │         │                    │
│              │ PLAYER  │                    │
│              │  SPAWN  │                    │
│              │         │                    │
│              └─────────┘                    │
│                                             │
│   ┌───────────────────────────────────┐     │
│   │                                   │     │
│   │     INSTRUCTION BOARD             │     │
│   │     "הכנס את האימייל בצ'אט"        │     │
│   │                                   │     │
│   └───────────────────────────────────┘     │
│                                             │
│                  NPC?                       │
│                                             │
└─────────────────────────────────────────────┘
```

### Dimensions
- Room size: ~15x15x8 blocks
- Single room, enclosed
- No windows to outside (void or sky backdrop)

### Theme Options

**Option A: Modern Classroom**
- Clean white/light gray walls
- Wooden floor
- Digital signage (signs with glowing text)
- Modern lighting (sea lanterns, end rods)

**Option B: Cozy Library**
- Bookshelves around walls
- Warm lighting (lanterns)
- Carpet flooring
- Reading desk with instructions

**Option C: Future Tech**
- Concrete and glass
- Glowing accents (neon-like)
- Futuristic feel matching "Future Academy"
- Clean, minimalist

**Option D: Simple & Clean**
- White concrete walls
- Single color accent
- Very minimal
- Focus on instructions only

### Recommended: Option C (Future Tech)
Matches "Future Academy" branding. Professional, modern, clean.

## Materials Palette (Future Tech theme)
- Floor: Light gray concrete
- Walls: White concrete + cyan terracotta accents
- Ceiling: White concrete with recessed lighting
- Accent: Sea lanterns, end rods, cyan stained glass
- Signs: Dark oak signs with white text

## Build Steps

1. **Create the world**
   - `/mv create verification_world normal -g VoidGenerator`
   - Or use existing void world generator

2. **Build the room**
   - 15x15x8 enclosed room
   - Single spawn point in center
   - Signs with Hebrew instructions

3. **Save as schematic** (optional)
   - Select area with WorldEdit: `//pos1`, `//pos2`
   - Save: `//schematic save verification-lobby`

4. **Configure in plugin**
   - Set spawn location in config.yml
   - Configure world name

## Player Experience

1. Player joins server (unverified)
2. Teleported to Verification World spawn
3. Sees welcome message on screen (title/subtitle)
4. Sees instruction signs: "הכנס את האימייל של ההורה בצ'אט"
5. Types email in chat
6. Sees confirmation: "נשלח מייל אימות..."
7. Can log off or wait
8. After parent verifies → next login → main world

## Technical Implementation

```yaml
# config.yml
verification:
  world: "verification_world"
  spawn:
    x: 0.5
    y: 65
    z: 0.5
    yaw: 180
    pitch: 0
```

```java
// On unverified player join
if (!player.isVerified()) {
    World verificationWorld = Bukkit.getWorld("verification_world");
    Location spawn = new Location(verificationWorld, 0.5, 65, 0.5, 180, 0);
    player.teleport(spawn);
    // Hide all other players
    for (Player other : verificationWorld.getPlayers()) {
        player.hidePlayer(plugin, other);
        other.hidePlayer(plugin, player);
    }
}
```

## Next Steps
1. You build the room in-game (or I can provide more detailed block-by-block instructions)
2. Save with `//schematic save verification-lobby`
3. I'll implement the teleportation and isolation logic

