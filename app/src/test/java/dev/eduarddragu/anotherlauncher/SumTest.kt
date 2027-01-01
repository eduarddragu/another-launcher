package dev.eduarddragu.anotherlauncher

import dev.eduarddragu.anotherlauncher.domain.sum
import org.junit.Assert.assertEquals
import org.junit.Test

class SumTest {
  private fun check(vararg sums: Pair<String, String?>) = sums.forEach { (typed, result) -> assertEquals(typed, result, sum(typed)) }

  @Test fun worksOut() = check("2+3*4" to "14", "(2+3)*4" to "20", "0.1+0.2" to "0.3", "10/4" to "2.5", "8-3-2" to "3", "2*-3" to "-6", "-5+2" to "-3", "1/3" to "0.333333333333", "1000000*1000000" to "1000000000000", "5-5" to "0")

  @Test fun takesWhatTheKeyboardWrites() = check("12,50 x 3" to "37,5", "3×4" to "12", "9÷3" to "3", "9:3" to "3", "7−2" to "5")

  @Test fun percentages() = check("80-20%" to "64", "100+22%" to "122", "50*20%" to "10", "20%" to "0.2", "100+50*10%" to "105")

  @Test fun halfWritten() = check("12+" to null, "12+3*" to "15", "2*(3+4" to "14", "1+2," to "3", "2*(" to null)

  @Test fun notASum() = check("" to null, "42" to null, "-" to null, "gmail" to null, "x" to null, "7-Eleven" to null, "C++" to null, "1/0" to null, "2++" to null, "1..2+1" to null, "()" to null, "3)+1" to null, "%5+1" to null, "1.2.3+1" to null, "(".repeat(5000) + "1+1" to null)
}
