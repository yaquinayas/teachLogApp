package co.edu.unicauca.teachlog.presentation.forms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.usecase.GetTodayFormUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FormViewModel(
    private val useCase: GetTodayFormUseCase
) : ViewModel() {
    private val _state = MutableStateFlow<FormState> (FormState.Loading)
    val state: StateFlow<FormState> = _state

    init {
        loadForm()
    }

    private fun loadForm(){
        viewModelScope.launch {
            try {
                val form = useCase()
                _state.value = FormState.Success(form)
            } catch (e: Exception) {
                _state.value = FormState.Error("Error cargando formulario")
            }
        }
    }
}