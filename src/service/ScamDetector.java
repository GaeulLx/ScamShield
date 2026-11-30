package scamshield.service;

import scamshield.ai.AIHelper;
import scamshield.model.InvalidInputException;
import scamshield.model.RiskAssessment;
import scamshield.storage.FileManager;

/**
 * Analyses suspicious content and calculates risk scores.
 *
 * Hybrid risk model: Java computes the numerical score
 * deterministically from weighted rule-based indicators and
 * approved scam intelligence matches. The AI may add a contextual
 * explanation, but it never decides the score. If the AI is
 * unavailable, detection still works with a rule-based
 * explanation.
 *
 * Risk levels: 0-30 LOW, 31-60 MEDIUM, 61-100 HIGH.
 */
public class ScamDetector {

    // Weighted rule indicators for text analysis.
    private static final String[] URGENCY_KEYWORDS = {
            "urgent", "immediately", "act now", "final warning",
            "last chance", "expire", "suspended", "blocked",
            "terminate", "limited time", "segera", "segera bertindak",
            "\u7d27\u6025", "\u7acb\u5373",       // "urgent", "immediately" (ZH)
            "\u5e10\u53f7\u51bb\u7ed3",           // "account frozen" (ZH)
            "\u8d26\u53f7\u51bb\u7ed3"
    };
    private static final String[] CREDENTIAL_KEYWORDS = {
            "otp", "pin", "password", "passwd", "verify your account",
            "confirm your identity", "security code", "tan code",
            "kata laluan", "segera",
            "\u9a8c\u8bc1\u7801",                 // "verification code" (ZH)
            "\u5bc6\u7801",                       // "password" (ZH)
            "\u767b\u5165",                       // "log in" (ZH)
            "\u786e\u8ba4\u60a8\u7684\u8eab\u4efd" // "confirm your identity" (ZH)
    };
    private static final String[] REWARD_KEYWORDS = {
            "win", "won", "prize", "congratulations", "lottery",
            "free gift", "cash reward", "claim your", "reward",
            "tadah hadiah",
            "\u4e2d\u5956",                       // "won a prize" (ZH)
            "\u606d\u559c",                       // "congratulations" (ZH)
            "\u514d\u8d39\u9886\u53d6"            // "claim for free" (ZH)
    };
    private static final String[] PAYMENT_KEYWORDS = {
            "transfer", "bank account", "payment", "pay now",
            "deposit", "make payment", "duit", "bayar", "akaun bank",
            "\u8f6c\u8d26",                       // "transfer money" (ZH)
            "\u4ed8\u6b3e",                       // "payment" (ZH)
            "\u94f6\u884c\u5e10\u53f7",            // "bank account" (ZH)
            "\u94f6\u884c\u8d26\u53f7"
    };
    private static final String[] SHORTENER_DOMAINS = {
            "bit.ly", "tinyurl.com", "goo.gl", "t.co", "is.gd",
            "ow.ly", "buff.ly", "rebrand.ly", "cutt.ly", "shorturl.at"
    };

    /**
     * Negative keywords: legitimate bank/security messages include
     * these, so their presence reduces the score instead of raising
     * it. This prevents flagging genuine OTP notices as scams.
     */
    private static final String[] LEGITIMATE_KEYWORDS = {
            "do not share", "never share", "do not reply",
            "never disclose", "jangan berkongsi", "jangan dedahkan",
            "will never ask", "never ask for your", "\u4e0d\u8981\u5206\u4eab" // "do not share" (ZH)
    };

    /**
     * URL path keywords that phishing pages commonly use to lure
     * victims into "verifying" accounts or unblocking payments.
     */
    private static final String[] URL_PATH_KEYWORDS = {
            "verify", "secure", "login", "update", "confirm",
            "account", "unblock", "suspend", "reactivate", "signin"
    };

