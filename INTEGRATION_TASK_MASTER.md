# EnglishRoomLessonSystem → OverheadCursor Integration Task Master

## 📋 Overview

This document provides a complete breakdown for integrating the **EnglishRoomLessonSystem** plugin into the existing **OverheadCursor** plugin. The integration is divided into **8 phases**, each producing a testable `.jar` file.

### Integration Source
- **Source Plugin:** `/Users/tamirnahormacbook/EnglishRoomLessonSystem-plugin`
- **Target Plugin:** `/Users/tamirnahormacbook/overhead-mc-plugin`
- **Backup Location:** `/Users/tamirnahormacbook/overhead-mc-plugin/archive/overhead-plugin-backup-20260121_232056.zip`

### Build Commands
```bash
cd /Users/tamirnahormacbook/overhead-mc-plugin
export JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.9/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# Archive previous JAR before building (preserves rollback capability)
mkdir -p build/libs/archive
mv build/libs/OverheadCursor-*.jar build/libs/archive/ 2>/dev/null || true

# Build new JAR
./gradlew clean build
# Output: build/libs/OverheadCursor-X.X.X.jar
```

### AI Agent Instructions
When starting each phase, the AI agent should:
1. Read this task master file for context
2. Set up Java environment before building
3. **Archive existing JARs** to `build/libs/archive/` before running `./gradlew clean build`
4. Complete all tasks for the phase
5. Build and verify the JAR is created
6. Mark the phase complete in the checklist below
7. **OUTPUT TO CHAT** (REQUIRED - at end of each phase):

#### 📋 Phase Completion Summary Template
```
=== PHASE X COMPLETE ===

📦 JAR Location: build/libs/OverheadCursor-X.X.X.jar

🎮 COMMANDS NOW AVAILABLE:
- /command1 <args> - Description
- /command2 <args> - Description
(List ALL commands that work after this phase)

📁 FILES CREATED THIS PHASE:
Java Files:
- path/to/File.java - Description

Resource/Config Files (may need customization):
- resources/file.json - Description of what to customize
- resources/config.yml - Description of settings

⚙️ FILES YOU MAY WANT TO CUSTOMIZE:
- path/to/file.json - What you can change here
(Highlight JSON files, config files, or any files user might want to edit)

🧪 TESTING CHECKLIST:
- [ ] Test item 1
- [ ] Test item 2
```

### JAR Archive Structure
```
build/libs/
├── OverheadCursor-X.X.X.jar     # Current version
└── archive/
    ├── OverheadCursor-3.1.0.jar # Original pre-integration
    ├── OverheadCursor-4.0.0.jar # Phase 1
    ├── OverheadCursor-4.1.0.jar # Phase 2
    └── ...                       # Previous versions preserved
```

To rollback to a previous version, simply copy from `build/libs/archive/` to your server's plugins folder.

---

## 🎯 Phase Summary

| Phase | Focus | JAR Version | Key Features Added |
|-------|-------|-------------|-------------------|
| 1 | Foundation & Build Setup | 4.0.0 | Gradle deps, package structure, empty services |
| 2 | Data Models & Repositories | 4.1.0 | Lesson/Step models, JSON loading |
| 3 | Core Lesson Service | 4.2.0 | LessonService, LessonSession, start/end lessons |
| 4 | Lesson Commands (Basic) | 4.3.0 | /lesson start, book, nextstep, completelesson |
| 5 | Student & Teacher Services | 4.4.0 | Student management, teacher hotbar, boss bar |
| 6 | Macros & World Functions | 4.5.0 | Weather, monsters, fireworks, teleport |
| 7 | GUI System | 4.6.0 | All 21 GUI screens and listeners |
| 8 | Advanced Features & Polish | 5.0.0 | Soundboard, emergency lock, full integration |
| 9 | GUI Integration Fixes | 5.1.0 | Teacher hotbar items open GUIs (World Management, Student Detail) |

---

## 📁 Full Context: Source Plugin Structure

