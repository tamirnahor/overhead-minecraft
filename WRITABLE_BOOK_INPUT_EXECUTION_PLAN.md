# Writable Book GUI Text Input - Execution Plan

## Executive Summary

**Status:** ✅ **Partially Implemented** (Chatbot system only)

Writable Book GUI text input is already implemented for the chatbot system and needs to be extended to other input points in the plugin. This approach uses a native Minecraft book & quill interface for text collection, which is cleaner than chat-based input and supports multiline text.

---

## 1. Current State Analysis

### ✅ Already Implemented: BookInputManager

The `BookInputManager` is fully functional and used by the chatbot system:

| Component | Status | Location |
|-----------|--------|----------|
| `BookInputManager.java` | ✅ Complete | `src/main/java/com/englishroom/overhead/bookinput/` |
| `BookInputListener.java` | ✅ Complete | `src/main/java/com/englishroom/overhead/bookinput/` |
| Chatbot integration | ✅ Complete | `ChatbotService.java` |

**Current Flow:**
1. Call `bookInputManager.openBookInput(player, callback)`
2. Stores player's current held item to restore later
3. Places `WRITABLE_BOOK` in player's main hand
4. Player right-clicks to open, writes, clicks "Done"
5. `PlayerEditBookEvent` captured → callback triggered → previous item restored

### Chat-Based Text Input Points (Need Migration)

| # | File | Purpose | Priority | Status |
|---|------|---------|----------|--------|
| 1 | `QuickCommandsGuiListener.java` | Partial/complete step notes | 🔴 High | ⬜ Pending |
| 2 | `NoteChatListener.java` | Nextstep notes, player controls, student notes | 🔴 High | ⬜ Pending |
| 3 | `ExcellentRoundGuiListener.java` | Excellent round notes for students | 🟡 Medium | ⬜ Pending |
| 4 | `AutomationsGuiListener.java` | Automation notes & confirmation | 🟡 Medium | ⬜ Pending |
| 5 | `GUIManager.java` | Player name changes, phone changes | 🟢 Low | ⬜ Pending |
| 6 | `ChatbotListener.java` | Free-form chatbot responses | ✅ Done | ✅ Complete |

---

## 2. Critical Issue: Book of Courage Conflict ⚠️

### The Problem

The `BookOfCourage` system automatically maintains a special book in slot 8 (9th hotbar slot) for all players with an overhead name:

1. **Periodic ensure task** runs every 5 seconds and recreates the Book of Courage if missing
2. **Item protection** prevents players from moving/dropping the Book of Courage
3. **Current BookInputManager** places the writable book in the player's **main hand slot**

**Conflict scenario:**
- If player is holding slot 8 when book input opens → Book of Courage gets replaced
- Ensure task might run during active session → Could conflict with writable book
- Restoring previous item might conflict with Book of Courage recreation

### Current Mitigations (Already in place)

The `BookListener.startEnsureTask()` already skips players in certain states:
- Players in active arenas
- Students in lessons
- Teachers with active lessons

**However**, it does NOT check for active `BookInputManager` sessions.

---

## 3. Solution: Coordinated Book Handling

### Phase A: Add BookInputManager Awareness to Book Systems

**Goal:** Prevent Book of Courage ensure task from interfering with book input sessions.

#### Changes Required:

1. **BookListener.java** - Add check for active book input sessions:
```java
// In startEnsureTask() loop, add:
if (bookInputManager != null && bookInputManager.hasPendingInput(playerId)) {
    continue; // Skip - player is using book input
}
```

2. **BookInputManager.java** - Add coordination with Book of Courage:
```java
// New method to temporarily remove Book of Courage
private ItemStack temporarilyRemoveBookOfCourage(Player player, BookOfCourage bookOfCourage) {
    if (bookOfCourage == null || !bookOfCourage.isEnabled()) {
        return null;
    }
    
    int bookSlot = bookOfCourage.getBookSlot();
    ItemStack bookOfCourageItem = player.getInventory().getItem(bookSlot);
    
    if (bookOfCourage.isBookOfCourage(bookOfCourageItem)) {
        player.getInventory().setItem(bookSlot, null);
        return bookOfCourageItem;
    }
    return null;
}
```

3. **BookInputSession** - Store Book of Courage reference:
```java
private final ItemStack suspendedBookOfCourage; // null if no Book of Courage was present
```

### Phase B: Smart Slot Selection

**Goal:** Avoid conflicts by using a dedicated slot for book input.

**Strategy:**
1. Always use slot 8 (Book of Courage slot) for book input
2. Temporarily remove Book of Courage before opening book input
3. Store Book of Courage in session
4. After input complete: restore Book of Courage to slot 8

**Benefits:**
- Predictable slot usage
- No conflict with player's held items
- Book of Courage is cleanly suspended and restored

