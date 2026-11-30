// ScamShield FOP Project Report — EXACT replica of the faculty template
// Pages 1-3: Part A guidelines (verbatim) | Page 4: cover | Page 5: TOC
// Then sections 1-9 filled, keeping the template's own prompt text in gray.
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell,
  PageBreak, Header, Footer, PageNumber, NumberFormat,
  AlignmentType, HeadingLevel, WidthType, BorderStyle, ShadingType,
  TableOfContents,
} = require("docx");
const fs = require("fs");

const BODY_FONT = { ascii: "Calibri", eastAsia: "Calibri" };
const GRAY = "808080";
const BLUE = "1F4E79";
const SIZE_BODY = 22;

// ---------- basic paragraph helpers ----------
function p(text, opts = {}) {
  return new Paragraph({
    spacing: { line: 312, before: opts.before ?? 0, after: opts.after ?? 120 },
    alignment: opts.align ?? AlignmentType.LEFT,
    indent: opts.indent,
    keepNext: opts.keepNext,
    children: [new TextRun({
      text, bold: opts.bold, italics: opts.italics,
      size: opts.size ?? SIZE_BODY, font: BODY_FONT,
      color: opts.color ?? "000000",
    })],
  });
}
// gray template prompt text (the template's own instructions stay visible)
function prompt(text, opts = {}) {
  return p(text, { ...opts, color: GRAY, italics: true });
}
function h1(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_1,
    spacing: { before: 360, after: 200, line: 312 },
    children: [new TextRun({ text, bold: true, size: 28, font: BODY_FONT, color: BLUE })],
  });
}
function h2(text) {
  return new Paragraph({
    heading: HeadingLevel.HEADING_2,
    spacing: { before: 280, after: 160, line: 312 },
    children: [new TextRun({ text, bold: true, size: 24, font: BODY_FONT, color: BLUE })],
  });
}
const CELL_M = { top: 50, bottom: 50, left: 100, right: 100 };
function cellP(text, opts = {}) {
  return new Paragraph({
    spacing: { line: 276 },
    children: [new TextRun({
      text: String(text), bold: opts.bold, italics: opts.italics,
      size: opts.size ?? 20, font: BODY_FONT,
      color: opts.color ?? "000000",
    })],
  });
}
const B1 = { style: BorderStyle.SINGLE, size: 4, color: "000000" };
const B2 = { style: BorderStyle.SINGLE, size: 2, color: "808080" };
function table(headers, rows, widths) {
  return new Table({
    width: { size: 100, type: WidthType.PERCENTAGE },
    borders: { top: B1, bottom: B1, left: B1, right: B1, insideHorizontal: B2, insideVertical: B2 },
    rows: [
      new TableRow({
        tableHeader: true, cantSplit: true,
        children: headers.map((t, i) => new TableCell({
          children: [cellP(t, { bold: true })],
          margins: CELL_M,
          width: widths ? { size: widths[i], type: WidthType.PERCENTAGE } : undefined,
        })),
      }),
      ...rows.map(r => new TableRow({
        cantSplit: true,
        children: r.map((t, i) => new TableCell({
          children: Array.isArray(t) ? t.map(x => cellP(x)) : [cellP(t)],
          margins: CELL_M,
          width: widths ? { size: widths[i], type: WidthType.PERCENTAGE } : undefined,
        })),
      })),
    ],
  });
}
function caption(text) {
  return new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { before: 60, after: 200 },
    children: [new TextRun({ text, italics: true, size: 20, font: BODY_FONT, color: GRAY })],
  });
}
function imgPlaceholder() {
  return new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { before: 200, after: 100 },
    children: [new TextRun({ text: "[Insert screenshot]", italics: true, size: 22, font: BODY_FONT, color: GRAY })],
  });
}
const arrow = (t, opts) => new Paragraph({
  spacing: { line: 312, after: 80 }, indent: { left: 720 },
  children: [new TextRun({ text: "\u00a7 ", bold: true, size: 20, font: BODY_FONT, color: GRAY }),
             new TextRun({ text: t, size: 20, font: BODY_FONT, color: "000000", ...opts })],
});
const bullet = (t) => new Paragraph({
  spacing: { line: 312, after: 60 }, indent: { left: 560 },
  children: [new TextRun({ text: "\u2027 ", bold: true, size: SIZE_BODY, font: BODY_FONT }),
             new TextRun({ text: t, size: SIZE_BODY, font: BODY_FONT })],
});

