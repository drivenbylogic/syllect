# Syllect User Guide — How to Use Each Module

Syllect turns a research goal (for example, *"Find mid-market fintech companies in Europe using Stripe"*) into structured, evidence-backed results.

---

## How the Modules Fit Together (Quick Flow)

```text
1. Projects   -> Create a workspace for your goal and criteria
2. Runs       -> Launch a research run for that project
3. Workflows  -> (Automated or manual) execute multi-step tasks (search, fetch, extract)
4. Sources    -> Inspect discovered URLs and fetched web pages
5. Documents  -> Read cleaned text, chunks, and structured extractions from sources
6. Entities   -> Review resolved companies/organizations and their evidence claims
7. Outcomes   -> Generate dossiers, set up change monitors, and bookmark saved items
8. Results    -> Review scored & ranked leads, approve/reject them, and export CSV/JSON
```

Meanwhile, **Overview** gives you a live summary, **AI Studio** helps plan queries and synthesize briefs, **Capabilities** shows the building blocks workflows can run, and **Settings** manages your account session.

---

## 1. Overview (`/`)
**What it is:** Your home dashboard.
**When to use it:** Every time you sign in to see what is happening across your workspace.
**How to use it:**
1. Check your summary counts (recent projects and recent research runs).
2. Click **Create Project** (or a recent project/run card) to jump straight into active work.

---

## 2. Projects (`/projects`)
**What it is:** Folders/workspaces that group research runs, targets, and scoring goals around one topic.
**When to use it:** At the start of any new research or lead-generation campaign.
**How to use it:**
1. Click **Create Project** and give it a name and description (e.g., *"EU SaaS Prospects"*).
2. Open a project to view its details, edit or delete it, or use **Plan Research Run** to start a new run inside it.

---

## 3. Runs (`/runs`)
**What it is:** Individual research executions tied to a project.
**When to use it:** Whenever you want to track a specific search/qualification pass and its status.
**How to use it:**
1. Start a run from a project's **Plan Research Run** form (or inspect existing runs here).
2. Filter or browse runs by status (`PENDING`, `RUNNING`, `COMPLETED`, `FAILED`) and open a run to inspect its progress.

---

## 4. Workflows (`/workflows`)
**What it is:** The execution engine that runs multi-step task pipelines (DAGs — Directed Acyclic Graphs) such as *search -> fetch -> extract -> qualify*.
**When to use it:** When you want to run or monitor automated multi-step jobs, inspect logs, or cancel a running job.
**How to use it:**
1. Click **Launch Workflow DAG** to submit a workflow by choosing capabilities and node dependencies.
2. Click any workflow row to open its detail page (`/workflows/:id`), where you can:
   - View each node's status (`PENDING`, `RUNNING`, `COMPLETED`, `FAILED`, `CANCELLED`).
   - Read **Execution Logs** to see what happened at each step.
   - Click **Cancel** to stop a running workflow and its pending tasks.

---

## 5. Sources (`/sources`)
**What it is:** The catalog of discovered web URLs and fetched pages.
**When to use it:** When you want to see which websites were found, whether they were fetched successfully, or why a URL was skipped/blocked.
**How to use it:**
1. Browse discovered sources and their acquisition status (`DISCOVERED`, `FETCHED`, `FAILED`, `BLOCKED`).
2. Check the domain, source URL, and snippet to verify where information came from.

---

## 6. Documents (`/documents`)
**What it is:** Cleaned, normalized text and structured extractions produced from fetched sources.
**When to use it:** When you want to read the extracted content from a web page without HTML clutter.
**How to use it:**
1. Browse the list of processed documents.
2. Click a document to open its detail view (`/documents/:id`) and inspect:
   - **Structured Extraction** (key fields extracted from the page)
   - **Normalized Text Preview** (clean readable text and chunks)

---

## 7. Entities (`/entities`)
**What it is:** Resolved real-world organizations/companies discovered across documents, along with **evidence claims** linked back to their sources.
**When to use it:** When you want to review company profiles, resolve duplicate candidates, or verify facts.
**How to use it:**
1. Browse resolved organizations, or click **New Organization** to add one manually.
2. Review any **Entity Candidates** (accept/merge or reject potential duplicates).
3. Click an entity to open its detail page (`/entities/:id`) where you can:
   - Inspect **Claims & Provenance** (every fact linked to its source).
   - Click **Verify** to run verification checks.
   - Use **Add Claim** to attach a manual fact or note.

---

## 8. Outcomes (`/outcomes`)
**What it is:** Actionable outputs built on top of entities and evidence: **Dossiers**, **Monitors**, and **Saved Items**.
**When to use it:** When you want a written intelligence brief, ongoing change tracking, or a shortlist.
**How to use it:**
- **Dossiers:** Generate or view structured intelligence briefs for an entity.
- **Monitors:** Create recurring watchlists on entities/URLs to detect changes over time.
- **Saved Items:** Bookmark important entities, results, or documents for quick follow-up.

---

## 9. Results (`/results`)
**What it is:** Scored and ranked qualification results (e.g., *Qualified*, *Needs Review*, *Disqualified*) with human-in-the-loop review and export.
**When to use it:** When you want to review the final scored leads, see *why* they scored high or low, override/approve decisions, and export data.
**How to use it:**
1. Filter results by qualification status, review status, or minimum score.
2. Click a result to open its detail page (`/results/:id`) and inspect **Score Breakdown** and evidence.
3. Use **Operator Review** to approve, reject, or add review notes.
4. Export your filtered results as **CSV** or **JSON**.

---

## 10. AI Studio (`/ai`)
**What it is:** The AI planning, query-refinement, and synthesis workspace (with cost/usage tracking and deterministic fallback when no LLM key is configured).
**When to use it:** When you want AI help generating a research plan, refining search queries, or reviewing recent AI plans and token/cost usage.
**How to use it:**
1. Enter a research goal or prompt to generate a structured AI plan.
2. Review **Recent AI Plans** and usage/cost metrics directly on the page.

---

## 11. Capabilities (`/capabilities`)
**What it is:** A read-only registry of all modular actions the workflow engine can execute (such as `core.echo`, `core.delay`, `core.merge`, search discovery, HTTP fetch, document processing, and qualification).
**When to use it:** Before building a custom workflow DAG, so you know the exact capability IDs and required input fields.
**How to use it:**
1. Browse the capability cards to see each capability's ID, version, description, input fields, and output fields.

---

## 12. Settings (`/settings`)
**What it is:** Your account and session settings page.
**When to use it:** To check who is currently signed in or to sign out.
**How to use it:**
1. View your display name and account details.
2. Click **Sign out** (logout) to end your current session.
