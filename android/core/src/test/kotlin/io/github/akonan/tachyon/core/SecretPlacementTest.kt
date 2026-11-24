package io.github.akonan.tachyon.core

import io.github.akonan.tachyon.core.action.Action
import io.github.akonan.tachyon.core.action.ActionResult
import io.github.akonan.tachyon.core.action.ActionRunner
import io.github.akonan.tachyon.core.action.BuiltinCommand
import io.github.akonan.tachyon.core.action.RunContext
import io.github.akonan.tachyon.core.action.RunnerHost
import io.github.akonan.tachyon.core.catalog.AppResolver
import io.github.akonan.tachyon.core.config.ConfigLoader
import io.github.akonan.tachyon.core.config.ConfigParser
import io.github.akonan.tachyon.core.config.Severity
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.template.Template
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** `{secret:NAME}` is only accepted where it cannot be shown, copied or handed to another app. */
class SecretPlacementTest {

    private fun errors(override: String) =
        ConfigLoader.load(Assets.defaultConfig, override).issues.filter { it.severity == Severity.ERROR }

    private fun action(json: String) = """{"actions": [{"id": "x", "title": "X", "keyword": "x", "action": $json}]}"""

    private fun assertRejected(json: String, path: String) {
        val errs = errors(action(json))
        val e = errs.singleOrNull { it.message == ConfigParser.SECRET_PLACEMENT }
        assertTrue(e != null, "expected a secret placement error for $json, got:\n${errs.joinToString("\n")}")
        assertEquals(path, e!!.path)
    }

    @Test
    fun secretsAreRejectedOutsideHttpActions() {
        val a = "$.actions[0].action"
        assertRejected("""{"type": "message", "text": "token is {secret:tok}"}""", "$a.text")
        assertRejected("""{"type": "copy", "text": "{secret:tok}"}""", "$a.text")
        assertRejected("""{"type": "openUrl", "url": "https://x/?k={secret:tok:url}"}""", "$a.url")
        assertRejected("""{"type": "calculate", "expression": "{secret:n}"}""", "$a.expression")
        assertRejected("""{"type": "intent", "action": "android.intent.action.VIEW", "data": "x://{secret:tok}"}""", "$a.data")
        assertRejected("""{"type": "intent", "action": "a.B", "extras": {"t": "{secret:tok}"}}""", "$a.extras.t")
        assertRejected("""{"type": "intent", "action": "a.B", "extras": {"t": {"string": "{secret:tok}"}}}""", "$a.extras.t.string")
        assertRejected("\"url:https://x/{secret:tok}\"", a)
        assertRejected("\"https://x/{secret:tok}\"", a)
        assertRejected("\"obsidian://new?t={secret:tok}\"", a)
        assertRejected("\"calc:{secret:n}\"", a)
        // inside a sequence, the error names the step
        assertRejected("""["builtin:goHome", {"type": "message", "text": "{secret:tok}"}]""", "$a[1].text")
    }

    @Test
    fun rejectedActionIsDroppedNotRunWithoutTheBadPart() {
        val r = ConfigLoader.load(Assets.defaultConfig, action("""{"type": "intent", "action": "a.B", "extras": {"t": "{secret:tok}"}}"""))
        assertNull(r.config.actions.firstOrNull { it.id == "x" })
    }

    @Test
    fun secretsElsewhereInConfigAreRejected() {
        assertTrue(errors("""{"gestures": {"swipeLeft": "url:https://x/{secret:tok}"}}""").any { it.path == "$.gestures.swipeLeft" && it.message == ConfigParser.SECRET_PLACEMENT })
        assertTrue(errors("""{"home": {"pins": [{"label": "P", "action": {"type": "message", "text": "{secret:t}"}}]}}""").any { it.message == ConfigParser.SECRET_PLACEMENT })
        assertTrue(errors("""{"search": {"fallbacks": [{"title": "F", "action": {"type": "copy", "text": "{secret:t}"}}]}}""").any { it.message == ConfigParser.SECRET_PLACEMENT })
    }

    @Test
    fun secretsAreAllowedInHttpUrlHeadersAndBody() {
        val errs = errors(
            action("""{"type": "http", "url": "{secret:u}", "headers": {"Authorization": "Bearer {secret:t}"}, "body": "{\"k\": \"{secret:b:json}\"}"}"""),
        )
        assertEquals(emptyList<Any>(), errs, errs.joinToString("\n"))
    }

    @Test
    fun bundledConfigsStillParseCleanly() {
        for (text in listOf(Assets.defaultConfig, Assets.bundledConfig)) {
            val errs = ConfigLoader.load(text, null).issues.filter { it.severity == Severity.ERROR }
            assertEquals(emptyList<Any>(), errs, errs.joinToString("\n"))
        }
    }

    // ------------------------------------------------------------------ HTTP status label

    private class Host(private val titles: Map<String, String>, private val actions: Map<String, Action>) : RunnerHost {
        override fun resolver() = AppResolver(emptyList())
        override fun customAction(id: String): Action? = actions[id]
        override fun customActionTitle(id: String): String? = titles[id]
        override fun switchMode(id: String): ActionResult = ActionResult.Ok()
        override fun coreBuiltin(command: BuiltinCommand, argument: String?): ActionResult? = null
    }

    private fun http(url: String) = Action.Http("POST", Template.compile(url), emptyMap(), null, null, 1000, false, null)

    @Test
    fun httpRequestCarriesTitleAndWhetherTheUrlIsSecret() {
        val exec = FakeExecutor()
        val agent = http("{secret:agent_url}")
        val runner = ActionRunner(exec, MapSecrets(mapOf("agent_url" to "https://agent.example.ts.net/v1")), Host(mapOf("agent" to "Ask agent"), mapOf("agent" to agent)))

        // from a pin / gesture: a ref, no selection -> the custom action's title
        runner.run(Action.Ref("agent"), RunContext())
        assertTrue(exec.http.last().urlFromSecret)
        assertEquals("Ask agent", exec.http.last().title)

        // from a search row: the row's title
        runner.run(agent, RunContext("hi", SelectionInfo("custom:agent", "Ask agent", null)))
        assertEquals("Ask agent", exec.http.last().title)

        // nothing to name it by: the executor falls back to "Request"
        runner.run(agent, RunContext())
        assertNull(exec.http.last().title)
        assertTrue(exec.http.last().urlFromSecret)

        // a plain URL may be labelled by its host
        runner.run(http("https://example.com/hook"), RunContext())
        assertFalse(exec.http.last().urlFromSecret)
    }
}