// =====================================================================
// PART A — GUIDELINES (verbatim from the template, pages 1-3)
// =====================================================================
const partA = [
  new Paragraph({
    spacing: { after: 200, line: 312 },
    children: [new TextRun({ text: "Part A: Project Submission Guidelines", bold: true, size: 28, font: BODY_FONT, color: BLUE })],
  }),
  h1("1. Choose one track"),
  p("Each group chooses ONE track and builds a project that fits under it. You may build the example project or propose your own. If you propose a different project, define its users, menus and business rules before you build."),
  table(["Track", "Example project", "Example AI feature"], [
    ["1  Student Learning & Education", "Smart Quiz & Study Tutor", "Explain incorrect answers."],
    ["2  Campus Life & Student Services", "Campus Services Assistant", "Answer questions about campus services."],
    ["3  Healthcare", "Campus Clinic Appointment & Symptom Helper", "Suggest a relevant clinic department."],
    ["4  Environment & Sustainability", "Carbon & Waste Footprint Tracker", "Suggest ways to reduce a footprint."],
    ["5  Business & Productivity", "Campus Food-Stall Ordering System", "Suggest promotions from sales data."],
    ["6  Creative Content & Media", "Interactive Story Maker", "Write the next paragraph of a story."],
    ["7  Community & Social Impact", "Scam Message Checker", "Explain why a message may be suspicious."],
    ["8  Fintech & Personal Finance", "Student Budget & Expense Tracker", "Suggest savings tips or flag unusual expenses."],
  ], [34, 33, 33]),
  p("", { after: 60 }),
  arrow("AI feature. Your project should include an AI feature that fits your track, like the examples above."),
  new Paragraph({ children: [new PageBreak()] }),

  h1("2. Programming language: Java backend, any frontend"),
  arrow("Backend: Java only. All the program logic (classes, business rules, data storage, file I/O and exceptions) must be written in Java."),
  arrow("Frontend: any tool. You may build the user interface with any language or tool you like, for example Java Swing, JavaFX, HTML/CSS/JavaScript, React or another framework."),
  arrow("Connection. The frontend must use the Java backend for all processing. Explain how the two are connected in your report and video."),
  h1("3. Graphical user interface (GUI) is required"),
  arrow("GUI required. Every project must have a graphical user interface (frontend), built with any tool. A console-only program is not accepted."),
  arrow("Evaluation. A well-designed GUI earns more marks in the hackathon evaluation. What matters most is that every required feature works correctly."),
  new Paragraph({ children: [new PageBreak()] }),

  h1("4. Mandatory coding restrictions (Java backend)"),
  arrow("No Java Collections. ArrayList, LinkedList, HashMap or any other class from the Java Collections Framework (java.util.*) must NOT be used to store objects."),
  arrow("Plain arrays only. Use plain Java arrays (e.g. Student[], Course[], Product[]) with a separate integer counter variable that tracks how many elements are stored."),
  arrow("Inheritance and polymorphism. Use at least one inheritance hierarchy (e.g. an abstract parent class with subclasses that override its methods)."),
  arrow("Custom exceptions. Design your own custom exception classes for the invalid situations in your project, and throw and catch them correctly."),
  arrow("File I/O. All data must be saved to text files and reloaded correctly when the program restarts."),
  arrow("Clear design. Define your project's users, menus/screens and business rules, and make sure every feature you planned works."),
  p("", { after: 120 }),
  h1("5. What to submit"),
  table(["#", "Item", "Details"], [
    ["1", "Source code", "The complete project (Java backend and frontend), compressed as one .zip file, including all source files and the data .txt files, with short instructions on how to run it."],
    ["2", "Project report", "This template, filled in and submitted as .docx or .pdf."],
    ["3", "Video presentation", "A recorded video that explains the work in detail (see section 6)."],
  ], [6, 22, 72]),
  p("", { after: 60 }),
  p("File naming: GroupNo_TrackNo_ProjectName (e.g. G05_T8_BudgetTracker.zip)."),
  h1("6. Video requirements"),
  p("The video must explain the work in detail and show that the program works. It must cover:"),
  arrow("Introduction: group members, chosen track, project and its purpose."),
  arrow("Code explanation: walk through the main Java backend classes, the inheritance hierarchy, how arrays and counters replace ArrayList, the custom exceptions and the file I/O."),
  arrow("Implementation: explain how the key methods, business rules and the AI feature were implemented, and how the frontend connects to the Java backend."),
  arrow("Live demonstration: run the program and show the GUI and every main feature working."),
  arrow("Results: show the output files being created, and show that data reloads after restarting the program."),
  arrow("Error handling: enter invalid input on purpose and show each custom exception being caught."),
  arrow("Contribution: every group member should present and explain the part they worked on."),
  p("", { after: 60 }),
  table(["Video setting", "Requirement"], [
    ["Length", "5 to 7 minutes"],
    ["Format / platform", "[e.g. MP4 upload, or YouTube / Google Drive link (unlisted, access open)]"],
  ], [25, 75]),
];

// =====================================================================
// COVER PAGE (page 4 of the template)
// =====================================================================
const cover = [
  new Paragraph({ spacing: { before: 1600 }, children: [] }),
  new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { after: 40 },
    children: [new TextRun({ text: "UNIVERSITI MALAYA", bold: true, size: 36, font: BODY_FONT })],
  }),
  new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { after: 40 },
    children: [new TextRun({ text: "Faculty of Computer Science and Information Technology", size: 24, font: BODY_FONT })],
  }),
  new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { after: 400 },
    children: [new TextRun({ text: "Fundamentals of Programming (FOP)", size: 24, font: BODY_FONT })],
  }),
  new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { after: 200 },
    children: [new TextRun({ text: "PROJECT REPORT", bold: true, size: 32, font: BODY_FONT })],
  }),
  new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { after: 600 },
    children: [new TextRun({ text: "ScamShield", bold: true, size: 28, font: BODY_FONT, color: BLUE })],
  }),
  table(["Field", "Value"], [
    ["Track", "Track 7: Community & Social Impact"],
    ["Group name / number", "[Group name]"],
    ["Lecturer", "[Lecturer name]"],
    ["Backend", "Java"],
    ["Frontend tool", "HTML / CSS / JavaScript"],
    ["Submission date", "[DD/MM/YYYY]"],
    ["Video link", "[Paste link here]"],
  ], [35, 65]),
  new Paragraph({ spacing: { before: 400 }, children: [] }),
  table(["No.", "Full Name", "Matric No.", "Role"], [
    ["1", "[Name]", "[Matric No.]", "Leader"],
    ["2", "[Name]", "[Matric No.]", "Member"],
    ["3", "[Name]", "[Matric No.]", "Member"],
    ["4", "[Name]", "[Matric No.]", "Member"],
  ], [8, 40, 27, 25]),
];

// =====================================================================
// TOC (page 5)
// =====================================================================
const tocSection = [
  new Paragraph({
    heading: HeadingLevel.HEADING_1,
    spacing: { before: 0, after: 200 },
    children: [new TextRun({ text: "Table of Contents", bold: true, size: 28, font: BODY_FONT, color: BLUE })],
  }),
  new TableOfContents("Table of Contents", { hyperlink: true, headingStyleRange: "1-2" }),
  new Paragraph({
    spacing: { before: 200 },
    children: [new TextRun({
      text: "Right-click the table of contents and choose Update Field after you finish writing.",
      italics: true, size: 20, font: BODY_FONT, color: GRAY })],
  }),
  new Paragraph({ children: [new PageBreak()] }),
];