### EnglishRoomLessonSystem Package Structure
```
dev.adam.englishroomlessonsystem/
├── EnglishRoomLessonSystem.java        # Main class (will be merged into OverheadCursorPlugin)
├── command/
│   └── LessonCommand.java              # /lesson, /gamemode commands (1,845 lines)
├── config/
│   └── ConfigManager.java              # Lesson world configs
├── lesson/
│   ├── model/
│   │   ├── Batch.java
│   │   ├── ExternalComms.java
│   │   ├── InitialCommandsConfig.java
│   │   ├── InitialLessonCommands.java
│   │   ├── Lesson.java
│   │   ├── LessonCatalog.java
│   │   ├── LessonGuiCommand.java
│   │   ├── LessonGuiConfig.java
│   │   ├── LessonGuiLesson.java
│   │   ├── LessonStep.java
│   │   ├── MapLocation.java
│   │   ├── SoundboardConfig.java
│   │   └── SoundboardSound.java
│   ├── repository/
│   │   ├── ExternalCommsRepository.java
│   │   ├── InitialCommandsRepository.java
│   │   ├── LessonCommandsRepository.java
│   │   ├── LessonRepository.java
│   │   ├── MapLocationsRepository.java
│   │   └── SoundboardRepository.java
│   ├── service/
│   │   ├── book/
│   │   │   └── BookService.java
│   │   ├── bossbar/
│   │   │   └── BossBarService.java
│   │   ├── emergency/
│   │   │   └── EmergencyService.java
│   │   ├── firework/
│   │   │   └── FireworkService.java
│   │   ├── hotbar/
│   │   │   └── HotbarService.java
│   │   ├── macro/
│   │   │   └── MacroService.java
│   │   ├── note/
│   │   │   └── NoteService.java
│   │   ├── step/
│   │   │   └── StepService.java
│   │   ├── student/
│   │   │   └── StudentService.java
│   │   ├── CustomGameMode.java
│   │   ├── LessonMetrics.java
│   │   ├── LessonService.java          # Core service (1,480 lines)
│   │   ├── MacroType.java
│   │   └── TeacherData.java
│   └── session/
│       ├── AttendanceStatus.java
│       ├── Builder.java
│       ├── LessonSession.java
│       ├── Mode.java
│       ├── StepStatus.java
│       └── StudentCycle.java
├── listener/
│   ├── CircleRestrictionListener.java
│   ├── FireworkDamageListener.java
│   ├── LessonEffectsPersistenceListener.java
│   ├── NoteChatListener.java
│   ├── PvpControlListener.java
│   ├── StudentConnectionListener.java
│   ├── StudentDefaultsListener.java
│   ├── TeacherItemListener.java
│   └── TeacherQuitListener.java
├── manager/
│   ├── GuiManager.java                 # RENAME to LessonGuiManager (conflict)
│   └── ListenerManager.java
├── ui/
│   ├── gui/
│   │   ├── AddStudentConfirmGui.java
│   │   ├── ConfettiMenuGui.java
│   │   ├── ExternalCommandsGui.java
│   │   ├── ItemCommandsGui.java
│   │   ├── LessonCommandsGui.java
│   │   ├── LessonManagementGui.java
│   │   ├── LocationsGui.java
│   │   ├── LocationTeleportOptionsGui.java
│   │   ├── MonstersAmountGui.java
│   │   ├── MonstersGui.java
│   │   ├── MonstersSizeGui.java
│   │   ├── ParticipantsGui.java
│   │   ├── QuickCommandsGui.java
│   │   ├── SchematicCommandsGui.java
│   │   ├── SoundboardGui.java
│   │   ├── StepGui.java
│   │   ├── StudentDetailGui.java
│   │   ├── TeachersGui.java
│   │   ├── TeleportGui.java
│   │   ├── WeatherGui.java
│   │   └── WorldMacroGui.java
│   └── listener/
│       └── (21 corresponding listener files)
└── util/
    ├── GuiUtils.java
    ├── TextUtils.java
    └── TimeParser.java
```

### Resource Files to Copy
```
src/main/resources/
├── config.yml                          # Lesson config
└── lessons/
    ├── ExternalComms.json
    ├── InitialCommands.json
    ├── ItemCommands.json
    ├── lessongui.json
    ├── lessons.json
    ├── Locations.json
    ├── SchematicCommands.json
    └── Soundboard.json
```

---

## 📁 Full Context: Target Plugin Structure (Current)

### OverheadCursor Package Structure
```
com.englishroom.overhead/
├── OverheadCursorPlugin.java           # Main class (1,777 lines)
├── book/
│   ├── BookGUIManager.java
│   ├── BookListener.java
│   └── BookOfCourage.java
├── gui/
│   └── GUIManager.java
├── hud/
│   └── HUDManager.java
├── quest/
│   ├── QuestDefinition.java
│   ├── QuestInstance.java
│   └── QuestManager.java
└── wand/
    ├── WandListener.java
    └── WandManager.java
```

### Current Commands
- `/overhead` - Manage overhead text, CC, rank, phone, webhooks
- `/courage` - Complete quests for players

### Current Dependencies (build.gradle)
```gradle
dependencies {
    compileOnly 'io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT'
}
```

---

## 🔧 PHASE 1: Foundation & Build Setup

### Version: 4.0.0
### Objective: Set up build configuration and create empty package structure

### Tasks

#### 1.1 Update build.gradle
```gradle
plugins {
    id 'java'
}

group = 'com.englishroom.overhead'
version = '4.0.0'

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
    maven {
        name = 'papermc'
        url = 'https://repo.papermc.io/repository/maven-public/'
    }
}

dependencies {
    compileOnly 'io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT'
    implementation 'com.google.code.gson:gson:2.10.1'
}

tasks.withType(JavaCompile).configureEach {
    options.encoding = 'UTF-8'
}

jar {
    archiveBaseName.set('OverheadCursor')
    archiveVersion.set(version)
    
    // Shade Gson into the jar
    from {
        configurations.runtimeClasspath.collect { it.isDirectory() ? it : zipTree(it) }
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
```

#### 1.2 Create Package Structure
Create these empty directories under `src/main/java/com/englishroom/overhead/`:
```
lesson/
├── command/
├── config/
├── model/
├── repository/
├── service/
│   ├── book/
│   ├── bossbar/
│   ├── emergency/
│   ├── firework/
│   ├── hotbar/
│   ├── macro/
│   ├── note/
│   ├── step/
│   └── student/
├── session/
├── listener/
├── manager/
├── ui/
│   ├── gui/
│   └── listener/
└── util/
```

#### 1.3 Create Resource Directories
```
src/main/resources/
└── lessons/
```

#### 1.4 Copy Utility Classes
Copy from EnglishRoomLessonSystem with package change `dev.adam.englishroomlessonsystem` → `com.englishroom.overhead.lesson`:
- `util/GuiUtils.java`
- `util/TextUtils.java`
- `util/TimeParser.java`

#### 1.5 Update plugin.yml
Add version update only:
```yaml
version: 4.0.0
```

### Files Modified
- `build.gradle`
- `src/main/resources/plugin.yml`

### Files Created
- `src/main/java/com/englishroom/overhead/lesson/util/GuiUtils.java`
- `src/main/java/com/englishroom/overhead/lesson/util/TextUtils.java`
- `src/main/java/com/englishroom/overhead/lesson/util/TimeParser.java`
- `src/main/resources/lessons/` (empty directory)

### Testing Checklist
- [x] `./gradlew clean build` succeeds ✅
- [x] JAR file created at `build/libs/OverheadCursor-4.0.0.jar` ✅
- [ ] Server starts with plugin
- [ ] All existing `/overhead` commands work
- [ ] All existing `/courage` commands work
- [ ] HUD sidebar displays correctly
- [ ] Book of Courage opens
- [ ] Overhead text displays work

