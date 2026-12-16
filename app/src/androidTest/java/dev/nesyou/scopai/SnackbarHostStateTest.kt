package dev.nesyou.scopai

import androidx.compose.material3.SnackbarResult
import dev.nesyou.scopai.ui.core.components.SnackbarHostState
import dev.nesyou.scopai.ui.resources.R
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SnackbarHostStateTest {
    @Test fun newMessagesReplaceVisibleMessagesAndResolveOldOnesAsDismissed() = runTest {
        val state = SnackbarHostState()
        val first = async(start = CoroutineStart.UNDISPATCHED) { state.showSnackbar(R.string.brand, R.string.history_retry) }
        val firstData = state.currentSnackbarData!!
        val second = async(start = CoroutineStart.UNDISPATCHED) { state.showSnackbar(R.string.headline) }
        assertEquals(R.string.headline, state.currentSnackbarData?.visuals?.message)
        runCurrent()
        assertEquals(SnackbarResult.Dismissed, first.await())
        assertEquals(R.string.headline, state.currentSnackbarData?.visuals?.message)
        firstData.performAction()
        assertFalse(second.isCompleted)

        val secondData = state.currentSnackbarData!!
        val third = async(start = CoroutineStart.UNDISPATCHED) { state.showSnackbar(R.string.description, R.string.history_retry) }
        runCurrent()
        assertEquals(SnackbarResult.Dismissed, second.await())
        assertEquals(R.string.description, state.currentSnackbarData?.visuals?.message)
        secondData.dismiss()
        assertFalse(third.isCompleted)
        state.currentSnackbarData!!.performAction()
        runCurrent()
        assertEquals(SnackbarResult.ActionPerformed, third.await())
        assertNull(state.currentSnackbarData)
    }

    @Test fun dismissingTwiceOnlyCompletesOnce() = runTest {
        val state = SnackbarHostState()
        val result = async(start = CoroutineStart.UNDISPATCHED) { state.showSnackbar(R.string.chat_save_error) }
        val data = state.currentSnackbarData!!
        data.dismiss()
        data.dismiss()
        data.performAction()
        runCurrent()
        assertEquals(SnackbarResult.Dismissed, result.await())
        assertNull(state.currentSnackbarData)
    }
}
