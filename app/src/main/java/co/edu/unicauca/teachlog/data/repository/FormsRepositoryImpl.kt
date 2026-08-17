package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.remote.api.FormsApi
import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import co.edu.unicauca.teachlog.domain.repository.FormsRepository

class FormsRepositoryImpl(
    private val api: FormsApi,
    private val onboardingFormId: String = ONBOARDING_FORM_ID,
) : FormsRepository {
    override suspend fun getTodayForm() : FormDto {
        return api.getTodayForm(onboardingFormId)
    }

    override suspend fun submitResponse(
        formId: String,
        versionId: String,
        request: SubmitResponseDto,
    ) {
        api.submitResponse(formId, versionId, request)
    }

    private companion object {
        const val ONBOARDING_FORM_ID = "95f48595-f408-4dcc-923a-f17c72ea843b"
    }
}
