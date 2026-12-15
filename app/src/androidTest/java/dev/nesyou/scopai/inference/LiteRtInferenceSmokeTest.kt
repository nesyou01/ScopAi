package dev.nesyou.scopai.inference

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.di.AndroidApplicationComponent
import dev.nesyou.scopai.domain.inference.InferenceBackend
import dev.nesyou.scopai.domain.inference.InferenceModel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LiteRtInferenceSmokeTest {
    private val component
        get() = AndroidApplicationComponent.from(
            InstrumentationRegistry.getInstrumentation().targetContext,
        )

    @Test fun inferenceServicesAreApplicationSingletons() {
        assertSame(component.textInference, component.textInference)
        assertSame(component.generationCoordinator, component.generationCoordinator)
    }

    /**
     * Opt-in: provide modelPath pointing to a .litertlm file readable by the target app.
     * backend defaults to CPU; GPU is a separate explicit device proof.
     * No model is downloaded and no chat or model selection is modified.
     */
    @Test fun streamsCancelsReusesAndReloadsRealModel() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val path = arguments.getString("modelPath")
        assumeTrue("Supply -Pandroid.testInstrumentationRunnerArguments.modelPath", !path.isNullOrBlank())
        val file = File(checkNotNull(path))
        assertTrue("Model file must be readable by the target app", file.isAbsolute && file.isFile && file.canRead())
        val backend = InferenceBackend.valueOf(arguments.getString("backend", "CPU").uppercase())
        val model = InferenceModel("smoke-test", file.canonicalPath, backend)
        val inference = component.textInference
        try {
            withTimeout(180_000) {
                val answer = inference.generate(model, "Reply with one word: hello.").toList().joinToString("")
                assertTrue("Expected streamed text", answer.isNotBlank())

                // first() cancels its upstream after a delta. Runtime must wait for native
                // completion and close before accepting the following generation.
                assertTrue(inference.generate(model, "Write a long story about a forest.")
                    .filter(String::isNotBlank).first().isNotBlank())
                assertTrue(inference.generate(model, "Reply with one word: ready.")
                    .filter(String::isNotBlank).first().isNotBlank())

                inference.unload()
                assertTrue(inference.generate(model, "Reply with one word: reloaded.")
                    .filter(String::isNotBlank).first().isNotBlank())
            }
        } finally {
            inference.unload()
        }
    }
}
