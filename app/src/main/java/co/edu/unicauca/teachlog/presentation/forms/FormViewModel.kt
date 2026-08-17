package co.edu.unicauca.teachlog.presentation.forms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.data.remote.dto.MetadataDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import co.edu.unicauca.teachlog.domain.usecase.GetTodayFormUseCase
import co.edu.unicauca.teachlog.domain.usecase.CompleteOnboardingUseCase
import co.edu.unicauca.teachlog.domain.usecase.MarkOnboardingFormSubmittedUseCase
import co.edu.unicauca.teachlog.domain.usecase.SubmitResponseUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FormViewModel(
    private val useCase: GetTodayFormUseCase,
    private val submitUseCase: SubmitResponseUseCase,
    private val markFormSubmittedUseCase: MarkOnboardingFormSubmittedUseCase,
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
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

    fun submitForm(
        formId: String,
        versionId: String,
        version: Int,
        answers: Map<String, String>
    ){
        viewModelScope.launch {
            _state.value = FormState.Submitting
            try{
                val request = SubmitResponseDto(
                    form_id = formId,
                    version = version,
                    data = answers,
                    metadata = MetadataDto(
                        session_id = "session_test",
                        device = "android"
                    )
                )

                submitUseCase(formId, versionId, request)
                markFormSubmittedUseCase()
                completeOnboarding()

            } catch (e: Exception){
                _state.value = FormState.Error("Error enviando respuestas")
            }
        }
    }

    fun retryOnboardingCompletion() {
        viewModelScope.launch {
            completeOnboarding()
        }
    }

    private suspend fun completeOnboarding() {
        _state.value = FormState.CompletingOnboarding
        try {
            completeOnboardingUseCase()
            _state.value = FormState.SuccessSubmitted
        } catch (_: Exception) {
            _state.value = FormState.CompletionPending(
                "La respuesta fue guardada. Falta confirmar la encuesta.",
            )
        }
    }

}