### Rollback Instructions
```bash
cd /Users/tamirnahormacbook/overhead-mc-plugin
git checkout .
# Or restore from backup:
unzip archive/overhead-plugin-backup-20260121_232056.zip -d ../overhead-restore
```

---

## 🔧 PHASE 2: Data Models & Repositories

### Version: 4.1.0
### Objective: Add all lesson data models and JSON loading capability

### Tasks

#### 2.1 Copy Model Classes
Copy from source with package rename to `com.englishroom.overhead.lesson.model/`:
- `Batch.java`
- `ExternalComms.java`
- `InitialCommandsConfig.java`
- `InitialLessonCommands.java`
- `Lesson.java`
- `LessonCatalog.java`
- `LessonGuiCommand.java`
- `LessonGuiConfig.java`
- `LessonGuiLesson.java`
- `LessonStep.java`
- `MapLocation.java`
- `SoundboardConfig.java`
- `SoundboardSound.java`

#### 2.2 Copy Repository Classes
Copy from source with package rename to `com.englishroom.overhead.lesson.repository/`:
- `ExternalCommsRepository.java`
- `InitialCommandsRepository.java`
- `LessonCommandsRepository.java`
- `LessonRepository.java`
- `MapLocationsRepository.java`
- `SoundboardRepository.java`

#### 2.3 Copy JSON Resource Files
Copy from source to `src/main/resources/lessons/`:
- `ExternalComms.json`
- `InitialCommands.json`
- `ItemCommands.json`
- `lessongui.json`
- `lessons.json`
- `Locations.json`
- `SchematicCommands.json`
- `Soundboard.json`

#### 2.4 Copy Config Manager
Copy with package rename to `com.englishroom.overhead.lesson.config/`:
- `ConfigManager.java`

#### 2.5 Copy lesson config.yml
Merge lesson config into main config.yml or create `lesson-config.yml`:
```yaml
# Lesson System Configuration
serverSpawnpoint:
  world: world
  x: 0.5
  y: 80.0
  z: 0.5
  yaw: 0.0
  pitch: 0.0

keepInventory: true
immediateRespawn: true
lessonWorlds:
  - world
  - world_nether
  - world_the_end
```

#### 2.6 Update plugin.yml
```yaml
version: 4.1.0
```

### Files Created
- 13 model classes in `lesson/model/`
- 6 repository classes in `lesson/repository/`
- 1 config class in `lesson/config/`
- 8 JSON files in `resources/lessons/`

### Testing Checklist
- [ ] `./gradlew clean build` succeeds
- [ ] JAR file created at `build/libs/OverheadCursor-4.1.0.jar`
- [ ] Server starts without errors
- [ ] Check server log for "Loaded X lessons" (should be 0 or show count from lessons.json)
- [ ] All existing features still work

### Verification Code (Add temporarily to OverheadCursorPlugin.onEnable)
```java
// Test lesson loading
LessonRepository lessonRepo = new LessonRepository(this);
int count = lessonRepo.loadSync();
getLogger().info("[TEST] Loaded " + count + " lessons from JSON");
```

---

## 🔧 PHASE 3: Core Lesson Service

### Version: 4.2.0
### Objective: Add LessonService and LessonSession for basic lesson management

### Tasks

#### 3.1 Copy Session Classes
Copy to `com.englishroom.overhead.lesson.session/`:
- `AttendanceStatus.java` (enum)
- `Builder.java`
- `LessonSession.java`
- `Mode.java` (enum)
- `StepStatus.java` (enum)
- `StudentCycle.java`

#### 3.2 Copy Service Support Classes
Copy to `com.englishroom.overhead.lesson.service/`:
- `CustomGameMode.java`
- `LessonMetrics.java`
- `MacroType.java`
- `TeacherData.java`

#### 3.3 Copy Core Services (Stub/Simplified)
Copy to `com.englishroom.overhead.lesson.service/`:
- `LessonService.java` (full implementation)

Copy with minimal/stub implementation initially:
- `service/book/BookService.java` (return empty)
- `service/bossbar/BossBarService.java` (stub)
- `service/emergency/EmergencyService.java` (stub)
- `service/firework/FireworkService.java` (stub)
- `service/hotbar/HotbarService.java` (stub)
- `service/macro/MacroService.java` (stub)
- `service/note/NoteService.java` (stub)
- `service/step/StepService.java` (stub)
- `service/student/StudentService.java` (stub)

#### 3.4 Update OverheadCursorPlugin.java
Add lesson service initialization:
```java
// New fields
private LessonRepository lessonRepository;
private LessonService lessonService;
private InitialCommandsRepository initialCommandsRepository;
private com.englishroom.overhead.lesson.config.ConfigManager lessonConfigManager;

// In onEnable(), after existing initialization:
initializeLessonSystem();

// New method
private void initializeLessonSystem() {
    lessonRepository = new LessonRepository(this);
    int loadedLessons = lessonRepository.loadSync();
    getLogger().info("Loaded " + loadedLessons + " lessons.");
    
    initialCommandsRepository = new InitialCommandsRepository(this);
    initialCommandsRepository.load();
    
    lessonConfigManager = new com.englishroom.overhead.lesson.config.ConfigManager(this);
    lessonService = new LessonService(this, initialCommandsRepository);
}

// In onDisable():
if (lessonService != null) {
    lessonService.shutdown();
}

// Add getter
public LessonService getLessonService() {
    return lessonService;
}
```

#### 3.5 Update plugin.yml
```yaml
version: 4.2.0
```

### Files Created
- 6 session classes
- 4 service support classes
- 10 service classes (LessonService full, others stub)

### Files Modified
- `OverheadCursorPlugin.java` (add lesson initialization)

### Testing Checklist
- [ ] `./gradlew clean build` succeeds
- [ ] Server starts without errors
- [ ] Log shows "Loaded X lessons"
- [ ] No null pointer exceptions in console
- [ ] Existing overhead/courage commands work

---

