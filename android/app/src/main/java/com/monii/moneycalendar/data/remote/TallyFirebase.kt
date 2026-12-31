package com.monii.moneycalendar.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

data class FirebaseUserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val provider: String, // "google" | "password"
    val emailVerified: Boolean
)

/**
 * Programmatic Firebase initializer pointing to the exact same project and named Firestore
 * database as the web preview (firebase-applet-config.json).
 *
 * Works with or without app/google-services.json: if google-services.json is present,
 * the default FirebaseApp is reused automatically; otherwise FirebaseOptions are built
 * from BuildConfig fields. All calls are wrapped defensively so the app never crashes
 * on devices without Google Play Services.
 */
object TallyFirebase {
    private const val TAG = "TallyFirebase"
    private const val APP_NAME = "tally-firebase-app"

    @Volatile
    private var cachedApp: FirebaseApp? = null

    fun ensureInitialized(context: Context): FirebaseApp? {
        cachedApp?.let { return it }
        return synchronized(this) {
            cachedApp?.let { return@synchronized it }
            runCatching {
                val appContext = context.applicationContext ?: context
                val existing = FirebaseApp.getApps(appContext)
                val app = existing.firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                    ?: existing.firstOrNull { it.name == APP_NAME }
                    ?: run {
                        val options = FirebaseOptions.Builder()
                            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                            .setApiKey(BuildConfig.FIREBASE_API_KEY)
                            .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
                            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                            .build()
                        FirebaseApp.initializeApp(appContext, options, APP_NAME)
                    }
                cachedApp = app
                app
            }.onFailure { err ->
                Log.w(TAG, "Firebase initialization failed safely: ${err.message}")
            }.getOrNull()
        }
    }

    fun auth(context: Context): FirebaseAuth? = runCatching {
        val app = ensureInitialized(context) ?: return@runCatching null
        FirebaseAuth.getInstance(app)
    }.onFailure { err ->
        Log.w(TAG, "FirebaseAuth unavailable: ${err.message}")
    }.getOrNull()

    fun firestore(context: Context): FirebaseFirestore? = runCatching {
        val app = ensureInitialized(context) ?: return@runCatching null
        FirebaseFirestore.getInstance(app, BuildConfig.FIREBASE_DATABASE_ID)
    }.onFailure { err ->
        Log.w(TAG, "FirebaseFirestore unavailable: ${err.message}")
    }.getOrNull()

    fun currentUser(context: Context): FirebaseUserProfile? {
        val user = auth(context)?.currentUser ?: return null
        return user.toProfile(fallbackProvider = inferProvider(user))
    }

    private fun inferProvider(user: FirebaseUser): String {
        return if (user.providerData.any { it.providerId == "google.com" }) "google" else "password"
    }

