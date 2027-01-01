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
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.domain.model.AdminManagedUser
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BillingConfig
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.PaymentOrderInfo
import com.monii.moneycalendar.domain.model.PromoCodeInfo
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.SubscriptionSource
import com.monii.moneycalendar.domain.model.SubscriptionTier
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.util.DeviceIdentity
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.Date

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

    // ---------------------------------------------------------------------------
    // VIP Subscription, 3-Day Free Trial & Admin Promo Codes
    // ---------------------------------------------------------------------------
    suspend fun checkIsAdmin(context: Context, profile: FirebaseUserProfile): Boolean {
        if (!profile.emailVerified) return false
        if (profile.email.equals(VipConstants.ADMIN_EMAIL, ignoreCase = true)) return true
        return runCatching {
            val db = firestore(context) ?: return@runCatching false
            val snap = db.collection("admins").document(sanitizeId(profile.uid)).get().await()
            snap.exists()
        }.getOrDefault(false)
    }

    private const val DEVICE_LOCK_DAYS = 3L
    private const val DEVICE_LOCK_REASON_3D =
        "Tạm khóa 3 ngày do phát hiện 3 tài khoản đăng nhập trên cùng 1 thiết bị. Nếu tái phạm sẽ bị khóa vĩnh viễn."
    private const val DEVICE_LOCK_REASON_PERM =
        "Khóa vĩnh viễn do tái phạm đăng nhập nhiều tài khoản trên cùng 1 thiết bị."

    private fun uniqueCappedUids(raw: Any?, addUid: String? = null): List<String> {
        val out = mutableListOf<String>()
        if (raw is List<*>) {
            for (item in raw) {
                val s = (item as? String)?.trim().orEmpty()
                if (s.isNotEmpty() && s !in out && out.size < 10) {
                    out.add(s)
                }
            }
        }
        val cleanAdd = addUid?.trim().orEmpty()
        if (cleanAdd.isNotEmpty() && cleanAdd !in out && out.size < 10) {
            out.add(cleanAdd)
        }
        return out
    }

    suspend fun ensureRemoteSubscription(
        context: Context,
        profile: FirebaseUserProfile
    ): Result<SubscriptionInfo> = runCatching {
        val nowMs = System.currentTimeMillis()
        val defaultTrialEndMs = nowMs + VipConstants.TRIAL_DURATION_DAYS * VipConstants.DAY_MS
        val safeUid = sanitizeId(profile.uid)
        val isAdminAccount = profile.email.equals(VipConstants.ADMIN_EMAIL, ignoreCase = true)

        val db = firestore(context) ?: return@runCatching SubscriptionInfo(
            uid = safeUid,
            tier = if (isAdminAccount) SubscriptionTier.VIP_LIFETIME else SubscriptionTier.FREE,
            vipUntilMs = if (isAdminAccount) VipConstants.VIP_LIFETIME_SENTINEL_MS else nowMs,
            trialEndsAtMs = if (isAdminAccount) nowMs else defaultTrialEndMs,
            source = if (isAdminAccount) SubscriptionSource.ADMIN else SubscriptionSource.TRIAL,
            trialEligible = true
        )

        val subRef = db.collection("subscriptions").document(safeUid)
        val snap = subRef.get().await()
        val existingSub = if (snap.exists()) parseSubSnapshot(safeUid, snap) else null

        // Admin account is exempt from multi-account device penalties & locking.
        if (isAdminAccount) {
            if (existingSub != null) return@runCatching existingSub
            if (profile.emailVerified) {
                subRef.set(
                    hashMapOf<String, Any>(
                        "uid" to safeUid,
                        "tier" to SubscriptionTier.VIP_LIFETIME.storageKey,
                        "vipUntil" to Timestamp(Date(VipConstants.VIP_LIFETIME_SENTINEL_MS)),
                        "trialEndsAt" to Timestamp(Date(nowMs)),
                        "source" to SubscriptionSource.ADMIN.storageKey,
                        "isLocked" to false,
                        "lockReason" to "",
                        "isPermanentLock" to false,
                        "trialEligible" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            return@runCatching SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.VIP_LIFETIME,
                vipUntilMs = VipConstants.VIP_LIFETIME_SENTINEL_MS,
                trialEndsAtMs = nowMs,
                source = SubscriptionSource.ADMIN,
                isLocked = false,
                isPermanentLock = false,
                trialEligible = true
            )
        }

        // Unverified accounts receive read-only provisional status without writing Firestore.
        if (!profile.emailVerified) {
            return@runCatching existingSub ?: SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.FREE,
                vipUntilMs = nowMs,
                trialEndsAtMs = defaultTrialEndMs,
                source = SubscriptionSource.TRIAL,
                trialEligible = true
            )
        }

        // Keep permanently locked accounts locked immediately.
        if (existingSub?.isLocked == true && existingSub.isPermanentLock) {
            return@runCatching existingSub
        }

        val deviceId = DeviceIdentity.getDeviceId(context)
        val deviceRef = db.collection("deviceRegistries").document(deviceId)
        val devSnap = deviceRef.get().await()

        if (!devSnap.exists()) {
            // First verified account on this device claims the single 3-day new-user trial.
            val batch = db.batch()
            batch.set(
                deviceRef,
                hashMapOf<String, Any>(
                    "deviceId" to deviceId,
                    "trialClaimedByUid" to safeUid,
                    "accountUids" to listOf(safeUid),
                    "postUnlockUids" to listOf(safeUid),
                    "strikeCount" to 0L,
                    "lockedUntil" to FieldValue.serverTimestamp(),
                    "isPermanentLock" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (existingSub == null) {
                batch.set(
                    subRef,
                    hashMapOf<String, Any>(
                        "uid" to safeUid,
                        "tier" to SubscriptionTier.FREE.storageKey,
                        "vipUntil" to FieldValue.serverTimestamp(),
                        "trialEndsAt" to Timestamp(Date(defaultTrialEndMs)),
                        "source" to SubscriptionSource.TRIAL.storageKey,
                        "isLocked" to false,
                        "lockReason" to "",
                        "isPermanentLock" to false,
                        "lastDeviceId" to deviceId,
                        "trialEligible" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                return@runCatching SubscriptionInfo(
                    uid = safeUid,
                    tier = SubscriptionTier.FREE,
                    vipUntilMs = nowMs,
                    trialEndsAtMs = defaultTrialEndMs,
                    source = SubscriptionSource.TRIAL,
                    isLocked = false,
                    isPermanentLock = false,
                    lastDeviceId = deviceId,
                    trialEligible = true
                )
            }

            val canUnlockExpiredTemp = existingSub.isLocked &&
                !existingSub.isPermanentLock &&
                existingSub.lockedUntilMs in 1..nowMs

            if (canUnlockExpiredTemp || existingSub.lastDeviceId != deviceId) {
                val patch = hashMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (canUnlockExpiredTemp) {
                    patch["isLocked"] = false
                    patch["lockReason"] = ""
                }
                if (existingSub.lastDeviceId != deviceId) {
                    patch["lastDeviceId"] = deviceId
                }
                batch.update(subRef, patch)
            }
            batch.commit().await()
            return@runCatching existingSub.copy(
                isLocked = if (canUnlockExpiredTemp) false else existingSub.isLocked,
                lockReason = if (canUnlockExpiredTemp) null else existingSub.lockReason,
                lastDeviceId = deviceId
            )
        }

        // Device already registered in Firestore.
        val trialClaimedByUid = devSnap.getString("trialClaimedByUid").orEmpty()
        val isTrialOwner = trialClaimedByUid == safeUid
        val prevAccountUids = uniqueCappedUids(devSnap.get("accountUids"))
        val nextAccountUids = uniqueCappedUids(prevAccountUids, safeUid)
        val prevPostUnlockUids = uniqueCappedUids(devSnap.get("postUnlockUids"))
        val prevStrike = (devSnap.getLong("strikeCount") ?: 0L).toInt()
        val prevLockedUntilMs = devSnap.getTimestamp("lockedUntil")?.toDate()?.time ?: 0L
        val prevPermanent = devSnap.getBoolean("isPermanentLock") ?: false
        val prevUpdatedAtMs = devSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L

        var nextPostUnlockUids = prevPostUnlockUids
        var nextStrike = prevStrike
        var nextLockedUntilMs = prevLockedUntilMs
        var nextPermanent = prevPermanent
        var violationJustTriggered = false

        when {
            prevPermanent -> {
                nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid)
            }
            prevStrike == 0 -> {
                nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid)
                if (nextAccountUids.size >= 3) {
                    // Strike 1: 3 distinct accounts on same device -> lock ALL 3 for 3 days.
                    nextStrike = 1
                    nextPermanent = false
                    nextLockedUntilMs = nowMs + DEVICE_LOCK_DAYS * VipConstants.DAY_MS
                    violationJustTriggered = true
                }
            }
            prevStrike == 1 -> {
                if (prevLockedUntilMs > nowMs) {
                    nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid)
                    if (nextAccountUids.size > prevAccountUids.size && nextAccountUids.size >= 4) {
                        nextStrike = 2
                        nextPermanent = true
                        nextLockedUntilMs = VipConstants.VIP_LIFETIME_SENTINEL_MS
                        violationJustTriggered = true
                    }
                } else {
                    // 3-day temporary lock expired.
                    nextPostUnlockUids = if (prevUpdatedAtMs < prevLockedUntilMs) {
                        listOf(safeUid)
                    } else {
                        uniqueCappedUids(nextPostUnlockUids, safeUid)
                    }
                    // Repeat offense: 4th new account OR 3+ accounts signing in again after unlock.
                    if (nextAccountUids.size >= 4 || nextPostUnlockUids.size >= 3) {
                        nextStrike = 2
                        nextPermanent = true
                        nextLockedUntilMs = VipConstants.VIP_LIFETIME_SENTINEL_MS
                        violationJustTriggered = true
                    }
                }
            }
        }

        val deviceCurrentlyLocked = nextPermanent || (nextStrike >= 1 && nextLockedUntilMs > nowMs)
        val lockReason = if (nextPermanent) DEVICE_LOCK_REASON_PERM else DEVICE_LOCK_REASON_3D
        val lockUntilTs = Timestamp(Date(if (nextLockedUntilMs > 0L) nextLockedUntilMs else nowMs))

        val deviceNeedsUpdate =
            nextAccountUids.size != prevAccountUids.size ||
                nextPostUnlockUids != prevPostUnlockUids ||
                nextStrike != prevStrike ||
                nextPermanent != prevPermanent ||
                violationJustTriggered

        val batch = db.batch()
        if (deviceNeedsUpdate) {
            val devPatch = hashMapOf<String, Any>(
                "accountUids" to nextAccountUids,
                "postUnlockUids" to nextPostUnlockUids,
                "strikeCount" to nextStrike.toLong(),
                "lockedUntil" to lockUntilTs,
                "isPermanentLock" to nextPermanent,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (violationJustTriggered) {
                devPatch["lastViolationAt"] = FieldValue.serverTimestamp()
            }
            batch.update(deviceRef, devPatch)
        }

        var subDirty = false
        val resultSub: SubscriptionInfo
        if (existingSub == null) {
            val trialEligible = isTrialOwner
            val trialEndsAtMs = if (trialEligible) defaultTrialEndMs else nowMs
            val subPayload = hashMapOf<String, Any>(
                "uid" to safeUid,
                "tier" to SubscriptionTier.FREE.storageKey,
                "vipUntil" to FieldValue.serverTimestamp(),
                "trialEndsAt" to if (trialEligible) Timestamp(Date(trialEndsAtMs)) else FieldValue.serverTimestamp(),
                "source" to SubscriptionSource.TRIAL.storageKey,
                "isLocked" to deviceCurrentlyLocked,
                "lockReason" to if (deviceCurrentlyLocked) lockReason else "",
                "isPermanentLock" to (deviceCurrentlyLocked && nextPermanent),
                "lastDeviceId" to deviceId,
                "trialEligible" to trialEligible,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (deviceCurrentlyLocked) {
                subPayload["lockedUntil"] = lockUntilTs
            }
            batch.set(subRef, subPayload)
            subDirty = true
            resultSub = SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.FREE,
                vipUntilMs = nowMs,
                trialEndsAtMs = trialEndsAtMs,
                source = SubscriptionSource.TRIAL,
                isLocked = deviceCurrentlyLocked,
                lockReason = if (deviceCurrentlyLocked) lockReason else null,
                lockedUntilMs = if (deviceCurrentlyLocked) nextLockedUntilMs else 0L,
                isPermanentLock = deviceCurrentlyLocked && nextPermanent,
                lastDeviceId = deviceId,
                trialEligible = trialEligible
            )
        } else {
            val patch = hashMapOf<String, Any>()
            var updatedSub = existingSub.copy(lastDeviceId = deviceId)
            if (existingSub.lastDeviceId != deviceId) {
                patch["lastDeviceId"] = deviceId
            }

            if (deviceCurrentlyLocked) {
                val canPropagate = existingSub.lastDeviceId == deviceId
                if (canPropagate && (
                        !existingSub.isLocked ||
                            violationJustTriggered ||
                            existingSub.isPermanentLock != nextPermanent ||
                            existingSub.lockedUntilMs != nextLockedUntilMs
                        )
                ) {
                    patch["isLocked"] = true
                    patch["lockReason"] = lockReason
                    patch["lockedUntil"] = lockUntilTs
                    patch["isPermanentLock"] = nextPermanent
                }
                updatedSub = updatedSub.copy(
                    isLocked = true,
                    lockReason = lockReason,
                    lockedUntilMs = nextLockedUntilMs,
                    isPermanentLock = nextPermanent
                )
            } else if (
                existingSub.isLocked &&
                !existingSub.isPermanentLock &&
                existingSub.lockedUntilMs in 1..nowMs
            ) {
                patch["isLocked"] = false
                patch["lockReason"] = ""
                updatedSub = updatedSub.copy(
                    isLocked = false,
                    lockReason = null
                )
            }

            if (patch.isNotEmpty()) {
                patch["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(subRef, patch)
                subDirty = true
            }
            resultSub = updatedSub
        }

        // Propagate lock to ALL companion accounts registered on this same device.
        var companionUpdated = false
        if (violationJustTriggered && nextAccountUids.size >= 3) {
            val otherUids = nextAccountUids.filter { it != safeUid }
            for (otherUid in otherUids) {
                val otherSafeUid = sanitizeId(otherUid)
                val otherRef = db.collection("subscriptions").document(otherSafeUid)
                val otherSnap = runCatching { otherRef.get().await() }.getOrNull() ?: continue
                if (!otherSnap.exists()) continue
                if (otherSnap.getString("lastDeviceId") != deviceId) continue
                val alreadyPerm = otherSnap.getBoolean("isPermanentLock") ?: false
                if (alreadyPerm && !nextPermanent) continue
                batch.update(
                    otherRef,
                    mapOf(
                        "isLocked" to true,
                        "lockReason" to lockReason,
                        "lockedUntil" to lockUntilTs,
                        "isPermanentLock" to nextPermanent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                companionUpdated = true
            }
        }

        if (deviceNeedsUpdate || subDirty || companionUpdated) {
            batch.commit().await()
        }
        resultSub
    }

    suspend fun redeemPromoCode(
        context: Context,
        rawCode: String
    ): Result<Pair<SubscriptionInfo, String>> = runCatching {
        val user = auth(context)?.currentUser
            ?: throw IllegalStateException("Vui lòng đăng nhập tài khoản để nhập mã khuyến mại.")
        if (!user.isEmailVerified) {
            throw IllegalStateException("Vui lòng xác minh email trước khi kích hoạt mã khuyến mại.")
        }
        val code = VipConstants.normalizePromoCode(rawCode)
        if (!VipConstants.isValidPromoCodeFormat(code)) {
            throw IllegalStateException("Mã khuyến mại gồm 4–32 ký tự in hoa, số, '-' hoặc '_'.")
        }
        val db = firestore(context)
            ?: throw IllegalStateException("Firestore chưa sẵn sàng trên thiết bị này.")
        val safeUid = sanitizeId(user.uid)
        val subRef = db.collection("subscriptions").document(safeUid)
        val promoRef = db.collection("promoCodes").document(code)
        val redemptionRef = promoRef.collection("redemptions").document(safeUid)

        val promoSnap = promoRef.get().await()
        if (!promoSnap.exists()) {
            throw IllegalStateException("Không tìm thấy mã khuyến mại này.")
        }
        val redemptionSnap = redemptionRef.get().await()
        if (redemptionSnap.exists()) {
            throw IllegalStateException("Tài khoản của bạn đã sử dụng mã này rồi.")
        }
        val active = promoSnap.getBoolean("active") ?: false
        val usedCount = promoSnap.getLong("usedCount") ?: 0L
        val maxUses = promoSnap.getLong("maxUses") ?: 0L
        val durationDays = (promoSnap.getLong("durationDays") ?: 365L).coerceIn(1L, 3650L)
        val expiresAtMs = promoSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
        val planTier = SubscriptionTier.VIP_YEARLY
        val nowMs = System.currentTimeMillis()

        if (!active) throw IllegalStateException("Mã khuyến mại này đã tạm khóa.")
        if (expiresAtMs <= nowMs) throw IllegalStateException("Mã khuyến mại này đã hết hạn.")
        if (usedCount >= maxUses) throw IllegalStateException("Mã khuyến mại này đã hết lượt sử dụng.")

        var subSnap = subRef.get().await()
        if (!subSnap.exists()) {
            val profile = user.toProfile(inferProvider(user))
            ensureRemoteSubscription(context, profile).getOrThrow()
            subSnap = subRef.get().await()
        }
        if (VipConstants.isCurrentlyLocked(parseSubSnapshot(safeUid, subSnap))) {
            throw IllegalStateException("Tài khoản đang bị khóa, không thể kích hoạt mã.")
        }
        val existingVipMs = subSnap.getTimestamp("vipUntil")?.toDate()?.time ?: nowMs
        val existingTrialMs = subSnap.getTimestamp("trialEndsAt")?.toDate()?.time
            ?: (nowMs + VipConstants.TRIAL_DURATION_DAYS * VipConstants.DAY_MS)
        val newVipMs = maxOf(existingVipMs, nowMs) + durationDays * VipConstants.DAY_MS

        val batch = db.batch()
        batch.update(
            subRef,
            mapOf(
                "tier" to planTier.storageKey,
                "vipUntil" to Timestamp(Date(newVipMs)),
                "lastPromoCode" to code,
                "source" to SubscriptionSource.PROMO.storageKey,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            promoRef,
            mapOf(
                "usedCount" to usedCount + 1L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            redemptionRef,
            mapOf(
                "uid" to safeUid,
                "code" to code,
                "redeemedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        val updatedSub = SubscriptionInfo(
            uid = safeUid,
            tier = planTier,
            vipUntilMs = newVipMs,
            trialEndsAtMs = existingTrialMs,
            source = SubscriptionSource.PROMO,
            lastPromoCode = code
        )
        updatedSub to "Đã kích hoạt VIP $durationDays ngày từ mã $code!"
    }

    suspend fun listAdminPromoCodes(context: Context, adminUid: String): Result<List<PromoCodeInfo>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val safeUid = sanitizeId(adminUid)
        val snap = db.collection("promoCodes")
            .whereEqualTo("createdBy", safeUid)
            .limit(50)
            .get()
            .await()
        snap.documents.mapNotNull { doc ->
            runCatching {
                PromoCodeInfo(
                    code = doc.getString("code") ?: doc.id,
                    planTier = SubscriptionTier.VIP_YEARLY,
                    durationDays = (doc.getLong("durationDays") ?: 365L).toInt(),
                    maxUses = (doc.getLong("maxUses") ?: 1L).toInt(),
                    usedCount = (doc.getLong("usedCount") ?: 0L).toInt(),
                    active = doc.getBoolean("active") ?: true,
                    expiresAtMs = doc.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                    note = doc.getString("note"),
                    createdBy = doc.getString("createdBy").orEmpty()
                )
            }.getOrNull()
        }.sortedByDescending { it.expiresAtMs }
    }

    suspend fun createAdminPromoCode(
        context: Context,
        adminUid: String,
        rawCode: String,
        durationDays: Int,
        maxUses: Int,
        validDays: Int,
        note: String?
    ): Result<PromoCodeInfo> = runCatching {
        val db = firestore(context)
            ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val code = VipConstants.normalizePromoCode(rawCode)
        if (!VipConstants.isValidPromoCodeFormat(code)) {
            throw IllegalStateException("Mã phải dài 4–32 ký tự (A–Z, 0–9, '-', '_').")
        }
        val safeDuration = durationDays.coerceIn(1, 3650)
        val safeMaxUses = maxUses.coerceIn(1, 10000)
        val safeValidDays = validDays.coerceIn(1, 365)
        val expiresAtMs = System.currentTimeMillis() + safeValidDays.toLong() * VipConstants.DAY_MS
        val safeUid = sanitizeId(adminUid)
        val cleanNote = note?.trim()?.take(120)?.takeIf { it.isNotBlank() }

        val ref = db.collection("promoCodes").document(code)
        val existing = ref.get().await()
        if (existing.exists()) {
            throw IllegalStateException("Mã $code đã tồn tại. Hãy chọn mã khác.")
        }
        val payload = hashMapOf<String, Any>(
            "code" to code,
            "planTier" to SubscriptionTier.VIP_YEARLY.storageKey,
            "durationDays" to safeDuration.toLong(),
            "maxUses" to safeMaxUses.toLong(),
            "usedCount" to 0L,
            "active" to true,
            "expiresAt" to Timestamp(Date(expiresAtMs)),
            "createdBy" to safeUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (cleanNote != null) payload["note"] = cleanNote
        ref.set(payload).await()
        PromoCodeInfo(
            code = code,
            planTier = SubscriptionTier.VIP_YEARLY,
            durationDays = safeDuration,
            maxUses = safeMaxUses,
            usedCount = 0,
            active = true,
            expiresAtMs = expiresAtMs,
            note = cleanNote,
            createdBy = safeUid
        )
    }

    suspend fun toggleAdminPromoActive(context: Context, code: String, active: Boolean): Result<Unit> = runCatching {
        val db = firestore(context) ?: return@runCatching
        val normalized = VipConstants.normalizePromoCode(code)
        db.collection("promoCodes").document(normalized)
            .update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    suspend fun deleteAdminPromoCode(context: Context, code: String): Result<Unit> = runCatching {
        val db = firestore(context) ?: return@runCatching
        val normalized = VipConstants.normalizePromoCode(code)
        db.collection("promoCodes").document(normalized).delete().await()
    }

    // ---------------------------------------------------------------------------
    // Admin User Management (view plans, lock/unlock, grant/revoke VIP)
    // ---------------------------------------------------------------------------
    private fun parseSubSnapshot(safeUid: String, doc: com.google.firebase.firestore.DocumentSnapshot): SubscriptionInfo {
        return SubscriptionInfo(
            uid = safeUid,
            tier = SubscriptionTier.fromKey(doc.getString("tier")),
            vipUntilMs = doc.getTimestamp("vipUntil")?.toDate()?.time ?: 0L,
            trialEndsAtMs = doc.getTimestamp("trialEndsAt")?.toDate()?.time ?: 0L,
            source = SubscriptionSource.fromKey(doc.getString("source")),
            lastPromoCode = doc.getString("lastPromoCode")?.takeIf { it.isNotBlank() },
            isLocked = doc.getBoolean("isLocked") ?: false,
            lockReason = doc.getString("lockReason")?.takeIf { it.isNotBlank() },
            lockedUntilMs = doc.getTimestamp("lockedUntil")?.toDate()?.time ?: 0L,
            isPermanentLock = doc.getBoolean("isPermanentLock") ?: false,
            lastDeviceId = doc.getString("lastDeviceId")?.takeIf { it.isNotBlank() },
            trialEligible = doc.getBoolean("trialEligible") ?: true
        )
    }

    suspend fun listAdminManagedUsers(context: Context): Result<List<AdminManagedUser>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val usersSnap = db.collection("users").limit(100).get().await()
        val subsSnap = db.collection("subscriptions").limit(100).get().await()

        val subMap = mutableMapOf<String, SubscriptionInfo>()
        for (doc in subsSnap.documents) {
            val uid = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: doc.id
            subMap[uid] = parseSubSnapshot(uid, doc)
        }

        val users = mutableListOf<AdminManagedUser>()
        val seen = mutableSetOf<String>()
        for (doc in usersSnap.documents) {
            val uid = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: doc.id
            seen.add(uid)
            users.add(
                AdminManagedUser(
                    uid = uid,
                    userName = doc.getString("userName")?.takeIf { it.isNotBlank() } ?: "Người dùng",
                    email = doc.getString("email").orEmpty(),
                    monthlyLimitVnd = doc.getLong("monthlyLimit") ?: 0L,
                    createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    subscription = subMap[uid]
                )
            )
        }
        for ((uid, sub) in subMap) {
            if (uid in seen) continue
            users.add(
                AdminManagedUser(
                    uid = uid,
                    userName = "Người dùng chưa tạo hồ sơ",
                    email = "",
                    subscription = sub
                )
            )
        }
        users.sortedWith(
            compareByDescending<AdminManagedUser> { VipConstants.isCurrentlyLocked(it.subscription) }
                .thenByDescending { it.createdAtMs }
        )
    }

    suspend fun adminSetUserLock(
        context: Context,
        targetUid: String,
        existingSub: SubscriptionInfo?,
        isLocked: Boolean,
        reason: String?
    ): Result<SubscriptionInfo> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeUid = sanitizeId(targetUid)
        val ref = db.collection("subscriptions").document(safeUid)
        val cleanReason = if (isLocked) reason?.trim()?.take(160).orEmpty() else ""
        val nowMs = System.currentTimeMillis()
        val lockUntilMs = if (isLocked) VipConstants.VIP_LIFETIME_SENTINEL_MS else nowMs
        if (existingSub == null) {
            val payload = hashMapOf<String, Any>(
                "uid" to safeUid,
                "tier" to SubscriptionTier.FREE.storageKey,
                "vipUntil" to FieldValue.serverTimestamp(),
                "trialEndsAt" to Timestamp(Date(nowMs)),
                "source" to SubscriptionSource.ADMIN.storageKey,
                "isLocked" to isLocked,
                "lockReason" to cleanReason,
                "isPermanentLock" to isLocked,
                "lockedUntil" to Timestamp(Date(lockUntilMs)),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.FREE,
                vipUntilMs = nowMs,
                trialEndsAtMs = nowMs,
                source = SubscriptionSource.ADMIN,
                isLocked = isLocked,
                lockReason = cleanReason.takeIf { it.isNotBlank() },
                lockedUntilMs = if (isLocked) VipConstants.VIP_LIFETIME_SENTINEL_MS else 0L,
                isPermanentLock = isLocked
            )
        } else {
            ref.update(
                mapOf(
                    "isLocked" to isLocked,
                    "lockReason" to cleanReason,
                    "isPermanentLock" to isLocked,
                    "lockedUntil" to Timestamp(Date(lockUntilMs)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            existingSub.copy(
                isLocked = isLocked,
                lockReason = cleanReason.takeIf { it.isNotBlank() },
                lockedUntilMs = if (isLocked) VipConstants.VIP_LIFETIME_SENTINEL_MS else 0L,
                isPermanentLock = isLocked
            )
        }
    }

    suspend fun adminGrantUserVip(
        context: Context,
        targetUid: String,
        existingSub: SubscriptionInfo?,
        durationDays: Int
    ): Result<SubscriptionInfo> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeUid = sanitizeId(targetUid)
        val ref = db.collection("subscriptions").document(safeUid)
        val nowMs = System.currentTimeMillis()
        val safeDays = durationDays.coerceIn(1, 3650)
        val newVipMs = maxOf(existingSub?.vipUntilMs ?: nowMs, nowMs) + safeDays.toLong() * VipConstants.DAY_MS
        val tier = if (safeDays <= 35) SubscriptionTier.VIP_MONTHLY else SubscriptionTier.VIP_YEARLY

        if (existingSub == null) {
            ref.set(
                hashMapOf<String, Any>(
                    "uid" to safeUid,
                    "tier" to tier.storageKey,
                    "vipUntil" to Timestamp(Date(newVipMs)),
                    "trialEndsAt" to Timestamp(Date(nowMs)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "isLocked" to false,
                    "lockReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            SubscriptionInfo(
                uid = safeUid,
                tier = tier,
                vipUntilMs = newVipMs,
                trialEndsAtMs = nowMs,
                source = SubscriptionSource.ADMIN
            )
        } else {
            ref.update(
                mapOf(
                    "tier" to tier.storageKey,
                    "vipUntil" to Timestamp(Date(newVipMs)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            existingSub.copy(
                tier = tier,
                vipUntilMs = newVipMs,
                source = SubscriptionSource.ADMIN
            )
        }
    }

    suspend fun adminGrantUserLifetime(
        context: Context,
        targetUid: String,
        existingSub: SubscriptionInfo?
    ): Result<SubscriptionInfo> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeUid = sanitizeId(targetUid)
        val ref = db.collection("subscriptions").document(safeUid)
        val nowMs = System.currentTimeMillis()
        if (existingSub == null) {
            ref.set(
                hashMapOf<String, Any>(
                    "uid" to safeUid,
                    "tier" to SubscriptionTier.VIP_LIFETIME.storageKey,
                    "vipUntil" to Timestamp(Date(VipConstants.VIP_LIFETIME_SENTINEL_MS)),
                    "trialEndsAt" to Timestamp(Date(nowMs)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "isLocked" to false,
                    "lockReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.VIP_LIFETIME,
                vipUntilMs = VipConstants.VIP_LIFETIME_SENTINEL_MS,
                trialEndsAtMs = nowMs,
                source = SubscriptionSource.ADMIN
            )
        } else {
            ref.update(
                mapOf(
                    "tier" to SubscriptionTier.VIP_LIFETIME.storageKey,
                    "vipUntil" to Timestamp(Date(VipConstants.VIP_LIFETIME_SENTINEL_MS)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            existingSub.copy(
                tier = SubscriptionTier.VIP_LIFETIME,
                vipUntilMs = VipConstants.VIP_LIFETIME_SENTINEL_MS,
                source = SubscriptionSource.ADMIN
            )
        }
    }

    suspend fun adminRevokeUserVip(
        context: Context,
        targetUid: String,
        existingSub: SubscriptionInfo?
    ): Result<SubscriptionInfo> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeUid = sanitizeId(targetUid)
        val ref = db.collection("subscriptions").document(safeUid)
        val nowMs = System.currentTimeMillis()
        if (existingSub == null) {
            ref.set(
                hashMapOf<String, Any>(
                    "uid" to safeUid,
                    "tier" to SubscriptionTier.FREE.storageKey,
                    "vipUntil" to Timestamp(Date(nowMs)),
                    "trialEndsAt" to Timestamp(Date(nowMs)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "isLocked" to false,
                    "lockReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            SubscriptionInfo(
                uid = safeUid,
                tier = SubscriptionTier.FREE,
                vipUntilMs = nowMs,
                trialEndsAtMs = nowMs,
                source = SubscriptionSource.ADMIN
            )
        } else {
            val cappedTrial = minOf(existingSub.trialEndsAtMs, nowMs)
            ref.update(
                mapOf(
                    "tier" to SubscriptionTier.FREE.storageKey,
                    "vipUntil" to Timestamp(Date(nowMs)),
                    "trialEndsAt" to Timestamp(Date(cappedTrial)),
                    "source" to SubscriptionSource.ADMIN.storageKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            existingSub.copy(
                tier = SubscriptionTier.FREE,
                vipUntilMs = nowMs,
                trialEndsAtMs = cappedTrial,
                source = SubscriptionSource.ADMIN
            )
        }
    }

    // ---------------------------------------------------------------------------
    // Billing Config (Manager Receiving Bank) & VietQR Payment Orders
    // ---------------------------------------------------------------------------
    suspend fun fetchBillingConfig(context: Context): Result<BillingConfig?> = runCatching {
        val db = firestore(context) ?: return@runCatching null
        val snap = db.collection("appConfig").document("billing").get().await()
        if (!snap.exists()) return@runCatching null
        BillingConfig(
            bankCode = snap.getString("bankCode").orEmpty(),
            bankName = snap.getString("bankName").orEmpty(),
            accountNumber = snap.getString("accountNumber").orEmpty(),
            accountName = snap.getString("accountName").orEmpty(),
            transferPrefix = snap.getString("transferPrefix")?.takeIf { it.isNotBlank() } ?: "TALLY",
            autoApproveEnabled = snap.getBoolean("autoApproveEnabled") ?: true
        )
    }

    suspend fun saveBillingConfig(
        context: Context,
        adminUid: String,
        config: BillingConfig
    ): Result<BillingConfig> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val bankCode = config.bankCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(16)
        val bankName = config.bankName.trim().take(64)
        val accountNumber = config.accountNumber.trim().replace(Regex("[^A-Za-z0-9]"), "").take(32)
        val accountName = config.accountName.trim().uppercase().take(80)
        val transferPrefix = config.transferPrefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            .ifBlank { "TALLY" }.take(12)
        if (bankCode.length < 2 || bankName.length < 2) throw IllegalStateException("Vui lòng chọn ngân hàng.")
        if (accountNumber.length < 6) throw IllegalStateException("Số tài khoản tối thiểu 6 ký tự.")
        if (accountName.length < 2) throw IllegalStateException("Vui lòng nhập tên chủ tài khoản.")
        if (transferPrefix.length < 2) throw IllegalStateException("Tiền tố tối thiểu 2 ký tự.")

        db.collection("appConfig").document("billing").set(
            hashMapOf<String, Any>(
                "bankCode" to bankCode,
                "bankName" to bankName,
                "accountNumber" to accountNumber,
                "accountName" to accountName,
                "transferPrefix" to transferPrefix,
                "autoApproveEnabled" to config.autoApproveEnabled,
                "updatedBy" to sanitizeId(adminUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        BillingConfig(bankCode, bankName, accountNumber, accountName, transferPrefix, config.autoApproveEnabled)
    }

    private fun parsePaymentOrderDoc(doc: com.google.firebase.firestore.DocumentSnapshot): PaymentOrderInfo {
        val tier = SubscriptionTier.fromKey(doc.getString("planTier")).let {
            if (it == SubscriptionTier.VIP_LIFETIME) SubscriptionTier.VIP_LIFETIME else SubscriptionTier.VIP_MONTHLY
        }
        return PaymentOrderInfo(
            orderId = doc.getString("orderId") ?: doc.id,
            uid = doc.getString("uid").orEmpty(),
            userName = doc.getString("userName").orEmpty().ifBlank { "Người dùng" },
            userEmail = doc.getString("userEmail").orEmpty(),
            planTier = tier,
            amountVnd = doc.getLong("amountVnd") ?: if (tier == SubscriptionTier.VIP_LIFETIME) VipConstants.VIP_LIFETIME_PRICE_VND else VipConstants.VIP_MONTHLY_PRICE_VND,
            durationDays = if (tier == SubscriptionTier.VIP_LIFETIME) 0 else 30,
            transferCode = doc.getString("transferCode").orEmpty(),
            status = doc.getString("status") ?: "PENDING",
            bankRefNote = doc.getString("bankRefNote"),
            approvedBy = doc.getString("approvedBy"),
            createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
        )
    }

    suspend fun createPaymentOrder(
        context: Context,
        userName: String,
        planTier: SubscriptionTier,
        billingConfig: BillingConfig
    ): Result<PaymentOrderInfo> = runCatching {
        val user = auth(context)?.currentUser
            ?: throw IllegalStateException("Vui lòng đăng nhập trước khi tạo đơn.")
        if (!user.isEmailVerified) {
            throw IllegalStateException("Vui lòng xác minh email trước khi tạo đơn chuyển khoản.")
        }
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeUid = sanitizeId(user.uid)
        val normalizedTier = if (planTier == SubscriptionTier.VIP_LIFETIME) SubscriptionTier.VIP_LIFETIME else SubscriptionTier.VIP_MONTHLY
        val amountVnd = if (normalizedTier == SubscriptionTier.VIP_LIFETIME) VipConstants.VIP_LIFETIME_PRICE_VND else VipConstants.VIP_MONTHLY_PRICE_VND
        val durationDays = if (normalizedTier == SubscriptionTier.VIP_LIFETIME) 0 else 30
        val cleanPrefix = billingConfig.transferPrefix.uppercase().replace(Regex("[^A-Z0-9]"), "").ifBlank { "TALLY" }.take(10)
        val transferCode = "$cleanPrefix${(100000..999999).random()}".take(24)
        val orderId = "ord-${System.currentTimeMillis()}-${(100..999).random()}"
        val cleanName = userName.trim().ifBlank { user.displayName.orEmpty() }.ifBlank { "Người dùng" }.take(80)
        val cleanEmail = user.email.orEmpty().ifBlank { "user@tally.local" }.take(160)

        db.collection("paymentOrders").document(orderId).set(
            hashMapOf<String, Any>(
                "orderId" to orderId,
                "uid" to safeUid,
                "userName" to cleanName,
                "userEmail" to cleanEmail,
                "planTier" to normalizedTier.storageKey,
                "amountVnd" to amountVnd,
                "durationDays" to durationDays,
                "transferCode" to transferCode,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        PaymentOrderInfo(
            orderId = orderId,
            uid = safeUid,
            userName = cleanName,
            userEmail = cleanEmail,
            planTier = normalizedTier,
            amountVnd = amountVnd,
            durationDays = durationDays,
            transferCode = transferCode,
            status = "PENDING",
            createdAtMs = System.currentTimeMillis()
        )
    }

    suspend fun listMyPaymentOrders(context: Context, uid: String): Result<List<PaymentOrderInfo>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val snap = db.collection("paymentOrders")
            .whereEqualTo("uid", sanitizeId(uid))
            .limit(20)
            .get()
            .await()
        snap.documents.map { parsePaymentOrderDoc(it) }.sortedByDescending { it.createdAtMs }
    }

    suspend fun listAllPaymentOrders(context: Context): Result<List<PaymentOrderInfo>> = runCatching {
        val db = firestore(context) ?: return@runCatching emptyList()
        val snap = db.collection("paymentOrders")
            .limit(100)
            .get()
            .await()
        snap.documents.map { parsePaymentOrderDoc(it) }.sortedWith(
            compareByDescending<PaymentOrderInfo> { it.status == "PENDING" }
                .thenByDescending { it.createdAtMs }
        )
    }

    suspend fun adminApprovePaymentOrder(
        context: Context,
        approvedBy: String,
        order: PaymentOrderInfo,
        bankRefNote: String? = null
    ): Result<SubscriptionInfo> = runCatching {
        val db = firestore(context) ?: throw IllegalStateException("Firestore chưa sẵn sàng.")
        val safeOrderId = sanitizeId(order.orderId)
        val safeTargetUid = sanitizeId(order.uid)
        val orderRef = db.collection("paymentOrders").document(safeOrderId)
        val subRef = db.collection("subscriptions").document(safeTargetUid)
        val nowMs = System.currentTimeMillis()

        val subSnap = subRef.get().await()
        val existingSub = if (subSnap.exists()) parseSubSnapshot(safeTargetUid, subSnap) else null
        val newTier = if (order.planTier == SubscriptionTier.VIP_LIFETIME) SubscriptionTier.VIP_LIFETIME else SubscriptionTier.VIP_MONTHLY
        val newVipMs = if (newTier == SubscriptionTier.VIP_LIFETIME) {
            VipConstants.VIP_LIFETIME_SENTINEL_MS
        } else {
            maxOf(existingSub?.vipUntilMs ?: nowMs, nowMs) + 30L * VipConstants.DAY_MS
        }

        val batch = db.batch()
        val orderPatch = hashMapOf<String, Any>(
            "status" to "PAID",
            "approvedBy" to approvedBy.take(128),
            "approvedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        bankRefNote?.trim()?.take(160)?.takeIf { it.isNotBlank() }?.let { orderPatch["bankRefNote"] = it }
        batch.update(orderRef, orderPatch)

        if (existingSub == null) {
            batch.set(
                subRef,
                hashMapOf<String, Any>(
                    "uid" to safeTargetUid,
                    "tier" to newTier.storageKey,
                    "vipUntil" to Timestamp(Date(newVipMs)),
                    "trialEndsAt" to Timestamp(Date(nowMs)),
                    "source" to SubscriptionSource.BANK_TRANSFER.storageKey,
                    "isLocked" to false,
                    "lockReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                subRef,
                mapOf(
                    "tier" to newTier.storageKey,
                    "vipUntil" to Timestamp(Date(newVipMs)),
                    "source" to SubscriptionSource.BANK_TRANSFER.storageKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()

        (existingSub ?: SubscriptionInfo(uid = safeTargetUid, trialEndsAtMs = nowMs)).copy(
            tier = newTier,
            vipUntilMs = newVipMs,
            source = SubscriptionSource.BANK_TRANSFER
        )
    }

    suspend fun adminRejectPaymentOrder(
        context: Context,
        adminUid: String,
        orderId: String,
        reason: String? = null
    ): Result<Unit> = runCatching {
        val db = firestore(context) ?: return@runCatching
        val patch = hashMapOf<String, Any>(
            "status" to "REJECTED",
            "approvedBy" to sanitizeId(adminUid),
            "approvedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        reason?.trim()?.take(160)?.takeIf { it.isNotBlank() }?.let { patch["bankRefNote"] = it }
        db.collection("paymentOrders").document(sanitizeId(orderId)).update(patch).await()
    }

    /**
     * Called by BankNotificationListenerService on the MANAGER'S Android device whenever
     * an incoming credit (INCOME) notification arrives. Automatically approves any PENDING
     * payment order whose transferCode appears in the notification text and whose received
     * amount >= order.amountVnd.
     */
    suspend fun tryAutoApproveOrderFromBankNotif(
        context: Context,
        amountVnd: Long,
        rawNotificationText: String
    ): PaymentOrderInfo? = runCatching {
        val config = fetchBillingConfig(context).getOrNull() ?: return@runCatching null
        if (!config.autoApproveEnabled) return@runCatching null
        val compactText = rawNotificationText.uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (compactText.length < 6) return@runCatching null

        val orders = listAllPaymentOrders(context).getOrNull().orEmpty()
        val match = orders.firstOrNull { ord ->
            ord.status == "PENDING" &&
                ord.transferCode.length >= 6 &&
                amountVnd >= ord.amountVnd &&
                compactText.contains(ord.transferCode.uppercase())
        } ?: return@runCatching null

        adminApprovePaymentOrder(
            context = context,
            approvedBy = "AUTO_BANK_NOTIF",
            order = match,
            bankRefNote = "Tự duyệt qua biến động số dư +${amountVnd}đ"
        ).getOrThrow()
        match
    }.getOrNull()
}