## 🔧 PHASE 4: Lesson Commands (Basic)

### Version: 4.3.0
### Objective: Add /lesson command with basic subcommands

### Tasks

#### 4.1 Copy LessonCommand.java
Copy to `com.englishroom.overhead.lesson.command/`:
- `LessonCommand.java`

Initially simplify to support only:
- `/lesson` (help)
- `/lesson start <id> real [players...]`
- `/lesson book`
- `/lesson nextstep`
- `/lesson previousstep`
- `/lesson completelesson [note]`
- `/lesson reload`

Comment out or stub unsupported subcommands for later phases.

#### 4.2 Update plugin.yml - Add Commands
```yaml
commands:
  overhead:
    # ... existing ...
  courage:
    # ... existing ...
  lesson:
    description: Manage lessons (start, book, steps, macros, player control, reload)
    usage: /lesson <start | book | nextstep | previousstep | completelesson | reload>
    permission: englishroom.lesson.admin

permissions:
  # ... existing ...
  englishroom.lesson:
    description: Allow managing lessons as teacher
    default: op
  englishroom.lesson.admin:
    description: Administrative access to lesson management
    default: op
  lesson.teacher:
    description: Teacher permission for creative mode when not in lesson
    default: op
```

#### 4.3 Register Command in OverheadCursorPlugin
```java
// In onEnable(), after initializeLessonSystem():
registerLessonCommands();

// New method
private void registerLessonCommands() {
    LessonCommand lessonCommand = new LessonCommand(
        this, 
        lessonRepository, 
        lessonService, 
        null, // stepGui - Phase 7
        null, // externalCommsRepository - Phase 6
        null, // itemCommandsRepository - Phase 6
        null, // schematicCommandsRepository - Phase 6
        null, // mapLocationsRepository - Phase 6
        null, // lessonCommandsRepository - Phase 6
        initialCommandsRepository,
        null  // soundboardRepository - Phase 8
    );
    
    if (getCommand("lesson") != null) {
        getCommand("lesson").setExecutor(lessonCommand);
        getCommand("lesson").setTabCompleter(lessonCommand);
    }
}
```

#### 4.4 Implement Step Service
Fill in actual implementation for `StepService.java`

#### 4.5 Implement Book Service
Fill in actual implementation for lesson `BookService.java`

### Files Created
- `lesson/command/LessonCommand.java`

### Files Modified
- `plugin.yml` (add lesson command)
- `OverheadCursorPlugin.java` (register command)
- `lesson/service/step/StepService.java` (full implementation)
- `lesson/service/book/BookService.java` (full implementation)

### Testing Checklist
- [ ] `./gradlew clean build` succeeds
- [ ] `/lesson` shows help message
- [ ] `/lesson start 1 real` starts a lesson (if lesson 1 exists in JSON)
- [ ] `/lesson book` opens lesson book
- [ ] `/lesson nextstep` advances step
- [ ] `/lesson previousstep` goes back
- [ ] `/lesson completelesson` ends lesson
- [ ] `/lesson reload` reloads lessons
- [ ] Tab completion works

---

## 🔧 PHASE 5: Student & Teacher Services

### Version: 4.4.0
### Objective: Full student management, teacher hotbar, and boss bar

### Tasks

#### 5.1 Implement Student Service
Fill in full implementation for `StudentService.java`

#### 5.2 Implement Hotbar Service
Fill in full implementation for `HotbarService.java`

#### 5.3 Implement Boss Bar Service
Fill in full implementation for `BossBarService.java`

#### 5.4 Implement Note Service
Fill in full implementation for `NoteService.java`

#### 5.5 Copy Lesson Listeners
Copy to `com.englishroom.overhead.lesson.listener/`:
- `StudentConnectionListener.java`
- `StudentDefaultsListener.java`
- `PvpControlListener.java`
- `TeacherItemListener.java`
- `TeacherQuitListener.java`
- `NoteChatListener.java`

#### 5.6 Copy ListenerManager
Copy to `com.englishroom.overhead.lesson.manager/`:
- `ListenerManager.java`

#### 5.7 Register Lesson Listeners
Update OverheadCursorPlugin to register lesson listeners:
```java
private ListenerManager lessonListenerManager;

// In initializeLessonSystem():
Set<String> lessonWorlds = lessonConfigManager.getLessonWorlds();
boolean keepInventory = lessonConfigManager.isKeepInventory();
boolean immediateRespawn = lessonConfigManager.isImmediateRespawn();

lessonListenerManager = new ListenerManager(
    this, lessonService, null, // guiManager - Phase 7
    lessonWorlds, keepInventory, immediateRespawn
);
lessonListenerManager.registerAllListeners();
```

#### 5.8 Add More Lesson Subcommands
Enable in LessonCommand:
- `/lesson addplayer <player> [note]`
- `/lesson removeplayer <player> [note]`
- `/lesson next` (next student)
- `/lesson startcycle`
- `/lesson playercontrol <player> <type> <value> [note]`
- `/lesson hotbar`
- `/lesson togglepvp`
- `/lesson setspawner`
- `/lesson resettimer`

### Files Created/Modified
- Full implementations for 4 service classes
- 6 listener classes
- `ListenerManager.java`

### Testing Checklist
- [ ] `/lesson start 1 real player1 player2` adds students
- [ ] `/lesson addplayer player3` adds player to active lesson
- [ ] `/lesson removeplayer player2` removes player
- [ ] `/lesson next` cycles to next student (glowing effect)
- [ ] Boss bar shows lesson progress
- [ ] Teacher receives hotbar items
- [ ] `/lesson togglepvp` toggles PVP between students
- [ ] Students can't damage teacher
- [ ] `/lesson setspawner` sets respawn point

---

## 🔧 PHASE 6: Macros & World Functions

### Version: 4.5.0
### Objective: Add world macros, monsters, fireworks, weather control

### Tasks

#### 6.1 Implement Macro Service
Fill in full implementation for `MacroService.java`

