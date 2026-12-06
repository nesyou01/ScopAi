package dev.nesyou.scopai.di

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nesyou.scopai.MainActivity
import dev.nesyou.scopai.ScopAiApplication
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiComponentsTest {
    @Test
    fun activitiesHaveSeparateComponentsAndShareTheApplicationComponent() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val application = instrumentation.targetContext.applicationContext as ScopAiApplication

        fun launchActivity(): MainActivity = instrumentation.startActivitySync(
            Intent(application, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        ) as MainActivity

        val first = launchActivity()
        try {
            val second = launchActivity()
            try {
                assertNotSame(first.component, second.component)
                assertSame(first.component.content, first.component.content)
                assertSame(second.component.content, second.component.content)
                assertNotSame(first.component.content, second.component.content)
                assertSame(first, first.component.activity)
                assertSame(second, second.component.activity)
                assertSame(application.component, first.component.applicationComponent)
                assertSame(application.component, second.component.applicationComponent)
                assertSame(application, application.component.application)
                assertSame(application.applicationContext, application.component.context)
                assertSame(application.component, AndroidApplicationComponent.from(first))
                assertSame(application.component, AndroidApplicationComponent.from(second))
            } finally {
                instrumentation.runOnMainSync { second.finish() }
            }
        } finally {
            instrumentation.runOnMainSync { first.finish() }
        }
    }
}
