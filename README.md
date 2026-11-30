# ScamShield

**Think before you trust. DETECT. INVESTIGATE. RESPOND.**

A Malaysia-first AI-powered financial safety platform built in plain Java
for the WIX1002 Fundamentals of Programming hackathon coursework.

## Opening in VS Code

1. Open VS Code.
2. `File > Open Folder...` and select this `ScamShield` folder.
3. Install the **Extension Pack for Java** (vscjava.vscode-java-pack) if
   you don't already have it — it provides compiling, running and
   debugging.
4. Open any file in `src/`. The Java extension compiles automatically.
5. Click **Run** above `main()` in `src/Main.java`, or right-click
   `Main.java` in the Explorer and choose **Run Java**.

## Building from the terminal

The project uses the default package for `Main.java` and the
`scamshield.*` packages for everything else, so compile `src/`
as the source root:

```bash
javac -d out src/Main.java src/ai/*.java src/api/*.java src/model/*.java src/service/*.java src/storage/*.java src/ui/*.java
java -cp out Main
```

(On Windows CMD/PowerShell the same commands work — use `;` instead
of `:` on the classpath if you ever add more entries.)

## Optional: Tesseract OCR (for screenshot detection)

Screenshot analysis requires the [Tesseract OCR engine](https://github.com/UB-Mannheim/tesseract/wiki)
to be installed and on your system PATH — text and URL detection
work fully without it. Install:

- **Windows:** download the installer from the
  [UB-Mannheim builds](https://github.com/UB-Mannheim/tesseract/wiki)
  (or `winget install UB-Mannheim.TesseractOCR`). During setup,
  additionally select the Malay and Chinese language packs, or copy
  `msa.traineddata` and `chi_sim.traineddata` from
  [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast)
  into `C:\Program Files\Tesseract-OCR\tessdata\` (needs an
  administrator command prompt). English is included by default.
- **macOS / Linux:** install `tesseract` with your package manager
  and add the `msa` and `chi_sim` language data.

If Tesseract is missing, screenshot analysis returns an explicit
`ANALYSIS_UNAVAILABLE` result (never a risk verdict) and suggests
typing the message text instead. Open a **new terminal** after
installing so the PATH is picked up.

## Project structure

```
ScamShield/
├── src/
│   ├── Main.java          # entry point (Phase 1: smoke test)
│   ├── model/             # data classes + custom exceptions
│   ├── service/           # business logic (later phase)
│   ├── storage/           # FileManager, ConfigManager (later phase)
│   ├── ai/                # AIHelper (later phase)
│   ├── api/               # HTTP server (later phase)
│   └── ui/                # ConsoleMenu (later phase)
├── frontend/              # HTML/CSS/JS (later phase)
├── data/                  # .txt data files (created by the app)
├── evidence/              # report screenshots (created by the app)
└── out/                   # compiled classes (gitignored)
```

## Current status

### Phase 1: Java foundations — complete

The model layer implements:

- **Inheritance:** abstract `Entity` parent with `PhoneEntity`,
  `BankEntity` and `WebsiteEntity` subclasses.
- **Polymorphism:** overridden `getDisplayIdentifier()`,
  `validateIdentifier()` and `getEntityType()` processed through an
  `Entity[]` array with no type checks.
- **Arrays + counters:** fixed-capacity arrays with separate counters
  in `ScamReport` (5 entities, 3 evidence files) and `Incident`
  (4 triage answers, 8 checklist items), including capacity-limit
  rejection.
- **Constructors:** no-arg, parameterised and copy constructors
  (`ScamReport`, `RiskAssessment` — the copy deep-copies arrays).
- **Custom exceptions:** `AIServiceException`, `InvalidInputException`,
  `ReportNotFoundException`, `StorageException`, `AuthenticationException`.
- **equals()/toString():** overridden on `Entity`, `ScamReport`,
  `Connection` and `RiskAssessment`.

### Phase 2: File persistence — complete

`storage/FileManager.java` and `storage/ConfigManager.java`
implement:

- **Five arrays with separate counters:** `Entity[500]`,
  `ScamReport[1000]`, `Connection[2000]`, `Incident[500]`,
  `RiskAssessment[1000]` (session-only), owned by `FileManager`.
- **Text-file load/save** using `Scanner`+`FileInputStream` and
  `PrintWriter`+`FileOutputStream` for `entities.txt`,
  `reports.txt`, `connections.txt`, `incidents.txt`, with
  `hasNextLine()` EOF loops and corrupted-record skip warnings.
- **Pipe-escaped record format:** `\\`, `\|` and `\n` escapes let
  descriptions containing pipes, backslashes and newlines round-trip
  safely — a plain `split("|")` is deliberately not used.
- **Safe saves:** each save writes to a `.tmp` file first and only
  replaces the original after a successful write.
- **`ai_log.txt` append mode:** every AI response shown to a user is
  appended (`new FileOutputStream(file, true)`), never rewriting
  earlier log entries.
- **Binary session cache:** `assessments.dat` written/read with
  `ObjectOutputStream`/`ObjectInputStream` (`writeUTF`/`writeInt`),
  with `EOFException` handling — the coursework binary-file
  technique.
- **Insertion & deletion:** `addEntity/addReport/addConnection/
  addIncident` insert at the counter position; `deleteIncident`
  shifts later elements left so the array stays gap-free.
- **`ConfigManager`:** reads `config.txt` (or `config.example.txt`
  as fallback) with `BufferedReader.readLine()` and the
  `readLine() != null` EOF pattern; missing keys keep safe defaults
  so the app degrades to rule-based fallback.

Verified by the Phase 2 smoke test: full round trip through the
files matches every field, hostile text round-trips, deletion
persists, and log appends accumulate.

### Phase 3: Core business logic — complete

`service/ReportManager.java`, `service/ConnectionMapper.java` and
`service/AdminManager.java` implement:

- **Report submission:** validation (description ≥ 10 characters,
  at least one entity), automatic PENDING status, timestamped
  submission, and auto-incrementing `R001`/`E001`/`C001` id
  generation from the highest stored suffix.
- **Entity registration:** type-aware normalisation — phones to
  local digit form, websites to bare lowercase domains — so
  re-submitting `+6012-345 6789` and `0123456789` reuses the same
  entity instead of duplicating it.
- **Duplicate flagging:** identical description + shared entity
  flags the new report POSSIBLE for administrator review; flagged
  reports are always stored, never auto-rejected.
- **Connection mapping:** exact search (type-aware normalisation),
  partial search with entity-type filter, approved-connections-only
  retrieval, evidence strength from APPROVED non-duplicate reports
  (1=LOW, 2–3=MEDIUM, 4+=HIGH), and public descriptions with
  masked identifiers.
- **Sorting & searching (coursework techniques):** bubble sort by
  entity id with early exit, then binary search by id; linear
  search for keyword and identifier lookups.
- **Admin authentication:** SHA-256(salt + password) hash checking
  against config.txt, `Random`-based 32-character session tokens,
  server-side session validation on every protected call, and
  logout invalidation. (Prototype-grade hashing — documented in
  the syllabus note below.)
- **Moderation:** approval only creates connections the
  administrator explicitly selected, and both entities must appear
  in the report (appearing together never auto-connects). Rejection
  removes the report's connections from public intelligence.
  Moderation statistics are a 3x3 int matrix (entity type x report
  status) — the coursework 2D-array technique.

Verified by the Phase 3 smoke test: the full
register → submit → moderate → search workflow, all validation
rules, duplicate flagging, session security, unsupported-pair
rejection, and persistence of the whole workflow across a reload.

### Phase 4: AI integration — complete

`ai/AIHelper.java` and `ai/JsonHelper.java` implement:

- **Single AI gateway:** every AI request goes through
  `AIHelper.ask()` / `askAndLog()`, which reads the endpoint, API
  key and model from config.txt, builds the request, sends it with
  `HttpURLConnection` (timeouts, `Bearer` authorisation header),
  reads the response with a `BufferedReader` line loop, and returns
  the reply text.
- **Manual JSON, no libraries:** `JsonHelper` builds and parses
  JSON using only String methods (`indexOf`, `substring`,
  `charAt`, `replace` and manual element scanning — no
  external library, per the coursework constraint). It handles
  string/integer/boolean fields, string arrays, nested objects via
  brace matching, and full escape round-tripping (quotes,
  backslashes, newlines, tabs).
- **Failure handling:** unconfigured, unreachable, HTTP-error and
  malformed responses all throw `AIServiceException` with a clear
  message, so callers fall back to rule-based behaviour instead of
  crashing.
- **AI logging:** every response shown to a user is appended to
  `ai_log.txt` with a timestamp and feature label (askAndLog).

Verified by the Phase 4 smoke test against a local test HTTP
server: full request/response cycle with correct headers and
request JSON, log entry written, hostile strings round-trip
through the manual JSON parser, and all three failure paths throw
cleanly. The real ILMU Console endpoint and request schema still
need to be verified before the hackathon; switching providers is a
config.txt change only.

### Phase 5: Scam Detection — complete

`service/ScamDetector.java` implements:

- **Text analysis:** weighted rule groups — urgency/pressure
  language, credential/OTP requests, too-good-to-be-true rewards,
  unusual payment requests — with English and Bahasa Melayu
  keywords, plus approved-scam-intelligence matching.
- **URL analysis:** format validation, shortened-link warning
  (bit.ly, t.co, etc. — destination is hidden; ScamShield never
  visits or follows redirects), brand-lookalike domain detection
  (e.g. `fake-maybank-verify.com`), and approved intelligence
  matching.
- **Deterministic hybrid scoring:** Java alone computes the 0-100
  score (`calculateRiskScore`: rule score scaled to 60 points +
  intelligence match up to 40) and maps it to LOW (0-30) / MEDIUM
  (31-60) / HIGH (61-100). The AI only supplies a contextual
  explanation via `AIHelper.askAndLog()`; when AI is unavailable a
  rule-based explanation is used instead, so detection never
  depends on the AI.
- **Screenshot analysis:** OCR via Tesseract (`eng+msa+chi_sim`);
  when OCR or the file is unavailable the method explains that
  screenshot analysis cannot proceed rather than guessing.
- **Recommended actions** per risk level, always available without
  AI.
- Every completed assessment is recorded in the session
  `RiskAssessment` array.

Verified by the Phase 5 smoke test (run with AI deliberately
unconfigured): the classic scam SMS scores HIGH 100, a reward scam
scores LOW (single weak indicator), a lookalike URL scores MEDIUM,
an approved-intelligence URL scores HIGH 77, clean text and URLs
score 0, and all invalid inputs throw `InvalidInputException`.

### Phase 6: AI Emergency Mode — complete

`service/EmergencyManager.java` implements:

- **Triage:** four initial questions (money transferred, OTP or
  credentials shared, suspicious link clicked, unfamiliar app
  installed) recorded on the incident.
- **Deterministic urgency classification:** CRITICAL (money or
  credentials) beats HIGH (link or app exposure) beats CAUTION (no
  interaction); when multiple conditions apply the highest urgency
  takes priority. Java decides this, not the AI.
- **Response guidance:** predefined safety instructions per level —
  always available, referencing official bank channels and NSRC 997
  — plus the 8-step action checklist rendered with live
  DONE/PENDING status.
- **AI Response Companion:** follow-up advice through
  `AIHelper.askAndLog()` with a strict prompt (no invented phone
  numbers or URLs). When the AI is unavailable, a clear note points
  back to the checklist; the workflow never depends on AI.
- **Incident history:** auto-incrementing `I001`... ids, checklist
  updates and deletions persist to `incidents.txt`; incidents store
  the assessment and checklist progress, not the AI conversation.

Verified by the Phase 6 smoke test (AI deliberately unconfigured):
all seven urgency-combination checks, the full CRITICAL guidance
text with NSRC instructions and 8-step checklist, checklist
updates surviving a reload, out-of-range rejection, and history
deletion persisting across a reload.

### Phase 7: Console application — complete

`ui/ConsoleMenu.java` and the rewritten `Main.java` implement:

- **Scanner text menu (coursework requirement):** main menu in a
  do-while sentinel loop (exit on 0); detection, connection map,
  report submission, emergency and admin submenus, each re-displaying
  until Back.
- **printf-formatted tables:** pending-report listing and
  intelligence search results use `%-6s %-10s ...` column formatting
  with masked identifiers.
- **Full workflow in one app:** detection (text/URL/screenshot),
  partial and by-id intelligence search, report submission with
  entity registration, interactive emergency triage with checklist
  ticking, and admin login / pending review / evidence-supported
  approval / rejection / statistics.
- **Robust input handling:** non-numeric input re-displays the menu
  (readInt returns -1); closed input (Ctrl+Z/Ctrl+D) exits cleanly
  instead of crashing the Scanner.
- **Real startup:** `Main.java` loads config and data once, hands
  the shared FileManager to every service, and reports the loaded
  record counts plus AI configuration status on launch.

Verified with scripted console sessions: the complete
report → login → approve → public-lookup workflow persists across
restart (entities APPROVED, connection C001 visible with masked
identifier), unsupported entity pairs are rejected, and the pending
reports table renders correctly.

### Phase 8: HTTP backend — complete

`api/ApiServer.java` and `api/RequestHandler.java` implement:

- **Local HTTP server:** Java's built-in `com.sun.net.httpserver`
  bound to `127.0.0.1` only (never all interfaces), port from
  config.txt (default 8080), with a small fixed thread pool.
- **All REST endpoints:** public — `GET /api/dashboard`,
  `GET /api/entities?keyword=&type=`, `GET /api/entities/{id}`,
  `POST /api/detect`, `POST /api/reports`, `POST /api/emergency`,
  `POST /api/emergency/update`, `GET /api/emergency/history`,
  `DELETE /api/emergency/{id}`; admin — `POST /api/admin/login`,
  `POST /api/admin/logout`, `GET /api/admin/reports`,
  `GET /api/admin/statistics`, `POST /api/admin/review`.
- **Status-code conventions:** 200 success, 201 created, 400
  invalid input, 401 authentication required, 404 not found, 403
  traversal/forbidden, 500 storage/internal, 503 AI unavailable.
  Every response uses the consistent
  `{success, message, ...}` JSON contract, built with the manual
  `JsonHelper` (String methods only).
- **Server-side session security:** admin sessions use an
  HTTP-only cookie token validated by Java on every protected
  route; wrong credentials, missing sessions and post-logout
  requests all return 401. Frontend hiding alone never grants
  access.
- **Frontend serving with path-traversal protection:** files are
  resolved and canonicalised against `frontend/`, and any path
  escaping that directory returns 403 (verified: `../config.txt`
  is refused).
- **One-launch startup:** `Main` starts the server and the console
  menu together; exiting the console menu (choice 0) stops the
  server cleanly.

Verified with live curl sessions against the running server: the
full report → login → approve → public-lookup workflow over HTTP
(report R001 submitted with inline entities, approved with the
E001-E002 connection, then visible in public search with masked
identifiers), 401s for unauthenticated admin access, invalid
credentials rejected, session invalidated after logout, dashboard
counts updating after approval, moderation statistics matrix, and
path traversal blocked.

### Phase 9: Web frontend — complete

`frontend/index.html`, `frontend/css/style.css` and
`frontend/js/app.js` implement the full browser interface —
plain HTML/CSS/JavaScript with no frameworks or build step:

- **Six views** routed by hash: Overview (live community stats in
  a ledger table), Check a message (text/link detection with a
  colour-coded risk verdict), Look it up (intelligence search with
  masked identifiers and connection lines), Report a scam (up to
  five inline entities), Emergency mode (four triage questions,
  CRITICAL/HIGH/CAUTION guidance, checklist, incident history with
  deletion), and the Admin review desk (login, pending queue,
  evidence-supported connection pair editor, approve/reject,
  duplicate flags).
- **Design:** a "Ledger & Signal" system — paper background, navy
  ink, ruled ledger rows with tabular figures for identifiers, and
  one hazard-amber accent reserved for risk moments. Fraunces for
  display, IBM Plex Sans/Mono for body and identifiers. The risk
  verdict panel is the single bold moment; everything else stays
  quiet.
- **Accessibility:** skip link, labelled forms, visible
  focus states, `aria-live` result regions, keyboard-reachable
  controls (radio pills styled via `:has()`), semantic headings,
  and `prefers-reduced-motion` respected.
- **Error/empty states everywhere:** network-down messages, empty
  search results that invite reporting, empty review queue, and
  inline validation messages.
- **Print stylesheet:** the emergency checklist prints on paper —
  the one page that has to work offline.

Verified in a real browser against the running backend: every flow
(detect → HIGH verdict, report submission, admin login → approval
with pair editor, public search with masked identifiers, emergency
triage → CRITICAL plan → incident history) was exercised through
the UI, with screenshots reviewed. Two bugs were caught and fixed
during testing: a double-click-handler conflict on the Approve
button, and a self-connection (E001↔E001) that the pair editor
allowed on single-entity reports — now rejected on both frontend
and backend.

### Phase 10: Integration, compliance & evaluator docs — complete

Final audit against the official hackathon requirements:

- **Zero Collections Framework usage.** The three framework uses
  that had crept into the HTTP layer (ArrayList for connection
  pairs, HashMap for query strings and content types) were
  rewritten with plain arrays and counters. A grep over `src/`
  now returns no ArrayList/HashMap/LinkedList — only `Scanner`
  (required by the spec) and `Random` (a Week 2 lecture topic).
- **Missing lecture topics added:** explicit type casting
  (`(int) (ruleScore * 1.5)` in `calculateRiskScore`), a labelled
  loop (`duplicateCheck:` + `break duplicateCheck` in
  `checkDuplicate`), and method overloading
  (`searchEntity(String)` / `searchEntity(String, String)`).
- **Self-connection validation:** approving a pair of the same
  entity is rejected by the backend and prevented in the frontend.
- **Full integration retest passed:** detect → report (2
  entities) → self-pair rejected → valid approval → public search
  with masked identifiers → duplicate flag → emergency CRITICAL —
  all persisted, frontend served, path traversal still 403.

New evaluator documentation in `docs/`:

- **`EVALUATOR-GUIDE.md`** — requirement compliance matrices
  (core, AI, class design, language/GUI), the complete
  Week 1–10 lecture-topic matrix with code locations, setup
  instructions (JDK, config.txt, optional Tesseract/AI key), and a
  5-minute evaluation path.
- **`FILE-FORMATS.md`** — every data file documented: pipe
  escaping, field tables, examples, and the binary session cache.

The project is feature-complete: 26 Java classes, console menu +
web GUI on one launch, all 10 phases of the blueprint delivered.

## Running the finished project

```
javac -d out src/Main.java src/ai/*.java src/api/*.java src/model/*.java src/service/*.java src/storage/*.java src/ui/*.java
java -cp out Main
```

Then open `http://127.0.0.1:8080/` in a browser while the console
menu runs. Setup details, the compliance matrix and a 5-minute
evaluation path are in [docs/EVALUATOR-GUIDE.md](docs/EVALUATOR-GUIDE.md);
data file formats are in [docs/FILE-FORMATS.md](docs/FILE-FORMATS.md).

## Beyond the Week 1–10 syllabus

The later phases will also use a small number of techniques not taught
in Week 1–10 (built-in HTTP server, `synchronized` methods, SHA-256
password hashing, manual JSON handling with String methods, Tesseract
OCR). All syllabus techniques are demonstrated in the plain-Java parts
of the code; these extras only add the GUI, AI and network layers and
never replace a syllabus technique.

## Configuration

`config.txt` (created in a later phase) stores the API key and admin
credentials. It is listed in `.gitignore` and must never be committed.
`config.example.txt` will document the format without real secrets.