#### 6.2 Implement Firework Service
Fill in full implementation for `FireworkService.java`

#### 6.3 Implement Emergency Service
Fill in full implementation for `EmergencyService.java`

#### 6.4 Copy Remaining Listeners
Copy to `lesson/listener/`:
- `CircleRestrictionListener.java`
- `FireworkDamageListener.java`
- `LessonEffectsPersistenceListener.java`

#### 6.5 Load Additional Repositories
Update OverheadCursorPlugin initialization:
```java
private ExternalCommsRepository externalCommsRepository;
private ExternalCommsRepository itemCommandsRepository;
private ExternalCommsRepository schematicCommandsRepository;
private MapLocationsRepository mapLocationsRepository;
private LessonCommandsRepository lessonCommandsRepository;

// Load in initializeLessonSystem():
externalCommsRepository = new ExternalCommsRepository(this);
externalCommsRepository.load();

itemCommandsRepository = new ExternalCommsRepository(this, "lessons/ItemCommands.json");
itemCommandsRepository.load();

schematicCommandsRepository = new ExternalCommsRepository(this, "lessons/SchematicCommands.json");
schematicCommandsRepository.load();

mapLocationsRepository = new MapLocationsRepository(this);
mapLocationsRepository.load();

lessonCommandsRepository = new LessonCommandsRepository(this);
lessonCommandsRepository.load();
```

#### 6.6 Update LessonCommand Registration
Pass all repositories to LessonCommand constructor.

#### 6.7 Enable Macro Subcommands
Enable in LessonCommand:
- `/lesson function <macro...>`
- `/lesson function monster <type> <amount> <size>`
- `/lesson function firework <type>`
- `/lesson function gamemode <scope> <mode>`
- `/lesson toggle emergency lock <true|false>`
- `/lesson toggle circle of knights <true|false>`
- `/lesson toggleemergencylock <true|false>`
- `/lesson toggleknightslock <true|false>`
- `/lesson message <size> <color> <title>`
- `/lesson togglehidenames`

#### 6.8 Add /gamemode Command
Enable `/gamemode <mode> [player]` with weakness mode.

#### 6.9 Add /setserverspawnpoint Command
Register and implement.

### Files Created/Modified
- Full implementations for 3 service classes
- 3 listener classes
- Repository loading

### Testing Checklist
- [ ] `/lesson function night` sets time to night
- [ ] `/lesson function day` sets time to day
- [ ] `/lesson function rain` makes it rain
- [ ] `/lesson function clear` clears weather
- [ ] `/lesson function zombie apocalypse` spawns zombies
- [ ] `/lesson function monster zombie 5 big` spawns 5 big zombies
- [ ] `/lesson function firework rainbow` spawns firework
- [ ] `/lesson function gamemode students weakness` sets students to weakness
- [ ] `/lesson toggle emergency lock true` locks students
- [ ] `/lesson toggle circle of knights true` creates barrier circle
- [ ] `/gamemode weakness player1` works
- [ ] `/setserverspawnpoint` sets spawn

---

## 🔧 PHASE 7: GUI System

### Version: 4.6.0
### Objective: Add all 21 GUI screens and their listeners

### Tasks

#### 7.1 Copy LessonGuiManager (Renamed)
Copy `GuiManager.java` as `LessonGuiManager.java` to `lesson/manager/`:
- Rename class to `LessonGuiManager`
- Update package references

#### 7.2 Copy All GUI Classes
Copy to `com.englishroom.overhead.lesson.ui/gui/`:
- `AddStudentConfirmGui.java`
- `ConfettiMenuGui.java`
- `ExternalCommandsGui.java`
- `ItemCommandsGui.java`
- `LessonCommandsGui.java`
- `LessonManagementGui.java`
- `LocationsGui.java`
- `LocationTeleportOptionsGui.java`
- `MonstersAmountGui.java`
- `MonstersGui.java`
- `MonstersSizeGui.java`
- `ParticipantsGui.java`
- `QuickCommandsGui.java`
- `SchematicCommandsGui.java`
- `SoundboardGui.java` (stub - soundboard in Phase 8)
- `StepGui.java`
- `StudentDetailGui.java`
- `TeachersGui.java`
- `TeleportGui.java`
- `WeatherGui.java`
- `WorldMacroGui.java`

#### 7.3 Copy All GUI Listeners
Copy to `com.englishroom.overhead.lesson.ui/listener/`:
- All 21 corresponding listener files

#### 7.4 Update LessonGuiManager Initialization
In OverheadCursorPlugin:
```java
private LessonGuiManager lessonGuiManager;

// In initializeLessonSystem():
lessonGuiManager = new LessonGuiManager(this, lessonService);
lessonGuiManager.getExternalCommsRepository().load();
lessonGuiManager.getItemCommandsRepository().load();
lessonGuiManager.getSchematicCommandsRepository().load();
lessonGuiManager.getMapLocationsRepository().load();

// Update ListenerManager with guiManager
lessonListenerManager = new ListenerManager(
    this, lessonService, lessonGuiManager,
    lessonWorlds, keepInventory, immediateRespawn
);
```

#### 7.5 Update LessonCommand
Pass StepGui and other GUI references:
```java
LessonCommand lessonCommand = new LessonCommand(
    this,
    lessonRepository,
    lessonService,
    lessonGuiManager.getStepGui(),
    lessonGuiManager.getExternalCommsRepository(),
    lessonGuiManager.getItemCommandsRepository(),
    lessonGuiManager.getSchematicCommandsRepository(),
    lessonGuiManager.getMapLocationsRepository(),
    lessonGuiManager.getLessonCommandsRepository(),
    initialCommandsRepository,
    null  // soundboardRepository - Phase 8
);
```

### Files Created
- `LessonGuiManager.java`
- 21 GUI classes
- 21 GUI listener classes

