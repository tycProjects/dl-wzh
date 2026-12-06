package com.example.ui.state

import androidx.annotation.StringRes
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.lifecycle.ViewModel

sealed interface AppDestination {
  data object Splash : AppDestination
  data object Login : AppDestination
  data object MemberPass : AppDestination
}

data class CountryCode(
  val flag: String,
  val name: String,
  val dialCode: String,
)

data class PrimeFamilyUiState(
  val destination: AppDestination = AppDestination.Splash,
  val selectedCountry: CountryCode = defaultCountryCodes.first(),
  val phoneNumber: String = "",
  @param:StringRes val phoneErrorRes: Int? = null,
  val memberName: String = "",
  val familyRole: String = "Head of Family",
)

val defaultCountryCodes =
  listOf(
    CountryCode("US", "United States", "+1"),
    CountryCode("GB", "United Kingdom", "+44"),
    CountryCode("AE", "United Arab Emirates", "+971"),
    CountryCode("SA", "Saudi Arabia", "+966"),
    CountryCode("PK", "Pakistan", "+92"),
    CountryCode("IN", "India", "+91"),
    CountryCode("CA", "Canada", "+1"),
    CountryCode("AU", "Australia", "+61"),
    CountryCode("SG", "Singapore", "+65"),
    CountryCode("FR", "France", "+33"),
    CountryCode("DE", "Germany", "+49"),
  )

val familyRoles =
  listOf(
    "Head of Family",
    "Co-Founder",
    "Family Member",
    "Honored Guest",
  )

class PrimeFamilyViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(PrimeFamilyUiState())
  val uiState: StateFlow<PrimeFamilyUiState> = _uiState.asStateFlow()

  fun onSplashFinished() {
    _uiState.update { current ->
      if (current.destination == AppDestination.Splash) {
        current.copy(destination = AppDestination.Login)
      } else {
        current
      }
    }
  }

  fun onCountrySelected(country: CountryCode) {
    _uiState.update { it.copy(selectedCountry = country, phoneErrorRes = null) }
  }

  fun onPhoneNumberChanged(rawInput: String) {
    val sanitized = rawInput.filter { it.isDigit() || it == ' ' || it == '-' }.take(18)
    _uiState.update { it.copy(phoneNumber = sanitized, phoneErrorRes = null) }
  }

  fun onClearPhone() {
    _uiState.update { it.copy(phoneNumber = "", phoneErrorRes = null) }
  }

  fun onNextClicked() {
    val digitsOnly = _uiState.value.phoneNumber.filter { it.isDigit() }
    when {
      digitsOnly.isEmpty() -> {
        _uiState.update { it.copy(phoneErrorRes = R.string.login_error_empty_phone) }
      }
      digitsOnly.length < 7 || digitsOnly.length > 15 -> {
        _uiState.update { it.copy(phoneErrorRes = R.string.login_error_invalid_phone) }
      }
      else -> {
        _uiState.update {
          it.copy(
            phoneErrorRes = null,
            destination = AppDestination.MemberPass,
          )
        }
      }
    }
  }

  fun onMemberNameChanged(name: String) {
    _uiState.update { it.copy(memberName = name.take(36)) }
  }

  fun onFamilyRoleSelected(role: String) {
    _uiState.update { it.copy(familyRole = role) }
  }

  fun onReturnToLogin() {
    _uiState.update { it.copy(destination = AppDestination.Login) }
  }

  fun onReplaySplash() {
    _uiState.update { it.copy(destination = AppDestination.Splash) }
  }
}
