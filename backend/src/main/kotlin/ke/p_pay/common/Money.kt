package ke.p_pay.common

import java.math.BigDecimal
import java.math.RoundingMode

object Money {
    private const val SUBUNIT_MULTIPLIER = 100L

    fun kesToSubunits(amountKes: Long): Long {
        require(amountKes >= 0) { "Amount in KES must not be negative" }
        return Math.multiplyExact(amountKes, SUBUNIT_MULTIPLIER)
    }

    fun subunitsToKesExactOrNull(subunits: Long): Long? {
        if (subunits < 0) return null
        if (subunits % SUBUNIT_MULTIPLIER != 0L) return null
        return subunits / SUBUNIT_MULTIPLIER
    }

    fun calculateWaterAmountKes(waterUnits: Int, ratePerUnitKes: Int): Int {
        require(waterUnits >= 0) { "Water units must not be negative" }
        require(ratePerUnitKes >= 0) { "Water rate per unit must not be negative" }
        val product = BigDecimal.valueOf(waterUnits.toLong())
            .multiply(BigDecimal.valueOf(ratePerUnitKes.toLong()))
            .setScale(0, RoundingMode.HALF_UP)
        return product.intValueExact()
    }
}
