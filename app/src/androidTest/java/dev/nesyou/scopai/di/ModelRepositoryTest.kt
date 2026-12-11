package dev.nesyou.scopai.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.ScopAiApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModelRepositoryTest {
    @Test
    fun applicationProvidesSingletonRepositoryWithPackagedCatalog() = runTest {
        val application = InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as ScopAiApplication
        val repository = application.component.modelRepository

        assertSame(repository, application.component.modelRepository)
        val models = repository.getModels().first()
        assertTrue(models.isNotEmpty())
        assertTrue(models.all { it.id.isNotBlank() && it.parameterCount > 0 })
    }
}
