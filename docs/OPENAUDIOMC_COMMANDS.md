# OpenAudioMc Commands Reference

**Plugin**: OpenAudioMc  
**Server Config**: `/home/container/plugins/OpenAudioMc/config.yml`  
**Documentation**: https://openaudiomc.net/docs  
**Discord Support**: https://discord.openaudiomc.net

---

## Verified Commands (Tested on Server)

### Voice Moderation Commands

| Command | Description | Status |
|---------|-------------|--------|
| `/openaudiomc voice mod` | Enter moderation mode (hear all, be invisible) | ✅ Working |
| `/openaudiomc voice inspect <player>` | Inspect player's voice status, manage/ban | ✅ Working |
| `/openaudiomc voice extend` | Extend moderation session duration | ✅ Working |

### General Commands

| Command | Arguments | Description |
|---------|-----------|-------------|
| `/openaudiomc play` | `[selector]` | Play audio to players |
| `/openaudiomc stop` | `[selector]` | Stop audio for players |
| `/openaudiomc preload` | `[selector]` | Preload audio for players |
| `/openaudiomc clients` | - | List connected voice clients |
| `/openaudiomc link` | - | Get/manage client link |
| `/openaudiomc reload` | - | Reload configuration |
| `/openaudiomc state` | - | Check plugin state |
| `/openaudiomc modules` | - | List loaded modules |
| `/openaudiomc accept` | - | Accept terms of service |
| `/openaudiomc help` | `[command]` | Show help for commands |

### Audio Shows

| Command | Arguments | Description |
|---------|-----------|-------------|
| `/openaudiomc show` | `[cancel\|add\|loop\|start\|create\|gui\|list\|info]` | Manage audio shows |

### Audio Management

| Command | Arguments | Description |
|---------|-----------|-------------|
| `/openaudiomc playlist` | `[add\|view\|create\|list\|delete\|remove]` | Manage playlists |
| `/openaudiomc alias` | `[resolve\|name\|delete]` | Manage audio aliases |
| `/openaudiomc patch` | `[selector]` | Apply patches to players |

### World Integration

| Command | Arguments | Description |
|---------|-----------|-------------|
| `/openaudiomc speaker` | `[set\|source\|menu\|lag\|remove]` | Manage in-world speakers |
| `/openaudiomc region` | `[tempedit\|create\|list\|delete\|forceupdate]` | Manage audio regions |

---

## Channel Commands

The `/channel` command manages voice chat channels.

| Command | Description |
|---------|-------------|
| `/channel create <name>` | Create a new voice channel |
| `/channel join <name>` | Join a voice channel |
| `/channel leave` | Leave your current channel |
| `/channel invite <player>` | Invite a player to your channel |
| `/channel list` | List available channels |

### Static Channels (Pre-configured in config.yml)

Your server has these static channels:

| Channel | Permission | Hidden |
|---------|------------|--------|
| `survival` | `channels.survival` | No |
| `off-topic` | `channels.offtopic` | No |
| `staff-chat` | `channels.staffchat` | No |
| `admin-chat` | `channels.adminchat` | Yes |

---

## Player Commands

| Command | Description |
|---------|-------------|
| `/audio` | Connect to voice chat (opens web client) |
| `/volume <0-100>` | Adjust voice volume |

---

## Moderation Mode Details

When you run `/openaudiomc voice mod`:

1. **You become invisible** in voice chat
2. **You can hear everyone** in proximity range
3. **Auto-disables** after 120 seconds (configurable)
4. **Last 15 seconds** you get a reminder to extend

### Extending Moderation

Use `/openaudiomc voice extend` before timeout to continue monitoring.

---

## Inspect Command Details

`/openaudiomc voice inspect <player>` shows:

- Player's connection status
- Recent peers (who they talked to)
- Option to **ban from voice chat**
- Voice activity stats

---

## Permissions

### Teacher/Admin Permissions

```
openaudiomc.commands.*           # All OpenAudioMc commands
openaudiomc.commands.voice       # Voice moderation commands
openaudiomc.commands.channel     # Channel management
```

### Student Permissions

```
openaudiomc.commands.audio       # Can connect to voice (/audio)
```

### Channel Permissions

```
channels.lesson     # Access to lesson channel
channels.survival   # Access to survival channel
channels.offtopic   # Access to off-topic channel
channels.staffchat  # Access to staff-chat channel
channels.adminchat  # Access to admin-chat channel
```

---

## Config-Based Voice Filters

Voice filters are configured in `config.yml`, not via commands:

```yaml
vc-filter:
  require-same-gamemode: false   # Only same gamemode can hear each other
  require-common-team: false     # Only same team can hear each other
  require-no-channel: false      # Channel members excluded from proximity
```

---

## Integration Examples

### Execute from Plugin

```java
// Enter moderation mode
Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "openaudiomc voice mod");

// Check connected clients
Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "openaudiomc clients");

// Inspect a student
Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "openaudiomc voice inspect " + playerName);
```

### Grant Channel Permission (LuckPerms)

```java
// Allow student to join lesson channel
Bukkit.dispatchCommand(Bukkit.getConsoleSender(), 
    "lp user " + student.getName() + " permission set channels.lesson true");

// Revoke permission
Bukkit.dispatchCommand(Bukkit.getConsoleSender(), 
    "lp user " + student.getName() + " permission unset channels.lesson");
```

---

## Key Config Settings

Location: `/home/container/plugins/OpenAudioMc/config.yml`

| Setting | Value | Description |
|---------|-------|-------------|
| `voicechat-moderation-support` | `true` | Enables moderation commands |
| `voicechat-moderation-duration` | `120` | Seconds before mod mode auto-disables |
| `voicechat-radius` | `45` | Proximity range in blocks |
| `enable-channel-command` | `true` | Enables /channel command |
| `send-on-join` | `true` | Auto-prompt players to connect |

---

## Troubleshooting

### "Moderation is disabled in the config"
Set `voicechat-moderation-support: true` in config.yml and `/oa reload`

### Player can't hear others
1. Check they're connected (web client open)
2. Check proximity distance (45 blocks default)
3. Check voice filters in config

### Channel permission denied
Grant permission via LuckPerms:
```
/lp user <player> permission set channels.<channelname> true
```
