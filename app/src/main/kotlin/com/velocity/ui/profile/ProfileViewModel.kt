package com.velocity.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.result.VelocityError
import com.velocity.core.domain.result.VelocityResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {
    private val _gatewayState = MutableStateFlow<GatewayState>(GatewayState.Degraded)
    val gatewayState: StateFlow<GatewayState> = _gatewayState.asStateFlow()

    init {
        checkGateway()
    }

    fun checkGateway() {
        if (_gatewayState.value == GatewayState.Checking) return
        _gatewayState.value = GatewayState.Checking
        viewModelScope.launch {
            _gatewayState.value = when (val result = catalogRepository.refreshHome()) {
                is VelocityResult.Success -> GatewayState.Connected
                is VelocityResult.Failure -> when (result.error) {
                    VelocityError.Offline -> GatewayState.Offline
                    VelocityError.Unauthorized -> GatewayState.Unauthorized
                    else -> GatewayState.Degraded
                }
            }
        }
    }
}

sealed interface GatewayState {
    data object Checking : GatewayState
    data object Connected : GatewayState
    data object Offline : GatewayState
    data object Unauthorized : GatewayState
    data object Degraded : GatewayState
}
