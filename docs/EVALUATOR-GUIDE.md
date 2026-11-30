# ScamShield — Evaluator Guide

This document maps ScamShield to the hackathon requirements and
explains how to set up and evaluate the project.

## Requirement compliance matrix

### Core requirements

| Requirement | Where it is satisfied |
|---|---|
| Demonstrate Week 1–10 topics | See the lecture-topic matrix below — every topic has a code location |
| At least 10 Java classes | 26 classes across 6 packages (`model`, `service`, `storage`, `ai`, `api`, `ui`) |
| Text menu reading input with Scanner | `ui/ConsoleMenu.java` — do-while menus, starts with `Main` |
| Plain arrays + separate int counters | `storage/FileManager.java` — `Entity[500]`, `ScamReport[1000]`, `Connection[2000]`, `Incident[500]`, `RiskAssessment[1000]`, each with its own counter. **Zero** classes from the Java Collections Framework are used anywhere in the backend (`Scanner` and `Random` are not collections) |
| Loops for searching / adding / deleting | Linear + binary search in `ConnectionMapper`; insertion at counter in `FileManager.add*`; shift-left deletion in `FileManager.deleteIncident` / `removeConnection` |
| Text-file persistence with documented formats | Five files in `data/` — formats documented in [FILE-FORMATS.md](FILE-FORMATS.md); data reloads on restart (verified by tests) |
| Reports saved to file | All records persist automatically on every change; `ai_log.txt` records AI replies |
| Working program, consistent style | Project compiles and runs; every class has javadoc; every key method documented |
| Compiles in an IDE | Verified with `javac` (JDK 15+); works in VS Code / NetBeans / IntelliJ — see setup below |

### AI integration

| Requirement | Where it is satisfied |
|---|---|
| One helper class, `String ask(String prompt)` | `ai/AIHelper.java` — the single gateway; every AI call in the application passes through it |
| `java.net.HttpURLConnection` for the request | `AIHelper.sendRequest()` with timeouts and `Bearer` authorisation header |
| JSON built/parsed with String methods only | `ai/JsonHelper.java` — `indexOf`, `substring`, `charAt`, `replace`, manual element scanning; no external libraries |
| API key read from config.txt, never in source or GitHub | `storage/ConfigManager.java` reads `api.key`; `config.txt` is in `.gitignore`; `config.example.txt` documents the format |
| Fallback: `AIServiceException` caught, clear message, program keeps working | Every caller catches it and falls back to rule-based results (verified: all tests run with AI deliberately unconfigured) |
| AI reply used in a real feature | Detection explanations (`ScamDetector`), Emergency companion (`EmergencyManager`), duplicate flagging support |
| Every user-visible AI reply logged | `FileManager.logAIResponse()` appends to `data/ai_log.txt` (timestamp, feature label, response) |

### Class design and error handling

| Requirement | Where it is satisfied |
|---|---|
| Abstract parent class, ≥2 subclasses, overridden methods | Abstract `model/Entity.java` with `PhoneEntity`, `BankEntity`, `WebsiteEntity` overriding `getDisplayIdentifier()`, `validateIdentifier()`, `getEntityType()`, `getNormalisedIdentifier()`; processed polymorphically through an `Entity[]` array |
| Custom exceptions, thrown and caught | Five: `AIServiceException`, `InvalidInputException`, `ReportNotFoundException`, `StorageException`, `AuthenticationException` — thrown in services, caught in the console menu, HTTP handler and frontend |
| Invalid input handled without crashing | Menu re-displays on invalid input; API returns 400 with a message; detection/emergency flows degrade gracefully |

### Language, GUI, connection

| Requirement | Where it is satisfied |
|---|---|
| Java-only backend | All logic — classes, business rules, storage, file I/O, exceptions, AI calls, HTTP server — is Java |
| Frontend: any tool, connected to Java backend | HTML/CSS/vanilla-JS frontend in `frontend/`, served by the Java `ApiServer`; **all** processing happens in Java — the frontend only renders and calls `http://127.0.0.1:8080/api/*` |
| GUI required | Browser interface: dashboard, detection, connection map, report submission, emergency mode, admin review desk |

## Lecture-topic matrix (Week 1–10)