    private fun FirebaseUser.toProfile(fallbackProvider: String) = FirebaseUserProfile(
        uid = uid,
        name = displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Minh Anh",
        email = email.orEmpty(),
        provider = fallbackProvider,
        emailVerified = isEmailVerified
    )

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUserProfile> = runCatching {
        val firebaseAuth = auth(activity)
            ?: throw IllegalStateException("Firebase chưa sẵn sàng trên thiết bị này.")

        val credentialManager = CredentialManager.create(activity)

        // Primary flow: explicit "Sign in with Google" sheet (recommended for button taps,
        // avoids many NoCredentialException cases seen with GetGoogleIdOption on Android 14+/HyperOS).
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(
            serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        ).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        val result = try {
            credentialManager.getCredential(request = primaryRequest, context = activity)
        } catch (cancel: GetCredentialCancellationException) {
            throw cancel
        } catch (primaryErr: Exception) {
            Log.w(TAG, "GetSignInWithGoogleOption failed, trying GetGoogleIdOption fallback: ${primaryErr.message}")
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            credentialManager.getCredential(request = fallbackRequest, context = activity)
        }

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
                ?: throw IllegalStateException("Không lấy được thông tin tài khoản Google.")
            user.toProfile("google")
        } else {
            throw IllegalStateException("Không nhận diện được thông tin đăng nhập Google.")
        }
    }

    suspend fun signInWithEmail(
        context: Context,
        email: String,
        password: String
    ): Result<FirebaseUserProfile> = runCatching {
        val firebaseAuth = auth(context)
            ?: throw IllegalStateException("Firebase chưa sẵn sàng trên thiết bị này.")
        val authResult = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = authResult.user
            ?: throw IllegalStateException("Đăng nhập thất bại.")
        user.toProfile("password")
    }

    suspend fun signUpWithEmail(
        context: Context,
        name: String,
        email: String,
        password: String
    ): Result<FirebaseUserProfile> = runCatching {
        val firebaseAuth = auth(context)
            ?: throw IllegalStateException("Firebase chưa sẵn sàng trên thiết bị này.")
        val cleanName = name.trim().take(80).ifBlank { "Minh Anh" }
        val authResult = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = authResult.user
            ?: throw IllegalStateException("Không thể tạo tài khoản mới.")

        runCatching {
            val req = UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
            user.updateProfile(req).await()
        }
        runCatching {
            user.sendEmailVerification().await()
        }

        FirebaseUserProfile(
            uid = user.uid,
            name = cleanName,
            email = user.email ?: email.trim(),
            provider = "password",
            emailVerified = user.isEmailVerified
        )
    }

    suspend fun sendPasswordReset(context: Context, email: String): Result<Unit> = runCatching {
        val firebaseAuth = auth(context)
            ?: throw IllegalStateException("Firebase chưa sẵn sàng trên thiết bị này.")
        firebaseAuth.sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun resendEmailVerification(context: Context): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser
            ?: throw IllegalStateException("Bạn chưa đăng nhập Firebase.")
        user.sendEmailVerification().await()
    }

    suspend fun reloadEmailVerified(context: Context): Boolean = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching false
        user.reload().await()
        user.isEmailVerified
    }.getOrDefault(false)

    suspend fun signOut(context: Context) {
        runCatching { auth(context)?.signOut() }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    fun mapAuthErrorVi(error: Throwable): String {
        if (error is GetCredentialCancellationException) {
            val detail = error.message?.trim().orEmpty()
            return if (detail.isBlank() || detail.contains("cancelled by the user", ignoreCase = true)) {
                "Đăng nhập Google đã bị hủy hoặc bị Google từ chối do APK chưa gắn SHA-1/Android App trên Firebase Console. " +
                    "Hãy thêm com.tally.moneycalendar + SHA-1 (in trong GitHub Release) vào Firebase Console, hoặc đăng nhập bằng Email/Mật khẩu bên dưới."
            } else {
                "Đăng nhập Google bị dừng ($detail). Nếu bảng chọn tài khoản tự đóng, hãy kiểm tra SHA-1 trong Firebase Console."
            }
        }
        if (error is NoCredentialException) {
            return "Chưa tìm thấy tài khoản Google khả dụng hoặc APK chưa gắn SHA-1 trong Firebase Console. Bạn có thể đăng nhập bằng Email/Mật khẩu hoặc dùng chế độ Offline."
        }
        if (error is GetCredentialException) {
            val raw = error.message.orEmpty()
            return if (raw.contains("28444") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) || raw.contains("10")) {
                "APK chưa được khai báo SHA-1 trên Firebase Console để bật Google Sign-In gốc. Hãy thêm SHA-1 (có sẵn trong trang GitHub Release) vào Firebase Console, hoặc đăng nhập bằng Email/Mật khẩu ngay bên dưới."
            } else {
                "Không thể đăng nhập Google: ${raw.ifBlank { error.type }}"
            }
        }
        if (error is FirebaseAuthException) {
            return when (error.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phương thức đăng nhập này chưa được bật trong Firebase Console (Authentication → Sign-in method)."
                "ERROR_INVALID_CREDENTIAL",
                "ERROR_WRONG_PASSWORD",
                "ERROR_USER_NOT_FOUND" ->
                    "Email hoặc mật khẩu chưa chính xác."
                "ERROR_EMAIL_ALREADY_IN_USE" ->
                    "Email này đã được đăng ký. Vui lòng chuyển sang tab Đăng nhập."
                "ERROR_WEAK_PASSWORD" ->
                    "Mật khẩu cần tối thiểu 6 ký tự."
                "ERROR_INVALID_EMAIL" ->
                    "Địa chỉ email không hợp lệ."
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    "Lỗi kết nối mạng. Vui lòng kiểm tra Internet và thử lại."
                "ERROR_TOO_MANY_REQUESTS" ->
                    "Thử quá nhiều lần. Vui lòng đợi ít phút rồi thử lại."
                else -> "Lỗi Firebase Auth (${error.errorCode}): ${error.localizedMessage ?: "Thử lại sau."}"
            }
        }
        return error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Đăng nhập thất bại. Vui lòng thử lại."
    }

    // ---------------------------------------------------------------------------
    // Cloud Firestore Sync (matches firestore.rules schema verbatim)
    // ---------------------------------------------------------------------------
    private val validPresets = setOf("kimbap", "noodle", "pho", "comtam", "bento")

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "-").take(128).ifBlank { "doc-${System.currentTimeMillis()}" }
    }

    suspend fun ensureRemoteProfile(
        context: Context,
        profile: FirebaseUserProfile,
        settings: BudgetSettings,
        preferLocal: Boolean = false
    ): Result<BudgetSettings> = runCatching {
        val db = firestore(context) ?: return@runCatching settings
        val safeUid = sanitizeId(profile.uid)
        val ref = db.collection("users").document(safeUid)
        val snap = ref.get().await()
        val low = settings.lowThresholdVnd.coerceIn(1_000L, 100_000_000L)
        val high = settings.highThresholdVnd.coerceAtLeast(low + 1L).coerceAtMost(1_000_000_000L)
        val safeLimit = settings.monthlyLimitVnd.coerceIn(100_000L, 10_000_000_000L)
        if (snap.exists()) {
            if (preferLocal) {
                if (profile.emailVerified) {
                    val updates = hashMapOf<String, Any>(
                        "userName" to settings.userName.trim().take(80).ifBlank { profile.name.take(80).ifBlank { "Minh Anh" } },
                        "monthlyLimit" to safeLimit,
                        "thresholdLow" to low,
                        "thresholdHigh" to high,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    ref.update(updates).await()
                }
                return@runCatching settings
            }
            val remoteLow = (snap.getLong("thresholdLow") ?: settings.lowThresholdVnd).coerceAtLeast(1_000L)
            val remoteHigh = (snap.getLong("thresholdHigh") ?: settings.highThresholdVnd).coerceAtLeast(remoteLow + 1L)
            return@runCatching BudgetSettings(
                userName = snap.getString("userName")?.takeIf { it.isNotBlank() } ?: settings.userName,
                monthlyLimitVnd = (snap.getLong("monthlyLimit") ?: settings.monthlyLimitVnd).coerceAtLeast(100_000L),
                lowThresholdVnd = remoteLow,
                highThresholdVnd = remoteHigh
            )
        }
        if (profile.emailVerified) {
            val payload = hashMapOf<String, Any>(
                "uid" to safeUid,
                "userName" to settings.userName.trim().take(80).ifBlank { profile.name.take(80).ifBlank { "Minh Anh" } },
                "email" to profile.email.take(160).ifBlank { "user@tally.local" },
                "monthlyLimit" to safeLimit,
                "thresholdLow" to low,
                "thresholdHigh" to high,
                "currency" to "₫",
                "darkMode" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }
        settings
    }

    suspend fun updateRemoteProfileSettings(
        context: Context,
        uid: String,
        settings: BudgetSettings
    ): Result<Boolean> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching false
        if (!user.isEmailVerified) return@runCatching false
        val db = firestore(context) ?: return@runCatching false
        val safeUid = sanitizeId(uid)
        val ref = db.collection("users").document(safeUid)
        val low = settings.lowThresholdVnd.coerceIn(1_000L, 100_000_000L)
        val high = settings.highThresholdVnd.coerceAtLeast(low + 1L).coerceAtMost(1_000_000_000L)
        val safeLimit = settings.monthlyLimitVnd.coerceIn(100_000L, 10_000_000_000L)
        val safeName = settings.userName.trim().take(80).ifBlank {
            user.displayName?.trim()?.take(80)?.ifBlank { "Minh Anh" } ?: "Minh Anh"
        }
        val snap = ref.get().await()
        if (snap.exists()) {
            val updates = hashMapOf<String, Any>(
                "userName" to safeName,
                "monthlyLimit" to safeLimit,
                "thresholdLow" to low,
                "thresholdHigh" to high,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
        } else {
            val payload = hashMapOf<String, Any>(
                "uid" to safeUid,
                "userName" to safeName,
                "email" to (user.email?.trim()?.take(160)?.ifBlank { "user@tally.local" } ?: "user@tally.local"),
                "monthlyLimit" to safeLimit,
                "thresholdLow" to low,
                "thresholdHigh" to high,
                "currency" to "₫",
                "darkMode" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }
        true
    }

    suspend fun fetchRemoteTransactions(context: Context, uid: String): Result<List<Transaction>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val safeUid = sanitizeId(uid)
        val snap = db.collection("users").document(safeUid)
            .collection("transactions")
            .whereEqualTo("ownerId", safeUid)
            .limit(200)
            .get()
            .await()

        snap.documents.mapNotNull { doc ->
            runCatching {
                val amount = (doc.getLong("amount") ?: 0L).coerceAtLeast(0L)
                if (amount <= 0L) return@runCatching null
                val preset = doc.getString("photoPreset")?.takeIf { it in validPresets }
                Transaction(
                    id = doc.id,
                    title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: "Giao dịch",
                    amountVnd = amount,
                    type = if (doc.getString("type") == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE,
                    category = runCatching { TransactionCategory.valueOf(doc.getString("category") ?: "OTHER") }
                        .getOrDefault(TransactionCategory.OTHER),
                    date = runCatching { LocalDate.parse(doc.getString("date") ?: "") }
                        .getOrDefault(LocalDate.of(2026, 12, 29)),
                    note = doc.getString("note"),
                    photoUri = preset?.let { "preset:$it" },
                    isBillPayment = doc.getBoolean("isBillPayment") ?: false,
                    isSynced = true
                )
            }.getOrNull()
        }
    }

    suspend fun fetchRemoteBills(context: Context, uid: String): Result<List<Bill>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val safeUid = sanitizeId(uid)
        val snap = db.collection("users").document(safeUid)
            .collection("bills")
            .whereEqualTo("ownerId", safeUid)
            .limit(100)
            .get()
            .await()

        snap.documents.mapNotNull { doc ->
            runCatching {
                val amount = (doc.getLong("amount") ?: 0L).coerceAtLeast(0L)
                if (amount <= 0L) return@runCatching null
                Bill(
                    id = doc.id,
                    title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: "Hóa đơn",
                    amountVnd = amount,
                    dueDate = runCatching { LocalDate.parse(doc.getString("dueDate") ?: "") }
                        .getOrDefault(LocalDate.of(2026, 12, 30)),
                    category = runCatching { TransactionCategory.valueOf(doc.getString("category") ?: "HOUSING") }
                        .getOrDefault(TransactionCategory.HOUSING),
                    recurringMonthly = doc.getBoolean("recurringMonthly") ?: true,
                    isPaid = doc.getBoolean("isPaid") ?: false,
                    note = doc.getString("note")
                )
            }.getOrNull()
        }
    }

    suspend fun pushTransaction(context: Context, uid: String, tx: Transaction): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching
        if (!user.isEmailVerified) return@runCatching
        val db = firestore(context) ?: return@runCatching
        val safeUid = sanitizeId(uid)
        val safeTxId = sanitizeId(tx.id)
        val payload = hashMapOf<String, Any>(
            "ownerId" to safeUid,
            "title" to tx.title.trim().take(120).ifBlank { "Giao dịch" },
            "amount" to tx.amountVnd.coerceIn(1L, 10_000_000_000L),
            "type" to tx.type.name,
            "category" to tx.category.name,
            "date" to tx.date.toString(),
            "isBillPayment" to tx.isBillPayment,
            "createdAt" to FieldValue.serverTimestamp()
        )
        tx.note?.trim()?.takeIf { it.isNotBlank() }?.let { payload["note"] = it.take(300) }
        val preset = tx.photoUri?.let { uri ->
            if (uri.startsWith("preset:")) uri.removePrefix("preset:").takeIf { it in validPresets } else null
        }
        if (preset != null) payload["photoPreset"] = preset
        db.collection("users").document(safeUid).collection("transactions").document(safeTxId).set(payload).await()
    }

    suspend fun deleteRemoteTransaction(context: Context, uid: String, txId: String): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching
        if (!user.isEmailVerified) return@runCatching
        val db = firestore(context) ?: return@runCatching
        db.collection("users").document(sanitizeId(uid))
            .collection("transactions").document(sanitizeId(txId)).delete().await()
    }

    suspend fun pushBill(context: Context, uid: String, bill: Bill): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching
        if (!user.isEmailVerified) return@runCatching
        val db = firestore(context) ?: return@runCatching
        val safeUid = sanitizeId(uid)
        val payload = hashMapOf<String, Any>(
            "ownerId" to safeUid,
            "title" to bill.title.trim().take(120).ifBlank { "Hóa đơn" },
            "amount" to bill.amountVnd.coerceIn(1L, 10_000_000_000L),
            "dueDate" to bill.dueDate.toString(),
            "category" to bill.category.name,
            "recurringMonthly" to bill.recurringMonthly,
            "isPaid" to bill.isPaid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        bill.note?.trim()?.takeIf { it.isNotBlank() }?.let { payload["note"] = it.take(300) }
        db.collection("users").document(safeUid).collection("bills").document(sanitizeId(bill.id)).set(payload).await()
    }

    suspend fun updateRemoteBillPaid(context: Context, uid: String, billId: String, isPaid: Boolean): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching
        if (!user.isEmailVerified) return@runCatching
        val db = firestore(context) ?: return@runCatching
        db.collection("users").document(sanitizeId(uid))
            .collection("bills").document(sanitizeId(billId))
            .update(mapOf("isPaid" to isPaid, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    suspend fun deleteRemoteBill(context: Context, uid: String, billId: String): Result<Unit> = runCatching {
        val user = auth(context)?.currentUser ?: return@runCatching
        if (!user.isEmailVerified) return@runCatching
        val db = firestore(context) ?: return@runCatching
        db.collection("users").document(sanitizeId(uid))
            .collection("bills").document(sanitizeId(billId)).delete().await()
    }
}
