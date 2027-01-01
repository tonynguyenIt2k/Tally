package com.monii.moneycalendar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.data.service.BankQuickConfirmNotifier
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.navigation.MoniiNavGraph
import com.monii.moneycalendar.presentation.session.SessionViewModel
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import com.monii.moneycalendar.presentation.theme.MoniiTheme
import com.monii.moneycalendar.util.CrashGuard
import com.monii.moneycalendar.widget.TallyWidgetConstants
import com.monii.moneycalendar.widget.TallyWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingOpenDate by mutableStateOf<LocalDate?>(null)
    private var pendingWidgetAction by mutableStateOf<String?>(null)
    private var pendingRedeemCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }

        pendingOpenDate = extractOpenDate(intent)
        pendingWidgetAction = extractWidgetAction(intent)
        pendingRedeemCode = extractRedeemCode(intent)
        val initialCrash = CrashGuard.getLastCrash(this)

        setContent {
            var crashReport by remember { mutableStateOf(initialCrash) }

            if (crashReport != null) {
                MoniiTheme(darkTheme = false) {
                    CrashRecoveryScreen(
                        report = crashReport ?: "",
                        onDismissAndContinue = {
                            CrashGuard.clearLastCrash(this)
                            crashReport = null
                        },
                        onResetAndRestart = {
                            CrashGuard.resetAppStorage(this)
                            crashReport = null
                            recreate()
                        }
                    )
                }
            } else {
                val sessionViewModel: SessionViewModel = hiltViewModel()
                val session by sessionViewModel.uiState.collectAsStateWithLifecycle()
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        runCatching {
                            val controller = WindowCompat.getInsetsController(window, view)
                            controller.isAppearanceLightStatusBars = !session.isDarkTheme
                            controller.isAppearanceLightNavigationBars = !session.isDarkTheme
                        }
                    }
                }
                MoniiTheme(darkTheme = session.isDarkTheme, themeMode = session.themeMode) {
                    MoniiNavGraph(
                        session = session,
                        sessionViewModel = sessionViewModel,
                        initialOpenDate = pendingOpenDate,
                        onConsumedOpenDate = { pendingOpenDate = null },
                        initialWidgetAction = pendingWidgetAction,
                        onConsumedWidgetAction = { pendingWidgetAction = null },
                        initialRedeemCode = pendingRedeemCode,
                        onConsumedRedeemCode = { pendingRedeemCode = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TallyWidgetUpdater.refreshAll(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractOpenDate(intent)?.let { pendingOpenDate = it }
        extractWidgetAction(intent)?.let { pendingWidgetAction = it }
        extractRedeemCode(intent)?.let { pendingRedeemCode = it }
    }

    private fun extractOpenDate(intent: Intent?): LocalDate? {
        val raw = intent?.getStringExtra(BankQuickConfirmNotifier.EXTRA_OPEN_DATE)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    private fun extractWidgetAction(intent: Intent?): String? {
        return intent?.getStringExtra(TallyWidgetConstants.EXTRA_WIDGET_ACTION)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun extractRedeemCode(intent: Intent?): String? {
        val data = intent?.data?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return VipConstants.extractPromoCodeFromQr(data)
    }
}

@Composable
private fun CrashRecoveryScreen(
    report: String,
    onDismissAndContinue: () -> Unit,
    onResetAndRestart: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7FAF7))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tally phát hiện lỗi lần mở trước",
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF1D3127)
        )
        Text(
            text = "Bạn có thể thử mở lại app, đặt lại dữ liệu cục bộ, hoặc sao chép thông tin lỗi bên dưới để sửa nhanh.",
            fontSize = 13.sp,
            color = Color(0xFF566B60)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Text(
                text = report,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFB91C1C),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("Tally Crash Log", report))
                    copied = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (copied) "Đã sao chép" else "Sao chép lỗi", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onDismissAndContinue,
                colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Mở lại app", fontWeight = FontWeight.Bold)
            }
        }
        TextButton(
            onClick = onResetAndRestart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Xóa dữ liệu tạm cục bộ & mở lại", color = Color(0xFFB91C1C), fontWeight = FontWeight.SemiBold)
        }
    }
}