// =====================================================================
// SECTION 1 — INTRODUCTION
// =====================================================================
const s1 = [
  h1("1. Introduction"),
  h2("1.1 Project Overview"),
  prompt("Describe the system you built, the domain and who will use it (about one paragraph)."),
  p("ScamShield is a Malaysia-first financial safety platform that helps people protect themselves from scams. The domain is consumer fraud prevention: the system detects suspicious digital content (SMS and chat messages, URLs, and screenshots via OCR), maintains a community-built intelligence database of known scam phone numbers, bank accounts and websites, and guides users through emergency response if they have already interacted with a scam. Detection uses a hybrid model \u2014 deterministic rule-based analysis in Java (urgency language, credential requests, lookalike domains, shortened links) combined with AI-generated explanations \u2014 so a risk verdict is always produced even when the AI service or the internet is unavailable. Its users are members of the public, who check suspicious messages, search scam intelligence, submit reports and use emergency mode, and administrators, who review submitted reports and approve which evidence-backed relationships become public intelligence. Typical users are ordinary Malaysians who receive a suspicious SMS and want to know whether it is safe before they act \u2014 the moments when they are most vulnerable."),
  h2("1.2 Objectives"),
  prompt("List 3 to 5 objectives of the system."),
  bullet("Detect scams before victims act: users paste a suspicious message, link or screenshot and receive an immediate risk assessment (LOW / MEDIUM / HIGH with a 0\u2013100 score), the warning signs found, and recommended actions."),
  bullet("Build a trusted, community-sourced scam intelligence database: collect public reports, verify them through administrator review, and expose only approved intelligence with masked identifiers."),
  bullet("Reveal connections between scam entities: map evidence-backed relationships (for example, a phone number linked to a bank account through the same scam operation) so users investigating one identifier can see the wider network."),
  bullet("Guide victims through the critical minutes after exposure: an AI-assisted Emergency Mode classifies urgency (CRITICAL / HIGH / CAUTION), delivers a concrete 8-step action checklist referencing official channels and NSRC 997, and keeps a local incident history \u2014 working even without AI via predefined instructions."),
  h2("1.3 Scope and User Roles"),
  prompt("Describe each type of user (e.g. Student / Admin) and what each can do, and list the main business rules of your system."),
  p("Public user (general public). Anyone using ScamShield without an account \u2014 the primary user. They can:", { bold: true, after: 60 }),
  bullet("Check suspicious text messages, URLs and screenshots (OCR) and receive a risk verdict with warning signs and recommended actions."),
  bullet("Search the scam intelligence database by keyword and view approved entities with masked identifiers and evidence strength."),
  bullet("Submit scam reports with up to five entities (phone number, bank account or website) and evidence descriptions, which enter the moderation queue as PENDING."),
  bullet("Activate Emergency Mode: answer four triage questions, receive urgency-classified guidance and an 8-step action checklist, tick off checklist items, and review or delete their local incident history."),
  p("Administrator (moderator). Authenticates with credentials stored as a salted SHA-256 hash in config.txt. After a server-validated session, they can view the pending-reports queue with duplicate flags; approve a report, optionally creating only the entity connections the evidence supports; reject a report, which removes its connections from public intelligence; and view moderation statistics (entity type \u00d7 report status matrix).", { bold: true, before: 120 }),
  p("Main business rules:", { bold: true, before: 160, after: 60 }),
  ...[
    "Reports start PENDING and require administrator approval before becoming public intelligence; pending and rejected reports are excluded from all public counts and searches.",
    "Only evidence-supported connections are created: the administrator explicitly selects entity pairs, both entities must belong to the report, and entities cannot connect to themselves. Rejecting a report removes its connections.",
    "Duplicates are flagged, never auto-rejected: a new report matching an existing report\u2019s description and sharing an entity is flagged POSSIBLE for administrator comparison.",
    "Public results show masked identifiers only: phone numbers and bank accounts appear as ****6789-style masks; raw identifiers stay internal.",
    "Evidence strength derives from distinct approved reports: 1 = LOW, 2\u20133 = MEDIUM, 4 or more = HIGH. Duplicates and non-approved reports do not count.",
    "Risk scores are deterministic and Java-computed; the AI supplies explanations only. Every feature works on rule-based fallback when the AI is unavailable.",
    "Entity registration is type-aware and deduplicated: identifiers are normalised (phones to local digit form, websites to bare lowercase domains) so the same entity reported in different formats is stored once.",
    "Urgency classification is deterministic and highest-priority: money transferred or credentials shared \u2192 CRITICAL; link clicked or app installed \u2192 HIGH; no interaction \u2192 CAUTION.",
    "Safety-first URL handling: ScamShield never visits submitted URLs or follows redirects; shortened links carry an extra warning that their destination is hidden.",
    "Every AI reply shown to a user is logged to ai_log.txt, and all data changes persist immediately to text files so nothing is lost on restart.",
  ].map(r => bullet(r)),
];