### Testing Checklist
- [ ] Teacher hotbar book item opens StepGui
- [ ] ParticipantsGui shows all students
- [ ] StudentDetailGui shows student info
- [ ] WeatherGui works
- [ ] MonstersGui works
- [ ] TeleportGui works
- [ ] LocationsGui works
- [ ] ConfettiMenuGui works
- [ ] All GUI click events work properly
- [ ] GUIs close properly

---

## 🔧 PHASE 8: Advanced Features & Polish

### Version: 5.0.0
### Objective: Complete integration with soundboard, full lobby, and final polish

### Tasks

#### 8.1 Implement Soundboard
Update `SoundboardGui.java` with full implementation.
Copy `SoundboardRepository.java` if not already done.
Enable soundboard commands:
- `/lesson function sounds <sound>`
- `/lesson stopsound`

#### 8.2 Enable Full Lobby Feature
Enable in LessonCommand:
- `/lesson fulllobby <id>`
- `/lesson fulllobbyconfirm <yes|no>`

#### 8.3 Enable Lesson Command Prompt System
Enable:
- `/lesson lessoncommandprompt`
- `/lesson lessoncommandchoice <cancel|bad|good>`
- `/lesson abortcommand`

#### 8.4 Add Scheduled Tasks
In OverheadCursorPlugin:
```java
// In initializeLessonSystem():
getServer().getScheduler().runTaskTimer(this, lessonService::tickTimers, 20L, 20L);
```

#### 8.5 Integration Features (Optional Enhancements)

##### 8.5.1 Award Courage Coins on Lesson Completion
In `LessonService.endLesson()`:
```java
// Award CC to students who completed the lesson
if (completed) {
    OverheadCursorPlugin plugin = (OverheadCursorPlugin) this.plugin;
    for (UUID studentId : session.getStudents()) {
        plugin.addCCToPlayer(studentId, "Student", 10, true); // 10 CC per lesson
    }
}
```

##### 8.5.2 Show Rank in ParticipantsGui
Modify `ParticipantsGui` to show student ranks from OverheadCursorPlugin.

#### 8.6 Final plugin.yml Update
```yaml
name: OverheadCursor
version: 5.0.0
main: com.englishroom.overhead.OverheadCursorPlugin
api-version: '1.21'
description: Unified plugin combining Overhead text/CC/ranks/quests with Lesson management system

commands:
  overhead:
    description: Manage overhead text display, Courage Coins, rank, phone, webhooks, and reload
    usage: /overhead <set|remove|cc|rank|phone|send|wand|reload>
    
  courage:
    description: Courage system commands for teachers
    usage: /courage complete <player> <quest_id> [answer...]

  lesson:
    description: Manage lessons (start, book, steps, macros, player control, reload)
    usage: /lesson <subcommand>
    permission: englishroom.lesson.admin

  gamemode:
    description: Set player gamemode (overrides default Minecraft gamemode command)
    usage: /gamemode <survival | creative | adventure | weakness> [player]
    permission: englishroom.lesson.admin

  setserverspawnpoint:
    description: Set the server spawn point for all players
    usage: /setserverspawnpoint
    permission: englishroom.lesson.admin

permissions:
  courage.teacher:
    description: Allows using /courage complete command
    default: op
  englishroom.lesson:
    description: Allow managing lessons as teacher
    default: op
  englishroom.lesson.admin:
    description: Administrative access to lesson management
    default: op
  lesson.teacher:
    description: Teacher permission for creative mode when not in lesson
    default: op
```

#### 8.7 Update README.md
Document all features of the unified plugin.

### Testing Checklist (Final)
- [ ] All Phase 1-7 tests pass
- [ ] `/lesson function sounds <sound>` plays sound
- [ ] `/lesson stopsound` stops sound
- [ ] `/lesson fulllobby 1` with confirmation works
- [ ] Lesson command prompts work
- [ ] Timer ticks correctly
- [ ] CC awarded on lesson completion (if implemented)
- [ ] No memory leaks on lesson end
- [ ] Clean shutdown on server stop
- [ ] All tab completions work
- [ ] No console errors

### Final Build
```bash
./gradlew clean build
cp build/libs/OverheadCursor-5.0.0.jar ~/server/plugins/
```

---

## 📊 Quick Reference: All Lesson Commands

```
/lesson                           - Show help
/lesson start <id> real [players] - Start lesson
/lesson fulllobby <id>            - Start with all players
/lesson book                      - Open lesson book
/lesson nextstep                  - Advance step
/lesson previousstep              - Go back
/lesson completelesson [note]     - End lesson
/lesson reload                    - Reload configs

/lesson next                      - Next student
/lesson startcycle                - Start student cycle
/lesson addplayer <player> [note] - Add student
/lesson removeplayer <player> [note] - Remove student
/lesson playercontrol <player> <type> <value> [note]

/lesson function <macro>          - Run macro
/lesson function monster <type> <amount> <size>
/lesson function firework <type>
/lesson function gamemode <scope> <mode>
/lesson function sounds <sound>
/lesson stopsound

/lesson toggle emergency lock <true|false>
/lesson toggle circle of knights <true|false>
/lesson togglepvp [true|false]
/lesson togglehidenames [true|false]
/lesson toggleemergencylock <true|false>
/lesson toggleknightslock <true|false>

/lesson setspawner                - Set respawn point
/lesson resettimer                - Reset step timer
/lesson hotbar                    - Reload teacher hotbar
/lesson message <size> <color> <title>

/lesson lessoncommandprompt       - Show command prompt
/lesson lessoncommandchoice <choice>
/lesson abortcommand              - Abort command sequence

/gamemode <mode> [player]         - Set gamemode
/setserverspawnpoint              - Set server spawn
```

---

## 🔄 Rollback Guide

### Per-Phase Rollback
After each phase, before starting the next, create a git commit or backup:
```bash
git add .
git commit -m "Phase X complete - version X.X.0"
```