| Week / topic | Code location |
|---|---|
| W1 problem solving, IPO | Whole design; detection pipeline: input (message) → process (rules+scoring) → output (verdict) |
| W1 syntax/errors | Console/API error handling; README testing notes |
| W2 variables & primitives | Every class; `int` counters, `boolean` flags, `double`/`char` where natural |
| W2 constants (`final`) | `FileManager` capacities (`MAX_ENTITIES`…), `ScamDetector` weights, `Incident.QUESTION_COUNT` |
| W2 arithmetic + compound assignment | `ScamDetector.calculateRiskScore()` (`+=` accumulation in keyword matching) |
| W2 `++`/`--` | All array loops (`entityCount++`, `i--` in escape scanning) |
| W2 type casting | `ScamDetector.calculateRiskScore()` — `(int) (ruleScore * 1.5)` |
| W2 String + concatenation | Model `toString()`s, `ConsoleMenu` output, entity-id joining |
| W2 Scanner | `ConsoleMenu` (all menus), `FileManager` load loops |
| W2 printf | `ConsoleMenu.listPendingReports()`, connection-map table (`%-6s %-10s %-25s…`) |
| W2 escape characters | `JsonHelper` (`\"`, `\\`), `ConsoleMenu` formatting |
| W2 comments incl. javadoc | Every class header + key methods |
| W2 `Random` | `AdminManager.generateSessionToken()` — 32-char session tokens |
| W3 relational operators | All boolean conditions |
| W3 logical `&& \|\| !` | `EmergencyManager.determineUrgency()`, validation, auth checks |
| W3 `if` / `if-else` | Everywhere (`ReportManager.validateReport()` etc.) |
| W3 multiway if-else | `EmergencyManager.determineUrgency()` — CRITICAL/HIGH/CAUTION |
| W3 `switch` | `ConsoleMenu.displayMainMenu()`, admin menu routing |
| W3 ternary `?:` | `EmergencyManager` checklist rendering, model null-guards |
| W3 `equals`/`equalsIgnoreCase` | Status/type/answer comparisons throughout (21 uses) |
| W3 `compareTo` | `ConnectionMapper` bubble sort + binary search on entity ids |
| W4 `while` | `FileManager` `hasNextLine()` load loops, `ApiServer.readFile()` |
| W4 `do-while` | `ConsoleMenu` main + all submenus (menu shows at least once) |
| W4 `for` | All array traversals |
| W4 sentinel vs count-controlled | Menu = sentinel (0 exits); traversals = count-controlled |
| W4 `break` | Search loops (`ConnectionMapper.searchEntity`) |
| W4 `continue` | Corrupted-record skipping (`FileManager` load methods), keyword-scan filters |
| W4 **labelled loop** | `ReportManager.checkDuplicate()` — `duplicateCheck:` label with `break duplicateCheck` |
| W5 array declaration/init | `FileManager` core arrays; array initialisation lists in `EmergencyManager` (questions, checklist) and `ScamDetector` (keyword lists) |
| W5 index/`.length` | Every traversal; `arrayName.length` bounds |
| W5 array of objects | `Entity[]` (polymorphic), `ScamReport[]`, … |
| W5 insertion/deletion with shifting | `FileManager.add*` (insert at counter), `deleteIncident`/`removeConnection` (shift left) |
| W5 for-each | Console report listing, statistics aggregation |
| W5 multidimensional arrays | `AdminManager.getModerationStatistics()` — `int[3][3]` type × status matrix |
| W5 bubble sort | `ConnectionMapper.bubbleSortEntitiesById()` (with early exit) |
| W5 linear search | `ConnectionMapper.searchEntities()` / `searchEntity()` |
| W5 binary search | `ConnectionMapper.findEntityById()` over the sorted array |
| W5 out-of-bounds safety | Counter checks + capacity errors (`isEntityArrayFull`) |
| W6 method definition/return | All service classes (e.g. `analyseText(String)`) |
| W6 params & call-by-value | `calculateRiskScore(int, int)` — copies |
| W6 reference-type parameters | `submitReport(ScamReport)`, `updateChecklist(Incident, …)` — shared objects |
| W6 local variables | Method-scoped counters/flags |
| W6 static methods | `Main.main()`, `JsonHelper` static builders, `ApiServer.contentTypeFor()` |
| W6 pre/postconditions | Javadoc on service methods (`@`-documented contracts) |
| W7 PrintWriter write | `FileManager.save*()` (temp file + safe replace) |
| W7 append mode | `FileManager.logAIResponse()` — `ai_log.txt` |
| W7 Scanner read + EOF loop | `FileManager.load*()` |
| W7 BufferedReader | `ConfigManager.loadConfiguration()`, `AIHelper.readStream()` |
| W7 `File` class | `FileManager.replaceOriginal()` (`renameTo`), existence checks, `ApiServer` canonical path checks |
| W7 binary files + `EOFException` | `FileManager.saveAssessmentsToBinaryCache()` / `loadAssessmentsFromBinaryCache()` (`ObjectOutputStream`, `writeUTF`/`writeInt`) |
| W7 directory listing | `ApiServer.serveFrontendFile()` — frontend files served from disk |
| W7 IOException handling | All file ops wrapped → `StorageException` |
| W8 class + constructor | All 26; no-arg, parameterised **and copy constructors** (`ScamReport`, `RiskAssessment`) |
| W8 private instance variables | All model fields |
| W8 access specifiers | `private` fields, `public` API, package-private helpers |
| W8 `this` | Every setter (`this.name = name`) |
| W8 static variables | `AdminManager.activeSessionToken` (one shared session) |
| W8 accessors/mutators | Getters/setters on all models |
| W8 `equals`/`toString` | Overridden on `Entity`, `ScamReport`, `Connection`, `RiskAssessment` |
| W8 encapsulation | Private state + public API; services hold logic |
| W8 **method overloading** | `ConnectionMapper.searchEntity(String)` and `searchEntity(String, String)` |
| W8 wrapper classes | `Integer.parseInt` / `Integer.parseInt` id parsing, `Character.isDigit/isLetterOrDigit` in entity validation, `Integer.MAX_VALUE` guard |
| W8 inheritance & polymorphism | Abstract `Entity` → 3 subclasses, overridden methods, `Entity[]` processing |
| W8 packages | `scamshield.model/service/storage/ai/api/ui` + imports |

