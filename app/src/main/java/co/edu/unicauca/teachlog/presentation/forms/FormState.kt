package co.edu.unicauca.teachlog.presentation.forms

import android.os.Message
import co.edu.unicauca.teachlog.data.remote.dto.FormDto

sealed class FormState {
    object Loading: FormState()
    data class Success(val form: FormDto) : FormState()
    data class Error(val message: String) : FormState()
}