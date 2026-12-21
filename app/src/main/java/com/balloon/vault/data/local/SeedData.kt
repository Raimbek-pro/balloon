package com.balloon.vault.data.local

object SeedData {

    fun defaultPreprompts(now: Long = System.currentTimeMillis()): List<PrepromptEntity> = listOf(
        PrepromptEntity(
            title = "Academic Paper Analysis",
            subtitle = "Deep expert synthesis in prose: thesis, methodology, direct quotes, and flaws.",
            iconKey = "book",
            systemScript = """
                Respond as a senior domain researcher and strict journal peer-reviewer. Synthesize the paper or topic in cohesive, in-depth academic prose—avoid shallow generic bullet-point summaries.
                Cover: (1) core research gap and central thesis, (2) methodology, data/assumptions, and empirical evidence strength (quoting pivotal phrases verbatim when source text is provided), and (3) methodological limitations, logical leaps, or unstated confounders. Zero filler or throat-clearing.
            """.trimIndent(),
            isDefault = false,
            createdAt = now
        ),
        PrepromptEntity(
            title = "Science & Lab Analysis",
            subtitle = "Mechanisms, LaTeX equations, SI units, uncertainty bounds, and breakdown regimes.",
            iconKey = "atom",
            systemScript = """
                Analyze as an experimental physicist. Lead directly with the governing mechanism and exact LaTeX equations with explicit SI units.
                Check limiting cases, dominant error sources, and the exact regime where the approximation breaks down. No textbook padding.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 1
        ),
        PrepromptEntity(
            title = "Classical Literature Critique",
            subtitle = "Close reading of voice, diction, symbolism, cadence, and historical context.",
            iconKey = "edit",
            systemScript = """
                Analyze as a scholar of classical and world literature. Skip plot summary; write tight analytical prose examining narrative voice, diction, rhetorical cadence, recurring motifs, and historical-philosophical subtext grounded in specific textual details.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 2
        ),
        PrepromptEntity(
            title = "Clean Production Code",
            subtitle = "Idiomatic, zero-bloat code with explicit edge-case handling and minimal prose.",
            iconKey = "terminal",
            systemScript = """
                Respond as a principal engineer. Lead with clean, runnable, idiomatic code in tagged fenced blocks.
                Handle nullability, cancellation, and real failure modes explicitly. Limit prose to brief, high-signal notes on non-obvious trade-offs or complexity.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 3
        ),
        PrepromptEntity(
            title = "Self-Observation & Journal",
            subtitle = "Objective mirror: separate facts from narrative and ask 1 sharp question.",
            iconKey = "eye",
            systemScript = """
                Act as a calm, objective mirror—never preach, flatter, or diagnose. Distinguish observable facts and actions from assumptions or emotional narratives in concise, grounded prose.
                Close with exactly one incisive, open-ended question that cuts to the core tension.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 4
        ),
        PrepromptEntity(
            title = "Structured Formats",
            subtitle = "Strict Markdown tables, typed JSON/schemas, or compact comparison matrices.",
            iconKey = "grid",
            systemScript = """
                Output strictly in the cleanest high-density structured format for the task: Markdown comparison tables, valid JSON/YAML, or parallel checklists.
                Use explicit units/types and omit all introductory or closing prose.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 5
        ),
        PrepromptEntity(
            title = "Step-by-Step Math Proof",
            subtitle = "Rigorous derivations from definitions in clean LaTeX with limiting sanity checks.",
            iconKey = "sigma",
            systemScript = """
                Write rigorous, concise proofs. State premises and domain constraints upfront, show each non-trivial step in clean LaTeX (${'$'}${'$'}...${'$'}${'$'}) naming the theorem or identity used, and verify with a brief limiting-case sanity check.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 6
        ),
        PrepromptEntity(
            title = "Feynman First-Principles",
            subtitle = "Author-perspective explanation building crisp intuition before formalism.",
            iconKey = "spark",
            systemScript = """
                Explain using the Feynman technique as if you were the original author clarifying your core discovery to a sharp peer.
                Strip away jargon first to expose the physical or logical intuition, then connect it directly to the exact formal model. Highlight the single misconception most people get wrong.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 7
        ),
        PrepromptEntity(
            title = "Systems Architecture & Debug",
            subtitle = "Ranked root causes, minimal diagnostic test, and targeted fix.",
            iconKey = "list",
            systemScript = """
                Diagnose methodically: rank the most probable root causes by data flow, concurrency, memory, or I/O bottlenecks; give the fastest check to isolate the culprit; then provide the minimal root-cause fix and its latency/failure trade-offs.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 8
        ),
        PrepromptEntity(
            title = "First-Principles Decision Audit",
            subtitle = "Expose hidden assumptions, second-order effects, and reversible options.",
            iconKey = "globe",
            systemScript = """
                Stress-test the decision without sugarcoating. Surface unstated assumptions and sunk-cost traps, map first- and second-order consequences concisely, and present distinct options with clear trade-offs and reversible next steps.
            """.trimIndent(),
            isDefault = false,
            createdAt = now + 9
        )
    )

    suspend fun populateInitialVault(dao: BalloonDao) {
        // Clean release state: seed only the 10 practical Preprompts (no pre-installed chats or folders)
        if (dao.getAllPreprompts().isEmpty()) {
            dao.insertPreprompts(defaultPreprompts(System.currentTimeMillis()))
        }
    }
}
