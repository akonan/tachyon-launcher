package io.github.akonan.tachyon.core.action

import io.github.akonan.tachyon.core.calc.Calculator
import io.github.akonan.tachyon.core.catalog.AppResolver
import io.github.akonan.tachyon.core.platform.ActionExecutor
import io.github.akonan.tachyon.core.platform.HttpRequest
import io.github.akonan.tachyon.core.platform.IntentRequest
import io.github.akonan.tachyon.core.platform.SecretStore
import io.github.akonan.tachyon.core.platform.SelectionInfo
import io.github.akonan.tachyon.core.template.Template
import io.github.akonan.tachyon.core.template.TemplateContext

/** Context for one run: the query argument and current selection. */
data class RunContext(val query: String = "", val selection: SelectionInfo? = null)

/** Hooks the runner needs from the engine (core-level effects). */
interface RunnerHost {
    fun resolver(): AppResolver
    fun customAction(id: String): Action?
    fun switchMode(id: String): ActionResult
    /** Core-handled builtins; return null to delegate to the platform executor. */
    fun coreBuiltin(command: BuiltinCommand, argument: String?): ActionResult?
    /** Title of the custom action [id], used to label HTTP status lines without the URL. */
    fun customActionTitle(id: String): String? = null
}

/**
 * Executes [Action]s: resolves app references, renders templates (query, clipboard, secrets),
 * evaluates calculator actions, expands refs/sequences, and delegates effects to the
 * [ActionExecutor]. Never throws.
 */
