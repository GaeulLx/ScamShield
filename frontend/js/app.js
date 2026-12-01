/* ScamShield frontend — talks to the Java backend on the same
   origin. Plain JavaScript, no frameworks, no build step. */

(function () {
    "use strict";

    // ------------------------------------------------------------------
    // API helpers
    // ------------------------------------------------------------------

    async function api(path, options) {
        const init = {
            method: (options && options.method) || "GET",
            headers: { "Content-Type": "application/json" },
        };
        if (options && options.body) {
            init.body = JSON.stringify(options.body);
        }
        let response;
        try {
            response = await fetch(path, init);
        } catch (networkError) {
            return { success: false, message: "Cannot reach the ScamShield service. Is the application running?" };
        }
        let data = {};
        try {
            data = await response.json();
        } catch (parseError) {
            data = { success: false, message: "The service returned an unreadable response." };
        }
        data._status = response.status;
        return data;
    }

    function el(html) {
        const template = document.createElement("template");
        template.innerHTML = html.trim();
        return template.content.firstElementChild;
    }

    function esc(value) {
        return String(value == null ? "" : value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

    // ------------------------------------------------------------------
    // Routing (hash-based, six views)
    // ------------------------------------------------------------------

    const routes = {
        "#/dashboard": "view-dashboard",
        "#/detect": "view-detect",
        "#/map": "view-map",
        "#/report": "view-report",
        "#/emergency": "view-emergency",
        "#/admin": "view-admin",
    };

    function navigate() {
        const hash = window.location.hash || "#/dashboard";
        const viewId = routes[hash] || "view-dashboard";
        document.querySelectorAll(".view").forEach(function (view) {
            view.hidden = view.id !== viewId;
        });
        document.querySelectorAll(".site-nav a").forEach(function (link) {
            link.removeAttribute("aria-current");
            if (link.getAttribute("href") === hash) {
                link.setAttribute("aria-current", "page");
            }
        });
        window.scrollTo(0, 0);

        if (viewId === "view-dashboard") loadDashboard();
        if (viewId === "view-emergency") loadIncidentHistory();
        if (viewId === "view-admin") checkAdminSession();
    }

    window.addEventListener("hashchange", navigate);

    // ------------------------------------------------------------------
    // Overview
    // ------------------------------------------------------------------

    async function loadDashboard() {
        const data = await api("/api/dashboard");
        const holder = document.getElementById("dashboard-stats");
        if (!data.success) {
            holder.innerHTML = '<div class="ledger-row"><dt class="error-note">'
                + esc(data.message) + "</dt><dd></dd></div>";
            return;
        }
        const rows = [
            ["Approved scam entities", data.approvedEntities],
            ["Approved reports", data.approvedReports],
            ["Mapped connections", data.connections],
            ["Reports under review", data.pendingReports],
            ["Emergency incidents", data.incidents],
        ];
        holder.innerHTML = rows.map(function (row) {
            return '<div class="ledger-row"><dt>' + esc(row[0])
                + '</dt><dd>' + Number(row[1]).toLocaleString() + "</dd></div>";
        }).join("");
    }

    // ------------------------------------------------------------------
    // Detection
    // ------------------------------------------------------------------

    // Adapt the input hint and placeholder to the chosen type.
    document.querySelectorAll('input[name="detect-type"]').forEach(function (radio) {
        radio.addEventListener("change", function () {
            const textarea = document.getElementById("detect-content");
            const hint = document.getElementById("detect-hint");
            hint.classList.remove("error-note");
            if (radio.value === "URL") {
                textarea.placeholder = "http://maybank2u-secure-verify.xyz/login";
                hint.textContent = "ScamShield never visits the link — it is analysed, not opened.";
            } else if (radio.value === "SCREENSHOT") {
                textarea.placeholder = "testpack/scam_sms_otp.png — or the full path to your screenshot";
                hint.textContent = "Type the path of the image file (needs the Tesseract OCR engine installed).";
            } else {
                textarea.placeholder = "Your account will be blocked. Send the OTP to…";
                hint.textContent = "The full message works best — scams hide in the details.";
            }
        });
    });

    document.getElementById("detect-form").addEventListener("submit", async function (event) {
        event.preventDefault();
        const typeInput = document.querySelector('input[name="detect-type"]:checked');
        const content = document.getElementById("detect-content").value.trim();
        const hint = document.getElementById("detect-hint");
        const result = document.getElementById("detect-result");
        const submit = document.getElementById("detect-submit");

        if (!content) {
            hint.textContent = typeInput.value === "SCREENSHOT"
                ? "Type the image file path first."
                : "Paste the message first — the checker needs something to read.";
            hint.classList.add("error-note");
            document.getElementById("detect-content").focus();
            return;
        }
        hint.classList.remove("error-note");
        hint.textContent = "The full message works best — scams hide in the details.";

        submit.disabled = true;
        submit.textContent = "Checking…";
        result.innerHTML = "";

        const data = await api("/api/detect", { method: "POST",
            body: { type: typeInput.value, content: content } });

        submit.disabled = false;
        submit.textContent = "Check it";

        if (!data.success) {
            result.innerHTML = '<p class="error-note">' + esc(data.message) + "</p>";
            return;
        }
        const level = (data.riskLevel || "LOW").toLowerCase();
        // ANALYSIS_UNAVAILABLE is not a verdict — render neutral, never green.
        const isUnavailable = level === "analysis_unavailable";
        const indicators = (data.indicators || []).map(function (i) {
            return "<li>" + esc(i) + "</li>";
        }).join("");
        result.innerHTML =
            '<div class="verdict ' + (isUnavailable ? "verdict-unavailable" : "verdict-" + level) + '">'
            + '<p class="risk-line">' + (isUnavailable ? "Analysis unavailable"
                : esc(data.riskLevel) + ' risk <span class="score">' + esc(data.riskScore) + "/100</span>") + "</p>"
            + (data.explanation ? "<p>" + esc(data.explanation) + "</p>" : "")
            + (indicators ? '<ul class="indicators">' + indicators + "</ul>" : "")
            + (data.recommendations ? '<p><strong>Do this:</strong> ' + esc(data.recommendations) + "</p>" : "")
            + (level === "high" ? '<p><a class="text-button" href="#/emergency">Something already happened — start emergency mode</a></p>' : "")
            + "</div>";
        if (level === "high") {
            document.getElementById("view-detect").scrollIntoView();
        }
    });

    // ------------------------------------------------------------------
    // Connection map
    // ------------------------------------------------------------------

    document.getElementById("search-form").addEventListener("submit", async function (event) {
        event.preventDefault();
        const keyword = document.getElementById("search-keyword").value.trim();
        const results = document.getElementById("search-results");
        if (!keyword) {
            results.innerHTML = '<p class="empty-note">Type a number, account or domain to search.</p>';
            return;
        }
        results.innerHTML = '<p class="empty-note" role="status">Searching…</p>';
        const data = await api("/api/entities?keyword=" + encodeURIComponent(keyword));
        if (!data.success) {
            results.innerHTML = '<p class="error-note">' + esc(data.message) + "</p>";
            return;
        }
        const entities = data.entities || [];
        if (entities.length === 0) {
            results.innerHTML = '<p class="empty-note">Nothing in approved intelligence matches “'
                + esc(keyword) + '”. That is not a guarantee it is safe — you can still '
                + '<a href="#/report">report it</a>.</p>';
            return;
        }
        results.innerHTML = "";
        for (const entity of entities) {
            results.appendChild(await renderEntityCard(entity.entityId));
        }
    });

    async function renderEntityCard(entityId) {
        const data = await api("/api/entities/" + encodeURIComponent(entityId));
        const card = el('<div class="result-card" id="entity-' + esc(entityId) + '"></div>');
        if (!data.success) {
            card.innerHTML = '<p class="error-note">' + esc(data.message) + "</p>";
            return card;
        }
        let html = '<p class="identifier">' + esc(data.description) + "</p>";
        const connections = data.connections || [];
        if (connections.length > 0) {
            html += '<div class="connection-line">Linked through '
                + connections.map(function (c) {
                    return "report " + esc(c.reportId) + " → " + esc(c.otherEntity);
                }).join(" · ") + "</div>";
        }
        card.innerHTML = html;
        return card;
    }

    // ------------------------------------------------------------------
    // Report submission
    // ------------------------------------------------------------------

    const MAX_ENTITIES = 5;
    let entityRowCount = 1;

    document.getElementById("add-entity").addEventListener("click", function () {
        if (entityRowCount >= MAX_ENTITIES) return;
        const index = entityRowCount++;
        const row = el(
            '<div class="entity-row">'
            + '<label class="visually-hidden" for="entity-type-' + index + '">Type</label>'
            + '<select id="entity-type-' + index + '">'
            + '<option value="PHONE">Phone number</option>'
            + '<option value="BANK">Bank account</option>'
            + '<option value="WEBSITE">Website</option>'
            + "</select>"
            + '<label class="visually-hidden" for="entity-value-' + index + '">Identifier</label>'
            + '<input id="entity-value-' + index + '" type="text" placeholder="0123456789" autocomplete="off" spellcheck="false">'
            + "</div>");
        document.getElementById("entity-rows").appendChild(row);
        row.querySelector("input").focus();
        if (entityRowCount >= MAX_ENTITIES) {
            this.disabled = true;
            this.textContent = "Up to five — that is the limit per report";
        }
    });

    document.getElementById("report-form").addEventListener("submit", async function (event) {
        event.preventDefault();
        const result = document.getElementById("report-result");
        const submit = document.getElementById("report-submit");
        const description = document.getElementById("report-description").value.trim();
        const evidence = document.getElementById("report-evidence").value.trim();

        if (description.length < 10) {
            result.innerHTML = '<p class="error-note">Describe what happened in a little more detail — at least 10 characters.</p>';
            document.getElementById("report-description").focus();
            return;
        }

        const entities = [];
        document.querySelectorAll("#entity-rows .entity-row").forEach(function (row) {
            const type = row.querySelector("select").value;
            const value = row.querySelector("input").value.trim();
            if (value) {
                entities.push({ type: type, identifier: value });
            }
        });
        if (entities.length === 0) {
            result.innerHTML = '<p class="error-note">Add at least one phone number, account or website — what contacted you?</p>';
            return;
        }

        submit.disabled = true;
        submit.textContent = "Sending…";
        result.innerHTML = "";

        const data = await api("/api/reports", { method: "POST",
            body: { description: description, evidenceDescription: evidence, entities: entities } });

        submit.disabled = false;
        submit.textContent = "Send the report";

        if (!data.success) {
            result.innerHTML = '<p class="error-note">' + esc(data.message) + "</p>";
            return;
        }
        result.innerHTML =
            '<div class="verdict"><p class="risk-line">Report ' + esc(data.reportId) + " received</p>"
            + "<p>A reviewer will check the evidence before it becomes public intelligence. "
            + "Identifiers are masked in public results.</p>"
            + (data.duplicateFlag === "POSSIBLE"
                ? '<p class="dup-flag">This looks similar to an earlier report — it was flagged for the reviewer to compare.</p>'
                : "")
            + "</div>";
        this.reset();
        resetEntityRows();
    });

    function resetEntityRows() {
        const rows = document.getElementById("entity-rows");
        rows.innerHTML = rows.firstElementChild.outerHTML;
        entityRowCount = 1;
        const add = document.getElementById("add-entity");
        add.disabled = false;
        add.textContent = "Add another";
    }

    // ------------------------------------------------------------------
    // Emergency mode
    // ------------------------------------------------------------------

    const TRIAGE_QUESTIONS = [
        "Did you transfer money?",
        "Did you share an OTP or banking credentials?",
        "Did you click a suspicious link?",
        "Did you install an unfamiliar application?",
    ];

    function buildTriage() {
        const holder = document.getElementById("triage-questions");
        holder.innerHTML = "";
        TRIAGE_QUESTIONS.forEach(function (question, index) {
            holder.appendChild(el(
                '<div class="triage-q">'
                + "<p>" + esc(question) + "</p>"
                + '<div class="triage-yesno">'
                + '<label class="radio-pill"><input type="radio" name="triage-' + index + '" value="YES"><span>Yes</span></label>'
                + '<label class="radio-pill"><input type="radio" name="triage-' + index + '" value="NO" checked><span>No</span></label>'
                + "</div></div>"));
        });
    }

    document.getElementById("triage-form").addEventListener("submit", async function (event) {
        event.preventDefault();
        const result = document.getElementById("emergency-result");
        const submit = this.querySelector('button[type="submit"]');

        const answers = [];
        for (let i = 0; i < TRIAGE_QUESTIONS.length; i++) {
            const chosen = document.querySelector('input[name="triage-' + i + '"]:checked');
            answers.push(chosen ? chosen.value : "NO");
        }

        submit.disabled = true;
        submit.textContent = "Building your plan…";

        const data = await api("/api/emergency", { method: "POST", body: { answers: answers } });

        submit.disabled = false;
        submit.textContent = "Get my action plan";

        if (!data.success) {
            result.innerHTML = '<p class="error-note">' + esc(data.message) + "</p>";
            return;
        }
        renderEmergencyGuidance(data.incidentId, data.urgency, data.guidance);
        loadIncidentHistory();
    });

    function renderEmergencyGuidance(incidentId, urgency, guidanceText) {
        const result = document.getElementById("emergency-result");
        // The backend guidance text embeds the numbered checklist.
        result.innerHTML =
            '<div class="emergency-guidance">'
            + '<p class="urgency">' + esc(urgency) + "</p>"
            + "<pre>" + esc(guidanceText) + "</pre>"
            + '<button type="button" class="text-button mark-done">I finished the checklist — mark it done</button>'
            + "</div>";
        result.querySelector(".mark-done").addEventListener("click", async function () {
            for (let i = 1; i <= 8; i++) {
                await api("/api/emergency/update", { method: "POST",
                    body: { incidentId: incidentId, action: i, status: "DONE" } });
            }
            this.textContent = "Marked done. Keep the screenshots.";
            this.disabled = true;
            loadIncidentHistory();
        });
    }

    async function loadIncidentHistory() {
        const holder = document.getElementById("incident-list");
        const data = await api("/api/emergency/history");
        if (!data.success) {
            holder.innerHTML = '<p class="empty-note">' + esc(data.message) + "</p>";
            return;
        }
        const incidents = data.incidents || [];
        if (incidents.length === 0) {
            holder.innerHTML = '<p class="empty-note">No incidents recorded. Hopefully it stays that way.</p>';
            return;
        }
        holder.innerHTML = "";
        for (const incident of incidents) {
            const item = el(
                '<div class="incident-item">'
                + "<div><strong>" + esc(incident.urgency) + "</strong> "
                + '<span class="meta">' + esc(incident.summary) + "</span></div>"
                + '<div class="meta">' + esc((incident.date || "").replace("T", " ").slice(0, 16))
                + ' <button type="button" class="text-button delete-incident">Remove</button></div>'
                + "</div>");
            item.querySelector(".delete-incident").addEventListener("click", async function () {
                const confirmed = window.confirm("Remove this incident from history?");
                if (!confirmed) return;
                await api("/api/emergency/" + encodeURIComponent(incident.incidentId),
                    { method: "DELETE" });
                loadIncidentHistory();
            });
            holder.appendChild(item);
        }
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    async function checkAdminSession() {
        // Any 200 from a protected endpoint proves the session cookie is live.
        const data = await api("/api/admin/reports");
        setAdminLoggedIn(data.success || data._status !== 401);
        if (data.success) renderPendingReports(data.reports || []);
    }

    function setAdminLoggedIn(loggedIn) {
        document.getElementById("admin-login").hidden = loggedIn;
        document.getElementById("admin-desk").hidden = !loggedIn;
    }

    document.getElementById("login-form").addEventListener("submit", async function (event) {
        event.preventDefault();
        const message = document.getElementById("login-message");
        const submit = this.querySelector('button[type="submit"]');
        const username = document.getElementById("admin-username").value.trim();
        const password = document.getElementById("admin-password").value;

        submit.disabled = true;
        submit.textContent = "Signing in…";
        const data = await api("/api/admin/login", { method: "POST",
            body: { username: username, password: password } });
        submit.disabled = false;
        submit.textContent = "Open the review desk";

        if (!data.success) {
            message.textContent = data.message || "Login failed.";
            message.classList.add("error-note");
            return;
        }
        message.textContent = "";
        message.classList.remove("error-note");
        setAdminLoggedIn(true);
        const pending = await api("/api/admin/reports");
        if (pending.success) renderPendingReports(pending.reports || []);
    });

    document.getElementById("admin-logout").addEventListener("click", async function () {
        await api("/api/admin/logout", { method: "POST" });
        setAdminLoggedIn(false);
    });

    function renderPendingReports(reports) {
        const holder = document.getElementById("admin-reports");
        if (reports.length === 0) {
            holder.innerHTML = '<p class="empty-note">The queue is empty. Every report has been reviewed.</p>';
            return;
        }
        holder.innerHTML = "";
        reports.forEach(function (report) {
            holder.appendChild(renderReviewCard(report));
        });
    }

    function renderReviewCard(report) {
        const entityIds = (report.entities || "").split(";").filter(Boolean);
        const card = el(
            '<div class="review-card" data-report="' + esc(report.reportId) + '">'
            + '<h3>Report ' + esc(report.reportId)
            + (report.duplicate === "POSSIBLE" ? ' <span class="dup-flag">possible duplicate</span>' : "")
            + "</h3>"
            + "<p>" + esc(report.description) + "</p>"
            + (report.evidence ? '<p class="meta">' + esc(report.evidence) + "</p>" : "")
            + '<p class="entities">Entities: ' + esc(report.entities) + "</p>"
            + '<p class="meta">Submitted ' + esc((report.submitted || "").replace("T", " ").slice(0, 16)) + "</p>"
            + '<div class="review-actions">'
            + '<button type="button" class="cta approve">Approve</button>'
            + '<button type="button" class="cta reject">Reject</button>'
            + "</div>"
            + '<div class="pair-editor" hidden>'
            + "<p class='field-hint'>Which relationships does the evidence actually support?</p>"
            + '<div class="pair-rows"></div>'
            + '<button type="button" class="text-button add-pair">Add a connection</button>'
            + "</div>"
            + "</div>");

        const pairEditor = card.querySelector(".pair-editor");
        const pairRows = card.querySelector(".pair-rows");
        const approveButton = card.querySelector(".approve");

        // One Approve button, two states: first click opens the pair
        // editor (reviewer picks the evidence-supported connections),
        // then it becomes "Approve report" and submits.
        approveButton.addEventListener("click", async function () {
            if (pairEditor.hidden) {
                pairEditor.hidden = false;
                // Only pre-add a row when a pair is actually possible;
                // a single-entity report supports no connections.
                if (pairRows.children.length === 0 && entityIds.length >= 2) {
                    addPairRow(pairRows, entityIds);
                }
                approveButton.textContent = "Approve report";
                return;
            }
            const pairs = [];
            let selfPair = false;
            pairRows.querySelectorAll(".pair-row").forEach(function (row) {
                const id1 = row.querySelector(".pair-a").value.trim();
                const id2 = row.querySelector(".pair-b").value.trim();
                if (id1 && id2) {
                    if (id1 === id2) {
                        selfPair = true;
                    } else {
                        pairs.push({ entityId1: id1, entityId2: id2 });
                    }
                }
            });
            if (selfPair) {
                window.alert("A connection needs two different entities — pick two distinct ones.");
                approveButton.disabled = false;
                approveButton.textContent = "Approve report";
                return;
            }
            approveButton.disabled = true;
            approveButton.textContent = "Approving…";
            const data = await api("/api/admin/review", { method: "POST",
                body: { reportId: report.reportId, decision: "APPROVE", connections: pairs } });
            if (data.success) {
                card.remove();
                if (!document.querySelector(".review-card")) {
                    renderPendingReports([]);
                }
            } else {
                approveButton.disabled = false;
                approveButton.textContent = "Approve report";
                window.alert(data.message);
            }
        });

        card.querySelector(".reject").addEventListener("click", async function () {
            const confirmed = window.confirm("Reject report " + report.reportId
                + "? Its connections will be removed from public intelligence.");
            if (!confirmed) return;
            const data = await api("/api/admin/review", { method: "POST",
                body: { reportId: report.reportId, decision: "REJECT" } });
            if (data.success) {
                card.remove();
                if (!document.querySelector(".review-card")) {
                    renderPendingReports([]);
                }
            } else {
                window.alert(data.message);
            }
        });

        card.querySelector(".add-pair").addEventListener("click", function () {
            addPairRow(pairRows, entityIds);
        });

        return card;
    }

    function addPairRow(pairRows, entityIds) {
        const options = entityIds.map(function (id) {
            return '<option value="' + esc(id) + '">' + esc(id) + "</option>";
        }).join("");
        const row = el(
            '<div class="pair-row">'
            + '<select class="pair-a">' + options + "</select>"
            + '<select class="pair-b">' + options + "</select>"
            + '<button type="button" class="remove-pair" aria-label="Remove this connection">×</button>'
            + "</div>");
        row.querySelector(".remove-pair").addEventListener("click", function () {
            row.remove();
        });
        pairRows.appendChild(row);
    }

    // ------------------------------------------------------------------
    // Boot
    // ------------------------------------------------------------------

    buildTriage();
    navigate();
})();