    /**
     * Top-level domains overwhelmingly used by throwaway phishing
     * sites because they are cheap or free to register.
     */
    private static final String[] SUSPICIOUS_TLDS = {
            ".xyz", ".top", ".gq", ".tk", ".ml", ".cf", ".buzz",
            ".click", ".link", ".work", ".rest", ".loan"
    };

    // Indicator weights (sum shapes the score before intelligence
    // matching).
    private static final int WEIGHT_URGENCY = 20;
    private static final int WEIGHT_CREDENTIALS = 30;
    private static final int WEIGHT_REWARD = 15;
    private static final int WEIGHT_PAYMENT = 15;
    private static final int WEIGHT_SHORTENED_URL = 20;
    private static final int WEIGHT_LOOKALIKE_DOMAIN = 25;
    private static final int WEIGHT_INTELLIGENCE_MATCH = 40;

    // URL rule weights.
    private static final int WEIGHT_SUSPICIOUS_TLD = 25;
    private static final int WEIGHT_URL_PATH_KEYWORD = 15;
    private static final int WEIGHT_IP_HOST = 30;
    private static final int WEIGHT_HYPHEN_HEAVY = 15;
    private static final int WEIGHT_LEGITIMATE = -30;

    private final AIHelper aiHelper;
    private final FileManager fileManager;

    /**
     * @param aiHelper    the AI gateway (may fail; detection still works)
     * @param fileManager shared data owner for intelligence matches
     */
    public ScamDetector(AIHelper aiHelper, FileManager fileManager) {
        this.aiHelper = aiHelper;
        this.fileManager = fileManager;
    }

    /**
     * Analyses a suspicious text message.
     *
     * Precondition: text is non-empty.
     *
     * @param text the message to analyse
     * @return the risk assessment with score, level and explanation
     * @throws InvalidInputException if the text is empty
     */
    public RiskAssessment analyseText(String text) throws InvalidInputException {
        if (text == null || text.trim().isEmpty()) {
            throw new InvalidInputException("Detection text cannot be empty.");
        }
        String lower = text.toLowerCase();

        String[] indicators = new String[10];
        int indicatorCount = 0;
        int ruleScore = 0;

        indicatorCount = matchGroup(indicators, indicatorCount,
                URGENCY_KEYWORDS, lower, "Urgency or pressure language", WEIGHT_URGENCY);
        ruleScore += lastWeight;
        indicatorCount = matchGroup(indicators, indicatorCount,
                CREDENTIAL_KEYWORDS, lower, "Requests credentials or OTP", WEIGHT_CREDENTIALS);
        ruleScore += lastWeight;
        indicatorCount = matchGroup(indicators, indicatorCount,
                REWARD_KEYWORDS, lower, "Too-good-to-be-true reward", WEIGHT_REWARD);
        ruleScore += lastWeight;
        indicatorCount = matchGroup(indicators, indicatorCount,
                PAYMENT_KEYWORDS, lower, "Unusual payment request", WEIGHT_PAYMENT);
        ruleScore += lastWeight;

        // Legitimate-message keywords reduce the score: genuine bank
        // OTP notices say "do not share", which scams never do.
        boolean hasLegitMarkers = false;
        for (int i = 0; i < LEGITIMATE_KEYWORDS.length; i++) {
            if (lower.contains(LEGITIMATE_KEYWORDS[i])) {
                hasLegitMarkers = true;
                break;
            }
        }
        if (hasLegitMarkers) {
            ruleScore += WEIGHT_LEGITIMATE;
            if (ruleScore < 0) {
                ruleScore = 0;
            }
        }

        // Approved scam intelligence: does the text mention any
        // approved entity identifier?
        int intelligenceScore = 0;
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            scamshield.model.Entity e = fileManager.getEntity(i);
            if (!"APPROVED".equalsIgnoreCase(e.getStatus())) {
                continue;
            }
            if (containsIgnoreCase(text, e.getNormalisedIdentifier())
                    && e.getNormalisedIdentifier().length() >= 6) {
                indicatorCount = appendIndicator(indicators, indicatorCount,
                        "Matches approved scam intelligence");
                intelligenceScore = WEIGHT_INTELLIGENCE_MATCH;
                break;
            }
        }

