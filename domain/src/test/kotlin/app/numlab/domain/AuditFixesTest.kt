package app.numlab.domain

import app.numlab.domain.export.ExportFormat
import app.numlab.domain.interp.InterpInput
import app.numlab.domain.interp.InterpMethod
import app.numlab.domain.interp.MAX_INTERP_POINTS
import app.numlab.domain.interp.PointRow
import app.numlab.domain.interp.Truth
import app.numlab.domain.interp.interpolate
import app.numlab.domain.model.DomainException
import app.numlab.domain.model.MotionPref
import app.numlab.domain.model.RunCodec
import app.numlab.domain.model.RunInput
import app.numlab.domain.model.ThemeMode
import app.numlab.domain.model.enumOrDefault
import app.numlab.domain.parser.ExprParser
import app.numlab.domain.parser.MAX_EXPR_DEPTH
import app.numlab.domain.parser.MAX_EXPR_LENGTH
import app.numlab.domain.roots.RootInput
import app.numlab.domain.roots.RootMethod
import app.numlab.domain.roots.StepTitle
import app.numlab.domain.roots.explainStep
import app.numlab.domain.roots.findBrackets
import app.numlab.domain.roots.solveRoot
import app.numlab.domain.roots.suggestBrackets
import app.numlab.domain.usecase.BuildExportUseCase
import kotlin.math.PI
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Regression tests for the Nov 2026 audit (#35). */
class AuditFixesTest {

    private fun eval(src: String, x: Double) = ExprParser.compileOrThrow(src).eval(x)

    /** Runs [block] on a small (1 MB) stack, like a phone's main thread. */
    private fun onSmallStack(block: () -> Unit) {
        var err: Throwable? = null
        val t = Thread(null, { try { block() } catch (e: Throwable) { err = e } }, "small-stack", 1L shl 20)
        t.start()
        t.join()
        err?.let { throw it }
    }

    // ---- #7: long or deeply nested f(x) ----

    @Test
    fun `long sums are rejected over the length cap and evaluate under it`() {
        val tooLong = List(3000) { "x" }.joinToString("+")
        val e = assertThrows(DomainException::class.java) { ExprParser.compileOrThrow(tooLong) }
        assertTrue(e.message.contains("too long"))
        val ok = List(MAX_EXPR_LENGTH / 2) { "x" }.joinToString("+")
        onSmallStack { assertEquals(MAX_EXPR_LENGTH / 2.0, ExprParser.compileOrThrow(ok).eval(1.0)) }
    }

    @Test
    fun `deep nesting is a domain error, not a StackOverflowError`() {
        onSmallStack {
            val parens = "(".repeat(MAX_EXPR_DEPTH + 1) + "x" + ")".repeat(MAX_EXPR_DEPTH + 1)
            assertTrue(ExprParser.compile(parens).exceptionOrNull() is DomainException)
            val minus = "-".repeat(MAX_EXPR_DEPTH + 1) + "x"
            assertTrue(ExprParser.compile(minus).exceptionOrNull() is DomainException)
            val pow = List(MAX_EXPR_DEPTH + 1) { "x" }.joinToString("^")
            assertTrue(ExprParser.compile(pow).exceptionOrNull() is DomainException)
            // Function arguments without brackets are counted too.
            assertTrue(ExprParser.compile("√".repeat(MAX_EXPR_LENGTH - 1) + "x").exceptionOrNull() is DomainException)
            // Ordinary nesting still works.
            assertEquals(2.0, eval("(".repeat(90) + "x" + ")".repeat(90), 2.0))
            assertEquals(2.0, eval("(".repeat(40) + "x" + ")".repeat(40), 2.0))
            assertEquals(2.0, eval("--x", 2.0))
        }
    }

    // ---- #31: whitespace separates names ----

    @Test
    fun `spaces separate names but not digits`() {
        assertEquals(2 * sin(2.0), eval("x sin(x)", 2.0), 1e-12)
        assertEquals(PI, eval("2 pi x", 0.5), 1e-12)
        assertEquals(sin(1.0), eval("sin x", 1.0), 1e-12)
        assertEquals(1001.0, eval("1 000 + x", 1.0))
        assertEquals(1.5e-3, eval("1.5e-3 + 0x", 7.0))
        assertEquals(-2.0, eval("x^3 - x - 2", -1.0))
        // A space inside a function name is an error, not a different function (log 10(x) ≠ log(10)·x).
        assertEquals("Write \"log10\" without a space", ExprParser.compile("log 10(x)").exceptionOrNull()?.message)
        assertEquals("Write \"log2\" without a space", ExprParser.compile("log 2(x)").exceptionOrNull()?.message)
        assertEquals(kotlin.math.ln(10.0) * 3, eval("ln 10 x", 3.0), 1e-12)
    }

    // ---- #11: comparison failure keeps the result ----

    private val line = listOf(PointRow("1", "0"), PointRow("2", "1"))

    @Test
    fun `undefined true f(x) at x_e keeps P(x_e) and reports why`() {
        val r = interpolate(InterpInput(InterpMethod.LAGRANGE, line, "0", Truth.FN, fx = "ln(x)"))
        assertEquals(-1.0, r.pxe, 1e-12)
        assertNull(r.metrics)
        assertEquals("Log of a non-positive number (ln(0))", r.truthError)
        assertNotNull(r.fTrue)
    }

    @Test
    fun `bad comparison input keeps the result`() {
        val badFn = interpolate(InterpInput(InterpMethod.NEWTON_DD, line, "1.5", Truth.FN, fx = "foo(x)"))
        assertEquals(0.5, badFn.pxe, 1e-12)
        assertEquals("Unknown symbol \"foo\"", badFn.truthError)
        val badValue = interpolate(InterpInput(InterpMethod.LAGRANGE, line, "1.5", Truth.VALUE, yTrue = ""))
        assertEquals("Enter a number for true value", badValue.truthError)
        val overflow = interpolate(InterpInput(InterpMethod.LAGRANGE, line, "1.5", Truth.VALUE, yTrue = "1e-310"))
        assertEquals(0.5, overflow.pxe, 1e-12)
        assertNull(overflow.metrics)
        assertNotNull(overflow.truthError)
        val fine = interpolate(InterpInput(InterpMethod.LAGRANGE, line, "1.5", Truth.FN, fx = "x - 1"))
        assertNull(fine.truthError)
        assertEquals(0.0, fine.metrics!!.abs, 1e-12)
    }

    // ---- #19: Newton near a domain edge / small scale ----

    @Test
    fun `Newton uses a one-sided slope at a domain edge`() {
        val r = solveRoot(RootInput(RootMethod.NEWTON, "sqrt(x) - 1", x0 = "0"))
        assertTrue(r.converged)
        assertEquals(1.0, r.root, 1e-5)
        // The Working pane names the difference that was actually used.
        val slope = explainStep(r, 1).lines.first { it.title == StepTitle.SLOPE }.formula
        assertTrue(slope.startsWith("f′(xₙ₋₁) ≈ (f(x+h) − f(x)) / h = "), slope)
        val central = explainStep(solveRoot(RootInput(RootMethod.NEWTON, "x^2 - 2", x0 = "1")), 1)
        assertTrue(central.lines.first { it.title == StepTitle.SLOPE }.formula.contains("(f(x+h) − f(x−h)) / 2h"))
    }

    @Test
    fun `Newton flat-slope check is relative to f(x)`() {
        val r = solveRoot(RootInput(RootMethod.NEWTON, "1e-13*(x-1)", x0 = "0"))
        assertTrue(r.converged)
        assertEquals(1.0, r.root, 1e-6)
        val flat = assertThrows(DomainException::class.java) { solveRoot(RootInput(RootMethod.NEWTON, "x^2+1", x0 = "0")) }
        assertTrue(flat.message.startsWith("f′(x) is about 0"))
    }

    // ---- #22: point cap ----

    @Test
    fun `interpolation caps the number of points`() {
        val rows = (0..MAX_INTERP_POINTS).map { PointRow("$it", "$it") }
        val e = assertThrows(DomainException::class.java) { interpolate(InterpInput(InterpMethod.LAGRANGE, rows, "1")) }
        assertEquals("Use at most $MAX_INTERP_POINTS data points", e.message)
        val ok = interpolate(InterpInput(InterpMethod.NEWTON_DD, rows.dropLast(1).take(10), "1.5"))
        assertEquals(1.5, ok.pxe, 1e-9)
    }

    // ---- #33: brackets outside [-10, 10] ----

    @Test
    fun `bracket suggestions widen when nothing is found in -10 to 10`() {
        val f = ExprParser.compileOrThrow("x - 50")
        assertTrue(findBrackets(f).isEmpty())
        val b = suggestBrackets(f)
        assertTrue(b.isNotEmpty())
        assertTrue(b.first().first <= 50.0 && 50.0 <= b.first().second)
        // Unchanged when [-10, 10] already has a sign change.
        val g = ExprParser.compileOrThrow("x^3 - x - 2")
        assertEquals(findBrackets(g), suggestBrackets(g))
        assertTrue(suggestBrackets(ExprParser.compileOrThrow("x^2 + 1")).isEmpty())
    }

    // ---- #12: exports follow the Decimals setting ----

    @Test
    fun `exports use the Decimals setting`() {
        val r = solveRoot(RootInput(RootMethod.BISECTION, "x^2 - 2", a = "1", b = "2", tol = "1e-10"))
        val export = BuildExportUseCase()
        assertEquals("x* ≈ 1.414", export(r, ExportFormat.PLAIN, 3))
        assertTrue(Regex("""x\^\{\*\} \\approx 1\.41421356\d\d""").matches(export(r, ExportFormat.LATEX, 10)))
        val p = interpolate(InterpInput(InterpMethod.LAGRANGE, line, "1.5"))
        assertTrue(export(p, ExportFormat.PLAIN, 3).startsWith("P(1.5) = 0.500\n"))
    }

    // ---- #8: undecodable rows and unknown enum names ----

    @Test
    fun `decodeOrNull and enumOrDefault never throw`() {
        val run = RunInput.Root(RootInput(RootMethod.NEWTON, "x^2 - 2", x0 = "1"))
        assertEquals(run, RunCodec.decodeOrNull(RunCodec.encode(run)))
        assertNull(RunCodec.decodeOrNull("{not json"))
        assertNull(RunCodec.decodeOrNull("""{"type":"root","input":{"method":"RENAMED","fx":"x"}}"""))
        assertNull(RunCodec.decodeOrNull(RunCodec.encode(run), schema = RunCodec.SCHEMA + 1))
        assertEquals(ThemeMode.DARK, enumOrDefault("DARK", ThemeMode.SYSTEM))
        assertEquals(ThemeMode.SYSTEM, enumOrDefault("SEPIA", ThemeMode.SYSTEM))
        assertEquals(MotionPref.SYSTEM, enumOrDefault(null, MotionPref.SYSTEM))
    }
}
