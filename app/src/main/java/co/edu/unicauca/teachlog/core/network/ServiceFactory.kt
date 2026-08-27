package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.data.remote.api.AuthApi
import co.edu.unicauca.teachlog.data.remote.api.ActivityDefinitionsApi
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.api.ActivitySuggestionsApi
import co.edu.unicauca.teachlog.data.remote.api.FormsApi
import co.edu.unicauca.teachlog.data.remote.api.OnboardingApi
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.api.TeachingContextsApi
import co.edu.unicauca.teachlog.data.remote.api.HealthDataApi

//Regitro de APIs
object ServiceFactory {

    fun provideAuthApi(): AuthApi {
        return ApiClient.authRetrofit.create(AuthApi::class.java)
    }

    fun provideFormsApi(): FormsApi {
        return ApiClient.formsRetrofit.create(FormsApi::class.java)
    }

    fun provideOnboardingApi(): OnboardingApi {
        return ApiClient.trackingRetrofit.create(OnboardingApi::class.java)
    }

    fun provideTrackingEventsApi(): TrackingEventsApi {
        return ApiClient.trackingRetrofit.create(TrackingEventsApi::class.java)
    }

    fun provideActivityDefinitionsApi(): ActivityDefinitionsApi {
        return ApiClient.trackingRetrofit.create(ActivityDefinitionsApi::class.java)
    }

    fun provideActivitySessionsApi(): ActivitySessionsApi {
        return ApiClient.trackingRetrofit.create(ActivitySessionsApi::class.java)
    }

    fun provideActivitySuggestionsApi(): ActivitySuggestionsApi {
        return ApiClient.trackingRetrofit.create(ActivitySuggestionsApi::class.java)
    }

    fun provideTeachingContextsApi(): TeachingContextsApi {
        return ApiClient.trackingRetrofit.create(TeachingContextsApi::class.java)
    }

    fun provideHealthDataApi(): HealthDataApi {
        return ApiClient.healthRetrofit.create(HealthDataApi::class.java)
    }
}
