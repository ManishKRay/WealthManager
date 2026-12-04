package com.example.data.security

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LocalSnapshotInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long
)

object VaultCryptoManager {
    private const val MAGIC_HEADER = "DHANV256" // 8 bytes
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val MAX_LOCAL_SNAPSHOTS = 5

    fun hashPin(pin: String): String {
        if (pin.isBlank()) return ""
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("DhanVault_PinSalt_v1:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun encryptAes256Gcm(plaintext: ByteArray, password: String): ByteArray {
        require(password.length >= 4) { "Backup password/PIN must be at least 4 characters." }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val secretKey = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plaintext)

        val headerBytes = MAGIC_HEADER.toByteArray(Charsets.US_ASCII)
        val out = ByteBuffer.allocate(headerBytes.size + salt.size + iv.size + cipherBytes.size)
        out.put(headerBytes)
        out.put(salt)
        out.put(iv)
        out.put(cipherBytes)
        return out.array()
    }

    fun decryptAes256Gcm(encrypted: ByteArray, password: String): ByteArray {
        val headerBytes = MAGIC_HEADER.toByteArray(Charsets.US_ASCII)
        require(encrypted.size > headerBytes.size + SALT_LEN + IV_LEN + 16) {
            "Invalid or corrupted encrypted vault file."
        }
        val header = String(encrypted, 0, headerBytes.size, Charsets.US_ASCII)
        require(header == MAGIC_HEADER) { "File is not a valid DhanVault AES-256 backup." }

        val offsetSalt = headerBytes.size
        val offsetIv = offsetSalt + SALT_LEN
        val offsetCipher = offsetIv + IV_LEN

        val salt = encrypted.copyOfRange(offsetSalt, offsetIv)
        val iv = encrypted.copyOfRange(offsetIv, offsetCipher)
        val cipherBytes = encrypted.copyOfRange(offsetCipher, encrypted.size)

        val secretKey = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun getSnapshotsDir(context: Context): File {
        val dir = File(context.filesDir, "encrypted_backups")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listLocalSnapshots(context: Context): List<LocalSnapshotInfo> {
        val dir = getSnapshotsDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".dhanvault") }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                LocalSnapshotInfo(
                    fileName = it.name,
                    filePath = it.absolutePath,
                    sizeBytes = it.length(),
                    lastModifiedMillis = it.lastModified()
                )
            } ?: emptyList()
    }

    suspend fun createEncryptedPayload(context: Context, db: AppDatabase, password: String): ByteArray =
        withContext(Dispatchers.IO) {
            val root = JSONObject()
            root.put("schemaVersion", 1)
            root.put("exportedAtMillis", System.currentTimeMillis())

            val attachmentMap = JSONObject()
            fun embedAttachment(path: String?): String? {
                if (path.isNullOrBlank()) return null
                val file = File(path)
                if (file.exists() && file.length() <= 2_500_000L) {
                    val key = file.name
                    if (!attachmentMap.has(key)) {
                        attachmentMap.put(key, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
                    }
                    return key
                }
                return null
            }

            // Bank accounts
            val banksArr = JSONArray()
            db.bankAccountDao().getAllOnce().forEach { b ->
                banksArr.put(JSONObject().apply {
                    put("id", b.id)
                    put("bankCode", b.bankCode)
                    put("bankName", b.bankName)
                    put("accountLabel", b.accountLabel)
                    put("last4Digits", b.last4Digits)
                    put("accountType", b.accountType)
                    put("balance", b.balance)
                    put("creditLimit", b.creditLimit)
                    put("statementDay", b.statementDay)
                    put("dueDay", b.dueDay)
                    put("interestSlabsSpec", b.interestSlabsSpec)
                    put("profileTag", b.profileTag)
                    put("familyMember", b.familyMember)
                    put("nomineeName", b.nomineeName)
                    put("nomineeRelation", b.nomineeRelation)
                    put("createdAt", b.createdAt)
                })
            }
            root.put("bankAccounts", banksArr)

            // Transactions
            val txArr = JSONArray()
            db.transactionDao().getAllOnce().forEach { t ->
                txArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type)
                    put("amount", t.amount)
                    put("category", t.category)
                    put("merchantOrNote", t.merchantOrNote)
                    put("dateMillis", t.dateMillis)
                    put("accountId", t.accountId)
                    put("toAccountId", t.toAccountId)
                    put("receiptKey", embedAttachment(t.receiptPath) ?: JSONObject.NULL)
                    put("referenceId", t.referenceId)
                    put("profileTag", t.profileTag)
                    put("familyMember", t.familyMember)
                    put("tripName", t.tripName)
                })
            }
            root.put("transactions", txArr)

            // Budgets
            val budgetArr = JSONArray()
            db.budgetDao().getAllOnce().forEach { b ->
                budgetArr.put(JSONObject().apply {
                    put("id", b.id)
                    put("category", b.category)
                    put("monthlyLimit", b.monthlyLimit)
                    put("profileTag", b.profileTag)
                })
            }
            root.put("budgets", budgetArr)

            // Investments
            val invArr = JSONArray()
            db.investmentDao().getAllOnce().forEach { i ->
                invArr.put(JSONObject().apply {
                    put("id", i.id)
                    put("assetClass", i.assetClass)
                    put("name", i.name)
                    put("bankOrInstitutionCode", i.bankOrInstitutionCode)
                    put("bankOrInstitutionName", i.bankOrInstitutionName)
                    put("linkedBankAccountId", i.linkedBankAccountId)
                    put("tickerOrSchemeCode", i.tickerOrSchemeCode)
                    put("investedAmount", i.investedAmount)
                    put("currentValue", i.currentValue)
                    put("units", i.units)
                    put("avgBuyPrice", i.avgBuyPrice)
                    put("currentUnitPrice", i.currentUnitPrice)
                    put("interestRate", i.interestRate)
                    put("compoundingFrequency", i.compoundingFrequency)
                    put("startDateMillis", i.startDateMillis)
                    put("maturityDateMillis", i.maturityDateMillis)
                    put("monthlySipAmount", i.monthlySipAmount)
                    put("monthlyRentalIncome", i.monthlyRentalIncome)
                    put("profileTag", i.profileTag)
                    put("familyMember", i.familyMember)
                    put("nomineeName", i.nomineeName)
                    put("nomineeRelation", i.nomineeRelation)
                    put("notes", i.notes)
                })
            }
            root.put("investments", invArr)

            // Crypto
            val cryptoArr = JSONArray()
            db.cryptoDao().getAllOnce().forEach { c ->
                cryptoArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("coinId", c.coinId)
                    put("symbol", c.symbol)
                    put("coinName", c.coinName)
                    put("walletName", c.walletName)
                    put("publicAddress", c.publicAddress)
                    put("quantity", c.quantity)
                    put("avgBuyPriceInr", c.avgBuyPriceInr)
                    put("currentPriceInr", c.currentPriceInr)
                    put("currentPriceUsd", c.currentPriceUsd)
                    put("change24hPercent", c.change24hPercent)
                    put("stakingApy", c.stakingApy)
                    put("lastSyncedMillis", c.lastSyncedMillis)
                    put("profileTag", c.profileTag)
                    put("familyMember", c.familyMember)
                    put("nomineeName", c.nomineeName)
                })
            }
            root.put("cryptoHoldings", cryptoArr)

            // Salary Members
            val memberArr = JSONArray()
            db.salaryMemberDao().getAllOnce().forEach { m ->
                memberArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("relation", m.relation)
                    put("designation", m.designation)
                    put("joiningDateMillis", m.joiningDateMillis)
                    put("targetEndDateMillis", m.targetEndDateMillis)
                    put("isDefaultSelf", m.isDefaultSelf)
                })
            }
            root.put("salaryMembers", memberArr)

            // Salary
            val salaryArr = JSONArray()
            db.salaryDao().getAllOnce().forEach { s ->
                salaryArr.put(JSONObject().apply {
                    put("id", s.id)
                    put("memberName", s.memberName)
                    put("year", s.year)
                    put("month", s.month)
                    put("creditDateMillis", s.creditDateMillis)
                    put("basicPay", s.basicPay)
                    put("daPercent", s.daPercent)
                    put("hraPercent", s.hraPercent)
                    put("hraAmountOverride", s.hraAmountOverride)
                    put("taAmount", s.taAmount)
                    put("medicalAllowance", s.medicalAllowance)
                    put("employeeNpsPercent", s.employeeNpsPercent)
                    put("employerNpsPercent", s.employerNpsPercent)
                    put("tdsAmount", s.tdsAmount)
                    put("profTaxAmount", s.profTaxAmount)
                    put("gisInsAmount", s.gisInsAmount)
                    put("taxAndOtherDeductions", s.taxAndOtherDeductions)
                    put("slipKey", embedAttachment(s.slipImagePath) ?: JSONObject.NULL)
                    put("notes", s.notes)
                    put("profileTag", s.profileTag)
                })
            }
            root.put("salaryEntries", salaryArr)

            // DA Arrears
            val arrearArr = JSONArray()
            db.daArrearDao().getAllOnce().forEach { a ->
                arrearArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("memberName", a.memberName)
                    put("eventTitle", a.eventTitle)
                    put("periodLabel", a.periodLabel)
                    put("monthsCovered", a.monthsCovered)
                    put("basicPayBasis", a.basicPayBasis)
                    put("receivedDaPercent", a.receivedDaPercent)
                    put("announcedDaPercent", a.announcedDaPercent)
                    put("status", a.status)
                    put("creditDateMillis", a.creditDateMillis)
                    put("employeeNpsPercent", a.employeeNpsPercent)
                    put("employerNpsPercent", a.employerNpsPercent)
                    put("grossArrearOverride", a.grossArrearOverride)
                    put("employeeNpsOverride", a.employeeNpsOverride)
                    put("employerNpsOverride", a.employerNpsOverride)
                })
            }
            root.put("daArrears", arrearArr)

            // Extra / Miscellaneous Incomes
            val extraArr = JSONArray()
            db.extraIncomeDao().getAllOnce().forEach { e ->
                extraArr.put(JSONObject().apply {
                    put("id", e.id)
                    put("memberName", e.memberName)
                    put("creditDateMillis", e.creditDateMillis)
                    put("amount", e.amount)
                    put("category", e.category)
                    put("description", e.description)
                    put("paymentModeOrBank", e.paymentModeOrBank)
                    put("isTaxable", e.isTaxable)
                    put("notes", e.notes)
                })
            }
            root.put("extraIncomes", extraArr)

            // Insurance Policies
            val insArr = JSONArray()
            db.insuranceDao().getAllOnce().forEach { p ->
                insArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("policyType", p.policyType)
                    put("insurerName", p.insurerName)
                    put("planName", p.planName)
                    put("policyNumber", p.policyNumber)
                    put("sumAssured", p.sumAssured)
                    put("premiumAmount", p.premiumAmount)
                    put("premiumFrequency", p.premiumFrequency)
                    put("nextRenewalMillis", p.nextRenewalMillis)
                    put("coveredMember", p.coveredMember)
                    put("nomineeName", p.nomineeName)
                    put("nomineeRelation", p.nomineeRelation)
                    put("nomineeSharePercent", p.nomineeSharePercent)
                    put("policyKey", embedAttachment(p.policyImagePath) ?: JSONObject.NULL)
                    put("notes", p.notes)
                    put("profileTag", p.profileTag)
                })
            }
            root.put("insurancePolicies", insArr)

            // Lending
            val lendArr = JSONArray()
            db.lendingDao().getAllOnce().forEach { l ->
                lendArr.put(JSONObject().apply {
                    put("id", l.id)
                    put("personName", l.personName)
                    put("type", l.type)
                    put("principalAmount", l.principalAmount)
                    put("repaidAmount", l.repaidAmount)
                    put("interestRate", l.interestRate)
                    put("isRupeesPer100Mode", l.isRupeesPer100Mode)
                    put("startDateMillis", l.startDateMillis)
                    put("dueDateMillis", l.dueDateMillis)
                    put("notes", l.notes)
                })
            }
            root.put("lendingEntries", lendArr)

            // Recurring Bills / EMIs / SIPs
            val recArr = JSONArray()
            db.recurringItemDao().getAllOnce().forEach { r ->
                recArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("type", r.type)
                    put("amount", r.amount)
                    put("category", r.category)
                    put("dayOfMonth", r.dayOfMonth)
                    put("accountId", r.accountId)
                    put("isActive", r.isActive)
                    put("lastLoggedMonthKey", r.lastLoggedMonthKey)
                    put("profileTag", r.profileTag)
                    put("notes", r.notes)
                })
            }
            root.put("recurringItems", recArr)
            root.put("attachments", attachmentMap)

            encryptAes256Gcm(root.toString().toByteArray(Charsets.UTF_8), password)
        }

    suspend fun saveLocalEncryptedSnapshot(
        context: Context,
        db: AppDatabase,
        password: String
    ): LocalSnapshotInfo = withContext(Dispatchers.IO) {
        val encrypted = createEncryptedPayload(context, db, password)
        val dir = getSnapshotsDir(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "WealthManager_$stamp.dhanvault")
        outFile.writeBytes(encrypted)

        // Retain only the newest 5 local rollback snapshots
        val all = dir.listFiles()?.filter { it.name.endsWith(".dhanvault") }?.sortedByDescending { it.lastModified() } ?: emptyList()
        if (all.size > MAX_LOCAL_SNAPSHOTS) {
            all.drop(MAX_LOCAL_SNAPSHOTS).forEach { it.delete() }
        }
        LocalSnapshotInfo(
            fileName = outFile.name,
            filePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            lastModifiedMillis = outFile.lastModified()
        )
    }

    suspend fun exportEncryptedToUri(
        context: Context,
        db: AppDatabase,
        uri: Uri,
        password: String
    ): Long = withContext(Dispatchers.IO) {
        val encrypted = createEncryptedPayload(context, db, password)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(encrypted)
            stream.flush()
        } ?: throw IllegalStateException("Unable to open target document for backup.")
        encrypted.size.toLong()
    }

    suspend fun restoreFromEncryptedBytes(
        context: Context,
        db: AppDatabase,
        encrypted: ByteArray,
        password: String
    ): Int = withContext(Dispatchers.IO) {
        val decrypted = decryptAes256Gcm(encrypted, password)
        val root = JSONObject(String(decrypted, Charsets.UTF_8))

        val attachDir = File(context.filesDir, "attachments").apply { if (!exists()) mkdirs() }
        val attachmentsJson = root.optJSONObject("attachments")
        fun restoreAttachment(key: String?): String? {
            if (key.isNullOrBlank() || attachmentsJson == null || !attachmentsJson.has(key)) return null
            val b64 = attachmentsJson.optString(key, "")
            if (b64.isBlank()) return null
            val out = File(attachDir, key)
            out.writeBytes(Base64.decode(b64, Base64.DEFAULT))
            return out.absolutePath
        }

        // Clear existing tables & restore atomically
        db.bankAccountDao().deleteAll()
        db.transactionDao().deleteAll()
        db.budgetDao().deleteAll()
        db.investmentDao().deleteAll()
        db.cryptoDao().deleteAll()
        db.salaryMemberDao().deleteAll()
        db.salaryDao().deleteAll()
        db.daArrearDao().deleteAll()
        db.extraIncomeDao().deleteAll()
        db.insuranceDao().deleteAll()
        db.lendingDao().deleteAll()
        db.recurringItemDao().deleteAll()

        var restoredRecords = 0

        root.optJSONArray("bankAccounts")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.bankAccountDao().upsert(
                    BankAccountEntity(
                        id = o.optLong("id", 0),
                        bankCode = o.optString("bankCode", "CUSTOM"),
                        bankName = o.optString("bankName", "Bank"),
                        accountLabel = o.optString("accountLabel", "Account"),
                        last4Digits = o.optString("last4Digits", ""),
                        accountType = o.optString("accountType", "SAVINGS"),
                        balance = o.optDouble("balance", 0.0),
                        creditLimit = o.optDouble("creditLimit", 0.0),
                        statementDay = o.optInt("statementDay", 1),
                        dueDay = o.optInt("dueDay", 15),
                        interestSlabsSpec = o.optString("interestSlabsSpec", "100000:2.5;500000:3.5;MAX:5.0"),
                        profileTag = o.optString("profileTag", "Personal"),
                        familyMember = o.optString("familyMember", "Self"),
                        nomineeName = o.optString("nomineeName", ""),
                        nomineeRelation = o.optString("nomineeRelation", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("transactions")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.transactionDao().upsert(
                    TransactionEntity(
                        id = o.optLong("id", 0),
                        type = o.optString("type", "EXPENSE"),
                        amount = o.optDouble("amount", 0.0),
                        category = o.optString("category", "General"),
                        merchantOrNote = o.optString("merchantOrNote", ""),
                        dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                        accountId = o.optLong("accountId", 0),
                        toAccountId = o.optLong("toAccountId", 0),
                        receiptPath = restoreAttachment(o.optString("receiptKey", "").ifBlank { null }),
                        referenceId = o.optString("referenceId", ""),
                        profileTag = o.optString("profileTag", "Personal"),
                        familyMember = o.optString("familyMember", "Self"),
                        tripName = o.optString("tripName", "")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("budgets")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.budgetDao().upsert(
                    BudgetEntity(
                        id = o.optLong("id", 0),
                        category = o.optString("category", "Food"),
                        monthlyLimit = o.optDouble("monthlyLimit", 0.0),
                        profileTag = o.optString("profileTag", "Personal")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("investments")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.investmentDao().upsert(
                    InvestmentEntity(
                        id = o.optLong("id", 0),
                        assetClass = o.optString("assetClass", "FD"),
                        name = o.optString("name", "Investment"),
                        bankOrInstitutionCode = o.optString("bankOrInstitutionCode", "SBI"),
                        bankOrInstitutionName = o.optString("bankOrInstitutionName", "SBI"),
                        linkedBankAccountId = o.optLong("linkedBankAccountId", 0),
                        tickerOrSchemeCode = o.optString("tickerOrSchemeCode", ""),
                        investedAmount = o.optDouble("investedAmount", 0.0),
                        currentValue = o.optDouble("currentValue", 0.0),
                        units = o.optDouble("units", 0.0),
                        avgBuyPrice = o.optDouble("avgBuyPrice", 0.0),
                        currentUnitPrice = o.optDouble("currentUnitPrice", 0.0),
                        interestRate = o.optDouble("interestRate", 7.0),
                        compoundingFrequency = o.optString("compoundingFrequency", "QUARTERLY"),
                        startDateMillis = o.optLong("startDateMillis", System.currentTimeMillis()),
                        maturityDateMillis = o.optLong("maturityDateMillis", 0L),
                        monthlySipAmount = o.optDouble("monthlySipAmount", 0.0),
                        monthlyRentalIncome = o.optDouble("monthlyRentalIncome", 0.0),
                        profileTag = o.optString("profileTag", "Personal"),
                        familyMember = o.optString("familyMember", "Self"),
                        nomineeName = o.optString("nomineeName", ""),
                        nomineeRelation = o.optString("nomineeRelation", ""),
                        notes = o.optString("notes", "")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("cryptoHoldings")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.cryptoDao().upsert(
                    CryptoHoldingEntity(
                        id = o.optLong("id", 0),
                        coinId = o.optString("coinId", "bitcoin"),
                        symbol = o.optString("symbol", "BTC"),
                        coinName = o.optString("coinName", "Bitcoin"),
                        walletName = o.optString("walletName", "MetaMask"),
                        publicAddress = o.optString("publicAddress", ""),
                        quantity = o.optDouble("quantity", 0.0),
                        avgBuyPriceInr = o.optDouble("avgBuyPriceInr", 0.0),
                        currentPriceInr = o.optDouble("currentPriceInr", 0.0),
                        currentPriceUsd = o.optDouble("currentPriceUsd", 0.0),
                        change24hPercent = o.optDouble("change24hPercent", 0.0),
                        stakingApy = o.optDouble("stakingApy", 0.0),
                        lastSyncedMillis = o.optLong("lastSyncedMillis", 0L),
                        profileTag = o.optString("profileTag", "Personal"),
                        familyMember = o.optString("familyMember", "Self"),
                        nomineeName = o.optString("nomineeName", "")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("salaryMembers")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.salaryMemberDao().upsert(
                    SalaryMemberEntity(
                        id = o.optLong("id", 0),
                        name = o.optString("name", "Self"),
                        relation = o.optString("relation", "Self"),
                        designation = o.optString("designation", ""),
                        joiningDateMillis = o.optLong("joiningDateMillis", 0L),
                        targetEndDateMillis = o.optLong("targetEndDateMillis", 0L),
                        isDefaultSelf = o.optBoolean("isDefaultSelf", false)
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("salaryEntries")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.salaryDao().upsert(
                    SalaryEntryEntity(
                        id = o.optLong("id", 0),
                        memberName = o.optString("memberName", "Self"),
                        year = o.optInt("year", 2025),
                        month = o.optInt("month", 1),
                        creditDateMillis = o.optLong("creditDateMillis", 0L),
                        basicPay = o.optDouble("basicPay", 0.0),
                        daPercent = o.optDouble("daPercent", 53.0),
                        hraPercent = o.optDouble("hraPercent", 20.0),
                        hraAmountOverride = o.optDouble("hraAmountOverride", -1.0),
                        taAmount = o.optDouble("taAmount", 0.0),
                        medicalAllowance = o.optDouble("medicalAllowance", 0.0),
                        employeeNpsPercent = o.optDouble("employeeNpsPercent", 10.0),
                        employerNpsPercent = o.optDouble("employerNpsPercent", 14.0),
                        tdsAmount = o.optDouble("tdsAmount", 0.0),
                        profTaxAmount = o.optDouble("profTaxAmount", 0.0),
                        gisInsAmount = o.optDouble("gisInsAmount", 0.0),
                        taxAndOtherDeductions = o.optDouble("taxAndOtherDeductions", 0.0),
                        slipImagePath = restoreAttachment(o.optString("slipKey", "").ifBlank { null }),
                        notes = o.optString("notes", ""),
                        profileTag = o.optString("profileTag", "Personal")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("daArrears")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.daArrearDao().upsert(
                    DaArrearEntity(
                        id = o.optLong("id", 0),
                        memberName = o.optString("memberName", "Self"),
                        eventTitle = o.optString("eventTitle", "DA Arrear"),
                        periodLabel = o.optString("periodLabel", ""),
                        monthsCovered = o.optInt("monthsCovered", 3),
                        basicPayBasis = o.optDouble("basicPayBasis", 0.0),
                        receivedDaPercent = o.optDouble("receivedDaPercent", 50.0),
                        announcedDaPercent = o.optDouble("announcedDaPercent", 53.0),
                        status = o.optString("status", "PENDING"),
                        creditDateMillis = o.optLong("creditDateMillis", 0L),
                        employeeNpsPercent = o.optDouble("employeeNpsPercent", 10.0),
                        employerNpsPercent = o.optDouble("employerNpsPercent", 14.0),
                        grossArrearOverride = o.optDouble("grossArrearOverride", -1.0),
                        employeeNpsOverride = o.optDouble("employeeNpsOverride", -1.0),
                        employerNpsOverride = o.optDouble("employerNpsOverride", -1.0)
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("extraIncomes")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.extraIncomeDao().upsert(
                    ExtraIncomeEntity(
                        id = o.optLong("id", 0),
                        memberName = o.optString("memberName", "Self"),
                        creditDateMillis = o.optLong("creditDateMillis", System.currentTimeMillis()),
                        amount = o.optDouble("amount", 0.0),
                        category = o.optString("category", "Honorarium"),
                        description = o.optString("description", ""),
                        paymentModeOrBank = o.optString("paymentModeOrBank", ""),
                        isTaxable = o.optBoolean("isTaxable", true),
                        notes = o.optString("notes", "")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("insurancePolicies")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.insuranceDao().upsert(
                    InsurancePolicyEntity(
                        id = o.optLong("id", 0),
                        policyType = o.optString("policyType", "HEALTH"),
                        insurerName = o.optString("insurerName", ""),
                        planName = o.optString("planName", ""),
                        policyNumber = o.optString("policyNumber", ""),
                        sumAssured = o.optDouble("sumAssured", 0.0),
                        premiumAmount = o.optDouble("premiumAmount", 0.0),
                        premiumFrequency = o.optString("premiumFrequency", "ANNUAL"),
                        nextRenewalMillis = o.optLong("nextRenewalMillis", System.currentTimeMillis()),
                        coveredMember = o.optString("coveredMember", "Self"),
                        nomineeName = o.optString("nomineeName", ""),
                        nomineeRelation = o.optString("nomineeRelation", ""),
                        nomineeSharePercent = o.optInt("nomineeSharePercent", 100),
                        policyImagePath = restoreAttachment(o.optString("policyKey", "").ifBlank { null }),
                        notes = o.optString("notes", ""),
                        profileTag = o.optString("profileTag", "Personal")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("lendingEntries")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.lendingDao().upsert(
                    LendingEntryEntity(
                        id = o.optLong("id", 0),
                        personName = o.optString("personName", ""),
                        type = o.optString("type", "LENT"),
                        principalAmount = o.optDouble("principalAmount", 0.0),
                        repaidAmount = o.optDouble("repaidAmount", 0.0),
                        interestRate = o.optDouble("interestRate", 0.0),
                        isRupeesPer100Mode = o.optBoolean("isRupeesPer100Mode", false),
                        startDateMillis = o.optLong("startDateMillis", System.currentTimeMillis()),
                        dueDateMillis = o.optLong("dueDateMillis", 0L),
                        notes = o.optString("notes", "")
                    )
                )
                restoredRecords++
            }
        }

        root.optJSONArray("recurringItems")?.let { arr ->
            for (idx in 0 until arr.length()) {
                val o = arr.getJSONObject(idx)
                db.recurringItemDao().upsert(
                    RecurringItemEntity(
                        id = o.optLong("id", 0),
                        title = o.optString("title", "Bill"),
                        type = o.optString("type", "EXPENSE"),
                        amount = o.optDouble("amount", 0.0),
                        category = o.optString("category", "Bills & Utilities"),
                        dayOfMonth = o.optInt("dayOfMonth", 5),
                        accountId = o.optLong("accountId", 0L),
                        isActive = o.optBoolean("isActive", true),
                        lastLoggedMonthKey = o.optString("lastLoggedMonthKey", ""),
                        profileTag = o.optString("profileTag", "Personal"),
                        notes = o.optString("notes", "")
                    )
                )
                restoredRecords++
            }
        }

        restoredRecords
    }

    suspend fun restoreFromUri(context: Context, db: AppDatabase, uri: Uri, password: String): Int =
        withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Could not read selected backup file.")
            restoreFromEncryptedBytes(context, db, bytes, password)
        }
}
