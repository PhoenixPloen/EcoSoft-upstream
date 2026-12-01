package com.ecosoft.app.ui.auth

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.usecase.GoogleSignInUseCase
import com.ecosoft.app.domain.usecase.LoginUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class ThrowingLogin(private val error: Throwable?) : LoginUseCase(NoopRepo) {
        override suspend operator fun invoke(email: String, password: String): com.ecosoft.app.domain.model.User {
            error?.let { throw it }
            throw IllegalStateException("success-not-expected-in-test")
        }
    }

    private object NoopRepo : com.ecosoft.app.domain.repository.AuthRepository {
        override suspend fun register(email: String, password: String, displayName: String) =
            throw UnsupportedOperationException()

        override suspend fun login(email: String, password: String) =
            throw UnsupportedOperationException()

        override suspend fun loginWithGoogle(idToken: String) =
            throw UnsupportedOperationException()

        override suspend fun logout() = Unit

        override suspend fun me() = throw UnsupportedOperationException()

        override suspend fun updateDisplayName(displayName: String) =
            throw UnsupportedOperationException()

        override suspend fun deleteAccount() = throw UnsupportedOperationException()
    }

    private val google = GoogleSignInUseCase(NoopRepo)

    @Test
    fun `invalid fields block submission without touching the use case`() {
        val viewModel = LoginViewModel(ThrowingLogin(null), google)
        viewModel.onEmailChange("no-email")
        viewModel.onPasswordChange("okpassword1")
        viewModel.submit()
        val state = viewModel.uiState.value
        assertEquals("Ingresa un correo válido", state.emailError)
        assertFalse(state.loading)
    }

    @Test
    fun `double submit while loading is ignored`() {
        val viewModel = LoginViewModel(ThrowingLogin(null), google)
        viewModel.onEmailChange("ana@example.com")
        viewModel.onPasswordChange("unaClaveLarga1")
        viewModel.submit()
        viewModel.submit()
        assertTrue(viewModel.uiState.value.loading)
    }

    @Test
    fun `invalid credentials surface the generic friendly message`() {
        val viewModel = LoginViewModel(
            ThrowingLogin(DomainError.Api("INVALID_CREDENTIALS", "no importa")),
            google,
        )
        viewModel.onEmailChange("ana@example.com")
        viewModel.onPasswordChange("unaClaveLarga1")
        viewModel.submit()
        dispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.loading)
        assertEquals(
            "El correo o la contraseña no son correctos.",
            viewModel.uiState.value.generalError,
        )
        viewModel.dismissGeneralError()
        assertNull(viewModel.uiState.value.generalError)
    }

    @Test
    fun `account link required gets its own copy`() {
        val viewModel = LoginViewModel(
            ThrowingLogin(DomainError.Api("ACCOUNT_LINK_REQUIRED", null)),
            google,
        )
        viewModel.onEmailChange("ana@example.com")
        viewModel.onPasswordChange("unaClaveLarga1")
        viewModel.submit()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(
            "Ya existe una cuenta con este correo. Inicia sesión con tu contraseña.",
            viewModel.uiState.value.generalError,
        )
    }
}