// =====================================================================
// SECTION 2 — SYSTEM DESIGN
// =====================================================================
const s2 = [
  h1("2. System Design"),
  h2("2.1 Class Diagram"),
  prompt("Insert your UML class diagram here (image). Show classes, fields, methods and inheritance arrows."),
  imgPlaceholder(),
  caption("Class diagram: 26 classes across 6 packages (model, service, storage, ai, api, ui), with the Entity inheritance arrows (Entity \u2192 PhoneEntity / BankEntity / WebsiteEntity)."),
  h2("2.2 Class Descriptions"),
  prompt("Describe each class. Add rows as needed."),
  table(["Class Name", "Type", "Purpose / Responsibility"], [
    ["Main", "Entry point", "Loads configuration and data once, wires the shared FileManager into every service, starts the HTTP server and the console menu from one launch, and stops the server on exit."],
    ["Entity", "Abstract", "Parent of all scam intelligence entries. Holds entityId, identifier and status; declares four abstract methods (getNormalisedIdentifier, validateIdentifier, getDisplayIdentifier, getEntityType) that subclasses override. Overrides equals() and toString()."],
    ["PhoneEntity", "Subclass of Entity", "Suspicious phone number. Normalises Malaysian formats (+60 to local 0 form), validates 10\u201312 digits, masks all but the last four digits for public display."],
    ["BankEntity", "Subclass of Entity", "Suspicious bank account. Normalises to pure digits, validates 9\u201316 digits, masks all but the last four for public display."],
    ["WebsiteEntity", "Subclass of Entity", "Suspicious website. Normalises URLs to lowercase bare domains (strips scheme, www., path, query), validates domain structure."],
    ["ScamReport", "Concrete class", "A public scam report. Fixed arrays for up to 5 entity ids and 3 evidence paths with separate counters; copy constructor; serialisation helpers for persistence."],
    ["Connection", "Concrete class", "An evidence-backed relationship between two entities, referencing its supporting report. Order-insensitive pair matching."],
    ["RiskAssessment", "Concrete class", "A detection result: risk level, 0\u2013100 score, explanation, indicators, recommended actions. Session-only; deep-copying copy constructor."],
    ["Incident", "Concrete class", "An emergency-mode record: fixed arrays for 4 triage answers and 8 checklist statuses, with bounds-checked updates and serialisation helpers."],
    ["ScamDetector", "Service class", "Analyses text, URLs and screenshots. Weighted keyword rules (English and Bahasa Melayu), URL checks (shortened, brand-lookalike), approved-intelligence matching. Computes the deterministic risk score; the AI only supplies explanations."],
    ["ConnectionMapper", "Service class", "Public intelligence search: exact search (overloaded with a type filter), partial keyword search, connection retrieval, evidence-strength calculation. Contains bubble sort (by entity id) and binary search (by id)."],
    ["ReportManager", "Service class", "Report submission: validation, entity registration with normalisation and dedup, duplicate flagging (labelled-loop scan), id generation (R001 / E001 / C001), pending-report retrieval."],
    ["EmergencyManager", "Service class", "Emergency triage: starts incidents, classifies urgency deterministically, generates guidance (predefined instructions + 8-step checklist + AI companion with fallback), manages incident history."],
    ["AdminManager", "Service class", "Admin authentication (salted SHA-256 vs config), Random-generated session tokens with server-side validation, report moderation (evidence-supported connections only), statistics as a 3\u00d73 matrix."],
    ["FileManager", "Storage class", "The data owner. Five plain arrays with separate counters. Loads/saves four text files with pipe-escape parsing; safe saves via temp file and rename; ai_log.txt append mode; binary session cache; insertion and shift-left deletion. All methods synchronized."],
    ["ConfigManager", "Storage class", "Reads config.txt with BufferedReader: API endpoint/key/model, server port, admin credentials. Missing files keep safe defaults for rule-based fallback."],
    ["AIHelper", "AI gateway class", "The single gateway for every AI request: builds chat JSON, sends via HttpURLConnection with timeouts and Bearer authorisation, reads and extracts the reply; askAndLog() appends user-visible replies to ai_log.txt. All failures throw AIServiceException."],
    ["JsonHelper", "Utility class (static)", "Manual JSON construction and parsing using only String methods \u2014 no external libraries. Handles string/int/boolean fields, string arrays, nested objects via brace matching, full escape round-tripping."],
    ["ApiServer", "API class", "HTTP server lifecycle: binds the built-in HttpServer to 127.0.0.1 only, thread pool, route registration, frontend file serving with canonical-path traversal protection."],
    ["RequestHandler", "API class (implements HttpHandler)", "Routes all 14 REST endpoints, parses request bodies with manual JSON, enforces admin session cookies server-side, returns the consistent {success, message, \u2026} contract with proper status codes."],
    ["ConsoleMenu", "UI class", "The required Scanner text menu: do-while main and submenus, printf-formatted tables, full workflows for all six features including admin moderation. Robust input handling (invalid input re-displays; closed input exits cleanly)."],
  ], [16, 17, 67]),
  h2("2.3 Inheritance and Polymorphism"),
  prompt("Explain the inheritance hierarchy and which methods are overridden, and how each behaves differently in each subclass."),
  p("ScamShield\u2019s inheritance hierarchy centres on one abstract parent class, Entity, which represents any entry in the scam intelligence database. Three concrete subclasses extend it \u2014 PhoneEntity, BankEntity and WebsiteEntity \u2014 one for each type of suspicious entity the system tracks. Entity declares the state shared by all entities (entityId, identifier, status) together with four abstract methods that every subclass must implement. The subclasses are stored and processed polymorphically through a single plain array, Entity[], owned by FileManager; no code that iterates over entities performs type checks."),
  p("Each subclass overrides the four abstract methods with behaviour specific to its identifier type:", { after: 60 }),
  table(["Overridden method", "PhoneEntity", "BankEntity", "WebsiteEntity"], [
    ["getNormalisedIdentifier()", "+6012-345 6789 \u2192 0123456789 (strips separators, converts +60 to local form)", "1234-5678-9012 \u2192 123456789012 (pure digits)", "https://www.Fake-Bank.com/login \u2192 fake-bank.com (lowercase bare domain)"],
    ["validateIdentifier()", "Valid if 10\u201312 digits (Malaysian mobile format)", "Valid if 9\u201316 digits (bank account range)", "Valid if a well-formed domain: two or more dot-separated labels, letters/digits/hyphens only"],
    ["getDisplayIdentifier()", "****6789 (masks all but the last four digits)", "******9012 (masks all but the last four digits)", "Full domain unmasked \u2014 a domain is not personal data and is only useful when shown in full"],
    ["getEntityType()", "\u201cPHONE\u201d", "\u201cBANK\u201d", "\u201cWEBSITE\u201d"],
  ], [22, 26, 24, 28]),
  p("The differing implementations power two business rules. First, entity deduplication: ReportManager.registerEntity() compares normalised identifiers before creating a new entity, so +6012-345 6789 and 0123456789 resolve to one record and evidence is counted correctly. Second, privacy: ConnectionMapper.getPublicDescription() builds every public search result through getDisplayIdentifier(), so public output can never leak a raw phone number or bank account. Methods identical across types \u2014 equals(), toString(), and the shared getters and setters \u2014 are defined once in Entity and inherited; equals() combines getClass() with identifier equality so a phone number and a bank account with identical digits are never equal.", { before: 120 }),
  h2("2.4 Data Files"),
  prompt("List each .txt file the system uses and show its line format with one example line."),
  table(["File Name", "Format", "Example Line"], [
    ["entities.txt", "entityId | entityType | identifier | status", "E001|PHONE|0123456789|APPROVED"],
    ["reports.txt", "reportId | submissionDate | status | description | evidenceDescription | entityIds | duplicateFlag | evidencePaths", "R001|2026-11-28T14:30:00|APPROVED|Suspicious banking SMS|Asked for TAC code|E001;E002|NONE|"],
    ["connections.txt", "connectionId | entityId1 | entityId2 | reportId | status | dateCreated", "C001|E001|E002|R001|APPROVED|2026-11-28"],
    ["incidents.txt", "incidentId | incidentDate | urgencyLevel | answers | actionsTaken | incidentSummary", "I001|2026-11-28T16:00:00|CRITICAL|YES;NO;NO;NO|DONE;PENDING;\u2026|CRITICAL incident - 1/8 checklist actions done"],
    ["ai_log.txt (append-only)", "timestamp | feature | response", "2026-11-28T14:31:00|SCAM_DETECTION|This message uses urgency tactics."],
  ], [17, 45, 38]),
  p("All data files live in data/ with one record per line, fields separated by | and array fields joined with ;. Free-text fields use a backslash escape scheme (\\\\ = literal backslash, \\| = literal pipe, \\n = newline) so descriptions containing delimiters round-trip safely; a custom parser reverses the escapes on load. A sixth file, assessments.dat, is a binary session cache for transient risk assessments, and config.txt (excluded from the repository) holds the API key and admin credentials.", { before: 120 }),
];

