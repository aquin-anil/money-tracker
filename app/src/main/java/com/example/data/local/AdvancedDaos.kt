package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialBookDao {
    @Query("SELECT * FROM financial_books ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<FinancialBookEntity>>

    @Query("SELECT * FROM financial_books ORDER BY isDefault DESC, id ASC")
    suspend fun getAllOnce(): List<FinancialBookEntity>

    @Query("SELECT * FROM financial_books WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FinancialBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: FinancialBookEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(books: List<FinancialBookEntity>)

    @Update
    suspend fun update(book: FinancialBookEntity)

    @Delete
    suspend fun delete(book: FinancialBookEntity)

    @Query("DELETE FROM financial_books")
    suspend fun deleteAll()
}

@Dao
interface SubcategoryDao {
    @Query("SELECT * FROM subcategories WHERE bookId = :bookId ORDER BY name ASC")
    fun observeByBook(bookId: Long): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories ORDER BY id ASC")
    suspend fun getAllOnce(): List<SubcategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SubcategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SubcategoryEntity>)

    @Delete
    suspend fun delete(item: SubcategoryEntity)

    @Query("DELETE FROM subcategories WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM subcategories")
    suspend fun deleteAll()
}

@Dao
interface TransactionTemplateDao {
    @Query("SELECT * FROM transaction_templates WHERE bookId = :bookId ORDER BY isFavorite DESC, usageCount DESC, id DESC")
    fun observeByBook(bookId: Long): Flow<List<TransactionTemplateEntity>>

    @Query("SELECT * FROM transaction_templates ORDER BY id ASC")
    suspend fun getAllOnce(): List<TransactionTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TransactionTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionTemplateEntity>)

    @Update
    suspend fun update(item: TransactionTemplateEntity)

    @Delete
    suspend fun delete(item: TransactionTemplateEntity)

    @Query("DELETE FROM transaction_templates WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM transaction_templates")
    suspend fun deleteAll()
}

@Dao
interface SplitExpenseDao {
    @Query("SELECT * FROM split_expenses WHERE bookId = :bookId ORDER BY isSettled ASC, dateMillis DESC")
    fun observeByBook(bookId: Long): Flow<List<SplitExpenseEntity>>

    @Query("SELECT * FROM split_participants ORDER BY id ASC")
    fun observeAllParticipants(): Flow<List<SplitParticipantEntity>>

    @Query("SELECT * FROM split_expenses ORDER BY id ASC")
    suspend fun getAllExpensesOnce(): List<SplitExpenseEntity>

    @Query("SELECT * FROM split_participants ORDER BY id ASC")
    suspend fun getAllParticipantsOnce(): List<SplitParticipantEntity>

    @Query("SELECT * FROM split_expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Long): SplitExpenseEntity?

    @Query("SELECT * FROM split_participants WHERE splitExpenseId = :expenseId ORDER BY id ASC")
    suspend fun getParticipantsForExpense(expenseId: Long): List<SplitParticipantEntity>

    @Query("SELECT * FROM split_participants WHERE id = :id LIMIT 1")
    suspend fun getParticipantById(id: Long): SplitParticipantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: SplitExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<SplitExpenseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<SplitParticipantEntity>)

    @Update
    suspend fun updateExpense(expense: SplitExpenseEntity)

    @Update
    suspend fun updateParticipant(participant: SplitParticipantEntity)

    @Delete
    suspend fun deleteExpense(expense: SplitExpenseEntity)

    @Query("DELETE FROM split_participants WHERE splitExpenseId = :expenseId")
    suspend fun deleteParticipantsForExpense(expenseId: Long)

    @Query("DELETE FROM split_participants WHERE splitExpenseId IN (SELECT id FROM split_expenses WHERE bookId = :bookId)")
    suspend fun deleteParticipantsByBook(bookId: Long)

    @Query("DELETE FROM split_expenses WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM split_participants")
    suspend fun deleteAllParticipants()

    @Query("DELETE FROM split_expenses")
    suspend fun deleteAllExpenses()
}

@Dao
interface SavingsChallengeDao {
    @Query("SELECT * FROM savings_challenges WHERE bookId = :bookId ORDER BY isCompleted ASC, endDateMillis ASC")
    fun observeByBook(bookId: Long): Flow<List<SavingsChallengeEntity>>

    @Query("SELECT * FROM savings_challenges ORDER BY id ASC")
    suspend fun getAllOnce(): List<SavingsChallengeEntity>

