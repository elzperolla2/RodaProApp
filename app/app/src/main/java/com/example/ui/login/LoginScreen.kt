package com.example.ui.login

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.components.HighwayCurveBackdrop
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.components.RodaNorteWordmark
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.InputSurfaceNavy
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaPurpleSubtle
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onIdentifierChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLicenseKeyChanged: (String) -> Unit = {},
    onTogglePasswordVisibility: () -> Unit,
    onRememberPasswordChanged: (Boolean) -> Unit = {},
    onSubmitLogin: () -> Unit,
    onRevalidateLicense: () -> Unit = {},
    onRegistrationFullNameChanged: (String) -> Unit = {},
    onRegistrationEmailChanged: (String) -> Unit = {},
    onRegistrationPhoneChanged: (String) -> Unit = {},
    onRegistrationUsernameChanged: (String) -> Unit = {},
    onRegistrationPasswordChanged: (String) -> Unit = {},
    onRegistrationPasswordConfirmChanged: (String) -> Unit = {},
    onSwitchToExistingAccountLogin: () -> Unit = {},
    onSwitchToRegistration: () -> Unit = {},
    onSwitchToKeylessLogin: () -> Unit = {},
    onSwitchToLicenseActivation: () -> Unit = {},
    onOpenResetDialog: () -> Unit,
    onCloseResetDialog: () -> Unit,
    onResetLicenseKeyChanged: (String) -> Unit,
    onSubmitResetAccess: () -> Unit,
    onOpenServerConfig: () -> Unit = {},
    onCloseServerConfig: () -> Unit = {},
    onServerUrlDraftChanged: (String) -> Unit = {},
    onSaveServerUrl: () -> Unit = {},
    onTestServerUrl: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isLockedOut = uiState.lockoutRemainingSeconds > 0L

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Telas de celular usam layout compacto. Com o formulário aberto, o
        // letreiro vira uma faixa mínima para o conteúdo caber sem rolagem.
        val compact = maxHeight < 1000.dp
        val tight = maxHeight < 700.dp
        // Formulários altos (cadastro/conflito) usam a faixa mínima. No login
        // normal a foto continua grande; em telas muito baixas ela encolhe.
        val registrationForm = uiState.showsRegistrationForm
        val credentialForm = uiState.showsCredentialForm
        val tallForm = registrationForm || uiState.deviceConflict
        val mini = compact && (tallForm || tight)
        // Com o formulário fechado, a foto das torres aparece quase inteira,
        // mantendo a proporção original (3:2) com um corte mínimo.
        val heroHeight = when {
            mini -> if (tight) 72.dp else 92.dp
            else -> (maxWidth / 1.5f * 0.90f).coerceIn(200.dp, 340.dp)
        }
        val horizontalPadding = if (compact) 16.dp else 24.dp
        val fieldGap = when {
            tight -> 4.dp
            compact -> 6.dp
            else -> 12.dp
        }
        // Em telas muito baixas, o cadastro completo ocupa quase tudo; o
        // rodapé sai de cena para o botão de criar conta não ficar escondido.
        val showFooter = !(tight && registrationForm)

        // Foto das torres no topo, com o letreiro da marca por cima.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .align(Alignment.TopCenter)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_login_hero),
                contentDescription = stringResource(R.string.cd_login_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x40070B12),
                                0.40f to Color(0x280B121D),
                                0.72f to Color(0xB8090E15),
                                1.0f to MidnightBg
                            )
                        )
                    )
            )
            LoginBrandHeader(
                mini = mini,
                compact = compact,
                serverReachable = uiState.serverReachable,
                onServerStatusClick = onOpenServerConfig,
                modifier = Modifier.matchParentSize()
            )
        }

        // Bottom curved highway graphic anchored behind scrollable content
        HighwayCurveBackdrop(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Reserva o espaço do letreiro. O formulário é centralizado no
            // restante da tela, então sobra o mesmo respiro em cima e embaixo.
            Spacer(modifier = Modifier.height(heroHeight))

            BoxWithConstraints(
                modifier = if (showFooter) {
                    Modifier.weight(1f).fillMaxWidth()
                } else {
                    Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()
                }
            ) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = viewportHeight)
                            .padding(horizontal = horizontalPadding, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                // Offline / Lockout / Error / Info alerts
                AnimatedVisibility(visible = !uiState.isOnline) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = AlertRedContainer,
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = AlertRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sem conexão com a internet. Verifique sua rede antes de autenticar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isLockedOut) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = AlertAmberContainer,
                        border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = AlertAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Bloqueio temporário por tentativas inválidas. Aguarde ${uiState.lockoutRemainingSeconds}s.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertAmber
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("login_error_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = AlertRedContainer,
                        border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = !uiState.isLicenseVerified && !uiState.infoMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = RodaPurpleSubtle,
                        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = RodaPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Card principal do Login com vidro escuro e transições suaves
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                    shape = RoundedCornerShape(24.dp),
                    color = if (tight) CardNavy else Color(0xE8101822),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                RodaYellow.copy(alpha = 0.36f),
                                BorderNavy.copy(alpha = 0.9f),
                                BorderNavy.copy(alpha = 0.6f)
                            )
                        )
                    ),
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (compact) 16.dp else 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!uiState.isLicenseVerified) {
                            val haptics = LocalHapticFeedback.current
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .padding(bottom = 2.dp),
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF0A111A),
                                border = BorderStroke(1.dp, BorderNavy)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val loginSelected = uiState.isKeylessLogin
                                    val loginInt = remember { MutableInteractionSource() }
                                    val keyInt = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .tactilePress(loginInt, 0.96f)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (loginSelected) {
                                                    Brush.horizontalGradient(listOf(Color(0xFFF3CE5E), Color(0xFFDDA92C)))
                                                } else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                            )
                                            .clickable(
                                                interactionSource = loginInt,
                                                indication = null,
                                                enabled = !uiState.isLoading && !isLockedOut
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                focusManager.clearFocus()
                                                onSwitchToKeylessLogin()
                                            }
                                            .testTag("login_segment_entrar"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Entrar",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (loginSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = if (loginSelected) MidnightBg else TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .tactilePress(keyInt, 0.96f)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (!loginSelected) {
                                                    Brush.horizontalGradient(listOf(Color(0xFFF3CE5E), Color(0xFFDDA92C)))
                                                } else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                            )
                                            .clickable(
                                                interactionSource = keyInt,
                                                indication = null,
                                                enabled = !uiState.isLoading && !isLockedOut
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                focusManager.clearFocus()
                                                onSwitchToLicenseActivation()
                                            }
                                            .testTag("login_segment_chave"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Ativar chave",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (!loginSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = if (!loginSelected) MidnightBg else TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(if (compact) 12.dp else 14.dp))
                        }

                        AnimatedContent(
                            targetState = Triple(uiState.isLicenseVerified, uiState.isKeylessLogin, registrationForm),
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 10 }) togetherWith
                                    (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 10 })
                            },
                            label = "login_mode_content"
                        ) { (licenseVerified, keyless, isReg) ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                        if (!licenseVerified && !keyless) {
                            Text(
                                text = "Ative seu aparelho",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Digite a chave de licença gerada pelo administrador no painel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(if (compact) 10.dp else 14.dp))

                            // 1) Chave de licença (RA-...): primeiro passo do login.
                            // Etiqueta flutuante + fonte menor para a chave inteira
                            // caber sem encostar nas bordas em telas estreitas.
                            OutlinedTextField(
                                value = uiState.licenseKey,
                                onValueChange = onLicenseKeyChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_license_key_input"),
                                singleLine = true,
                                enabled = !uiState.isLoading && !isLockedOut,
                                label = { Text("Chave de licença") },
                                placeholder = {
                                    Text("RA-XXXXX-XXXXX-XXXXX-XXXXX", color = TextSecondary)
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (tight) 12.sp else 14.sp,
                                    letterSpacing = 0.sp
                                ),
                                leadingIcon = if (tight) {
                                    null
                                } else {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.VpnKey,
                                            contentDescription = "Chave de licença",
                                            tint = RodaYellow.copy(alpha = 0.9f)
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    capitalization = KeyboardCapitalization.Characters,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )
                        } else if (keyless && !licenseVerified) {
                            Text(
                                text = "Entrar na sua conta",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Use o usuário e a senha que você já cadastrou neste celular.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(if (compact) 10.dp else 14.dp))
                        } else {
                            VerifiedKeyBanner(
                                keyPrefix = uiState.verifiedKeyPrefix,
                                subtitle = when {
                                    uiState.deviceConflict -> "Aparelho vinculado a outra conta"
                                    uiState.licenseNeedsRegistration && uiState.isExistingAccountLogin ->
                                        "Entre com a conta que você já usa"
                                    uiState.licenseNeedsRegistration -> "Agora crie seu usuário e senha"
                                    else -> "Aparelho ativado neste celular"
                                },
                                enabled = !uiState.isLoading && !uiState.isRegistering,
                                onChange = { onLicenseKeyChanged("") }
                            )
                        }

                        if (uiState.deviceConflict) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = AlertRedContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, AlertRed.copy(alpha = 0.7f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Aparelho já vinculado",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = AlertRed
                                    )
                                    Text(
                                        text = "Este aparelho está vinculado à conta ${uiState.deviceConflictOwner}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Para ativar outra conta, peça ao ADM para desvincular este aparelho em Dispositivos > Desvincular no painel. Depois valide a chave novamente.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        if (isReg) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = uiState.registrationFullName,
                                onValueChange = onRegistrationFullNameChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_full_name"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Nome completo", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Nome completo",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.registrationEmail,
                                onValueChange = onRegistrationEmailChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_email"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("E-mail", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "E-mail",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.registrationPhone,
                                onValueChange = onRegistrationPhoneChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_phone"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("WhatsApp com DDD", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = "WhatsApp",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.registrationUsername,
                                onValueChange = onRegistrationUsernameChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_username"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Nome de usuário", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Usuário",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.registrationPassword,
                                onValueChange = onRegistrationPasswordChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_password"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Senha (mín. 8, letras e números)", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Senha",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.registrationPasswordConfirm,
                                onValueChange = onRegistrationPasswordConfirmChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_password_confirm"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Confirme a senha", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Confirmar senha",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        onSubmitLogin()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            if (!uiState.registrationError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = uiState.registrationError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AlertRed
                                )
                            }
                        } else if (!isReg && (keyless || licenseVerified)) {
                            // 2) Conta já criada: entra com usuário + senha
                            Spacer(modifier = Modifier.height(12.dp))
                            if (licenseVerified) {
                                Text(
                                    text = "Acesse sua conta",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (uiState.licenseNeedsRegistration) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Use o usuário e a senha que você já cadastrou. A chave validada será vinculada a este aparelho.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            OutlinedTextField(
                                value = uiState.identifier,
                                onValueChange = onIdentifierChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_identifier_input"),
                                singleLine = true,
                                enabled = !uiState.isLoading && !isLockedOut,
                                placeholder = { Text("Usuário do motorista", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Usuário",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Spacer(modifier = Modifier.height(fieldGap))

                            OutlinedTextField(
                                value = uiState.password,
                                onValueChange = onPasswordChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input"),
                                singleLine = true,
                                enabled = !uiState.isLoading && !isLockedOut,
                                placeholder = { Text("Senha", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Senha",
                                        tint = RodaYellow.copy(alpha = 0.9f)
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = onTogglePasswordVisibility,
                                        modifier = Modifier.testTag("login_toggle_password")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isPasswordVisible) {
                                                Icons.Filled.Visibility
                                            } else {
                                                Icons.Filled.VisibilityOff
                                            },
                                            contentDescription = if (uiState.isPasswordVisible) {
                                                "Ocultar senha"
                                            } else {
                                                "Mostrar senha"
                                            },
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (uiState.isPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        onSubmitLogin()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputSurfaceNavy,
                                    unfocusedContainerColor = InputSurfaceNavy,
                                    disabledContainerColor = InputSurfaceNavy.copy(alpha = 0.6f),
                                    focusedBorderColor = RodaYellow,
                                    unfocusedBorderColor = BorderNavy,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = RodaYellow
                                )
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_remember_password")
                                    .toggleable(
                                        value = uiState.rememberPassword,
                                        enabled = !uiState.isLoading,
                                        role = Role.Checkbox,
                                        onValueChange = onRememberPasswordChanged
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = uiState.rememberPassword,
                                    onCheckedChange = null,
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.testTag("login_remember_password_checkbox"),
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = RodaYellow,
                                        uncheckedColor = TextSecondary,
                                        checkmarkColor = MidnightBg
                                    )
                                )
                                Text(
                                    text = "Lembrar senha",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                            }
                        }

                        Spacer(modifier = Modifier.height(if (compact) 10.dp else 18.dp))

                        // Botão principal: muda conforme a etapa do resgate da chave
                        val primaryLabel = when (uiState.primaryAction) {
                            LoginPrimaryAction.REVALIDATE -> "VALIDAR NOVAMENTE"
                            LoginPrimaryAction.VERIFY_LICENSE -> "VERIFICAR CHAVE"
                            LoginPrimaryAction.CREATE_ACCOUNT -> "CRIAR CONTA E ENTRAR"
                            LoginPrimaryAction.LOGIN -> "ENTRAR"
                        }
                        val primaryLoadingLabel = when (uiState.primaryAction) {
                            LoginPrimaryAction.REVALIDATE -> "VALIDANDO..."
                            LoginPrimaryAction.VERIFY_LICENSE -> "VERIFICANDO CHAVE..."
                            LoginPrimaryAction.CREATE_ACCOUNT -> "CRIANDO CONTA..."
                            LoginPrimaryAction.LOGIN -> "AUTENTICANDO..."
                        }
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                if (uiState.primaryAction == LoginPrimaryAction.REVALIDATE) {
                                    onRevalidateLicense()
                                } else {
                                    onSubmitLogin()
                                }
                            },
                            enabled = !uiState.isLoading && !isLockedOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (compact) 48.dp else 52.dp)
                                .testTag("login_submit_button"),
                            shape = RoundedCornerShape(14.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RodaYellow,
                                contentColor = MidnightBg,
                                disabledContainerColor = RodaYellow.copy(alpha = 0.4f),
                                disabledContentColor = MidnightBg.copy(alpha = 0.7f)
                            )
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MidnightBg,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = primaryLoadingLabel,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Text(
                                    text = primaryLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                )
                            }
                        }

                        // Quem já tem conta não precisa criar outra: entra com
                        // usuário e senha e a chave validada vincula o aparelho.
                        // (Quando !isLicenseVerified, o seletor segmentado no topo já alterna Entrar / Ativar chave.)
                        if (registrationForm) {
                            Spacer(modifier = Modifier.height(if (compact) 8.dp else 10.dp))
                            LoginModeSwitchButton(
                                text = "JÁ TENHO CONTA — ENTRAR COM USUÁRIO E SENHA",
                                enabled = !uiState.isLoading && !uiState.isRegistering && !isLockedOut,
                                testTag = "login_switch_to_login",
                                onClick = {
                                    focusManager.clearFocus()
                                    onSwitchToExistingAccountLogin()
                                }
                            )
                        } else if (credentialForm && uiState.licenseNeedsRegistration) {
                            Spacer(modifier = Modifier.height(if (compact) 8.dp else 10.dp))
                            LoginModeSwitchButton(
                                text = "NÃO TENHO CONTA — CRIAR COM A CHAVE",
                                enabled = !uiState.isLoading && !isLockedOut,
                                testTag = "login_switch_to_register",
                                onClick = {
                                    focusManager.clearFocus()
                                    onSwitchToRegistration()
                                }
                            )
                        }

                    }
                }

                if (!tight && !registrationForm) {
                    Spacer(modifier = Modifier.height(12.dp))
                    WhatsAppSupportLink(
                        onClick = {
                            val phone = "69993177676"
                            val url = "https://wa.me/55$phone?text=Ol%C3%A1%20RodaNorte%2C%20preciso%20de%20suporte%20com%20minha%20conta."
                            try {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url)
                                    )
                                )
                            } catch (e: Exception) {
                                // Ignora se não houver app capaz de abrir a URL
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_whatsapp_button")
                    )
                }
            }
        }
    }
    }

    // Rodapé fixo: sempre logo acima da curva da rodovia.
    if (showFooter) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 92.dp)
        ) {
            Text(
                text = "Desenvolvido por Eliezer Nardi",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                color = TextMuted.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
}

    if (uiState.isResetDialogOpen) {
        ResetAccessDialog(
            licenseKey = uiState.resetLicenseKey,
            isLoading = uiState.isResettingAccess,
            feedback = uiState.resetFeedback,
            isError = uiState.resetIsError,
            onLicenseKeyChanged = onResetLicenseKeyChanged,
            onSubmit = onSubmitResetAccess,
            onDismiss = onCloseResetDialog
        )
    }

    if (uiState.isServerConfigOpen) {
        HttpsServerConfigDialog(
            urlDraft = uiState.serverUrlDraft,
            errorText = uiState.serverUrlError,
            isTesting = uiState.isTestingServer,
            testFeedback = uiState.serverTestFeedback,
            testSuccess = uiState.serverTestSuccess,
            onUrlChanged = onServerUrlDraftChanged,
            onTestConnection = onTestServerUrl,
            onSave = onSaveServerUrl,
            onDismiss = onCloseServerConfig
        )
    }
}

