package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.BillingCycle
import com.example.data.model.BookType
import com.example.data.model.ChallengeDurationType
import com.example.data.model.DebtDirection
import com.example.data.model.NetWorthCategory
import com.example.data.model.PaymentMethod
import com.example.data.model.RecurringFrequency
import com.example.data.model.SpendingChallengeType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TransactionType
import com.example.data.model.WalletType

class Converters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.EXPENSE)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod =
        runCatching { PaymentMethod.valueOf(value) }.getOrDefault(PaymentMethod.UPI)

    @TypeConverter
    fun fromWalletType(value: WalletType): String = value.name

    @TypeConverter
    fun toWalletType(value: String): WalletType =
        runCatching { WalletType.valueOf(value) }.getOrDefault(WalletType.CASH)

    @TypeConverter
    fun fromRecurringFrequency(value: RecurringFrequency): String = value.name

    @TypeConverter
    fun toRecurringFrequency(value: String): RecurringFrequency =
        runCatching { RecurringFrequency.valueOf(value) }.getOrDefault(RecurringFrequency.MONTHLY)

    @TypeConverter
    fun fromBookType(value: BookType): String = value.name

    @TypeConverter
    fun toBookType(value: String): BookType =
        runCatching { BookType.valueOf(value) }.getOrDefault(BookType.PERSONAL)

    @TypeConverter
    fun fromChallengeDurationType(value: ChallengeDurationType): String = value.name

    @TypeConverter
    fun toChallengeDurationType(value: String): ChallengeDurationType =
        runCatching { ChallengeDurationType.valueOf(value) }.getOrDefault(ChallengeDurationType.THIRTY_DAYS)

    @TypeConverter
    fun fromBillingCycle(value: BillingCycle): String = value.name

    @TypeConverter
    fun toBillingCycle(value: String): BillingCycle =
        runCatching { BillingCycle.valueOf(value) }.getOrDefault(BillingCycle.MONTHLY)

    @TypeConverter
    fun fromSubscriptionStatus(value: SubscriptionStatus): String = value.name

    @TypeConverter
    fun toSubscriptionStatus(value: String): SubscriptionStatus =
        runCatching { SubscriptionStatus.valueOf(value) }.getOrDefault(SubscriptionStatus.ACTIVE)

    @TypeConverter
    fun fromDebtDirection(value: DebtDirection): String = value.name

    @TypeConverter
    fun toDebtDirection(value: String): DebtDirection =
        runCatching { DebtDirection.valueOf(value) }.getOrDefault(DebtDirection.LENT)

    @TypeConverter
    fun fromSpendingChallengeType(value: SpendingChallengeType): String = value.name

    @TypeConverter
    fun toSpendingChallengeType(value: String): SpendingChallengeType =
        runCatching { SpendingChallengeType.valueOf(value) }.getOrDefault(SpendingChallengeType.NO_SPEND_DAYS)

    @TypeConverter
    fun fromNetWorthCategory(value: NetWorthCategory): String = value.name

    @TypeConverter
    fun toNetWorthCategory(value: String): NetWorthCategory =
        runCatching { NetWorthCategory.valueOf(value) }.getOrDefault(NetWorthCategory.CASH)
}