// =====================================================================
// SECTION 3 — IMPLEMENTATION DETAILS
// =====================================================================
function codeBlock(lines) {
  return lines.map(line => new Paragraph({
    spacing: { line: 240, after: 0 },
    shading: { type: ShadingType.CLEAR, fill: "F5F5F5" },
    indent: { left: 360 },
    children: [new TextRun({ text: line, size: 18, font: { ascii: "Consolas", eastAsia: "Consolas" } })],
  }));
}
const s3 = [
  h1("3. Implementation Details"),
  h2("3.1 Use of Arrays (No Collections)"),
  prompt("Explain how plain arrays with counter variables are used to store objects. Include a short code snippet (e.g. adding and removing an element)."),
  p("All object storage uses plain Java arrays with a separate int counter per array, owned by FileManager. The Java Collections Framework is not used anywhere in the backend \u2014 a source-code search for ArrayList, LinkedList and HashMap returns zero results. Adding an element inserts at the counter position; deleting shifts later elements left so the array never contains gaps:"),
  ...codeBlock([
    "private Entity[] entities = new Entity[500];",
    "private int entityCount = 0;",
    "",
    "public synchronized boolean addEntity(Entity entity) {",
    "    if (entity == null || entityCount >= entities.length) return false;",
    "    entities[entityCount] = entity;   // insert at counter position",
    "    entityCount++;",
    "    return true;",
    "}",
    "",
    "public synchronized boolean deleteIncident(String incidentId) {",
    "    for (int i = 0; i < incidentCount; i++) {",
    "        if (incidents[i].getIncidentId().equals(incidentId)) {",
    "            for (int j = i; j < incidentCount - 1; j++)",
    "                incidents[j] = incidents[j + 1];   // shift left",
    "            incidents[incidentCount - 1] = null;",
    "            incidentCount--;",
    "            return true;",
    "        }",
    "    }",
    "    return false;",
    "}",
  ]),
  p("Loops iterate to the counter (not array.length) so unused slots are never processed. The five arrays are Entity[500], ScamReport[1000], Connection[2000], Incident[500] and RiskAssessment[1000]; even the HTTP layer\u2019s query parsing and pair parsing use plain arrays with counters rather than collections.", { before: 120 }),
  h2("3.2 Key Methods and Business Rules"),
  prompt("For each important method, explain what it does and how it enforces the project's rules. Include short code snippets."),
  table(["Method", "Explanation"], [
    ["ScamDetector.calculateRiskScore(int ruleScore, int intelligenceScore)", "Computes the deterministic 0\u2013100 risk score: the rule score scaled to 60 points (integer cast of ruleScore \u00d7 1.5) plus up to 40 for an approved-intelligence match. Java alone decides the score; the AI never contributes to the number. Level boundaries: 0\u201330 LOW, 31\u201360 MEDIUM, 61\u2013100 HIGH (determineRiskLevel)."],
    ["ReportManager.registerEntity(String type, String identifier)", "Creates the correct Entity subclass, validates the format (throwing InvalidInputException on failure), normalises the identifier to its canonical form, and reuses an existing entity with the same normalised identifier \u2014 enforcing the deduplication rule so one scammer is one record regardless of input format."],
    ["ReportManager.checkDuplicate(ScamReport)", "Labelled-loop scan (duplicateCheck: with break duplicateCheck) comparing an incoming report against stored reports: a match requires an equal description (case-insensitive) and at least one shared entity. Matches only flag the report POSSIBLE \u2014 never auto-reject."],
    ["AdminManager.approveReport(String session, String reportId, String[][] pairs)", "Enforces the evidence rule: every pair must reference two different entities that both appear in the report (self-pairs and foreign entities are rejected), and a valid admin session is required (AuthenticationException otherwise). Only then are connections created, the report set APPROVED, and its entities approved."],
    ["AdminManager.authenticate(String username, String password)", "Validates credentials against the salted SHA-256 hash from config.txt and issues a 32-character random session token (java.util.Random). All protected endpoints revalidate the token server-side, so hiding the admin UI in the frontend alone grants nothing."],
    ["EmergencyManager.determineUrgency(String[] answers)", "Deterministic triage: money transferred or credentials shared \u2192 CRITICAL; link clicked or app installed \u2192 HIGH; otherwise CAUTION. Highest urgency wins when multiple conditions apply; Java decides this, not the AI."],
    ["ConnectionMapper.searchEntity(String) and searchEntity(String, String)", "Overloaded pair demonstrating method overloading: exact search normalises the query per entity type so +6012-345 6789 finds the stored 0123456789; the two-argument variant restricts the search to one entity type."],
    ["ConnectionMapper.findEntityById(String) and bubbleSortEntitiesById()", "Binary search by entity id over a bubble-sorted copy of the entity array (sorted by id, with early exit when a pass makes no swaps) \u2014 the sorted-array precondition required by binary search."],
    ["FileManager save and load methods", "Every save writes to a .tmp file and replaces the original only after success, so an interrupted save never destroys records. Loads use hasNextLine() sentinel loops and skip corrupted lines with a warning rather than crashing."],
  ], [34, 66]),
  h2("3.3 Custom Exception Handling"),
  prompt("Custom exceptions are listed below with the conditions that throw them and where each is handled."),
  table(["Exception", "When It Is Thrown", "Where It Is Caught / Handled"], [
    ["AIServiceException", "Any AI failure: service unconfigured, unreachable endpoint, timeout, HTTP error status, or a malformed/unrecognised response.", "ScamDetector (detection falls back to a rule-based explanation) and EmergencyManager (falls back to the predefined checklist with a clear note); the application never crashes \u2014 the mandated AI fallback."],
    ["InvalidInputException", "Invalid user input: empty detection text, malformed URL, invalid phone/bank/website identifier, report description under 10 characters, missing entities, wrong number of triage answers.", "ConsoleMenu (shows the message and re-displays the menu), RequestHandler (returns HTTP 400 with the message in JSON), ReportManager (skips invalid entities during report submission)."],
    ["ReportNotFoundException", "A requested report id does not exist (findReport).", "ConsoleMenu admin flows and RequestHandler (returns HTTP 404)."],
    ["StorageException", "File read/write failure or a full array: unreadable data file, failed save, report storage at capacity. Carries the underlying IOException as its cause.", "ConsoleMenu and RequestHandler (reported to the user; the application continues), Main startup (clean failure with a message instead of a crash)."],
    ["AuthenticationException", "Failed admin login (wrong or unconfigured credentials) or a protected operation attempted without a valid session.", "ConsoleMenu (login-failed message), RequestHandler (returns HTTP 401 for protected endpoints), AdminManager internal session checks."],
  ], [20, 40, 40]),
  p("All five are checked custom exception classes defined in the scamshield.model package. The design rule is that every important failure is handled without terminating the application: the menu re-displays, the API returns a structured error, and AI-dependent features degrade to rule-based behaviour.", { before: 120 }),
  h2("3.4 File Input and Output"),
  prompt("Explain how data is saved to and loaded from files, and how the program restores its state on restart."),
  p("Persistence is handled entirely by FileManager. On startup, loadAllData() reads the four data files (entities, reports, connections, incidents) using Scanner with hasNextLine() sentinel loops; a missing file means a first launch and yields an empty data set, while a corrupted line is skipped with a console warning. Configuration is read by ConfigManager using BufferedReader.readLine()."),
  p("Every data change saves immediately: a new report, entity or connection triggers the corresponding save method, and each save writes the full array to a temporary file first and replaces the original only after the write succeeds \u2014 an interrupted save can never destroy existing records. AI replies shown to users are appended to ai_log.txt in append mode, so the log is never rewritten. Transient risk assessments are cached in a binary file (assessments.dat) via ObjectOutputStream with writeUTF/writeInt and an EOFException-guarded read, demonstrating the binary-file technique. On restart, the same load methods restore the exact state that was saved, which was verified in testing by comparing every field after a full save/reload round trip."),
  h2("3.5 Frontend and Connection to the Backend"),
  prompt("Name the frontend tool you used, describe the main screens and how the user navigates the system, and explain how the frontend connects to the Java backend."),
  p("The frontend is plain HTML, CSS and JavaScript (no framework, no build step): a single-page application with hash-based routing across six views \u2014 Overview (live community statistics), Check a message (text/link detection with a colour-coded verdict), Look it up (intelligence search with masked identifiers), Report a scam (inline entity entry), Emergency mode (triage, guidance, checklist, incident history) and the Admin review desk (login, pending queue, evidence-supported connection editor)."),
  p("The frontend performs no business logic; it only renders and calls the Java backend. The connection is HTTP: the Java backend runs a built-in HTTP server (com.sun.net.httpserver, bound to 127.0.0.1) started by Main in the same process as the console menu, exposing 14 REST endpoints under /api/*. The frontend\u2019s app.js uses fetch() to call these endpoints and receives a consistent JSON contract ({success, message, \u2026}) built by the manual JsonHelper. The same server also serves the frontend files themselves, so one launch of Main provides both the console menu and the GUI at http://127.0.0.1:8080/. Admin protection is enforced server-side: the session token is an HttpOnly cookie validated by Java on every protected request, so the frontend cannot grant access by itself. All processing \u2014 validation, scoring, moderation, persistence \u2014 happens in Java. Screenshots of the screens are in Section 4."),
  h2("3.6 AI Feature"),
  prompt("Describe your AI feature: what it does, how the program uses it, and an example input and output."),
  p("ScamShield\u2019s AI feature fits Track 7 (Scam Message Checker): the AI explains why a message may be suspicious. Every AI request routes through one helper class, AIHelper, whose String ask(String prompt) method reads the endpoint, key and model from config.txt, builds the chat request JSON manually, sends it with HttpURLConnection (with timeouts and a Bearer authorisation header), reads the reply and returns it as text. JSON is built and parsed exclusively with String methods (indexOf, substring, charAt, replace) in JsonHelper \u2014 no external libraries. askAndLog() additionally appends every user-visible reply to ai_log.txt."),
  p("The AI is used in scam detection (a contextual explanation of the verdict, while Java computes the risk score deterministically, so the verdict never depends on the AI) and in the AI Response Companion in emergency mode (three specific next steps, with a strict prompt forbidding invented phone numbers or URLs). The AI never decides scores or urgency. When the key is missing or the service is unreachable, AIHelper throws AIServiceException; callers catch it and fall back to rule-based explanations and the predefined emergency checklist, with a clear message to the user."),
  p("Example \u2014 input to POST /api/detect:", { after: 60 }),
  ...codeBlock(['{ "type": "TEXT", "content": "URGENT! Your account will be suspended. Send the OTP." }']),
  p("Output (rule-based mode; with AI configured, the explanation carries the AI\u2019s contextual reply):", { after: 60, before: 120 }),
  ...codeBlock([
    '{ "success": true, "riskLevel": "HIGH", "riskScore": 75,',
    '  "explanation": "This message shows 2 warning sign(s): Urgency or',
    '  pressure language; Requests credentials or OTP.",',
    '  "indicators": ["Urgency or pressure language",',
    '                 "Requests credentials or OTP"],',
    '  "recommendations": "Do not click links or share codes\u2026" }',
  ]),
];