    @Query("SELECT * FROM savings_challenges WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavingsChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SavingsChallengeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavingsChallengeEntity>)

    @Update
    suspend fun update(item: SavingsChallengeEntity)

    @Delete
    suspend fun delete(item: SavingsChallengeEntity)

    @Query("DELETE FROM savings_challenges WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM savings_challenges")
    suspend fun deleteAll()
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions WHERE bookId = :bookId ORDER BY status ASC, nextRenewalMillis ASC")
    fun observeByBook(bookId: Long): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY id ASC")
    suspend fun getAllOnce(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SubscriptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SubscriptionEntity>)

    @Update
    suspend fun update(item: SubscriptionEntity)

    @Delete
    suspend fun delete(item: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debt_records WHERE bookId = :bookId ORDER BY isSettled ASC, createdAt DESC")
    fun observeByBook(bookId: Long): Flow<List<DebtRecordEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY paidAtMillis DESC")
    fun observeAllPayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_records ORDER BY id ASC")
    suspend fun getAllDebtsOnce(): List<DebtRecordEntity>

    @Query("SELECT * FROM debt_payments ORDER BY id ASC")
    suspend fun getAllPaymentsOnce(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DebtRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebts(debts: List<DebtRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: DebtPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<DebtPaymentEntity>)

    @Update
    suspend fun updateDebt(debt: DebtRecordEntity)

    @Delete
    suspend fun deleteDebt(debt: DebtRecordEntity)

    @Query("DELETE FROM debt_payments WHERE debtId = :debtId")
    suspend fun deletePaymentsForDebt(debtId: Long)

    @Query("DELETE FROM debt_payments WHERE debtId IN (SELECT id FROM debt_records WHERE bookId = :bookId)")
    suspend fun deletePaymentsByBook(bookId: Long)

    @Query("DELETE FROM debt_records WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAllPayments()

    @Query("DELETE FROM debt_records")
    suspend fun deleteAllDebts()
}

@Dao
interface LoanEmiDao {
    @Query("SELECT * FROM loan_emis WHERE bookId = :bookId ORDER BY isCompleted ASC, nextDueDateMillis ASC")
    fun observeByBook(bookId: Long): Flow<List<LoanEmiEntity>>

    @Query("SELECT * FROM loan_payments ORDER BY paidAtMillis DESC")
    fun observeAllPayments(): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loan_emis ORDER BY id ASC")
    suspend fun getAllLoansOnce(): List<LoanEmiEntity>

    @Query("SELECT * FROM loan_payments ORDER BY id ASC")
    suspend fun getAllPaymentsOnce(): List<LoanPaymentEntity>

    @Query("SELECT * FROM loan_emis WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LoanEmiEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEmiEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoans(loans: List<LoanEmiEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: LoanPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<LoanPaymentEntity>)

    @Update
    suspend fun updateLoan(loan: LoanEmiEntity)

    @Delete
    suspend fun deleteLoan(loan: LoanEmiEntity)

    @Query("DELETE FROM loan_payments WHERE loanId = :loanId")
    suspend fun deletePaymentsForLoan(loanId: Long)

    @Query("DELETE FROM loan_payments WHERE loanId IN (SELECT id FROM loan_emis WHERE bookId = :bookId)")
    suspend fun deletePaymentsByBook(bookId: Long)

    @Query("DELETE FROM loan_emis WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM loan_payments")
    suspend fun deleteAllPayments()

    @Query("DELETE FROM loan_emis")
    suspend fun deleteAllLoans()
}

@Dao
interface SpendingChallengeDao {
    @Query("SELECT * FROM spending_challenges WHERE bookId = :bookId ORDER BY isCompleted ASC, endDateMillis ASC")
    fun observeByBook(bookId: Long): Flow<List<SpendingChallengeEntity>>

    @Query("SELECT * FROM spending_challenges ORDER BY id ASC")
    suspend fun getAllOnce(): List<SpendingChallengeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SpendingChallengeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SpendingChallengeEntity>)

    @Update
    suspend fun update(item: SpendingChallengeEntity)

    @Delete
    suspend fun delete(item: SpendingChallengeEntity)

    @Query("DELETE FROM spending_challenges WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long)

    @Query("DELETE FROM spending_challenges")
    suspend fun deleteAll()
}

@Dao
interface NetWorthDao {
    @Query("SELECT * FROM net_worth_items WHERE bookId = :bookId ORDER BY category ASC, amount DESC")
    fun observeItemsByBook(bookId: Long): Flow<List<NetWorthItemEntity>>

    @Query("SELECT * FROM net_worth_snapshots WHERE bookId = :bookId ORDER BY year DESC, month DESC")
    fun observeSnapshotsByBook(bookId: Long): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_items ORDER BY id ASC")
    suspend fun getAllItemsOnce(): List<NetWorthItemEntity>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY id ASC")
    suspend fun getAllSnapshotsOnce(): List<NetWorthSnapshotEntity>

    @Query("SELECT * FROM net_worth_snapshots WHERE bookId = :bookId AND month = :month AND year = :year LIMIT 1")
    suspend fun getSnapshotForMonth(bookId: Long, month: Int, year: Int): NetWorthSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: NetWorthItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<NetWorthItemEntity>)

    @Update
    suspend fun updateItem(item: NetWorthItemEntity)

    @Delete
    suspend fun deleteItem(item: NetWorthItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: NetWorthSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshots(snapshots: List<NetWorthSnapshotEntity>)

    @Query("DELETE FROM net_worth_items WHERE bookId = :bookId")
    suspend fun deleteItemsByBook(bookId: Long)

    @Query("DELETE FROM net_worth_snapshots WHERE bookId = :bookId")
    suspend fun deleteSnapshotsByBook(bookId: Long)

    @Query("DELETE FROM net_worth_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun deleteAllSnapshots()
}
