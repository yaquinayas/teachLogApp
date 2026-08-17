package co.edu.unicauca.teachlog.presentation.forms

import android.os.Message
import co.edu.unicauca.teachlog.data.remote.dto.FormDto

sealed class FormState {
    object Loading: FormState()
    data class Success(val form: FormDto) : FormState()
    object  Submitting: FormState()
    object CompletingOnboarding: FormState()
    data class CompletionPending(val message: String) : FormState()
    data class Error(val message: String) : FormState()
    object SuccessSubmitted: FormState()
}
