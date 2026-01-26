# Master Task List - Player Data & Webhook Integration

## Overview
Two-way webhook system with player data management and manual verification.

**Who does what:**
- 🤖 **AI (Cursor)**: Code implementation
- 👤 **You (Tamir)**: GHL/Make setup, content decisions

---

## SIMPLIFIED MVP APPROACH

### What's IN ✅
- New player fields (email, birthdate, client_status, verified)
- Writable book for phone + email input (existing logic!)
- Verification World (isolated, no chat/voice/interaction)
- Manual verification by OP/teacher
- Webhook OUT (enhance existing)
- Webhook IN (HTTP listener for external calls)

### What's DEFERRED 🔜
- Email OTP verification (manual for now)
- Pre-registration system
- Username mismatch handling
- Template system (hardcode for now)
- Open event mode
- Complex permissions (just verified/not verified)

---

## Phase 1: Player Data Model
**Goal**: Add new fields to existing system

### 1.1 Add New Fields 🤖
Add to existing HashMaps in OverheadCursorPlugin:
```java
private final Map<UUID, String> storedEmails = new HashMap<>();
private final Map<UUID, String> storedBirthdates = new HashMap<>();
private final Map<UUID, String> storedClientStatus = new HashMap<>();  // lead|client|past-client
private final Map<UUID, Boolean> storedVerified = new HashMap<>();     // default: false
```

Tasks:
- [x] Add HashMaps for new fields
- [x] Update `loadData()` to load new fields from overhead.yml
- [x] Update `saveData()` to save new fields
- [x] **Add backup before save** (copy to overhead.yml.backup)
- [x] Default values: client_status="lead", verified=false

### 1.2 Getters/Setters 🤖
- [x] `getEmail(UUID)`, `setEmail(UUID, String)`
- [x] `getBirthdate(UUID)`, `setBirthdate(UUID, String)`
- [x] `getClientStatus(UUID)`, `setClientStatus(UUID, String)`
- [x] `isVerified(UUID)`, `setVerified(UUID, boolean)`

### 1.3 Player Commands 🤖
- [x] `/overhead player info <player>` - Display all data
- [x] `/overhead player set <player> <field> <value>` - Update field
- [x] `/overhead player verify <player>` - Shortcut to set verified=true
- [x] Tab completion for fields and values

---

## Phase 2: Unverified Player Isolation
**Goal**: New players isolated until manually verified

### 2.1 Verification World 👤
- [ ] Create world or designated area for unverified players
- [ ] Simple lobby with instructions

### 2.2 Join Handler 🤖
On player join:
- [x] Check `isVerified(uuid)`
- [x] If verified=true → normal join to main world
- [x] If verified=false → teleport to Verification World

### 2.3 Restrictions for Unverified 🤖
- [x] Block chat (cancel AsyncChatEvent)
- [ ] Block voice chat (OpenAudioMc integration if needed)
- [x] Hide players from each other in Verification World
- [x] Block interactions (cancel PlayerInteractEvent, etc.)
- [x] Only allow: look around, use writable book

### 2.4 Writable Book for Data Input 🤖
Use existing writable book logic to collect:
- [x] Phone number
- [x] Email address
- [ ] (Optional) Birthdate

When book signed:
- [x] Parse and store phone → `setPhone(uuid, phone)`
- [x] Parse and store email → `setEmail(uuid, email)`
- [x] Notify player: "המידע נשמר. המתן לאישור מהצוות"

### 2.5 Manual Verification Flow
Teacher/OP verifies student:
```
/overhead player verify <player>
```
- [x] Sets verified=true
- [x] Teleports player to main world (if online)
- [x] Shows success message to player

---

## Phase 3: Webhook OUT (Sending)
**Goal**: Send player data to GHL/Make

### 3.1 Enhance Existing Webhook 🤖
Current `/overhead send` already works. Enhance payload:
```json
{
  "uuid": "...",
  "username": "...",
  "overhead_name": "...",
  "phone": "...",
  "email": "...",           // NEW
  "birthdate": "...",       // NEW  
  "client_status": "...",   // NEW
  "verified": true,         // NEW
  "cc": 150,
  "rank": 2,
  "function_name": "...",
  "note": "..."
}
```

Tasks:
- [ ] Add new fields to webhook payload
- [ ] Test with existing GHL webhook

---

## Phase 4: Webhook IN (Receiving)
**Goal**: Accept webhooks from GHL/Make to update data

### 4.1 HTTP Server 🤖
- [ ] Create simple HTTP server (port from config, default 8765)
- [ ] POST /webhook endpoint
- [ ] API key validation (X-API-Key header)
- [ ] JSON parsing

### 4.2 Supported Actions 🤖
```json
{
  "api_key": "secret",
  "action": "update_player",
  "player_uuid": "...",
  "fields": {
    "email": "new@email.com",
    "client_status": "client",
    "verified": true
  }
}
```

Actions to implement:
- [ ] `update_player` - Update any player field
- [ ] `add_cc` - Add courage coins
- [ ] `run_command` - Execute server command (with blocked list)

### 4.3 Security 🤖
- [ ] API key required for all requests
- [ ] Blocked commands: /stop, /op, /ban, /reload
- [ ] Log all webhook actions

### 4.4 Response 🤖
```json
{
  "success": true,
  "message": "Player updated"
}
```
or
```json
{
  "success": false,
  "error": "Invalid API key"
}
```

---

## Phase 5: Testing & Polish
- [ ] Test full flow: join → isolated → book input → manual verify → play
- [ ] Test webhook in/out
- [ ] Error handling
- [ ] Hebrew messages

---

## Files

### Already Created ✅
| File | Purpose |
|------|---------|
| `drafts/in_game_messages.yml` | Hebrew messages |
| `drafts/verification_world_design.md` | World design |
| `PLAYER_DATA_WEBHOOK_VISION.txt` | Vision doc |

### No Longer Needed ❌
| File | Reason |
|------|--------|
| `drafts/verification_email.html` | No email OTP |
| `drafts/thank_you_page.html` | No email OTP |
| `drafts/username_mismatch_page.html` | No pre-registration |

---

## Quick Reference

**Commands:**
```
/overhead player info <player>
/overhead player set <player> <field> <value>
/overhead player verify <player>
/overhead send <player> <function> [note]
```

**Webhook IN endpoint:**
```
POST http://server:8765/webhook
Header: X-API-Key: your-secret-key
Body: { "action": "...", ... }
```

**Config (config.yml):**
```yaml
webhook:
  api_key: "your-secret-key-here"
  port: 8765
  ghl_url: "https://..."

verification:
  world: "verification_world"
  spawn: "0,64,0"

server:
  address: "45.43.163.61:25555"
```

---

## Flow Summary

```
Player joins (new)
       ↓
verified = false (default)
       ↓
Teleported to Verification World
       ↓
Cannot: chat, voice, interact, see others
Can: look around, use writable book
       ↓
Player fills book with phone + email
       ↓
Data saved, player waits
       ↓
Teacher runs: /overhead player verify <player>
       ↓
Player teleported to main world
       ↓
Can now play normally!
```

---

## Implementation Order

1. **Phase 1.1** - Add new fields + backup
2. **Phase 1.3** - Player commands
3. **Phase 2.2-2.3** - Join handler + restrictions
4. **Phase 2.4** - Writable book data collection
5. **Phase 3** - Webhook out enhancement
6. **Phase 4** - Webhook in (HTTP server)
7. **Phase 5** - Testing
