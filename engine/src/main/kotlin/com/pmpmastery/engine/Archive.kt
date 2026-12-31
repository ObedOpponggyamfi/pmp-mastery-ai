package com.pmpmastery.engine

/** Exam periods. Dates and weights describe the public exam outlines; no past exam papers are involved. */
enum class Era(val years: String, val title: String, val summary: String, val shape: String) {
    E2010("2010–2015", "Process-oriented era", "Questions leaned on process names, documents and calculations, organised by the project life cycle.",
        "Initiating, Planning, Executing, Monitoring and Controlling, Closing (about 13, 24, 30, 25 and 8%)."),
    E2016("2016–2020", "Shift towards situations and agile", "More questions asked what to do in a situation, and agile ideas appeared more often.",
        "The same five groups with revised tasks (about 13, 24, 31, 25 and 7%)."),
    E2021("2021–2025", "People, Process and Business Environment", "The exam moved to three domains and split roughly in half between predictive and agile or hybrid work. It ran into July 2026.",
        "People 42%, Process 50%, Business Environment 8%."),
    E2026("2026", "Current outline", "Business Environment grew sharply, and AI, sustainability and value appear in context. This is the exam from 9 July 2026.",
        "People 33%, Process 41%, Business Environment 26%.");
    companion object { fun ofYear(y: Int) = when { y <= 2015 -> E2010; y <= 2020 -> E2016; y <= 2025 -> E2021; else -> E2026 } }
}

object Archive {
    val TOPICS = listOf("Risk", "Procurement", "Quality", "Scope", "Schedule", "Cost", "Stakeholders", "Communication", "Leadership", "Agile", "Integration", "Business")
    /** The topic of a current-outline question, from its task. Agile questions on general tasks count as Agile. */
    fun topic(task: String, approach: Approach): String = when (task) {
        "R10", "B4" -> "Risk"; "R4" -> "Procurement"; "R7" -> "Quality"; "R2" -> "Scope"; "R5" -> "Schedule"; "R3", "R8" -> "Cost"
        "P4", "P5" -> "Stakeholders"; "P6", "P7" -> "Communication"; "P1", "P2", "P3", "P8" -> "Leadership"
        else -> if (approach == Approach.AGILE) "Agile" else if (task.startsWith("B")) "Business" else "Integration"
    }
}
