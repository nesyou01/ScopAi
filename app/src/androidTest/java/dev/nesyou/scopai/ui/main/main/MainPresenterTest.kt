package dev.nesyou.scopai.ui.main.main

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.slack.circuit.foundation.NavEvent
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.PopResult
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import dev.nesyou.scopai.ui.navigation.MainScreen
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainPresenterTest {
    @Test
    fun navigatesToTheRequestedScreen() = runTest {
        val navigator = FakeNavigator(MainScreen)

        MainPresenter(navigator).test {
            awaitItem().eventSink(MainEvent.OnNavEvent(NavEvent.GoTo(DetailScreen)))

            assertEquals(DetailScreen, navigator.awaitNextScreen())
            assertEquals(DetailScreen, navigator.peek())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun popsWithTheSuppliedResult() = runTest {
        val navigator = FakeNavigator(MainScreen, DetailScreen)

        MainPresenter(navigator).test {
            awaitItem().eventSink(MainEvent.OnNavEvent(NavEvent.Pop(Completed)))

            val pop = navigator.awaitPop()
            assertEquals(DetailScreen, pop.poppedScreen)
            assertEquals(Completed, pop.result)
            assertEquals(MainScreen, navigator.peek())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun resetsTheRootWithTheSuppliedStateOptions() = runTest {
        val navigator = FakeNavigator(MainScreen, DetailScreen)
        val options = Navigator.StateOptions(save = true, restore = true, clear = true)

        MainPresenter(navigator).test {
            awaitItem().eventSink(MainEvent.OnNavEvent(NavEvent.ResetRoot(OtherScreen, options)))

            val reset = navigator.awaitResetRoot()
            assertEquals(OtherScreen, reset.newRoot)
            assertEquals(options, reset.options)
            assertEquals(listOf(OtherScreen), navigator.peekBackStack())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

private data object DetailScreen : Screen
private data object OtherScreen : Screen
private data object Completed : PopResult