        int riskScore = calculateRiskScore(ruleScore, intelligenceScore);
        String riskLevel = determineRiskLevel(riskScore);

        String aiExplanation = null;
        if (aiHelper != null) {
            try {
                aiExplanation = aiHelper.askAndLog(
                        "Explain in 2-3 short sentences why this message is or is not "
                        + "suspicious for a Malaysian user. Message: " + text,
                        "SCAM_DETECTION");
            } catch (Exception aiFailure) {
                aiExplanation = null; // fall back to rule-based text
            }
        }

        String explanation = aiExplanation != null
                ? aiExplanation
                : buildRuleExplanation(indicatorCount, indicators, "message");
        String actions = buildRecommendedActions(riskLevel);

        RiskAssessment assessment = new RiskAssessment(riskLevel, riskScore,
                explanation, trimIndicators(indicators, indicatorCount), actions);
        fileManager.addAssessment(assessment);
        return assessment;
    }

    /**
     * Analyses a URL: validates the format, checks for shortened
     * links, lookalike domains and approved scam intelligence.
     * ScamShield never visits the URL or follows redirects.
     *
     * Precondition: url is non-empty.
     *
     * @param url the URL to analyse
     * @return the risk assessment
     * @throws InvalidInputException if the URL is empty or malformed
     */
    public RiskAssessment analyseUrl(String url) throws InvalidInputException {
        if (url == null || url.trim().isEmpty()) {
            throw new InvalidInputException("Detection URL cannot be empty.");
        }
        String trimmed = url.trim();
        scamshield.model.WebsiteEntity probe =
                new scamshield.model.WebsiteEntity("PROBE", trimmed);
        if (!probe.validateIdentifier()) {
            throw new InvalidInputException("The URL is not validly formatted: " + trimmed);
        }
        String domain = probe.getNormalisedIdentifier();
        // Keep the raw path for phishing-path analysis (the domain
        // alone loses "verify-account" style lures).
        String pathLower = trimmed.toLowerCase();

        String[] indicators = new String[10];
        int indicatorCount = 0;
        int ruleScore = 0;

        if (isShortenedUrl(domain)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Shortened URL hides its destination");
            ruleScore += WEIGHT_SHORTENED_URL;
        }
        if (looksLikeTrustedDomain(domain)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Domain imitates a well-known brand (lookalike)");
            ruleScore += WEIGHT_LOOKALIKE_DOMAIN;
        }
        if (hasSuspiciousTld(domain)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Top-level domain commonly used by throwaway phishing sites");
            ruleScore += WEIGHT_SUSPICIOUS_TLD;
        }
        if (hasIpHost(trimmed)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Uses a raw IP address instead of a domain name");
            ruleScore += WEIGHT_IP_HOST;
        }
        if (countHyphens(domain) >= 2 && !isKnownBrandDomain(domain)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Unusually hyphenated domain, typical of bulk-registered scam sites");
            ruleScore += WEIGHT_HYPHEN_HEAVY;
        }
        if (hasUrlPathKeywords(pathLower)) {
            indicatorCount = appendIndicator(indicators, indicatorCount,
                    "Path contains phishing lures (verify / login / unblock)");
            ruleScore += WEIGHT_URL_PATH_KEYWORD;
        }

        // Approved intelligence: is this exact domain approved as a
        // known scam?
        int intelligenceScore = 0;
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            scamshield.model.Entity e = fileManager.getEntity(i);
            if (!"APPROVED".equalsIgnoreCase(e.getStatus())) {
                continue;
            }
            if ("WEBSITE".equals(e.getEntityType())
                    && domain.equals(e.getNormalisedIdentifier())) {
                indicatorCount = appendIndicator(indicators, indicatorCount,
                        "Domain is listed in approved scam intelligence");
                intelligenceScore = WEIGHT_INTELLIGENCE_MATCH;
                break;
            }
        }

        int riskScore = calculateRiskScore(ruleScore, intelligenceScore);
        String riskLevel = determineRiskLevel(riskScore);

        String aiExplanation = null;
        if (aiHelper != null) {
            try {
                aiExplanation = aiHelper.askAndLog(
                        "Explain in 2-3 short sentences why this URL is or is not "
                        + "suspicious for a Malaysian user. URL: " + trimmed,
                        "URL_DETECTION");
            } catch (Exception aiFailure) {
                aiExplanation = null;
            }
        }

        String explanation = aiExplanation != null
                ? aiExplanation
                : buildRuleExplanation(indicatorCount, indicators, "URL");
        String actions = buildRecommendedActions(riskLevel);

        RiskAssessment assessment = new RiskAssessment(riskLevel, riskScore,
                explanation, trimIndicators(indicators, indicatorCount), actions);
        fileManager.addAssessment(assessment);
        return assessment;
    }

    /**
     * Analyses a screenshot image. OCR (Tesseract) is an external
     * dependency; when it is unavailable this method returns an
     * ANALYSIS_UNAVAILABLE result — never a risk verdict — because
     * "LOW" would falsely read as "screenshot is safe".
     *
     * @param imagePath path of the screenshot to analyse
     * @return the risk assessment, or an ANALYSIS_UNAVAILABLE result
     * @throws InvalidInputException if the path is empty or the file
     *                               does not exist
     */
    public RiskAssessment analyseScreenshot(String imagePath)
            throws InvalidInputException {
        if (imagePath == null || imagePath.trim().isEmpty()) {
            throw new InvalidInputException("Screenshot path cannot be empty.");
        }
        java.io.File image = new java.io.File(imagePath.trim());
        if (!image.exists() || !image.isFile()) {
            throw new InvalidInputException("Screenshot file not found: " + imagePath);
        }
        String ocrText = runOcr(image);
        if (ocrText == null || ocrText.trim().isEmpty()) {
            RiskAssessment unavailable = new RiskAssessment("ANALYSIS_UNAVAILABLE", -1,
                    "Screenshot analysis could not be completed because OCR is "
                    + "not available on this machine. No risk verdict is given — "
                    + "this is not a safety pass.",
                    new String[0], "Type out the message text and use text detection instead.");
            fileManager.addAssessment(unavailable);
            return unavailable;
        }
        return analyseText(ocrText);
    }

    /**
     * Combines the rule score and intelligence score into the final
     * deterministic 0-100 score. Java alone decides this number.
     *
     * The rule score is scaled so indicator weights map to sensible
     * contributions: one weak indicator (e.g. reward, weight 15)
     * lands in LOW; a credentials hit (30) plus anything else
     * reaches MEDIUM; a full scam message hits all rule groups and
     * reaches HIGH; an intelligence match (40) alone is MEDIUM.
     *
     * @param ruleScore        weighted rule indicators (0-100)
     * @param intelligenceScore scam intelligence contribution (0-40)
     * @return the final risk score capped at 100
     */
    public int calculateRiskScore(int ruleScore, int intelligenceScore) {
        // Rules contribute up to 60 points (scaled 1.5x), intelligence
        // up to 40: rules alone can reach HIGH, intelligence alone
        // reaches MEDIUM at 40.
        // Integer division truncates, so the scale is computed as a
        // double and cast back to int — the coursework type-casting
        // technique.
        int total = (int) (ruleScore * 1.5) + intelligenceScore;
        if (total > 100) {
            total = 100;
        }
        if (total < 0) {
            total = 0;
        }
        return total;
    }

    /**
     * Maps a score to its risk level.
     *
     * @param score the 0-100 risk score
     * @return LOW, MEDIUM or HIGH
     */
    public String determineRiskLevel(int score) {
        if (score >= 61) {
            return "HIGH";
        } else if (score >= 31) {
            return "MEDIUM";
        } else {
            return "LOW";
        }
    }

    // ------------------------------------------------------------------
    // Rule matching helpers
    // ------------------------------------------------------------------

    /** Weight of the last matched group (used for accumulation). */
    private int lastWeight = 0;

    /**
     * Matches one keyword group against the text. When any keyword
     * hits, the group's indicator is recorded once and its weight is
     * exposed through lastWeight for the caller to accumulate.
     *
     * @return the updated indicator count
     */
    private int matchGroup(String[] indicators, int count, String[] keywords,
                           String haystack, String label, int weight) {
        for (int i = 0; i < keywords.length; i++) {
            if (haystack.contains(keywords[i])) {
                lastWeight = weight;
                return appendIndicator(indicators, count, label);
            }
        }
        lastWeight = 0;
        return count;
    }

    private int appendIndicator(String[] indicators, int count, String label) {
        if (count < indicators.length) {
            indicators[count] = label;
            count++;
        }
        return count;
    }

    private String[] trimIndicators(String[] indicators, int count) {
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = indicators[i];
        }
        return result;
    }

    private boolean containsIgnoreCase(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) {
            return false;
        }
        return haystack.toLowerCase().contains(needle.toLowerCase());
    }

    private boolean isShortenedUrl(String domain) {
        for (int i = 0; i < SHORTENER_DOMAINS.length; i++) {
            if (domain.equals(SHORTENER_DOMAINS[i])
                    || domain.endsWith("." + SHORTENER_DOMAINS[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true when the domain ends in a TLD commonly used by
     *         throwaway phishing sites (.xyz, .top, .tk, …).
     */
    private boolean hasSuspiciousTld(String domain) {
        for (int i = 0; i < SUSPICIOUS_TLDS.length; i++) {
            if (domain.endsWith(SUSPICIOUS_TLDS[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true when the URL host is a raw IP address
     *         (e.g. http://192.168.1.5/login) — no legitimate bank
     *         or service hosts its site on a bare IP.
     */
    private boolean hasIpHost(String url) {
        String host = url.trim();
        if (host.startsWith("https://")) {
            host = host.substring(8);
        } else if (host.startsWith("http://")) {
            host = host.substring(7);
        }
        int cut = host.length();
        int slash = host.indexOf('/');
        if (slash >= 0 && slash < cut) {
            cut = slash;
        }
        int colon = host.indexOf(':');
        if (colon >= 0 && colon < cut) {
            cut = colon;
        }
        host = host.substring(0, cut);
        int dots = 0;
        boolean allDigitsAndDots = !host.isEmpty();
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            if (c == '.') {
                dots++;
            } else if (!Character.isDigit(c)) {
                allDigitsAndDots = false;
                break;
            }
        }
        return allDigitsAndDots && dots == 3;
    }

    /**
     * @return the number of hyphens in the domain's main labels.
     */
    private int countHyphens(String domain) {
        int count = 0;
        for (int i = 0; i < domain.length(); i++) {
            if (domain.charAt(i) == '-') {
                count++;
            }
        }
        return count;
    }

    /**
     * @return true for genuine well-known domains whose hyphens are
     *         legitimate (so the hyphen rule does not fire on them).
     */
    private boolean isKnownBrandDomain(String domain) {
        String[] known = {
                "maybank2u.com.my", "cimbclicks.com.my", "publicbank.com.my",
                "rhb.com.my", "bsn.com.my", "bankislam.com.my",
                "hongleongconnect.com.my", "ambank.com.my",
                "mygov.perdana.gov.my", "lhdn.gov.my"
        };
        for (int i = 0; i < known.length; i++) {
            if (domain.endsWith(known[i]) || domain.equals(known[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true when the URL path (not the domain) contains
     *         phishing lures such as "verify" or "unblock".
     */
    private boolean hasUrlPathKeywords(String pathLower) {
        // Only inspect what follows the domain, so domain words do
        // not double-fire this rule.
        int pathStart = -1;
        int scheme = pathLower.indexOf("://");
        if (scheme >= 0) {
            pathStart = pathLower.indexOf('/', scheme + 3);
        } else {
            pathStart = pathLower.indexOf('/');
        }
        if (pathStart < 0) {
            return false;
        }
        String path = pathLower.substring(pathStart);
        for (int i = 0; i < URL_PATH_KEYWORDS.length; i++) {
            if (path.contains(URL_PATH_KEYWORDS[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * Detects brand impersonation patterns such as
     * "maybank2u-secure.com" or "tng-verify.net" — a trusted brand
     * name embedded in an unrelated domain.
     */
    private boolean looksLikeTrustedDomain(String domain) {
        // Known genuine domains are exempt: the brand name appearing
        // in its own real domain is not impersonation.
        if (isKnownBrandDomain(domain)) {
            return false;
        }
        String[] trustedBrands = {
                "maybank", "cimb", "publicbank", "rhb", "bankislam", "bsn",
                "ambank", "hongleong", "uob", "ocbc", "maybank2u",
                "touchngo", "tng", "grab", "shopee", "lazada", "poslaju",
                "jrd", "lhdn", "telegram"
        };
        int firstDot = domain.indexOf('.');
        String mainLabel = firstDot > 0 ? domain.substring(0, firstDot) : domain;
        for (int i = 0; i < trustedBrands.length; i++) {
            String brand = trustedBrands[i];
            // The brand must be part of the label but not the real
            // brand domain itself (maybank2u.com is genuine).
            if (mainLabel.contains(brand) && !domain.equals(brand + ".com")
                    && !domain.equals(brand + ".net")
                    && !domain.equals(brand + ".com.my")) {
                // A hyphen or extra suffix after the brand is the
                // classic lookalike signature.
                if (mainLabel.length() > brand.length()
                        && !mainLabel.equals(brand)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Builds the fallback explanation from the matched indicators
     * when the AI is unavailable. Detection never depends on AI.
     */
    private String buildRuleExplanation(int count, String[] indicators, String subject) {
        if (count == 0) {
            return "No rule-based warning signs were found in this " + subject
                    + ". This is not a guarantee of safety.";
        }
        StringBuilder explanation = new StringBuilder();
        explanation.append("This ").append(subject).append(" shows ")
                .append(count).append(" warning sign(s): ");
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                explanation.append("; ");
            }
            explanation.append(indicators[i]);
        }
        explanation.append(".");
        return explanation.toString();
    }

    /**
     * Recommended actions by risk level, always available even when
     * the AI is down.
     */
    private String buildRecommendedActions(String riskLevel) {
        if ("HIGH".equals(riskLevel)) {
            return "Do not click links or share codes. Contact the organisation "
                    + "through its official channel. If money or credentials were "
                    + "shared, use Emergency Mode.";
        }
        if ("MEDIUM".equals(riskLevel)) {
            return "Do not act under pressure. Verify through the organisation's "
                    + "official app or hotline before responding.";
        }
        return "No action needed beyond normal caution. Do not share codes "
                + "or passwords with anyone.";
    }

    /**
     * Runs Tesseract OCR over the image (eng, msa, chi_sim). Returns
     * null when the tesseract binary is not installed.
     */
    private String runOcr(java.io.File image) {
        Process process = null;
        try {
            process = new ProcessBuilder("tesseract", image.getAbsolutePath(),
                    "stdout", "-l", "eng+msa+chi_sim").start();
            StringBuilder text = new StringBuilder();
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            while (line != null) {
                text.append(line).append('\n');
                line = reader.readLine();
            }
            reader.close();
            int exit = process.waitFor();
            if (exit != 0) {
                return null;
            }
            return text.toString();
        } catch (Exception e) {
            return null; // OCR unavailable: caller handles gracefully
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