@Composable
private fun LoginBrandHeader(
    mini: Boolean,
    compact: Boolean,
    serverReachable: Boolean?,
    onServerStatusClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (mini) {
        Box(
            modifier = modifier
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RodaNorteTowersEmblem(size = if (compact) 34.dp else 40.dp)
                Spacer(modifier = Modifier.width(10.dp))
                RodaNorteWordmark(fontSize = if (compact) 20.sp else 24.sp)
                Spacer(modifier = Modifier.width(6.dp))
                ServerStatusDot(
                    reachable = serverReachable,
                    onClick = onServerStatusClick,
                    dotSize = 7.dp,
                    touchSize = 24.dp
                )
            }
        }
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RodaNorteTowersEmblem(size = if (compact) 44.dp else 52.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    RodaNorteWordmark(fontSize = if (compact) 28.sp else 32.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    ServerStatusDot(
                        reachable = serverReachable,
                        onClick = onServerStatusClick,
                        dotSize = 10.dp,
                        touchSize = 28.dp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "TELEMETRIA & SEMÁFORO • RONDÔNIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    ),
                    color = TextSecondary.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ServerStatusDot(
    reachable: Boolean?,
    onClick: () -> Unit,
    dotSize: Dp,
    touchSize: Dp
) {
    val color = when (reachable) {
        true -> ProfitGreen
        false -> AlertRed
        null -> TextMuted
    }
    val label = when (reachable) {
        true -> "Servidor conectado. Toque para configurar."
        false -> "Servidor sem conexão. Toque para configurar."
        null -> "Verificando conexão com o servidor."
    }
    Box(
        modifier = Modifier
            .size(touchSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("login_server_config"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotSize * 1.7f)
                .background(color.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .background(color, CircleShape)
            )
        }
    }
}

@Composable
private fun VerifiedKeyBanner(
    keyPrefix: String,
    subtitle: String,
    enabled: Boolean,
    onChange: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ProfitGreenContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = ProfitGreen,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (keyPrefix.isBlank()) "Chave validada" else "Chave $keyPrefix validada",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ProfitGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onChange, enabled = enabled) {
                Text(
                    text = "Alterar",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun LoginModeSwitchButton(
    text: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.9f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = TextPrimary,
            disabledContentColor = TextMuted
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun WhatsAppSupportLink(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF25D366).copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Phone,
                contentDescription = "WhatsApp",
                tint = Color(0xFF25D366),
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Fale com o ADM pelo WhatsApp",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF25D366),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ResetAccessDialog(
    licenseKey: String,
    isLoading: Boolean,
    feedback: String?,
    isError: Boolean,
    onLicenseKeyChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Resetar acesso deste aparelho", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Use esta opção se esqueceu a senha ou trocou de celular. O aparelho será desvinculado da sua chave e você poderá criar um novo usuário e senha com a mesma chave. Suas corridas e seu histórico no painel são mantidos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = licenseKey,
                    onValueChange = onLicenseKeyChanged,
                    singleLine = true,
                    label = { Text("Chave de licença (RA-...)") },
                    modifier = Modifier.fillMaxWidth().testTag("reset_license_key_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (!feedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isError) AlertRedContainer else ProfitGreenContainer
                    ) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) TextPrimary else ProfitGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertRed,
                    contentColor = TextPrimary
                ),
                modifier = Modifier.testTag("reset_access_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TextPrimary)
                } else {
                    Text("Desconectar aparelho")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun HttpsServerConfigDialog(
    urlDraft: String,
    errorText: String?,
    isTesting: Boolean,
    testFeedback: String?,
    testSuccess: Boolean,
    onUrlChanged: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text("Servidor / Túnel HTTPS", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cole a URL HTTPS do seu servidor local via túnel (Cloudflare Tunnel, ngrok, DevTunnels ou LocalTunnel).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = onUrlChanged,
                    singleLine = true,
                    placeholder = { Text("https://seu-tunel.trycloudflare.com/", color = TextMuted) },
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth().testTag("server_url_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RodaYellow,
                        unfocusedBorderColor = RodaPurpleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !isTesting && urlDraft.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("server_url_test_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = RodaYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testando túnel...", color = TextPrimary)
                    } else {
                        Text("Testar Conexão (/api/v1/health)", color = RodaYellow)
                    }
                }
                if (!testFeedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (testSuccess) ProfitGreenContainer else AlertRedContainer
                    ) {
                        Text(
                            text = testFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testSuccess) ProfitGreen else TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                modifier = Modifier.testTag("server_url_save_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