// =====================================================================
// SECTION 4 — SCREENSHOTS
// =====================================================================
const s4 = [
  h1("4. Screenshots of Output"),
  prompt("Add one screenshot per feature, each with a short caption. Include the main screen, every main feature, error messages from custom exceptions, generated output files, and data reloading after restart."),
  imgPlaceholder(), caption("Figure 1: Main screen \u2014 Overview page with live community statistics"),
  imgPlaceholder(), caption("Figure 2: Scam detection \u2014 HIGH-risk verdict with indicators and recommended actions"),
  imgPlaceholder(), caption("Figure 3: Look it up \u2014 intelligence search result with masked identifier and connection"),
  imgPlaceholder(), caption("Figure 4: Report a scam \u2014 submission confirmation (report id, PENDING status)"),
  imgPlaceholder(), caption("Figure 5: Emergency mode \u2014 CRITICAL guidance with the 8-step checklist"),
  imgPlaceholder(), caption("Figure 6: Admin review desk \u2014 pending-reports queue"),
  imgPlaceholder(), caption("Figure 7: Admin approval \u2014 connection pair editor and approved result"),
  imgPlaceholder(), caption("Figure 8: Error handling \u2014 invalid input rejected (custom exception message)"),
  imgPlaceholder(), caption("Figure 9: Generated output files \u2014 the data/ folder with all five text files"),
  imgPlaceholder(), caption("Figure 10: Data reloading \u2014 the same records visible after restarting the application"),
];

