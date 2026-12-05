package com.example.ui.login

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.BiometricHardwareStatus
import com.example.ui.components.HighwayCurveBackdrop
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.components.RodaNorteWordmark
import com.example.ui.components.StatusPill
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
    biometricAuthHelper: BiometricAuthHelper,
    onIdentifierChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLicenseKeyChanged: (String) -> Unit = {},
    onTogglePasswordVisibility: () -> Unit,
    onSubmitLogin: () -> Unit,
    onRevalidateLicense: () -> Unit = {},
    onRegistrationFullNameChanged: (String) -> Unit = {},
    onRegistrationEmailChanged: (String) -> Unit = {},
    onRegistrationPhoneChanged: (String) -> Unit = {},
    onRegistrationUsernameChanged: (String) -> Unit = {},
    onRegistrationPasswordChanged: (String) -> Unit = {},
    onRegistrationPasswordConfirmChanged: (String) -> Unit = {},
    onBiometricSuccess: () -> Unit,
    onBiometricError: (String) -> Unit,
    onBiometricNotReady: () -> Unit,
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
        // Telas baixas (ex.: 360x640dp) usam layout compacto e fixo, sem depender
        // de rolagem para o formulário de ativação.
        val compact = maxHeight < 1000.dp
        val hideHero = compact && (uiState.isLicenseVerified || uiState.deviceConflict)
        val heroHeight = when {
            hideHero -> 0.dp
            compact -> 130.dp
            else -> 270.dp
        }

        // Top photography of Ji-Paraná towers with dark twilight atmospheric treatment
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .align(Alignment.TopCenter)
        ) {
            Image(
                painter = painterResource(id = R.drawable.bg_torres_jiparana),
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
                                0.0f to Color(0x880B0D2B),
                                0.45f to Color(0x7516143D),
                                0.80f to Color(0xDD07081A),
                                1.0f to MidnightBg
                            )
                        )
                    )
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
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (hideHero) 6.dp else if (compact) 10.dp else 16.dp))

            AnimatedVisibility(visible = !uiState.isOnline) {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    StatusPill(
                        text = "Sem conexão",
                        dotColor = AlertRed,
                        containerColor = AlertRedContainer,
                        textColor = AlertRed
                    )
                }
            }

            // Hero Logo & Brand Identity (compacto e oculto quando o formulário abre)
            if (!hideHero) {
                RodaNorteTowersEmblem(size = if (compact) 48.dp else 82.dp)
                Spacer(modifier = Modifier.height(if (compact) 4.dp else 10.dp))
                RodaNorteWordmark(fontSize = if (compact) 24.sp else 32.sp)
                if (!compact) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 300.dp)
                    )
                }
                Spacer(modifier = Modifier.height(if (compact) 10.dp else 20.dp))
            } else {
                Spacer(modifier = Modifier.height(2.dp))
            }

            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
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

                AnimatedVisibility(visible = !hideHero && !uiState.infoMessage.isNullOrBlank()) {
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

                // Card principal do Login com visual moderno
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = CardNavy.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.48f)),
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (compact) 12.dp else 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!hideHero) {
                            Text(
                                text = "Ative seu aparelho com a chave gerada no painel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }

                        // 1) Chave de licença (RA-...): primeiro passo do login
                        OutlinedTextField(
                            value = uiState.licenseKey,
                            onValueChange = onLicenseKeyChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_license_key_input"),
                            singleLine = true,
                            enabled = !uiState.isLoading && !isLockedOut,
                            placeholder = {
                                Text("Chave de licença (RA-XXXXX-XXXXX-...)", color = TextSecondary)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.VpnKey,
                                    contentDescription = "Chave de licença",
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

                        if (uiState.isLicenseVerified && uiState.licenseNeedsRegistration && !uiState.deviceConflict) {
                            if (!compact) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Chave ${uiState.verifiedKeyPrefix} validada. Crie seu usuário e senha.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ProfitGreen,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))
                            }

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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

                            OutlinedTextField(
                                value = uiState.registrationPhone,
                                onValueChange = onRegistrationPhoneChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_phone"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Telefone com DDD", color = TextSecondary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = "Telefone",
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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

                            OutlinedTextField(
                                value = uiState.registrationPassword,
                                onValueChange = onRegistrationPasswordChanged,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_register_password"),
                                singleLine = true,
                                enabled = !uiState.isRegistering && !isLockedOut,
                                placeholder = { Text("Senha (mín. 6 caracteres)", color = TextSecondary) },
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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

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
                        } else if (uiState.isLicenseVerified && !uiState.deviceConflict) {
                            // 2) Conta já criada: entra com usuário + senha
                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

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

                            Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))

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
                        }

                        Spacer(modifier = Modifier.height(if (compact) 10.dp else 18.dp))

                        // Botão principal: muda conforme a etapa do resgate da chave
                        val primaryLabel = when {
                            uiState.deviceConflict -> "JÁ DESVINCULOU? VALIDAR NOVAMENTE"
                            !uiState.isLicenseVerified -> "VERIFICAR CHAVE"
                            uiState.licenseNeedsRegistration -> "CRIAR CONTA E ENTRAR"
                            else -> "ENTRAR"
                        }
                        val primaryLoadingLabel = when {
                            uiState.deviceConflict -> "VALIDANDO..."
                            !uiState.isLicenseVerified -> "VERIFICANDO CHAVE..."
                            uiState.licenseNeedsRegistration -> "CRIANDO CONTA..."
                            else -> "AUTENTICANDO..."
                        }
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                if (uiState.deviceConflict) {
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

                        if (!compact) {
                            Spacer(modifier = Modifier.height(10.dp))

                        // Biometric prompt button
                        OutlinedButton(
                            onClick = {
                                val canUseBiometrics = uiState.isBiometricEnabled &&
                                    uiState.biometricHardwareStatus == BiometricHardwareStatus.AVAILABLE
                                val activity = context.findFragmentActivity()
                                if (!canUseBiometrics || activity == null) {
                                    onBiometricNotReady()
                                } else {
                                    biometricAuthHelper.authenticate(
                                        activity = activity,
                                        onSuccess = onBiometricSuccess,
                                        onError = onBiometricError
                                    )
                                }
                            },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("login_biometric_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.isBiometricEnabled) RodaPurple else BorderNavy
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MidnightBg.copy(alpha = 0.65f),
                                contentColor = TextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "Autenticação biométrica",
                                tint = if (uiState.isBiometricEnabled) RodaYellow else TextMuted
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (uiState.isBiometricEnabled && !uiState.biometricIdentifier.isNullOrBlank()) {
                                    "Entrar com biometria (${uiState.biometricIdentifier})"
                                } else {
                                    "Entrar com biometria"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (uiState.isBiometricEnabled) TextPrimary else TextSecondary
                            )
                        }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Endereço do backend: precisa estar acessível antes do
                        // primeiro acesso, então fica na própria tela de login.
                        TextButton(
                            onClick = onOpenServerConfig,
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("login_server_config")
                        ) {
                            Text(
                                text = if (uiState.configuredBaseUrl.isBlank()) {
                                    "Configurar servidor HTTPS"
                                } else {
                                    "Servidor: " +
                                        uiState.configuredBaseUrl.removePrefix("https://").trimEnd('/')
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (!hideHero) {
                        // Botão WhatsApp do administrador para suporte direto
                        Button(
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
                                .heightIn(min = 48.dp)
                                .testTag("login_whatsapp_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF25D366),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF25D366).copy(alpha = 0.5f),
                                disabledContentColor = Color.White.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = "WhatsApp",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Fale com o ADM pelo WhatsApp",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "(69) 99317-7676",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Desenvolvido por Eliezer Nardi",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = TextMuted
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        Spacer(modifier = Modifier.height(if (compact) 8.dp else 84.dp))
                        }
                    }
                }

                if (!hideHero) {
                Spacer(modifier = Modifier.height(14.dp))

                // Política de acesso: a chave é criada pelo administrador RodaNorte
                Text(
                    text = "A chave de licença é gerada pelo administrador RodaNorte. Ao validá-la você define seu usuário e senha e vincula este aparelho à sua conta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(if (compact) 8.dp else 84.dp))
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
