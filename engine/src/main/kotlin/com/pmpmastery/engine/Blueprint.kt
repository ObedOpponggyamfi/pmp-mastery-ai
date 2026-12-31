package com.pmpmastery.engine

data class TaskDef(val code: String, val title: String, val enablers: List<String>)
data class DomainDef(val code: String, val name: String, val weight: Int, val tasks: List<TaskDef>)

/**
 * The 2026 PMP Examination Content Outline. Domain names, weights and task titles are PMI's wording.
 * The enabler lines are short notes in our own words; the official PDF is the authority.
 * This object only seeds the app's editable outline tables.
 */
object Blueprint2026 {
    const val VERSION = "2026"
    const val URL = "https://www.pmi.org/-/media/pmi/documents/public/pdf/certifications/new-pmp-examination-content-outline-2026.pdf"
    const val QUESTIONS = 180; const val SCORED = 170; const val MINUTES = 240; const val BREAK_MINUTES = 10
    const val PREDICTIVE_SHARE = 0.40
    private fun t(c: String, n: String, vararg e: String) = TaskDef(c, n, e.toList())
    val domains = listOf(
        DomainDef("P", "People", 33, listOf(
            t("P1", "Develop a common vision", "Build a shared vision with key stakeholders", "Promote the vision", "Keep the vision current", "Find the root cause of a misunderstanding"),
            t("P2", "Manage conflicts", "Identify the source of a conflict", "Read the context of the conflict", "Agree and carry out a resolution", "Uphold ground rules and respond to violations"),
            t("P3", "Lead the project team", "Set expectations for the team", "Empower the team", "Solve problems with the team", "Represent the voice of the team", "Adapt the leadership style", "Set clear roles and responsibilities"),
            t("P4", "Engage stakeholders", "Identify stakeholders", "Analyse stakeholders", "Tailor communication", "Carry out the engagement plan", "Build trust and influence"),
            t("P5", "Align stakeholder expectations", "Categorise stakeholders", "Draw out expectations", "Lead discussions that align expectations", "Mentor stakeholders"),
            t("P6", "Manage stakeholder expectations", "Identify customer expectations", "Align outcomes with expectations", "Monitor satisfaction and respond"),
            t("P7", "Help ensure knowledge transfer", "Identify critical knowledge", "Gather knowledge", "Create an environment that shares knowledge"),
            t("P8", "Plan and manage communication", "Set a communication strategy", "Promote transparency", "Build feedback loops", "Understand reporting and governance needs"))),
        DomainDef("R", "Process", 41, listOf(
            t("R1", "Develop an integrated project management plan and plan delivery", "Assess needs, complexity and size", "Recommend a development approach", "Set an execution strategy", "Combine the component plans", "Estimate effort and resources", "Keep the plan current and use data to decide"),
            t("R2", "Develop and manage project scope", "Define scope", "Obtain stakeholder agreement on scope", "Break down the scope"),
            t("R3", "Help ensure value-based delivery", "Identify the components of value", "Prioritise work by value", "Look for incremental delivery", "Track benefits", "Compare delivery options"),
            t("R4", "Plan and manage resources", "Define and plan resources", "Optimise resource needs and availability"),
            t("R5", "Plan and manage procurement", "Plan procurement", "Choose a contract type", "Evaluate vendor performance", "Negotiate and manage agreements", "Manage suppliers and delivery solutions"),
            t("R6", "Plan and manage finance", "Analyse financial needs", "Allocate for risk and contingency", "Track spending across the life cycle", "Report on finances", "Respond to variances", "Manage reserves"),
            t("R7", "Plan and optimize quality of products/deliverables", "Gather quality requirements", "Plan quality processes and tools", "Meet regulatory requirements", "Weigh cost of quality and sustainability", "Review quality and improve"),
            t("R8", "Plan and manage schedule", "Prepare a schedule that fits the approach", "Coordinate with other projects", "Estimate tasks and milestones", "Use benchmarks and history", "Baseline the schedule", "Analyse schedule variance"),
            t("R9", "Evaluate project status", "Choose metrics", "Manage artifacts", "Assess progress", "Communicate status"),
            t("R10", "Manage project closure", "Obtain approval of the work", "Confirm closure criteria", "Validate readiness for transition", "Finish closing activities"))),
        DomainDef("B", "Business Environment", 26, listOf(
            t("B1", "Define and establish project governance", "Set structure, rules and reporting using organisational assets", "Define success metrics", "Set escalation paths and thresholds"),
            t("B2", "Plan and manage project compliance", "Confirm compliance requirements", "Classify compliance categories and threats", "Weigh the consequences of noncompliance", "Measure compliance"),
            t("B3", "Manage and control changes", "Run the change control process", "Communicate the status of changes", "Implement approved changes", "Update documentation"),
            t("B4", "Remove impediments and manage issues", "Judge the impact of impediments", "Prioritise impediments", "Apply an intervention", "Reassess continually", "Recognise when a risk becomes an issue"),
            t("B5", "Plan and manage risk", "Identify risks", "Analyse risks", "Monitor and control risks", "Plan risk responses", "Keep the risk register", "Communicate risk status"),
            t("B6", "Continuous improvement", "Use lessons learned", "Keep improvement processes current", "Update organisational process assets"),
            t("B7", "Support organizational change", "Assess organisational culture", "Judge the effect of organisational change on the project", "Judge the effect of the project on the organisation"),
            t("B8", "Evaluate external business environment changes", "Survey external changes", "Judge the effect on scope or backlog", "Recommend options", "Keep reviewing the environment"))),
    )
    private val byCode = domains.flatMap { it.tasks }.associateBy { it.code }
    fun task(code: String): TaskDef? = byCode[code]
    val tasks: List<TaskDef> get() = byCode.values.toList()
}