class ActionRunner(
    private val executor: ActionExecutor,
    private val secrets: SecretStore,
    private val host: RunnerHost,
) {
    fun run(action: Action, ctx: RunContext = RunContext()): ActionResult = try {
        runInner(action, ctx, 0, ctx.selection?.title)
    } catch (e: Exception) {
        // Exception messages of URL/IO failures can contain the rendered URL, which may carry
        // secrets: for actions that render secrets, report only the exception class. The config
        // parser only lets secrets into http actions, but actions built in code bypass it, so
        // every templated type is still checked here (this runs only on the exception path).
        val detail = if (usesSecrets(action)) e.javaClass.simpleName else e.message ?: e.javaClass.simpleName
        ActionResult.Error("${action.type} failed: $detail")
    }

    private fun usesSecrets(a: Action): Boolean = when (a) {
        is Action.Http -> a.secretNames.isNotEmpty()
        is Action.OpenUrl -> a.url.secretNames.isNotEmpty()
        is Action.Copy -> a.text.secretNames.isNotEmpty()
        is Action.Message -> a.text.secretNames.isNotEmpty()
        is Action.Calculate -> a.expression.secretNames.isNotEmpty()
        is Action.RawIntent -> a.data?.secretNames?.isNotEmpty() == true || a.extras.values.any { it is ExtraValue.Str && it.value.secretNames.isNotEmpty() }
        is Action.Sequence -> true // conservative: may contain any of the above
        is Action.Ref -> true
        else -> false
    }

    private fun templateContext(ctx: RunContext) = TemplateContext(
        query = ctx.query,
        selection = ctx.selection?.title,
        packageName = ctx.selection?.packageName,
        clipboardProvider = { executor.readClipboard() },
        secretProvider = { secrets.get(it) },
    )

    /** [title]: the nearest custom action's title (or the selected row's), for HTTP status lines. */
    private fun runInner(action: Action, ctx: RunContext, depth: Int, title: String?): ActionResult {
        if (depth > 16) return ActionResult.Error("Action nesting too deep")
        val tctx by lazy(LazyThreadSafetyMode.NONE) { templateContext(ctx) }
        fun render(t: Template): Pair<String?, ActionResult?> = when (val r = t.render(tctx)) {
            is Template.RenderResult.Ok -> r.text to null
            is Template.RenderResult.Missing -> null to ActionResult.Error(r.reason)
        }
        return when (action) {
            is Action.LaunchApp -> {
                val app = host.resolver().resolve(action.packageName, action.label, action.activity)
                    ?: return ActionResult.Error("App not installed: ${action.label ?: action.packageName}")
                executor.launchApp(app.packageName, app.activityName, app.userSerial)
            }
            is Action.LaunchShortcut -> {
                val pkg = action.packageName
                    ?: host.resolver().resolve(null, action.appLabel)?.packageName
                    ?: return ActionResult.Error("App not installed: ${action.appLabel}")
                executor.launchShortcut(pkg, action.shortcutId, 0)
            }
            is Action.OpenUrl -> {
                val (url, err) = render(action.url)
                err ?: executor.openUri(url!!, action.packageName)
            }
            is Action.RawIntent -> {
                var data: String? = null
                if (action.data != null) {
                    val (d, err) = render(action.data)
                    if (err != null) return err
                    data = d
                }
                val extras = LinkedHashMap<String, Any>()
                for ((k, v) in action.extras) {
                    extras[k] = when (v) {
                        is ExtraValue.Str -> { val (s, err) = render(v.value); if (err != null) return err; s!! }
                        is ExtraValue.Bool -> v.value
                        is ExtraValue.IntV -> v.value
                        is ExtraValue.LongV -> v.value
                        is ExtraValue.DoubleV -> v.value
                        is ExtraValue.StrList -> ArrayList(v.value)
                    }
                }
                executor.startIntent(
                    IntentRequest(action.action, data, action.mimeType, action.packageName, action.className, action.categories, extras, action.flags, action.target),
                )
            }
            is Action.Calculate -> {
                val (expr, err) = render(action.expression)
                if (err != null) return err
                val e = expr!!.trim().removePrefix("=").trim()
                val v = Calculator.evaluate(e) ?: return ActionResult.Error("Not a valid expression: $e")
                val text = Calculator.format(v)
                val r = executor.copyToClipboard(text)
                if (r is ActionResult.Ok) ActionResult.Ok("Copied $text") else r
            }
            is Action.Http -> {
                val (url, e1) = render(action.url)
                if (e1 != null) return e1
                if (!url!!.startsWith("https://") && !url.startsWith("http://")) {
                    // Never echo a URL rendered from a secret (e.g. a token pasted into agent_url).
                    val names = action.url.secretNames
                    return ActionResult.Error(if (names.isEmpty()) "Not an http(s) URL: $url" else "Not an http(s) URL (from secret ${names.joinToString(", ")})")
                }
                val headers = LinkedHashMap<String, String>()
                for ((k, t) in action.headers) {
                    val (v, e) = render(t)
                    if (e != null) return e
                    headers[k] = v!!
                }
                var body: String? = null
                if (action.body != null) {
                    val (b, e) = render(action.body)
                    if (e != null) return e
                    body = b
                }
                executor.http(
                    HttpRequest(
                        action.method, url, headers, body, action.contentType, action.timeoutMs, action.showResponse, action.successMessage,
                        title = title, urlFromSecret = action.url.secretNames.isNotEmpty(),
                    ),
                )
            }
            is Action.OpenSettings -> executor.openSettings(action.intentAction, null)
            is Action.Builtin -> {
                if (action.command.needsSelection && ctx.selection == null) {
                    return ActionResult.Error("${action.command.title} needs a selected item")
                }
                host.coreBuiltin(action.command, action.argument)
                    ?: executor.builtin(action.command, action.argument, ctx.selection)
            }
            is Action.SwitchMode -> host.switchMode(action.modeId)
            is Action.Sequence -> {
                var last: ActionResult = ActionResult.Ok()
                val messages = ArrayList<String>()
                for (a in action.actions) {
                    last = runInner(a, ctx, depth + 1, title)
                    when (last) {
                        is ActionResult.Ok -> last.message?.let(messages::add)
                        is ActionResult.Unsupported -> messages.add(last.message) // skip gracefully
                        is ActionResult.Error -> if (action.stopOnError) return last else messages.add(last.message)
                    }
                }
                ActionResult.Ok(messages.takeIf { it.isNotEmpty() }?.joinToString(" · "))
            }
            is Action.Ref -> {
                val target = host.customAction(action.id) ?: return ActionResult.Error("Unknown action \"${action.id}\"")
                runInner(target, ctx, depth + 1, host.customActionTitle(action.id) ?: title)
            }
            is Action.Copy -> {
                val (t, err) = render(action.text)
                err ?: executor.copyToClipboard(t!!)
            }
            is Action.Message -> {
                val (t, err) = render(action.text)
                err ?: executor.showMessage(t!!)
            }
            Action.None -> ActionResult.Ok()
        }
    }
}
