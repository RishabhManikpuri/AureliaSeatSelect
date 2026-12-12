package com.aurelia.seatselect.core.domain.model

/** An amount in whole currency units. Formatting belongs to the presentation layer. */
data class Money(val amount: Int, val currency: String = "USD") : Comparable<Money> {
    operator fun plus(other: Money) = Money(amount + same(other).amount, currency)
    operator fun minus(other: Money) = Money(amount - same(other).amount, currency)
    override fun compareTo(other: Money) = amount.compareTo(same(other).amount)

    private fun same(other: Money): Money {
        require(other.currency == currency) { "Cannot mix $currency and ${other.currency}" }
        return other
    }
}