### Full Rollback to Original
```bash
cd /Users/tamirnahormacbook/overhead-mc-plugin
rm -rf src/main/java/com/englishroom/overhead/lesson
rm -rf src/main/resources/lessons
git checkout -- build.gradle
git checkout -- src/main/resources/plugin.yml
git checkout -- src/main/java/com/englishroom/overhead/OverheadCursorPlugin.java
```

Or restore from backup:
```bash
cd /Users/tamirnahormacbook
rm -rf overhead-mc-plugin
unzip overhead-mc-plugin/archive/overhead-plugin-backup-20260121_232056.zip -d overhead-mc-plugin
```

---

## 📝 Notes for Each AI Chat Session

When starting a new AI chat for a phase, provide this context:

```
I'm integrating the EnglishRoomLessonSystem plugin into my OverheadCursor plugin.

Current Phase: [X]
Target Version: [X.X.0]

Task Master File: /Users/tamirnahormacbook/overhead-mc-plugin/INTEGRATION_TASK_MASTER.md

Source Plugin: /Users/tamirnahormacbook/EnglishRoomLessonSystem-plugin
Target Plugin: /Users/tamirnahormacbook/overhead-mc-plugin

Please complete Phase [X] as described in the task master file.
```

---

## 🔧 PHASE 9: GUI Integration Fixes

### Version: 5.1.0
### Objective: Fix teacher hotbar items to properly open GUIs instead of showing stub messages

### Issue Found
The `TeacherItemListener` was stubbed during integration - it didn't have GUI references and showed placeholder messages like:
- "GUI לניהול עולם יהיה זמין בגרסה הבאה" (World Management GUI will be available in next version)
- "GUI לפרטי תלמיד יהיה זמין בגרסה הבאה" (Student Detail GUI will be available in next version)

### Tasks Completed

#### 9.1 Update TeacherItemListener
Updated `TeacherItemListener.java` to:
- Accept GUI references in constructor (ParticipantsGui, WorldMacroGui, QuickCommandsGui, StudentDetailGui, AddStudentConfirmGui)
- Open `WorldMacroGui` when clicking the "ניהול עולם" (World Management) redstone item
- Open `StudentDetailGui` when right-clicking a student already in the lesson
- Open `AddStudentConfirmGui` when right-clicking a player not in the lesson

#### 9.2 Update ListenerManager
Updated `ListenerManager.java` to:
- Accept `LessonGuiManager` in constructor
- Pass GUI references to `TeacherItemListener`

#### 9.3 Update OverheadCursorPlugin
Updated `initializeLessonSystem()` to:
- Pass `lessonGuiManager` to `ListenerManager` constructor

### Files Modified
- `lesson/listener/TeacherItemListener.java` - Full GUI integration
- `lesson/manager/ListenerManager.java` - Accept LessonGuiManager
- `OverheadCursorPlugin.java` - Pass LessonGuiManager to ListenerManager
- `build.gradle` - Version 5.1.0
- `plugin.yml` - Version 5.1.0

### Testing Checklist
- [ ] Click "ניהול עולם" (World Management) redstone item → Opens World Management GUI
- [ ] Right-click a student in lesson with redstone → Opens Student Detail GUI
- [ ] Right-click a player NOT in lesson with redstone → Opens Add Student Confirm GUI
- [ ] All 21 GUIs accessible from World Management menu
- [ ] All existing functionality still works

---

## 🔧 PHASE 10: UI/UX Enhancements & Bug Fixes

### Version: 5.2.0
### Objective: Multiple UI improvements, new features, and bug fixes based on user feedback

### Tasks Completed

#### 10.1 Fix Typo: "טלאפורט" → "טלפורט" ✏️
Fixed Hebrew typo in all label files:
- `ParticipantsGui.java` - Fixed "Shift+קליק ימני לטלפורט אליך"
- `StudentDetailGui.java` - Fixed "טלפורט למדריך"
- `TeleportGui.java` - Fixed title and all labels ("טלפורט תלמידים למורה", "טלפורט לפארקור", etc.)

#### 10.2 Gamemode/PVP Toggle Messages for Students 📝
Added title messages shown to students when their gamemode or PVP status changes:
- **Gamemode changes**: Shows title with translated mode name (הישרדות, יצירתי, הרפתקה, חולשה)
- **PVP toggle**: Shows "PVP פעיל" (green) or "PVP כבוי" (red) with subtitle "קרב בין תלמידים"
- Messages display using Minecraft's native title system with fade effects

#### 10.3 Fix `/lesson setspawner` for Multiverse 🌍
Fixed spawner location not working correctly with Multiverse plugin:
- Gets fresh world reference by name to ensure Multiverse compatibility
- Displays confirmation with world name and exact coordinates
- Works correctly when teacher is in any Multiverse world

#### 10.4 Enhanced `/lesson toggleknightslock` Command 🔄
Updated Circle of Knights functionality with two boolean parameters:
- `/lesson toggleknightslock true true` - Enable circle AND save student positions before teleporting
- `/lesson toggleknightslock false true` - Disable circle AND return students to saved positions
- `/lesson toggleknightslock false false` - Disable circle AND teleport students to teacher (legacy behavior)
- Hotbar "מעגל אבירים" item now uses save/restore mode automatically
- Added `preCirclePositions` storage in `LessonSession`
- Added `circleSavePositions` flag in `TeacherData`

#### 10.5 Student Isolation Box (Iron Bars) 🔒
Added new "בידוד" feature to Student Card GUI:
- Iron Bars item toggles isolation state
- When activated: Teleports student 5 blocks above teacher inside barrier box
- Barrier box: 3x3x3 with 2 blocks of standing space (complete enclosure)
- When deactivated: Returns student to teacher and removes barriers
- Shows titles to student: "בידוד" when placed, "שוחררת" when released
- Added `toggleIsolation()`, `createIsolation()`, `removeIsolation()` methods to `LessonService`