---

## 4. Implementation Phases

### Phase 1: Core Enhancement ✅ Complete
**Time estimate:** 1-2 hours

| Task | Status | Description |
|------|--------|-------------|
| 1.1 | ✅ | Add `BookOfCourage` reference to `BookInputManager` |
| 1.2 | ✅ | Add `BookInputManager` reference to `BookListener` |
| 1.3 | ✅ | Modify `ensureBook` task to skip players with active book input |
| 1.4 | ✅ | Update `BookInputSession` to store suspended Book of Courage |
| 1.5 | ✅ | Add slot 8 usage logic to `openBookInput()` |
| 1.6 | ✅ | Update restoration logic to restore Book of Courage |
| 1.7 | ✅ | Wire up dependencies in `OverheadCursorPlugin.java` |
| 1.8 | ✅ | Update `extractTextFromBook()` to use `\n` for multiline |

### Phase 2: Extend to Teacher Notes (High Priority) 🔄 In Progress
**Time estimate:** 2-3 hours

| Task | Status | Description |
|------|--------|-------------|
| 2.1 | ✅ | Add `BookInputManager` to `LessonGuiManager` |
| 2.2 | ✅ | Migrate `QuickCommandsGuiListener` partial notes to book input |
| 2.3 | ✅ | Migrate `QuickCommandsGuiListener` complete notes to book input |
| 2.4 | ⬜ | Migrate `NoteChatListener` nextstep notes to book input |
| 2.5 | ⬜ | Migrate `NoteChatListener` student notes to book input |
| 2.6 | ✅ | Keep chat fallback for edge cases |

**Note:** NoteChatListener requires changes to multiple caller sites (NoteService, LessonService) since it's a generic handler. QuickCommandsGuiListener is the primary teacher interface and is now complete.

### Phase 3: Excellence & Automation Notes (Medium Priority) ✅ Complete
**Time estimate:** 2-3 hours

| Task | Status | Description |
|------|--------|-------------|
| 3.1 | ✅ | Migrate `ExcellentRoundService` notes to book input |
| 3.2 | ✅ | Migrate `AutomationsGuiListener` notes to book input |
| 3.3 | ✅ | Create confirmation GUI with red/green wool |
| 3.4 | ✅ | Replace chat confirmation with GUI in AutomationsGuiListener |
| 3.5 | ✅ | Add `setBookInputManager()` to `LessonCommand` for excellence notes |

### Phase 4: Admin Data Entry (Low Priority) ✅ Complete
**Time estimate:** 1-2 hours

| Task | Status | Description |
|------|--------|-------------|
| 4.1 | ✅ | Migrate `GUIManager` name changes to book input |
| 4.2 | ✅ | Migrate `GUIManager` phone changes to book input |
| 4.3 | ✅ | Add `setBookInputManager()` to GUIManager |
| 4.4 | ✅ | Wire up in OverheadCursorPlugin |

### Phase 5: Testing & Polish ⬜ Not Started
**Time estimate:** 1-2 hours

| Task | Status | Description |
|------|--------|-------------|
| 5.1 | ⬜ | Test Book of Courage restoration |
| 5.2 | ⬜ | Test concurrent input sessions |
| 5.3 | ⬜ | Test player disconnect during input |
| 5.4 | ⬜ | Test multiline input handling |
| 5.5 | ⬜ | Verify no item loss scenarios |

---

## 5. Edge Cases to Address

### 5.1 Player Disconnects During Input
**Current handling:** ✅ Already handled - `handlePlayerQuit()` removes session
**Enhancement needed:** Ensure Book of Courage is restored on quit

### 5.2 Player's Inventory Full When Restoring
**Risk:** Low - we're using slot 8 which we control
**Mitigation:** Slot 8 strategy avoids this issue

### 5.3 Book of Courage Ensure Task Timing
**Risk:** Task could run between session start and book placement
**Mitigation:** Add `hasPendingInput()` check to ensure task

### 5.4 Player Switches Slots During Input
**Risk:** Low - book is placed, player can't easily switch mid-edit
**Mitigation:** The "Done" button captures regardless of current slot

### 5.5 Multiple Simultaneous Input Requests
**Risk:** Same player triggers book input from multiple sources
**Current handling:** ✅ Already handled - previous session is canceled

### 5.6 Empty Book Submission
**Risk:** Player clicks "Done" without writing anything
**Current handling:** ✅ Already handled in chatbot - empty text cancels session
**Apply to:** All new integrations

---

## 6. Multiline Support Benefits

The Writable Book approach naturally supports multiline input:

| Feature | Chat Input | Book Input |
|---------|-----------|------------|
| Multiple lines | ❌ Single message | ✅ Full pages |
| Character limit | ~256 chars | ~256 chars per page, multiple pages |
| Line breaks | Must use \n in single message | Natural page breaks |
| Editing | Must retype entirely | Can edit before submitting |
| Privacy | Visible if not cancelled | Only visible to player |

**Implementation:** ✅ **DECISION: Preserve line breaks with `\n`**

Update `extractTextFromBook()` to join with newlines:
```java
return pages.stream()
    .map(page -> PlainTextComponentSerializer.plainText().serialize(page))
    .collect(Collectors.joining("\n"))
    .trim();
```

**Webhook JSON Safety:** When sending notes via webhooks, ensure proper JSON escaping. The `\n` characters will be properly escaped in JSON serialization (Gson handles this automatically).

---

## 7. Recommendations by Input Type

| Input Type | Recommended Method | Reason |
|------------|-------------------|--------|
| Teacher step notes | **Book Input** | Focused, multiline, doesn't pollute chat |
| Excellence notes | **Book Input** | Private, focused |
| Automation notes | **Book Input** | Clear input context |
| Automation confirmation | **GUI (Red/Green Wool)** | Visual yes/no, cleaner than chat |
| Name changes | **Book Input** | Focused data entry |
| Phone changes | **Book Input** | Focused data entry |
| Chatbot responses | ✅ **Book Input** | Already implemented |

### Automation Confirmation GUI Design

Instead of chat-based yes/no confirmation, use a 9-slot inventory GUI:

```
[ ] [🟢 אישור] [ ] [ ] [ ] [ ] [🔴 ביטול] [ ]
     GREEN_WOOL                    RED_WOOL
```

- **Slot 1:** Green Wool - "אישור" (Confirm)
- **Slot 7:** Red Wool - "ביטול" (Cancel)
- Other slots: Gray glass panes

---

## 8. Files to Modify

### Core Changes (Phase 1)
- `BookInputManager.java` - Add Book of Courage coordination
- `BookInputSession` (inner class) - Add suspended book storage
- `BookListener.java` - Add BookInputManager awareness
- `OverheadCursorPlugin.java` - Wire up dependencies

### Teacher Notes Integration (Phase 2)
- `QuickCommandsGuiListener.java` - Replace chat with book input
- `NoteChatListener.java` - Replace chat with book input  
- `LessonService.java` - Add BookInputManager reference

### Excellence & Automation (Phase 3)
- `ExcellentRoundGuiListener.java` - Replace chat with book input
- `ExcellentRoundService.java` - Add BookInputManager reference
- `AutomationsGuiListener.java` - Replace chat with book input

### Admin GUI (Phase 4)
- `GUIManager.java` - Replace chat with book input

---

## 9. Integration Pattern

### Before (Chat-based):
```java
case "partial": {
    this.pendingPartialNote.add(teacher.getUniqueId());
    teacher.closeInventory();
    teacher.sendMessage(ChatColor.YELLOW + "הקלד הערה לשלב:");
    break;
}

@EventHandler
public void onChat(AsyncPlayerChatEvent event) {
    if (this.pendingPartialNote.contains(player.getUniqueId())) {
        event.setCancelled(true);
        this.lessonService.nextStepWithStatus(..., event.getMessage());
        this.pendingPartialNote.remove(player.getUniqueId());
    }
}
```

### After (Book Input):
```java
case "partial": {
    teacher.closeInventory();
    bookInputManager.openBookInput(teacher, (player, text) -> {
        if (text == null || text.trim().isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "לא כתבת הערה. הפעולה בוטלה.");
            return;
        }
        this.lessonService.nextStepWithStatus(player.getUniqueId(), 
            StepStatus.PARTIAL, text.trim());
    });
    break;
}
```

---

## 10. Timeline Estimate

| Phase | Time | Dependencies |
|-------|------|--------------|
| Phase 1: Core Enhancement | 1-2 hours | None |
| Phase 2: Teacher Notes | 2-3 hours | Phase 1 |
| Phase 3: Excellence/Automation | 2 hours | Phase 1 |
| Phase 4: Admin GUI | 1-2 hours | Phase 1 |
| Phase 5: Testing | 1-2 hours | All phases |
| **Total** | **7-11 hours** | |

---

## 11. Next Steps

1. ✅ **Review this plan** - Confirm approach
2. ⬜ **Implement Phase 1** - Core enhancements for Book of Courage coordination
3. ⬜ **Test Phase 1** - Verify no item loss with Book of Courage
4. ⬜ **Implement Phase 2** - Teacher notes migration
5. ⬜ **Continue phases** - Based on priority

---

*Document created: January 23, 2026*
*Plugin version: 5.25.0*
*Previous document: SIGN_GUI_EXECUTION_PLAN.md (deprecated)*

