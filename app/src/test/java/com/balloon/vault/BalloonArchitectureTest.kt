package com.balloon.vault

import com.balloon.vault.data.local.FolderEntity
import com.balloon.vault.data.local.MessageEntity
import com.balloon.vault.data.local.PrepromptEntity
import com.balloon.vault.data.local.SavedCardEntity
import com.balloon.vault.data.local.SeedData
import com.balloon.vault.data.remote.GeminiApiClient
import com.balloon.vault.data.remote.GeminiStreamEvent
import com.balloon.vault.data.remote.TokenValidationResult
import com.balloon.vault.domain.ContextWindowManager
import com.balloon.vault.ui.components.LatexParser
import com.balloon.vault.ui.components.MathNode
import com.balloon.vault.ui.components.MessageMarkdownParser
import com.balloon.vault.ui.components.ParsedMessageBlock
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalloonArchitectureTest {

    @Test
    fun `seed preprompts provide 10 practical domain templates`() {
        val preprompts = SeedData.defaultPreprompts()
        assertEquals(10, preprompts.size)
        assertTrue(preprompts.any { it.title.contains("Science") })
        assertTrue(preprompts.any { it.title.contains("Classical Literature") })
        assertTrue(preprompts.any { it.title.contains("Production Code") })
        assertTrue(preprompts.any { it.title.contains("Self-Observation") })
        assertTrue(preprompts.any { it.title.contains("Structured Formats") })
    }

    @Test
    fun `context window manager injects vault context silently and normalizes multi-turn roles`() {
        val folder = FolderEntity(id = 1, name = "Physics & AI", layoutType = "formula_grid")
        val cards = listOf(
            SavedCardEntity(
                id = 10,
                folderId = 1,
                sourceChatId = 1,
                type = "formula",
                title = "Schrodinger",
                content = """i\hbar \frac{\partial \Psi}{\partial t} = \hat{H}\Psi"""
            )
        )
        val preprompt = PrepromptEntity(
            id = 1,
            title = "Science & Lab Analysis",
            iconKey = "atom",
            systemScript = "Always verify SI units."
        )

        val history = buildList {
            for (i in 1..14) {
                add(MessageEntity(id = (i * 2 - 1).toLong(), chatId = 1, role = "user", content = "Question $i about quantum Hamiltonian"))
                add(MessageEntity(id = (i * 2).toLong(), chatId = 1, role = "model", content = "Answer $i discussing wavefunctions"))
            }
            add(MessageEntity(id = 99, chatId = 1, role = "user", content = "Derive energy eigenstates from my saved Schrodinger formula"))
        }

        val req = ContextWindowManager.buildRequest(
            historyMessages = history,
            activePreprompt = preprompt,
            attachedFolder = folder,
            persistentContextEnabled = true,
            attachedFolderCards = cards,
            chatSavedHighlights = emptyList(),
            requestedAnswerMaxTokens = 2048,
            rollingWindowTurns = 8
        )

        val sysText = req.systemInstruction?.parts?.firstOrNull()?.text.orEmpty()
        assertTrue(sysText.contains("<vault_folder_context"))
        assertTrue(sysText.contains("Schrodinger"))
        assertTrue(sysText.contains("<active_preprompt"))
        assertTrue(sysText.contains("<earlier_conversation_digest>"))

        // Verify strict role alternation starting and ending with "user"
        assertEquals("user", req.contents.first().role)
        assertEquals("user", req.contents.last().role)
        for (i in 1 until req.contents.size) {
            assertFalse(req.contents[i].role == req.contents[i - 1].role)
        }
    }

    @Test
    fun `markdown parser strips raw sql backticks into syntax highlighted CodeBlock`() {
        val sample = """
            Here is the schema:

            ```sql
            CREATE TABLE saved_cards (
              id INTEGER PRIMARY KEY AUTOINCREMENT
            );
            ```

            And Heisenberg:
            $${'$'}\Delta x \cdot \Delta p \ge \frac{\hbar}{2}${'$'}$
        """.trimIndent()

        val blocks = MessageMarkdownParser.parse(sample)
        val codeBlock = blocks.filterIsInstance<ParsedMessageBlock.CodeBlock>().firstOrNull()
        assertNotNull(codeBlock)
        assertEquals("sql", codeBlock!!.language)
        assertFalse(codeBlock.rawCode.contains("```"))

        val formulaBlock = blocks.filterIsInstance<ParsedMessageBlock.DisplayFormula>().firstOrNull()
        assertNotNull(formulaBlock)
        assertTrue(formulaBlock!!.latex.contains("\\frac{\\hbar}{2}"))
    }

    @Test
    fun `markdown parser handles single-letter inline math, h3 headings, and horizontal dividers`() {
        val sample = """
            ---
            ### 4. The ImageNet Breakthrough
              * **Dropout:** Scales error ${'$'}L${'$'} with learning rate ${'$'}\eta${'$'} and weights ${'$'}w_{ij}${'$'}.
        """.trimIndent()
        val blocks = MessageMarkdownParser.parse(sample)
        assertTrue(blocks.any { it is ParsedMessageBlock.Divider })
        val heading = blocks.filterIsInstance<ParsedMessageBlock.Heading>().firstOrNull()
        assertNotNull(heading)
        assertFalse(heading!!.styled.text.contains("###"))
        val bullet = blocks.filterIsInstance<ParsedMessageBlock.BulletItem>().firstOrNull()
        assertNotNull(bullet)
        assertFalse(bullet!!.styled.text.contains("$"))
    }

    @Test
    fun `latex inline and block parsers eliminate raw latex syntax completely`() {
        val sample = """
            Inline paren math \( \frac{\partial L}{\partial w_{ij}} \) and space-padded ${'$'} \ket{\psi} \in \mathbb{C}^2 ${'$'} and radical ${'$'}\sqrt{a^2 + b^2}${'$'}.
            - Bullet with display math: \[ E = \sqrt{(pc)^2 + (mc^2)^2} \]
        """.trimIndent()
        val blocks = MessageMarkdownParser.parse(sample)
        val para = blocks.filterIsInstance<ParsedMessageBlock.Paragraph>().firstOrNull()
        assertNotNull(para)
        assertFalse("Raw \\frac leaked: ${para!!.styled.text}", para.styled.text.contains("\\frac"))
        assertFalse("Raw \\( leaked: ${para.styled.text}", para.styled.text.contains("\\("))
        assertFalse("Raw \\mathbb leaked: ${para.styled.text}", para.styled.text.contains("\\mathbb"))
        assertTrue(para.styled.text.contains("ℂ²"))
        assertTrue(para.styled.text.contains("√"))

        val displayFormula = blocks.filterIsInstance<ParsedMessageBlock.DisplayFormula>().firstOrNull()
        assertNotNull(displayFormula)
        assertTrue(displayFormula!!.latex.contains("\\sqrt"))

        val casesAst = LatexParser.parseCached("""f(x) = \begin{cases} x^2 & x \ge 0 \\ -x & x < 0 \end{cases}""")
        assertTrue(casesAst is MathNode.Row)

        // Regression test: "$1$" followed by Dirac delta inline LaTeX must NOT desynchronize "$" pairs
        val diracLine = "нормируются не на ${'$'}1${'$'}, а на дельта-функцию Дирака ${'$'}\\langle x | x' \\rangle = \\delta(x - x')${'$'} с размерностью ${'$'}\\text{м}^{-1}${'$'};"
        val diracBlocks = MessageMarkdownParser.parse(diracLine)
        val diracText = diracBlocks.filterIsInstance<ParsedMessageBlock.Paragraph>().first().styled.text
        assertFalse("Raw $ leaked: $diracText", diracText.contains("$"))
        assertFalse("Raw \\langle leaked: $diracText", diracText.contains("\\langle"))
        assertFalse("Raw \\delta leaked: $diracText", diracText.contains("\\delta"))
        assertFalse("Raw \\text leaked: $diracText", diracText.contains("\\text"))
        assertTrue(diracText.contains("⟨"))
        assertTrue(diracText.contains("δ"))
        assertTrue(diracText.contains("м⁻¹"))
    }

    @Test
    fun `latex parser builds fraction and script AST nodes cleanly`() {
        val node = LatexParser.parseCached("""G_{\mu\nu} + \Lambda g_{\mu\nu} = \frac{8\pi G}{c^4} T_{\mu\nu}""")
        assertTrue(node is MathNode.Row)
        val children = (node as MathNode.Row).children
        assertTrue(children.any { it is MathNode.Fraction })
        assertTrue(children.any { it is MathNode.Script })
    }

    @Test
    fun `live Gemini Helium validation and SSE streaming when test key provided`() = runBlocking {
        val testKey = System.getenv("BALLOON_TEST_API_KEY")?.trim().orEmpty()
        if (testKey.isEmpty()) return@runBlocking

        val client = GeminiApiClient()
        val validation = client.validateApiKey(testKey)
        assertTrue("Expected valid token, got $validation", validation is TokenValidationResult.Valid)

        val req = ContextWindowManager.buildRequest(
            historyMessages = listOf(
                MessageEntity(id = 1, chatId = 1, role = "user", content = "Reply with only the word HELIUM_OK")
            ),
            activePreprompt = null,
            attachedFolder = null,
            persistentContextEnabled = false,
            attachedFolderCards = emptyList(),
            chatSavedHighlights = emptyList(),
            requestedAnswerMaxTokens = 512,
            rollingWindowTurns = 12
        )

        val events = client.streamGenerateContent(testKey, req).toList()
        val completed = events.filterIsInstance<GeminiStreamEvent.Completed>().firstOrNull()
        assertNotNull(completed)
        assertTrue(completed!!.fullText.contains("HELIUM_OK", ignoreCase = true))
        assertTrue(completed.totalTokensUsed > 0)
    }
}
