package zed.rainxch.core.domain.model.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AiInterpretationCodecTest {
    @Test
    fun aJsonObjectWithFencesIsUnwrapped() {
        val content =
            "```json\n{\"summary\":\"看起来正常\",\"positives\":[\"维护活跃\"],\"risks\":[],\"advice\":\"自行判断\"}\n```"
        val parsed = AiInterpretationCodec.parse(content)
        assertEquals("看起来正常", parsed.summary)
        assertEquals(listOf("维护活跃"), parsed.positives)
        assertEquals(emptyList(), parsed.risks)
        assertEquals("自行判断", parsed.advice)
    }

    @Test
    fun proseAroundTheObjectAndExtraKeysAreTolerated() {
        val content = "Here you go: {\"summary\":\"s\",\"risks\":[\"r1\",\"r2\"],\"ignored\":1,\"positives\":\"not a list\"} done"
        val parsed = AiInterpretationCodec.parse(content)
        assertEquals("s", parsed.summary)
        assertEquals(listOf("r1", "r2"), parsed.risks)
        assertEquals(emptyList(), parsed.positives)
        assertEquals("", parsed.advice)
    }

    @Test
    fun nonJsonRepliesBecomeTheSummaryAndListsStayShort() {
        val prose = AiInterpretationCodec.parse("I cannot produce JSON today.")
        assertEquals("I cannot produce JSON today.", prose.summary)

        val many = (1..9).joinToString(",", "{\"summary\":\"s\",\"risks\":[", "]}") { "\"r$it\"" }
        assertEquals(AiInterpretationCodec.MAX_LIST_ITEMS, AiInterpretationCodec.parse(many).risks.size)
        val long = AiInterpretationCodec.parse("{\"summary\":\"${"x".repeat(5000)}\"}")
        assertEquals(AiInterpretationCodec.MAX_TEXT_LENGTH, long.summary.length)
    }

    @Test
    fun theUserMessageCarriesTheLanguageAndTheFactSheet() {
        val message = AiInterpretationCodec.userMessage("zh", "project: a/b")
        assertTrue(message.startsWith("language: zh\n"))
        assertTrue(message.endsWith("project: a/b"))
        assertEquals("language: en\n\nx", AiInterpretationCodec.userMessage("", "x"))
    }
}