// =====================================================================
// SECTION 5 — CHECKLIST
// =====================================================================
const s5 = [
  h1("5. Requirements Checklist"),
  prompt("Show where each requirement is demonstrated in your project."),
  table(["#", "Requirement", "Done?", "Evidence (Figure / section)"], [
    ["1", "Backend written in Java", "Yes", "All 26 classes in src/; entire logic \u2014 rules, storage, exceptions, AI, HTTP \u2014 in Java (Sections 2.2, 3)"],
    ["2", "GUI frontend connected to the backend", "Yes", "HTML/CSS/JS frontend served by the Java HTTP server; all processing via /api/* endpoints (Section 3.5, Figures 1\u20137)"],
    ["3", "Plain arrays with counters (no Collections)", "Yes", "Five arrays with separate counters in FileManager; zero Collections Framework usage (Section 3.1)"],
    ["4", "Inheritance and polymorphism", "Yes", "Abstract Entity with three subclasses overriding four methods (Section 2.3)"],
    ["5", "Custom exceptions thrown and caught", "Yes", "Five exception classes thrown in services, caught in menu/API with graceful handling (Section 3.3, Figure 8)"],
    ["6", "Data saved to and reloaded from files", "Yes", "Five .txt files with documented formats; verified round-trip and restart reload (Sections 2.4, 3.4, Figures 9\u201310)"],
    ["7", "AI feature", "Yes", "AIHelper gateway with HttpURLConnection and manual JSON; detection explanations and emergency companion; full fallback (Section 3.6)"],
    ["8", "All planned features working", "Yes", "Detection, search, reporting, moderation, emergency mode, console menu and web GUI all demonstrated (Figures 1\u201310)"],
  ], [5, 33, 8, 54]),
];

// =====================================================================
// SECTION 6 — CHALLENGES
// =====================================================================
const s6 = [
  h1("6. Challenges Faced"),
  prompt("Describe the main problems you faced (technical or teamwork) and how you solved them."),
  table(["Challenge", "How It Was Solved"], [
    ["Manual JSON parsing without libraries: the first implementation corrupted strings containing escaped quotes and double-encoded nested objects, because a naive split on commas and quotes cannot tell a delimiter from an escaped character.", "Rewrote the parser as a character-by-character scanner with an in-quotes state and backslash-escape awareness, added brace-matched extraction for nested objects, and built a test suite with hostile strings (quotes, backslashes, newlines) that must round-trip exactly \u2014 all cases now pass."],
    ["Entity duplication across input formats: +6012-345 6789 and 0123456789 originally created two separate entities, double-counting evidence.", "Moved type-specific normalisation into the Entity subclasses themselves (getNormalisedIdentifier()), store one canonical form, and compare normalised values before creating any new entity \u2014 the same scammer is now always one record."],
    ["Entity approval status was lost on restart: entities.txt did not persist the APPROVED status, so approved intelligence silently reverted to PENDING.", "Extended the record format with a status field (with backward-compatible loading) and added a persistence test that reloads all data after every workflow and compares every field."],
    ["Keeping the risk score meaningful: the first scoring formula put a full scam message at 70 and single-indicator messages at LOW regardless of severity.", "Recalibrated the hybrid formula \u2014 rule weights scaled to 60 points plus up to 40 for an approved-intelligence match \u2014 and validated against a test set: classic scam SMS \u2192 HIGH 100, lookalike URL \u2192 HIGH 77, single weak indicator \u2192 LOW."],
    ["Accidental use of Java Collections in the HTTP layer: ArrayList and HashMap had crept into query parsing and connection-pair parsing.", "Rewrote all three uses as plain arrays with counters (parallel key/value arrays, growable pair array), then added a source-wide check for Collections usage to the final audit \u2014 it now returns zero."],
    ["Concurrent access between the console menu and HTTP requests sharing the same in-memory arrays.", "Made every FileManager method that touches shared state synchronized, so the console thread and the HTTP server\u2019s worker threads can never corrupt the arrays mid-operation."],
  ], [50, 50]),
];

