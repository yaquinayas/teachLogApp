package co.edu.unicauca.teachlog.auth

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.network.ApiClient
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.repository.AuthRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthSessionSeedTest {
    @Test
    fun authenticateUsingInstrumentationArguments() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        val email = requireNotNull(arguments.getString("test_email"))
        val password = requireNotNull(arguments.getString("test_password"))
        val context = instrumentation.targetContext.applicationContext
        val tokenStore = TokenDataStore(context)
        ApiClient.init(tokenStore)

        AuthRepositoryImpl(ServiceFactory.provideAuthApi(), tokenStore).login(email, password)

        assertNotNull(tokenStore.getTokenOnce())
    }
}
