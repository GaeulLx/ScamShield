# ScamShield — Data File Formats

All application data is stored in `data/` as text files: one
record per line, fields separated by `|`, array fields joined with
`;`. The files are created automatically on first save and
reloaded on startup.

## Escaping

Because user-entered descriptions may contain the delimiters, a
backslash escape scheme is applied to every free-text field:

| Sequence | Meaning |
|---|---|
| `\\` | a literal backslash |
| `\|` | a literal pipe |
| `\n` | a newline inside a field |

Example: a description `weird | text\line` is stored as
`weird \| text\\line`. `FileManager.splitRecord()` reverses the
escapes on load; a plain `split("|")` is deliberately not used.

## entities.txt

| Field | Meaning | Example |
|---|---|---|
| entityId | unique id | `E001` |
| entityType | PHONE / BANK / WEBSITE | `PHONE` |
| identifier | normalised identifier | `0123456789` |
| status | PENDING / APPROVED | `APPROVED` |

```
E001|PHONE|0123456789|APPROVED
E002|BANK|123456789012|APPROVED
E003|WEBSITE|fake-bank.example|PENDING
```

## reports.txt

| Field | Meaning | Example |
|---|---|---|
| reportId | unique id | `R001` |
| submissionDate | ISO timestamp | `2026-11-28T14:30:00` |
| status | PENDING / APPROVED / REJECTED | `APPROVED` |
| description | user's description (escaped) | `Suspicious banking SMS` |
| evidenceDescription | evidence notes (escaped) | `Asked for TAC code` |
| entityIds | `;`-joined entity ids | `E001;E002` |
| duplicateFlag | NONE / POSSIBLE | `NONE` |
| evidencePaths | `;`-joined file paths | (empty when none) |

```
R001|2026-11-28T14:30:00|APPROVED|Suspicious banking SMS|Asked for TAC code|E001;E002|NONE|
```

## connections.txt

| Field | Meaning | Example |
|---|---|---|
| connectionId | unique id | `C001` |
| entityId1 / entityId2 | the linked entities | `E001` / `E002` |
| reportId | the report supporting this connection | `R001` |
| status | APPROVED | `APPROVED` |
| dateCreated | ISO date | `2026-11-28` |

```
C001|E001|E002|R001|APPROVED|2026-11-28
```

Only administrator-approved, evidence-supported relationships are
stored. A rejected report's connections are removed.

## incidents.txt

| Field | Meaning | Example |
|---|---|---|
| incidentId | unique id | `I001` |
| incidentDate | ISO timestamp | `2026-11-28T16:00:00` |
| urgencyLevel | CRITICAL / HIGH / CAUTION | `CRITICAL` |
| answers | 4 triage answers, `;`-joined | `YES;NO;NO;NO` |
| actionsTaken | 8 checklist statuses, `;`-joined | `DONE;PENDING;…` |
| incidentSummary | generated summary (escaped) | `CRITICAL incident - 1/8…` |

```
I001|2026-11-28T16:00:00|CRITICAL|YES;NO;NO;NO|DONE;PENDING;PENDING;PENDING;PENDING;PENDING;PENDING;PENDING|CRITICAL incident - 1/8 checklist actions done
```

## ai_log.txt (append-only)

| Field | Meaning | Example |
|---|---|---|
| timestamp | ISO timestamp of the interaction | `2026-11-28T14:31:00` |
| feature | feature label | `SCAM_DETECTION` |
| response | the AI reply shown to a user (escaped) | `This message uses…` |

```
2026-11-28T14:31:00|SCAM_DETECTION|This message uses urgency tactics.
```

Every AI response displayed to a user is appended here — the log is
never rewritten.

## assessments.dat (binary, session cache)

Risk assessments are transient session results. They are cached in
a binary file using `ObjectOutputStream`/`ObjectInputStream` with
`writeUTF`/`writeInt` per value: an int count header, then for each
assessment — riskLevel (UTF), riskScore (int), explanation (UTF),
recommendedActions (UTF), indicators (`;`-joined UTF). End-of-file
is detected via the count header / `EOFException`. It is not
permanent history.

## config.txt (project root, gitignored)

```
api.endpoint=https://…     # ILMU Console endpoint
api.key=…                  # API key (never commit)
api.model=ilmu-glm-5.3
server.port=8080
admin.username=admin
admin.passwordHash=…       # SHA-256 hex of (salt + password)
admin.salt=…
```

`config.example.txt` documents the format without real secrets.
See `docs/EVALUATOR-GUIDE.md` for generation instructions.