// =====================================================================
// SECTION 7 — CONCLUSION
// =====================================================================
const s7 = [
  h1("7. Conclusion"),
  prompt("Summarise what the system achieves, what you learned, and possible future improvements."),
  p("ScamShield delivers a complete, working scam-detection platform: hybrid message, URL and screenshot analysis with deterministic risk scoring; a community intelligence database with administrator-verified, masked public results and evidence-backed entity connections; a full reporting and moderation workflow; and an emergency mode whose guidance works with or without AI. All of it is backed by a Java-only backend of 26 classes that stores every record in documented text files and reloads it correctly on restart, exposes its processing through a 14-endpoint HTTP API, and offers both the required Scanner console menu and a browser GUI from a single launch."),
  p("The project demonstrates every core technique from the Week 1\u201310 syllabus in real code rather than token examples \u2014 plain arrays with counters instead of collections, an inheritance hierarchy with genuinely differing behaviour per subclass, five custom exceptions caught at the right boundaries, and text and binary file I/O with safe-save semantics. Building it reinforced several practical lessons: parse hostile input character by character rather than with naive splits; persist state you expect to survive; test with deliberately malformed input; and design fallbacks first, so no feature depends on an external service being available."),
  p("Future improvements could include real integration with national reporting channels, multi-language detection beyond English and Bahasa Melayu, an interactive visual graph for the connection map, upgrading password hashing to a deliberately slow, salted algorithm, and a public deployment with HTTPS."),
];

// =====================================================================
// SECTION 8 — CONTRIBUTION
// =====================================================================
const s8 = [
  h1("8. Individual Contribution"),
  table(["Member Name", "Matric No.", "Tasks / Classes Completed"], [
    ["[Name]", "[Matric No.]", "[e.g. Model layer: Entity hierarchy and data classes; report drafting]"],
    ["[Name]", "[Matric No.]", "[e.g. Service layer: detection and connection mapping; testing]"],
    ["[Name]", "[Matric No.]", "[e.g. Storage and file formats; console menu]"],
    ["[Name]", "[Matric No.]", "[e.g. Frontend and API integration; video recording]"],
  ], [25, 20, 55]),
];

// =====================================================================
// SECTION 9 — REFERENCES
// =====================================================================
const refs = [
  "Oracle. (n.d.). Class HttpServer. Java SE Documentation. https://docs.oracle.com/en/java/javase/17/docs/jdk.httpserver/com/sun/net/httpserver/HttpServer.html",
  "Oracle. (n.d.). Class HttpURLConnection. Java SE Documentation. https://docs.oracle.com/en/java/javase/17/docs/api/java.net.HttpURLConnection.html",
  "Oracle. (n.d.). Lesson: Basic I/O. The Java Tutorials. https://docs.oracle.com/javase/tutorial/essential/io/",
  "W3C. (2023). WAI-ARIA Authoring Practices Guide. https://www.w3.org/WAI/ARIA/apg/patterns/",
  "MDN Web Docs. (2024). Using the Fetch API. https://developer.mozilla.org/en-US/docs/Web/API/Fetch_API/Using_Fetch",
  "OWASP. (2024). Path Traversal. OWASP Cheat Sheet Series. https://cheatsheetseries.owasp.org/cheatsheets/Path_Traversal_Cheat_Sheet.html",
  "Tesseract Open Source OCR Engine. (2024). https://github.com/tesseract-ocr/tesseract",
];
const s9 = [
  h1("9. References"),
  prompt("List every source you used (books, websites, documentation, tutorials) in APA style."),
  ...refs.map((r, i) => new Paragraph({
    spacing: { line: 312, after: 100 },
    indent: { left: 360, hanging: 360 },
    children: [new TextRun({ text: "[" + (i + 1) + "] " + r, size: SIZE_BODY, font: BODY_FONT })],
  })),
];

// =====================================================================
// DOCUMENT
// =====================================================================
const pageFooter = new Footer({
  children: [new Paragraph({
    alignment: AlignmentType.CENTER,
    children: [new TextRun({ children: ["Page ", PageNumber.CURRENT], size: 18, font: BODY_FONT })],
  })],
});

const doc = new Document({
  styles: { default: { document: { run: { font: BODY_FONT, size: SIZE_BODY } } } },
  features: { updateFields: true },
  sections: [
    // Part A guidelines (pages 1-3) + cover (page 4)
    {
      properties: { page: { margin: { top: 1417, bottom: 1417, left: 1701, right: 1417 } } },
      children: [...partA, new Paragraph({ children: [new PageBreak()] }), ...cover],
    },
    // TOC (page 5)
    {
      properties: { page: { margin: { top: 1417, bottom: 1417, left: 1701, right: 1417 } } },
      children: tocSection,
    },
    // Body
    {
      properties: {
        page: {
          margin: { top: 1417, bottom: 1417, left: 1701, right: 1417 },
          pageNumbers: { start: 1, formatType: NumberFormat.DECIMAL },
        },
      },
      children: [...s1, ...s2, ...s3, ...s4, ...s5, ...s6, ...s7, ...s8, ...s9],
    },
  ],
});

Packer.toBuffer(doc).then(buffer => {
  fs.writeFileSync("C:/Users/ASUS/Desktop/UM/Y1S1/FOP/ScamShield_Report_v2.docx", buffer);
  console.log("Report written: ScamShield_Report_v2.docx");
});
