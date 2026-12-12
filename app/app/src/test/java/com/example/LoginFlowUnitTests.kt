package com.example

import com.example.core.security.RememberedLogin
import com.example.ui.login.LoginPrimaryAction
import com.example.ui.login.LoginUiState
import com.example.ui.login.primaryAction
import com.example.ui.login.showsCredentialForm
import com.example.ui.login.showsRegistrationForm
import com.example.ui.login.withRememberedLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regras do fluxo chave -> cadastro/login:
 * - sem chave validada, só existe a verificação;
 * - aparelho novo pede cadastro;
 * - aparelho já vinculado abre direto o login;
 * - "Já tenho conta" troca o cadastro pelo login, sem perder a chave validada;
 * - o login sem chave fica disponível para aparelho já vinculado.
 */
class LoginFlowUnitTests {

    @Test
    fun `chave ainda nao validada pede verificacao`() {
        val state = LoginUiState(licenseKey = "RA-AAAAA-BBBBB-CCCCC-DDDDD-EEEEE")

        assertFalse(state.showsRegistrationForm)
        assertFalse(state.showsCredentialForm)
        assertEquals(LoginPrimaryAction.VERIFY_LICENSE, state.primaryAction)
    }

    @Test
    fun `login sem chave mostra credenciais sem pedir licenca`() {
        val state = LoginUiState(isKeylessLogin = true)

        assertFalse(state.showsRegistrationForm)
        assertTrue(state.showsCredentialForm)
        assertEquals(LoginPrimaryAction.LOGIN, state.primaryAction)
    }

    @Test
    fun `aparelho novo com chave validada pede cadastro`() {
        val state = LoginUiState(
            isLicenseVerified = true,
            licenseNeedsRegistration = true,
            verifiedKeyPrefix = "RA-AAAAA"
        )

        assertTrue(state.showsRegistrationForm)
        assertFalse(state.showsCredentialForm)
        assertEquals(LoginPrimaryAction.CREATE_ACCOUNT, state.primaryAction)
    }

    @Test
    fun `ja tenho conta troca cadastro por login mantendo a chave`() {
        val cadastro = LoginUiState(
            licenseKey = "RA-AAAAA-BBBBB-CCCCC-DDDDD-EEEEE",
            isLicenseVerified = true,
            licenseNeedsRegistration = true,
            verifiedKeyPrefix = "RA-AAAAA"
        )

        val login = cadastro.copy(isExistingAccountLogin = true)

        assertFalse(login.showsRegistrationForm)
        assertTrue(login.showsCredentialForm)
        assertEquals(LoginPrimaryAction.LOGIN, login.primaryAction)
        assertEquals(cadastro.licenseKey, login.licenseKey)
        assertTrue(login.isLicenseVerified)
    }

    @Test
    fun `aparelho ja vinculado abre o login direto`() {
        val state = LoginUiState(
            isLicenseVerified = true,
            licenseNeedsRegistration = false,
            verifiedKeyPrefix = "RA-AAAAA"
        )

        assertFalse(state.showsRegistrationForm)
        assertTrue(state.showsCredentialForm)
        assertEquals(LoginPrimaryAction.LOGIN, state.primaryAction)
    }

    @Test
    fun `login salvo preenche usuario e senha`() {
        val state = LoginUiState()
            .withRememberedLogin(RememberedLogin(identifier = "joao", password = "senha123"))

        assertTrue(state.rememberPassword)
        assertEquals("joao", state.identifier)
        assertEquals("senha123", state.password)
    }

    @Test
    fun `login salvo nao sobrescreve o que foi digitado`() {
        val typed = LoginUiState(identifier = "outro", password = "digitada")
            .withRememberedLogin(RememberedLogin(identifier = "joao", password = "senha123"))

        assertEquals("outro", typed.identifier)
        assertEquals("digitada", typed.password)
    }

    @Test
    fun `sem login salvo nada muda`() {
        val state = LoginUiState(isKeylessLogin = true).withRememberedLogin(null)

        assertFalse(state.rememberPassword)
        assertEquals("", state.identifier)
        assertEquals("", state.password)
    }

    @Test
    fun `conflito de aparelho so permite validar novamente`() {
        val state = LoginUiState(
            isLicenseVerified = true,
            licenseNeedsRegistration = true,
            isExistingAccountLogin = true,
            deviceConflict = true,
            deviceConflictOwner = "João"
        )

        assertFalse(state.showsRegistrationForm)
        assertFalse(state.showsCredentialForm)
        assertEquals(LoginPrimaryAction.REVALIDATE, state.primaryAction)
    }
}
