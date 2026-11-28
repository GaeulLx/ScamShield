package scamshield.model;

/**
 * The result of a scam detection analysis: risk level, score,
 * explanation, suspicious indicators and recommended actions.
 *
 * Risk assessments are transient session results, not permanent
 * detection history — they are cached in memory (and optionally in a
 * session binary cache file) but not added to the persistent data
 * files.
 */
public class RiskAssessment {

    private String riskLevel;
    private int riskScore;
    private String explanation;
    private String[] suspiciousIndicators;
    private String recommendedActions;

    public RiskAssessment() {
        this.riskLevel = "LOW";
        this.riskScore = 0;
        this.suspiciousIndicators = new String[10];
    }

    /**
     * @param riskLevel            LOW, MEDIUM or HIGH
     * @param riskScore            0–100
     * @param explanation          human-readable explanation
     * @param suspiciousIndicators list of detected warning signs
     * @param recommendedActions   list of suggested safe actions
     */
    public RiskAssessment(String riskLevel, int riskScore, String explanation,
                          String[] suspiciousIndicators, String recommendedActions) {
        this.riskLevel = riskLevel;
        this.riskScore = riskScore;
        this.explanation = explanation;
        this.suspiciousIndicators = suspiciousIndicators;
        this.recommendedActions = recommendedActions;
    }

    /**
     * Copy constructor: keeps an independent copy of an assessment
     * (deep-copies the indicators array) for the session cache.
     */
    public RiskAssessment(RiskAssessment other) {
        this.riskLevel = other.riskLevel;
        this.riskScore = other.riskScore;
        this.explanation = other.explanation;
        this.recommendedActions = other.recommendedActions;
        if (other.suspiciousIndicators == null) {
            this.suspiciousIndicators = null;
        } else {
            this.suspiciousIndicators = new String[other.suspiciousIndicators.length];
            for (int i = 0; i < other.suspiciousIndicators.length; i++) {
                this.suspiciousIndicators[i] = other.suspiciousIndicators[i];
            }
        }
    }

    /**
     * @return true if the score is within the 0–100 range.
     */
    public boolean isValidScore() {
        return riskScore >= 0 && riskScore <= 100;
    }

    /**
     * @return the indicators as a semicolon-joined string.
     */
    public String indicatorsAsString() {
        if (suspiciousIndicators == null || suspiciousIndicators.length == 0) {
            return "";
        }
        String joined = suspiciousIndicators[0] == null ? "" : suspiciousIndicators[0];
        for (int i = 1; i < suspiciousIndicators.length; i++) {
            if (suspiciousIndicators[i] != null) {
                joined = joined + ";" + suspiciousIndicators[i];
            }
        }
        return joined;
    }

    /**
     * @return a multi-line console summary of this assessment.
     */
    @Override
    public String toString() {
        String result = "Risk level : " + riskLevel + " (" + riskScore + "/100)";
        if (explanation != null && !explanation.isEmpty()) {
            result = result + "\nExplanation: " + explanation;
        }
        if (suspiciousIndicators != null) {
            for (int i = 0; i < suspiciousIndicators.length; i++) {
                if (suspiciousIndicators[i] != null) {
                    result = result + "\nIndicator  : " + suspiciousIndicators[i];
                }
            }
        }
        if (recommendedActions != null && !recommendedActions.isEmpty()) {
            result = result + "\nAction     : " + recommendedActions;
        }
        return result;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public void setRiskScore(int riskScore) {
        this.riskScore = riskScore;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String[] getSuspiciousIndicators() {
        return suspiciousIndicators;
    }

    public void setSuspiciousIndicators(String[] suspiciousIndicators) {
        this.suspiciousIndicators = suspiciousIndicators;
    }

    public String getRecommendedActions() {
        return recommendedActions;
    }

    public void setRecommendedActions(String recommendedActions) {
        this.recommendedActions = recommendedActions;
    }
}