## Techniques beyond Week 1–10 (documented, not replacing syllabus)

The HTTP server (`com.sun.net.httpserver`), `synchronized` methods
(shared data across concurrent HTTP requests), SHA-256
`MessageDigest` password hashing, manual JSON, Tesseract OCR and
process handling are beyond the syllabus. They add the GUI, AI and
network layers only — every syllabus technique above is
demonstrated in plain-Java code, and none is replaced by a
library.

## Setup instructions for the evaluator

### 1. Requirements

- Java JDK 15 or later (`java -version`)
- A modern browser
- (Optional) [Tesseract OCR](https://github.com/UB-Mannheim/tesseract/wiki)
  with `eng`, `msa` and `chi_sim` language packs for screenshot
  detection — everything else works without it. On Windows, install
  via the UB-Mannheim installer (or `winget install
  UB-Mannheim.TesseractOCR`); English is included by default, and
  the Malay/Chinese packs are added during setup or by copying
  `msa.traineddata` / `chi_sim.traineddata` from
  [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast)
  into `C:\Program Files\Tesseract-OCR\tessdata\`. **Tesseract must
  be on the system PATH, and the app must be started from a
  terminal opened after installation.** Without it, screenshot
  analysis returns an explicit `ANALYSIS_UNAVAILABLE` result
  (never a risk verdict) and suggests typing the message text.
- (Optional) An AI API key from ILMU Console — without a key the
  application runs entirely on rule-based fallback (this is the
  expected demo path if internet is unavailable)

### 2. Configure

Copy `config.example.txt` to `config.txt` in the project root and
fill in:

```
api.endpoint=https://…        # ILMU Console endpoint
api.key=YOUR_KEY              # or leave empty for rule-based fallback
api.model=ilmu-glm-5.3
server.port=8080
admin.username=admin
admin.passwordHash=<SHA-256 hex of (salt + password)>
admin.salt=<any random string>
```

To generate the admin password hash with Java:

```java
java.security.MessageDigest d = java.security.MessageDigest.getInstance("SHA-256");
byte[] h = d.digest(("YOURSALT" + "yourPassword").getBytes());
// print each byte as two hex digits
```

Any SHA-256 tool works. **config.txt is gitignored — never commit
it.**

### 3. Build and run

From the project root:

```bash
javac -d out src/Main.java src/ai/*.java src/api/*.java src/model/*.java src/service/*.java src/storage/*.java src/ui/*.java
java -cp out Main
```

In an IDE (VS Code / NetBeans / IntelliJ): open the `ScamShield`
folder, wait for the Java extension to index, and run `Main.java`.

The console menu appears in the terminal and the message
`ScamShield HTTP server running on http://127.0.0.1:8080/` prints.
Open that address in a browser. **One launch runs both
interfaces.** Exit the console menu with `0` to stop the server.

### 4. Quick evaluation path (5 minutes)

1. **Detection:** Browser → *Check a message* → paste
   `URGENT! Your account will be suspended. Send the OTP now` →
   HIGH risk verdict with indicators and recommended actions.
2. **Report:** *Report a scam* → describe, add phone
   `0123456789` → submit → R001 pending.
3. **Moderation:** Footer → *Admin login* (`config.txt`
   credentials) → Approve → (optionally connect E001–E002) →
   report becomes public.
4. **Public intelligence:** *Look it up* → search `012` → masked
   identifier `****6789` with evidence strength and connections.
5. **Emergency mode:** *Emergency mode* → answer Yes to “Did you
   transfer money?” → CRITICAL plan with the 8-step checklist
   (prints on paper via the browser’s print function).
6. **Persistence:** exit the console menu (`0`), relaunch, reload
   the browser — everything is still there.
7. **Fallback:** with no `api.key` configured, all of the above
   still works (rule-based) and the console states
   `AI service not configured; rule-based fallback active`.

### 5. Where to look in the code

- `src/ui/ConsoleMenu.java` — Scanner text menu (coursework
  requirement)
- `src/storage/FileManager.java` — arrays, counters, file I/O
- `src/service/ConnectionMapper.java` — sorting, searching,
  masking
- `src/ai/AIHelper.java` + `src/ai/JsonHelper.java` — AI gateway
  and manual JSON
- `src/model/Entity.java` + subclasses — inheritance and
  polymorphism
- `src/model/*Exception.java` — the five custom exceptions
- `data/` — the five text files (formats in
  [FILE-FORMATS.md](FILE-FORMATS.md))
