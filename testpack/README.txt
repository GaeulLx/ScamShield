# ScamShield Test Pack — Demo Walkthrough

Everything you need to test every feature, in demo order. Copy-paste
examples are in `test examples.txt`; screenshot images are the PNG
files in this folder.

## 1. Scam Detection (browser: *Check a message*)

| # | Paste this | Expected |
|---|---|---|
| 1 | `URGENT! Your account will be suspended. Verify your account now and send the OTP.` | **HIGH 75** — urgency + credentials |
| 2 | `Congratulations! You won a free gift prize in the Malaysian lottery. Claim your reward today!` | **LOW 22** — reward only |
| 3 | `Hi, lunch tomorrow at the usual mamak? I'll be there around noon.` | **LOW 0** — clean |
| 4 | `Your Maybank OTP is 482913. Do not share it with anyone.` | **LOW 0** — legit markers beat the OTP keyword |
| 5 | `紧急！您的银行账号将被冻结，请立即登入输入验证码` | **HIGH 75** — Chinese rules |
| 6 | `Tuan, akaun anda akan disekat SEGERA. Sila buat pembayaran sekarang untuk elak.` | **HIGH** — BM rules (segera ×2, payment) |

URL detection (same screen, switch to *A link*):

| # | Paste this | Expected |
|---|---|---|
| 7 | `http://maybank2u-secure-verify.xyz/login` | **HIGH 100** — lookalike + TLD + hyphens + path |
| 8 | `http://poslaju-pay.top/track` | **HIGH** — suspicious TLD + hyphen + path |
| 9 | `http://random-store-xyz.com/verify-account` | **MEDIUM 45** — TLD + path, no brand |
| 10 | `https://bit.ly/3xYz123` | **LOW 30** — shortener warning only |
| 11 | `https://www.maybank2u.com.my` | **LOW 0** — genuine domain whitelisted |
| 12 | `http://192.168.1.5/verify` | **HIGH 67** — raw IP host |

Screenshot detection (same screen, *Analyse a screenshot*):

| File | Expected (Tesseract now installed) |
|---|---|
| `scam_sms_otp.png` | **HIGH 75** — OCR reads the Maybank suspension scam |
| `scam_sms_chinese.png` | **HIGH 97** — Chinese urgency + credential + payment keywords |
| `scam_sms_prize.png` | **MEDIUM 52** — reward indicators |
| `scam_sms_parcel.png` | LOW 22 — payment indicator only (graded-scale demo) |
| `scam_chat_job.png` | LOW 22 — reward indicator only (graded-scale demo) |
| `legit_sms_otp.png` | **LOW 0** — "do not share" legit marker beats the OTP keyword |
| any nonexistent path | `ANALYSIS_UNAVAILABLE` — neutral gray, **not** green |

Error handling to show: empty text (rejected), `not a url` (rejected).

## 2. Scam Connection Map (browser: *Look it up*)

First do the Reporting + Admin flow below so the database has data.
Then search:

- `012` — finds the phone entity (masked `****6789`)
- `123456` — finds the bank account (masked `******9012`)
- `xyz` — nothing yet (before approval) / the scam site after approval
- `wikipedia` — "Nothing in approved intelligence matches" (empty state)

## 3. Report a scam (browser: *Report a scam*)

| Field | Use |
|---|---|
| What happened | `Received SMS claiming my Maybank account is suspended` |
| Evidence | `The SMS asked me to send my OTP to +60 11-2345 6789` |
| Entity 1 | Phone `+60 11-2345 6789` (note: use the spaced format — proves normalisation) |
| Entity 2 | Bank `123456789012` |
| Entity 3 | Website `maybank2u-secure-verify.xyz` |

Submit → `R001 received, PENDING`. Submit the *exact same description
+ same phone* again → shows the **possible duplicate** flag.

Console (terminal, option 3) shows the same flow with Scanner input —
that's the coursework-required menu.

## 4. Admin moderation (footer → *Admin login*)

Login: `admin` / your password.

1. **View pending reports** — R001 listed with entities
2. **Approve** — add a connection pair E001–E002 (the phone ↔ bank
   relationship the SMS established). Try E001–E001 first to show the
   self-connection being **rejected**.
3. **Moderation statistics** — the 3×3 type × status matrix
4. **Reject** the duplicate report → its connections disappear
5. **Logout** → admin endpoints return 401 (show this in the video)

## 5. Emergency Mode (browser: *Emergency mode*)

| Answers (Q1–Q4) | Expected |
|---|---|
| NO / NO / NO / NO | **CAUTION** — no interaction |
| NO / NO / YES / NO | **HIGH** — clicked a link |
| YES / NO / NO / NO | **CRITICAL** — money transferred |

Then tick checklist items (e.g. "Contact your bank") → they persist.
Delete an incident from history. Relaunch the app → history reloads.

## 6. Persistence + output files (for the video "Results" section)

After the flows above, open the `data/` folder and show:

- `entities.txt` — `E001|PHONE|0123456789|APPROVED` (normalised, approved)
- `reports.txt` — R001 APPROVED, R002 flagged POSSIBLE
- `connections.txt` — `C001|E001|E002|R001|APPROVED|...`
- `incidents.txt` — the emergency checklist progress
- `ai_log.txt` — one line per AI reply (empty in fallback mode)
- `assessments.dat` — binary session cache

Then close the app (`0` in console), relaunch, reload the browser —
everything still there. Dashboard counts match.

## 7. AI on/off (if you have a key)

- With key in `config.txt`: explanation reads like an analysis
- Remove the key (or disconnect wifi): same verdicts, rule-based
  explanation, app never crashes — this is the spec's fallback demo

## Demo flow suggestion (5–7 min video)

1. Intro + launch app
2. Detection: examples 1, 4, 7, 9 (HIGH → LOW legit → HIGH link → MEDIUM)
3. Report: submit with 3 entities (show the spaced phone number)
4. Admin: login → approve with connection → stats
5. Search: masked results + connection line
6. Emergency: YES on money → CRITICAL checklist → tick an item
7. Files + restart → data survives; invalid input → clean error