#### 10.6 Hide Usernames in ParticipantsGui 👤
When "הסתרת שמות" is active:
- Player names are replaced with "תלמיד #X" (Student #X)
- Rank, CC, and overhead name info hidden in lore
- Teacher's name remains visible
- Added `isNametagsHidden()` method to `LessonService`

#### 10.7 Student Card "פרס" → "מטבעות" Change 💎
Changed reward item in Student Card GUI:
- Material changed from GOLD_INGOT to DIAMOND
- Label changed from "פרס" to "מטבעות"
- Now opens the existing Courage Coins GUI (`GUIManager.openCCModifyGUI()`)
- Reuses same GUI used by the wand click functionality

#### 10.8 Automations System ("שלח פקודה") 🤖
Replaced "משימה שבועית" with new automations system:
- Created `StudentsAutomations.yml` configuration file
- Created `AutomationsGui` class with configurable automation entries
- Created `AutomationsGuiListener` with chat-based confirmation workflow
- Workflow:
  1. Click automation → shows info with cancel button
  2. Teacher types note in chat
  3. Confirmation message "האם ברצונך לשלוח זאת כעת?"
  4. On confirm: Executes `/overhead send <automation_id> <note>`
- Default automations: הצבת מטרה מרכזית, משוב חיובי, תזכורת, שיעורי בית, הודעה להורים, הישג

#### 10.9 Hide Timer ("הסתר טיימר") ⏰
Added new feature to Teachers GUI:
- Clock item with label "הסתר טיימר"
- Hides action bar timer and boss bar for the teacher
- Only hides plugin-created timers (not ender dragon bars, etc.)
- Command: `/lesson function displayTime <true|false>`
- Added `timerDisplayEnabled` flag in `TeacherData`
- Added `toggleTimerDisplay()` and `setTimerDisplay()` methods to `LessonService`

#### 10.10 TAB List Alignment Fix 📊
Fixed RTL alignment issue when CC has k/M/B suffixes:
- Added Unicode Left-to-Right Isolate markers (U+2066, U+2069)
- Wraps formatted CC with suffix in LTR isolation
- Numbers under 1k (no suffix) work correctly without markers
- Prevents mixing of RTL Hebrew context with LTR suffix characters

### Files Modified
- `lesson/ui/gui/ParticipantsGui.java` - Fixed typo, hidden names
- `lesson/ui/gui/StudentDetailGui.java` - Fixed typo, new items (Iron Bars, Diamond)
- `lesson/ui/gui/TeleportGui.java` - Fixed typo in all labels
- `lesson/ui/gui/TeachersGui.java` - Added timer toggle item
- `lesson/ui/gui/AutomationsGui.java` - **NEW** Automations GUI
- `lesson/ui/listener/StudentDetailGuiListener.java` - New item handlers
- `lesson/ui/listener/TeachersGuiListener.java` - Timer toggle handler
- `lesson/ui/listener/ParticipantsGuiListener.java` - (unchanged, works with hidden names)
- `lesson/ui/listener/AutomationsGuiListener.java` - **NEW** Automations workflow
- `lesson/service/LessonService.java` - New methods (isolation, timer, setspawner fix)
- `lesson/service/TeacherData.java` - New flags (circleSavePositions, timerDisplayEnabled)
- `lesson/service/student/StudentService.java` - Gamemode title messages
- `lesson/service/macro/MacroService.java` - Position save/restore for circle
- `lesson/session/LessonSession.java` - Pre-circle positions storage
- `lesson/listener/TeacherItemListener.java` - Circle of Knights with save mode
- `lesson/command/LessonCommand.java` - Updated toggleknightslock, displayTime command
- `OverheadCursorPlugin.java` - formatCC RTL fix
- `resources/StudentsAutomations.yml` - **NEW** Automations config

### Testing Checklist
- [ ] Typo "טלפורט" appears correctly in all GUIs
- [ ] Gamemode change shows title to student
- [ ] PVP toggle shows title to students
- [ ] `/lesson setspawner` works in Multiverse worlds
- [ ] `/lesson toggleknightslock true true` saves positions
- [ ] `/lesson toggleknightslock false true` restores positions
- [ ] Hotbar shield item saves/restores positions
- [ ] Iron Bars creates isolation box above teacher
- [ ] Iron Bars click again releases student
- [ ] Hidden names shows "תלמיד #X" in ParticipantsGui
- [ ] Diamond "מטבעות" opens CC modify GUI
- [ ] "שלח פקודה" opens automations GUI
- [ ] Automations chat workflow works correctly
- [ ] Clock "הסתר טיימר" hides timer and bar
- [ ] `/lesson function displayTime false` hides timer
- [ ] TAB shows correct alignment for "1.5k¢¢" etc.

---

## ✅ Integration Complete Checklist

- [x] Phase 1: Foundation & Build Setup (4.0.0) ✅ COMPLETED 2026-01-21
- [x] Phase 2: Data Models & Repositories (4.1.0) ✅ COMPLETED 2026-01-21
- [x] Phase 3: Core Lesson Service (4.2.0) ✅ COMPLETED 2026-01-21
- [x] Phase 4: Lesson Commands (Basic) (4.3.0) ✅ COMPLETED 2026-01-22
- [x] Phase 5: Student & Teacher Services (4.4.0) ✅ COMPLETED 2026-01-22
- [x] Phase 6: Macros & World Functions (4.5.0) ✅ COMPLETED 2026-01-22
- [x] Phase 7: GUI System (4.6.0) ✅ COMPLETED 2026-01-22
- [x] Phase 8: Advanced Features & Polish (5.0.0) ✅ COMPLETED 2026-01-22
- [x] Phase 9: GUI Integration Fixes (5.1.0) ✅ COMPLETED 2026-01-22
- [x] Phase 10: UI/UX Enhancements & Bug Fixes (5.2.0) ✅ COMPLETED 2026-01-21

---

*Last Updated: January 21, 2026 (Phase 10 Complete - UI/UX Enhancements!)*
*Total Estimated LOC: ~16,500*
*Total Java Files: ~118*

