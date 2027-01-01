package dev.eduarddragu.anotherlauncher.domain

import java.math.BigDecimal
import java.math.MathContext

private val TOKENS = Regex("""\d+(?:[.,]\d+)?|[.,]\d+|[-+*/()%]""")

/** What a sum typed in the search comes to ("12,50*3"), or null when it isn't one. Half written it counts up to the last number, so the result doesn't blink. */
fun sum(typed: String): String? {
  // The length also keeps the brackets from nesting too deep.
  if (typed.length > 100) return null
  val text = typed.filterNot(Char::isWhitespace).lowercase().replace('×', '*').replace('x', '*').replace('÷', '/').replace(':', '/').replace('−', '-').trimEnd('+', '-', '*', '/', '(', '.', ',')
  val tokens = TOKENS.findAll(text).map { it.value }.toList()
  // Anything left out of the tokens is a word, and a number alone is its own result.
  if (tokens.joinToString("") != text || tokens.size < 2 || tokens.drop(1).none { it in "+-*/%" }) return null
  val result = runCatching { Sum(tokens).whole() }.getOrNull() ?: return null
  return result.round(MathContext(12)).stripTrailingZeros().toPlainString().let { if (',' in typed) it.replace('.', ',') else it }
}

private class Sum(private val tokens: List<String>) {
  private var at = 0
  private val round = MathContext.DECIMAL64

  private fun take(vararg wanted: String) = tokens.getOrNull(at)?.takeIf { it in wanted }?.also { at++ }

  fun whole() = terms().also { check(at == tokens.size) }

  private fun terms(): BigDecimal {
    var total = product()
    while (true) {
      val sign = take("+", "-") ?: return total
      val from = at
      var next = product()
      // "80-20%" takes a fifth off, as on any pocket calculator.
      if (at == from + 2 && tokens[at - 1] == "%") next = next.multiply(total, round)
      total = if (sign == "+") total.add(next, round) else total.subtract(next, round)
    }
  }

  private fun product(): BigDecimal {
    var total = factor()
    while (true) total = if ((take("*", "/") ?: return total) == "*") total.multiply(factor(), round) else total.divide(factor(), round)
  }

  private fun factor(): BigDecimal {
    if (take("-") != null) return factor().negate()
    var value = if (take("(") != null) terms().also { if (at < tokens.size) checkNotNull(take(")")) } else tokens[at++].replace(',', '.').toBigDecimal()
    while (take("%") != null) value = value.movePointLeft(2)
    return value
  }
}
